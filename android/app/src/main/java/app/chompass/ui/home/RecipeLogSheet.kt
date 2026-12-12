package app.chompass.ui.home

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
    var mealMenuExpanded by remember { mutableStateOf(false) }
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
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        energyText(adjusted.totalCalories),
                        style = AvenType.titleSheet,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MacroChip(MacroKind.PROTEIN, adjusted.totalProtein)
                        MacroChip(MacroKind.CARBS, adjusted.totalCarbs)
                        MacroChip(MacroKind.FAT, adjusted.totalFat)
                    }
                }
            }

            item { SheetSectionHeader(stringResource(R.string.sheet_meal)) }
            item {
                Box(Modifier.padding(horizontal = 20.dp)) {
                    SheetPillRow(onClick = { mealMenuExpanded = true }) {
                        Text(stringResource(R.string.sheet_meal_type), style = AvenType.bodyLg, modifier = Modifier.weight(1f))
                        Box {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    sheetMealIcon(mealType),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    mealLabel(mealType),
                                    style = AvenType.bodyLg,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            SheetGlassDropdownMenu(
                                expanded = mealMenuExpanded,
                                onDismissRequest = { mealMenuExpanded = false },
                                menuWidth = 184.dp,
                            ) {
                                for (m in pickerMealIds()) {
                                    SheetGlassDropdownMenuItem(
                                        label = mealLabel(m),
                                        leadingIcon = sheetMealIcon(m),
                                        selected = m == mealType,
                                        onClick = {
                                            mealType = m
                                            mealMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { SheetSectionHeader(stringResource(R.string.recipe_log_ingredients_header)) }
            if (ingredients.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.recipe_log_no_ingredients),
                        style = AvenType.body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            } else {
                items(ingredients, key = { it.id }) { ingredient ->
                    IngredientRow(
                        ingredient = ingredient,
                        onChange = { updated ->
                            ingredients = ingredients.map { if (it.id == updated.id) updated else it }
                        },
                        onRemove = { ingredients = ingredients.filterNot { it.id == ingredient.id } },
                    )
                }
            }

            if (changed) {
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { updateRecipe = !updateRecipe }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = updateRecipe, onCheckedChange = { updateRecipe = it })
                        Text(
                            stringResource(R.string.recipe_log_update_recipe),
                            style = AvenType.body,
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
