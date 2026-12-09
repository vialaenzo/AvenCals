package app.chompass.ui.home

import app.chompass.models.ConstituentMicros
import app.chompass.models.FoodConstituent
import app.chompass.models.MicronutrientValues
import app.chompass.models.Recipe
import app.chompass.models.RecipeIngredient
import app.chompass.models.ServingUnitOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * AvenCals: a logged recipe stays editable per ingredient in the diary. Each
 * ingredient becomes a constituent with its real grams and every micro, so
 * the edit sheet's amount edit rescales the meal (macros and micros) without
 * any AI call.
 */
class RecipeDiaryGramsTest {

    private val logDate = Instant.parse("2026-12-09T08:00:00Z")

    private val oats = RecipeIngredient(
        name = "Oats",
        baseCalories = 379,
        baseProtein = 13.2,
        baseCarbs = 67.7,
        baseFat = 6.5,
        baseFiber = 10.1,
        baseIron = 4.0,
        baseGrams = 100.0,
    ).withAmount(45.0)

    private val milk = RecipeIngredient(
        name = "Milk",
        baseCalories = 64,
        baseProtein = 3.4,
        baseCarbs = 4.8,
        baseFat = 3.6,
        baseFiber = 0.0,
        baseIron = 0.0,
        baseCalcium = 120.0,
        baseGrams = 100.0,
        unit = RecipeIngredient.UNIT_ML,
        gramsPerMl = 1.03,
    ).withAmount(120.0)

    private val recipe = Recipe(name = "Porridge", ingredients = listOf(oats, milk))

    @Test
    fun loggedRecipeRowsCarryRealGramsUnitAndMicros() {
        val entry = recipe.toNamedMealEntry(logDate)
        val (o, m) = entry.constituents
        assertEquals(45.0, o.servingSizeGrams, 1e-9)
        assertTrue(o.servingUnitOptions.isEmpty())
        assertEquals(4.545, o.fiber!!, 1e-9)
        assertEquals(1.8, o.iron!!, 1e-9)

        assertEquals(123.6, m.servingSizeGrams, 1e-9) // 120 ml * 1.03
        assertEquals("ml", m.selectedServingUnit)
        assertEquals(120.0, m.selectedServingQuantity!!, 1e-9)
        assertEquals(1.03, m.servingUnitOptions.single().gramsPerUnit, 1e-9)

        assertEquals(recipe.totalCalories, entry.calories)
        assertEquals(168.6, entry.servingSizeGrams!!, 1e-9)
        assertEquals(4.545, entry.fiber!!, 1e-9)
        assertEquals(1.8, entry.iron!!, 1e-9)
        assertEquals(148.32, entry.calcium!!, 1e-9) // only milk carries calcium
    }

    @Test
    fun editingAnIngredientAmountRescalesTheMealWithoutAi() {
        val entry = recipe.toNamedMealEntry(logDate)
        val rows = entry.constituents
        // The user changes oats from 45 g to 90 g in the diary edit sheet.
        val edited = listOf(
            applyConstituentQuantity(rows[0], 90.0, ServingUnitOption.grams),
            rows[1],
        )
        val commit = commitConstituentDisplayEdit(edited, scale = 1.0)
        val agg = commit.baseAggregate!!
        assertEquals(342 + milkKcal(entry), agg.calories) // 171 kcal row x 2
        assertEquals(213.6, commit.baseSum, 1e-9)

        val micros = ConstituentMicros.recomputeCovered(MicronutrientValues.from(entry), commit.bases)
        assertEquals(9.1, micros.fiber!!, 1e-9) // oats 9.1 (1-dp rows) + milk 0
        assertEquals(entry.calcium!!, micros.calcium!!, 1e-9) // oats lacks calcium: kept
    }

    @Test
    fun ingredientWithoutWeightEditsAsPortions() {
        val legacy = RecipeIngredient(
            name = "Sauce",
            baseCalories = 120,
            baseProtein = 2.0,
            baseCarbs = 8.0,
            baseFat = 9.0,
            quantityScale = 1.5,
        )
        val row = legacy.toConstituent()
        assertEquals(150.0, row.servingSizeGrams, 1e-9)
        assertEquals("serving", row.selectedServingUnit)
        assertEquals(1.5, row.selectedServingQuantity!!, 1e-9)
        assertEquals(180, row.calories)
    }

    @Test
    fun importedNutritionOverrideKeepsZeroGramRows() {
        val imported = recipe.copy(nutritionCalories = 600, nutritionProtein = 40.0)
        val entry = imported.toNamedMealEntry(logDate)
        assertEquals(600, entry.calories)
        assertTrue(entry.constituents.all { it.servingSizeGrams == 0.0 })
        assertNull(entry.servingSizeGrams)
    }

    @Test
    fun sumPresentIgnoresMissingRowsAndRecomputeCoveredOnlyTouchesCompleteFields() {
        val a = FoodConstituent(name = "a", calories = 0, protein = 0.0, carbs = 0.0, fat = 0.0, servingSizeGrams = 10.0, sugar = 1.0, zinc = 2.0)
        val b = FoodConstituent(name = "b", calories = 0, protein = 0.0, carbs = 0.0, fat = 0.0, servingSizeGrams = 10.0, sugar = 3.0)
        val sum = ConstituentMicros.sumPresent(listOf(a, b))
        assertEquals(4.0, sum.sugar!!, 1e-9)
        assertEquals(2.0, sum.zinc!!, 1e-9)
        assertNull(sum.iron)

        val current = MicronutrientValues(sugar = 99.0, zinc = 99.0)
        val out = ConstituentMicros.recomputeCovered(current, listOf(a, b))
        assertEquals(4.0, out.sugar!!, 1e-9)
        assertEquals(99.0, out.zinc!!, 1e-9)
    }

    private fun milkKcal(entry: app.chompass.models.FoodEntry): Int = entry.constituents[1].calories
}
