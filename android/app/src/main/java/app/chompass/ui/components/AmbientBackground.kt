package app.chompass.ui.components

import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.chompass.ui.theme.AmbientContrast
import app.chompass.ui.theme.AmbientPalette
import app.chompass.ui.theme.AmbientSaturation
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.ChompassTraitsDefaults
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sin

/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-manager
 *
 * The tilt parallax and the phase clock below come from the ambient field
 * ported from MorpheApp/morphe-manager (GPL-3), adapted for Chompass.
 */

/**
 * One halo of the mockup's `.amb-live` (prototype `render()`): a disc of
 * [diameter] blurred by [HaloBlur], placed by its center, drifting
 * [HaloDrift] and back over [periodMs] each way (`@keyframes drift`,
 * ease-in-out, alternate).
 *
 * @param centerX Center from the left edge, or from the right edge when [fromRight].
 * @param opacity Opacity of the halo itself (the field adds [FieldOpacity]).
 */
private class Halo(
    val diameter: Dp,
    val centerX: Dp,
    val fromRight: Boolean,
    val centerY: Dp,
    val opacity: Float,
    val periodMs: Long,
)

// `primary` 240 at left -70 / top 110 (center 50, 230) over 18 s;
// `secondary` 200 at right -60 / top 440 (center 40 from the right, 540) over 23 s.
private val HALOS = listOf(
    Halo(240.dp, 50.dp, fromRight = false, centerY = 230.dp, opacity = 0.4f, periodMs = 18_000L),
    Halo(200.dp, 40.dp, fromRight = true, centerY = 540.dp, opacity = 0.28f, periodMs = 23_000L),
)

/** `filter: blur(48px)`: the Gaussian's standard deviation. */
private val HaloBlur = 48.dp

/** `translate(40px, 60px)` at the far end of the drift. */
private val HaloDriftX = 40.dp
private val HaloDriftY = 60.dp

/** `.amb-live { opacity: .5 }`. */
private const val FieldOpacity = 0.5f

/** Samples of the blurred-disc profile laid out as gradient stops. */
private const val ProfileStops = 16

/**
 * The drift moves a few dp per second, so ~20 publications a second are smooth;
 * the clock sleeps between them instead of waking on every vsync.
 */
private const val DriftFrameIntervalMs = 50L

/** Reach of the tilt parallax, as a screen fraction at full gravity. */
private const val AmbientTiltFraction = 0.03f
private const val AmbientTiltDeadzone = 0.05f

/**
 * Device tilt as a screen-space pan, in screen fractions. Registered only
 * while the app is RESUMED (the listener is unregistered in the `finally`) and
 * at [SensorManager.SENSOR_DELAY_UI]; absent sensor or a disabled trait leaves
 * the state at zero with no listener at all.
 */
@Composable
fun rememberAmbientTilt(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    val sensor = remember(context) {
        context.getSystemService(SensorManager::class.java)
            ?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    }
    LaunchedEffect(enabled, sensor, lifecycleOwner) {
        tilt.value = Offset.Zero
        if (!enabled || sensor == null) return@LaunchedEffect
        val manager = context.getSystemService(SensorManager::class.java) ?: return@LaunchedEffect
        val filtered = FloatArray(3)
        var primed = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val v = event.values
                if (!primed) {
                    filtered[0] = v[0]
                    filtered[1] = v[1]
                    primed = true
                }
                // Low-pass at 0.12 so a step (pick up the phone) glides instead of snapping
                filtered[0] += 0.12f * (v[0] - filtered[0])
                filtered[1] += 0.12f * (v[1] - filtered[1])
                tilt.value = Offset(
                    normalized(filtered[0]) * AmbientTiltFraction,
                    normalized(filtered[1]) * AmbientTiltFraction,
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            try {
                awaitCancellation()
            } finally {
                manager.unregisterListener(listener)
            }
        }
    }
    return tilt
}

