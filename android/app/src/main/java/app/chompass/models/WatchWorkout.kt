package app.chompass.models

import kotlinx.serialization.Serializable

/**
 * A workout started on a watch and written to Health Connect by its companion app (AvenCals):
 * shown read-only under « Dépense active » as « Course · 18:42 – 18:58 · 16 min · 2,5 km ·
 * 180 kcal · 1 850 pas ». Display only: the kcal and steps are the share of the day's measured
 * totals that fell inside the session, never added on top of them.
 */
@Serializable
data class WatchWorkout(
    /** Health Connect record id of the exercise session. */
    val id: String,
    /** Local day YYYY-MM-DD of the start, in the phone's zone. */
    val date: String,
    val startMillis: Long,
    val endMillis: Long,
    /** One of [TYPES]: the label is localized on display. */
    val type: String,
    /** The companion app's own title, when it set one. */
    val title: String? = null,
    /** Active kcal Health Connect counts in the session (same source priority as the day total). */
    val activeKcal: Int? = null,
    /** Steps Health Connect counts in the session, null without the steps permission. */
    val steps: Long? = null,
    /** Metres, null without the distance permission or when nothing was recorded. */
    val distanceMeters: Int? = null,
    /** Package of the app that wrote the session (Zepp, Garmin Connect…). */
    val source: String,
    /** Average / max beats per minute over the session, null without the heart-rate read. */
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
) {
    val durationMinutes: Int get() = ((endMillis - startMillis) / 60_000L).toInt().coerceAtLeast(0)

    /**
     * Seconds per kilometre for an on-foot workout with a distance (run, walk, hike), else null:
     * a pace means nothing for a ride, a swim or a strength session.
     */
    val paceSecondsPerKm: Int?
        get() {
            if (type != TYPE_RUNNING && type != TYPE_WALKING && type != TYPE_HIKING) return null
            val meters = distanceMeters?.takeIf { it >= 100 } ?: return null
            val seconds = (endMillis - startMillis) / 1000.0
            if (seconds <= 0) return null
            return (seconds * 1000.0 / meters).toInt()
        }

    companion object {
        const val TYPE_RUNNING = "running"
        const val TYPE_WALKING = "walking"
        const val TYPE_CYCLING = "cycling"
        const val TYPE_SWIMMING = "swimming"
        const val TYPE_HIKING = "hiking"
        const val TYPE_STRENGTH = "strength"
        const val TYPE_OTHER = "other"
        val TYPES = setOf(
            TYPE_RUNNING, TYPE_WALKING, TYPE_CYCLING, TYPE_SWIMMING, TYPE_HIKING, TYPE_STRENGTH, TYPE_OTHER,
        )

        /**
         * Watch companion apps whose sessions count as « lancées depuis la montre ». Phone-side
         * sources (Google Fit's auto-detected walks, the phone's own step counter) stay out.
         */
        val WATCH_ORIGINS: Set<String> = setOf(
            "com.huami.watch.hmwatchmanager", // Zepp (Amazfit)
            "com.sec.android.app.shealth", // Samsung Health (Galaxy Watch)
            "com.garmin.android.apps.connectmobile", // Garmin Connect
            "com.fitbit.FitbitMobile", // Fitbit
            "fi.polar.polarflow", // Polar Flow
            "com.stt.android.suunto", // Suunto
            "com.coros.coros", // COROS
            "com.huawei.health", // Huawei Health
            "com.withings.wiscale2", // Withings
            "com.google.android.apps.fitness.wear", // Wear OS (Fit on watch)
        )

        private val SOURCE_NAMES: Map<String, String> = mapOf(
            "com.huami.watch.hmwatchmanager" to "Zepp",
            "com.sec.android.app.shealth" to "Samsung Health",
            "com.garmin.android.apps.connectmobile" to "Garmin Connect",
            "com.fitbit.FitbitMobile" to "Fitbit",
            "fi.polar.polarflow" to "Polar Flow",
            "com.stt.android.suunto" to "Suunto",
            "com.coros.coros" to "COROS",
            "com.huawei.health" to "Huawei Health",
            "com.withings.wiscale2" to "Withings",
            "com.google.android.apps.fitness.wear" to "Google Fit",
        )

        /** The companion app's name for the workout's detail (« Source : Zepp »), null when unknown. */
        fun sourceName(packageName: String): String? = SOURCE_NAMES[packageName]
    }
}
