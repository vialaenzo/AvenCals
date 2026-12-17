package app.chompass.ui.components

import android.app.Application
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.PathParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * Guards the hard-coded mark geometry (« A en couverts »).
 *
 * A malformed path constant is the only silent failure mode here: the Canvas would draw
 * nothing (or draw off-canvas) without any error, and the welcome intro would look like a
 * blank screen. Robolectric supplies the Android `Path` implementation the parser needs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class ChompassMarkGeometryTest {
    private fun bounds(d: String): Rect = PathParser().parsePathString(d).toPath().getBounds()

    /** Path bounds grown by half the stroke: what the round caps actually cover. */
    private fun inked(d: String, width: Float): Rect = bounds(d).inflate(width / 2f)

    /** Every part with its stroke width. */
    private val parts = listOf(
        ChompassMarkGeometry.ForkHandle to ChompassMarkGeometry.HandleWidth,
        ChompassMarkGeometry.KnifeHandle to ChompassMarkGeometry.HandleWidth,
        ChompassMarkGeometry.ForkHead to ChompassMarkGeometry.TineWidth,
        ChompassMarkGeometry.KnifeBlade to ChompassMarkGeometry.BladeEdgeWidth,
        ChompassMarkGeometry.Bar to ChompassMarkGeometry.BarWidth,
    )

    /** The whole mark's inked bounds. */
    private fun mark(): Rect = parts
        .map { (d, width) -> inked(d, width) }
        .reduce { acc, rect ->
            Rect(
                minOf(acc.left, rect.left),
                minOf(acc.top, rect.top),
                maxOf(acc.right, rect.right),
                maxOf(acc.bottom, rect.bottom),
            )
        }

    private fun Rect.isInsideBox() =
        left >= 0f && top >= 0f && right <= ChompassMarkGeometry.Box && bottom <= ChompassMarkGeometry.Box

    @Test
    fun mark_isLargeAndFitsTheMarkBox() {
        val mark = mark()

        assertTrue("mark too small: $mark", mark.width > 100f && mark.height > 150f)
        assertTrue("mark escapes the 200 box: $mark", mark.isInsideBox())
    }

    @Test
    fun mark_isCentredInTheBox() {
        // Launcher tiles and the welcome disc centre the box, not the drawing: an
        // off-centre mark would sit visibly askew in a round mask.
        val mark = mark()

        assertTrue("mark off-centre: ${mark.center}", abs(mark.center.x - 100f) <= 4f && abs(mark.center.y - 100f) <= 4f)
    }

    @Test
    fun handles_spreadIntoTheLegsOfAnA() {
        val fork = bounds(ChompassMarkGeometry.ForkHandle)
        val knife = bounds(ChompassMarkGeometry.KnifeHandle)

        // Both legs land on the same baseline, the fork on the left and the knife on the right.
        assertEquals("legs do not land together", fork.bottom, knife.bottom, 0.01f)
        assertTrue("fork leg is not on the left: $fork vs $knife", fork.left < knife.left && fork.right < knife.right)
    }

    @Test
    fun bar_isHorizontalAndBetweenTheLegs() {
        val fork = bounds(ChompassMarkGeometry.ForkHandle)
        val knife = bounds(ChompassMarkGeometry.KnifeHandle)
        val bar = bounds(ChompassMarkGeometry.Bar)

        assertTrue("bar is empty: $bar", bar.width > 0f)
        assertEquals("bar is not horizontal: $bar", 0f, bar.height, 0.01f)
        assertTrue(
            "bar reaches outside the legs: $bar vs $fork / $knife",
            bar.left >= fork.left && bar.right <= knife.right &&
                bar.top >= maxOf(fork.top, knife.top) && bar.bottom <= fork.bottom,
        )
    }
}
