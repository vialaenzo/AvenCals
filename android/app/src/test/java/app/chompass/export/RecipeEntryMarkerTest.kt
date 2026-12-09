package app.chompass.export

import app.chompass.models.FoodEntry
import app.chompass.models.FoodSource
import app.chompass.models.Recipe
import app.chompass.models.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/** AvenCals: a diary entry logged from a recipe remembers it (recipeId), through relog and sync. */
class RecipeEntryMarkerTest {

    private val recipe = Recipe(
        name = "Porridge",
        ingredients = listOf(
            RecipeIngredient(name = "Oats", baseCalories = 379, baseProtein = 13.2, baseCarbs = 67.7, baseFat = 6.5, baseGrams = 100.0)
                .withAmount(45.0),
        ),
    )
    private val logDate = Instant.parse("2026-12-09T08:00:00Z")

    @Test
    fun loggedRecipeEntryCarriesTheRecipeId() {
        val entry = recipe.toNamedMealEntry(logDate)
        assertEquals(recipe.id, entry.recipeId)
        assertNull(entry.recipeLogId)
        // Imported nutrition override (legacy path) is marked too.
        assertEquals(recipe.id, recipe.copy(nutritionCalories = 500).toNamedMealEntry(logDate).recipeId)
    }

    @Test
    fun relogKeepsTheMarkerAndPlainFoodsHaveNone() {
        val entry = recipe.toNamedMealEntry(logDate)
        assertEquals(recipe.id, entry.duplicatedForLogging(logDate.plusSeconds(86_400)).recipeId)
        val plain = FoodEntry(name = "Apple", calories = 52, protein = 0.3, carbs = 14.0, fat = 0.2, source = FoodSource.MANUAL)
        assertNull(plain.recipeId)
    }

    @Test
    fun recipeIdSurvivesSync() {
        val entry = recipe.toNamedMealEntry(logDate)
        val json = SyncDocument.buildJson(
            foodEntries = listOf(entry),
            favorites = emptyList(),
            weights = emptyList(),
            bodyFats = emptyList(),
            measurements = emptyList(),
            water = emptyList(),
            recipes = emptyList(),
            zone = ZoneOffset.UTC,
        )
        assertTrue(json.contains("\"recipe_id\""))
        val result = SyncDocument.parse(json, ZoneOffset.UTC)
        assertTrue("expected Success but was $result", result is SyncDocument.ParseResult.Success)
        val parsed = (result as SyncDocument.ParseResult.Success).parsed
        assertEquals(recipe.id, parsed.foodEntries.single().entry!!.recipeId)
    }
}
