package app.chompass.ui.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Overlay series read by stroke pattern, not by color alone (design system v2,
 * section 2.2): the first four series get four distinct patterns, the first
 * one solid, and the cycle repeats.
 */
class OverlaySeriesDashTest {
    @Test
    fun firstSeriesIsSolid() {
        assertNull(overlaySeriesDashDp(0))
    }

    @Test
    fun firstFourSeriesHaveDistinctPatterns() {
        val patterns = (0 until 4).map { overlaySeriesDashDp(it)?.toList() }
        assertEquals(4, patterns.toSet().size)
    }

    @Test
    fun patternsCycleAfterFour() {
        for (i in 0 until 4) {
            assertEquals(overlaySeriesDashDp(i)?.toList(), overlaySeriesDashDp(i + 4)?.toList())
        }
    }
}
