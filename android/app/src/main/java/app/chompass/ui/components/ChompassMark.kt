package app.chompass.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlaceholderVerticalAlign as VerticalAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.chompass.R
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AppThemeColor
import app.chompass.ui.theme.BrandPalette
import app.chompass.ui.theme.ChompassTheme
import app.chompass.ui.theme.ChompassTraitsDefaults
import kotlinx.coroutines.launch

/**
 * The AvenCals mark, « C qui devient A »: one stroke draws a C, rises to a point and comes
 * back down as the right leg of an A; a short crossbar closes the A.
 *
 * The SVG emitters (`scripts/assets/build_icon_mark.py`) carry the same path constants, so
 * the launcher icon and this Canvas are the same drawing at different sizes. The palette is
 * the Ripened gradient of `docs/brand/logo-system.html`.
 */
internal object ChompassMarkGeometry {
    /** Coordinate box of the mark. */
    const val Box = 200f

    /** The C, the A's apex and its right leg, in one stroke. */
    const val Stroke = "M116.7 161A50 50 0 1 1 98.4 71.1L110 30L164 170"
    const val StrokeWidth = 24f

    /** The A's crossbar, from inside the C to the leg. */
    const val Bar = "M92 124H146"
    const val BarWidth = 18f

    /** The gradient runs corner to corner of the 200 box. */
    val GradientStart = Offset(20f, 10f)
    val GradientEnd = Offset(180f, 190f)
}

/** Parsed mark geometry; built once per composition, reused by the draw phase. */
private class ChompassMarkPaths {
    private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

    val stroke: Path = path(ChompassMarkGeometry.Stroke)
    val bar: Path = path(ChompassMarkGeometry.Bar)
    val strokeMeasure: PathMeasure = PathMeasure().apply { setPath(stroke, false) }
    val barMeasure: PathMeasure = PathMeasure().apply { setPath(bar, false) }
}

@Composable
private fun rememberMarkPaths(): ChompassMarkPaths = remember { ChompassMarkPaths() }

/** The study's light gradient, or its glow variant on dark surfaces. */
@Composable
private fun markStops(): List<Pair<Float, Color>> {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) BrandPalette.RipenedGlow else BrandPalette.Ripened
}

/** `path` drawn up to `progress` of its length (the whole path at 1). */
private fun DrawScope.drawTrimmed(
    path: Path,
    measure: PathMeasure,
    progress: Float,
    brush: Brush,
    alpha: Float,
    stroke: Stroke,
) {
    if (progress <= 0f) return
    if (progress >= 1f) {
        drawPath(path, brush = brush, alpha = alpha, style = stroke)
        return
    }
    val trimmed = Path()
    measure.getSegment(
        startDistance = 0f,
        stopDistance = measure.length * progress,
        destination = trimmed,
        startWithMoveTo = true,
    )
    drawPath(trimmed, brush = brush, alpha = alpha, style = stroke)
}

/**
 * Draws the brand mark, optionally playing the first-run intro.
 *
 * [playIntro] fades the mark in, draws the C up into the A (900 ms) and then the crossbar.
 * At rest the whole mark floats on a 7 s loop. Both stop dead while the device is in
 * battery saver or animations are removed.
 */
