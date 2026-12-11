package app.chompass.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Diagonal hatching for an overflow (design system v2, C8 / R8): over-goal
 * stretches of the calorie gauge, nutrient bars and tracker limits read by
 * pattern, not by color alone. Solid [color] stripes alternate with the same
 * color at 45 %, like the web's
 * `repeating-linear-gradient(-45deg, error 0 3px, error 45 % 3px 6px)`.
 */
internal fun hatchBrush(color: Color, stepPx: Float): Brush {
    val faint = color.copy(alpha = color.alpha * 0.45f)
    return Brush.linearGradient(
        0f to color,
        0.5f to color,
        0.5f to faint,
        1f to faint,
        start = Offset.Zero,
        end = Offset(stepPx, stepPx),
        tileMode = TileMode.Repeated,
    )
}

/** One hatch step on each axis: a ~6 dp stripe period along the diagonal. */
private val HatchStep = 4.dp

@Composable
internal fun rememberHatchBrush(color: Color): Brush {
    val stepPx = with(LocalDensity.current) { HatchStep.toPx() }
    return remember(color, stepPx) { hatchBrush(color, stepPx) }
}
