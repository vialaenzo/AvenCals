package app.chompass.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Design-system color roles (docs/design-system/), resolved for the active theme
 * and accent. Values come from the generated [AvenTokens]; never add a literal here.
 *
 * Step 1 of the migration: new code reads roles from [AvenTheme.colors]. The
 * Material [androidx.compose.material3.ColorScheme] built in Theme.kt stays a
 * compatibility projection of these roles (its `surface` is still the card, its
 * `background` the page, its `outline` the divider). The base components of
 * step 4 (ui/components/AvenControls.kt) read the real roles here; the screens
 * move over step by step (see Theme.kt).
 */
internal typealias AvenColors = AvenPalette

/** The accent tokens of [themeColor]; System borrows the default accent's macros. */
internal fun avenAccent(themeColor: AppThemeColor): AvenAccentTokens =
    AvenTokens.accents[themeColor.key] ?: AvenTokens.accents.getValue(AppThemeColor.DEFAULT_KEY)

/** The base palette of a theme: OLED is a dark variant that swaps surfaces and scrim. */
internal fun avenBase(dark: Boolean, oled: Boolean): AvenPalette = when {
    oled -> AvenTokens.Oled
    dark -> AvenTokens.Dark
    else -> AvenTokens.Light
}

/** Every role for one theme and accent: base palette with the accent's overrides. */
internal fun avenColors(themeColor: AppThemeColor, dark: Boolean, oled: Boolean = false): AvenColors {
    val accent = avenAccent(themeColor).let { if (dark || oled) it.dark else it.light }
    return avenBase(dark, oled).withAccent(accent)
}

/** Applies an accent: the four primary roles, the macro palette and what derives from them. */
internal fun AvenPalette.withAccent(accent: AvenAccentPalette): AvenPalette = copy(
    macroProtein = accent.macroProtein,
    macroCarbs = accent.macroCarbs,
    macroCarbsText = accent.macroCarbsText,
    macroFat = accent.macroFat,
    macroFiber = accent.macroFiber,
    sugar = accent.sugar,
    tertiary = accent.macroProtein,
).withPrimary(
    primary = accent.primary,
    onPrimary = accent.onPrimary,
    primaryContainer = accent.primaryContainer,
    onPrimaryContainer = accent.onPrimaryContainer,
)

/** Swaps the primary roles (fixed accent, or the wallpaper palette under System). */
internal fun AvenPalette.withPrimary(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
): AvenPalette = copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    kcal = primary,
    kcalPlanned = primary.copy(alpha = kcalPlanned.alpha),
)

/** Day-type swatch for a palette key (green, blue, amber, purple, pink, teal, orange, red). */
internal fun AvenPalette.dayType(key: String): Color? = when (key) {
    "green" -> daytypeVert
    "blue" -> daytypeBleu
    "amber" -> daytypeAmbre
    "purple" -> daytypeViolet
    "pink" -> daytypeRose
    "teal" -> daytypeSarcelle
    "orange" -> daytypeOrange
    "red" -> daytypeRouge
    else -> null
}

/** The `shadow-*` tokens of a theme (section 2.7). */
internal fun avenShadows(dark: Boolean, oled: Boolean): AvenShadows = when {
    oled -> AvenShadowTokens.Oled
    dark -> AvenShadowTokens.Dark
    else -> AvenShadowTokens.Light
}

internal val LocalAvenShadows = staticCompositionLocalOf { AvenShadowTokens.Light }

internal val LocalAvenColors = staticCompositionLocalOf {
    avenColors(AppThemeColor.fromKey(AppThemeColor.DEFAULT_KEY), dark = false)
}

/** Entry point for the design-system roles inside [ChompassTheme]. */
internal object AvenTheme {
    val colors: AvenColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAvenColors.current

    /** Drop shadows and the glass reflection; `glow` goes with the active primary. */
    val shadows: AvenShadows
        @Composable
        @ReadOnlyComposable
        get() = LocalAvenShadows.current
}
