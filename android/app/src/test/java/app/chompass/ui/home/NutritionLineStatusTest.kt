package app.chompass.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** R23 line of the Nutrition details rows: same rule as the web's macroLineStatus. */
class NutritionLineStatusTest {
    @Test
    fun noGoal_noLine() {
        assertNull(nutritionLineStatus(40.0, 0.0))
        assertNull(nutritionLineStatus(40.0, -5.0))
        assertNull(nutritionLineStatus(Double.NaN, 50.0))
    }

    @Test
    fun underGoal_isLeft() {
        assertEquals(NutritionLineStatus(NutritionLineKind.LEFT, 12), nutritionLineStatus(138.0, 150.0))
    }

    @Test
    fun overGoal_isOver() {
        assertEquals(NutritionLineStatus(NutritionLineKind.OVER, 8), nutritionLineStatus(58.0, 50.0))
    }

    @Test
    fun sameWholeUnit_isMet() {
        assertEquals(NutritionLineStatus(NutritionLineKind.MET, 0), nutritionLineStatus(149.6, 150.0))
    }

    @Test
    fun floor_metFromGoalUp() {
        assertEquals(NutritionLineStatus(NutritionLineKind.FLOOR, 0), nutritionLineStatus(70.0, 60.0, isFloor = true))
        assertEquals(NutritionLineStatus(NutritionLineKind.FLOOR, 0), nutritionLineStatus(60.0, 60.0, isFloor = true))
        assertEquals(NutritionLineStatus(NutritionLineKind.LEFT, 15), nutritionLineStatus(45.0, 60.0, isFloor = true))
    }
}
