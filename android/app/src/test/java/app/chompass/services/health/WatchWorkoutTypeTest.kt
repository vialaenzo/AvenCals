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
}
