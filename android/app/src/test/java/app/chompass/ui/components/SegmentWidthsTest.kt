package app.chompass.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Design-system step 4: segmented tabs size each segment from its label (R24). */
class SegmentWidthsTest {
    @Test
    fun labelsThatFit_keepTheirWidthAndShareTheRest() {
        val natural = listOf(60, 90, 70, 80)
        val widths = segmentWidths(natural, available = 340)
        assertEquals(340, widths.sum())
        natural.zip(widths).forEach { (label, width) -> assertTrue(width >= label) }
        // 40 px left over: 10 each, so the wide "Fréquents" segment stays the widest.
        assertEquals(listOf(70, 100, 80, 90), widths)
    }

    @Test
    fun roundingRemainder_goesToTheLastSegment() {
        assertEquals(listOf(11, 11, 12), segmentWidths(listOf(10, 10, 10), available = 34))
    }

    @Test
    fun labelsThatDoNotFit_shareEqually() {
        assertEquals(listOf(50, 50, 50, 53), segmentWidths(listOf(80, 90, 70, 80), available = 203))
    }

    @Test
    fun noSegment_noWidth() {
        assertEquals(emptyList<Int>(), segmentWidths(emptyList(), available = 100))
    }
}
