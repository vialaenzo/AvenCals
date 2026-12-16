package app.chompass.ui.home

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * AvenCals: the whole-meal amount is typed in the collapsed row too. A plain number goes out as
 * typed; a relative one (« +50 ») only once, on Done, so the host adds 50 and not 5 then 50.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-w411dp-h914dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InlineQuantityRelativeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun relativeAmountIsSentOnceOnDone() {
        val sent = mutableListOf<String>()
        composeRule.setContent {
            MaterialTheme {
                InlineQuantityField(
                    quantityText = "150",
                    onQuantityChange = { sent += it },
                    contentDescription = "Quantity",
                )
            }
        }
        val field = composeRule.onNodeWithContentDescription("Quantity")
        field.performClick()
        field.performTextReplacement("180")
        assertEquals(listOf("180"), sent)

        sent.clear()
        field.performTextReplacement("+5")
        field.performTextReplacement("+50")
        assertTrue(sent.isEmpty())
        field.performImeAction()
        composeRule.waitForIdle()
        assertEquals(listOf("+50"), sent)
    }

    @Test
    fun relativeAmountsAreRecognised() {
        assertTrue(isRelativeAmount("+50"))
        assertTrue(isRelativeAmount(" -20"))
        assertFalse(isRelativeAmount("50"))
    }
}
