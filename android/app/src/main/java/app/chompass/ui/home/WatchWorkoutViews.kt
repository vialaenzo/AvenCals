package app.chompass.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.EnergyFormat
import app.chompass.models.LocaleFormat
import app.chompass.models.ManualActiveEntry
import app.chompass.models.UnitFormat
import app.chompass.models.WatchWorkout
import app.chompass.ui.components.AvenBubble
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.components.ChompassDialog
import app.chompass.ui.components.ChompassDialogActions
import app.chompass.ui.components.ChompassDialogTitle
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.tabular
import app.chompass.ui.util.formatClockMillis

/**
 * What « Dépense active » adds up for a day (AvenCals): the burns the user added (hand-logged
 * and OpenGym workouts) and the burn Health Connect measured. The watch workouts are a share of
 * the measured burn, so the total counts them once: added + measured, never added + measured +
 * workouts.
 */
internal data class ActiveBurnBreakdown(
    /** Hand-logged burns and added OpenGym workouts. */
    val addedKcal: Int,
    /** The day's measured active burn (Health Connect), watch workouts included. */
    val measuredKcal: Int,
    /** The measured burn outside the watch workouts, never negative. */
    val restKcal: Int,
) {
    /** The figure of the « N actif » caption under the gauge. */
    val totalKcal: Int get() = addedKcal + measuredKcal
}

internal fun activeBurnBreakdown(
    entries: List<ManualActiveEntry>,
    measuredActiveKcal: Int,
    workouts: List<WatchWorkout>,
): ActiveBurnBreakdown {
    val measured = measuredActiveKcal.coerceAtLeast(0)
    // Capped: workouts that overlap, or a rounding of each slice, must not eat past the day total.
    val inWorkouts = workouts.sumOf { (it.activeKcal ?: 0).coerceAtLeast(0) }.coerceAtMost(measured)
    return ActiveBurnBreakdown(
        addedKcal = entries.sumOf { it.calories.coerceAtLeast(0) },
        measuredKcal = measured,
        restKcal = measured - inWorkouts,
    )
}

/**
 * « Mesuré par la montre » under the added burns of the « Dépense active » sheet (mockup
 * `activeSheet()`): the group's kcal, one row per watch workout (type, start – end · duration,
 * kcal; a tap opens [WatchWorkoutDialog]) and the rest of the day's measured burn. Nothing
 * without a measured burn or a workout.
 */
@Composable
internal fun MeasuredBurnSection(
    workouts: List<WatchWorkout>,
    burn: ActiveBurnBreakdown,
    onOpenWorkout: (WatchWorkout) -> Unit,
) {
    if (burn.measuredKcal <= 0 && workouts.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        BurnGroupHeader(
            stringResource(R.string.manual_active_group_measured),
            burn.measuredKcal.takeIf { it > 0 },
        )
        AvenListCard {
            workouts.forEach { workout -> WatchWorkoutRow(workout, onClick = { onOpenWorkout(workout) }) }
            if (burn.restKcal > 0) MeasuredRestRow(burn.restKcal, afterWorkouts = workouts.isNotEmpty())
        }
        if (workouts.isNotEmpty() && burn.measuredKcal > 0) {
            Text(
                stringResource(R.string.watch_workouts_in_total_note),
                style = AvenType.caption,
                color = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = AvenSpace.s4),
            )
        }
    }
}

