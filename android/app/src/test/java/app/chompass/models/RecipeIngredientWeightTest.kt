package app.chompass.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AvenCals: recipe ingredients are edited by weight. The base* values describe
 * [RecipeIngredient.baseGrams]; typing an amount rewrites quantityScale so the
 * existing totals math stays the single source of truth.
 */
class RecipeIngredientWeightTest {

    /** Oats as a per-100 g database row. */
    private val oats = RecipeIngredient(
        name = "Oats",
        baseCalories = 379,
        baseProtein = 13.2,
        baseCarbs = 67.7,
        baseFat = 6.5,
        baseFiber = 10.1,
        baseGrams = 100.0,
    )

    @Test
    fun typingGramsScalesFromTheWeightBasis() {
        val half = oats.withAmount(45.0)
        assertEquals(0.45, half.quantityScale, 1e-9)
        assertEquals(45.0, half.grams!!, 1e-9)
        assertEquals(45.0, half.amount!!, 1e-9)
        assertEquals(171, half.calories) // 379 * 0.45 = 170.55
        assertEquals(5.94, half.protein, 1e-9)
        assertEquals(4.545, half.fiber!!, 1e-9)
    }

    @Test
    fun recipeTotalsSumWeightedIngredients() {
        val milk = RecipeIngredient(
            name = "Milk",
            baseCalories = 64,
            baseProtein = 3.4,
            baseCarbs = 4.8,
            baseFat = 3.6,
            baseGrams = 100.0,
            unit = RecipeIngredient.UNIT_ML,
        ).withAmount(120.0)
        val recipe = Recipe(name = "Porridge", ingredients = listOf(oats.withAmount(45.0), milk))
        // 170.55 + 76.8, each ingredient rounded on its own: 171 + 77.
        assertEquals(248, recipe.totalCalories)
        assertEquals(5.94 + 4.08, recipe.totalProtein, 1e-9)
    }

    @Test
    fun mlUsesOneGramPerMlByDefault() {
        val milk = RecipeIngredient(
            name = "Milk",
            baseCalories = 64,
            baseProtein = 3.4,
            baseCarbs = 4.8,
            baseFat = 3.6,
            baseGrams = 100.0,
            unit = RecipeIngredient.UNIT_ML,
        ).withAmount(120.0)
        assertEquals(1.2, milk.quantityScale, 1e-9)
        assertEquals(120.0, milk.amount!!, 1e-9)
        assertEquals(120.0, milk.grams!!, 1e-9)
    }

    @Test
    fun mlUsesProductDensityWhenKnown() {
        val oil = RecipeIngredient(
            name = "Olive oil",
            baseCalories = 884,
            baseProtein = 0.0,
            baseCarbs = 0.0,
            baseFat = 100.0,
            baseGrams = 100.0,
            unit = RecipeIngredient.UNIT_ML,
            gramsPerMl = 0.91,
        ).withAmount(10.0)
        assertEquals(9.1, oil.grams!!, 1e-9)
        assertEquals(10.0, oil.amount!!, 1e-9)
        assertEquals(80, oil.calories) // 884 * 0.091 = 80.44
    }

    @Test
    fun switchingUnitKeepsTheWeightAndNutrition() {
        val oil = RecipeIngredient(
            name = "Olive oil",
            baseCalories = 884,
            baseProtein = 0.0,
            baseCarbs = 0.0,
            baseFat = 100.0,
            baseGrams = 100.0,
            gramsPerMl = 0.91,
        ).withAmount(9.1)
        val asMl = oil.withUnit(RecipeIngredient.UNIT_ML)
        assertEquals(oil.quantityScale, asMl.quantityScale, 1e-12)
        assertEquals(10.0, asMl.amount!!, 1e-9)
        assertEquals(oil.calories, asMl.calories)
    }

    @Test
    fun invalidAmountsAreIgnored() {
        assertSame(oats, oats.withAmount(0.0))
        assertSame(oats, oats.withAmount(-5.0))
        assertSame(oats, oats.withAmount(Double.NaN))
    }

    @Test
    fun unknownWeightKeepsTheLegacyMultiplier() {
        val legacy = oats.copy(baseGrams = null, quantityScale = 1.5)
        assertFalse(legacy.hasWeight)
        assertNull(legacy.grams)
        assertNull(legacy.amount)
        assertSame(legacy, legacy.withAmount(45.0))
        assertEquals(569, legacy.calories) // 379 * 1.5 = 568.5
    }

    @Test
    fun fromFoodEntryTakesServingWeightUnitAndDensity() {
        val entry = FoodEntry(
            name = "Semi-skimmed milk",
            calories = 92,
            protein = 6.8,
            carbs = 9.6,
            fat = 3.2,
            source = FoodSource.SEARCH,
            sodium = 88.0,
            servingSizeGrams = 200.0,
            servingUnitOptions = listOf(ServingUnitOption(unit = "ml", gramsPerUnit = 1.03)),
            selectedServingUnit = "ml",
        )
        val ingredient = RecipeIngredient.fromFoodEntry(entry)
        assertTrue(ingredient.hasWeight)
        assertEquals(200.0, ingredient.baseGrams!!, 1e-9)
        assertEquals(RecipeIngredient.UNIT_ML, ingredient.unit)
        assertEquals(1.03, ingredient.gramsPerMl!!, 1e-9)
        assertEquals(88.0, ingredient.baseSodium!!, 1e-9)
        assertEquals(1.0, ingredient.quantityScale, 1e-9)
    }

    @Test
    fun fromFoodEntryWithoutServingWeightHasNoWeight() {
        val entry = FoodEntry(
            name = "Homemade sauce",
            calories = 120,
            protein = 2.0,
            carbs = 8.0,
            fat = 9.0,
            source = FoodSource.MANUAL,
        )
        val ingredient = RecipeIngredient.fromFoodEntry(entry)
        assertFalse(ingredient.hasWeight)
        assertEquals(RecipeIngredient.UNIT_GRAMS, ingredient.unit)
    }
}
