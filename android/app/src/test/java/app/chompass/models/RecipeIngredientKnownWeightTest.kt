package app.chompass.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** AvenCals: "Set weight" turns a weightless recipe ingredient into a weighted one. */
class RecipeIngredientKnownWeightTest {

    private val plate = RecipeIngredient(
        name = "Assiette de pâtes",
        baseCalories = 600,
        baseProtein = 20.0,
        baseCarbs = 100.0,
        baseFat = 10.0,
        quantityScale = 0.5,
    )

    @Test
    fun weighingTheCurrentAmountKeepsNutritionAndEnablesGrams() {
        assertFalse(plate.hasWeight)
        val weighed = plate.withKnownWeight(175.0)

        assertTrue(weighed.hasWeight)
        assertEquals(350.0, weighed.baseGrams!!, 1e-9)
        assertEquals(175.0, weighed.grams!!, 1e-9)
        assertEquals(RecipeIngredient.UNIT_GRAMS, weighed.unit)
        assertEquals(plate.calories, weighed.calories)
        assertEquals(plate.protein, weighed.protein, 1e-9)

        // From now on the amount edits by grams.
        assertEquals(600, weighed.withAmount(350.0).calories)
    }

    @Test
    fun nonPositiveWeightIsIgnored() {
        assertSame(plate, plate.withKnownWeight(0.0))
        assertSame(plate, plate.withKnownWeight(-5.0))
        assertSame(plate, plate.withKnownWeight(Double.NaN))
    }
}
