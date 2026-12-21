package app.chompass.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.EnergyFormat
import app.chompass.models.LocaleFormat
import app.chompass.models.UnitFormat
import app.chompass.models.WatchWorkout
import app.chompass.ui.components.AvenBubble
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.components.AvenSheetBody
import app.chompass.ui.components.ChompassPinnedFooterSheet
import app.chompass.ui.components.ChompassSurfaceColumn
import app.chompass.ui.components.LocalPinnedToolbarHeight
import app.chompass.ui.components.avenSheetBodyPadding
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.CapsuleShape
import app.chompass.ui.theme.tabular
import app.chompass.ui.util.formatClockMillis
import kotlin.math.roundToInt

/**
 * « Pas » sheet (mockup `stepsSheet()`), opened from the steps row of « Suivis »: the day's
 * steps against the goal, how they split between the watch workouts and the rest of the day,
 * then each workout in detail. A tap on a workout opens [WatchWorkoutDialog].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StepsDetailSheet(
    steps: Long,
    goal: Int,
    workouts: List<WatchWorkout>,
    useMetric: Boolean,
    onOpenWorkout: (WatchWorkout) -> Unit,
    onDismiss: () -> Unit,
) {
    ChompassPinnedFooterSheet(
        onDismiss = onDismiss,
        toolbar = {
            SheetReviewToolbar(
                title = stringResource(R.string.home_steps_label),
                onCancel = onDismiss,
                pinned = true,
                cancelLabel = stringResource(R.string.action_close),
            )
        },
        footer = { Spacer(Modifier.fillMaxWidth().navigationBarsPadding()) },
    ) {
        StepsDetailBody(
            steps = steps,
            goal = goal,
            workouts = workouts,
            useMetric = useMetric,
            onOpenWorkout = onOpenWorkout,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalPinnedToolbarHeight.current)
                .avenSheetBodyPadding(),
        )
    }
}

/** Body of [StepsDetailSheet] (rendered on its own in previews). */
@Composable
internal fun StepsDetailBody(
    steps: Long,
    goal: Int,
    workouts: List<WatchWorkout>,
    useMetric: Boolean,
    onOpenWorkout: (WatchWorkout) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AvenTheme.colors
    val breakdown = remember(workouts, steps) { stepsBreakdown(workouts, steps) }
    Column(modifier, verticalArrangement = AvenSheetBody.arrangement) {
        StepsSummaryCard(breakdown, goal)
        Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = AvenSpace.s4, end = AvenSpace.s4, top = AvenSpace.s4),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    stringResource(R.string.watch_workouts_title),
                    style = AvenType.titleSection,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                if (breakdown.workouts.isNotEmpty()) {
                    Text(
                        stringResource(
                            R.string.steps_detail_workouts_summary,
                            LocaleFormat.integer(breakdown.workoutSteps),
                            breakdown.workouts.sumOf { it.durationMinutes },
                        ),
                        style = AvenType.caption.tabular(),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            if (breakdown.workouts.isEmpty()) {
                Text(
                    stringResource(R.string.steps_detail_no_workout),
                    style = AvenType.caption,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = AvenSpace.s4),
                )
            } else {
                AvenListCard {
                    breakdown.workouts.forEach { workout ->
                        StepsWorkoutRow(workout, breakdown, useMetric, onClick = { onOpenWorkout(workout) })
                    }
                    StepsRestRow(breakdown)
                }
            }
        }
        if (breakdown.workouts.isNotEmpty()) {
            Text(
                stringResource(R.string.steps_detail_note),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = AvenSpace.s4),
            )
        }
    }
}

