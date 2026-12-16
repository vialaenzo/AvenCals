package app.chompass.services

import app.chompass.AppContainer
import app.chompass.data.progressPhotoReminderEnabled
import app.chompass.data.progressPhotoReminderMinutes
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * « Bilan du lundi » (AvenCals): every Monday at the progress-photo reminder's time, one
 * notification for the weigh-in, body fat and photo, posted only with something still missing
 * that day ([mondayCheckInMissing]). Armed while any of the three reminders is on. Re-derived
 * from live prefs by every caller (app start, Settings, boot, the fire itself), like
 * [MealReminderPlanner].
 */
object ProgressPhotoReminderPlanner {
    val DAY: DayOfWeek = DayOfWeek.MONDAY

    suspend fun rearm(container: AppContainer) {
        val bodyFatWanted = container.prefs.bodyFatReminderEnabled.first() &&
            container.profileRepository.current()?.bodyFatPercentage != null
        val active = container.prefs.notificationsEnabled.first() &&
            container.notifications.canPostNotifications() &&
            mondayCheckInActive(
                weightWanted = container.prefs.weightReminderEnabled.first(),
                bodyFatWanted = bodyFatWanted,
                photoWanted = container.prefs.progressPhotoReminderEnabled.first(),
            )
        if (!active) {
            container.notifications.cancelProgressPhotoReminder()
            return
        }
        val minutes = container.prefs.progressPhotoReminderMinutes.first()
        container.notifications.scheduleProgressPhotoReminderAt(
            nextWeeklyFireMillis(DAY, minutes / 60, minutes % 60),
        )
    }
}

/**
 * Pure: the first [day] at [hour]:[minute] local time strictly after
 * [nowMillis]. On that day before the time it is today; at or after it, next week.
 */
internal fun nextWeeklyFireMillis(
    day: DayOfWeek,
    hour: Int,
    minute: Int,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): Long {
    val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
    var fire = now.toLocalDate()
        .with(TemporalAdjusters.nextOrSame(day))
        .atTime(hour, minute)
        .atZone(zone)
    if (!fire.toInstant().isAfter(now.toInstant())) fire = fire.plusWeeks(1)
    return fire.toInstant().toEpochMilli()
}