/** Gravity in m/s² to ±1, with a dead zone so a phone flat on a table holds still. */
private fun normalized(accel: Float): Float {
    val n = (accel / 9.81f).coerceIn(-1f, 1f)
    return if (abs(n) < AmbientTiltDeadzone) 0f
    else (n - sign(n) * AmbientTiltDeadzone) / (1f - AmbientTiltDeadzone)
}

/**
 * Ambient background, the mockup's `.amb-live`: two soft halos behind every
 * screen, `primary` 240 dp at 0.4 near the top left and `secondary` 200 dp at
 * 0.28 lower right, each a disc blurred by 48 dp, the whole field at 0.5. They
 * drift 40 x 60 dp and back over 18 s and 23 s.
 *
 * Absent when the Ambient background trait is off and on the OLED theme (true
 * black stays off, mockup `resolvedTheme() !== 'oled'`). The drift stands still
 * in battery saver and with animations removed (the mockup freezes it under
 * reduced motion), halts while the app is in the background, and publishes
 * about 20 frames a second otherwise. The gradients are built once per size,
 * color and blur; a frame only redraws two cached circles, allocation-free.
 *
 * The Appearance settings still apply: intensity and contrast scale the
 * opacity, contrast also sharpens or softens the blur, saturation adjusts the
 * hues, speed scales the drift clock, the palette swaps the two hues for
 * protein and carbs, and tilt pans the field with the phone.
 *
 * @param panFraction Tab parallax offset, in screen fractions. Applied here
 *  rather than by the caller so the tilt pan and the tab camera share one layer.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    panFraction: Float = 0f,
) {
    if (!ChompassTraitsDefaults.ambientMotion() || ChompassTraitsDefaults.oled()) return

    val lifecycleOwner = LocalLifecycleOwner.current
    // Draw-phase reads only: writing phaseNs redraws the halos, never recomposes.
    // Accumulated phase instead of `t * scale`, so a speed change mid-drift
    // continues from the current position instead of jumping.
    val phaseNs = remember { mutableLongStateOf(0L) }
    val currentSpeed = rememberUpdatedState(ChompassTraitsDefaults.ambientSpeed())
    val motionPaused = rememberSystemMotionPaused()

    // The clock lives only while RESUMED and unpaused; each start re-anchors the
    // frame time so a resume never scores a multi-minute phase jump.
    LaunchedEffect(Unit) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { motionPaused.value }.collectLatest { paused ->
                if (paused) return@collectLatest
                var last = 0L
                while (true) {
                    withFrameNanos { now ->
                        if (last != 0L) {
                            phaseNs.longValue += ((now - last) * currentSpeed.value.timeScale).toLong()
                        }
                        last = now
                    }
                    delay(DriftFrameIntervalMs)
                }
            }
        }
    }

    val colors = AvenTheme.colors
    val palette = ChompassTraitsDefaults.ambientPalette()
    val contrast = ChompassTraitsDefaults.ambientContrast()
    val saturation = ChompassTraitsDefaults.ambientSaturation()
    val darkBackground = AvenTheme.colors.surface.isDark()
    val hues = remember(colors, palette, saturation, contrast, darkBackground) {
        val base = when (palette) {
            AmbientPalette.ACCENT -> listOf(colors.primary, colors.secondary)
            AmbientPalette.MACRO -> listOf(colors.macroProtein, colors.macroCarbs)
        }
        base.map { ambientDisplayColor(it, saturation, contrast, darkBackground) }
    }
    val opacityScale = ambientOpacityScale(
        intensityScale = ChompassTraitsDefaults.ambientIntensity().alphaScale,
        contrast = contrast,
    )
    // The tilt listener samples gravity at UI rate; a tilted phone never
    // produces two identical low-passed offsets, so ungated it redraws the
    // layer forever and the UI never goes idle (uiautomator "could not get
    // idle state" on a cradled phone, 2026-11-10). Stand still together with
    // the drift: battery saver and remove-animations pause the parallax.
    val tilt by rememberAmbientTilt(
        enabled = ChompassTraitsDefaults.ambientTilt() && !motionPaused.value,
    )

    val alphas = HALOS.map { (it.opacity * FieldOpacity * opacityScale).coerceIn(0f, 1f) }
    val blur = HaloBlur * contrast.blurScale
    // Survives recompositions (the tab pan recomposes this on every frame of a
    // switch): the gradients are rebuilt only when a hue, an opacity, the blur
    // or the canvas size changes.
    val field = remember(hues, alphas, blur) { HaloField(hues, alphas, blur) }

    // No overscan: the halos float on a transparent field, so a pan has no edge to expose.
    Spacer(
        modifier
            .graphicsLayer {
                translationX = size.width * (panFraction + tilt.x)
                translationY = size.height * tilt.y
            }
            // The drift is read in the draw: a frame redraws two cached circles and
            // nothing else, and the panes' frost (a haze source on this node)
            // re-records with the halos where they are.
            .drawBehind { field.draw(this, phaseNs.longValue) },
    )
}

/** The two halos' paints and geometry for one canvas size, rebuilt only when that changes. */
private class HaloField(
    private val hues: List<Color>,
    private val alphas: List<Float>,
    private val blur: Dp,
) {
    private var builtFor = Size.Unspecified
    private var builtDensity = 0f
    private val reach = FloatArray(HALOS.size)
    private val cx = FloatArray(HALOS.size)
    private val cy = FloatArray(HALOS.size)
    private val paints = arrayOfNulls<Paint>(HALOS.size)

    fun draw(scope: DrawScope, phaseNs: Long) = with(scope) {
        if (size != builtFor || density != builtDensity) build()
        val driftX = HaloDriftX.toPx()
        val driftY = HaloDriftY.toPx()
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            for (i in HALOS.indices) {
                val paint = paints[i] ?: continue
                val travel = driftTravel(phaseNs, HALOS[i].periodMs)
                native.save()
                native.translate(driftX * travel, driftY * travel)
                native.drawCircle(cx[i], cy[i], reach[i], paint)
                native.restore()
            }
        }
    }

    private fun DrawScope.build() {
        builtFor = size
        builtDensity = density
        val sigma = blur.toPx()
        HALOS.forEachIndexed { i, halo ->
            val discRadius = halo.diameter.toPx() / 2f
            reach[i] = discRadius + 3f * sigma
            cx[i] = if (halo.fromRight) size.width - halo.centerX.toPx() else halo.centerX.toPx()
            cy[i] = halo.centerY.toPx()
            paints[i] = haloPaint(hues[i], alphas[i], discRadius, sigma, cx[i], cy[i], reach[i])
        }
    }
}

