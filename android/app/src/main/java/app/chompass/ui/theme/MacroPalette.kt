package app.chompass.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.chompass.R
import app.chompass.models.AutoBalanceMacro
import app.chompass.models.HomeTopNutrient
import app.chompass.models.OptionalNutrient
import java.util.Locale

/** Core nutrients that share a per-theme palette (P / C / F / fiber). */
enum class MacroKind {
    CALORIES,
    PROTEIN,
    CARBS,
    FAT,
    FIBER,
    ;

    fun color(): Color = when (this) {
        CALORIES -> AppColors.Calorie
        PROTEIN -> AppColors.Protein
        CARBS -> AppColors.Carbs
        FAT -> AppColors.Fat
        FIBER -> AppColors.Fiber
    }

    /**
     * Text tone of the nutrient (letters, values): its bar color, except carbs,
     * whose yellow misses 4.5:1 on light grounds and reads `macro-carbs-text` (R21).
     */
    fun textColor(): Color = if (this == CARBS) AppColors.CarbsText else color()

    /** Chip letter before the gram value — per-locale (#111): pt-BR fat = "G" (Gordura). */
    fun glyphRes(): Int = when (this) {
        PROTEIN -> R.string.macro_glyph_protein
        CARBS -> R.string.macro_glyph_carbs
        FAT -> R.string.macro_glyph_fat
        FIBER -> R.string.macro_glyph_fiber
        CALORIES -> R.string.macro_glyph_calories
    }
}

fun AutoBalanceMacro.toMacroKind(): MacroKind = when (this) {
    AutoBalanceMacro.PROTEIN -> MacroKind.PROTEIN
    AutoBalanceMacro.CARBS -> MacroKind.CARBS
    AutoBalanceMacro.FAT -> MacroKind.FAT
}

fun macroKindFromGlyph(glyph: String): MacroKind? = when (glyph.uppercase(Locale.ROOT)) {
    "P" -> MacroKind.PROTEIN
    "C" -> MacroKind.CARBS
    "F" -> MacroKind.FAT
    else -> null
}

fun OptionalNutrient.macroAccentColor(): Color? = when (this) {
    OptionalNutrient.FIBER -> AppColors.Fiber
    else -> null
}

/** Per-theme macro colors — distinct but harmonious with each accent. */
data class MacroPalette(
    val protein: Color,
    val carbs: Color,
    val fat: Color,
    val fiber: Color,
    /** Fallback for non-core nutrients; themed paths use [mutedNutrient] where composition is available. */
    val muted: Color = MutedNeutral,
) {
    fun proteinArgb(): Int = protein.toArgb() and 0xFFFFFF
    fun carbsArgb(): Int = carbs.toArgb() and 0xFFFFFF
    fun fatArgb(): Int = fat.toArgb() and 0xFFFFFF
    fun fiberArgb(): Int = fiber.toArgb() and 0xFFFFFF

    fun colorFor(nutrient: HomeTopNutrient): Color = when (nutrient) {
        HomeTopNutrient.CALORIES -> muted
        HomeTopNutrient.PROTEIN -> protein
        HomeTopNutrient.CARBS -> carbs
        HomeTopNutrient.FAT -> fat
        HomeTopNutrient.FIBER -> fiber
        else -> muted
    }

    fun hexForNutrientId(id: String): Int = when (id) {
        HomeTopNutrient.PROTEIN.storageKey -> proteinArgb()
        HomeTopNutrient.CARBS.storageKey -> carbsArgb()
        HomeTopNutrient.FAT.storageKey -> fatArgb()
        HomeTopNutrient.FIBER.storageKey -> fiberArgb()
        else -> proteinArgb()
    }

}

/**
 * Per-accent macro colors for surfaces outside Compose (widgets, snapshots): the light
 * tones of the design-system accent table ([AvenTokens.accents]). Compose reads the
 * theme-aware [AppColors] getters instead, which switch to the dark tones in dark/OLED.
 *
 * Hues per macro: protein indigo, carbs amber, fat burnt orange, fiber leaf green; each
 * accent nudges them away from its primary (design system, section 2.3).
 */
internal val ThemeMacroPalettes: Map<AppThemeColor, MacroPalette> =
    AppThemeColor.entries.filterNot { it.usesSystemPalette }.associateWith { theme ->
        val tones = avenAccent(theme).light
        MacroPalette(
            protein = tones.macroProtein,
            carbs = tones.macroCarbs,
            fat = tones.macroFat,
            fiber = tones.macroFiber,
        )
    }
