package app.chompass.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** Hatched share of a tracker bar past its limit (design system v2, step 6). */
class TrackerOverFractionTest {
    @Test
    fun withinOrAtLimit_isZero() {
        assertEquals(0f, trackerOverFraction(250.0, 400), 0f)
        assertEquals(0f, trackerOverFraction(400.0, 400), 0f)
    }

    @Test
    fun noLimit_isZero() {
        assertEquals(0f, trackerOverFraction(900.0, 0), 0f)
    }

    @Test
    fun pastLimit_isTheOverShareOfTheTotal() {
        // 500 mg against a 400 mg limit: the last 100 / 500 of the full bar.
        assertEquals(0.2f, trackerOverFraction(500.0, 400), 1e-6f)
    }
}
