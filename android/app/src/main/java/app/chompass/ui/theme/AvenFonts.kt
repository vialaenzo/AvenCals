package app.chompass.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.chompass.R

// Kept apart from Type.kt so the generated AvenType (AvenTokens.kt) and the
// Material Typography (Type.kt) never initialise each other in a cycle.

/**
 * One instance of the variable Manrope file at [weight]: the default variation
 * settings of a resource font set its `wght` axis from [weight].
 */
private fun manrope(weight: FontWeight): Font = Font(resId = R.font.manrope, weight = weight)

/**
 * Family of every [AvenType] style: Manrope (SIL OFL 1.1, `res/font/manrope.ttf`,
 * the variable file of google/fonts `ofl/manrope`), as in the mockup (E1 decided).
 * It covers Latin, Latin Extended, Cyrillic and Greek; Arabic, Devanagari and CJK
 * text falls back to the platform font glyph by glyph.
 */
internal val AvenFontFamily: FontFamily = FontFamily(
    manrope(FontWeight.Normal),
    manrope(FontWeight.Medium),
    manrope(FontWeight.SemiBold),
    manrope(FontWeight.Bold),
    manrope(FontWeight.ExtraBold),
)

/** Family of [AvenType.mono] (formulas, barcodes). */
internal val AvenMonoFontFamily: FontFamily = FontFamily.Monospace
