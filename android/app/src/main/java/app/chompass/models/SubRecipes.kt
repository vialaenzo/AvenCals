package app.chompass.models

import java.time.Instant
import java.util.UUID

/**
 * AvenCals: recipes used as ingredients of other recipes ("sous-recettes").
 *
 * A sub-recipe ingredient is a plain [RecipeIngredient] snapshot of the
 * sub-recipe — total raw weight and total nutrition — plus a link
 * ([RecipeIngredient.subRecipeId]). Logging, the diary and sync therefore keep
 * treating it like any ingredient; the link only serves to refresh the
 * snapshot when the sub-recipe changes ([refreshParents]) and to refuse
 * cycles ([candidates]).
 */
object SubRecipes {

    /**
     * Snapshot of [recipe] as one ingredient, at the whole recipe. Weight is
     * the sum of its ingredients' raw grams when every one is known (and no
     * imported nutrition override applies); otherwise unknown, so the builder
     * offers the ×0.25 "portion of the recipe" stepper instead.
     */
    fun asIngredient(recipe: Recipe): RecipeIngredient {
        val totals = recipe.toNamedMealEntry(Instant.EPOCH)
        val weight = recipe.ingredients
            .takeIf { !recipe.hasNutritionOverride && it.isNotEmpty() && it.all { ing -> ing.hasWeight } }
            ?.sumOf { it.grams ?: 0.0 }
            ?.takeIf { it > 0.0 }
        return RecipeIngredient.fromFoodEntry(totals).copy(
            name = recipe.name,
            emoji = recipe.emoji,
            baseGrams = weight,
            unit = RecipeIngredient.UNIT_GRAMS,
            gramsPerMl = null,
            subRecipeId = recipe.id,
        )
    }

    /**
     * Replaces every ingredient of [parent] linked to [sub] by a fresh
     * snapshot, keeping its id and its amount: the same grams when both
     * weights are known, else the same multiplier.
     */
    fun refreshed(parent: Recipe, sub: Recipe): Recipe {
        if (parent.ingredients.none { it.subRecipeId == sub.id }) return parent
        val fresh = asIngredient(sub)
        return parent.copy(
            ingredients = parent.ingredients.map { old ->
                if (old.subRecipeId != sub.id) return@map old
                val oldGrams = old.grams
                val base = fresh.copy(id = old.id)
                if (oldGrams != null && base.hasWeight) base.withAmount(oldGrams)
                else base.copy(quantityScale = old.quantityScale)
            },
        )
    }

    /**
     * After [saved] was stored in [all] (already containing it), refreshes
     * every recipe that uses it, then the recipes using those, and so on.
     * Returns the new list (same order) and the ids that changed besides
     * [saved]. Each recipe is refreshed at most once per sub-recipe, so a
     * malformed cycle in stored data cannot loop.
     */
    fun refreshParents(all: List<Recipe>, saved: Recipe): Pair<List<Recipe>, Set<UUID>> {
        val byId = LinkedHashMap<UUID, Recipe>()
        all.forEach { byId[it.id] = it }
        byId[saved.id] = saved
        val changed = LinkedHashSet<UUID>()
        val queue = ArrayDeque(listOf(saved))
        val handled = HashSet<Pair<UUID, UUID>>()
        while (queue.isNotEmpty()) {
            val sub = queue.removeFirst()
            for (parent in byId.values.toList()) {
                if (parent.id == sub.id || !handled.add(parent.id to sub.id)) continue
                val next = refreshed(parent, sub)
                if (next != parent) {
                    byId[parent.id] = next
                    if (parent.id != saved.id) changed += parent.id
                    queue.addLast(next)
                }
            }
        }
        val ordered = all.map { byId.getValue(it.id) }.let { list ->
            if (all.any { it.id == saved.id }) list else list + byId.getValue(saved.id)
        }
        return ordered to changed
    }

    /** True when [recipe] uses [targetId], directly or through its sub-recipes. */
    fun uses(recipe: Recipe, targetId: UUID, byId: Map<UUID, Recipe>, seen: MutableSet<UUID> = HashSet()): Boolean {
        for (ing in recipe.ingredients) {
            val subId = ing.subRecipeId ?: continue
            if (subId == targetId) return true
            if (!seen.add(subId)) continue
            val child = byId[subId] ?: continue
            if (uses(child, targetId, byId, seen)) return true
        }
        return false
    }

    /**
     * Recipes that may be added as an ingredient of [editing]: not itself,
     * not empty, and not one that already uses [editing] (that would make a
     * cycle).
     */
    fun candidates(editing: Recipe, all: List<Recipe>): List<Recipe> {
        val byId = all.associateBy { it.id }
        return all.filter {
            it.id != editing.id && it.ingredients.isNotEmpty() && !uses(it, editing.id, byId)
        }
    }
}
