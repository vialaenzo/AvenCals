package app.chompass.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AvenSegmentCompactLabel
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.CapsuleShape

/** Height of one segment; the 4 dp inset of the bar brings the target to 48. */
private val SegmentHeight = 40.dp

/** Under this bar width the labels drop to 13 sp and the side padding to 4 (R24). */
private val CompactBarWidth = 300.dp

/**
 * Single-choice segmented control (SegmentedTabs, R11): a `surface-container-high`
 * pill with a 4 dp inset; the selected segment fills with `primary-container`
 * and its label turns `on-primary-container`. No check mark, the label never
 * moves; the colors change on the spatial spring.
 *
 * Each segment is as wide as its label and the remaining width is shared, so
 * "Fréquents" or "Recettes" are never cut. When the labels do not fit, the
 * segments share the width equally and the labels end in an ellipsis on their
 * one line (`.a-seg`: `nowrap`, 6 on the sides, 4 on a narrow bar).
 * [fillWidth] false wraps the bar around its labels (unit toggles).
 */
@Composable
fun <T> ChompassSegmentedTabs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true,
) {
    val colors = AvenTheme.colors
    BoxWithConstraints(modifier = if (fillWidth) modifier.fillMaxWidth() else modifier) {
        val compact = maxWidth < CompactBarWidth
        val textStyle = if (compact) AvenSegmentCompactLabel else AvenType.label
        val sidePadding = if (compact) AvenSpace.s4 else SegmentSidePadding
        SegmentedRow(
            // A caller-imposed width (fillMaxWidth, weight) is always filled.
            fillWidth = fillWidth || constraints.hasFixedWidth,
            gap = AvenSpace.s4,
            // No clip on the bar: the segments' focus ring is drawn outside them.
            modifier = Modifier
                .background(colors.surfaceContainerHigh, CapsuleShape)
                .padding(AvenSpace.s4)
                .selectableGroup(),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val source = remember { MutableInteractionSource() }
                val container by animateColorAsState(
                    targetValue = if (isSelected) colors.primaryContainer else colors.primaryContainer.copy(alpha = 0f),
                    animationSpec = AppMotion.spatialSpring(),
                    label = "segmentContainer",
                )
                val content by animateColorAsState(
                    targetValue = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    animationSpec = AppMotion.spatialSpring(),
                    label = "segmentContent",
                )
                Box(
                    modifier = Modifier
                        .avenFocusRing(source)
                        .heightIn(min = SegmentHeight)
                        .clip(CapsuleShape)
                        .background(container)
                        .selectable(
                            selected = isSelected,
                            interactionSource = source,
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = { if (!isSelected) onSelect(option) },
                        )
                        .padding(horizontal = sidePadding, vertical = AvenSpace.s2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(option),
                        style = textStyle,
                        color = content,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Side padding of a segment (`.av .a-seg > *`, 6). */
private val SegmentSidePadding = 6.dp

/**
 * Lays the segments out at their label width plus an equal share of the
 * remaining space; equal shares when the labels do not fit. Every segment
 * gets the height of the tallest one.
 */
@Composable
private fun SegmentedRow(
    fillWidth: Boolean,
    gap: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val count = measurables.size
        if (count == 0) {
            return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        }
        val gapPx = gap.roundToPx()
        val gaps = gapPx * (count - 1)
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val naturalTotal = natural.sum()
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else naturalTotal + gaps
        val barWidth = if (fillWidth) maxWidth else minOf(maxWidth, naturalTotal + gaps)
        val widths = segmentWidths(natural, available = (barWidth - gaps).coerceAtLeast(0))
        val height = measurables.indices
            .maxOf { index -> measurables[index].minIntrinsicHeight(widths[index]) }
            .coerceIn(constraints.minHeight, constraints.maxHeight)
        val placeables = measurables.mapIndexed { index, measurable ->
            measurable.measure(Constraints.fixed(widths[index], height))
        }
        val width = (widths.sum() + gaps).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, height) {
            var x = 0
            placeables.forEach { placeable ->
                placeable.placeRelative(x, 0)
                x += placeable.width + gapPx
            }
        }
    }
}

/**
 * Segment widths for a bar of [available] px (gaps excluded): each label's
 * [natural] width plus an equal share of the rest (the last segment takes the
 * rounding remainder); equal shares when the labels do not fit, so they wrap
 * instead of being cut. The widths always add up to [available].
 */
internal fun segmentWidths(natural: List<Int>, available: Int): List<Int> {
    val count = natural.size
    if (count == 0) return emptyList()
    val total = natural.sum()
    return if (total <= available) {
        val extra = available - total
        natural.mapIndexed { index, width ->
            width + extra / count + if (index == count - 1) extra % count else 0
        }
    } else {
        List(count) { index -> available / count + if (index == count - 1) available % count else 0 }
    }
}
