package app.chompass.ui.review

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.LocaleFormat
import app.chompass.models.UnitFormat
import app.chompass.models.WatchWorkout
import app.chompass.models.WeeklyReview
import app.chompass.services.ProgressPhotoStore
import app.chompass.services.review.WeeklyReviewCalculator
import app.chompass.ui.components.AvenBadge
import app.chompass.ui.components.AvenBadgeTone
import app.chompass.ui.components.AvenTrackerBar
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.components.rememberHatchBrush
import app.chompass.ui.home.HomeHairline
import app.chompass.ui.home.HomeMacroLine
import app.chompass.ui.home.HomeMacroLineRow
import app.chompass.ui.home.homeCard
import app.chompass.ui.home.workoutTypeLabel
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.CapsuleShape
import app.chompass.ui.theme.tabular
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The groups of the Bilan tab, from the « AvenCals prototype mobile » mockup.

private val DeltaIconSize = 14.dp

/**
 * A change against the week (or Monday) before: an arrow and the absolute value, `success` when
 * it goes the good way, `warning` when not, muted « = » when it is under [flat].
 */
@Composable
private fun Delta(value: Double, text: String, goodWhenDown: Boolean, flat: Double) {
    val colors = AvenTheme.colors
    val isFlat = abs(value) < flat
    val good = if (goodWhenDown) value <= 0 else value >= 0
    val tint = when {
        isFlat -> colors.onSurfaceVariant
        good -> colors.success
        else -> colors.warning
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (!isFlat) {
            Icon(
                if (value < 0) AvenIcons.Filled.ArrowDownward else AvenIcons.Filled.ArrowUpward,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(DeltaIconSize),
            )
        }
        Text(if (isFlat) "=" else text, style = AvenType.caption.tabular(), color = tint, maxLines = 1)
    }
}

private fun absWeight(kg: Double, metric: Boolean): String {
    val v = abs(if (metric) kg else UnitFormat.kgToLbs(kg))
    return LocaleFormat.decimal(v, 1) + if (metric) " kg" else " lbs"
}

@Composable
private fun GroupHeader(@StringRes title: Int, trailing: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = AvenSpace.s4, end = AvenSpace.s4, top = AvenSpace.s12),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            stringResource(title),
            style = AvenType.titleSection,
            color = AvenTheme.colors.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (trailing != null) {
            Text(trailing, style = AvenType.caption.tabular(), color = AvenTheme.colors.onSurfaceVariant, maxLines = 1)
        }
    }
}

/** 36 dp bubble of a row's tone at 18 % (mockup `A.trackRow`), primary when [tint] is null. */
@Composable
private fun Bubble(icon: ImageVector, tint: Color?) {
    val color = tint ?: AvenTheme.colors.primary
    Box(
        Modifier
            .size(36.dp)
            .clip(CapsuleShape)
            .background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    }
}

/** List card of the Home groups: rows split by hairlines. */
@Composable
private fun ListCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .homeCard(AvenTheme.colors.surfaceContainerLow),
        content = content,
    )
}

@Composable
private fun ListRow(icon: ImageVector, tint: Color?, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s12),
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Bubble(icon, tint)
        content()
    }
}

@Composable
private fun RowScope.RowTexts(label: String, detail: String?) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = AvenType.body, color = AvenTheme.colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (detail != null) Text(detail, style = AvenType.caption.tabular(), color = AvenTheme.colors.onSurfaceVariant)
    }
}

/** A group of plain rows (recovery, goals). */
@Composable
internal fun RowsGroup(@StringRes title: Int, rows: List<ReviewRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        GroupHeader(title)
        ListCard {
            rows.forEachIndexed { i, row ->
                if (i > 0) HomeHairline()
                ListRow(row.icon, row.tint) {
                    RowTexts(row.label, row.detail)
                    row.value?.let { Text(it, style = AvenType.numSm, color = AvenTheme.colors.onSurface, maxLines = 1) }
                }
            }
        }
    }
}

// -- Weigh-in -------------------------------------------------------------------------------

