package app.chompass.ui.home

import app.chompass.models.WatchWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StepsBreakdownTest {
    private fun w(type: String, steps: Long?, startMillis: Long = 0L) = WatchWorkout(
        id = type + steps, date = "2026-12-15", startMillis = startMillis, endMillis = startMillis + 60_000L,
        type = type, steps = steps, source = "com.huami.watch.hmwatchmanager",
    )

    @Test
    fun workoutStepsAreAShareOfTheDay() {
        val b = stepsBreakdown(listOf(w(WatchWorkout.TYPE_RUNNING, 3264), w(WatchWorkout.TYPE_WALKING, 1180, 5_000L)), 6482)
        assertEquals(6482L, b.daySteps)
        assertEquals(4444L, b.workoutSteps)
        assertEquals(2038L, b.restSteps)
        assertEquals(50, b.percentOfDay(3264))
        assertEquals(31, b.percentOfDay(b.restSteps))
    }

    @Test
    fun workoutsAreOldestFirstAndOnlyThoseThatCountedSteps() {
        val b = stepsBreakdown(
            listOf(
                w(WatchWorkout.TYPE_WALKING, 300, 9_000L),
                w(WatchWorkout.TYPE_CYCLING, null, 5_000L),
                w(WatchWorkout.TYPE_STRENGTH, 0, 6_000L),
                w(WatchWorkout.TYPE_RUNNING, 400, 1_000L),
            ),
            8_000,
        )
        assertEquals(listOf(WatchWorkout.TYPE_RUNNING, WatchWorkout.TYPE_WALKING), b.workouts.map { it.type })
        assertEquals(700L, b.workoutSteps)
    }

    @Test
    fun theShareNeverExceedsTheDay() {
        val b = stepsBreakdown(listOf(w(WatchWorkout.TYPE_RUNNING, 400), w(WatchWorkout.TYPE_WALKING, 300, 5_000L)), 500)
        assertEquals(500L, b.workoutSteps)
        assertEquals(0L, b.restSteps)
        assertEquals(80, b.percentOfDay(400))
    }

    @Test
    fun nothingNestedWithoutWorkoutSteps() {
        assertTrue(stepsBreakdown(emptyList(), 8_000).workouts.isEmpty())
        assertEquals(8_000L, stepsBreakdown(emptyList(), 8_000).restSteps)
        assertTrue(stepsBreakdown(listOf(w(WatchWorkout.TYPE_STRENGTH, null)), 8_000).workouts.isEmpty())
    }

    @Test
    fun noPercentWithoutADayTotal() {
        val b = stepsBreakdown(listOf(w(WatchWorkout.TYPE_RUNNING, 100)), 0)
        assertEquals(1, b.workouts.size)
        assertEquals(0L, b.workoutSteps)
        assertNull(b.percentOfDay(100))
    }
}
