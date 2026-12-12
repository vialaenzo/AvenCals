package app.chompass.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Storage round-trip for the ambient customization enums. The stored value is
 * what [app.chompass.data.SettingsPrefsHydration] carries into
 * [ChompassTraits], and the phase accumulator multiplies real time by
 * [AmbientSpeed.timeScale], so a non-monotonic scale would make "Lively"
 * drift slower than "Calm".
 */
class AmbientTuningTest {
    @Test
    fun speed_roundTripsEveryEntry() {
        AmbientSpeed.entries.forEach { speed ->
            assertEquals(speed, AmbientSpeed.fromStorage(speed.storage))
        }
    }

    @Test
    fun speed_unknownOrAbsent_fallsBackToDefault() {
        assertEquals(AmbientSpeed.DEFAULT, AmbientSpeed.fromStorage(null))
        assertEquals(AmbientSpeed.DEFAULT, AmbientSpeed.fromStorage(""))
        assertEquals(AmbientSpeed.DEFAULT, AmbientSpeed.fromStorage("bogus"))
    }

    @Test
    fun speed_timeScaleIsMonotonic() {
        assertTrue(AmbientSpeed.CALM.timeScale < AmbientSpeed.STANDARD.timeScale)
        assertTrue(AmbientSpeed.STANDARD.timeScale < AmbientSpeed.LIVELY.timeScale)
    }

    @Test
    fun palette_roundTripsEveryEntry() {
        AmbientPalette.entries.forEach { palette ->
            assertEquals(palette, AmbientPalette.fromStorage(palette.storage))
        }
    }

    @Test
    fun palette_unknownOrAbsent_fallsBackToDefault() {
        assertEquals(AmbientPalette.DEFAULT, AmbientPalette.fromStorage(null))
        assertEquals(AmbientPalette.DEFAULT, AmbientPalette.fromStorage(""))
        assertEquals(AmbientPalette.DEFAULT, AmbientPalette.fromStorage("bogus"))
    }

    @Test
    fun storageKeys_areUniqueAcrossEnums() {
        assertEquals(AmbientSpeed.entries.size, AmbientSpeed.entries.map { it.storage }.distinct().size)
        assertEquals(AmbientPalette.entries.size, AmbientPalette.entries.map { it.storage }.distinct().size)
    }

    @Test
    fun contrast_roundTripsEveryEntry() {
        AmbientContrast.entries.forEach { contrast ->
            assertEquals(contrast, AmbientContrast.fromStorage(contrast.storage))
        }
    }

    @Test
    fun contrast_unknownOrAbsent_fallsBackToDefault() {
        assertEquals(AmbientContrast.DEFAULT, AmbientContrast.fromStorage(null))
        assertEquals(AmbientContrast.DEFAULT, AmbientContrast.fromStorage(""))
        assertEquals(AmbientContrast.DEFAULT, AmbientContrast.fromStorage("bogus"))
    }

    @Test
    fun contrast_balancedMatchesTheMockup() {
        val balanced = AmbientContrast.BALANCED
        assertEquals(1f, balanced.alphaScale, 0f)
        assertEquals(1f, balanced.blurScale, 0f)
        assertEquals(0f, balanced.darkValueFloor, 0f)
    }

    @Test
    fun contrast_isMonotonic() {
        assertTrue(AmbientContrast.SOFT.alphaScale < AmbientContrast.BALANCED.alphaScale)
        assertTrue(AmbientContrast.BALANCED.alphaScale < AmbientContrast.STRONG.alphaScale)
        // Sharper reads harder: Strong blurs less, Soft more.
        assertTrue(AmbientContrast.SOFT.blurScale > AmbientContrast.BALANCED.blurScale)
        assertTrue(AmbientContrast.BALANCED.blurScale > AmbientContrast.STRONG.blurScale)
    }

    @Test
    fun saturation_roundTripsAndStaysOrdered() {
        AmbientSaturation.entries.forEach { saturation ->
            assertEquals(saturation, AmbientSaturation.fromStorage(saturation.storage))
        }
        assertEquals(AmbientSaturation.DEFAULT, AmbientSaturation.fromStorage(null))
        assertEquals(AmbientSaturation.DEFAULT, AmbientSaturation.fromStorage("bogus"))
        assertEquals(1f, AmbientSaturation.NATURAL.chromaScale, 0f)
        assertEquals(0f, AmbientSaturation.NATURAL.darkValueFloor, 0f)
        assertTrue(AmbientSaturation.MUTED.chromaScale < AmbientSaturation.NATURAL.chromaScale)
        assertTrue(AmbientSaturation.NATURAL.chromaScale < AmbientSaturation.RICH.chromaScale)
    }
}
