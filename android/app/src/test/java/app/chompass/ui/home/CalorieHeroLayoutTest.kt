package app.chompass.ui.home

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.chompass.models.HomeCalorieDisplayMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Default hero gate (design v3 mockup `home()`): no `CALORIES` title; the
 * day-type chip and « N left » share a row above the arc; the goal line hangs
 * off the eaten number inside the bowl; the active-burn pill sits under the
 * arc, on the kcal axis.
 *
 * Heights: 4 + 32 chip row + 4 + 140 arc box (number at 52, 40dp goal line)
 * + 4 = 184dp; the burn pill adds 4 + 44.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-w411dp-h914dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalorieHeroLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val goalText = "of 2,000 kcal"
    private val remainingText = "766 left"
    private val eatenA11y = "Eaten 1,234 kcal"
    private val untrackedA11y = "Mark this day as not tracked."
    private val burnA11y = "Active burn 380"

    private fun setHero(
        width: Dp = 411.dp,
        fontScale: Float? = null,
        withDayTypeChip: Boolean = true,
        withUntrackedChip: Boolean = withDayTypeChip,
        withBurn: Boolean = false,
    ) {
        composeRule.setContent {
            MaterialTheme {
                val content: @Composable () -> Unit = {
                    Box(Modifier.width(width)) {
                        CalorieHero(
                            current = 1234,
                            baseGoal = 2000,
                            displayTarget = 2000,
                            activeCalories = 0,
                            displayMode = HomeCalorieDisplayMode.STATIC,
                            dayTypeLabel = if (withDayTypeChip) "Training day" else null,
                            onDayTypeClick = if (withDayTypeChip) ({}) else null,
                            untracked = false,
                            onUntrackedClick = if (withUntrackedChip) ({}) else null,
                            showActiveCalories = withBurn,
                            liveActiveBurn = if (withBurn) 380 else 0,
                            freezeProgress = true,
                            modifier = Modifier.testTag("hero"),
                        )
                    }
                }
                if (fontScale == null) {
                    content()
                } else {
                    DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                        content()
                    }
                }
            }
        }
    }

    private fun bounds(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    private fun density(): Density = composeRule.density

    private fun dp(value: Float): Float = with(density()) { value.dp.toPx() }

    private fun heroBounds(): Rect = bounds(composeRule.onNodeWithTag("hero"))

    private fun numberBounds(): Rect = bounds(composeRule.onNodeWithContentDescription(eatenA11y))

    private fun goalBounds(): Rect = bounds(composeRule.onNodeWithText(goalText))

    private fun burnBounds(): Rect = bounds(composeRule.onNodeWithContentDescription(burnA11y))

    private fun chipBounds(): Rect = bounds(composeRule.onNodeWithContentDescription(untrackedA11y))

    private fun remainingBounds(): Rect = bounds(composeRule.onNodeWithContentDescription(remainingText))

    /** [top] hangs off [above]'s bottom edge and shares its centre. */
    private fun assertStackedAndCentred(above: Rect, top: Rect, label: String, maxGap: Float = 12f) {
        assert(top.top >= above.bottom - 1f) {
            "$label does not sit under its caption: $top vs ${above.bottom}"
        }
        assert(top.top - above.bottom <= dp(maxGap)) {
            "$label drifted ${((top.top - above.bottom) / density().density).roundToInt()}dp below its caption"
        }
        assert(abs(top.center.x - above.center.x) <= 2f) {
            "$label is not centred: center=${top.center.x} vs ${above.center.x}"
        }
    }

    @Test
    fun goalSitsUnderTheNumber_andRemainingAboveTheArc() {
        setHero()

        composeRule.onNodeWithText("CALORIES").assertDoesNotExist()

        val hero = heroBounds()
        val number = numberBounds()
        val goal = goalBounds()
        val remaining = remainingBounds()

        assertStackedAndCentred(number, goal, "goal caption")
        assert(remaining.bottom <= number.top) {
            "remaining caption must sit on the row above the arc: $remaining vs $number"
        }
        assert(abs(remaining.right - (hero.right - dp(16f))) <= 1f) {
            "remaining caption must end 16dp from the hero's right edge: $remaining vs $hero"
        }

        assert(hero.height <= dp(188f)) {
            "hero is ${(hero.height / density().density).roundToInt()}dp; expected 184dp " +
                "(4 + 32 chip row + 4 + 140 arc + 4)"
        }
    }

    @Test
    fun withoutChips_remainingKeepsItsRow() {
        setHero(withDayTypeChip = false, withUntrackedChip = false)

        val hero = heroBounds()
        val remaining = remainingBounds()
        assert(remaining.bottom <= numberBounds().top) {
            "remaining caption must stay above the arc: $remaining"
        }
        assert(hero.height <= dp(188f)) {
            "chipless hero is ${(hero.height / density().density).roundToInt()}dp; expected at most 184dp"
        }
    }

    @Test
    fun chipSitsAboveTheArcOnTheLeft_andBurnUnderTheArc() {
        // A single chip so its own left edge is the row's left edge.
        setHero(withDayTypeChip = false, withUntrackedChip = true, withBurn = true)

        val hero = heroBounds()
        val number = numberBounds()
        val goal = goalBounds()
        val chip = chipBounds()
        val burn = burnBounds()

        assert(abs(chip.left - (hero.left + dp(16f))) <= 1f) {
            "chip must start 16dp in: chip.left=${chip.left} hero.left=${hero.left}"
        }
        assert(chip.bottom <= number.top) { "chip must sit on the row above the arc: $chip vs $number" }

        assert(burn.top >= goal.bottom) { "burn pill must sit under the goal line: $burn vs $goal" }
        assert(abs(burn.center.x - number.center.x) <= 2f) {
            "burn pill must sit on the kcal axis: ${burn.center.x} vs ${number.center.x}"
        }

        assert(hero.height <= dp(236f)) {
            "hero with a burn pill is ${(hero.height / density().density).roundToInt()}dp; expected 232dp"
        }
    }

    @Test
    fun fontScale130_narrowPhone_keepsEverythingInside() {
        setHero(width = 360.dp, fontScale = 1.3f, withBurn = true)

        val hero = heroBounds()
        val number = numberBounds()
        val goal = goalBounds()
        val remaining = remainingBounds()
        val chip = chipBounds()
        val burn = burnBounds()

        assertStackedAndCentred(number, goal, "goal caption", maxGap = 16f)

        listOf(
            "goal" to goal,
            "remaining" to remaining,
            "number" to number,
            "chip" to chip,
            "burn" to burn,
        ).forEach { (label, b) ->
            assert(b.width > 0f && b.height > 0f) { "$label collapsed: $b" }
            assert(b.left >= hero.left - 1f && b.right <= hero.right + 1f) {
                "$label escapes the hero horizontally: $b vs $hero"
            }
            assert(b.top >= hero.top - 1f && b.bottom <= hero.bottom + 1f) {
                "$label escapes the hero vertically: $b vs $hero"
            }
        }

        assert(chip.right < remaining.left) { "chip overlaps the remaining caption: $chip vs $remaining" }
    }
}
