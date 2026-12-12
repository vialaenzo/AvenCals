package app.chompass.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.chompass.ui.theme.AvenCardRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenTheme

/**
 * One row of a list card (`.a-list`) whose rows are items of a lazy list, so
 * [AvenListCard] (a plain layout) cannot hold them: each row paints its own
 * slice of the card. The [first] row carries the rounded top (`radius-xl`),
 * the [last] one the rounded bottom, every row the `surface-container` ground
 * (`surface-container-low` with [low]) and the 0.5 `outline-variant` sides,
 * and every row but the first the hairline on its top edge. Put the rows
 * next to each other (no spacing between the items of one card); the clip
 * also bounds the row's ripple to the card.
 */
@Composable
internal fun Modifier.avenListCardItem(first: Boolean, last: Boolean, low: Boolean = false): Modifier {
    val colors = AvenTheme.colors
    val fill = if (low) colors.surfaceContainerLow else colors.surfaceContainer
    val line = colors.outlineVariant
    val none = 0.dp
    val shape = RoundedCornerShape(
        topStart = if (first) AvenCardRadius else none,
        topEnd = if (first) AvenCardRadius else none,
        bottomEnd = if (last) AvenCardRadius else none,
        bottomStart = if (last) AvenCardRadius else none,
    )
    return this
        .clip(shape)
        .drawBehind {
            val stroke = AvenSize.hairline.toPx()
            val radius = AvenCardRadius.toPx()
            drawRect(fill)
            // The card's outline, drawn past the edges this row shares with
            // its neighbours so only the sides (and its own rounded ends)
            // land inside the clip.
            val reach = radius + stroke
            val top = if (first) 0f else -reach
            val bottom = if (last) size.height else size.height + reach
            drawRoundRect(
                color = line,
                topLeft = Offset(stroke / 2f, top + stroke / 2f),
                size = Size(size.width - stroke, bottom - top - stroke),
                cornerRadius = CornerRadius(radius - stroke / 2f),
                style = Stroke(stroke),
            )
            if (!first) drawRect(line, size = Size(size.width, stroke))
        }
}
