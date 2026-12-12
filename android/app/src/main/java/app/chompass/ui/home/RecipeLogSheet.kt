package app.chompass.ui.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import app.chompass.ui.components.AvenSheetBody
import app.chompass.ui.theme.AvenTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.MealType
import app.chompass.models.Recipe
import app.chompass.ui.components.ChompassBottomSheet
import app.chompass.ui.components.MacroChip
import app.chompass.ui.components.energyText
import app.chompass.ui.components.rememberChompassSheetState
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.MacroKind

/**
 * AvenCals: review step before a recipe is logged. A recipe is a template
 * defined by its ingredients and their base amounts; here each amount can be
 * changed (or an ingredient dropped) for this meal only, with live totals.
 * "Also update the recipe" makes these amounts the recipe's new base.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeLogSheet(
    recipe: Recipe,
    onDismiss: () -> Unit,
    onLog: (adjusted: Recipe, mealType: String, updateRecipe: Boolean) -> Unit,
) {
    val state = rememberChompassSheetState()
    var ingredients by remember(recipe.id) { mutableStateOf(recipe.ingredients) }
    var mealType by remember(recipe.id) {
        mutableStateOf(recipe.mealType.takeUnless { it == MealType.OTHER.id } ?: MealType.currentMealId)
    }
    var updateRecipe by remember(recipe.id) { mutableStateOf(false) }

    val adjusted = recipe.copy(ingredients = ingredients)
    val changed = ingredients != recipe.ingredients
    val canLog = ingredients.isNotEmpty()

    ChompassBottomSheet(onDismiss = onDismiss, sheetState = state) {
        // « Ajouter au journal » sits in the sticky bar at the bottom, as on the
        // food review, not in the toolbar's end slot.
        SheetReviewToolbar(
            title = recipe.name,
            onCancel = onDismiss,
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            // `.a-sbody`: 20 on the sides, 16 between the blocks.
            contentPadding = PaddingValues(
                start = AvenSheetBody.horizontal,
                end = AvenSheetBody.horizontal,
                top = AvenSheetBody.top,
                bottom = AvenSheetBody.bottom,
            ),
            verticalArrangement = AvenSheetBody.arrangement,
        ) {
            // The same totals card as the recipe builder (mockup `recipeSheet`).
            item { RecipeTotalsCard(adjusted) }

            item {
                SheetMealPickerRow(
                    mealType = mealType,
                    onMealTypeChange = { mealType = it },
                )
            }

            item { SheetSectionHeader(stringResource(R.string.recipe_log_ingredients_header)) }
            item {
                RecipeIngredientList(
                    ingredients = ingredients,
                    emptyText = stringResource(R.string.recipe_log_no_ingredients),
                    onChange = { updated ->
                        ingredients = ingredients.map { if (it.id == updated.id) updated else it }
                    },
                    onRemove = { removed -> ingredients = ingredients.filterNot { it.id == removed.id } },
                )
            }

            if (changed) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = updateRecipe,
                                role = Role.Checkbox,
                                onValueChange = { updateRecipe = it },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = updateRecipe, onCheckedChange = null, modifier = Modifier.minimumInteractiveComponentSize())
                        Text(
                            stringResource(R.string.recipe_log_update_recipe),
                            style = AvenType.body,
                            color = AvenTheme.colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        SheetStickyPrimaryBar(
            primaryLabel = stringResource(R.string.recipe_log_add),
            primaryEnabled = canLog,
            onPrimary = { if (canLog) onLog(adjusted, mealType, updateRecipe && changed) },
        )
    }
}