/**
 * The Monday's weigh-in in large, the pace chip and the change over 1 and 4 weeks, the bar from
 * the first weigh-in to the goal weight, and the curve of the last Mondays ([history] starts
 * with this review, older ones after).
 */
@Composable
internal fun WeightHero(review: WeeklyReview, history: List<WeeklyReview>, metric: Boolean) {
    val colors = AvenTheme.colors
    val b = review.body
    val kg = b.weightKg
    ChompassSurface(Modifier.fillMaxWidth(), padding = AvenSpace.s20) {
        if (kg == null) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                Icon(AvenIcons.Outlined.MonitorWeight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(32.dp))
                Text(stringResource(R.string.review_no_weigh_in_title), style = AvenType.body, color = colors.onSurface)
                Text(stringResource(R.string.review_no_weigh_in_text), style = AvenType.caption, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            return@ChompassSurface
        }
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    b.weightDate?.let {
                        Text(stringResource(R.string.review_weigh_in_of, shortDay(it)), style = AvenType.caption, color = colors.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(LocaleFormat.decimal(if (metric) kg else UnitFormat.kgToLbs(kg), 1), style = AvenType.numHero, color = colors.onSurface)
                        Text(if (metric) "kg" else "lbs", style = AvenType.bodyLg, color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val previous = b.previousWeightKg
                    val pace = previous?.let { WeeklyReviewCalculator.paceDiff(kg - it, b.targetWeeklyKg) }
                    if (pace != null) {
                        AvenBadge(
                            stringResource(
                                when (pace) {
                                    0 -> R.string.review_pace_on
                                    1 -> R.string.review_pace_faster
                                    else -> R.string.review_pace_slower
                                },
                            ),
                            tone = if (pace >= 0) AvenBadgeTone.Ok else AvenBadgeTone.Warn,
                            icon = null,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12)) {
                        val down = (b.targetWeeklyKg ?: -1.0) <= 0
                        previous?.let { p ->
                            Column(horizontalAlignment = Alignment.End) {
                                Text(stringResource(R.string.review_one_week), style = AvenType.caption, color = colors.onSurfaceVariant)
                                Delta(kg - p, absWeight(kg - p, metric), goodWhenDown = down, flat = 0.05)
                            }
                        }
                        b.fourWeeksWeightKg?.let { p ->
                            Column(horizontalAlignment = Alignment.End) {
                                Text(stringResource(R.string.review_four_weeks), style = AvenType.caption, color = colors.onSurfaceVariant)
                                Delta(kg - p, absWeight(kg - p, metric), goodWhenDown = down, flat = 0.05)
                            }
                        }
                    }
                }
            }
            val goal = b.goalWeightKg
            val start = b.startWeightKg
            if (goal != null) {
                Column(Modifier.padding(top = AvenSpace.s16), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (start != null && abs(start - goal) > 0.05) {
                        AvenTrackerBar(progress = ((start - kg) / (start - goal)).toFloat().coerceIn(0f, 1f), color = colors.primary)
                    }
                    Row(Modifier.fillMaxWidth()) {
                        if (start != null) Text(stringResource(R.string.review_goal_start, weight(start, metric)), style = AvenType.caption.tabular(), color = colors.onSurfaceVariant)
                        Text(
                            stringResource(R.string.review_left_to_goal, weight(abs(kg - goal), metric)),
                            style = AvenType.caption.tabular(),
                            color = colors.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        Text(stringResource(R.string.review_goal_end, weight(goal, metric)), style = AvenType.caption.tabular(), color = colors.onSurfaceVariant)
                    }
                }
            }
            val points = history.take(9).mapNotNull { r -> r.body.weightKg?.let { LocalDate.parse(r.monday) to it } }.reversed()
            if (points.size >= 2) MondayCurve(points, metric)
        }
    }
}

/** The weigh-ins of the last Mondays as a line, the newest point larger. */
@Composable
private fun MondayCurve(points: List<Pair<LocalDate, Double>>, metric: Boolean) {
    val colors = AvenTheme.colors
    val values = points.map { if (metric) it.second else UnitFormat.kgToLbs(it.second) }
    val lo = values.min()
    val hi = values.max()
    val first = points.first().first
    val weeks = ((points.last().first.toEpochDay() - first.toEpochDay()) / 7).toInt().coerceAtLeast(1)
    val line = colors.primary
    val ring = colors.surfaceContainer
    val description = stringResource(R.string.review_curve_description, points.size)
    Column(Modifier.padding(top = AvenSpace.s12)) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.height(64.dp).padding(end = AvenSpace.s8), verticalArrangement = Arrangement.SpaceBetween) {
                Text(LocaleFormat.decimal(hi, 1), style = AvenType.caption.tabular(), color = colors.onSurfaceVariant)
                Text(LocaleFormat.decimal(lo, 1), style = AvenType.caption.tabular(), color = colors.onSurfaceVariant)
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .height(64.dp)
                    .semantics { contentDescription = description },
            ) {
                val pad = 6.dp.toPx()
                val span = (hi - lo).takeIf { it > 0.0 } ?: 1.0
                fun x(d: LocalDate) = pad + ((d.toEpochDay() - first.toEpochDay()) / 7f / weeks) * (size.width - 2 * pad)
                fun y(v: Double) = pad + ((hi - v) / span).toFloat() * (size.height - 2 * pad)
                val offsets = points.mapIndexed { i, p -> Offset(x(p.first), y(values[i])) }
                val path = androidx.compose.ui.graphics.Path().apply {
                    offsets.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
                }
                drawPath(path, line, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                offsets.forEachIndexed { i, o ->
                    val last = i == offsets.lastIndex
                    val r = if (last) 5.dp.toPx() else 3.dp.toPx()
                    drawCircle(ring, r + (if (last) 2.dp.toPx() else 1.dp.toPx()), o)
                    drawCircle(line, r, o)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(pluralStringResource(R.plurals.review_curve_from, weeks, weeks), style = AvenType.caption, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.review_curve_now), style = AvenType.caption, color = colors.onSurfaceVariant)
        }
    }
}