/**
 * Where a halo is along its drift, 0 → 1 → 0 over two periods: CSS
 * `ease-in-out` there and back (`alternate`), as a half cosine.
 */
internal fun driftTravel(phaseNs: Long, periodMs: Long): Float {
    val cycleNs = periodMs * 2_000_000L
    val turn = (phaseNs % cycleNs).toFloat() / cycleNs
    return 0.5f - 0.5f * cos(2f * PI.toFloat() * turn)
}

/**
 * A halo's paint: a radial gradient of [color] following the blurred-disc
 * profile out to [reach]. Native paint for the dither: at these low alphas a
 * plain gradient bands visibly on a dark surface.
 */
private fun haloPaint(
    color: Color,
    alpha: Float,
    discRadius: Float,
    sigma: Float,
    cx: Float,
    cy: Float,
    reach: Float,
): Paint {
    val profile = blurredDiscProfile(discRadius, sigma, ProfileStops)
    val stops = FloatArray(ProfileStops) { it / (ProfileStops - 1f) }
    val argb = IntArray(ProfileStops) { color.copy(alpha = alpha * profile[it]).toArgb() }
    return Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isDither = true
        shader = RadialGradient(cx, cy, reach, argb, stops, Shader.TileMode.CLAMP)
    }
}

/**
 * Coverage of a disc of [discRadius] blurred by a Gaussian of standard
 * deviation [sigma] (CSS `filter: blur(sigma)`), sampled at [count] radii
 * evenly spaced from the center out to `discRadius + 3 sigma`, where it has
 * faded out (the last sample is forced to 0 so the gradient ends clean).
 * Integrated numerically over the disc in polar coordinates; runs only when a
 * halo's size, color or blur changes.
 */