/** Header of a « Dépense active » group: the upper-cased overline and the group's kcal. */
@Composable
internal fun BurnGroupHeader(label: String, kcal: Int?) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AvenSpace.s4)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label.uppercase(LocaleFormat.displayLocale()),
            style = AvenType.overline,
            color = AvenTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (kcal != null) {
            Text(
                energyText(kcal),
                style = AvenType.caption.tabular(),
                color = AvenTheme.colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun energyText(kcal: Int): String =
    "${EnergyFormat.quantity(kcal, LocalEnergyUnit.current)} ${energyUnitLabel()}"

@Composable
private fun WatchWorkoutRow(workout: WatchWorkout, onClick: () -> Unit) {
    val context = LocalContext.current
    val start = remember(workout.startMillis) { formatClockMillis(context, workout.startMillis) }
    val end = remember(workout.endMillis) { formatClockMillis(context, workout.endMillis) }
    AvenListRow(onClick = onClick, onClickLabel = stringResource(R.string.cd_watch_workout_open)) {
        Icon(
            workoutTypeIcon(workout.type),
            contentDescription = null,
            tint = AvenTheme.colors.energyActive,
            modifier = Modifier.size(22.dp),
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
        ) {
            Text(
                workoutName(workout),
                style = AvenType.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.watch_workout_time_range, start, end, workout.durationMinutes),
                style = AvenType.caption.tabular(),
                color = AvenTheme.colors.onSurfaceVariant,
                maxLines = 2,
            )
        }
        workout.activeKcal?.let { kcal ->
            Text(
                energyText(kcal),
                style = AvenType.numSm.tabular(),
                color = AvenTheme.colors.energyActive,
                maxLines = 1,
            )
        }
        WorkoutChevron()
    }
}

/** The measured burn outside the workouts; the whole day's when there is no workout. */
@Composable
private fun MeasuredRestRow(kcal: Int, afterWorkouts: Boolean) {
    AvenListRow(onClick = null) {
        Icon(
            AvenIcons.Outlined.Watch,
            contentDescription = null,
            tint = AvenTheme.colors.energyActive,
            modifier = Modifier.size(22.dp),
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
        ) {
            Text(
                stringResource(if (afterWorkouts) R.string.watch_rest_of_day else R.string.watch_whole_day),
                style = AvenType.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(
                    if (afterWorkouts) R.string.watch_rest_of_day_detail else R.string.watch_whole_day_detail,
                ),
                style = AvenType.caption,
                color = AvenTheme.colors.onSurfaceVariant,
                maxLines = 2,
            )
        }
        Text(
            energyText(kcal),
            style = AvenType.numSm.tabular(),
            color = AvenTheme.colors.energyActive,
            maxLines = 1,
        )
        // Keeps the figure in line with the workout rows' chevron.
        if (afterWorkouts) Spacer(Modifier.width(WorkoutChevronSize))
    }
}

private val WorkoutChevronSize = 20.dp

@Composable
internal fun RowScope.WorkoutChevron() {
    Icon(
        AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = AvenTheme.colors.onSurfaceVariant,
        modifier = Modifier.size(WorkoutChevronSize),
    )
}

/**
 * Everything known about one watch workout (mockup `watchDlg()`): time, duration, distance,
 * pace, steps of the day's total, burn and heart rate, each only when Health Connect has it,
 * then where it comes from and that nothing is added on top of the day's totals.
 */
@Composable
internal fun WatchWorkoutDialog(
    workout: WatchWorkout,
    daySteps: Long,
    dayMeasuredActiveKcal: Int,
    useMetric: Boolean,
    onDismiss: () -> Unit,
) {
    ChompassDialog(onDismissRequest = onDismiss, scrollable = true) {
        WatchWorkoutDetail(workout, daySteps, dayMeasuredActiveKcal, useMetric)
        ChompassDialogActions(primaryText = stringResource(R.string.action_close), onPrimary = onDismiss)
    }
}

/** Content of [WatchWorkoutDialog] above its action: the header, the facts and the note. */
@Composable
internal fun WatchWorkoutDetail(
    workout: WatchWorkout,
    daySteps: Long,
    dayMeasuredActiveKcal: Int,
    useMetric: Boolean,
) {
    val context = LocalContext.current
    val colors = AvenTheme.colors
    val start = remember(workout.startMillis) { formatClockMillis(context, workout.startMillis) }
    val end = remember(workout.endMillis) { formatClockMillis(context, workout.endMillis) }
    val facts = buildList {
        add(
            WorkoutFact(
                AvenIcons.Outlined.Schedule,
                stringResource(R.string.watch_workout_fact_time),
                stringResource(R.string.watch_workout_clock_range, start, end),
            ),
        )
        add(
            WorkoutFact(
                AvenIcons.Outlined.Timer,
                stringResource(R.string.watch_workout_fact_duration),
                stringResource(R.string.watch_workout_minutes, workout.durationMinutes),
            ),
        )
        workout.distanceMeters?.let {
            add(
                WorkoutFact(
                    AvenIcons.Outlined.Straighten,
                    stringResource(R.string.watch_workout_fact_distance),
                    UnitFormat.distance(it, useMetric),
                ),
            )
        }
        workout.paceSecondsPerKm?.let {
            add(
                WorkoutFact(
                    AvenIcons.Outlined.Speed,
                    stringResource(R.string.watch_workout_fact_pace),
                    UnitFormat.pace(it, useMetric),
                ),
            )
        }
        workout.steps?.takeIf { it > 0 }?.let { steps ->
            add(
                WorkoutFact(
                    AvenIcons.AutoMirrored.Outlined.DirectionsWalk,
                    stringResource(R.string.home_steps_label),
                    LocaleFormat.integer(steps),
                    suffix = if (daySteps >= steps) {
                        stringResource(R.string.watch_workout_of_day_total, LocaleFormat.integer(daySteps))
                    } else {
                        null
                    },
                ),
            )
        }
        workout.activeKcal?.let {
            add(
                WorkoutFact(
                    AvenIcons.Outlined.LocalFireDepartment,
                    stringResource(R.string.watch_workout_fact_burn),
                    energyText(it),
                ),
            )
        }
    }
    val heartRate = workout.avgHeartRate?.let { avg ->
        workout.maxHeartRate?.let { max -> stringResource(R.string.watch_workout_heart_rate, avg, max) }
            ?: stringResource(R.string.watch_workout_heart_rate_avg, avg)
    }
    val note = listOfNotNull(
        WatchWorkout.sourceName(workout.source)?.let { stringResource(R.string.watch_workout_source, it) },
        if (dayMeasuredActiveKcal > 0) {
            stringResource(R.string.watch_workout_counted_note, energyText(dayMeasuredActiveKcal))
        } else {
            stringResource(R.string.watch_workout_counted_steps_note)
        },
    ).joinToString(" ")

    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s16)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        ) {
            AvenBubble(
                workoutTypeIcon(workout.type),
                size = 40.dp,
                iconSize = 22.dp,
                tint = colors.primary,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
                Text(
                    stringResource(R.string.watch_workout_overline).uppercase(LocaleFormat.displayLocale()),
                    style = AvenType.overline,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ChompassDialogTitle(workoutName(workout))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            facts.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                    pair.forEach { WorkoutFactCell(it, Modifier.weight(1f)) }
                }
            }
            if (heartRate != null) {
                WorkoutFactCell(
                    WorkoutFact(
                        AvenIcons.Outlined.Favorite,
                        stringResource(R.string.watch_workout_fact_heart_rate),
                        heartRate,
                    ),
                    Modifier.fillMaxWidth(),
                )
            }
        }
        Text(note, style = AvenType.caption, color = colors.onSurfaceVariant)
    }
}

