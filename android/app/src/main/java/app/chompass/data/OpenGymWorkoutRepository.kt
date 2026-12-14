package app.chompass.data

import android.util.Log
import app.chompass.models.ManualActiveEntry
import app.chompass.models.OpenGymLink
import app.chompass.models.UserProfile
import app.chompass.models.WeightEntry
import app.chompass.services.opengym.OpenGymBodyweight
import app.chompass.services.opengym.OpenGymCatalogue
import app.chompass.services.opengym.OpenGymClient
import app.chompass.services.opengym.OpenGymCustomExercise
import app.chompass.services.opengym.OpenGymWorkout
import app.chompass.services.opengym.OpenGymWorkouts
import app.chompass.services.opengym.WorkoutBurn
import app.chompass.services.opengym.WorkoutBurnEstimator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Finished OpenGym workouts offered as active burns (Home card, detail sheet,
 * « Dépense active » row). Reads the server on [refresh] and keeps last week's
 * workouts in a device-local cache, so the card stays until the user picks
 * « Ajouter » or « Ignorer », even offline.
 *
 * A workout is *added* while a [ManualActiveEntry] links to it: deleting that
 * entry brings the card back. *Ignored* ids and totals typed before adding
 * stay on this device.
 *
 * The same read also feeds « Envoyer mes pesées »: AvenCals weigh-ins OpenGym
 * lacks go to its body weight in one write ([OpenGymBodyweight]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OpenGymWorkoutRepository(
    private val prefs: PreferencesStore,
    private val openGym: OpenGymRepository,
    private val manualActive: ManualActiveRepository,
    private val catalogue: suspend () -> OpenGymCatalogue,
    private val fetchSnapshot: suspend () -> OpenGymClient.Snapshot? = { openGym.snapshot() },
    private val clock: Clock = Clock.systemDefaultZone(),
    private val putState: suspend (JsonObject, OpenGymClient.Snapshot) -> Int? = { s, b -> openGym.put(s, b) },
) {

    /** One cached workout with its estimate and what the user did with it. */
    data class Detected(
        val workout: OpenGymWorkout,
        val burn: WorkoutBurn,
        val date: LocalDate,
        /** Share of the full calculation that is added (settings, 50–100). */
        val percent: Int,
        /** Total typed on the card before adding (null: the calculation). */
        val pendingTotal: Int?,
        /** The burn entry once added. */
        val entry: ManualActiveEntry?,
        val ignored: Boolean,
    ) {
        val added: Boolean get() = entry != null

        /** The low estimate the calculation proposes. */
        val calculatedKcal: Int get() = burn.addedKcal(percent)

        /** True when the total shown was typed by the user. */
        val manualTotal: Boolean
            get() = entry?.openGym?.manualTotal ?: (pendingTotal != null)

        /** What is (or will be) added to the budget. */
        val kcal: Int get() = entry?.calories ?: pendingTotal ?: calculatedKcal
    }

    private val refreshLock = Mutex()
    @Volatile private var lastFetch: Instant? = null
    @Volatile private var weightWriteDenied = false

    private data class Cache(val workouts: List<OpenGymWorkout>, val custom: Map<String, OpenGymCustomExercise>)

    private val cache: Flow<Cache> = prefs.openGymWorkoutCacheImpl.distinctUntilChanged().map { raw ->
        val state = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
        Cache(OpenGymWorkouts.parse(state), OpenGymWorkouts.customExercises(state))
    }

    private val pendingTotals: Flow<Map<String, Int>> = prefs.openGymPendingTotalsImpl.map(::decodeTotals)

    private data class Inputs(
        val cache: Cache,
        val ignored: Set<String>,
        val totals: Map<String, Int>,
        val entries: List<ManualActiveEntry>,
        val settings: OpenGymRepository.Settings,
    )

    /** Every cached workout, newest first, with its estimate; empty when not connected. */
    val detected: Flow<List<Detected>> = combine(
        combine(cache, prefs.openGymIgnoredWorkoutsImpl, pendingTotals, manualActive.entries, openGym.settings, ::Inputs),
        prefs.weightEntries,
        prefs.userProfile,
    ) { inputs, weights, profile -> Triple(inputs, weights, profile) }
        .mapLatest { (inputs, weights, profile) -> build(inputs, weights, profile) }
        .flowOn(Dispatchers.Default)

    private suspend fun build(inputs: Inputs, weights: List<WeightEntry>, profile: UserProfile?): List<Detected> {
        if (!inputs.settings.connected || inputs.cache.workouts.isEmpty()) return emptyList()
        val cat = catalogue()
        val byWorkout = inputs.entries.filter { it.openGym != null }.associateBy { it.openGym!!.workoutId }
        return inputs.cache.workouts.sortedByDescending { it.start }.map { w ->
            val kg = WorkoutBurnEstimator.weightAt(weights, w.start, profile?.weightKg) ?: DEFAULT_WEIGHT_KG
            Detected(
                workout = w,
                burn = WorkoutBurnEstimator.estimate(w, kg) { cat.lookup(it, inputs.cache.custom) },
                date = w.start.atZone(clock.zone).toLocalDate(),
                percent = inputs.settings.lowEstimatePercent,
                pendingTotal = inputs.totals[w.id],
                entry = byWorkout[w.id],
                ignored = w.id in inputs.ignored,
            )
        }
    }

    /** Workouts the card offers: detection on, not added, not ignored, from yesterday or today. */
    val pending: Flow<List<Detected>> = combine(detected, openGym.settings) { list, settings ->
        if (!settings.detectWorkouts) emptyList() else pendingOf(list, LocalDate.now(clock))
    }

    /**
     * One read of the server, then: the workouts cache (when detection is on)
     * and the weigh-ins push (when « Envoyer mes pesées » is on, one write at
     * most). Silent when offline or not connected; at most once a minute
     * unless [force]. Returns the failure, if any, for callers that want it.
     */
    suspend fun refresh(force: Boolean = false): OpenGymClient.Failure? = refreshLock.withLock {
        val settings = openGym.settings.first()
        val pushWeights = settings.sendWeights && !weightWriteDenied
        if (!settings.connected || !(settings.detectWorkouts || pushWeights)) return@withLock null
        val now = clock.instant()
        val last = lastFetch
        if (!force && last != null && Duration.between(last, now) < MIN_REFRESH_INTERVAL) return@withLock null
        lastFetch = now
        try {
            val snapshot = fetchSnapshot() ?: return@withLock null
            if (settings.detectWorkouts) {
                prefs.setOpenGymWorkoutCacheImpl(cacheJson(snapshot.state, now))
                recalculateAdded()
            }
            if (pushWeights) pushWeights(snapshot) else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: OpenGymClient.Failure) {
            Log.w(TAG, "OpenGym refresh failed: ${e.javaClass.simpleName}")
            e
        } catch (e: Exception) {
            Log.w(TAG, "OpenGym refresh failed: ${e.javaClass.simpleName}")
            OpenGymClient.Failure.Unreachable(e)
        }
    }

    /**
     * Sends the AvenCals weigh-ins OpenGym lacks or has differently
     * ([OpenGymBodyweight.merge]) in one write over [snapshot]. Someone wrote in
     * between: merge into their document and try once more. A token without
     * « Poids corporel : Modifier » is not asked again until the app restarts or
     * the setting is switched back on.
     */
    private suspend fun pushWeights(snapshot: OpenGymClient.Snapshot): OpenGymClient.Failure? {
        val weights = prefs.weightEntries.first()
        var base = snapshot
        repeat(2) { attempt ->
            val body = OpenGymBodyweight.merge(base.state?.get("bodyweight"), weights, clock.zone) ?: return null
            try {
                putState(buildJsonObject { put("bodyweight", body) }, base)
                return null
            } catch (e: OpenGymClient.Failure.Conflict) {
                if (attempt == 1) return e
                base = e.current
            } catch (e: OpenGymClient.Failure.Server) {
                if (e.status == 403) weightWriteDenied = true
                return e
            }
        }
        return null
    }

    /** « Envoyer mes pesées » switched on again: ask the server even after a refusal. */
    fun resetWeightWriteDenied() {
        weightWriteDenied = false
    }

    /**
     * Home in the foreground: one [refresh], then another a few seconds after
     * each new or changed weigh-in (scale, Health Connect, typed), so it reaches
     * OpenGym without waiting for the next app start. Returns when cancelled.
     */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    suspend fun followForeground() {
        refresh()
        prefs.weightEntries
            .map { list -> list.map { it.id to it.weightKg } }
            .distinctUntilChanged()
            .drop(1)
            .debounce(WEIGHT_PUSH_DEBOUNCE_MS)
            .collect { if (openGym.settings.first().sendWeights) refresh(force = true) }
    }

    /** Adds [d] to the day's active burn (no-op when already added). */
    suspend fun add(d: Detected, fallbackName: String) {
        val existing = manualActive.entries.first().any { it.openGym?.workoutId == d.workout.id }
        if (existing) return
        manualActive.add(
            ManualActiveEntry(
                date = d.date.toString(),
                name = ManualActiveEntry.normalizedName(d.workout.name, fallbackName),
                calories = d.kcal,
                createdAtMillis = d.workout.end.toEpochMilli(),
                openGym = OpenGymLink(
                    workoutId = d.workout.id,
                    startMillis = d.workout.start.toEpochMilli(),
                    endMillis = d.workout.end.toEpochMilli(),
                    sets = d.workout.doneSets,
                    manualTotal = d.pendingTotal != null,
                ),
            ),
        )
        editTotals { it - d.workout.id }
    }

    suspend fun ignore(workoutId: String) = prefs.editOpenGymIgnoredWorkoutsImpl { it + workoutId }

    suspend fun unignore(workoutId: String) = prefs.editOpenGymIgnoredWorkoutsImpl { it - workoutId }

    /** Typed total for [d] ([kcal]), or back to the calculation (null). */
    suspend fun setTotal(d: Detected, kcal: Int?) {
        val clean = kcal?.coerceIn(0, MAX_TOTAL_KCAL)
        val entry = d.entry
        if (entry != null) {
            manualActive.setOpenGymTotal(entry.id, clean ?: d.calculatedKcal, manualTotal = clean != null)
        } else {
            editTotals { if (clean == null) it - d.workout.id else it + (d.workout.id to clean) }
        }
    }

    /**
     * Keeps added, untouched entries of yesterday and today on the current
     * calculation (percentage or weigh-in changed). Typed totals and older days stay.
     */
    suspend fun recalculateAdded() {
        val today = LocalDate.now(clock)
        detected.first()
            .filter { d ->
                val e = d.entry
                e != null && !d.manualTotal && !d.date.isBefore(today.minusDays(1)) && e.calories != d.calculatedKcal
            }
            .forEach { d -> manualActive.setOpenGymTotal(d.entry!!.id, d.calculatedKcal, manualTotal = false) }
    }

    private suspend fun editTotals(transform: (Map<String, Int>) -> Map<String, Int>) {
        prefs.editOpenGymPendingTotalsImpl { raw ->
            val next = transform(decodeTotals(raw))
            if (next.isEmpty()) "" else buildJsonObject { next.forEach { (k, v) -> put(k, v) } }.toString()
        }
    }

    private fun cacheJson(state: JsonObject?, now: Instant): String {
        val since = now.minus(CACHE_WINDOW).toEpochMilli()
        val rows = (state?.get("workouts") as? JsonArray).orEmpty().filter { row ->
            val end = ((row as? JsonObject)?.get("end") as? JsonPrimitive)?.longOrNull
            end != null && end >= since
        }
        val used = rows.flatMap { row ->
            ((row as JsonObject)["entries"] as? JsonArray).orEmpty().mapNotNull { e ->
                ((e as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull
            }
        }.toSet()
        val custom = (state?.get("customEx") as? JsonArray).orEmpty().filter { c ->
            ((c as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull in used
        }
        return buildJsonObject {
            put("fetchedAt", now.toEpochMilli())
            put("workouts", JsonArray(rows))
            put("customEx", buildJsonArray { custom.forEach { add(it) } })
        }.toString()
    }

    companion object {
        private const val TAG = "OpenGymWorkouts"
        private val MIN_REFRESH_INTERVAL: Duration = Duration.ofMinutes(1)
        private val CACHE_WINDOW: Duration = Duration.ofDays(8)
        private const val DEFAULT_WEIGHT_KG = 70.0
        const val MAX_TOTAL_KCAL = 2000
        private const val WEIGHT_PUSH_DEBOUNCE_MS = 5_000L

        /** The card's list: not added, not ignored, dated yesterday or today; newest first. */
        fun pendingOf(list: List<Detected>, today: LocalDate): List<Detected> =
            list.filter { !it.added && !it.ignored && !it.date.isBefore(today.minusDays(1)) && !it.date.isAfter(today) }

        internal fun decodeTotals(raw: String): Map<String, Int> {
            if (raw.isBlank()) return emptyMap()
            val o = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyMap()
            return o.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.intOrNull?.let { k to it } }.toMap()
        }
    }
}
