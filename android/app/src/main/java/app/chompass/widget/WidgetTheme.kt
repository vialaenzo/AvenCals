package app.chompass.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import app.chompass.ui.theme.AvenOpacity
import app.chompass.ui.theme.AvenPalette
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTokens

/**
 * Design-system roles exposed to Glance (R20, section 2.7 of the design system).
 *
 * Widgets have no blur and no translucent ground: an opaque `surface-container`
 * card with `radius-xl` corners (the launcher clamps it between 16 and 28),
 * `on-surface` / `on-surface-variant` text and `on-surface` at the disabled
 * opacity for an inactive widget. Colors come from the generated [AvenTokens]
 * (light, dark, OLED), never from literals; the gauge keeps the accent ramp the
 * snapshot carries.
 */
internal object WidgetTheme {
    /** Corner radius of every widget card (`radius-xl`). */
    val CornerRadius: Dp = AvenRadius.xl

    /** Inner padding of every widget card (`space-12`). */
    val Padding: Dp = AvenSpace.s12

    /** Both paddings of one axis, in dp, for the layout math of the gauges. */
    val PaddingSum: Float = AvenSpace.s12.value * 2f

    private val light = AvenTokens.Light
    private val dark = AvenTokens.Dark
    private val oled = AvenTokens.Oled

    private fun provider(role: (AvenPalette) -> Color, appearance: String?): GlanceColorProvider =
        when (appearance) {
            "oled" -> fixed(role(oled))
            "dark" -> fixed(role(dark))
            "light" -> fixed(role(light))
            else -> ColorProvider(day = role(light), night = role(dark))
        }

    private fun fixed(color: Color): GlanceColorProvider = ColorProvider(day = color, night = color)

    // Follow the device (light by day, dark by night) when no appearance is known.
    val backgroundProvider: GlanceColorProvider = provider({ it.surfaceContainer }, null)
    val primaryTextProvider: GlanceColorProvider = provider({ it.onSurface }, null)
    val secondaryTextProvider: GlanceColorProvider = provider({ it.onSurfaceVariant }, null)
    val calorieProvider: GlanceColorProvider = provider({ it.kcal }, null)

    /** Raw RGB hex from the snapshot; brand default when absent. */
    fun themeStart(hex: Int?): Int = hex ?: DEFAULT_THEME_START
    fun themeEnd(hex: Int?): Int = hex ?: DEFAULT_THEME_END

    /** Text color provider for the user's theme color (same in light/dark). */
    fun themeTextProvider(hex: Int?): GlanceColorProvider {
        val color = Color(0xFF000000L or themeStart(hex).toLong())
        return ColorProvider(day = color, night = color)
    }

    fun colorProvider(rgb: Int): GlanceColorProvider {
        val color = Color(0xFF000000L or rgb.toLong())
        return ColorProvider(day = color, night = color)
    }

    /*
     * Providers resolved against the app's appearance mode. Explicit modes
     * ("light"/"dark"/"oled") use a fixed color both day and night so the widget
     * mirrors the app instead of the system; "system"/null follow the device.
     */

    /** Card ground: `surface-container`, opaque. */
    fun backgroundProvider(appearance: String?): GlanceColorProvider =
        provider({ it.surfaceContainer }, appearance)

    /** Titles and values: `on-surface`. */
    fun primaryTextProvider(appearance: String?): GlanceColorProvider =
        provider({ it.onSurface }, appearance)

    /** Labels, goals and hints: `on-surface-variant`. */
    fun secondaryTextProvider(appearance: String?): GlanceColorProvider =
        provider({ it.onSurfaceVariant }, appearance)

    /** Text and icon of a disabled widget (water tracking off): `on-surface` at 38 %. */
    fun disabledContentProvider(appearance: String?): GlanceColorProvider =
        provider({ it.onSurface.copy(alpha = AvenOpacity.disabledContent) }, appearance)

    /** Calorie accent of the default theme: `kcal`. */
    fun calorieProvider(appearance: String?): GlanceColorProvider =
        provider({ it.kcal }, appearance)
}
