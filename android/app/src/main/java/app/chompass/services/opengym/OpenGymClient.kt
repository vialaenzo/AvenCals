package app.chompass.services.opengym

import app.chompass.services.ai.AiError
import app.chompass.services.ai.AiHttp
import app.chompass.services.ai.FoodAnalysisService
import app.chompass.services.ai.LocalEndpointTrust
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Self-hosted OpenGym, through a scoped API token (`ogt_…`, created in OpenGym's
 * Settings › API tokens). Three calls, all `Authorization: Bearer`:
 *
 * - `GET /api/token/me`: whose profile and what the token may do (the connection test);
 * - `GET /api/token/data`: the part of the profile document the token may read, with its
 *   revision (`rev`, and `wid` when the server has one);
 * - `PUT /api/token/data`: a write of the keys the token may change, over the exact revision
 *   it read. A 409 carries the current scoped document to merge into and retry.
 *
 * Nothing here logs the token or the document.
 */
object OpenGymClient {
    const val TOKEN_PREFIX = "ogt_"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    /** One timeout-tuned client per base client (keeps pools and the CA trust cache stable). */
    private val tunedClients = java.util.concurrent.ConcurrentHashMap<OkHttpClient, OkHttpClient>()

    /** What a token may do in one category: `off`, `view` or `apply` (OpenGym's levels). */
    enum class Level { OFF, VIEW, APPLY;
        companion object {
            fun parse(raw: String?): Level = when (raw?.trim()?.lowercase()) {
                "apply" -> APPLY
                "view" -> VIEW
                else -> OFF
            }
        }
    }

    data class Account(
        val profileName: String,
        val tokenName: String,
        val workouts: Level,
        val bodyweight: Level,
        /** Epoch millis the token stops working, or null when it does not expire. */
        val expiresAtMillis: Long?,
    ) {
        val canReadWorkouts: Boolean get() = workouts != Level.OFF
        val canWriteBodyweight: Boolean get() = bodyweight == Level.APPLY
    }

    /** The token's view of the profile document, and the revision to write back over. */
    data class Snapshot(val state: JsonObject?, val rev: Int, val wid: String?)

    sealed class Failure(message: String) : Exception(message) {
        /** The server refused the token (revoked, expired, mistyped). */
        object TokenRejected : Failure("token not accepted")
        /** No answer: no network, Tailscale off, wrong address. */
        class Unreachable(cause: Throwable) : Failure(cause.message ?: "unreachable")
        /** Plain http:// to a non-local host while insecure HTTP is not allowed. */
        object InsecureHttp : Failure("insecure http blocked")
        /** Too many calls for this token right now. */
        object RateLimited : Failure("rate limited")
        /** Anything else the server answered, or an answer that is not OpenGym's. */
        class Server(val status: Int) : Failure("HTTP $status")
        /** A write over a revision that moved: [current] is the server's scoped document now. */
        class Conflict(val current: Snapshot) : Failure("conflict")
    }

    /** `https://host/` style root, or null when [raw] is not a usable address. */
    fun rootUrl(raw: String): String? {
        val normalized = AiHttp.normalizeCustomBaseUrl(raw).trimEnd('/')
        if (normalized.isEmpty()) return null
        val url = normalized.toHttpUrlOrNull() ?: return null
        return url.newBuilder().query(null).fragment(null).build().toString().trimEnd('/')
    }

    suspend fun me(
        baseUrl: String,
        token: String,
        allowInsecureHttp: Boolean,
        client: OkHttpClient = FoodAnalysisService.defaultClient,
    ): Account {
        val body = call(baseUrl, "api/token/me", token, allowInsecureHttp, client)
        return parseAccount(body)
    }

    suspend fun data(
        baseUrl: String,
        token: String,
        allowInsecureHttp: Boolean,
        client: OkHttpClient = FoodAnalysisService.defaultClient,
    ): Snapshot = parseSnapshot(call(baseUrl, "api/token/data", token, allowInsecureHttp, client))

