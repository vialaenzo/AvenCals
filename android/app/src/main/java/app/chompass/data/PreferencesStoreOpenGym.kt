package app.chompass.data

import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** OpenGym server root as saved (normalized), or "" when not connected. */
internal val PreferencesStore.openGymBaseUrlImpl: Flow<String>
    get() = dataStore.data.map { it[Keys.OPENGYM_BASE_URL].orEmpty() }

internal suspend fun PreferencesStore.setOpenGymBaseUrlImpl(url: String) {
    dataStore.edit {
        if (url.isBlank()) it.remove(Keys.OPENGYM_BASE_URL) else it[Keys.OPENGYM_BASE_URL] = url
    }
}

internal val PreferencesStore.openGymDetectWorkoutsImpl: Flow<Boolean>
    get() = boolPref(Keys.OPENGYM_DETECT_WORKOUTS, true)

internal suspend fun PreferencesStore.setOpenGymDetectWorkoutsImpl(v: Boolean) =
    setBoolPref(Keys.OPENGYM_DETECT_WORKOUTS, v)

internal val PreferencesStore.openGymSendWeightsImpl: Flow<Boolean>
    get() = boolPref(Keys.OPENGYM_SEND_WEIGHTS, true)

internal suspend fun PreferencesStore.setOpenGymSendWeightsImpl(v: Boolean) =
    setBoolPref(Keys.OPENGYM_SEND_WEIGHTS, v)

internal val PreferencesStore.openGymLowEstimatePercentImpl: Flow<Int>
    get() = intPref(Keys.OPENGYM_LOW_ESTIMATE_PERCENT, OpenGymRepository.DEFAULT_LOW_ESTIMATE_PERCENT)
        .map { OpenGymRepository.clampPercent(it) }

internal suspend fun PreferencesStore.setOpenGymLowEstimatePercentImpl(v: Int) =
    setIntPref(Keys.OPENGYM_LOW_ESTIMATE_PERCENT, OpenGymRepository.clampPercent(v))

/** Raw cached workouts document ("" when nothing was read yet). */
internal val PreferencesStore.openGymWorkoutCacheImpl: Flow<String>
    get() = dataStore.data.map { it[Keys.OPENGYM_WORKOUT_CACHE].orEmpty() }

internal suspend fun PreferencesStore.setOpenGymWorkoutCacheImpl(json: String) {
    dataStore.edit {
        if (json.isBlank()) it.remove(Keys.OPENGYM_WORKOUT_CACHE) else it[Keys.OPENGYM_WORKOUT_CACHE] = json
    }
}

internal val PreferencesStore.openGymIgnoredWorkoutsImpl: Flow<Set<String>>
    get() = dataStore.data.map { it[Keys.OPENGYM_IGNORED_WORKOUTS].orEmpty() }

internal suspend fun PreferencesStore.editOpenGymIgnoredWorkoutsImpl(transform: (Set<String>) -> Set<String>) {
    dataStore.edit { it[Keys.OPENGYM_IGNORED_WORKOUTS] = transform(it[Keys.OPENGYM_IGNORED_WORKOUTS].orEmpty()) }
}

internal val PreferencesStore.openGymPendingTotalsImpl: Flow<String>
    get() = dataStore.data.map { it[Keys.OPENGYM_PENDING_TOTALS].orEmpty() }

internal suspend fun PreferencesStore.editOpenGymPendingTotalsImpl(transform: (String) -> String) {
    dataStore.edit {
        val next = transform(it[Keys.OPENGYM_PENDING_TOTALS].orEmpty())
        if (next.isBlank()) it.remove(Keys.OPENGYM_PENDING_TOTALS) else it[Keys.OPENGYM_PENDING_TOTALS] = next
    }
}

/** Forget everything read from OpenGym (on disconnect). Added entries stay. */
internal suspend fun PreferencesStore.clearOpenGymLocalStateImpl() {
    dataStore.edit {
        it.remove(Keys.OPENGYM_WORKOUT_CACHE)
        it.remove(Keys.OPENGYM_IGNORED_WORKOUTS)
        it.remove(Keys.OPENGYM_PENDING_TOTALS)
    }
}
