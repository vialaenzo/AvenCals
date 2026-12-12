package app.chompass.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

/** WCAG contrast ratio between two colors (both luminance values are relative). */
internal fun contrastRatio(a: Color, b: Color): Double {
    val first = a.luminance().toDouble()
    val second = b.luminance().toDouble()
    return (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
}

/**
 * Content color for a filled accent: whichever of ink / blush contrasts more with the fill.
 *
 * Picking the maximum instead of thresholding on luminance keeps labels readable on mid-tone
 * fills — the dark scheme lightens the accent, where a luminance test would still choose the
 * light label and land near 2.8:1. Both brand accents and every fixed accent clear 4.5:1 here.
 */
internal fun onColorFor(fill: Color): Color {
    val ink = contrastRatio(AppColors.OnLight, fill)
    val blush = contrastRatio(AppColors.OnDark, fill)
    return if (blush >= ink) AppColors.OnDark else AppColors.OnLight
}

/**
 * Material scheme for a fixed accent, built from the design-system tokens ([avenColors]).
 *
 * Step 1 keeps the Material slot meanings the screens were written against: `surface` is
 * the card, `background` the page, `outline` the divider and `secondary*` the neutral
 * selection. Only the values move to the tokens (accent tones, error set, macro tertiary,
 * OLED containers).
 *
 * Step 4 kept this projection: the ~200 explicit `surface*` / `outline` /
 * `secondaryContainer` call sites and the implicit consumers (Card, NavigationBar,
 * LinearProgressIndicator, Surface defaults…) still read these meanings. The base
 * components (ui/components/AvenControls.kt, SegmentedTabs, WheelPicker, text
 * fields) read the real roles from [AvenTheme.colors] instead; screens move over
 * in their own steps, after which this projection can follow the real M3 meaning.
 */
private fun fixedScheme(colors: AvenColors, dark: Boolean, divider: Color): ColorScheme {
    val protein = colors.macroProtein
    val base = if (dark) {
        darkColorScheme(
            tertiary = protein,
            onTertiary = onColorFor(protein),
            tertiaryContainer = lerp(protein, Color.Black, 0.6f),
            onTertiaryContainer = lerp(protein, Color.White, 0.7f),
        )
    } else {
        lightColorScheme(
            tertiary = protein,
            onTertiary = onColorFor(protein),
            tertiaryContainer = lerp(protein, Color.White, 0.85f),
            onTertiaryContainer = protein,
        )
    }
    return base.copy(
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        primaryContainer = colors.primaryContainer,
        onPrimaryContainer = colors.onPrimaryContainer,
        secondary = colors.onSurfaceVariant,
        onSecondary = colors.onSurface,
        secondaryContainer = colors.surfaceContainerHigh,
        onSecondaryContainer = colors.onSurface,
        error = colors.error,
        onError = colors.onError,
        errorContainer = colors.errorContainer,
        onErrorContainer = colors.onErrorContainer,
        scrim = colors.scrim,
    ).withNeutrals(colors, divider)
}

/** Neutral slots of the compatibility projection (also the OLED override of dynamic color). */
private fun ColorScheme.withNeutrals(colors: AvenColors, divider: Color): ColorScheme = copy(
    background = colors.surface,
    onBackground = colors.onSurface,
    surface = colors.surfaceContainer,
    onSurface = colors.onSurface,
    surfaceVariant = colors.surfaceContainerLow,
    onSurfaceVariant = colors.onSurfaceVariant,
    surfaceContainerLow = colors.surfaceContainerLow,
    surfaceContainer = colors.surfaceContainerLow,
    surfaceContainerHigh = colors.surfaceContainerHigh,
    surfaceContainerHighest = colors.surfaceContainerHigh,
    outline = divider,
    outlineVariant = colors.outlineVariant,
)

internal fun lightColors(themeColor: AppThemeColor): ColorScheme =
    fixedScheme(avenColors(themeColor, dark = false), dark = false, divider = AppColors.DividerLight)

internal fun darkColors(themeColor: AppThemeColor): ColorScheme =
    fixedScheme(avenColors(themeColor, dark = true), dark = true, divider = AppColors.DividerDark)

/** OLED scheme: the dark text and accents on the OLED surfaces. */
internal fun oledColors(themeColor: AppThemeColor): ColorScheme =
    fixedScheme(avenColors(themeColor, dark = true, oled = true), dark = true, divider = AppColors.DividerOled)

/** Overrides a scheme's neutral surfaces with the OLED set (dynamic paths). */
private fun ColorScheme.withOledNeutrals(): ColorScheme =
    withNeutrals(AvenTokens.Oled, AppColors.DividerOled).copy(scrim = AvenTokens.Oled.scrim)

/**
 * Root Compose theme.
 *
 * Two palette regimes:
 * - [AppThemeColor.SYSTEM] + [useDynamicColor] on Android 12+ = Material You, wallpaper-derived
 *   surfaces and primary; OLED keeps the true-black neutral override.
 * - Every fixed accent (including [AppThemeColor.PLUM], the default, and
 *   [AppThemeColor.PEACH]) = the curated cream/blush/plum neutral palette with that accent as
 *   primary. Fixed accents never borrow wallpaper neutrals — that is what System is for.
 */
@Composable
fun ChompassTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    oledTheme: Boolean = false,
    themeColor: AppThemeColor = AppThemeColor.SYSTEM,
    useDynamicColor: Boolean = true,
    glassBlur: Boolean = true,
    ambientMotion: Boolean = true,
    glassStrength: GlassStrength = GlassStrength.DEFAULT,
    ambientIntensity: AmbientIntensity = AmbientIntensity.DEFAULT,
    ambientContrast: AmbientContrast = AmbientContrast.DEFAULT,
    ambientSaturation: AmbientSaturation = AmbientSaturation.DEFAULT,
    ambientSpeed: AmbientSpeed = AmbientSpeed.DEFAULT,
    ambientPalette: AmbientPalette = AmbientPalette.DEFAULT,
    ambientTilt: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val usesSystemPalette = themeColor.usesSystemPalette &&
        useDynamicColor &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    // OLED is a dark variant: every dark-mode code path (dynamic scheme selection,
    // accent computation) treats it as dark; only the neutral surfaces differ.
    val dark = darkTheme || oledTheme

    val colorScheme = when {
        usesSystemPalette -> {
            val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (oledTheme) scheme.withOledNeutrals() else scheme
        }
        else -> {
            // A fixed accent owns its neutrals: the curated cream/blush/plum palette,
            // never wallpaper-derived surfaces (that is what System is for).
            val accent = if (themeColor.usesSystemPalette) {
                AppThemeColor.fromKey(AppThemeColor.DEFAULT_KEY)
            } else {
                themeColor
            }
            when {
                oledTheme -> oledColors(accent)
                dark -> darkColors(accent)
                else -> lightColors(accent)
            }
        }
    }
    // Design-system roles for this theme; under System the wallpaper primaries
    // replace the accent's (the macro palette stays the default accent's).
    val aven = avenColors(themeColor, dark = dark, oled = oledTheme).let { colors ->
        if (usesSystemPalette) {
            colors.withPrimary(
                primary = colorScheme.primary,
                onPrimary = colorScheme.onPrimary,
                primaryContainer = colorScheme.primaryContainer,
                onPrimaryContainer = colorScheme.onPrimaryContainer,
            )
        } else {
            colors
        }
    }
    // Mirror the scheme primary into AppColors so Calorie accents equal
    // colorScheme.primary in every mode (UI-audit 2.4); macros follow the theme.
    AppColors.setThemeColor(themeColor, colorScheme.primary, aven)
    // Expressive-motion skip (recorded): material3 1.4.0 (BOM 2026.02.01) keeps
    // MaterialExpressiveTheme/MotionScheme internal, so the root stays on
    // MaterialTheme; custom surfaces carry the motion via AppMotion specs.
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
    ) {
        CompositionLocalProvider(
            LocalAvenColors provides aven,
            LocalAvenShadows provides avenShadows(dark = dark, oled = oledTheme),
            LocalChompassTraits provides ChompassTraits(
                glassBlur = glassBlur,
                ambientMotion = ambientMotion,
                glassStrength = glassStrength,
                ambientIntensity = ambientIntensity,
                ambientContrast = ambientContrast,
                ambientSaturation = ambientSaturation,
                ambientSpeed = ambientSpeed,
                ambientPalette = ambientPalette,
                ambientTilt = ambientTilt,
                oled = oledTheme,
            )
        ) {
            content()
        }
    }
}
