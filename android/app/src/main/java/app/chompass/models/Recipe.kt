package app.chompass.models

import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToInt

/**
 * One ingredient in a [Recipe]. Nutrition is stored "at 1x" (base*) plus a
 * user-editable [quantityScale] multiplier, so scaling one ingredient never
 * loses the original values it was added with.
 *
 * AvenCals: when [baseGrams] is known (database pick, favorite or manual
 * entry with a serving weight), the user edits the ingredient by weight —
 * "45 g" or "120 ml" — and [quantityScale] becomes `grams / baseGrams`.
 * [quantityScale] stays the single source of truth for every total, so older
 * recipes (no [baseGrams]) and other clients keep computing the same values.
 */
@Serializable
data class RecipeIngredient(
    @Serializable(with = UuidSerializer::class)
    val id: UUID = UUID.randomUUID(),
    val name: String,
    val emoji: String? = null,
    /** Culinary amount from the source import (e.g. "50"), display-only. */
    val amountText: String? = null,
    /** Culinary unit from the source import (e.g. "g"), display-only. */
    val unitText: String? = null,
    val baseCalories: Int,
    val baseProtein: Double,
    val baseCarbs: Double,
    val baseFat: Double,
    val quantityScale: Double = 1.0,
    /**
     * Weight in grams that the base* values describe (e.g. 100 for a
     * per-100 g database row). Null = unknown (legacy rows, Mealie imports):
     * the builder then falls back to the ×0.25 multiplier stepper.
     */
    val baseGrams: Double? = null,
    /** Unit the amount is shown and typed in: [UNIT_GRAMS] or [UNIT_ML]. */
    val unit: String = UNIT_GRAMS,
    /**
     * Product density for ml amounts (grams per ml) when the source gives one
     * (Open Food Facts serving units); null = 1 ml counts as 1 g.
     */
    val gramsPerMl: Double? = null,
    /**
     * AvenCals: set when this ingredient is a snapshot of another recipe
     * (sub-recipe). The snapshot is refreshed when that recipe is saved; see
     * [SubRecipes].
     */
    @Serializable(with = UuidSerializer::class)
    val subRecipeId: UUID? = null,
    val baseSugar: Double? = null,
    val baseAddedSugar: Double? = null,
    val baseFiber: Double? = null,
    val baseSaturatedFat: Double? = null,
    val baseMonounsaturatedFat: Double? = null,
    val basePolyunsaturatedFat: Double? = null,
    val baseCholesterol: Double? = null,
    val baseSodium: Double? = null,
    val basePotassium: Double? = null,
    val baseTransFat: Double? = null,
    val baseCalcium: Double? = null,
    val baseIron: Double? = null,
    val baseMagnesium: Double? = null,
    val baseZinc: Double? = null,
    val baseVitaminA: Double? = null,
    val baseVitaminC: Double? = null,
    val baseVitaminD: Double? = null,
    val baseVitaminB12: Double? = null,
    val baseVitaminE: Double? = null,
    val baseVitaminK: Double? = null,
    val baseFolate: Double? = null,
    val baseOmega3: Double? = null,
    val baseCaffeine: Double? = null,
) {
    val calories: Int get() = (baseCalories * quantityScale).roundToInt()
    val protein: Double get() = baseProtein * quantityScale
    val carbs: Double get() = baseCarbs * quantityScale
    val fat: Double get() = baseFat * quantityScale
    val sugar: Double? get() = baseSugar?.times(quantityScale)
    val addedSugar: Double? get() = baseAddedSugar?.times(quantityScale)
    val fiber: Double? get() = baseFiber?.times(quantityScale)
    val saturatedFat: Double? get() = baseSaturatedFat?.times(quantityScale)
    val monounsaturatedFat: Double? get() = baseMonounsaturatedFat?.times(quantityScale)
    val polyunsaturatedFat: Double? get() = basePolyunsaturatedFat?.times(quantityScale)
    val cholesterol: Double? get() = baseCholesterol?.times(quantityScale)
    val sodium: Double? get() = baseSodium?.times(quantityScale)
    val potassium: Double? get() = basePotassium?.times(quantityScale)
    val transFat: Double? get() = baseTransFat?.times(quantityScale)
    val calcium: Double? get() = baseCalcium?.times(quantityScale)
    val iron: Double? get() = baseIron?.times(quantityScale)
    val magnesium: Double? get() = baseMagnesium?.times(quantityScale)
    val zinc: Double? get() = baseZinc?.times(quantityScale)
    val vitaminA: Double? get() = baseVitaminA?.times(quantityScale)
    val vitaminC: Double? get() = baseVitaminC?.times(quantityScale)
    val vitaminD: Double? get() = baseVitaminD?.times(quantityScale)
    val vitaminB12: Double? get() = baseVitaminB12?.times(quantityScale)
    val vitaminE: Double? get() = baseVitaminE?.times(quantityScale)
    val vitaminK: Double? get() = baseVitaminK?.times(quantityScale)
    val folate: Double? get() = baseFolate?.times(quantityScale)
    val omega3: Double? get() = baseOmega3?.times(quantityScale)
    val caffeine: Double? get() = baseCaffeine?.times(quantityScale)

    /** True when the ingredient can be edited by weight ([baseGrams] known). */
    val hasWeight: Boolean get() = (baseGrams ?: 0.0) > 0.0

    /** Current weight in grams, or null when [baseGrams] is unknown. */
    val grams: Double? get() = baseGrams?.takeIf { it > 0.0 }?.times(quantityScale)

    private val effectiveGramsPerMl: Double get() = gramsPerMl?.takeIf { it > 0.0 } ?: 1.0

    /** Current amount in [unit] (grams, or ml through [gramsPerMl]); null when unknown. */
    val amount: Double? get() = grams?.let { if (unit == UNIT_ML) it / effectiveGramsPerMl else it }

    /**
     * Sets the amount in [unit] (e.g. 45 g, 120 ml). Ignored when the weight
     * is unknown or [value] is not a positive number.
     */
    fun withAmount(value: Double): RecipeIngredient {
        val base = baseGrams?.takeIf { it > 0.0 } ?: return this
        if (!value.isFinite() || value <= 0.0) return this
        val newGrams = if (unit == UNIT_ML) value * effectiveGramsPerMl else value
        return copy(quantityScale = newGrams / base)
    }

    /**
     * AvenCals: "Set weight" for an ingredient without one. The user weighs
     * the current amount (base × [quantityScale]) as [grams]; [baseGrams]
     * follows, so the ingredient edits by grams from now on with the same
     * nutrition. Ignored for a non-positive weight.
     */
    fun withKnownWeight(grams: Double): RecipeIngredient {
        if (!grams.isFinite() || grams <= 0.0 || quantityScale <= 0.0) return this
        return copy(baseGrams = grams / quantityScale, unit = UNIT_GRAMS)
    }

    /** Switches between g and ml, keeping the same weight (so the same nutrition). */
    fun withUnit(newUnit: String): RecipeIngredient =
        if (newUnit == UNIT_ML || newUnit == UNIT_GRAMS) copy(unit = newUnit) else this

    /**
     * Diary constituent for this ingredient at its current amount, with every
     * micronutrient. The row's grams make it editable in the entry's edit
     * sheet (macros and micros follow the grams factor there):
     * - known weight: real grams, and the ml unit when the amount is in ml;
     * - unknown weight (older recipes): a nominal "serving" of
     *   [LEGACY_PORTION_GRAMS] g, so it still edits as 0.5 / 1 / 2 portions.
     */
    fun toConstituent(): FoodConstituent {
        val weighted = grams
        val servingGrams: Double
        val options: List<ServingUnitOption>
        val selectedUnit: String?
        val selectedQuantity: Double?
        when {
            weighted != null && unit == UNIT_ML -> {
                servingGrams = weighted
                options = listOf(ServingUnitOption(unit = UNIT_ML, gramsPerUnit = effectiveGramsPerMl))
                selectedUnit = UNIT_ML
                selectedQuantity = amount
            }
            weighted != null -> {
                servingGrams = weighted
                options = emptyList()
                selectedUnit = null
                selectedQuantity = null
            }
            else -> {
                servingGrams = LEGACY_PORTION_GRAMS * quantityScale
                options = listOf(ServingUnitOption(unit = "serving", gramsPerUnit = LEGACY_PORTION_GRAMS))
                selectedUnit = "serving"
                selectedQuantity = quantityScale
            }
        }
        return FoodConstituent(
            name = name,
            calories = calories,
            protein = protein,
            carbs = carbs,
            fat = fat,
            servingSizeGrams = servingGrams,
            emoji = emoji,
            servingUnitOptions = options,
            selectedServingUnit = selectedUnit,
            selectedServingQuantity = selectedQuantity,
            sugar = sugar,
            addedSugar = addedSugar,
            fiber = fiber,
            saturatedFat = saturatedFat,
            monounsaturatedFat = monounsaturatedFat,
            polyunsaturatedFat = polyunsaturatedFat,
            cholesterol = cholesterol,
            sodium = sodium,
            potassium = potassium,
            transFat = transFat,
            calcium = calcium,
            iron = iron,
            magnesium = magnesium,
            zinc = zinc,
            vitaminA = vitaminA,
            vitaminC = vitaminC,
            vitaminD = vitaminD,
            vitaminB12 = vitaminB12,
            vitaminE = vitaminE,
            vitaminK = vitaminK,
            folate = folate,
            omega3 = omega3,
            caffeine = caffeine,
        )
    }

    companion object {
        const val UNIT_GRAMS = "g"
        const val UNIT_ML = "ml"

        /** Nominal grams of one "serving" for ingredients without a known weight. */
        const val LEGACY_PORTION_GRAMS = 100.0

        private val ML_UNITS = setOf("ml", "millilitre", "milliliter", "millilitres", "milliliters")

        /** Converts an already-resolved [FoodEntry] snapshot into a fresh ingredient at 1x scale. */
        fun fromFoodEntry(entry: FoodEntry): RecipeIngredient = RecipeIngredient(
            name = entry.name,
            emoji = entry.emoji,
            baseGrams = entry.servingSizeGrams?.takeIf { it > 0.0 },
            unit = if (entry.selectedServingUnit?.trim()?.lowercase() in ML_UNITS) UNIT_ML else UNIT_GRAMS,
            gramsPerMl = entry.servingUnitOptions
                .firstOrNull { it.isValid && it.normalizedUnit in ML_UNITS }
                ?.gramsPerUnit,
            baseCalories = entry.calories,
            baseProtein = entry.protein,
            baseCarbs = entry.carbs,
            baseFat = entry.fat,
            baseSugar = entry.sugar,
            baseAddedSugar = entry.addedSugar,
            baseFiber = entry.fiber,
            baseSaturatedFat = entry.saturatedFat,
            baseMonounsaturatedFat = entry.monounsaturatedFat,
            basePolyunsaturatedFat = entry.polyunsaturatedFat,
            baseCholesterol = entry.cholesterol,
            baseSodium = entry.sodium,
            basePotassium = entry.potassium,
            baseTransFat = entry.transFat,
            baseCalcium = entry.calcium,
            baseIron = entry.iron,
            baseMagnesium = entry.magnesium,
            baseZinc = entry.zinc,
            baseVitaminA = entry.vitaminA,
            baseVitaminC = entry.vitaminC,
            baseVitaminD = entry.vitaminD,
            baseVitaminB12 = entry.vitaminB12,
            baseVitaminE = entry.vitaminE,
            baseVitaminK = entry.vitaminK,
            baseFolate = entry.folate,
            baseOmega3 = entry.omega3,
            baseCaffeine = entry.caffeine,
        )
    }

    /**
     * FoodEntry view of this ingredient's base (1x) values, for the fill-missing
     * scan and prompt ([app.chompass.models.gapReport] / `FoodAnalysisService.fillEntry`
     * both speak FoodEntry). No serving info: the fill merge must run at factor 1.0
     * so written values land 1x and [filledFrom] can map them straight back.
     */
    fun toFillCandidate(): FoodEntry = FoodEntry(
        name = name,
        calories = baseCalories,
        protein = baseProtein,
        carbs = baseCarbs,
        fat = baseFat,
        emoji = emoji,
        source = FoodSource.MANUAL,
        sugar = baseSugar,
        addedSugar = baseAddedSugar,
        fiber = baseFiber,
        saturatedFat = baseSaturatedFat,
        monounsaturatedFat = baseMonounsaturatedFat,
        polyunsaturatedFat = basePolyunsaturatedFat,
        cholesterol = baseCholesterol,
        sodium = baseSodium,
        potassium = basePotassium,
        transFat = baseTransFat,
        calcium = baseCalcium,
        iron = baseIron,
        magnesium = baseMagnesium,
        zinc = baseZinc,
        vitaminA = baseVitaminA,
        vitaminC = baseVitaminC,
        vitaminD = baseVitaminD,
        vitaminB12 = baseVitaminB12,
        vitaminE = baseVitaminE,
        vitaminK = baseVitaminK,
        folate = baseFolate,
        omega3 = baseOmega3,
        caffeine = baseCaffeine,
    )

    /**
     * Maps a fill-merged candidate back onto this ingredient's base (1x)
     * fields. Safe by construction: the fill merge writes only missing
     * (zero / null) values, so id, name, emoji, and [quantityScale] are
     * preserved and known values pass through unchanged.
     */
    fun filledFrom(entry: FoodEntry): RecipeIngredient = copy(
        baseCalories = entry.calories,
        baseProtein = entry.protein,
        baseCarbs = entry.carbs,
        baseFat = entry.fat,
        baseSugar = entry.sugar,
        baseAddedSugar = entry.addedSugar,
        baseFiber = entry.fiber,
        baseSaturatedFat = entry.saturatedFat,
        baseMonounsaturatedFat = entry.monounsaturatedFat,
        basePolyunsaturatedFat = entry.polyunsaturatedFat,
        baseCholesterol = entry.cholesterol,
        baseSodium = entry.sodium,
        basePotassium = entry.potassium,
        baseTransFat = entry.transFat,
        baseCalcium = entry.calcium,
        baseIron = entry.iron,
        baseMagnesium = entry.magnesium,
        baseZinc = entry.zinc,
        baseVitaminA = entry.vitaminA,
        baseVitaminC = entry.vitaminC,
        baseVitaminD = entry.vitaminD,
        baseVitaminB12 = entry.vitaminB12,
        baseVitaminE = entry.vitaminE,
        baseVitaminK = entry.vitaminK,
        baseFolate = entry.folate,
        baseOmega3 = entry.omega3,
        baseCaffeine = entry.caffeine,
    )
}

