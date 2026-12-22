package app.chompass.ui.home

import androidx.annotation.StringRes
import app.chompass.models.WatchWorkout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import app.chompass.ui.theme.AvenMiniShape
import app.chompass.ui.components.AvenMiniBadge
import app.chompass.ui.components.AnimatedNumberText
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.LocaleFormat
import app.chompass.ui.components.AvenTrackerBar
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.theme.AvenCardShape
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.CapsuleShape
import app.chompass.ui.theme.tabular
import kotlin.math.roundToInt

// Home groups of the mockup (« AvenCals prototype mobile », design v3): the macro
// card under the gauge (`bars()` + « Voir plus »), the grouped « Suivis » list
// (`A.trackRow`, E2) and the section header both share.

/** One line of [HomeMacroLinesCard] (mockup `A.macroLine`). */
@Immutable
internal data class HomeMacroLine(
    val label: String,
    /** Label tone: the macro's text role (carbs read `macro-carbs-text`, R21). */
    val textColor: Color,
    val barColor: Color,
    val current: Double,
    val goal: Double,
    val unit: String,
    /** A floor (fat): reaching the goal is "minimum met", never "over". */
    val isFloor: Boolean = false,
)

/**
 * The macro card under the gauge: one line per Home nutrient (label in its tone,
 * eaten / goal, a 6 dp bar, then "X g left", "X g over" with the error icon, or
 * the reached tick, R23), and « Voir plus » at the bottom right opening the
 * Nutrition sheet. A macro over its goal hatches the end of its bar in `error`.
 */
@Composable
internal fun HomeMacroLinesCard(
    lines: List<HomeMacroLine>,
    onViewMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .homeCard(AvenTheme.colors.surfaceContainer)
            .padding(start = AvenSpace.s16, top = AvenSpace.s16, end = AvenSpace.s16, bottom = AvenSpace.s8),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        lines.forEach { HomeMacroLineRow(it) }
        Row(
            Modifier
                .fillMaxWidth()
                .offset(x = AvenSpace.s8),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                Modifier
                    .clip(CapsuleShape)
                    .clickable(onClick = onViewMore),
            ) {
                ViewMoreButton()
            }
        }
    }
}

@Composable
internal fun HomeMacroLineRow(line: HomeMacroLine) {
    val colors = AvenTheme.colors
    val goal = line.goal
    val progress = if (goal > 0) (line.current / goal).toFloat().coerceIn(0f, 1f) else 0f
    val over = goal > 0 && !line.isFloor && line.current.roundToInt() > goal.roundToInt()
    val overFraction = if (over) ((line.current - goal) / line.current).toFloat().coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                line.label,
                style = AvenType.label,
                color = line.textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                LocaleFormat.integer(line.current.roundToInt()),
                style = AvenType.numSm,
                color = colors.onSurface,
            )
            if (goal > 0) {
                Text(
                    " / " + LocaleFormat.integer(goal.roundToInt()) + " " + line.unit,
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        AvenTrackerBar(
            progress = progress,
            color = line.barColor,
            overFraction = overFraction,
            overColor = colors.error,
        )
        val status = remember(line.current, goal, line.isFloor) {
            nutritionLineStatus(line.current, goal, line.isFloor)
        }
        if (status != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                NutritionStatusLine(status, line.unit)
            }
        }
    }
}

/** One row of [HomeTrackersGroup]: its icon bubble, then the tracker's own row. */
@Immutable
internal class HomeTrackerEntry(
    val key: String,
    val icon: ImageVector,
    val color: Color,
    /** Trailing quick add (mockup `.a-plus`), see [TrackerQuickAddButton]; null for none. */
    val action: (@Composable () -> Unit)? = null,
    /** Opens the tracker's detail (« Activités physiques »): the bubble and the row become one button. */
    val onClick: (() -> Unit)? = null,
    val onClickLabel: String? = null,
    /**
     * Rows nested under the tracker (mockup `.trk-kids`: the day's activities under
     * « Activités physiques », see [TrackerChildRows]), hung on a tree line that starts
     * under the bubble. Null for none.
     */
    val children: (@Composable () -> Unit)? = null,
    val content: @Composable () -> Unit,
)

/**
 * « Suivis » (E2, mockup `A.trackRow`): steps, fasting, water, nicotine and caffeine
 * in one list card instead of a card each. Each row leads with a 36 dp bubble of
 * its tone at 18 %, rows are split by hairlines. Nothing when no tracker is on.
 */
@Composable
internal fun HomeTrackersGroup(
    entries: List<HomeTrackerEntry>,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        HomeGroupHeader(stringResource(R.string.add_food_trackers_section))
        Column(
            Modifier
                .fillMaxWidth()
                .homeCard(AvenTheme.colors.surfaceContainerLow),
        ) {
            entries.forEachIndexed { index, entry ->
                if (index > 0) HomeHairline()
                val children = entry.children
                val onClick = entry.onClick
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (onClick != null) {
                                Modifier.clickable(
                                    onClickLabel = entry.onClickLabel,
                                    role = Role.Button,
                                    onClick = onClick,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(
                            start = AvenSpace.s16,
                            end = AvenSpace.s16,
                            top = AvenSpace.s12,
                            bottom = if (children != null) TrackerChildrenGap else AvenSpace.s12,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
                    verticalAlignment = Alignment.Top,
                ) {
                    TrackerBubble(entry.icon, entry.color)
                    Box(Modifier.weight(1f)) { entry.content() }
                    entry.action?.invoke()
                }
                if (children != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = AvenSpace.s16, end = AvenSpace.s16, bottom = TrackerChildrenGap),
                    ) { children() }
                }
            }
        }
    }
}

