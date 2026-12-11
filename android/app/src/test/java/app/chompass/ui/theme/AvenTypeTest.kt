package app.chompass.ui.theme

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Design-system step 2: the 13 text styles (AvenType, generated from
 * docs/design-system/tokens/tokens.json) and the Material slots built on them.
 */
class AvenTypeTest {
    private val numbers = listOf(AvenType.numHero, AvenType.numLg, AvenType.numMd, AvenType.numSm)
    private val text = listOf(
        AvenType.titleScreen, AvenType.titleSheet, AvenType.titleSection, AvenType.bodyLg, AvenType.body,
        AvenType.label, AvenType.labelSm, AvenType.caption, AvenType.overline,
    )

    @Test
    fun scale_matchesSection24() {
        assertEquals(44.sp, AvenType.numHero.fontSize)
        assertEquals(20.sp, AvenType.titleSheet.fontSize)
        assertEquals(16.sp, AvenType.bodyLg.fontSize)
        assertEquals(14.sp, AvenType.body.fontSize)
        assertEquals(12.sp, AvenType.caption.fontSize)
        assertEquals(11.sp, AvenType.overline.fontSize)
        assertEquals(20.sp, AvenType.body.lineHeight)
    }

    @Test
    fun onlyThreeWeights() {
        val allowed = setOf(FontWeight.W500, FontWeight.W600, FontWeight.W700)
        (numbers + text + AvenType.mono).forEach { style ->
            assertEquals(true, style.fontWeight in allowed)
        }
    }

    @Test
    fun numbers_useTabularFigures_textDoesNot() {
        numbers.forEach { assertEquals("tnum", it.fontFeatureSettings) }
        text.forEach { assertNull(it.fontFeatureSettings) }
        assertEquals("tnum", AvenType.body.tabular().fontFeatureSettings)
        assertEquals(AvenType.body.fontSize, AvenType.body.tabular().fontSize)
    }

    @Test
    fun materialSlots_comeFromTheScale() {
        assertEquals(AvenType.titleScreen, Typography.headlineSmall)
        assertEquals(AvenType.titleSheet, Typography.titleLarge)
        assertEquals(AvenType.titleSection, Typography.titleMedium)
        assertEquals(AvenType.bodyLg, Typography.bodyLarge)
        assertEquals(AvenType.body, Typography.bodyMedium)
        assertEquals(AvenType.caption, Typography.bodySmall)
        assertEquals(AvenType.label, Typography.labelLarge)
        assertEquals(AvenType.labelSm, Typography.labelMedium)
        assertEquals(AvenType.overline, Typography.labelSmall)
    }
}