internal fun blurredDiscProfile(discRadius: Float, sigma: Float, count: Int): FloatArray {
    val out = FloatArray(count)
    if (discRadius <= 0f || sigma <= 0f || count < 2) return out
    val reach = discRadius + 3f * sigma
    val rings = 32
    val spokes = 64
    val dRho = discRadius / rings
    val dTheta = 2.0 * PI / spokes
    val twoSigmaSq = 2.0 * sigma * sigma
    val norm = 1.0 / (PI * twoSigmaSq)
    for (i in 0 until count - 1) {
        val r = reach * i / (count - 1)
        var sum = 0.0
        for (ring in 0 until rings) {
            val rho = (ring + 0.5) * dRho
            for (spoke in 0 until spokes) {
                val theta = (spoke + 0.5) * dTheta
                val dx = rho * cos(theta) - r
                val dy = rho * sin(theta)
                sum += exp(-(dx * dx + dy * dy) / twoSigmaSq) * rho
            }
        }
        out[i] = (sum * dRho * dTheta * norm).toFloat().coerceIn(0f, 1f)
    }
    out[count - 1] = 0f
    return out
}

/** Opacity multiplier of the field: intensity times contrast, 1 at Balanced / Balanced. */
internal fun ambientOpacityScale(intensityScale: Float, contrast: AmbientContrast): Float =
    intensityScale * contrast.alphaScale

private fun Color.isDark(): Boolean =
    0.2126f * red + 0.7152f * green + 0.0722f * blue < 0.5f

// HSV round-trip kept local to this file (the theme's HSL utility stays
// private to launcher-icon matching).

private fun Color.toHsv(out: FloatArray) {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val delta = max - min
    out[0] = when {
        delta == 0f -> 0f
        max == red -> 60f * ((green - blue) / delta).mod(6f)
        max == green -> 60f * ((blue - red) / delta + 2f)
        else -> 60f * ((red - green) / delta + 4f)
    }.mod(360f)
    out[1] = if (max == 0f) 0f else delta / max
    out[2] = max
}

private fun hsvToColor(h: Float, s: Float, v: Float): Color {
    val chroma = v * s
    val sector = h / 60f
    val x = chroma * (1f - abs(sector % 2f - 1f))
    val m = v - chroma
    val (r, g, b) = when (sector.toInt()) {
        0 -> Triple(chroma, x, 0f)
        1 -> Triple(x, chroma, 0f)
        2 -> Triple(0f, chroma, x)
        3 -> Triple(0f, x, chroma)
        4 -> Triple(x, 0f, chroma)
        else -> Triple(chroma, 0f, x)
    }
    return Color(r + m, g + m, b + m)
}

/**
 * Chroma and dark-background value adjustment of a halo hue. Natural
 * saturation with no value floor returns [color] unchanged. Gray inputs stay gray.
 */
internal fun ambientDisplayColor(
    color: Color,
    saturation: AmbientSaturation,
    contrast: AmbientContrast,
    darkBackground: Boolean,
): Color {
    val floor = if (darkBackground) {
        maxOf(saturation.darkValueFloor, contrast.darkValueFloor)
    } else {
        0f
    }
    if (saturation.chromaScale == 1f && floor <= 0f) return color
    val hsv = FloatArray(3)
    color.toHsv(hsv)
    val nextSat = (hsv[1] * saturation.chromaScale).coerceIn(0f, 1f)
    val nextVal = if (floor > 0f) maxOf(hsv[2], floor) else hsv[2]
    if (nextSat == hsv[1] && nextVal == hsv[2]) return color
    return hsvToColor(hsv[0], nextSat, nextVal)
}
