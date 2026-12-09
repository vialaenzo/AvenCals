package app.chompass.export

import app.chompass.models.MealType
import app.chompass.models.Recipe
import app.chompass.models.RecipeIngredient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/**
 * AvenCals: a recipe must survive a sync / JSON backup round trip intact.
 * The wire used to drop the weight basis, unit, emoji, Mealie amount text,
 * servings and every micronutrient except fiber / sugar / sodium.
 */
class RecipeSyncRoundTripTest {

    private val oats = RecipeIngredient(
        name = "Oats",
        emoji = "🌾",
        baseCalories = 379,
        baseProtein = 13.2,
        baseCarbs = 67.7,
        baseFat = 6.5,
        quantityScale = 0.45,
        baseGrams = 100.0,
        baseFiber = 10.1,
        baseIron = 4.25,
        baseVitaminD = 0.05,
        baseMagnesium = 138.0,
    )

    private val milk = RecipeIngredient(
        name = "Milk",
        amountText = "120",
        unitText = "ml",
        baseCalories = 64,
        baseProtein = 3.4,
        baseCarbs = 4.8,
        baseFat = 3.6,
        quantityScale = 1.2,
        baseGrams = 100.0,
        unit = RecipeIngredient.UNIT_ML,
        gramsPerMl = 1.03,
        baseSugar = 4.8,
        baseSodium = 44.0,
        baseCalcium = 120.0,
    )

    private val recipe = Recipe(
        name = "Porridge",
        emoji = "🥣",
        mealType = MealType.BREAKFAST.id,
        ingredients = listOf(oats, milk),
        createdAt = Instant.parse("2026-12-09T08:00:00Z"),
        servingsPerRecipe = 2.0,
    )

    private fun roundTrip(r: Recipe): Recipe {
        val json = SyncDocument.buildJson(
            foodEntries = emptyList(),
            favorites = emptyList(),
            weights = emptyList(),
            bodyFats = emptyList(),
            measurements = emptyList(),
            water = emptyList(),
            recipes = listOf(r),
            zone = ZoneOffset.UTC,
        )
        val result = SyncDocument.parse(json, ZoneOffset.UTC)
        assertTrue("expected Success but was $result", result is SyncDocument.ParseResult.Success)
        val parsed = (result as SyncDocument.ParseResult.Success).parsed
        return parsed.recipes.single().entry!!
    }

    @Test
    fun recipeRoundTripsEveryField() {
        val back = roundTrip(recipe)
        assertEquals(recipe.id, back.id)
        assertEquals("🥣", back.emoji)
        assertEquals(2.0, back.servingsPerRecipe!!, 1e-9)

        val (o, m) = back.ingredients
        assertEquals(oats.id, o.id)
        assertEquals("🌾", o.emoji)
        assertEquals(100.0, o.baseGrams!!, 1e-9)
        assertEquals(RecipeIngredient.UNIT_GRAMS, o.unit)
        assertEquals(0.45, o.quantityScale, 1e-9)
        assertEquals(45.0, o.amount!!, 1e-9)
        assertEquals(4.25, o.baseIron!!, 1e-9)
        assertEquals(0.05, o.baseVitaminD!!, 1e-9)
        assertEquals(138.0, o.baseMagnesium!!, 1e-9)
        assertEquals(10.1, o.baseFiber!!, 1e-9)

        assertEquals(RecipeIngredient.UNIT_ML, m.unit)
        assertEquals(1.03, m.gramsPerMl!!, 1e-9)
        assertEquals("120", m.amountText)
        assertEquals("ml", m.unitText)
        assertEquals(120.0, m.baseCalcium!!, 1e-9)
        assertEquals(44.0, m.baseSodium!!, 1e-9)
        assertEquals(recipe.totalCalories, back.totalCalories)
    }

    @Test
    fun wireKeepsTheLegacyKeysAndUsesThePwaWeightKey() {
        val json = SyncDocument.buildJson(
            foodEntries = emptyList(),
            favorites = emptyList(),
            weights = emptyList(),
            bodyFats = emptyList(),
            measurements = emptyList(),
            water = emptyList(),
            recipes = listOf(recipe),
            zone = ZoneOffset.UTC,
        )
        val ing = Json.parseToJsonElement(json).jsonObject["recipes"]!!.jsonArray.single()
            .jsonObject["ingredients"]!!.jsonArray[0].jsonObject
        // Same key the PWA already writes for the weight basis.
        assertEquals("100.0", ing["base_quantity_g"]!!.jsonPrimitive.content)
        // Pre-AvenCals readers still find their three micros.
        assertEquals("10.1", ing["base_fiber_g"]!!.jsonPrimitive.content)
        assertEquals("4.25", ing["base_iron_mg"]!!.jsonPrimitive.content)
    }

    @Test
    fun olderWireWithoutNewKeysStillParses() {
        val legacy = recipe.copy(
            emoji = null,
            servingsPerRecipe = null,
            ingredients = listOf(
                oats.copy(emoji = null, baseGrams = null, baseIron = null, baseVitaminD = null, baseMagnesium = null),
            ),
        )
        val back = roundTrip(legacy)
        val o = back.ingredients.single()
        assertEquals(null, o.baseGrams)
        assertEquals(RecipeIngredient.UNIT_GRAMS, o.unit)
        assertEquals(0.45, o.quantityScale, 1e-9)
        assertEquals(legacy.totalCalories, back.totalCalories)
    }
}