@Composable
fun ChompassMark(
    modifier: Modifier = Modifier,
    playIntro: Boolean = false,
    contentDescription: String? = null,
) {
    val paused by rememberSystemMotionPaused()
    val animateIntro = playIntro && !paused
    val paths = rememberMarkPaths()
    val stops = markStops()

    val introAlpha = remember { Animatable(if (playIntro) 0f else 1f) }
    val strokeProgress = remember { Animatable(1f) }
    val barProgress = remember { Animatable(1f) }

    LaunchedEffect(animateIntro) {
        if (!animateIntro) {
            introAlpha.snapTo(1f)
            strokeProgress.snapTo(1f)
            barProgress.snapTo(1f)
            return@LaunchedEffect
        }
        introAlpha.snapTo(0f)
        strokeProgress.snapTo(0f)
        barProgress.snapTo(0f)

        launch {
            // Study `cp-markIn`: the mark fades in as the stroke starts drawing.
            introAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = AppMotion.MarkInMs,
                    easing = AppMotion.MarkInEasing,
                ),
            )
        }
        launch {
            strokeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = AppMotion.MarkDrawMs,
                    delayMillis = AppMotion.MarkIntroDelayMs,
                    easing = AppMotion.MarkDrawEasing,
                ),
            )
        }
        launch {
            barProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = AppMotion.MarkBarMs,
                    delayMillis = AppMotion.MarkBarDelayMs,
                    easing = AppMotion.MarkEasing,
                ),
            )
        }
    }

    // The float is ambient motion, so the user's "Ambient motion" switch stops it too
    // (the intro is a one-shot and still plays); battery saver / animations-off remain
    // the system-level gate.
    val idleMotion = !paused && ChompassTraitsDefaults.ambientMotion()
    val floatState = if (idleMotion) {
        rememberInfiniteTransition(label = "markIdle").animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = AppMotion.MarkFloatMs
                    1f at AppMotion.MarkFloatMs / 2 with AppMotion.MarkFloatEasing
                },
            ),
            label = "markFloat",
        )
    } else {
        null
    }
    val floatFraction = floatState?.value ?: 0f

    val brush = remember(stops) {
        Brush.linearGradient(
            colorStops = stops.toTypedArray(),
            start = ChompassMarkGeometry.GradientStart,
            end = ChompassMarkGeometry.GradientEnd,
        )
    }
    val semantics = if (contentDescription == null) {
        Modifier
    } else {
        Modifier.semantics { this.contentDescription = contentDescription }
    }

    Canvas(modifier.aspectRatio(1f).then(semantics)) {
        val unit = size.minDimension / ChompassMarkGeometry.Box
        val alpha = introAlpha.value
        val rise = floatFraction * size.minDimension * AppMotion.MarkFloatRise
        translate(top = -rise) {
            scale(unit, unit, pivot = Offset.Zero) {
                drawTrimmed(
                    paths.stroke,
                    paths.strokeMeasure,
                    strokeProgress.value,
                    brush,
                    alpha,
                    Stroke(ChompassMarkGeometry.StrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawTrimmed(
                    paths.bar,
                    paths.barMeasure,
                    barProgress.value,
                    brush,
                    alpha,
                    Stroke(ChompassMarkGeometry.BarWidth, cap = StrokeCap.Round),
                )
            }
        }
    }
}

/** « cals » takes the fixed brand peach in both schemes (Peach700 on cream, 4.67:1;
 *  Peach300 on dark), never the accent. */
private const val WordmarkSplitGap = 0.045f


/**
 * The « avencals » wordmark: the same type and tracking as the
 * original bitten-"o" wordmark, split after « aven », with « cals » in brand peach. A zero-width non-joiner keeps
 * TalkBack reading one word.
 */
@Composable
fun ChompassWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tailColor = if (dark) BrandPalette.Peach300 else BrandPalette.Peach700
    val gapId = "wordmark-split"
    val text = remember(tailColor) {
        buildAnnotatedString {
            append("aven")
            appendInlineContent(gapId, "\u200C")
            withStyle(SpanStyle(color = tailColor)) { append("cals") }
        }
    }

    Text(
        text = text,
        modifier = modifier.semantics { contentDescription = "AvenCals" },
        color = color,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            letterSpacing = (-0.035).em,
        ),
        inlineContent = mapOf(
            gapId to InlineTextContent(
                placeholder = Placeholder(
                    width = WordmarkSplitGap.em,
                    height = 0.1.em,
                    placeholderVerticalAlign = VerticalAlign.Center,
                ),
            ) {},
        ),
    )
}

/** Mark + wordmark + tagline lockup for the About screen: no intro. */
@Composable
fun ChompassBrandHeader(modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ChompassMark(modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(8.dp))
        ChompassWordmark(fontSize = 26.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.about_brand_tagline),
            style = MaterialTheme.typography.bodySmall,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "Mark light", showBackground = true, backgroundColor = 0xFFFFF6EC)
@Preview(
    name = "Mark dark",
    showBackground = true,
    backgroundColor = 0xFF170E16,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ChompassMarkPreview() {
    ChompassTheme(themeColor = AppThemeColor.PLUM) {
        ChompassMark(modifier = Modifier.size(160.dp), playIntro = false)
    }
}
