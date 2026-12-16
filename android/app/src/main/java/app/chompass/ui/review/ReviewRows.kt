package app.chompass.ui.review

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.chompass.R
import app.chompass.models.LocaleFormat
import app.chompass.models.UnitFormat
import app.chompass.models.WeeklyReview
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.theme.AvenTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/** One row of a list group: icon bubble, label with a detail line, value on the right. */
internal data class ReviewRow(
    val icon: ImageVector,
    val tint: Color?,
    val label: String,
    val value: String?,
    val detail: String? = null,
)

internal const val SEP = " · "

internal fun weight(kg: Double, metric: Boolean) = UnitFormat.weight(kg, metric, LocaleFormat.displayLocale())

/** A weight change with its sign, « −0,6 kg » / « +1.3 lbs ». */
internal fun weightDelta(kg: Double, metric: Boolean): String {
    val v = if (metric) kg else UnitFormat.kgToLbs(kg)
    return UnitFormat.signedDelta(v, LocaleFormat.displayLocale()).replace("-", "−") + if (metric) " kg" else " lbs"
}

internal fun signedInt(v: Int): String = when {
    v > 0 -> "+" + LocaleFormat.integer(v)
    v < 0 -> "−" + LocaleFormat.integer(abs(v))
    else -> "0"
}

private fun clock(minutes: Int): String {
    val m = ((minutes % 1440) + 1440) % 1440
    return "%02d:%02d".format(m / 60, m % 60)
}

/** « mar. 15 déc. » */
internal fun shortDay(iso: String): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE d MMM", LocaleFormat.displayLocale()))

@Composable
internal fun hm(minutes: Int): String = stringResource(R.string.review_duration_hm, minutes / 60, minutes % 60)

/** Sleep and resting heart rate, when the watch writes them. */
@Composable
internal fun recoveryRows(review: WeeklyReview): List<ReviewRow> {
    val r = review.recovery
    val rows = mutableListOf<ReviewRow>()
    r.sleepAvgMin?.let { min ->
        val detail = listOfNotNull(
            r.previousSleepAvgMin?.let { stringResource(R.string.review_vs_previous_week, signedInt(min - it) + " min") },
            r.bedtimeAvgMin?.let { stringResource(R.string.review_bedtime, clock(it)) },
            r.wakeAvgMin?.let { stringResource(R.string.review_wake, clock(it)) },
        ).joinToString(SEP)
        rows += ReviewRow(AvenIcons.Filled.Bedtime, null, stringResource(R.string.review_sleep), hm(min), detail.ifEmpty { null })
    }
    r.restingHrAvg?.let { bpm ->
        rows += ReviewRow(
            AvenIcons.Outlined.MonitorHeart,
            null,
            stringResource(R.string.review_resting_hr),
            "$bpm bpm",
            r.previousRestingHrAvg?.let { stringResource(R.string.review_vs_previous_week, signedInt(bpm - it)) },
        )
    }
    return rows
}

/** This week's calorie target change and its reason, the macro targets and the streak. */
@Composable
internal fun goalRows(review: WeeklyReview): List<ReviewRow> {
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
            AvenIcons.Outlined.Tune,
            null,
            stringResource(R.string.review_calorie_goal),
            stringResource(R.string.review_kcal, LocaleFormat.integer(after)),
            listOfNotNull(change, g.adjustmentReason).joinToString(SEP),
        )
    }
    if (g.proteinG != null || g.carbsG != null || g.fatG != null) {
        rows += ReviewRow(
            AvenIcons.Filled.PieChart,
            null,
            stringResource(R.string.review_macro_goals),
            null,
            stringResource(R.string.review_macros_value, g.proteinG ?: 0, g.carbsG ?: 0, g.fatG ?: 0),
        )
    }
    g.streakDays?.let {
        rows += ReviewRow(
            AvenIcons.Outlined.LocalFireDepartment,
            AvenTheme.colors.kcal,
            stringResource(R.string.review_streak),
            pluralStringResource(R.plurals.review_days, it, it),
            stringResource(R.string.review_streak_until, dayMonth(review.weekEnd)),
        )
    }
    return rows
}
