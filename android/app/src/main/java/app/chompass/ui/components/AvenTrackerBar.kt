package app.chompass.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenTheme

/**
 * Tracker bar of the Home cards (water, fasting, nicotine, caffeine): 6dp
 * (`size-bar`, R9, was 5) with `radius-xs` ends on a neutral
 * `surface-container-highest` track, filled in the tracker's semantic color.
 * Past a limit, the last [overFraction] of the bar is hatched in [overColor]
 * (`warning` for caffeine and nicotine, `error` for a macro over its goal), so
 * the state never rests on color alone.
 */
@Composable
internal fun AvenTrackerBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    overFraction: Float = 0f,
    overColor: Color = Color.Unspecified,
) {
    val colors = AvenTheme.colors
    val hatch = if (overColor == Color.Unspecified) colors.warning else overColor
    val fill = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AvenSize.bar)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fill, 0f..1f, 0) }
            .clip(RoundedCornerShape(AvenRadius.xs))
            .background(colors.surfaceContainerHighest),
    ) {
        if (fill > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(fill)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(AvenRadius.xs))
                    .background(color),
            )
        }
        if (overFraction > 0f) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(overFraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(rememberHatchBrush(hatch)),
            )
        }
    }
}

/** Share of [current] past [limit], for [AvenTrackerBar]'s hatched end (0 within the limit). */
internal fun trackerOverFraction(current: Double, limit: Int): Float =
    if (limit > 0 && current > limit) ((current - limit) / current).toFloat().coerceIn(0f, 1f) else 0f