/**
 * Space above « Suivis », under the macro card. Tighter than the 24 between
 * Home groups: the card's « Voir plus » already sits on a 48 dp touch target.
 */
internal val SuivisTopGap = AvenSpace.s12

/** Section title of a Home group (mockup `.a-ghd`): `title-section`, 4 in from the card edge. */
@Composable
internal fun HomeGroupHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = AvenType.titleSection,
        color = AvenTheme.colors.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(horizontal = AvenSpace.s4)
            .semantics { heading() },
    )
}

/**
 * Steps as a « Suivis » row: the label, steps / goal on the right and the bar in
 * `primary` (the mockup's steps tone).
 */
@Composable
internal fun StepsTrackerRow(
    steps: Long,
    goal: Int,
    modifier: Modifier = Modifier,
) {
    val colors = AvenTheme.colors
    val progress = if (goal > 0) (steps.toFloat() / goal).coerceIn(0f, 1f) else 0f
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TrackerRowGap)) {
        TrackerRowHeader(
            label = stringResource(R.string.home_steps_label),
            value = LocaleFormat.integer(steps),
            goal = if (goal > 0) LocaleFormat.integer(goal) else null,
        )
        if (goal > 0) AvenTrackerBar(progress = progress, color = colors.primary)
    }
}

/** Chevron of a row that opens a detail (mockup `chevron_right` 18, muted). */
@Composable
internal fun TrackerChevron() {
    Icon(
        AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = AvenTheme.colors.onSurfaceVariant,
        modifier = Modifier
            .padding(start = AvenSpace.s2)
            .size(18.dp),
    )
}

/**
 * The day's steps split between the watch workouts and the rest of the day (AvenCals). Both
 * come from the same deduplicated Health Connect counts: a workout's steps are a share of the
 * day, never added to it.
 */
internal data class StepsBreakdown(
    val daySteps: Long,
    /** The watch workouts that counted steps, oldest first: a ride or a swim is left out. */
    val workouts: List<WatchWorkout>,
    /** Steps taken during [workouts], capped at the day total. */
    val workoutSteps: Long,
    val restSteps: Long,
) {
    /** [steps] as a share of the day, 0–100; null without a day total. */
    fun percentOfDay(steps: Long): Int? =
        if (daySteps > 0) (steps * 100.0 / daySteps).roundToInt().coerceIn(0, 100) else null
}

internal fun stepsBreakdown(workouts: List<WatchWorkout>, daySteps: Long): StepsBreakdown {
    val day = daySteps.coerceAtLeast(0L)
    val counted = workouts.filter { (it.steps ?: 0L) > 0L }.sortedBy { it.startMillis }
    val inWorkouts = counted.sumOf { it.steps ?: 0L }.coerceAtMost(day)
    return StepsBreakdown(day, counted, inWorkouts, day - inWorkouts)
}

/** One row nested under a tracker (mockup `.trk-kid`): the least to read, and where a tap leads. */
@Immutable
internal class TrackerChild(
    val icon: ImageVector,
    val name: String,
    /** Muted text after the name (a duration, a time); null for none. */
    val meta: String?,
    /** The figure on the right and its unit (« 214 » « kcal »); null when unknown. */
    val value: String?,
    val unit: String?,
    val onClickLabel: String,
    val onClick: () -> Unit,
)

/**
 * The rows nested under a tracker (mockup `.trk-kids`: the day's activities under
 * « Activités physiques »): one 44 row per child (icon in [tint], name, meta, its figure,
 * a chevron), hung on a tree line that starts under the tracker's bubble.
 */