// -- Key figures ------------------------------------------------------------------------------

/** Calories, protein and steps per day, each with its change against the week before. */
@Composable
internal fun KeyFigures(review: WeeklyReview) {
    val colors = AvenTheme.colors
    val f = review.food
    val a = review.activity
    if (f.avgKcal == null && f.proteinAvgG == null && a.stepsAvg == null) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            Tile(AvenIcons.Outlined.LocalFireDepartment, colors.kcal, R.string.review_calories, f.avgKcal, R.string.review_unit_kcal_day, f.previousAvgKcal, goodWhenDown = (review.body.targetWeeklyKg ?: -1.0) <= 0, flat = 25)
            Tile(AvenIcons.Filled.Egg, colors.macroProtein, R.string.review_protein, f.proteinAvgG, R.string.review_unit_g_day, f.previousProteinAvgG, goodWhenDown = false, flat = 2, unitSuffix = " g")
            Tile(AvenIcons.AutoMirrored.Outlined.DirectionsWalk, colors.primary, R.string.review_steps, a.stepsAvg, R.string.review_unit_per_day, a.previousStepsAvg, goodWhenDown = false, flat = 100)
        }
        Text(
            stringResource(R.string.review_vs_week_before),
            style = AvenType.caption,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AvenSpace.s4),
        )
    }
}

@Composable
private fun RowScope.Tile(
    icon: ImageVector,
    tint: Color,
    @StringRes label: Int,
    value: Int?,
    @StringRes unit: Int,
    previous: Int?,
    goodWhenDown: Boolean,
    flat: Int,
    unitSuffix: String = "",
) {
    val colors = AvenTheme.colors
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(AvenRadius.lg))
            .background(colors.surfaceContainer)
            .border(AvenSize.hairline, colors.outlineVariant, RoundedCornerShape(AvenRadius.lg))
            .padding(AvenSpace.s12),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(stringResource(label), style = AvenType.caption, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value?.let { LocaleFormat.integer(it) } ?: "—", style = AvenType.numMd, color = colors.onSurface, maxLines = 1)
            Text(stringResource(unit), style = AvenType.caption, color = colors.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(bottom = 2.dp))
        }
        if (value != null && previous != null) {
            val d = value - previous
            Delta(d.toDouble(), LocaleFormat.integer(abs(d)) + unitSuffix, goodWhenDown, flat.toDouble())
        }
    }
}

