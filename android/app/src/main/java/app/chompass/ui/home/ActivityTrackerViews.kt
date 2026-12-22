package app.chompass.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.ActivityTrackerContent
import app.chompass.models.EnergyFormat
import app.chompass.models.LocaleFormat
import app.chompass.models.ManualActiveEntry
import app.chompass.models.OpenGymLink
import app.chompass.models.UnitFormat
import app.chompass.models.WatchWorkout
import app.chompass.ui.components.AvenBubble
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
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
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.tabular
import app.chompass.ui.util.formatClockMillis
import java.time.Instant

// « Activités physiques » (AvenCals, mockup `activitiesRow()` / `activitiesSheet()`): a tracker
// of « Suivis » that lists the day's activities — watch workouts, added OpenGym workouts,
// hand-logged burns — and the rest of the day's measured burn, each family shown or left
// out in Settings. Display only: the figures are those of « Dépense active », whose total
// never depends on what is listed here.

/** One activity of the day, as the tracker lists it. */
internal sealed interface DayActivity {
    /** Start of a workout, or when a burn was logged: the day's order. Null when unknown. */
    val timeMillis: Long?
    val minutes: Int?
    val kcal: Int?

    /** A workout started on a watch (its kcal are a share of the day's measured burn). */
    data class Watch(val workout: WatchWorkout) : DayActivity {
        override val timeMillis: Long get() = workout.startMillis
        override val minutes: Int get() = workout.durationMinutes
        override val kcal: Int? get() = workout.activeKcal
    }

    /** An OpenGym workout added to the budget. */
    data class OpenGym(val entry: ManualActiveEntry, val link: OpenGymLink) : DayActivity {
        override val timeMillis: Long get() = link.startMillis
        override val minutes: Int get() = ((link.endMillis - link.startMillis) / 60_000L).toInt().coerceAtLeast(0)
        override val kcal: Int get() = entry.calories
    }

    /** A burn logged by hand: a name and kcal, no duration. */
    data class Manual(val entry: ManualActiveEntry) : DayActivity {
        override val timeMillis: Long? get() = entry.createdAtMillis
        override val minutes: Int? get() = null
        override val kcal: Int get() = entry.calories
    }
}

/** What the tracker shows for a day: the activities in the day's order, then the rest of the day. */
internal data class DayActivities(
    val items: List<DayActivity>,
    /** The measured burn outside the watch workouts; 0 when there is none or the tracker leaves it out. */
    val restKcal: Int,
) {
    val totalMinutes: Int get() = items.sumOf { it.minutes ?: 0 }

    /** The kcal of the listed rows; with everything shown, the day total of « Dépense active ». */
    val listedKcal: Int get() = items.sumOf { it.kcal ?: 0 } + restKcal

    /** Distance of the listed watch workouts, in metres. */
    val distanceMeters: Int get() = watchWorkouts.sumOf { it.distanceMeters ?: 0 }

    val watchWorkouts: List<WatchWorkout> get() = items.mapNotNull { (it as? DayActivity.Watch)?.workout }

    /** Nothing to list: no activity and no rest of the day. */
    val isEmpty: Boolean get() = items.isEmpty() && restKcal <= 0
}

internal fun dayActivities(
    content: ActivityTrackerContent,
    entries: List<ManualActiveEntry>,
    workouts: List<WatchWorkout>,
    measuredActiveKcal: Int,
): DayActivities {
    val items = buildList<DayActivity> {
        if (content.watchWorkouts) workouts.forEach { add(DayActivity.Watch(it)) }
        entries.forEach { entry ->
            val link = entry.openGym
            when {
                link != null -> if (content.openGymWorkouts) add(DayActivity.OpenGym(entry, link))
                content.manualBurns -> add(DayActivity.Manual(entry))
            }
        }
    }.sortedWith(compareBy(nullsLast()) { it.timeMillis })
    // The rest is what was measured outside ALL the watch workouts, listed or not.
    val rest = if (content.restOfDay) activeBurnBreakdown(entries, measuredActiveKcal, workouts).restKcal else 0
    return DayActivities(items, rest)
}

