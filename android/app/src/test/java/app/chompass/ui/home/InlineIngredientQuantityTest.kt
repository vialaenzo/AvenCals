package app.chompass.ui.home

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.chompass.models.FoodConstituent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * AvenCals: an ingredient's grams are typed straight into its collapsed row, no wheel to spin,
 * and the ingredient's macros follow the typed amount.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-w411dp-h914dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InlineIngredientQuantityTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun typedGramsUpdateTheIngredient() {
        var rows by mutableStateOf(
            listOf(
                FoodConstituent(
                    name = "Brown rice",
                    calories = 300,
                    protein = 6.0,
                    carbs = 60.0,
                    fat = 3.0,
                    servingSizeGrams = 150.0,
                ),
            ),
        )
        composeRule.setContent {
            MaterialTheme {
                ConstituentsSection(
                    rows = rows,
                    expanded = true,
                    onExpandedChange = {},
                    onRowsChange = { rows = it },
                    modifier = Modifier.width(371.dp),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Quantity").performTextReplacement("300")
        composeRule.waitForIdle()

        val rice = rows.single()
        assertEquals(300.0, rice.servingSizeGrams, 0.01)
        assertEquals(600, rice.calories)
        assertEquals(120.0, rice.carbs, 0.01)

        // An unparsable draft keeps the last good amount.
        composeRule.onNodeWithContentDescription("Quantity").performTextReplacement("")
        composeRule.waitForIdle()
        assertEquals(300.0, rows.single().servingSizeGrams, 0.01)
    }
}
