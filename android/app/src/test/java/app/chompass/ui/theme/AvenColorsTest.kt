package app.chompass.ui.theme

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Design-system step 1: the theme reads the generated tokens (AvenTokens.kt, from
 * docs/design-system/tokens/ through scripts/design_tokens.py).
 */
class AvenColorsTest {
    @After
    fun tearDown() {
        AppColors.setThemeColor(AppThemeColor.SYSTEM)
    }

    @Test
    fun everyAccent_hasTokens() {
        AppThemeColor.entries.filterNot { it.usesSystemPalette }.forEach { accent ->
            assertNotNull(accent.key, AvenTokens.accents[accent.key])
        }
    }

    @Test
    fun system_borrowsTheDefaultAccent() {
        assertEquals(
            avenAccent(AppThemeColor.fromKey(AppThemeColor.DEFAULT_KEY)),
            avenAccent(AppThemeColor.SYSTEM),
        )
    }

    @Test
    fun scheme_primaryRolesComeFromTheAccentTokens() {
        val plum = AvenTokens.accents.getValue("plum")
        assertEquals(plum.light.primary, lightColors(AppThemeColor.PLUM).primary)
        assertEquals(plum.dark.primary, darkColors(AppThemeColor.PLUM).primary)
        assertEquals(plum.dark.onPrimary, oledColors(AppThemeColor.PLUM).onPrimary)
        assertEquals(plum.dark.primaryContainer, darkColors(AppThemeColor.PLUM).primaryContainer)
    }

    @Test
    fun scheme_keepsTheCompatibilitySlots() {
        // Until the component step, Material `surface` is the card and `background` the page.
        val light = lightColors(AppThemeColor.PLUM)
        assertEquals(AvenTokens.Light.surface, light.background)
        assertEquals(AvenTokens.Light.surfaceContainer, light.surface)
        val oled = oledColors(AppThemeColor.PLUM)
        assertEquals(AvenTokens.Oled.surface, oled.background)
    }

    @Test
    fun tertiary_staysTheAccentProtein() {
        AppThemeColor.entries.filterNot { it.usesSystemPalette }.forEach { accent ->
            assertEquals(avenAccent(accent).light.macroProtein, lightColors(accent).tertiary)
            assertEquals(avenAccent(accent).dark.macroProtein, darkColors(accent).tertiary)
        }
    }

    @Test
    fun macros_followTheThemeAndAccent() {
        val peach = AvenTokens.accents.getValue("peach")
        AppColors.setThemeColor(AppThemeColor.PEACH, null, avenColors(AppThemeColor.PEACH, dark = true))
        assertEquals(peach.dark.macroFat, AppColors.Fat)
        assertEquals(peach.dark.sugar, AppColors.Sugar)
        AppColors.setThemeColor(AppThemeColor.PEACH, null, avenColors(AppThemeColor.PEACH, dark = false))
        assertEquals(peach.light.macroFat, AppColors.Fat)
        assertEquals(peach.light.macroCarbsText, AppColors.CarbsText)
        // Outside a theme the getters fall back to the light tones of the accent.
        AppColors.setThemeColor(AppThemeColor.PEACH)
        assertEquals(peach.light.macroProtein, AppColors.Protein)
    }

    @Test
    fun widgetMacroPalettes_useTheLightAccentTones() {
        AppThemeColor.entries.filterNot { it.usesSystemPalette }.forEach { accent ->
            assertEquals(avenAccent(accent).light.macroFat, ThemeMacroPalettes.getValue(accent).fat)
        }
    }

    @Test
    fun dayTypes_coverEveryKeyInBothThemes() {
        DayTypePaletteKeys.forEach { key ->
            assertNotNull(key, AvenTokens.Light.dayType(key))
            assertNotNull(key, AvenTokens.Dark.dayType(key))
        }
        assertEquals(8, DayTypePaletteKeys.map { AvenTokens.Dark.dayType(it) }.toSet().size)
    }

    @Test
    fun dayTypes_switchWithTheTheme() {
        AppColors.setThemeColor(AppThemeColor.PLUM, null, avenColors(AppThemeColor.PLUM, dark = false))
        val light = dayTypeColor("green", "any")
        AppColors.setThemeColor(AppThemeColor.PLUM, null, avenColors(AppThemeColor.PLUM, dark = true))
        val dark = dayTypeColor("green", "any")
        assertEquals(AvenTokens.Light.daytypeVert, light)
        assertEquals(AvenTokens.Dark.daytypeVert, dark)
        assertNotEquals(light, dark)
    }

    @Test
    fun withPrimary_movesKcalWithThePrimary() {
        val colors = avenColors(AppThemeColor.BLUE, dark = true)
        assertEquals(colors.primary, colors.kcal)
        assertTrue(colors.kcalPlanned.alpha < 1f)
        assertEquals(colors.primary.copy(alpha = colors.kcalPlanned.alpha), colors.kcalPlanned)
    }
}