// -- Composition ------------------------------------------------------------------------------

internal fun hasComposition(r: WeeklyReview): Boolean = with(r.body) {
    bodyFatPct != null || leanMassKg != null || bodyWaterKg != null || boneMassKg != null || bmrAppKcal != null || bmrScaleKcal != null
}

/** Body fat, lean mass, water and bone from the scale, then the two basal metabolic rates. */
@Composable
internal fun CompositionGroup(review: WeeklyReview, previous: WeeklyReview?, metric: Boolean) {
    val b = review.body
    val colors = AvenTheme.colors
    val stats = buildList<@Composable RowScope.() -> Unit> {
        b.bodyFatPct?.let { pct ->
            add {
                Stat(stringResource(R.string.review_body_fat), LocaleFormat.decimal(pct, 1), "%") {
                    b.previousBodyFatPct?.let { Delta(pct - it, LocaleFormat.decimal(abs(pct - it), 1) + " %", goodWhenDown = true, flat = 0.05) }
                }
            }
        }
        b.leanMassKg?.let { lean ->
            add {
                Stat(stringResource(R.string.review_lean_mass), LocaleFormat.decimal(if (metric) lean else UnitFormat.kgToLbs(lean), 1), if (metric) "kg" else "lbs") {
                    b.previousLeanMassKg?.let { Delta(lean - it, absWeight(lean - it, metric), goodWhenDown = false, flat = 0.05) }
                }
            }
        }
        b.bodyWaterKg?.let { water ->
            add {
                Stat(stringResource(R.string.review_body_water), LocaleFormat.decimal(if (metric) water else UnitFormat.kgToLbs(water), 1), if (metric) "kg" else "lbs") {
                    previous?.body?.bodyWaterKg?.let { Delta(water - it, absWeight(water - it, metric), goodWhenDown = false, flat = 0.05) }
                }
            }
        }
        b.boneMassKg?.let { bone ->
            add { Stat(stringResource(R.string.review_bone_mass), LocaleFormat.decimal(if (metric) bone else UnitFormat.kgToLbs(bone), 1), if (metric) "kg" else "lbs") {} }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        GroupHeader(R.string.review_section_composition, b.weightDate?.let { stringResource(R.string.review_scale_on, shortDay(it)) })
        ChompassSurface(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                stats.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                        pair.forEach { it(this) }
                        if (pair.size == 1) Box(Modifier.weight(1f))
                    }
                }
                val app = b.bmrAppKcal
                val scale = b.bmrScaleKcal
                if (app != null || scale != null) {
                    Row(Modifier.fillMaxWidth().padding(top = AvenSpace.s4), horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12), verticalAlignment = Alignment.CenterVertically) {
                        Bubble(AvenIcons.Outlined.Bolt, null)
                        RowTexts(
                            stringResource(R.string.review_bmr),
                            when {
                                app != null && scale != null -> stringResource(R.string.review_bmr_both, LocaleFormat.integer(app), LocaleFormat.integer(scale))
                                app != null -> stringResource(R.string.review_bmr_app)
                                else -> stringResource(R.string.review_bmr_scale_only)
                            },
                        )
                        Text(stringResource(R.string.review_kcal, LocaleFormat.integer(app ?: scale!!)), style = AvenType.numSm, color = colors.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Stat(label: String, value: String, unit: String, delta: @Composable () -> Unit) {
    val colors = AvenTheme.colors
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(AvenRadius.md))
            .background(colors.surfaceContainerHigh)
            .padding(AvenSpace.s12),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = AvenType.caption, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = AvenType.numMd, color = colors.onSurface, maxLines = 1)
            Text(unit, style = AvenType.caption, color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = 2.dp))
        }
        delta()
    }
}

// -- Food -------------------------------------------------------------------------------------

