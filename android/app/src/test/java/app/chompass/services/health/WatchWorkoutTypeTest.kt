package app.chompass.services.health

import androidx.health.connect.client.records.ExerciseSessionRecord
import app.chompass.models.UnitFormat
import app.chompass.models.WatchWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class WatchWorkoutTypeTest {
    @Test
    fun exerciseTypesMapToDisplayKeys() {
        assertEquals(WatchWorkout.TYPE_RUNNING, workoutTypeKey(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING))
        assertEquals(WatchWorkout.TYPE_RUNNING, workoutTypeKey(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL))
        assertEquals(WatchWorkout.TYPE_WALKING, workoutTypeKey(ExerciseSessionRecord.EXERCISE_TYPE_WALKING))
        assertEquals(WatchWorkout.TYPE_CYCLING, workoutTypeKey(ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY))
        assertEquals(WatchWorkout.TYPE_SWIMMING, workoutTypeKey(ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL))
        assertEquals(WatchWorkout.TYPE_STRENGTH, workoutTypeKey(ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING))
        assertEquals(WatchWorkout.TYPE_OTHER, workoutTypeKey(ExerciseSessionRecord.EXERCISE_TYPE_YOGA))
    }

    @Test
    fun zeppCountsAsAWatchAndPhoneSourcesDoNot() {
        assertTrue("com.huami.watch.hmwatchmanager" in WatchWorkout.WATCH_ORIGINS)
        // Google Fit's auto-detected walks stay out (« celles de la montre » only).
        assertTrue("com.google.android.apps.fitness" !in WatchWorkout.WATCH_ORIGINS)
    }

    @Test
    fun distanceFollowsTheUnitSystem() {
        assertEquals("2,5 km", UnitFormat.distance(2512, useMetric = true, locale = Locale.FRANCE))
        assertEquals("1.6 mi", UnitFormat.distance(2512, useMetric = false, locale = Locale.US))
    }

    @Test
    fun paceOnlyForOnFootWorkoutsWithADistance() {
        val run = WatchWorkout(
            id = "r", date = "2026-12-14", startMillis = 0L, endMillis = 16 * 60_000L,
            type = WatchWorkout.TYPE_RUNNING, distanceMeters = 2512, source = "z",
        )
        // 960 s over 2.512 km.
        assertEquals(382, run.paceSecondsPerKm)
        assertEquals("6:22 /km", UnitFormat.pace(382, useMetric = true))
        assertEquals("10:14 /mi", UnitFormat.pace(382, useMetric = false))
        assertEquals(null, run.copy(type = WatchWorkout.TYPE_CYCLING).paceSecondsPerKm)
        assertEquals(null, run.copy(distanceMeters = null).paceSecondsPerKm)
    }
}