internal class WorkoutFact(
    val icon: ImageVector,
    val label: String,
    val value: String,
    /** Muted text after the value (« sur 6 482 »). */
    val suffix: String? = null,
)

/** One cell of [WatchWorkoutDialog] (mockup `.wd-cell`): icon and label, then the value. */
@Composable
internal fun WorkoutFactCell(fact: WorkoutFact, modifier: Modifier = Modifier) {
    val colors = AvenTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(AvenRadius.md))
            .background(colors.onSurface.copy(alpha = 0.06f))
            .padding(horizontal = AvenSpace.s12, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s4),
        ) {
            Icon(fact.icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(
                fact.label,
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(fact.value, style = AvenType.numSm.tabular(), color = colors.onSurface)
            fact.suffix?.let {
                Text(
                    " $it",
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The companion app's own title, else the localized type (« Course », « Marche »…). */
@Composable
internal fun workoutName(workout: WatchWorkout): String =
    workout.title ?: stringResource(workoutTypeLabel(workout.type))

@StringRes
internal fun workoutTypeLabel(type: String): Int = when (type) {
    WatchWorkout.TYPE_RUNNING -> R.string.watch_workout_type_running
    WatchWorkout.TYPE_WALKING -> R.string.watch_workout_type_walking
    WatchWorkout.TYPE_CYCLING -> R.string.watch_workout_type_cycling
    WatchWorkout.TYPE_SWIMMING -> R.string.watch_workout_type_swimming
    WatchWorkout.TYPE_HIKING -> R.string.watch_workout_type_hiking
    WatchWorkout.TYPE_STRENGTH -> R.string.watch_workout_type_strength
    else -> R.string.watch_workout_type_other
}

internal fun workoutTypeIcon(type: String): ImageVector = when (type) {
    WatchWorkout.TYPE_WALKING -> AvenIcons.AutoMirrored.Outlined.DirectionsWalk
    WatchWorkout.TYPE_CYCLING -> AvenIcons.AutoMirrored.Outlined.DirectionsBike
    WatchWorkout.TYPE_SWIMMING -> AvenIcons.Outlined.Pool
    WatchWorkout.TYPE_HIKING -> AvenIcons.Outlined.Hiking
    WatchWorkout.TYPE_STRENGTH -> AvenIcons.Outlined.FitnessCenter
    else -> AvenIcons.AutoMirrored.Outlined.DirectionsRun
}
