package app.chompass.services

import app.chompass.data.MealReminderDefaults
import app.chompass.models.FoodEntry
import app.chompass.models.FoodSource
import app.chompass.models.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Meal reminders post only while their meal is still empty. */
class MealReminderGateTest {
    private fun entry(meal: MealType, planned: Boolean = false) = FoodEntry(
        name = "Test",
        calories = 100,
        protein = 1.0,
        carbs = 1.0,
        fat = 1.0,
        source = FoodSource.BARCODE,
        mealType = meal.id,
        planned = planned,
    )

    @Test
    fun emptyDay_posts() {
        assertTrue(shouldNotifyMeal(emptyList(), MealType.LUNCH))
    }

    @Test
    fun foodInAnotherMeal_stillPosts() {
        assertTrue(shouldNotifyMeal(listOf(entry(MealType.BREAKFAST)), MealType.LUNCH))
    }

    @Test
    fun foodInThatMeal_staysQuiet() {
        assertFalse(shouldNotifyMeal(listOf(entry(MealType.LUNCH)), MealType.LUNCH))
    }

    @Test
    fun onlyPlannedFood_stillPosts() {
        assertTrue(shouldNotifyMeal(listOf(entry(MealType.DINNER, planned = true)), MealType.DINNER))
    }

    @Test
    fun untrackedDay_staysQuiet() {
        assertFalse(shouldNotifyMeal(emptyList(), MealType.SNACK, todayUntracked = true))
    }

    @Test
    fun defaults_are10_13_17_21() {
        assertEquals(
            listOf(10 * 60, 13 * 60, 17 * 60, 21 * 60),
            MealReminderDefaults.MEALS.map { MealReminderDefaults.minutes(it) },
        )
        assertEquals(
            listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.SNACK, MealType.DINNER),
            MealReminderDefaults.MEALS,
        )
    }
}
