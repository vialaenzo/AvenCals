package app.chompass.services

import app.chompass.R

/**
 * [AdaptiveGoalNote] in the app's language. [strings] resolves a string
 * resource with its format arguments (`Context.getString(id, *args)`), so the
 * service can word it without holding a Context.
 */
fun AdaptiveGoalNote.text(strings: (Int, Array<out Any>) -> String): String = when (this) {
    AdaptiveGoalNote.Locked -> strings(R.string.adaptive_note_locked, arrayOf())
    is AdaptiveGoalNote.RaisedToFloor -> strings(R.string.adaptive_note_raised_to_floor, arrayOf(floorKcal))
    is AdaptiveGoalNote.NeedsMoreData ->
        strings(R.string.adaptive_note_needs_data, arrayOf(weighIns, spanDays, foodDays))
    AdaptiveGoalNote.OnPace -> strings(R.string.adaptive_note_on_pace, arrayOf())
    AdaptiveGoalNote.AtFloor -> strings(R.string.adaptive_note_at_floor, arrayOf())
    AdaptiveGoalNote.AtCeiling -> strings(R.string.adaptive_note_at_ceiling, arrayOf())
    AdaptiveGoalNote.Guardrails -> strings(R.string.adaptive_note_guardrails, arrayOf())
    is AdaptiveGoalNote.Adjusted -> buildList {
        val signed = if (deltaKcal > 0) "+$deltaKcal" else deltaKcal.toString()
        add(
            strings(
                if (fromWeightTrend) R.string.adaptive_note_adjusted_trend else R.string.adaptive_note_adjusted_burn,
                arrayOf(signed, newKcal),
            ),
        )
        if (observedWeeklyKg != null && targetWeeklyKg != null) {
            add(
                strings(
                    R.string.adaptive_note_trend,
                    arrayOf(
                        strings(R.string.adaptive_note_weekly_kg, arrayOf(observedWeeklyKg)),
                        strings(R.string.adaptive_note_weekly_kg, arrayOf(targetWeeklyKg)),
                    ),
                ),
            )
        }
        weeklyAverageKcal?.let { add(strings(R.string.adaptive_note_day_types, arrayOf(it))) }
    }.joinToString(" ")
}
