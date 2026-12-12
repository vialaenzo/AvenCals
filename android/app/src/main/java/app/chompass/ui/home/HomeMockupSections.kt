package app.chompass.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
private fun HomeMacroLineRow(line: HomeMacroLine) {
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
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s12),
                    horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
                    verticalAlignment = Alignment.Top,
                ) {
                    TrackerBubble(entry.icon, entry.color)
                    Box(Modifier.weight(1f)) { entry.content() }
                }
            }
        }
    }
}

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
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                stringResource(R.string.home_steps_label),
                style = AvenType.body,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(LocaleFormat.integer(steps), style = AvenType.numSm, color = colors.onSurface)
            if (goal > 0) {
                Text(
                    " / " + LocaleFormat.integer(goal),
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                )
            }
        }
        if (goal > 0) AvenTrackerBar(progress = progress, color = colors.primary)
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
private fun HomeHairline() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(AvenSize.hairline)
            .background(AvenTheme.colors.outlineVariant),
    )
}

/** Home card chrome (mockup `.a-card` / `.a-list`): the fill, `radius-xl`, a hairline. */
@Composable
private fun Modifier.homeCard(fill: Color): Modifier = this
    .clip(AvenCardShape)
    .background(fill)
    .border(AvenSize.hairline, AvenTheme.colors.outlineVariant, AvenCardShape)

/** Icons of the « Suivis » rows, outlines as in the mockup. */
internal object HomeTrackerIcons {
    val Steps: ImageVector get() = AvenIcons.AutoMirrored.Outlined.DirectionsWalk
    val Fasting: ImageVector get() = AvenIcons.Outlined.Timer
    val Water: ImageVector get() = AvenIcons.Outlined.WaterDrop
    val Nicotine: ImageVector get() = AvenIcons.Outlined.SmokingRooms
    val Caffeine: ImageVector get() = AvenIcons.Outlined.Coffee
}
