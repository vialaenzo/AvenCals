package app.chompass.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Swipe between Home, Progress and Settings. */
class TabSwipeTest {
    private fun direction(dx: Float, velocityX: Float = 0f) = tabSwipeDirection(
        dx = dx,
        velocityX = velocityX,
        distance = 96f,
        flingDistance = 40f,
        flingVelocity = 600f,
    )

    @Test
    fun longDrag_changesTab_whateverItsSpeed() {
        assertEquals(1, direction(dx = -120f))
        assertEquals(-1, direction(dx = 120f))
    }

    @Test
    fun shortFlick_changesTab() {
        assertEquals(1, direction(dx = -50f, velocityX = -900f))
        assertEquals(-1, direction(dx = 50f, velocityX = 900f))
    }

    @Test
    fun shortSlowDrag_staysPut() {
        assertEquals(0, direction(dx = -60f, velocityX = -200f))
    }

    @Test
    fun tinyFlick_staysPut() {
        assertEquals(0, direction(dx = -20f, velocityX = -2000f))
    }

    @Test
    fun flickBackAgainstTheDrag_staysPut() {
        // Dragged left, then flicked back right before lifting.
        assertEquals(0, direction(dx = -50f, velocityX = 900f))
    }

    @Test
    fun adjacentTab_stepsWithinTheTabs() {
        val tabs = ChompassRoutes.bottomTabs
        assertEquals(ChompassRoutes.PROGRESS, adjacentTab(tabs, ChompassRoutes.HOME, 1))
        assertEquals(ChompassRoutes.REVIEW, adjacentTab(tabs, ChompassRoutes.PROGRESS, 1))
        assertEquals(ChompassRoutes.SETTINGS, adjacentTab(tabs, ChompassRoutes.REVIEW, 1))
        assertEquals(ChompassRoutes.HOME, adjacentTab(tabs, ChompassRoutes.PROGRESS, -1))
    }

    @Test
    fun adjacentTab_stopsAtBothEnds_andOffTheTabs() {
        val tabs = ChompassRoutes.bottomTabs
        assertNull(adjacentTab(tabs, ChompassRoutes.HOME, -1))
        assertNull(adjacentTab(tabs, ChompassRoutes.SETTINGS, 1))
        assertNull(adjacentTab(tabs, ChompassRoutes.ONBOARDING, 1))
        assertNull(adjacentTab(tabs, null, 1))
    }
}
