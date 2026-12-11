package app.chompass.ui.theme

import androidx.compose.ui.text.font.FontFamily

// Kept apart from Type.kt so the generated AvenType (AvenTokens.kt) and the
// Material Typography (Type.kt) never initialise each other in a cycle.

/**
 * Family of every [AvenType] style. Stays the platform font (Roboto) until the
 * Manrope evolution (E1) is decided; the scale applies already.
 */
internal val AvenFontFamily: FontFamily = FontFamily.Default

/** Family of [AvenType.mono] (formulas, barcodes). */
internal val AvenMonoFontFamily: FontFamily = FontFamily.Monospace