    /**
     * Writes [state] (only keys the token may change) over [base]. Returns the new revision;
     * throws [Failure.Conflict] with the server's current document when [base] is stale.
     */
    suspend fun put(
        baseUrl: String,
        token: String,
        state: JsonObject,
        base: Snapshot,
        allowInsecureHttp: Boolean,
        client: OkHttpClient = FoodAnalysisService.defaultClient,
    ): Int {
        val payload = buildJsonObject {
            put("state", state)
            put("baseRev", base.rev)
            base.wid?.let { put("baseWid", it) }
        }
        val body = call(baseUrl, "api/token/data", token, allowInsecureHttp, client, putBody = payload.toString())
        return parseRev(body) ?: base.rev
    }

    internal fun parseAccount(body: String): Account {
        val root = parseObject(body)
        val user = root["user"] as? JsonObject
        val token = root["token"] as? JsonObject ?: throw Failure.Server(200)
        val scopes = token["scopes"] as? JsonObject
        return Account(
            profileName = user?.string("name").orEmpty(),
            tokenName = token.string("name").orEmpty(),
            workouts = Level.parse(scopes?.string("workouts")),
            bodyweight = Level.parse(scopes?.string("bodyweight")),
            expiresAtMillis = (token["exp"] as? JsonPrimitive)?.longOrNull,
        )
    }

    internal fun parseSnapshot(body: String): Snapshot {
        val root = parseObject(body)
        return Snapshot(
            state = root["state"] as? JsonObject,
            rev = parseRev(root) ?: 0,
            wid = root.string("wid"),
        )
    }

    private fun parseRev(body: String): Int? = runCatching { parseRev(parseObject(body)) }.getOrNull()
    private fun parseRev(root: JsonObject): Int? = (root["rev"] as? JsonPrimitive)?.intOrNull

    private fun parseObject(body: String): JsonObject =
        runCatching { json.parseToJsonElement(body).jsonObject }.getOrElse { throw Failure.Server(200) }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull && it.isString }?.contentOrNull

    private suspend fun call(
        baseUrl: String,
        path: String,
        token: String,
        allowInsecureHttp: Boolean,
        base: OkHttpClient,
        putBody: String? = null,
    ): String {
        val root = rootUrl(baseUrl) ?: throw Failure.Unreachable(IOException("no address"))
        val url = "$root/$path"
        try {
            AiHttp.assertCleartextAllowed(url, allowInsecureHttp)
        } catch (_: AiError) {
            throw Failure.InsecureHttp
        }
        val clean = AiHttp.sanitizeApiKey(token) ?: throw Failure.TokenRejected
        val tuned = tunedClients.computeIfAbsent(base) {
            it.newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
        }
        // User-installed CAs only matter for TLS (a home server with its own CA).
        val http = if (url.startsWith("https://")) LocalEndpointTrust.withUserCaTrust(tuned) else tuned
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $clean")
            .header("Accept", "application/json")
            .apply { if (putBody != null) put(putBody.toRequestBody(JSON_MEDIA)) else get() }
            .build()
        return withContext(Dispatchers.IO) {
            val response = try {
                http.newCall(request).execute()
            } catch (io: IOException) {
                throw Failure.Unreachable(io)
            }
            response.use { resp ->
                val text = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> text
                    // 403 on a write is a key the token may not change: a server answer, not a dead token.
                    resp.code == 401 || (resp.code == 403 && putBody == null) -> throw Failure.TokenRejected
                    resp.code == 409 && putBody != null -> {
                        val snapshot = runCatching { parseSnapshot(text) }.getOrNull()
                        if (snapshot?.state != null) throw Failure.Conflict(snapshot) else throw Failure.Server(409)
                    }
                    resp.code == 429 -> throw Failure.RateLimited
                    else -> throw Failure.Server(resp.code)
                }
            }
        }
    }
}