internal fun hasFood(r: WeeklyReview): Boolean = r.food.daysLogged > 0 || r.food.daysUntracked > 0

/**
 * The week as seven bars against the goal line (in target bright, off target dimmed, over by
 * more than 10 % in `error`, not logged hatched), the week's energy balance and its highest and
 * lowest days, then the macro lines of Home with the week's daily averages.
 */
@Composable
internal fun FoodGroup(review: WeeklyReview, metric: Boolean) {
    val f = review.food
    val colors = AvenTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        GroupHeader(R.string.review_section_food, pluralStringResource(R.plurals.review_days_logged_of_7, f.daysLogged, f.daysLogged))
        ChompassSurface(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s12)) {
                if (review.days.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth()) {
                        f.avgTargetKcal?.let {
                            Text(stringResource(R.string.review_goal_kcal, LocaleFormat.integer(it)), style = AvenType.caption.tabular(), color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
                        } ?: Box(Modifier.weight(1f))
                        Text(pluralStringResource(R.plurals.review_days_in_target_short, f.daysInTarget, f.daysInTarget), style = AvenType.caption.tabular(), color = colors.kcal)
                    }
                    DayBars(review)
                    Legend()
                }
                val balance = f.energyBalanceKcal
                val high = f.highestDay
                val low = f.lowestDay
                if (balance != null || (high != null && low != null)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                        if (balance != null) {
                            Stat(stringResource(R.string.review_week_balance), signedInt(balance), "kcal") {
                                f.theoreticalChangeKg?.let { Text(stringResource(R.string.review_theoretical_change, weightDelta(it, metric)), style = AvenType.caption.tabular(), color = colors.onSurfaceVariant) }
                            }
                        }
                        if (high != null && low != null) {
                            Stat(stringResource(R.string.review_high_low), LocaleFormat.integer(high.kcal), "· " + LocaleFormat.integer(low.kcal)) {
                                Text(shortDay(high.date) + SEP + shortDay(low.date), style = AvenType.caption, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                val lines = buildList {
                    f.proteinAvgG?.let { add(HomeMacroLine(stringResource(R.string.review_protein), colors.macroProtein, colors.macroProtein, it.toDouble(), (f.proteinTargetG ?: 0).toDouble(), "g")) }
                    f.carbsAvgG?.let { add(HomeMacroLine(stringResource(R.string.review_carbs), colors.macroCarbsText, colors.macroCarbs, it.toDouble(), (f.carbsTargetG ?: 0).toDouble(), "g")) }
                    f.fatAvgG?.let { add(HomeMacroLine(stringResource(R.string.review_fat), colors.macroFat, colors.macroFat, it.toDouble(), (f.fatTargetG ?: 0).toDouble(), "g", isFloor = true)) }
                    f.fiberAvgG?.let { add(HomeMacroLine(stringResource(R.string.review_fiber), colors.macroFiber, colors.macroFiber, it, 0.0, "g")) }
                }
                if (lines.isNotEmpty()) {
                    Column(Modifier.padding(top = AvenSpace.s4), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        lines.forEach { HomeMacroLineRow(it) }
                    }
                    val caption = listOfNotNull(
                        stringResource(R.string.review_daily_averages),
                        f.proteinTargetG?.let { pluralStringResource(R.plurals.review_protein_hit, f.proteinDaysHit, f.proteinDaysHit, f.daysLogged) },
                        f.proteinPerKg?.let { stringResource(R.string.review_g_per_kg, LocaleFormat.decimal(it, 1)) },
                    ).joinToString(SEP)
                    Text(caption, style = AvenType.caption.tabular(), color = colors.onSurfaceVariant)
                }
                val extras = listOfNotNull(
                    f.caffeineAvgMg?.let { stringResource(R.string.review_caffeine) + " " + stringResource(R.string.review_per_day, "$it mg") },
                    f.nicotineAvgCount?.let { stringResource(R.string.review_nicotine) + " " + stringResource(R.string.review_per_day, LocaleFormat.decimal(it, 1)) },
                    f.daysUntracked.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.review_days_untracked, it, it) },
                )
                if (extras.isNotEmpty()) Text(extras.joinToString(SEP), style = AvenType.caption.tabular(), color = colors.onSurfaceVariant)
            }
        }
    }
}