/** A named, ordered collection of independently scalable [RecipeIngredient]s — a composable saved meal. */
@Serializable
data class Recipe(
    @Serializable(with = UuidSerializer::class)
    val id: UUID = UUID.randomUUID(),
    val name: String,
    val emoji: String? = null,
    val mealType: String = MealType.OTHER.id,
    val ingredients: List<RecipeIngredient> = emptyList(),
    @Serializable(with = InstantSerializer::class)
    val createdAt: Instant = Instant.now(),
    /** Import stamp, e.g. `mealie:<slug>`. Null for hand-built recipes. */
    val source: String? = null,
    val nutritionCalories: Int? = null,
    val nutritionProtein: Double? = null,
    val nutritionCarbs: Double? = null,
    val nutritionFat: Double? = null,
    val nutritionFiber: Double? = null,
    val nutritionSugar: Double? = null,
    val nutritionSodium: Double? = null,
    /** Servings the source recipe declared (Mealie `recipeServings`); display-only. */
    val servingsPerRecipe: Double? = null,
) {
    val totalCalories: Int get() = nutritionCalories ?: ingredients.sumOf { it.calories }
    val totalProtein: Double get() = nutritionProtein ?: ingredients.sumOf { it.protein }
    val totalCarbs: Double get() = nutritionCarbs ?: ingredients.sumOf { it.carbs }
    val totalFat: Double get() = nutritionFat ?: ingredients.sumOf { it.fat }

    /** Sums a nullable per-ingredient nutrient — null only if every ingredient omitted it. */
    private fun sumOptional(selector: (RecipeIngredient) -> Double?): Double? {
        if (ingredients.none { selector(it) != null }) return null
        return ingredients.sumOf { selector(it) ?: 0.0 }
    }

    val totalSugar: Double? get() = nutritionSugar ?: sumOptional { it.sugar }
    val totalFiber: Double? get() = nutritionFiber ?: sumOptional { it.fiber }
    val totalSodium: Double? get() = nutritionSodium ?: sumOptional { it.sodium }

    /**
     * Every recipe logs as one named diary row — hand-built included.
     * [MEALIE_SOURCE_PREFIX] stays as import identity only, not a
     * logging-mode flag.
     */
    val logsAsNamedMeal: Boolean get() = true

    fun toNamedMealEntry(logDate: Instant, mealType: String = this.mealType): FoodEntry {
        // Recipe-level nutrition (Mealie import) overrides the ingredient sum,
        // so its rows keep 0 g: an amount edit in the diary then cannot
        // replace the imported totals with the (often 0 kcal) ingredient sum.
        if (hasNutritionOverride) return legacyNamedMealEntry(logDate, mealType)
        // AvenCals: every ingredient becomes an editable row (real grams, ml
        // unit, every micro) and the entry keeps every micro total.
        val constituents = ingredients.map { it.toConstituent() }
        val servingGrams = constituents.sumOf { it.servingSizeGrams }.takeIf { it > 0.0 }
        return ConstituentMicros.sumPresent(constituents).applyTo(
            FoodEntry(
                name = name,
                calories = totalCalories,
                protein = totalProtein,
                carbs = totalCarbs,
                fat = totalFat,
                timestamp = logDate,
                emoji = emoji,
                source = FoodSource.MANUAL,
                mealType = mealType,
                servingSizeGrams = servingGrams,
                recipeLogId = null,
                recipeId = id,
                constituents = constituents,
            )
        )
    }

    /**
     * AvenCals: an independent copy to tweak into a variant — new ids for the
     * recipe and every ingredient (so sync treats it as a new record), fresh
     * creation time, and no import [source] (a Mealie re-import must not
     * overwrite the copy).
     */
    fun duplicated(newName: String, now: Instant = Instant.now()): Recipe = copy(
        id = UUID.randomUUID(),
        name = newName,
        createdAt = now,
        source = null,
        ingredients = ingredients.map { it.copy(id = UUID.randomUUID()) },
    )

    /** True when imported recipe-level nutrition replaces the ingredient sum. */
    val hasNutritionOverride: Boolean
        get() = nutritionCalories != null || nutritionProtein != null ||
            nutritionCarbs != null || nutritionFat != null

    private fun legacyNamedMealEntry(logDate: Instant, mealType: String): FoodEntry {
        val constituents = ingredients.map { ing ->
            FoodConstituent(
                name = ing.name,
                calories = ing.calories,
                protein = ing.protein,
                carbs = ing.carbs,
                fat = ing.fat,
                servingSizeGrams = 0.0,
                emoji = ing.emoji,
                sugar = ing.sugar,
                fiber = ing.fiber,
                sodium = ing.sodium,
            )
        }
        return FoodEntry(
            name = name,
            calories = totalCalories,
            protein = totalProtein,
            carbs = totalCarbs,
            fat = totalFat,
            timestamp = logDate,
            emoji = emoji,
            source = FoodSource.MANUAL,
            mealType = mealType,
            sugar = totalSugar,
            fiber = totalFiber,
            sodium = totalSodium,
            recipeLogId = null,
            recipeId = id,
            constituents = constituents,
        )
    }

    companion object {
        const val MEALIE_SOURCE_PREFIX = "mealie:"
    }
}
