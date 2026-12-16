package app.chompass.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Swipe between the bottom tabs (Home, Progress, Review, Settings): a firm horizontal
 * swipe anywhere on the tab's content moves to the neighbouring tab, with the
 * tab slide the bar already uses. Swiping left (finger moving left) goes to the
 * next tab, right to the previous one.
 *
 * Gestures that already own a horizontal drag keep it: the diary rows
 * (favourite / delete), the day swipe above « Suivis » (date, gauge, macros), scrolling
 * rows. They sit deeper in the tree, see each move first and consume it once
 * past their slop, which cancels this one. Sheets live in their own windows
 * and never reach it.
 *
 * [onSwipe] receives +1 for the next tab, -1 for the previous one.
 */
internal fun Modifier.tabSwipe(enabled: Boolean, onSwipe: (direction: Int) -> Unit): Modifier =
    if (!enabled) {
        this
    } else {
        pointerInput(onSwipe) {
            val distance = TabSwipeDistance.toPx()
            val flingDistance = TabSwipeFlingDistance.toPx()
            val flingVelocity = TabSwipeFlingVelocity.toPx()
            awaitEachGesture {
                // A row's click may already have taken the down; the swipe is
                // still ours as long as nothing claims the moves.
                val down = awaitFirstDown(requireUnconsumed = false)
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var dx = 0f
                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                    change.consume()
                    dx += overSlop
                    tracker.addPosition(change.uptimeMillis, change.position)
                } ?: return@awaitEachGesture
                val completed = horizontalDrag(drag.id) { change ->
                    dx += change.positionChange().x
                    tracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                }
                if (!completed) return@awaitEachGesture
                val direction = tabSwipeDirection(
                    dx = dx,
                    velocityX = tracker.calculateVelocity().x,
                    distance = distance,
                    flingDistance = flingDistance,
                    flingVelocity = flingVelocity,
                )
                if (direction != 0) onSwipe(direction)
            }
        }
    }

/**
 * Which way a finished horizontal drag moves the tabs: +1 next, -1 previous,
 * 0 none. A long drag ([distance]) counts on its own; a shorter one needs
 * [flingDistance] and a flick of at least [flingVelocity] the same way.
 */
internal fun tabSwipeDirection(
    dx: Float,
    velocityX: Float,
    distance: Float,
    flingDistance: Float,
    flingVelocity: Float,
): Int {
    val long = abs(dx) >= distance
    val flung = abs(dx) >= flingDistance && abs(velocityX) >= flingVelocity &&
        (velocityX < 0f) == (dx < 0f)
    if (!long && !flung) return 0
    return if (dx < 0f) 1 else -1
}

/** The tab [direction] steps away from [current] in [tabs], or null past either end. */
internal fun adjacentTab(tabs: List<String>, current: String?, direction: Int): String? {
    val index = tabs.indexOf(current)
    if (index < 0) return null
    return tabs.getOrNull(index + direction)
}

/** A drag this long changes tab whatever its speed. */
private val TabSwipeDistance = 96.dp

/** Shortest drag a flick can change tab with. */
private val TabSwipeFlingDistance = 40.dp

/** Speed (per second) that makes a short drag a flick. */
private val TabSwipeFlingVelocity = 600.dp
