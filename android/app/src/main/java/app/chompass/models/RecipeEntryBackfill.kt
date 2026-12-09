package app.chompass.models

/**
 * AvenCals: diary entries logged from a recipe before [FoodEntry.recipeId]
 * existed have no marker, so they open as a plain food instead of "Edit
 * recipe". This links them back: an entry with no recipeId, with
 * constituents, whose name is exactly a saved recipe's name (trimmed, case
 * ignored) gets that recipe's id. A name shared by several recipes is
 * ambiguous and left alone. Idempotent: linked entries are skipped next time.
 */
object RecipeEntryBackfill {

    /** The entries to update, already carrying their recipeId. */
    fun linked(entries: List<FoodEntry>, recipes: List<Recipe>): List<FoodEntry> {
        if (entries.isEmpty() || recipes.isEmpty()) return emptyList()
        val byName = recipes
            .groupBy { it.name.trim().lowercase() }
            .filter { (name, sameName) -> name.isNotEmpty() && sameName.size == 1 }
            .mapValues { it.value.single() }
        return entries.mapNotNull { entry ->
            if (entry.recipeId != null || entry.constituents.isEmpty()) return@mapNotNull null
            val recipe = byName[entry.name.trim().lowercase()] ?: return@mapNotNull null
            entry.copy(recipeId = recipe.id)
        }
    }
}
