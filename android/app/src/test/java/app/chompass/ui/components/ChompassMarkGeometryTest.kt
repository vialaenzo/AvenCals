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
 * Guards the hard-coded mark geometry (« C qui devient A »).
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

    private fun Rect.isInsideBox() =
        left >= 0f && top >= 0f && right <= ChompassMarkGeometry.Box && bottom <= ChompassMarkGeometry.Box

    @Test
    fun stroke_isLargeAndFitsTheMarkBox() {
        val stroke = inked(ChompassMarkGeometry.Stroke, ChompassMarkGeometry.StrokeWidth)

        assertTrue("stroke too small: $stroke", stroke.width > 120f && stroke.height > 120f)
        assertTrue("stroke escapes the 200 box: $stroke", stroke.isInsideBox())
    }

    @Test
    fun stroke_isCentredInTheBox() {
        // Launcher tiles and the welcome disc centre the box, not the drawing: an
        // off-centre mark would sit visibly askew in a round mask.
        val stroke = inked(ChompassMarkGeometry.Stroke, ChompassMarkGeometry.StrokeWidth)

        assertTrue("stroke off-centre: ${stroke.center}", abs(stroke.center.x - 100f) <= 4f && abs(stroke.center.y - 100f) <= 4f)
    }

    @Test
    fun bar_isHorizontalAndInsideTheStroke() {
        val stroke = bounds(ChompassMarkGeometry.Stroke)
        val bar = bounds(ChompassMarkGeometry.Bar)

        assertTrue("bar is empty: $bar", bar.width > 0f)
        assertEquals("bar is not horizontal: $bar", 0f, bar.height, 0.01f)
        assertTrue(
            "bar reaches outside the stroke: $bar vs $stroke",
            bar.left >= stroke.left && bar.right <= stroke.right &&
                bar.top >= stroke.top && bar.bottom <= stroke.bottom,
        )
    }
}
