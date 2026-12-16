package app.chompass.ui.review

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.chompass.R
import app.chompass.models.LocaleFormat
import app.chompass.models.UnitFormat
import app.chompass.models.WeeklyReview
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** One line of a review section: label and value, with a detail line under them. */
internal data class ReviewRow(val label: String, val value: String, val detail: String? = null)

internal data class ReviewSection(@StringRes val titleRes: Int, val rows: List<ReviewRow>)

private const val SEP = " · "

private fun weight(kg: Double, metric: Boolean) = UnitFormat.weight(kg, metric, LocaleFormat.displayLocale())

private fun weightDelta(kg: Double, metric: Boolean): String {
    val v = if (metric) kg else UnitFormat.kgToLbs(kg)
    return UnitFormat.signedDelta(v, LocaleFormat.displayLocale()).replace("-", "−") + if (metric) " kg" else " lbs"
}

private fun signedInt(v: Int): String = when {
    v > 0 -> "+" + LocaleFormat.integer(v)
    v < 0 -> "−" + LocaleFormat.integer(abs(v))
    else -> "0"
}

private fun clock(minutes: Int): String {
    val m = ((minutes % 1440) + 1440) % 1440
    return "%02d:%02d".format(m / 60, m % 60)
}

private fun shortDay(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE d MMM", LocaleFormat.displayLocale()))

@Composable
private fun hm(minutes: Int): String = stringResource(R.string.review_duration_hm, minutes / 60, minutes % 60)

/** The review's sections with only the lines that have data; empty sections are left out. */
@Composable
internal fun reviewSections(review: WeeklyReview, metric: Boolean): List<ReviewSection> = listOf(
    ReviewSection(R.string.review_section_body, bodyRows(review, metric)),
    ReviewSection(R.string.review_section_food, foodRows(review, metric)),
    ReviewSection(R.string.review_section_activity, activityRows(review, metric)),
    ReviewSection(R.string.review_section_recovery, recoveryRows(review)),
    ReviewSection(R.string.review_section_goals, goalRows(review)),
).filter { it.rows.isNotEmpty() || (it.titleRes == R.string.review_section_body && review.body.photoDate != null) }

@Composable
private fun bodyRows(review: WeeklyReview, metric: Boolean): List<ReviewRow> {
    val b = review.body
    val rows = mutableListOf<ReviewRow>()
    b.weightKg?.let { kg ->
        val parts = listOfNotNull(
            b.previousWeightKg?.let { stringResource(R.string.review_vs_last_monday, weightDelta(kg - it, metric)) },
            b.fourWeeksWeightKg?.let { stringResource(R.string.review_in_four_weeks, weightDelta(kg - it, metric)) },
            b.weightDate?.takeIf { it != review.monday }?.let { stringResource(R.string.review_weighed_on, shortDay(it)) },
        )
        rows += ReviewRow(stringResource(R.string.review_weight), weight(kg, metric), parts.joinToString(SEP).ifEmpty { null })
        b.goalWeightKg?.let { goal ->
            val pace = b.targetWeeklyKg?.takeIf { it != 0.0 }?.let { stringResource(R.string.review_chosen_pace, weightDelta(it, metric)) }
            val left = stringResource(R.string.review_left_to_goal, weight(abs(kg - goal), metric))
            rows += ReviewRow(stringResource(R.string.review_goal_weight), weight(goal, metric), listOfNotNull(left, pace).joinToString(SEP))
        }
    }
    b.bodyFatPct?.let { pct ->
        val detail = listOfNotNull(
            b.fatMassKg?.let { weight(it, metric) },
            if (b.fatMassKg != null && b.previousFatMassKg != null) {
                stringResource(R.string.review_vs_last_monday, weightDelta(b.fatMassKg - b.previousFatMassKg, metric))
            } else null,
        ).joinToString(SEP)
        rows += ReviewRow(stringResource(R.string.review_body_fat), UnitFormat.percent(pct, LocaleFormat.displayLocale()), detail.ifEmpty { null })
    }
    b.leanMassKg?.let { lean ->
        val detail = listOfNotNull(
            b.previousLeanMassKg?.let { stringResource(R.string.review_vs_last_monday, weightDelta(lean - it, metric)) },
            stringResource(if (b.leanMassMeasured) R.string.review_lean_measured else R.string.review_lean_derived),
        ).joinToString(SEP)
        rows += ReviewRow(stringResource(R.string.review_lean_mass), weight(lean, metric), detail)
    }
    b.bodyWaterKg?.let { rows += ReviewRow(stringResource(R.string.review_body_water), weight(it, metric)) }
    b.boneMassKg?.let { rows += ReviewRow(stringResource(R.string.review_bone_mass), weight(it, metric)) }
    if (b.bmrAppKcal != null || b.bmrScaleKcal != null) {
        val app = b.bmrAppKcal
        val scale = b.bmrScaleKcal
        rows += if (app != null) {
            ReviewRow(
                stringResource(R.string.review_bmr),
                stringResource(R.string.review_kcal, LocaleFormat.integer(app)),
                listOfNotNull(
                    stringResource(R.string.review_bmr_app),
                    scale?.let { stringResource(R.string.review_bmr_scale, LocaleFormat.integer(it)) },
                ).joinToString(SEP),
            )
        } else {
            ReviewRow(stringResource(R.string.review_bmr), stringResource(R.string.review_kcal, LocaleFormat.integer(scale!!)), stringResource(R.string.review_bmr_scale_only))
        }
    }
    return rows
}

@Composable
private fun foodRows(review: WeeklyReview, metric: Boolean): List<ReviewRow> {
    val f = review.food
    val rows = mutableListOf<ReviewRow>()
    f.avgKcal?.let { kcal ->
        val detail = listOfNotNull(
            f.avgTargetKcal?.let { stringResource(R.string.review_target, stringResource(R.string.review_kcal, LocaleFormat.integer(it))) },
            pluralStringResource(R.plurals.review_days_in_target, f.daysInTarget, f.daysInTarget, f.daysLogged),
        ).joinToString(SEP)
        rows += ReviewRow(stringResource(R.string.review_calories), stringResource(R.string.review_per_day, stringResource(R.string.review_kcal, LocaleFormat.integer(kcal))), detail)
    }
    if (f.daysLogged > 0 || f.daysUntracked > 0) {
        rows += ReviewRow(
            stringResource(R.string.review_days_logged),
            stringResource(R.string.review_x_of_7, f.daysLogged),
            f.daysUntracked.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.review_days_untracked, it, it) },
        )
    }
    f.proteinAvgG?.let { g ->
        val detail = listOfNotNull(
            f.proteinPerKg?.let { stringResource(R.string.review_g_per_kg, LocaleFormat.decimal(it, 1)) },
            f.proteinTargetG?.let { pluralStringResource(R.plurals.review_protein_target, f.proteinDaysHit, it, f.proteinDaysHit) },
        ).joinToString(SEP)
        rows += ReviewRow(stringResource(R.string.review_protein), stringResource(R.string.review_g_per_day, g), detail.ifEmpty { null })
    }
    f.carbsAvgG?.let { g ->
        rows += ReviewRow(stringResource(R.string.review_carbs), stringResource(R.string.review_g_per_day, g), f.carbsTargetG?.let { stringResource(R.string.review_target, stringResource(R.string.review_grams, it)) })
    }
    f.fatAvgG?.let { g ->
        rows += ReviewRow(stringResource(R.string.review_fat), stringResource(R.string.review_g_per_day, g), f.fatTargetG?.let { stringResource(R.string.review_target, stringResource(R.string.review_grams, it)) })
    }
    f.fiberAvgG?.let { rows += ReviewRow(stringResource(R.string.review_fiber), stringResource(R.string.review_per_day, LocaleFormat.decimal(it, 1) + " g")) }
    f.highestDay?.let { rows += ReviewRow(stringResource(R.string.review_highest_day), stringResource(R.string.review_kcal, LocaleFormat.integer(it.kcal)), shortDay(it.date)) }
    f.lowestDay?.let { rows += ReviewRow(stringResource(R.string.review_lowest_day), stringResource(R.string.review_kcal, LocaleFormat.integer(it.kcal)), shortDay(it.date)) }
    f.energyBalanceKcal?.let { balance ->
        val b = review.body
        val real = if (b.weightKg != null && b.previousWeightKg != null) stringResource(R.string.review_real_change, weightDelta(b.weightKg - b.previousWeightKg, metric)) else null
        val detail = listOfNotNull(f.theoreticalChangeKg?.let { stringResource(R.string.review_theoretical_change, weightDelta(it, metric)) }, real).joinToString(SEP)
        rows += ReviewRow(stringResource(R.string.review_energy_balance), stringResource(R.string.review_kcal, signedInt(balance)), detail.ifEmpty { null })
    }
    f.caffeineAvgMg?.let { rows += ReviewRow(stringResource(R.string.review_caffeine), stringResource(R.string.review_per_day, "$it mg")) }
    f.nicotineAvgCount?.let { rows += ReviewRow(stringResource(R.string.review_nicotine), stringResource(R.string.review_per_day, LocaleFormat.decimal(it, 1))) }
    return rows
}

