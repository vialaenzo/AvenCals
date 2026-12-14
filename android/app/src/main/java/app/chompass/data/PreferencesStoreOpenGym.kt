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
