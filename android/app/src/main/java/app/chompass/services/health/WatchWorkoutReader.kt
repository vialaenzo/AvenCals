package app.chompass.services.health

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.chompass.models.WatchWorkout
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Reads the workouts started on a watch (AvenCals): exercise sessions written by a watch
 * companion app ([WatchWorkout.WATCH_ORIGINS]), each with the active kcal, steps and distance
 * Health Connect counts inside it.
 *
 * The per-session figures come from an aggregate over the session's interval **without** an
 * origin filter, so Health Connect applies the same source priority as the day totals: the
 * session is a slice of those totals, never a second count.
 */
internal class WatchWorkoutReader(
    private val client: () -> HealthConnectClient?,
    private val granted: suspend () -> Set<String>,
    private val stepsRead: String,
    private val exerciseRead: String,
    private val distanceRead: String,
    private val heartRateRead: String,
    private val hasEnergyRead: suspend () -> Boolean,
) {
    /**
     * Watch workouts that started in [[from], [to]), oldest first. Null without the exercise
     * permission or when Health Connect refuses the read (app in the background).
     */
    suspend fun read(
        from: Instant,
        to: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
        origins: Set<String> = WatchWorkout.WATCH_ORIGINS,
    ): List<WatchWorkout>? {
        val c = client() ?: return null
        val g = granted()
        if (exerciseRead !in g) return null
        val sessions = mutableListOf<ExerciseSessionRecord>()
        var pageToken: String? = null
        do {
            val response = runCatching {
                c.readRecords(
                    ReadRecordsRequest(
                        recordType = ExerciseSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(from, to),
                        dataOriginFilter = origins.map { DataOrigin(it) }.toSet(),
                        pageToken = pageToken,
                    ),
                )
            }.getOrNull() ?: return null
            sessions += response.records
            pageToken = response.pageToken
        } while (pageToken != null)

        val withEnergy = hasEnergyRead()
        val withSteps = stepsRead in g
        val withDistance = distanceRead in g
        val withHeartRate = heartRateRead in g
        return sessions
            .filter { it.endTime.isAfter(it.startTime) }
            .sortedBy { it.startTime }
            .map { s ->
                val metrics = buildSet<AggregateMetric<*>> {
                    if (withEnergy) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
                    if (withSteps) add(StepsRecord.COUNT_TOTAL)
                    if (withDistance) add(DistanceRecord.DISTANCE_TOTAL)
                    // Heart rate is not a share of any total: the session's own samples.
                    if (withHeartRate) {
                        add(HeartRateRecord.BPM_AVG)
                        add(HeartRateRecord.BPM_MAX)
                    }
                }
                val totals = if (metrics.isEmpty()) {
                    null
                } else {
                    runCatching {
                        c.aggregate(
                            AggregateRequest(
                                metrics = metrics,
                                timeRangeFilter = TimeRangeFilter.between(s.startTime, s.endTime),
                            ),
                        )
                    }.getOrNull()
                }
                WatchWorkout(
                    id = s.metadata.id,
                    date = s.startTime.atZone(zone).toLocalDate().toString(),
                    startMillis = s.startTime.toEpochMilli(),
                    endMillis = s.endTime.toEpochMilli(),
                    type = workoutTypeKey(s.exerciseType),
                    title = s.title?.trim()?.takeIf { it.isNotEmpty() },
                    activeKcal = if (withEnergy) {
                        totals?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
                            ?.inKilocalories?.roundToInt()?.coerceAtLeast(0) ?: 0
                    } else {
                        null
                    },
                    steps = if (withSteps) totals?.get(StepsRecord.COUNT_TOTAL) ?: 0L else null,
                    distanceMeters = if (withDistance) {
                        totals?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters?.roundToInt()?.takeIf { it > 0 }
                    } else {
                        null
                    },
                    avgHeartRate = if (withHeartRate) totals?.get(HeartRateRecord.BPM_AVG)?.toInt()?.takeIf { it > 0 } else null,
                    maxHeartRate = if (withHeartRate) totals?.get(HeartRateRecord.BPM_MAX)?.toInt()?.takeIf { it > 0 } else null,
                    source = s.metadata.dataOrigin.packageName,
                )
            }
    }
}

/** Health Connect exercise type → [WatchWorkout] type key (localized on display). */
internal fun workoutTypeKey(exerciseType: Int): String = when (exerciseType) {
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
    -> WatchWorkout.TYPE_RUNNING
    ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> WatchWorkout.TYPE_WALKING
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY,
    -> WatchWorkout.TYPE_CYCLING
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
    -> WatchWorkout.TYPE_SWIMMING
    ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> WatchWorkout.TYPE_HIKING
    ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
    ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
    ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS,
    -> WatchWorkout.TYPE_STRENGTH
    else -> WatchWorkout.TYPE_OTHER
}
