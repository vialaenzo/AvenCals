package app.chompass.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The same style with tabular figures, for any value that changes (R1). */
internal fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * Segmented-tab label on a bar narrower than 300 dp (SegmentedTabs, R24):
 * `label` at 13 sp without tracking, so "Fréquents" or "Recettes" fit a
 * 320 dp phone. Not a scale step; only the segmented control reads it.
 */
internal val AvenSegmentCompactLabel: TextStyle = AvenType.label.copy(fontSize = 13.sp, letterSpacing = 0.sp)

/**
 * Onboarding « Votre plan » hero: `num-hero` enlarged to 56 / 60 as the mockup
 * draws it (`font-size:56px;line-height:60px` on `.num-hero`). Not a scale
 * step; only that screen reads it.
 */
internal val AvenPlanHeroNumber: TextStyle = AvenType.numHero.copy(fontSize = 56.sp, lineHeight = 60.sp)

/**
 * Material slots filled from [AvenType] where the design maps them (section 2.4).
 * The display and headline slots without a match keep their Material values:
 * `displaySmall` still serves the wheel-picker separators, and the onboarding
 * headers read [AvenType.titleScreen] directly.
 */
val Typography = Typography(
    displayLarge = TextStyle(fontFamily = AvenFontFamily, fontWeight = FontWeight.Normal, fontSize = 57.sp, lineHeight = 64.sp),
    displayMedium = TextStyle(fontFamily = AvenFontFamily, fontWeight = FontWeight.Normal, fontSize = 45.sp, lineHeight = 52.sp),
    displaySmall = TextStyle(fontFamily = AvenFontFamily, fontWeight = FontWeight.Normal, fontSize = 36.sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontFamily = AvenFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = AvenFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 36.sp),
    headlineSmall = AvenType.titleScreen,
    titleLarge = AvenType.titleSheet,
    titleMedium = AvenType.titleSection,
    titleSmall = TextStyle(fontFamily = AvenFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = AvenType.bodyLg,
    bodyMedium = AvenType.body,
    bodySmall = AvenType.caption,
    labelLarge = AvenType.label,
    labelMedium = AvenType.labelSm,
    labelSmall = AvenType.overline,
)