private val BarsHeight = 120.dp

@Composable
private fun DayBars(review: WeeklyReview) {
    val colors = AvenTheme.colors
    val days = review.days
    val target = review.food.avgTargetKcal ?: days.mapNotNull { it.targetKcal }.takeIf { it.isNotEmpty() }?.average()?.toInt()
    val max = (days.mapNotNull { it.kcal } + listOfNotNull(target?.times(1.25)?.toInt())).maxOrNull()?.coerceAtLeast(1) ?: 1
    val hatch = rememberHatchBrush(colors.untracked.copy(alpha = 0.6f))
    val kcal = colors.kcal
    val error = colors.error
    val guide = colors.onSurfaceVariant
    val description = days.joinToString(", ") { d -> dayLetter(d.date) + " " + (d.kcal?.let { LocaleFormat.integer(it) } ?: "—") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(BarsHeight)
                .semantics { contentDescription = description },
        ) {
            val slot = size.width / 7f
            val w = slot * 0.64f
            val radius = CornerRadius(4.dp.toPx())
            fun y(v: Int) = size.height * (1f - v.toFloat() / max)
            days.forEachIndexed { i, d ->
                val x = i * slot + (slot - w) / 2
                val v = d.kcal
                if (v == null) {
                    val top = y(max / 2)
                    drawRoundRect(hatch, Offset(x, top), Size(w, size.height - top), radius)
                } else {
                    val t = d.targetKcal ?: target
                    val inTarget = t != null && abs(v - t) <= t * WeeklyReviewCalculator.TARGET_TOLERANCE
                    val over = t != null && v > t * (1 + WeeklyReviewCalculator.TARGET_TOLERANCE)
                    val top = y(v)
                    drawRoundRect(
                        if (over) error else kcal,
                        Offset(x, top),
                        Size(w, size.height - top),
                        radius,
                        alpha = if (inTarget || over) 1f else 0.55f,
                    )
                }
            }
            if (target != null) {
                val ty = y(target)
                drawLine(guide, Offset(0f, ty), Offset(size.width, ty), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayLetter(d.date), style = AvenType.overline, color = colors.onSurfaceVariant)
                    Text(d.kcal?.let { LocaleFormat.integer(it) } ?: "—", style = AvenType.caption.tabular(), color = colors.onSurface, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Legend() {
    val colors = AvenTheme.colors
    val hatch = rememberHatchBrush(colors.untracked.copy(alpha = 0.6f))
    Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(Modifier.background(colors.kcal), stringResource(R.string.review_legend_in_target))
        LegendItem(Modifier.background(colors.kcal.copy(alpha = 0.55f)), stringResource(R.string.review_legend_off_target))
        LegendItem(Modifier.background(hatch), stringResource(R.string.review_legend_untracked))
    }
}

@Composable
private fun LegendItem(swatch: Modifier, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(AvenRadius.xs)).then(swatch))
        Text(label, style = AvenType.caption, color = AvenTheme.colors.onSurfaceVariant, maxLines = 1)
    }
}

/** « L », « M »… the narrow day name. */
private fun dayLetter(iso: String): String =
    LocalDate.parse(iso).dayOfWeek.getDisplayName(TextStyle.NARROW, LocaleFormat.displayLocale()).uppercase(LocaleFormat.displayLocale())

// -- Activity ---------------------------------------------------------------------------------

internal fun hasActivity(r: WeeklyReview): Boolean = with(r.activity) {
    stepsAvg != null || activeAvgKcal != null || workouts.count > 0 || openGymCount > 0
}

