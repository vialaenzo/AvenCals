package app.chompass.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.chompass.ui.theme.AvenShadowSpec

/**
 * A `shadow-*` token drawn under [shape], as CSS `box-shadow` (blur = the CSS
 * blur radius). [color] overrides the token's: `shadow-glow` is the active
 * primary at the token's alpha. Put it before any clip of the same node.
 */
internal fun Modifier.avenDropShadow(
    shape: Shape,
    spec: AvenShadowSpec,
    color: Color = spec.color,
): Modifier = dropShadow(
    shape,
    Shadow(radius = spec.blur, color = color, offset = DpOffset(0.dp, spec.offsetY)),
)

/** `shadow-highlight`: the 1 dp inner reflection along the top edge of a glass surface. */
internal fun Modifier.avenInnerHighlight(shape: Shape, spec: AvenShadowSpec): Modifier = innerShadow(
    shape,
    Shadow(radius = spec.blur, color = spec.color, offset = DpOffset(0.dp, spec.offsetY)),
)