@Composable
private fun activityRows(review: WeeklyReview, metric: Boolean): List<ReviewRow> {
    val a = review.activity
    val rows = mutableListOf<ReviewRow>()
    a.stepsAvg?.let { avg ->
        val detail = listOfNotNull(
            a.stepsTotal?.let { stringResource(R.string.review_total, LocaleFormat.integer(it)) },
            a.previousStepsAvg?.let { stringResource(R.string.review_vs_previous_week, signedInt(avg - it)) },
            a.stepGoal?.let { pluralStringResource(R.plurals.review_days_over_goal, a.daysOverStepGoal, a.daysOverStepGoal, LocaleFormat.integer(it)) },
        ).joinToString(SEP)
        rows += ReviewRow(stringResource(R.string.review_steps), stringResource(R.string.review_per_day, LocaleFormat.integer(avg)), detail.ifEmpty { null })
    }
    a.activeAvgKcal?.let { kcal ->
        rows += ReviewRow(
            stringResource(R.string.review_active),
            stringResource(R.string.review_per_day, stringResource(R.string.review_kcal, LocaleFormat.integer(kcal))),
            a.previousActiveAvgKcal?.let { stringResource(R.string.review_vs_previous_week, signedInt(kcal - it)) },
        )
    }
    val w = a.workouts
    if (w.count > 0) {
        val detail = listOfNotNull(
            stringResource(R.string.review_minutes, w.durationMin),
            w.distanceM.takeIf { it > 0 }?.let { UnitFormat.distance(it, metric, LocaleFormat.displayLocale()) },
            w.activeKcal.takeIf { it > 0 }?.let { stringResource(R.string.review_kcal, LocaleFormat.integer(it)) },
            w.avgRunPaceSecPerKm?.let { avg ->
                val best = w.bestRunPaceSecPerKm?.takeIf { it < avg }?.let { stringResource(R.string.review_best_pace, UnitFormat.pace(it, metric)) }
                listOfNotNull(stringResource(R.string.review_run_pace, UnitFormat.pace(avg, metric)), best).joinToString(" ")
            },
            w.avgHeartRate?.let { stringResource(R.string.watch_workout_heart_rate_avg, it) },
        ).joinToString(SEP)
        rows += ReviewRow(stringResource(R.string.review_watch_workouts), LocaleFormat.integer(w.count), detail)
    }
    if (a.openGymCount > 0) {
        rows += ReviewRow(
            stringResource(R.string.review_opengym),
            LocaleFormat.integer(a.openGymCount),
            a.openGymKcal.takeIf { it > 0 }?.let { stringResource(R.string.review_kcal, LocaleFormat.integer(it)) },
        )
    }
    return rows
}

