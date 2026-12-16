package app.chompass.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.EnergyFormat
import app.chompass.models.UnitFormat
import app.chompass.models.WatchWorkout
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.tabular
import app.chompass.ui.util.formatClockMillis
import java.text.NumberFormat

/**
 * « Séances de la montre » under the « Dépense active » list (AvenCals): one read-only row per
 * workout started on the watch — type, start – end · duration · distance, the share of the
 * day's steps, and the kcal. Display only: the note says the figures are already inside the
 * measured burn and the steps, nothing is added to the gauge.
 */
@Composable
internal fun WatchWorkoutsSection(
    workouts: List<WatchWorkout>,
    dayActiveKcal: Int,
    daySteps: Long,
    useMetric: Boolean,
) {
    if (workouts.isEmpty()) return
    val unit = LocalEnergyUnit.current
    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        Text(
            stringResource(R.string.watch_workouts_title),
            style = AvenType.titleSection,
            modifier = Modifier.padding(start = AvenSpace.s4, end = AvenSpace.s4, top = AvenSpace.s4),
        )
        AvenListCard {
            workouts.forEach { WatchWorkoutRow(it, daySteps, useMetric) }
        }
        Text(
            stringResource(
                R.string.watch_workouts_note,
                "${EnergyFormat.quantity(dayActiveKcal, unit)} ${energyUnitLabel()}",
            ),
            style = AvenType.caption,
            color = AvenTheme.colors.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = AvenSpace.s4),
        )
    }
}

@Composable
private fun WatchWorkoutRow(workout: WatchWorkout, daySteps: Long, useMetric: Boolean) {
    val context = LocalContext.current
    val numbers = remember { NumberFormat.getIntegerInstance() }
    val start = remember(workout.startMillis) { formatClockMillis(context, workout.startMillis) }
    val end = remember(workout.endMillis) { formatClockMillis(context, workout.endMillis) }
    val details = buildList {
        add(stringResource(R.string.watch_workout_time_range, start, end, workout.durationMinutes))
        workout.distanceMeters?.let { add(UnitFormat.distance(it, useMetric)) }
        workout.paceSecondsPerKm?.let { add(UnitFormat.pace(it, useMetric)) }
        workout.steps?.takeIf { it > 0 }?.let { steps ->
            add(
                if (daySteps >= steps) {
                    stringResource(R.string.watch_workout_steps_of_total, numbers.format(steps), numbers.format(daySteps))
                } else {
                    stringResource(R.string.watch_workout_steps, numbers.format(steps))
                },
            )
        }
        val avg = workout.avgHeartRate
        val max = workout.maxHeartRate
        when {
            avg != null && max != null -> add(stringResource(R.string.watch_workout_heart_rate, avg, max))
            avg != null -> add(stringResource(R.string.watch_workout_heart_rate_avg, avg))
        }
    }.joinToString(" · ")
    // Read-only: no click, no delete — the workout belongs to the watch app.
    AvenListRow(onClick = null) {
        Icon(
            AvenIcons.AutoMirrored.Filled.DirectionsRun,
            contentDescription = null,
            tint = AvenTheme.colors.energyActive,
            modifier = Modifier.size(22.dp),
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
        ) {
            Text(
                workout.title ?: stringResource(workoutTypeLabel(workout.type)),
                style = AvenType.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                details,
                style = AvenType.caption.tabular(),
                color = AvenTheme.colors.onSurfaceVariant,
                maxLines = 3,
            )
        }
        workout.activeKcal?.let { kcal ->
            Text(
                "${EnergyFormat.quantity(kcal, LocalEnergyUnit.current)} ${energyUnitLabel()}",
                style = AvenType.numSm.tabular(),
                color = AvenTheme.colors.energyActive,
                maxLines = 1,
            )
        }
    }
}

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
