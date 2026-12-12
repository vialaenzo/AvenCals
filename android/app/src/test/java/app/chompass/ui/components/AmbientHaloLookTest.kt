package app.chompass.ui.components

import androidx.compose.ui.graphics.Color
import app.chompass.ui.theme.AmbientContrast
import app.chompass.ui.theme.AmbientIntensity
import app.chompass.ui.theme.AmbientSaturation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max

/**
 * The mockup's halos (`.amb-live`) at Balanced contrast + Natural saturation:
 * opacity as authored, hues untouched, a disc blurred by 48 that fades out.
 */
class AmbientHaloLookTest {
    @Test
    fun balanced_keepsTheMockupOpacity() {
        assertEquals(1f, ambientOpacityScale(1f, AmbientContrast.BALANCED), 0f)
    }

    @Test
    fun opacity_followsIntensityAndContrast() {
        val soft = ambientOpacityScale(1f, AmbientContrast.SOFT)
        val strong = ambientOpacityScale(1f, AmbientContrast.STRONG)
        assertTrue(soft < 1f)
        assertTrue(strong > 1f)
        assertTrue(ambientOpacityScale(AmbientIntensity.VIVID.alphaScale, AmbientContrast.BALANCED) > 1f)
        assertTrue(ambientOpacityScale(AmbientIntensity.SUBTLE.alphaScale, AmbientContrast.BALANCED) < 1f)
    }

    @Test
    fun blurredDisc_isNearlyFullInsideAndFadesOut() {
        // Primary halo: 240 disc, blur 48.
        val profile = blurredDiscProfile(discRadius = 120f, sigma = 48f, count = 16)
        assertEquals(0.956f, profile.first(), 0.01f)
        assertEquals(0f, profile.last(), 0f)
        for (i in 1 until profile.size) assertTrue(profile[i] <= profile[i - 1] + 1e-4f)
        // At the disc's edge (120 of a 264 reach) a straight edge would be half
        // covered; the disc's curve, a radius only 2.5 blurs wide, leaves a bit less.
        val atEdge = blurredDiscProfile(120f, 48f, count = 23)[10]
        assertTrue(atEdge in 0.35f..0.5f)
    }

    @Test
    fun drift_goesThereAndBackOverTwoPeriods() {
        val period = 18_000L
        val ms = 1_000_000L
        assertEquals(0f, driftTravel(0L, period), 1e-4f)
        assertEquals(0.5f, driftTravel(period / 2 * ms, period), 1e-3f)
        assertEquals(1f, driftTravel(period * ms, period), 1e-4f)
        assertEquals(0f, driftTravel(2 * period * ms, period), 1e-4f)
        // Hours in, the phase still lands on the same curve.
        assertEquals(1f, driftTravel((1_000 * 2 + 1) * period * ms, period), 1e-3f)
    }

    @Test
    fun naturalBalanced_leavesColorUntouched() {
        val color = Color(0.2f, 0.55f, 0.9f)
        assertEquals(color, ambientDisplayColor(color, AmbientSaturation.NATURAL, AmbientContrast.BALANCED, darkBackground = true))
        assertEquals(color, ambientDisplayColor(color, AmbientSaturation.NATURAL, AmbientContrast.BALANCED, darkBackground = false))
        assertEquals(color, ambientDisplayColor(color, AmbientSaturation.NATURAL, AmbientContrast.STRONG, darkBackground = false))
    }

    @Test
    fun rich_raisesChromaAndLiftsMuddyDarkColors() {
        val muddy = Color(0.22f, 0.18f, 0.16f)
        val rich = ambientDisplayColor(muddy, AmbientSaturation.RICH, AmbientContrast.BALANCED, darkBackground = true)
        assertTrue(chroma(rich) > chroma(muddy))
        assertTrue(maxChannel(rich) >= AmbientSaturation.RICH.darkValueFloor - 1f / 255f)
    }

    @Test
    fun muted_lowersChroma() {
        val vivid = Color(0.9f, 0.1f, 0.15f)
        val muted = ambientDisplayColor(vivid, AmbientSaturation.MUTED, AmbientContrast.BALANCED, darkBackground = false)
        assertTrue(chroma(muted) < chroma(vivid))
    }

    @Test
    fun gray_staysGrayWhenLifted() {
        val gray = Color(0.3f, 0.3f, 0.3f)
        val lifted = ambientDisplayColor(gray, AmbientSaturation.RICH, AmbientContrast.STRONG, darkBackground = true)
        assertEquals(lifted.red, lifted.green, 1e-4f)
        assertEquals(lifted.green, lifted.blue, 1e-4f)
        assertTrue(lifted.red >= AmbientSaturation.RICH.darkValueFloor - 1f / 255f)
    }

    private fun chroma(color: Color): Float =
        max(color.red, max(color.green, color.blue)) - minOf(color.red, color.green, color.blue)

    private fun maxChannel(color: Color): Float = max(color.red, max(color.green, color.blue))
}
