package app.chompass.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

/** Add Food tool tiles (Photo · More · Barcode) share the row equally. */
class ToolTileWidthsTest {
    @Test
    fun labelsThatFit_getEqualShares() {
        // "Code-barres" is the widest label but its tile is no wider.
        assertEquals(listOf(100, 100, 100), toolTileWidths(listOf(40, 60, 90), available = 300))
    }

    @Test
    fun roundingRemainder_goesToTheLastTile() {
        assertEquals(listOf(33, 33, 34), toolTileWidths(listOf(20, 20, 20), available = 100))
    }

    @Test
    fun aLabelWiderThanAShare_fallsBackToLabelWidths() {
        // 130 > 100: the long label keeps its width, the others share the rest.
        assertEquals(listOf(70, 80, 150), toolTileWidths(listOf(50, 60, 130), available = 300))
    }

    @Test
    fun noTile_noWidth() {
        assertEquals(emptyList<Int>(), toolTileWidths(emptyList(), available = 100))
    }
}
