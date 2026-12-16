package app.chompass.ui.home

import app.chompass.models.WatchWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutStepsShareTest {
    private fun w(type: String, steps: Long?) = WatchWorkout(
        id = type + steps, date = "2026-12-15", startMillis = 0L, endMillis = 60_000L,
        type = type, steps = steps, source = "com.huami.watch.hmwatchmanager",
    )

    @Test
    fun oneRunNamesItsType() {
        assertEquals(
            WorkoutStepsShare(2283, WatchWorkout.TYPE_RUNNING),
            workoutStepsShare(listOf(w(WatchWorkout.TYPE_RUNNING, 2283)), 12_969),
        )
    }

    @Test
    fun mixedTypesAreWorkoutsAndTheShareNeverExceedsTheDay() {
        assertEquals(
            WorkoutStepsShare(500, null),
            workoutStepsShare(listOf(w(WatchWorkout.TYPE_RUNNING, 400), w(WatchWorkout.TYPE_WALKING, 300)), 500),
        )
    }

    @Test
    fun nothingWithoutWorkoutSteps() {
        assertNull(workoutStepsShare(emptyList(), 8_000))
        assertNull(workoutStepsShare(listOf(w(WatchWorkout.TYPE_STRENGTH, null)), 8_000))
        assertNull(workoutStepsShare(listOf(w(WatchWorkout.TYPE_RUNNING, 100)), 0))
    }
}