@Composable
internal fun TrackerChildRows(
    children: List<TrackerChild>,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val colors = AvenTheme.colors
    val line = colors.outlineVariant
    Column(modifier.fillMaxWidth().padding(start = TreeTrunkInset)) {
        children.forEachIndexed { index, child ->
            val last = index == children.lastIndex
            Row(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val stroke = TreeStroke.toPx()
                        val x = stroke / 2
                        val mid = size.height / 2
                        // Trunk down to this row's branch, on to the next row unless it is the last.
                        drawLine(
                            line,
                            Offset(x, if (index == 0) -TreeTrunkRise.toPx() else 0f),
                            Offset(x, if (last) mid else size.height),
                            stroke,
                            StrokeCap.Round,
                        )
                        drawLine(line, Offset(x, mid), Offset(TreeBranch.toPx(), mid), stroke, StrokeCap.Round)
                        if (index > 0) {
                            val hair = AvenSize.hairline.toPx()
                            drawLine(line, Offset(TreeChildInset.toPx(), 0f), Offset(size.width, 0f), hair)
                        }
                    }
                    .clip(RoundedCornerShape(AvenRadius.sm))
                    .clickable(
                        onClickLabel = child.onClickLabel,
                        role = Role.Button,
                        onClick = child.onClick,
                    )
                    .heightIn(min = TreeRowHeight)
                    .padding(start = TreeChildInset)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
            ) {
                Icon(child.icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
                ) {
                    Text(
                        child.name,
                        style = AvenType.body,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (child.meta != null) {
                        Text(
                            child.meta,
                            style = AvenType.caption.tabular(),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                if (child.value != null) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(child.value, style = AvenType.numSm.tabular(), color = colors.onSurface, maxLines = 1)
                        if (child.unit != null) {
                            Text(
                                " ${child.unit}",
                                style = AvenType.caption,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
                TrackerChevron()
            }
        }
    }
}

/** Under a tracker's header, above and below its nested rows (mockup `.trk-kids` margins, 6). */
private val TrackerChildrenGap = 6.dp

// Tree line of [TrackerChildRows] (mockup `.trk-kids`): a 2 trunk under the centre of the
// 36 bubble, a 13 branch to each row, the row's content 19 in from the trunk.
private val TreeTrunkInset = 17.dp
private val TreeStroke = 2.dp
private val TreeTrunkRise = 2.dp
private val TreeBranch = 13.dp
private val TreeChildInset = 19.dp
private val TreeRowHeight = 44.dp

/** Gap between a « Suivis » row's lines (mockup `A.trackRow` column, 6). */
internal val TrackerRowGap = 6.dp

/**
 * First line of a « Suivis » row (mockup `A.trackRow`): the label in `body`
 * with an optional `.a-mini` badge (upper-cased, the mockup's overline),
 * then the value in `num-sm` and « / goal unit » in the muted caption.
 *
 * @param valueColor `on-surface`; `warning` past a nicotine or caffeine limit.
 * @param valueSuffix muted text after the value when the tracker has no
 *   « / goal » form (« sur 8 h de repas »).
 */
@Composable
internal fun TrackerRowHeader(
    label: String,
    value: String,
    goal: String?,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onBadgeClick: (() -> Unit)? = null,
    valueColor: Color = AvenTheme.colors.onSurface,
    valueSuffix: String? = null,
    animateValue: Boolean = false,
) {
    val colors = AvenTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        ) {
            Text(
                label,
                style = AvenType.body,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (badge != null) {
                AvenMiniBadge(
                    badge.uppercase(LocaleFormat.displayLocale()),
                    modifier = if (onBadgeClick != null) {
                        Modifier
                            .clip(AvenMiniShape)
                            .clickable(role = Role.Button, onClick = onBadgeClick)
                    } else {
                        Modifier
                    },
                )
            }
        }
        if (animateValue) {
            AnimatedNumberText(value = value, style = AvenType.numSm, color = valueColor)
        } else {
            Text(value, style = AvenType.numSm, color = valueColor, maxLines = 1)
        }
        val tail = goal?.let { " / $it" } ?: valueSuffix
        if (tail != null) {
            Text(
                tail,
                style = AvenType.caption.tabular(),
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/**
 * Splits a localized « 1250 / 2000 ml » progress string at its « / » into the
 * value and the goal part; no « / » (no goal set) keeps it whole as the value.
 */
internal fun splitTrackerProgress(text: String): Pair<String, String?> {
    val at = text.indexOf(" / ")
    return if (at < 0) text to null else text.substring(0, at) to text.substring(at + 3)
}

/** Trailing quick add of a « Suivis » row (mockup `.a-plus`): `add` 24 in `primary`, 48 target. */
@Composable
internal fun TrackerQuickAddButton(contentDescription: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            AvenIcons.Filled.Add,
            contentDescription = contentDescription,
            tint = AvenTheme.colors.primary,
            modifier = Modifier.size(AvenSize.icon),
        )
    }
}

@Composable
private fun TrackerBubble(icon: ImageVector, color: Color) {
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

@Composable
internal fun HomeHairline() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(AvenSize.hairline)
            .background(AvenTheme.colors.outlineVariant),
    )
}

/** Home card chrome (mockup `.a-card` / `.a-list`): the fill, `radius-xl`, a hairline. */
@Composable
internal fun Modifier.homeCard(fill: Color): Modifier = this
    .clip(AvenCardShape)
    .background(fill)
    .border(AvenSize.hairline, AvenTheme.colors.outlineVariant, AvenCardShape)

/** Icons of the « Suivis » rows, outlines as in the mockup. */
internal object HomeTrackerIcons {
    val Steps: ImageVector get() = AvenIcons.AutoMirrored.Outlined.DirectionsWalk
    val Activities: ImageVector get() = AvenIcons.Outlined.Sprint
    val Fasting: ImageVector get() = AvenIcons.Outlined.Timer
    val Water: ImageVector get() = AvenIcons.Outlined.WaterDrop
    val Nicotine: ImageVector get() = AvenIcons.Outlined.SmokingRooms
    val Caffeine: ImageVector get() = AvenIcons.Outlined.Coffee
}
