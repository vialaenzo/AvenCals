package app.chompass.data

import kotlinx.coroutines.flow.Flow

/**
 * Monday progress-photo reminder: one switch (off by default) and its clock
 * time, minutes of the day (08:00 by default). See
 * app.chompass.services.ProgressPhotoReminderPlanner.
 */
object ProgressPhotoReminderDefaults {
    const val MINUTES = 8 * 60
}

val PreferencesStore.progressPhotoReminderEnabled: Flow<Boolean>
    get() = boolPref(Keys.PROGRESS_PHOTO_REMINDER_ENABLED, false)

suspend fun PreferencesStore.setProgressPhotoReminderEnabled(v: Boolean) =
    setBoolPref(Keys.PROGRESS_PHOTO_REMINDER_ENABLED, v)

val PreferencesStore.progressPhotoReminderMinutes: Flow<Int>
    get() = intPref(Keys.PROGRESS_PHOTO_REMINDER_MINUTES, ProgressPhotoReminderDefaults.MINUTES)

suspend fun PreferencesStore.setProgressPhotoReminderMinutes(minutes: Int) =
    setIntPref(Keys.PROGRESS_PHOTO_REMINDER_MINUTES, minutes.coerceIn(0, 24 * 60 - 1))
