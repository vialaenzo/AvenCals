package app.chompass.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/** AvenCals: old diary entries logged from a recipe get their recipeId back. */
class RecipeEntryBackfillTest {

    private val oats = FoodConstituent(name = "Oats", calories = 170, protein = 6.0, carbs = 30.0, fat = 3.0, servingSizeGrams = 45.0)

    private fun entry(name: String, constituents: List<FoodConstituent> = listOf(oats), recipeId: UUID? = null) =
        FoodEntry(
            name = name, calories = 170, protein = 6.0, carbs = 30.0, fat = 3.0,
            source = FoodSource.MANUAL, constituents = constituents, recipeId = recipeId,
        )

    private val porridge = Recipe(name = "Porridge")

    @Test
    fun linksAnOldEntryByRecipeNameIgnoringCaseAndSpaces() {
        val old = entry("  porridge ")
        val linked = RecipeEntryBackfill.linked(listOf(old), listOf(porridge))
        assertEquals(1, linked.size)
        assertEquals(old.id, linked.single().id)
        assertEquals(porridge.id, linked.single().recipeId)
    }

    @Test
    fun leavesAloneEntriesThatAreLinkedPlainOrUnmatched() {
        val other = UUID.randomUUID()
        val entries = listOf(
            entry("Porridge", recipeId = other),            // already linked
            entry("Porridge", constituents = emptyList()),  // plain food, no ingredients
            entry("Pancakes"),                              // no such recipe
        )
        assertTrue(RecipeEntryBackfill.linked(entries, listOf(porridge)).isEmpty())
    }

    @Test
    fun ambiguousRecipeNameIsSkipped() {
        val twins = listOf(Recipe(name = "Porridge"), Recipe(name = "porridge"))
        assertTrue(RecipeEntryBackfill.linked(listOf(entry("Porridge")), twins).isEmpty())
    }
}
