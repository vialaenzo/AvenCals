package app.chompass.models

import kotlinx.serialization.Serializable

/**
 * One day of Health Connect activity as this phone measured it (AvenCals): the watch's active
 * and total kilocalories and the steps. Rides sync 1.7 (`health_activity_days`) so a device
 * without Health Connect (the PWA on a computer) fills its calorie gauge with the measured
 * burn instead of the activity-level estimate. Written only here; the PWA keeps the rows it
 * receives and sends them back unchanged.
 */
@Serializable
data class HealthActivityDay(
    /** ISO local date YYYY-MM-DD, in the phone's time zone. */
    val date: String,
    /** Active kilocalories (0 is a real reading: nothing measured yet that day). */
    val activeKcal: Int,
    /** Total kilocalories (basal + active), null when Health Connect has none. */
    val totalKcal: Int? = null,
    /** Steps, null when steps are not readable. */
    val steps: Long? = null,
    /** When this phone read the values (UTC instant): the sync row's `updated_at`. */
    val readAt: String,
    /** Workouts started on a watch that day (display only: already inside the totals). */
    val workouts: List<WatchWorkout> = emptyList(),
) {
    /** Stable sync id: one row per day, the newest reading wins the merge. */
    val syncId: String get() = idFor(date)

    companion object {
        const val ID_PREFIX = "hc-activity-"

        /** Days sent on each sync: today and the 13 before (the burn shade's 14-day window). */
        const val SYNC_DAYS = 14

        fun idFor(date: String): String = ID_PREFIX + date
    }
}