/** Steps per day (bar, the days over the goal as dots), active energy, then one row per workout type. */
@Composable
internal fun ActivityGroup(review: WeeklyReview, metric: Boolean) {
    val a = review.activity
    val colors = AvenTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        GroupHeader(R.string.review_section_activity)
        ListCard {
            var first = true
            fun sep(): Boolean = (!first).also { first = false }
            a.stepsAvg?.let { avg ->
                if (sep()) HomeHairline()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s12),
                    horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
                ) {
                    Bubble(AvenIcons.AutoMirrored.Outlined.DirectionsWalk, colors.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(stringResource(R.string.review_steps_per_day), style = AvenType.body, color = colors.onSurface, modifier = Modifier.weight(1f))
                            Text(LocaleFormat.integer(avg), style = AvenType.numSm, color = colors.onSurface)
                            a.stepGoal?.let { Text(" / " + LocaleFormat.integer(it), style = AvenType.caption.tabular(), color = colors.onSurfaceVariant) }
                        }
                        a.stepGoal?.let { goal -> AvenTrackerBar(progress = (avg.toFloat() / goal).coerceIn(0f, 1f), color = colors.primary) }
                        val goal = a.stepGoal
                        if (goal != null && review.days.isNotEmpty()) StepDots(review, goal)
                        val detail = listOfNotNull(
                            a.stepsTotal?.let { stringResource(R.string.review_total, LocaleFormat.integer(it)) },
                            goal?.let { pluralStringResource(R.plurals.review_days_over_goal, a.daysOverStepGoal, a.daysOverStepGoal, LocaleFormat.integer(it)) },
                        ).joinToString(SEP)
                        if (detail.isNotEmpty()) Text(detail, style = AvenType.caption.tabular(), color = colors.onSurfaceVariant)
                    }
                }
            }
            a.activeAvgKcal?.let { kcal ->
                if (sep()) HomeHairline()
                ListRow(AvenIcons.Outlined.LocalFireDepartment, colors.energyActive) {
                    RowTexts(stringResource(R.string.review_active), stringResource(R.string.review_active_detail))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(R.string.review_kcal, LocaleFormat.integer(kcal)), style = AvenType.numSm, color = colors.onSurface)
                        a.previousActiveAvgKcal?.let { p -> Delta((kcal - p).toDouble(), LocaleFormat.integer(abs(kcal - p)), goodWhenDown = false, flat = 10.0) }
                    }
                }
            }
            val types = a.workouts.byType
            if (types.isNotEmpty()) {
                types.forEach { t ->
                    if (sep()) HomeHairline()
                    ListRow(workoutIcon(t.type), null) {
                        val detail = listOfNotNull(
                            hm(t.durationMin),
                            t.distanceM.takeIf { it > 0 }?.let { UnitFormat.distance(it, metric, LocaleFormat.displayLocale()) },
                            t.avgPaceSecPerKm?.let { UnitFormat.pace(it, metric) },
                            t.avgHeartRate?.let { stringResource(R.string.watch_workout_heart_rate_avg, it) },
                        ).joinToString(SEP)
                        RowTexts(stringResource(workoutTypeLabel(t.type)) + "  × " + LocaleFormat.integer(t.count), detail)
                        if (t.activeKcal > 0) Text(stringResource(R.string.review_kcal, LocaleFormat.integer(t.activeKcal)), style = AvenType.numSm, color = colors.onSurface)
                    }
                }
            } else if (a.workouts.count > 0) {
                val w = a.workouts
                if (sep()) HomeHairline()
                ListRow(AvenIcons.Outlined.FitnessCenter, null) {
                    RowTexts(
                        stringResource(R.string.review_watch_workouts) + "  × " + LocaleFormat.integer(w.count),
                        listOfNotNull(hm(w.durationMin), w.distanceM.takeIf { it > 0 }?.let { UnitFormat.distance(it, metric, LocaleFormat.displayLocale()) }).joinToString(SEP),
                    )
                    if (w.activeKcal > 0) Text(stringResource(R.string.review_kcal, LocaleFormat.integer(w.activeKcal)), style = AvenType.numSm, color = colors.onSurface)
                }
            }
            if (a.openGymCount > 0) {
                if (sep()) HomeHairline()
                ListRow(AvenIcons.Outlined.FitnessCenter, null) {
                    RowTexts(stringResource(R.string.review_opengym) + "  × " + LocaleFormat.integer(a.openGymCount), null)
                    if (a.openGymKcal > 0) Text(stringResource(R.string.review_kcal, LocaleFormat.integer(a.openGymKcal)), style = AvenType.numSm, color = colors.onSurface)
                }
            }
        }
    }
}

