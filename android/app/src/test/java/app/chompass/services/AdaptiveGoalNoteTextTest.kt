package app.chompass.services

import app.chompass.R
import org.junit.Assert.assertEquals
import org.junit.Test

/** Adaptive Goals messages are worded from string resources, not English literals. */
class AdaptiveGoalNoteTextTest {
    /** Stands in for Context.getString: "<resource id>(args…)". */
    private val strings: (Int, Array<out Any>) -> String = { id, args ->
        "$id(${args.joinToString(",")})"
    }

    @Test
    fun simpleNotes_useTheirOwnString() {
        assertEquals("${R.string.adaptive_note_locked}()", AdaptiveGoalNote.Locked.text(strings))
        assertEquals(
            "${R.string.adaptive_note_raised_to_floor}(1400)",
            AdaptiveGoalNote.RaisedToFloor(1400).text(strings),
        )
    }

    @Test
    fun adjustedFromTrend_addsTheTrendAndTheDayTypeAverage() {
        val note = AdaptiveGoalNote.Adjusted(
            deltaKcal = 120,
            newKcal = 2100,
            fromWeightTrend = true,
            observedWeeklyKg = -0.2,
            targetWeeklyKg = -0.5,
            weeklyAverageKcal = 2050,
        )
        val kg = R.string.adaptive_note_weekly_kg
        assertEquals(
            "${R.string.adaptive_note_adjusted_trend}(+120,2100) " +
                "${R.string.adaptive_note_trend}($kg(-0.2),$kg(-0.5)) " +
                "${R.string.adaptive_note_day_types}(2050)",
            note.text(strings),
        )
    }

    @Test
    fun adjustedFromBurn_hasNoTrendLine() {
        val note = AdaptiveGoalNote.Adjusted(
            deltaKcal = -80,
            newKcal = 1900,
            fromWeightTrend = false,
            observedWeeklyKg = null,
            targetWeeklyKg = null,
            weeklyAverageKcal = null,
        )
        assertEquals("${R.string.adaptive_note_adjusted_burn}(-80,1900)", note.text(strings))
    }
}
