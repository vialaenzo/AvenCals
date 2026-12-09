package app.chompass.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class RecipeDuplicateTest {

    private val original = Recipe(
        name = "Porridge",
        emoji = "🥣",
        mealType = MealType.BREAKFAST.id,
        source = "mealie:porridge",
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        ingredients = listOf(
            RecipeIngredient(name = "Oats", baseCalories = 379, baseProtein = 13.2, baseCarbs = 67.7, baseFat = 6.5, baseGrams = 100.0)
                .withAmount(45.0),
            RecipeIngredient(name = "Milk", baseCalories = 64, baseProtein = 3.4, baseCarbs = 4.8, baseFat = 3.6, baseGrams = 100.0, unit = "ml")
                .withAmount(120.0),
        ),
    )

    @Test
    fun copyGetsNewIdsAndNameButSameIngredientsAndAmounts() {
        val now = Instant.parse("2026-12-09T10:00:00Z")
        val copy = original.duplicated("Porridge (copie)", now)
        assertNotEquals(original.id, copy.id)
        assertEquals("Porridge (copie)", copy.name)
        assertEquals(now, copy.createdAt)
        assertNull(copy.source)
        assertEquals(original.emoji, copy.emoji)
        assertEquals(original.mealType, copy.mealType)
        assertEquals(original.ingredients.size, copy.ingredients.size)
        original.ingredients.zip(copy.ingredients).forEach { (a, b) ->
            assertNotEquals(a.id, b.id)
            assertEquals(a.copy(id = b.id), b)
        }
        assertEquals(original.totalCalories, copy.totalCalories)
    }
}
