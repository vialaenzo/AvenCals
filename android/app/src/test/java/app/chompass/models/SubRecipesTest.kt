package app.chompass.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubRecipesTest {

    private fun ing(name: String, kcalPer100: Int, grams: Double) = RecipeIngredient(
        name = name,
        baseCalories = kcalPer100,
        baseProtein = 10.0,
        baseCarbs = 50.0,
        baseFat = 5.0,
        baseGrams = 100.0,
    ).withAmount(grams)

    // Crêpe batter: 250 g flour (364 kcal/100 g) + 500 g milk (64 kcal/100 g)
    private val batter = Recipe(
        name = "Pâte à crêpes",
        emoji = "🥞",
        ingredients = listOf(ing("Farine", 364, 250.0), ing("Lait", 64, 500.0)),
    )

    @Test
    fun snapshotCarriesTotalRawWeightAndNutritionAndLink() {
        val snapshot = SubRecipes.asIngredient(batter)
        assertEquals(batter.id, snapshot.subRecipeId)
        assertEquals("Pâte à crêpes", snapshot.name)
        assertEquals("🥞", snapshot.emoji)
        assertEquals(750.0, snapshot.grams!!, 1e-9)
        assertEquals(batter.totalCalories, snapshot.calories)
        // 150 g of the batter = a fifth of it.
        val portion = snapshot.withAmount(150.0)
        assertEquals((batter.totalCalories / 5.0), portion.calories.toDouble(), 1.0)
    }

    @Test
    fun snapshotWithoutKnownWeightFallsBackToPortions() {
        val legacy = batter.copy(
            ingredients = batter.ingredients + RecipeIngredient(name = "Sel", baseCalories = 0, baseProtein = 0.0, baseCarbs = 0.0, baseFat = 0.0),
        )
        val snapshot = SubRecipes.asIngredient(legacy)
        assertNull(snapshot.baseGrams)
        assertEquals(1.0, snapshot.quantityScale, 0.0)
    }

    @Test
    fun savingSubRecipeRefreshesParentsAndKeepsTheirGrams() {
        val crepes = Recipe(
            name = "Crêpes jambon",
            ingredients = listOf(
                SubRecipes.asIngredient(batter).withAmount(150.0),
                ing("Jambon", 115, 50.0),
            ),
        )
        val brunch = Recipe(name = "Brunch", ingredients = listOf(SubRecipes.asIngredient(crepes)))
        val unrelated = Recipe(name = "Salade", ingredients = listOf(ing("Laitue", 15, 100.0)))

        // Batter gets 100 g more flour.
        val newBatter = batter.copy(ingredients = listOf(ing("Farine", 364, 350.0), ing("Lait", 64, 500.0)))
        val (list, changed) = SubRecipes.refreshParents(listOf(batter, crepes, brunch, unrelated), newBatter)

        assertEquals(listOf(batter.id, crepes.id, brunch.id, unrelated.id), list.map { it.id })
        assertEquals(setOf(crepes.id, brunch.id), changed)
        assertEquals(unrelated, list[3])

        val newCrepes = list[1]
        val batterRow = newCrepes.ingredients[0]
        assertEquals(crepes.ingredients[0].id, batterRow.id)
        assertEquals(150.0, batterRow.grams!!, 1e-9)
        assertEquals(850.0, batterRow.baseGrams!!, 1e-9)
        assertEquals((newBatter.totalCalories * 150.0 / 850.0), batterRow.calories.toDouble(), 1.0)

        // The change propagates one more level up.
        val brunchRow = list[2].ingredients[0]
        assertEquals(newCrepes.totalCalories, brunchRow.calories)
    }

    @Test
    fun candidatesExcludeSelfEmptyAndRecipesThatWouldCreateACycle() {
        val crepes = Recipe(name = "Crêpes", ingredients = listOf(SubRecipes.asIngredient(batter)))
        val brunch = Recipe(name = "Brunch", ingredients = listOf(SubRecipes.asIngredient(crepes)))
        val empty = Recipe(name = "Vide")
        val all = listOf(batter, crepes, brunch, empty)

        val forBatter = SubRecipes.candidates(batter, all).map { it.name }
        assertEquals(emptyList<String>(), forBatter) // crêpes & brunch use the batter

        val forBrunch = SubRecipes.candidates(brunch, all).map { it.name }
        assertEquals(listOf("Pâte à crêpes", "Crêpes"), forBrunch)

        assertTrue(SubRecipes.uses(brunch, batter.id, all.associateBy { it.id }))
        assertFalse(SubRecipes.uses(batter, brunch.id, all.associateBy { it.id }))
    }

    @Test
    fun cyclicStoredDataDoesNotLoop() {
        val a0 = Recipe(name = "A", ingredients = listOf(ing("x", 100, 100.0)))
        val b = Recipe(name = "B", ingredients = listOf(SubRecipes.asIngredient(a0)))
        val a = a0.copy(ingredients = a0.ingredients + SubRecipes.asIngredient(b))
        val (list, _) = SubRecipes.refreshParents(listOf(a, b), a)
        assertEquals(2, list.size)
    }
}
