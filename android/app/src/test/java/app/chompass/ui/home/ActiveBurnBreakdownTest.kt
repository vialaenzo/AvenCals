package app.chompass.ui.home

import app.chompass.models.ManualActiveEntry
import app.chompass.models.WatchWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ActiveBurnBreakdownTest {
    private fun entry(kcal: Int) = ManualActiveEntry(date = "2026-12-21", name = "Upper Force", calories = kcal)

    private fun workout(kcal: Int?) = WatchWorkout(
        id = "w$kcal",
        date = "2026-12-21",
        startMillis = 0L,
        endMillis = 1_200_000L,
        type = WatchWorkout.TYPE_RUNNING,
        activeKcal = kcal,
        source = "com.huami.watch.hmwatchmanager",
    )

    @Test
    fun totalIsAddedPlusMeasured() {
        val burn = activeBurnBreakdown(listOf(entry(215)), 325, listOf(workout(180)))
        assertEquals(215, burn.addedKcal)
        assertEquals(325, burn.measuredKcal)
        assertEquals(540, burn.totalKcal)
    }

    @Test
    fun watchWorkoutsAreAShareOfTheMeasuredBurn() {
        val burn = activeBurnBreakdown(emptyList(), 325, listOf(workout(180), workout(45)))
        assertEquals(325, burn.totalKcal)
        assertEquals(100, burn.restKcal)
    }

    @Test
    fun workoutsPastTheDayTotalLeaveNoRest() {
        val burn = activeBurnBreakdown(emptyList(), 200, listOf(workout(180), workout(45)))
        assertEquals(200, burn.totalKcal)
        assertEquals(0, burn.restKcal)
    }

    @Test
    fun withoutEnergyReadTheTotalIsTheAddedBurns() {
        val burn = activeBurnBreakdown(listOf(entry(215), entry(60)), 0, listOf(workout(null)))
        assertEquals(275, burn.totalKcal)
        assertEquals(0, burn.measuredKcal)
        assertEquals(0, burn.restKcal)
    }

    @Test
    fun withoutWorkoutsTheRestIsTheWholeMeasuredBurn() {
        val burn = activeBurnBreakdown(emptyList(), 310, emptyList())
        assertEquals(310, burn.restKcal)
        assertEquals(310, burn.totalKcal)
    }

    @Test
    fun everyWatchOriginHasADisplayName() {
        WatchWorkout.WATCH_ORIGINS.forEach { assertNotNull(it, WatchWorkout.sourceName(it)) }
        assertEquals("Zepp", WatchWorkout.sourceName("com.huami.watch.hmwatchmanager"))
        assertEquals(null, WatchWorkout.sourceName("com.example.unknown"))
    }
}
