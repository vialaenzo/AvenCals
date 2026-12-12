package app.chompass.ui.home

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.chompass.models.FoodEntry
import app.chompass.models.FoodSource
import app.chompass.models.NutrientSourceKind
import app.chompass.services.grounding.DatabaseSearchResult
import app.chompass.services.grounding.FoodSuggestion
import app.chompass.services.grounding.SuggestionKind
import app.chompass.ui.theme.AppThemeColor
import app.chompass.ui.theme.ChompassTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Design v3: a suggestion row of Add Food follows the mockup. Tapping the
 * row opens the review sheet (it used to log the food straight away, with
 * long-press to review); the ⊕ adds it at once. A database hit still needs
 * its portion confirmed, so its ⊕ reviews too.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-w411dp-h941dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AddFoodSuggestionGestureTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val saved = FoodSuggestion.SavedFood(
        template = FoodEntry(
            name = "Greek yogurt",
            calories = 120,
            protein = 10.0,
            carbs = 4.0,
            fat = 5.0,
            source = FoodSource.MANUAL,
        ),
        kind = SuggestionKind.RECENT,
        logCount = 3,
        daysSince = 1,
        score = 0.0,
    )

    private val databaseHit = FoodSuggestion.DatabaseHit(
        result = DatabaseSearchResult(
            sourceKind = NutrientSourceKind.USDA,
            sourceId = "1",
            name = "Quark",
            servingGrams = 100.0,
            caloriesPerServing = 70.0,
            proteinPerServing = 12.0,
            carbsPerServing = 4.0,
            fatPerServing = 0.2,
        ),
        score = 0.0,
    )

    private val reviewed = mutableListOf<String>()
    private val quickAdded = mutableListOf<String>()

    @OptIn(ExperimentalMaterial3Api::class)
    private fun setList(suggestions: List<FoodSuggestion>) {
        composeRule.setContent {
            ChompassTheme(darkTheme = true, themeColor = AppThemeColor.TEAL) {
                Box(Modifier.size(411.dp, 600.dp)) {
                    AddFoodSuggestionList(
                        suggestions = suggestions,
                        networkPending = false,
                        searching = false,
                        listIdentity = "test",
                        onReview = { reviewed += it.name },
                        onQuickAdd = { quickAdded += it.name },
                    )
                }
            }
        }
    }

    @Test
    fun tappingTheRowReviewsInsteadOfLogging() {
        setList(listOf(saved))
        composeRule.onNodeWithText("Greek yogurt").performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("Greek yogurt"), reviewed)
            assertEquals(emptyList<String>(), quickAdded)
        }
    }

    @Test
    fun thePlusAddsASavedFoodAtOnce() {
        setList(listOf(saved))
        composeRule.onNodeWithContentDescription("Add Greek yogurt").performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("Greek yogurt"), quickAdded)
            assertEquals(emptyList<String>(), reviewed)
        }
    }

    @Test
    fun thePlusOfADatabaseHitStillReviews() {
        setList(listOf(databaseHit))
        composeRule.onNodeWithContentDescription("Add Quark").performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("Quark"), reviewed)
            assertEquals(emptyList<String>(), quickAdded)
        }
    }
}