/**
 * The day at a glance (mockup `.a-card.flat` of `stepsSheet()`): steps over the goal and the
 * percentage, a bar split into one segment per workout, the rest of the day and what is left
 * to the goal, its key, then the distance to the goal in words.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepsSummaryCard(breakdown: StepsBreakdown, goal: Int) {
    val colors = AvenTheme.colors
    val steps = breakdown.daySteps
    val left = goal - steps
    val restColor = colors.primary.copy(alpha = 0.45f)
    val barDescription = stringResource(
        R.string.cd_steps_detail_split,
        LocaleFormat.integer(breakdown.workoutSteps),
        LocaleFormat.integer(breakdown.restSteps),
    )
    ChompassSurfaceColumn(padding = 0.dp) {
        Column(
            Modifier.padding(horizontal = AvenSpace.s16, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
                Text(LocaleFormat.integer(steps), style = AvenType.numLg.tabular(), color = colors.onSurface)
                Text(
                    if (goal > 0) {
                        " " + stringResource(R.string.steps_detail_of_goal, LocaleFormat.integer(goal))
                    } else {
                        " " + stringResource(R.string.steps_unit)
                    },
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = AvenSpace.s4),
                )
                if (goal > 0) {
                    Text(
                        stringResource(R.string.steps_detail_percent, (steps * 100.0 / goal).roundToInt()),
                        style = AvenType.label.tabular(),
                        color = colors.primary,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = AvenSpace.s4),
                    )
                }
            }
            if (steps > 0 || left > 0) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(SplitBarHeight)
                        .clip(CapsuleShape)
                        .clearAndSetSemantics { contentDescription = barDescription },
                    horizontalArrangement = Arrangement.spacedBy(SplitBarGap),
                ) {
                    breakdown.workouts.forEach { SplitSegment(it.steps ?: 0L, colors.primary) }
                    SplitSegment(breakdown.restSteps, restColor)
                    SplitSegment(left, colors.onSurface.copy(alpha = 0.10f))
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
            ) {
                if (breakdown.workouts.isNotEmpty()) {
                    SplitKey(colors.primary, stringResource(R.string.steps_detail_in_workouts), breakdown.workoutSteps)
                }
                SplitKey(
                    restColor,
                    stringResource(
                        if (breakdown.workouts.isNotEmpty()) R.string.watch_rest_of_day else R.string.watch_whole_day,
                    ),
                    breakdown.restSteps,
                )
            }
            if (goal > 0) {
                Text(
                    when {
                        left > 0 -> pluralStringResource(
                            R.plurals.steps_detail_to_goal,
                            left.toInt(),
                            LocaleFormat.integer(left),
                        )
                        left < 0 -> pluralStringResource(
                            R.plurals.steps_detail_goal_passed,
                            (-left).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                            LocaleFormat.integer(-left),
                        )
                        else -> stringResource(R.string.steps_detail_goal_reached)
                    },
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** One part of the split bar, as wide as its steps; nothing for an empty part. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.SplitSegment(steps: Long, color: Color) {
    if (steps <= 0L) return
    Box(
        Modifier
            .weight(steps.toFloat())
            .fillMaxHeight()
            .clip(RoundedCornerShape(SplitSegmentRadius))
            .background(color),
    )
}

@Composable
private fun SplitKey(color: Color, label: String, steps: Long) {
    val colors = AvenTheme.colors
    Row(
        Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(SplitKeyRadius))
                .background(color),
        )
        Text(label, style = AvenType.caption, color = colors.onSurfaceVariant, maxLines = 1)
        Text(LocaleFormat.integer(steps), style = AvenType.caption.tabular(), color = colors.onSurface, maxLines = 1)
    }
}

/**
 * A workout in the sheet's list: its tone bubble, the name over start – end · duration and
 * distance · pace · burn (each only when known), then its steps over its share of the day.
 */
@Composable
private fun StepsWorkoutRow(
    workout: WatchWorkout,
    breakdown: StepsBreakdown,
    useMetric: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val colors = AvenTheme.colors
    val start = remember(workout.startMillis) { formatClockMillis(context, workout.startMillis) }
    val end = remember(workout.endMillis) { formatClockMillis(context, workout.endMillis) }
    val measures = listOfNotNull(
        workout.distanceMeters?.let { UnitFormat.distance(it, useMetric) },
        workout.paceSecondsPerKm?.let { UnitFormat.pace(it, useMetric) },
        workout.activeKcal?.let { "${EnergyFormat.quantity(it, LocalEnergyUnit.current)} ${energyUnitLabel()}" },
    ).joinToString(" · ")
    AvenListRow(onClick = onClick, onClickLabel = stringResource(R.string.cd_watch_workout_open)) {
        AvenBubble(workoutTypeIcon(workout.type), size = 36.dp, iconSize = 20.dp, tint = colors.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
            Text(workoutName(workout), style = AvenType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.watch_workout_time_range, start, end, workout.durationMinutes),
                style = AvenType.caption.tabular(),
                color = colors.onSurfaceVariant,
                maxLines = 2,
            )
            if (measures.isNotEmpty()) {
                Text(measures, style = AvenType.caption.tabular(), color = colors.onSurfaceVariant, maxLines = 2)
            }
        }
        StepsShare(workout.steps ?: 0L, breakdown)
        WorkoutChevron()
    }
}

/** What the day counted outside the workouts. */
@Composable
private fun StepsRestRow(breakdown: StepsBreakdown) {
    val colors = AvenTheme.colors
    AvenListRow(onClick = null) {
        AvenBubble(
            AvenIcons.Filled.MoreHoriz,
            size = 36.dp,
            iconSize = 20.dp,
            containerColor = colors.surfaceContainerHighest,
            contentColor = colors.onSurfaceVariant,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
            Text(
                stringResource(R.string.watch_rest_of_day),
                style = AvenType.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.steps_detail_rest_detail),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                maxLines = 2,
            )
        }
        StepsShare(breakdown.restSteps, breakdown)
        // Keeps the figures in line with the workout rows' chevron.
        Spacer(Modifier.width(20.dp))
    }
}

/** « 3 264 pas » over « 50 % du jour », end-aligned. */
@Composable
private fun StepsShare(steps: Long, breakdown: StepsBreakdown) {
    val colors = AvenTheme.colors
    Column(
        Modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(LocaleFormat.integer(steps), style = AvenType.numSm.tabular(), color = colors.onSurface, maxLines = 1)
            Text(
                " " + stringResource(R.string.steps_unit),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
        breakdown.percentOfDay(steps)?.let {
            Text(
                stringResource(R.string.steps_detail_percent_of_day, it),
                style = AvenType.caption.tabular(),
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

// Split bar of [StepsSummaryCard] (mockup `.st-split`): 10 high, 2 between the parts.
private val SplitBarHeight = 10.dp
private val SplitBarGap = 2.dp
private val SplitSegmentRadius = AvenRadius.xs / 2
private val SplitKeyRadius = AvenRadius.xs