@Composable
private fun recoveryRows(review: WeeklyReview): List<ReviewRow> {
    val r = review.recovery
    val rows = mutableListOf<ReviewRow>()
    r.sleepAvgMin?.let { min ->
        val detail = listOfNotNull(
            r.previousSleepAvgMin?.let { stringResource(R.string.review_vs_previous_week, signedInt(min - it) + " min") },
            r.bedtimeAvgMin?.let { stringResource(R.string.review_bedtime, clock(it)) },
            r.wakeAvgMin?.let { stringResource(R.string.review_wake, clock(it)) },
        ).joinToString(SEP)
        rows += ReviewRow(stringResource(R.string.review_sleep), hm(min), detail.ifEmpty { null })
    }
    r.restingHrAvg?.let { bpm ->
        rows += ReviewRow(
            stringResource(R.string.review_resting_hr),
            "$bpm bpm",
            r.previousRestingHrAvg?.let { stringResource(R.string.review_vs_previous_week, signedInt(bpm - it)) },
        )
    }
    return rows
}

@Composable
private fun goalRows(review: WeeklyReview): List<ReviewRow> {
    val g = review.goals
    val rows = mutableListOf<ReviewRow>()
    g.caloriesAfter?.let { after ->
        val before = g.caloriesBefore
        val change = if (before != null && before != after) {
            stringResource(R.string.review_goal_changed, stringResource(R.string.review_kcal, LocaleFormat.integer(before)))
        } else {
            stringResource(R.string.review_goal_unchanged)
        }
        rows += ReviewRow(
            stringResource(R.string.review_calorie_goal),
            stringResource(R.string.review_kcal, LocaleFormat.integer(after)),
            listOfNotNull(change, g.adjustmentReason).joinToString("\n"),
        )
    }
    if (g.proteinG != null || g.carbsG != null || g.fatG != null) {
        rows += ReviewRow(
            stringResource(R.string.review_macro_goals),
            stringResource(R.string.review_macros_value, g.proteinG ?: 0, g.carbsG ?: 0, g.fatG ?: 0),
        )
    }
    g.streakDays?.let { rows += ReviewRow(stringResource(R.string.review_streak), pluralStringResource(R.plurals.review_days, it, it)) }
    return rows
}
