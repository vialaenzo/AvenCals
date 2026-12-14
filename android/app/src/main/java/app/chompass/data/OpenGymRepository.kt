package app.chompass.data

import app.chompass.services.opengym.OpenGymClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * The OpenGym link: server address and scoped token, the user's choices (detect
 * workouts, send weigh-ins, the share of the estimate that is added), and the
 * calls that need them. The token stays in [KeyStore] (encrypted), never in
 * DataStore, the sync document or a log.
 */
class OpenGymRepository(
    private val prefs: PreferencesStore,
    private val keyStore: KeyStore,
) {
    data class Settings(
        val baseUrl: String,
        val connected: Boolean,
        val detectWorkouts: Boolean,
        val sendWeights: Boolean,
        val lowEstimatePercent: Int,
    )

    val settings: Flow<Settings> = combine(
        prefs.openGymBaseUrlImpl,
        prefs.openGymDetectWorkoutsImpl,
        prefs.openGymSendWeightsImpl,
        prefs.openGymLowEstimatePercentImpl,
    ) { url, detect, send, pct ->
        Settings(
            baseUrl = url,
            connected = url.isNotBlank() && !keyStore.openGymToken().isNullOrBlank(),
            detectWorkouts = detect,
            sendWeights = send,
            lowEstimatePercent = pct,
        )
    }

    /** The token as typed, for the settings field (never shown in clear by the UI). */
    fun token(): String = keyStore.openGymToken().orEmpty()

    /**
     * Checks [rawUrl] + [token] against the server, and saves both only when the
     * server accepts the token. Throws [OpenGymClient.Failure] otherwise.
     */
    suspend fun connect(rawUrl: String, token: String): OpenGymClient.Account {
        val root = OpenGymClient.rootUrl(rawUrl)
            ?: throw OpenGymClient.Failure.Unreachable(java.io.IOException("no address"))
        val clean = token.trim()
        val account = OpenGymClient.me(root, clean, prefs.allowInsecureHttp.first())
        // Token first: the address write is what re-emits [settings], which reads the token.
        keyStore.setOpenGymToken(clean)
        prefs.setOpenGymBaseUrlImpl(root)
        return account
    }

    /** The saved connection's account, or null when not connected. Throws on a server failure. */
    suspend fun account(): OpenGymClient.Account? {
        val (url, token) = credentials() ?: return null
        return OpenGymClient.me(url, token, prefs.allowInsecureHttp.first())
    }

    /** The token's current view of the profile, or null when not connected. */
    suspend fun snapshot(): OpenGymClient.Snapshot? {
        val (url, token) = credentials() ?: return null
        return OpenGymClient.data(url, token, prefs.allowInsecureHttp.first())
    }

    /**
     * Writes [state] (only keys the token may change) over [base]; returns the new
     * revision, or null when not connected. Throws [OpenGymClient.Failure.Conflict]
     * with the server's current document when someone wrote in between.
     */
    suspend fun put(state: kotlinx.serialization.json.JsonObject, base: OpenGymClient.Snapshot): Int? {
        val (url, token) = credentials() ?: return null
        return OpenGymClient.put(url, token, state, base, prefs.allowInsecureHttp.first())
    }

    /** Forgets the server, the token and what was read from it; added burns stay. */
    suspend fun disconnect() {
        keyStore.setOpenGymToken(null)
        prefs.setOpenGymBaseUrlImpl("")
        prefs.clearOpenGymLocalStateImpl()
    }

    suspend fun setDetectWorkouts(v: Boolean) = prefs.setOpenGymDetectWorkoutsImpl(v)
    suspend fun setSendWeights(v: Boolean) = prefs.setOpenGymSendWeightsImpl(v)
    suspend fun setLowEstimatePercent(v: Int) = prefs.setOpenGymLowEstimatePercentImpl(v)

    private suspend fun credentials(): Pair<String, String>? {
        val url = prefs.openGymBaseUrlImpl.first()
        val token = keyStore.openGymToken()
        if (url.isBlank() || token.isNullOrBlank()) return null
        return url to token
    }

    companion object {
        const val DEFAULT_LOW_ESTIMATE_PERCENT = 75
        const val MIN_LOW_ESTIMATE_PERCENT = 50
        const val MAX_LOW_ESTIMATE_PERCENT = 100
        const val LOW_ESTIMATE_STEP = 5

        /** 50..100 on a 5 % grid (a stored odd value snaps to the nearest step). */
        fun clampPercent(v: Int): Int {
            val snapped = Math.round(v / LOW_ESTIMATE_STEP.toDouble()).toInt() * LOW_ESTIMATE_STEP
            return snapped.coerceIn(MIN_LOW_ESTIMATE_PERCENT, MAX_LOW_ESTIMATE_PERCENT)
        }
    }
}