/** Seven dots, Monday first, lit on the days at or over the step goal. */
@Composable
private fun StepDots(review: WeeklyReview, goal: Int) {
    val colors = AvenTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        review.days.forEach { d ->
            val on = (d.steps ?: 0) >= goal
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CapsuleShape)
                    .background(if (on) colors.primary else colors.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Text(dayLetter(d.date), style = AvenType.labelSm, color = if (on) colors.onPrimary else colors.onSurfaceVariant)
            }
        }
    }
}

private fun workoutIcon(type: String): ImageVector = when (type) {
    WatchWorkout.TYPE_RUNNING -> AvenIcons.AutoMirrored.Outlined.DirectionsRun
    WatchWorkout.TYPE_WALKING, WatchWorkout.TYPE_HIKING -> AvenIcons.AutoMirrored.Outlined.DirectionsWalk
    WatchWorkout.TYPE_SWIMMING -> AvenIcons.Outlined.WaterDrop
    WatchWorkout.TYPE_CYCLING -> AvenIcons.Outlined.Speed
    else -> AvenIcons.Outlined.FitnessCenter
}

// -- Photos -----------------------------------------------------------------------------------

/** This Monday's photo next to the ones 1, 4 and 8 weeks before; an empty Monday asks for one. */
@Composable
internal fun PhotosGroup(review: WeeklyReview, onOpenPhotos: () -> Unit) {
    val context = LocalContext.current
    val colors = AvenTheme.colors
    val monday = LocalDate.parse(review.monday)
    val tiles by produceState<List<Pair<Int, Bitmap?>>?>(null, review.monday) {
        value = withContext(Dispatchers.IO) {
            val photos = runCatching { ProgressPhotoStore.list(context) }.getOrDefault(emptyList())
            reviewPhotoWeeks(monday, photos.map { it.takenAt.toLocalDate() }).map { (weeks, date) ->
                weeks to date?.let { d ->
                    photos.filter { it.takenAt.toLocalDate() == d }.maxByOrNull { it.takenAt }
                        ?.let { ProgressPhotoStore.loadBitmap(it.thumbnail) }
                }
            }
        }
    }
    val shown = tiles ?: return
    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        GroupHeader(R.string.review_photos, stringResource(R.string.review_photos_hint))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            shown.forEach { (weeks, bitmap) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val shape = RoundedCornerShape(AvenRadius.md)
                    val takePhoto = weeks == 0 && bitmap == null
                    val takeLabel = stringResource(R.string.review_take_photo)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .clip(shape)
                            .then(
                                if (takePhoto) {
                                    Modifier.border(1.5.dp, colors.outlineVariant, shape).semantics { contentDescription = takeLabel }
                                } else {
                                    Modifier.background(colors.surfaceContainerHigh)
                                },
                            )
                            .clickable(onClick = onOpenPhotos),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bitmap != null) {
                            Image(bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                        } else if (takePhoto) {
                            Icon(AvenIcons.Filled.AddAPhoto, contentDescription = null, tint = colors.primary, modifier = Modifier.size(AvenSize.icon))
                        }
                    }
                    Text(
                        if (weeks == 0) stringResource(R.string.review_photo_this_monday) else stringResource(R.string.review_photo_weeks_short, weeks),
                        style = AvenType.caption,
                        color = if (weeks == 0) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * The photo of each compared Monday — this one, and 1, 4 and 8 weeks before — with the weigh-in
 * rule (Monday to Wednesday, else the week before), or null when none was taken.
 */
internal fun reviewPhotoWeeks(monday: LocalDate, photoDays: List<LocalDate>): List<Pair<Int, LocalDate?>> =
    listOf(0, 1, 4, 8).map { weeks ->
        weeks to WeeklyReviewCalculator.mondayDay(photoDays, monday.minusWeeks(weeks.toLong()))
    }