/** « 1 h 29 min » / « 45 min ». */
@Composable
internal fun activityDuration(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> stringResource(R.string.fasting_duration_h_m, h, m)
        h > 0 -> stringResource(R.string.fasting_duration_h, h)
        else -> stringResource(R.string.fasting_duration_m, m)
    }
}

@Composable
private fun activityName(activity: DayActivity): String = when (activity) {
    is DayActivity.Watch -> workoutName(activity.workout)
    is DayActivity.OpenGym -> activity.entry.name
    is DayActivity.Manual -> activity.entry.name
}

private fun activityIcon(activity: DayActivity): ImageVector = when (activity) {
    is DayActivity.Watch -> workoutTypeIcon(activity.workout.type)
    is DayActivity.OpenGym -> AvenIcons.Outlined.FitnessCenter
    is DayActivity.Manual -> AvenIcons.Outlined.EditNote
}

/**
 * The tracker's own row in « Suivis »: the label, then how many activities and how long
 * (« 4 · 2 h 28 min »), or « Aucune ce jour », and the chevron of a row that opens a detail.
 * No bar: there is no goal. As tall as the 36 bubble, so the one line sits in its middle.
 */
@Composable
internal fun ActivitiesTrackerRow(activities: DayActivities, modifier: Modifier = Modifier) {
    val colors = AvenTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.activities_title),
            style = AvenType.body,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (activities.items.isEmpty()) {
            Text(
                stringResource(R.string.activities_none_today),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        } else {
            Text(
                LocaleFormat.integer(activities.items.size),
                style = AvenType.numSm.tabular(),
                color = colors.onSurface,
                maxLines = 1,
            )
            if (activities.totalMinutes > 0) {
                Text(
                    " · " + activityDuration(activities.totalMinutes),
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        TrackerChevron()
    }
}

/**
 * The rows nested under the tracker (see [TrackerChildRows]): one per activity (type icon,
 * name, duration or logging time, kcal), then « Reste de la journée » when it is listed.
 */
@Composable
internal fun activityTrackerChildren(
    activities: DayActivities,
    onOpen: (DayActivity) -> Unit,
    onOpenActiveBurn: () -> Unit,
): List<TrackerChild> {
    val context = LocalContext.current
    val energyUnit = LocalEnergyUnit.current
    val unit = energyUnitLabel()
    val openLabel = stringResource(R.string.cd_activity_open)
    val children = activities.items.map { activity ->
        TrackerChild(
            icon = activityIcon(activity),
            name = activityName(activity),
            meta = activity.minutes?.let { activityDuration(it) }
                ?: activity.timeMillis?.let { formatClockMillis(context, it) },
            value = activity.kcal?.let { EnergyFormat.quantity(it, energyUnit).toString() },
            unit = unit,
            onClickLabel = openLabel,
            onClick = { onOpen(activity) },
        )
    }
    if (activities.restKcal <= 0) return children
    return children + TrackerChild(
        icon = AvenIcons.Outlined.Watch,
        name = stringResource(R.string.watch_rest_of_day),
        meta = null,
        value = EnergyFormat.quantity(activities.restKcal, energyUnit).toString(),
        unit = unit,
        onClickLabel = stringResource(R.string.activities_open_active_burn),
        onClick = onOpenActiveBurn,
    )
}

/**
 * « Activités physiques » sheet (mockup `activitiesSheet()`), opened from the tracker: how
 * many activities, their duration, kcal, distance and steps, then each one in detail and
 * the rest of the day. A tap on a row opens what it has: a watch workout's detail, an
 * OpenGym workout's sheet, or « Dépense active » for a hand-logged burn and the rest.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivitiesSheet(
    activities: DayActivities,
    daySteps: Long,
    useMetric: Boolean,
    onOpen: (DayActivity) -> Unit,
    onOpenActiveBurn: () -> Unit,
    onDismiss: () -> Unit,
) {
    ChompassPinnedFooterSheet(
        onDismiss = onDismiss,
        toolbar = {
            SheetReviewToolbar(
                title = stringResource(R.string.activities_title),
                onCancel = onDismiss,
                pinned = true,
                cancelLabel = stringResource(R.string.action_close),
            )
        },
        footer = { Spacer(Modifier.fillMaxWidth().navigationBarsPadding()) },
    ) {
        ActivitiesSheetBody(
            activities = activities,
            daySteps = daySteps,
            useMetric = useMetric,
            onOpen = onOpen,
            onOpenActiveBurn = onOpenActiveBurn,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalPinnedToolbarHeight.current)
                .avenSheetBodyPadding(),
        )
    }
}

/** Body of [ActivitiesSheet] (rendered on its own in previews). */
@Composable
internal fun ActivitiesSheetBody(
    activities: DayActivities,
    daySteps: Long,
    useMetric: Boolean,
    onOpen: (DayActivity) -> Unit,
    onOpenActiveBurn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AvenTheme.colors
    Column(modifier, verticalArrangement = AvenSheetBody.arrangement) {
        if (activities.isEmpty) {
            ActivitiesEmptyCard()
        } else {
            ActivitiesSummaryCard(activities, daySteps, useMetric)
            AvenListCard {
                activities.items.forEach { activity ->
                    ActivityRow(activity, useMetric, onClick = { onOpen(activity) })
                }
                if (activities.restKcal > 0) ActivityRestRow(activities.restKcal, onClick = onOpenActiveBurn)
            }
        }
        Text(
            stringResource(R.string.activities_note),
            style = AvenType.caption,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AvenSpace.s4),
        )
        AvenButton(
            text = stringResource(R.string.activities_open_active_burn),
            onClick = onOpenActiveBurn,
            variant = AvenButtonVariant.Text,
        )
    }
}

/**
 * The day at a glance: the number of activities, then two columns of figures — duration,
 * the kcal of the listed rows, and the distance and steps of the watch workouts when any.
 */
@Composable
private fun ActivitiesSummaryCard(activities: DayActivities, daySteps: Long, useMetric: Boolean) {
    val colors = AvenTheme.colors
    val count = activities.items.size
    val workoutSteps = remember(activities, daySteps) {
        stepsBreakdown(activities.watchWorkouts, daySteps).workoutSteps
    }
    val facts = buildList {
        add(
            WorkoutFact(
                AvenIcons.Outlined.Timer,
                stringResource(R.string.watch_workout_fact_duration),
                activityDuration(activities.totalMinutes),
            ),
        )
        add(
            WorkoutFact(
                AvenIcons.Outlined.LocalFireDepartment,
                stringResource(R.string.watch_workout_fact_burn),
                energyText(activities.listedKcal),
            ),
        )
        if (activities.distanceMeters > 0) {
            add(
                WorkoutFact(
                    AvenIcons.Outlined.Straighten,
                    stringResource(R.string.watch_workout_fact_distance),
                    UnitFormat.distance(activities.distanceMeters, useMetric),
                ),
            )
        }
        if (workoutSteps > 0) {
            add(
                WorkoutFact(
                    AvenIcons.AutoMirrored.Outlined.DirectionsWalk,
                    stringResource(R.string.activities_fact_workout_steps),
                    LocaleFormat.integer(workoutSteps),
                ),
            )
        }
    }
    ChompassSurfaceColumn(padding = 0.dp) {
        Column(
            Modifier.padding(horizontal = AvenSpace.s16, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
                Text(LocaleFormat.integer(count), style = AvenType.numLg.tabular(), color = colors.onSurface)
                Text(
                    " " + pluralStringResource(R.plurals.activities_that_day, count),
                    style = AvenType.caption,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = AvenSpace.s4),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                facts.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                        pair.forEach { WorkoutFactCell(it, Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivitiesEmptyCard() {
    val colors = AvenTheme.colors
    ChompassSurfaceColumn(padding = AvenSpace.s24) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        ) {
            AvenBubble(AvenIcons.Outlined.Sprint, size = 48.dp, iconSize = 24.dp)
            Text(stringResource(R.string.activities_empty_title), style = AvenType.body, color = colors.onSurface)
            Text(
                stringResource(R.string.activities_empty_hint),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * An activity in the sheet's list: its bubble, the name over when it happened and what is
 * known about it (where it comes from first), then its kcal.
 */
@Composable
private fun ActivityRow(activity: DayActivity, useMetric: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val colors = AvenTheme.colors
    val timeLine: String
    val detailLine: String?
    when (activity) {
        is DayActivity.Watch -> {
            val w = activity.workout
            timeLine = stringResource(
                R.string.watch_workout_time_range,
                formatClockMillis(context, w.startMillis),
                formatClockMillis(context, w.endMillis),
                w.durationMinutes,
            )
            detailLine = listOfNotNull(
                stringResource(R.string.activities_source_watch),
                w.distanceMeters?.let { UnitFormat.distance(it, useMetric) },
                w.paceSecondsPerKm?.let { UnitFormat.pace(it, useMetric) },
                w.steps?.takeIf { it > 0 }?.let {
                    LocaleFormat.integer(it) + " " + stringResource(R.string.steps_unit)
                },
            ).joinToString(" · ")
        }
        is DayActivity.OpenGym -> {
            val start = Instant.ofEpochMilli(activity.link.startMillis)
            val end = Instant.ofEpochMilli(activity.link.endMillis)
            val date = activity.entry.localDate()
            timeLine = stringResource(
                R.string.opengym_row_meta,
                openGymTimeRange(context, start, end, date, date),
                openGymDuration((end.epochSecond - start.epochSecond).coerceAtLeast(0)),
            )
            // The time line already ends on « OpenGym »: only the sets are left to say.
            detailLine = activity.link.sets.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.opengym_sets, it, it) }
        }
        is DayActivity.Manual -> {
            timeLine = activity.entry.createdAtMillis
                ?.let { stringResource(R.string.activities_logged_at, formatClockMillis(context, it)) }
                ?: stringResource(R.string.activities_source_manual)
            detailLine = null
        }
    }
    AvenListRow(onClick = onClick, onClickLabel = stringResource(R.string.cd_activity_open)) {
        AvenBubble(activityIcon(activity), size = 36.dp, iconSize = 20.dp, tint = colors.energyActive)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
            Text(activityName(activity), style = AvenType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(timeLine, style = AvenType.caption.tabular(), color = colors.onSurfaceVariant, maxLines = 2)
            if (detailLine != null) {
                Text(detailLine, style = AvenType.caption.tabular(), color = colors.onSurfaceVariant, maxLines = 2)
            }
        }
        activity.kcal?.let { ActivityKcal(it) }
        WorkoutChevron()
    }
}

/** What the watch measured outside the workouts; a tap opens « Dépense active », where it counts. */
@Composable
private fun ActivityRestRow(kcal: Int, onClick: () -> Unit) {
    val colors = AvenTheme.colors
    AvenListRow(onClick = onClick, onClickLabel = stringResource(R.string.activities_open_active_burn)) {
        AvenBubble(
            AvenIcons.Outlined.Watch,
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
                stringResource(R.string.activities_source_watch) + " · " +
                    stringResource(R.string.watch_rest_of_day_detail),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                maxLines = 2,
            )
        }
        ActivityKcal(kcal)
        WorkoutChevron()
    }
}

/** « 214 » in `num-sm` and its unit in the muted caption. */
@Composable
private fun ActivityKcal(kcal: Int) {
    val colors = AvenTheme.colors
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
        Text(
            EnergyFormat.quantity(kcal, LocalEnergyUnit.current).toString(),
            style = AvenType.numSm.tabular(),
            color = colors.onSurface,
            maxLines = 1,
        )
        Text(" " + energyUnitLabel(), style = AvenType.caption, color = colors.onSurfaceVariant, maxLines = 1)
    }
}
