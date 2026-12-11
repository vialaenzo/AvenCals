package app.chompass.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Pinned 8-swatch day-type palette (UI-UX 2026-09-23 §10). The keys are stored in
 * profiles; the colors come from the design-system `daytype-*` tokens, one set per
 * theme (C13) so each swatch keeps its contrast on cream and on plum.
 */
val DayTypePaletteKeys =
    listOf("green", "blue", "amber", "purple", "pink", "teal", "orange", "red")

/**
 * Resolves a profile's display color in the active theme. Null/unknown keys fall
 * back to a stable auto-assignment: the palette index is derived from the profile
 * id, so the same profile keeps the same color across sessions and devices.
 */
fun dayTypeColor(key: String?, profileId: String): Color {
    val palette = AppColors.Palette
    key?.let { palette.dayType(it) }?.let { return it }
    val n = DayTypePaletteKeys.size
    val index = ((profileId.hashCode() % n) + n) % n
    return palette.dayType(DayTypePaletteKeys[index])!!
}
