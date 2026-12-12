package app.chompass.ui.home

import androidx.compose.runtime.key
import app.chompass.ui.components.AvenField
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.MacroLetters
import app.chompass.ui.components.AvenSheetBody
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.components.energyNumberText
import app.chompass.ui.theme.tabular
import androidx.compose.foundation.border
import app.chompass.ui.theme.AvenCardShape
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.components.ChompassBottomSheet
import app.chompass.ui.components.rememberChompassSheetState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import app.chompass.ui.components.pressScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.models.FoodEntry
import app.chompass.models.FoodSource
import app.chompass.models.MealType
import app.chompass.models.Recipe
import app.chompass.models.RecipeIngredient
import app.chompass.models.SubRecipes
import app.chompass.models.fillMissingFrom
import app.chompass.models.gapReport
import app.chompass.services.FillGapsFeature
import app.chompass.services.ai.AiError
import app.chompass.services.ai.toFoodEntry
import app.chompass.services.ai.userMessage
import app.chompass.services.grounding.DatabaseSearchResult
import app.chompass.ui.components.ChompassDialog
import app.chompass.ui.components.ChompassDialogBubble
import app.chompass.ui.components.ChompassDialogActions
import app.chompass.ui.components.MacroChip
import app.chompass.ui.components.isDarkTheme
import app.chompass.ui.components.energyText
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.MacroKind
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.chompass.ui.components.avenTextFieldColors
import app.chompass.ui.theme.AvenTheme

/**
 * Bottom sheet for building/editing a [Recipe]: a name, a meal type, and an
 * ordered list of [RecipeIngredient]s each independently scalable. Ingredients
 * are added by reusing existing entry points (a Favorites picker or the
 * existing [ManualEntryDialog]) rather than a new AI/photo-analysis flow, so
 * this stays the smallest correct version of the feature.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeBuilderSheet(
    container: AppContainer,
    recipe: Recipe,
    aiFeaturesEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (Recipe) -> Unit,
    onLogNow: (Recipe) -> Unit,
    /** Deletes the stored recipe; null hides the action (e.g. a brand-new recipe). */
    onDelete: ((Recipe) -> Unit)? = null,
    /** Saves a copy of the recipe as shown (edits included) and opens it; null hides the action. */
    onDuplicate: ((Recipe) -> Unit)? = null,
) {
    val state = rememberChompassSheetState()
    var confirmDelete by remember { mutableStateOf(false) }
    var name by remember(recipe.id) { mutableStateOf(recipe.name) }
    var mealType by remember(recipe.id) { mutableStateOf(recipe.mealType) }
    var ingredients by remember(recipe.id) { mutableStateOf(recipe.ingredients) }
    var showManualEntry by remember { mutableStateOf(false) }
    val allRecipes by container.recipeRepository.recipes.collectAsState(initial = emptyList())
    val subRecipeCandidates = remember(recipe.id, allRecipes) { SubRecipes.candidates(recipe, allRecipes) }

    fun current(): Recipe = recipe.copy(name = name.trim(), mealType = mealType, ingredients = ingredients)

    val canSave = name.isNotBlank()
    val canLog = canSave && ingredients.isNotEmpty()
    val isNew = recipe.ingredients.isEmpty() && recipe.name.isBlank()

    // WP2 fill-missing: ingredients whose base (1x) macro values are gapped
    // (Mealie-style zeros — the manual-entry dialog refuses 0 kcal, so gaps
    // come from favorites-sourced or imported rows). Macro-only gate, same
    // rationale as the Home banner: per-ingredient micros would flag nearly
    // every row.
    val scope = rememberCoroutineScope()
    var fillingStep by remember { mutableStateOf<Int?>(null) }
    var fillTotal by remember { mutableStateOf(0) }
    var fillError by remember { mutableStateOf<String?>(null) }
    val gappedIngredients = remember(ingredients) {
        if (FillGapsFeature.ENABLED) ingredients.filter { it.toFillCandidate().gapReport().hasMacroGaps } else emptyList()
    }
    val context = androidx.compose.ui.platform.LocalContext.current

    // Sequential text-only fill of every gapped ingredient; each result lands
    // in the ingredient list immediately (totals update live), Save commits,
    // dismiss discards. Stops at the first failure; already-filled rows stay.
    fun runFill() {
        if (fillingStep != null) return
        scope.launch {
            fillError = null
            try {
                val queue = ingredients.filter { it.toFillCandidate().gapReport().hasMacroGaps }
                fillTotal = queue.size
                for ((step, ingredient) in queue.withIndex()) {
                    fillingStep = step
                    val candidate = ingredient.toFillCandidate()
                    val analysis = container.foodAnalysis.fillEntry(candidate)
                    val merged = candidate.fillMissingFrom(analysis)
                    if (merged != candidate) {
                        ingredients = ingredients.map {
                            if (it.id == ingredient.id) it.filledFrom(merged) else it
                        }
                    }
                }
            } catch (e: Exception) {
                fillError = (e as? AiError)?.userMessage(context)
                    ?: context.getString(R.string.edit_reprocessing_failed)
            } finally {
                fillingStep = null
            }
        }
    }

    ChompassBottomSheet(
        onDismiss = onDismiss,
        sheetState = state,
    ) {
        // Mockup `recipeSheet`: « Annuler · Nouvelle recette » on top,
        // « Enregistrer » as the sticky pill (disabled until the recipe has a
        // name), « Ajouter au journal » kept as its text action.
        SheetReviewToolbar(
            title = stringResource(if (isNew) R.string.recipe_builder_title_new else R.string.recipe_builder_title_edit),
            onCancel = onDismiss,
        )

        // #84-class hardening: the weight keeps the sticky bar below on screen.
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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                    AvenField(
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(R.string.sheet_name),
                        placeholder = stringResource(R.string.recipe_builder_name_placeholder),
                    )
                    // Servings the source declared (Mealie); display-only.
                    recipe.servingsPerRecipe?.takeIf { it > 0 }?.let { servings ->
                        Text(
                            stringResource(R.string.recipe_servings_format, formatServings(servings)),
                            style = AvenType.caption,
                            color = AvenTheme.colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = AvenSpace.s4),
                        )
                    }
                }
            }

            item {
                SheetMealPickerRow(
                    mealType = mealType,
                    onMealTypeChange = { mealType = it },
                )
            }

            // Ingredients first, then the search that adds to them (mockup).
            item { SheetSectionHeader(stringResource(R.string.sheet_constituents)) }
            item {
                RecipeIngredientList(
                    ingredients = ingredients,
                    emptyText = stringResource(R.string.recipe_builder_no_ingredients),
                    onChange = { updated ->
                        ingredients = ingredients.map { if (it.id == updated.id) updated else it }
                    },
                    onRemove = { removed ->
                        ingredients = ingredients.filterNot { it.id == removed.id }
                    },
                )
            }

            // WP2 fill-missing: a `warning` line with its icon, the primary
            // action under it; Save commits, dismiss discards (undo for free).
            if (aiFeaturesEnabled && gappedIngredients.isNotEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = AvenSpace.s4),
                        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
                    ) {
                        val step = fillingStep
                        if (step != null) {
                            Text(
                                stringResource(R.string.recipe_builder_filling, step + 1, fillTotal),
                                style = AvenType.body,
                                color = AvenTheme.colors.onSurfaceVariant,
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    AvenIcons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = AvenTheme.colors.warning,
                                    modifier = Modifier.size(AvenSize.iconSm),
                                )
                                Text(
                                    pluralStringResource(
                                        R.plurals.recipe_builder_fill_missing,
                                        gappedIngredients.size,
                                        gappedIngredients.size,
                                    ),
                                    style = AvenType.body,
                                    color = AvenTheme.colors.warning,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            AvenButton(
                                text = stringResource(R.string.edit_ai_missing_action),
                                onClick = { runFill() },
                                variant = AvenButtonVariant.Text,
                                compact = true,
                            )
                        }
                        fillError?.let { SheetErrorLine(it) }
                    }
                }
            }

            item { SheetSectionHeader(stringResource(R.string.recipe_builder_add_ingredient)) }
            item {
                // AvenCals: one search over every food (history, saved, favorites,
                // databases, Open Food Facts) + barcode scan + manual fallback.
                IngredientSearchPanel(
                    container = container,
                    onAdd = { ingredient -> ingredients = ingredients + ingredient },
                    onManualEntry = { showManualEntry = true },
                    // Other recipes as sub-recipes; never one that already
                    // uses this recipe (no cycles).
                    recipes = subRecipeCandidates,
                    onPickRecipe = { sub -> ingredients = ingredients + SubRecipes.asIngredient(sub) },
                )
            }

            if (ingredients.isNotEmpty()) {
                item { RecipeTotalsCard(current()) }
            }

            if (!isNew && (onDelete != null || onDuplicate != null)) {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (onDuplicate != null) {
                            AvenButton(
                                onClick = { if (canSave) onDuplicate(current()) },
                                variant = AvenButtonVariant.Text,
                                enabled = canSave,
                                hasIcon = true,
                            ) {
                                Icon(AvenIcons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(AvenSize.iconSm))
                                Text(stringResource(R.string.recipe_duplicate), style = AvenType.label)
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        if (onDelete != null) {
                            AvenButton(
                                onClick = { confirmDelete = true },
                                variant = AvenButtonVariant.DangerText,
                                hasIcon = true,
                            ) {
                                Icon(AvenIcons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(AvenSize.iconSm))
                                Text(stringResource(R.string.recipe_delete), style = AvenType.label)
                            }
                        }
                    }
                }
            }
        }

        SheetStickyPrimaryBar(
            primaryLabel = stringResource(R.string.recipe_builder_save),
            primaryEnabled = canSave,
            onPrimary = { if (canSave) onSave(current()) },
            textActionLabel = stringResource(R.string.recipe_builder_log_now),
            onTextAction = { if (canLog) onLogNow(current()) },
            textActionEnabled = canLog,
        )
    }

    if (confirmDelete && onDelete != null) {
        RecipeDeleteConfirmDialog(
            recipeName = recipe.name,
            onConfirm = {
                confirmDelete = false
                onDelete(recipe)
            },
            onDismiss = { confirmDelete = false },
        )
    }

    if (showManualEntry) {
        val useSystemDateTimePickers by container.prefs.useSystemDateTimePickers.collectAsState(initial = false)
        ManualEntryDialog(
            onDismiss = { showManualEntry = false },
            useSystemDateTimePickers = useSystemDateTimePickers,
            // Recipe ingredients ignore meal/time — the log stamps its own.
            onSave = { ingredientName, kcal, p, c, f, micros, _, servingGrams, unitOptions, selectedUnit, _, _ ->
                val entry = micros.applyTo(
                    FoodEntry(
                        name = ingredientName,
                        calories = kcal,
                        protein = p,
                        carbs = c,
                        fat = f,
                        source = FoodSource.MANUAL,
                        servingSizeGrams = servingGrams.takeIf { it > 0.0 },
                        servingUnitOptions = unitOptions,
                        selectedServingUnit = selectedUnit,
                    )
                )
                ingredients = ingredients + RecipeIngredient.fromFoodEntry(entry)
                showManualEntry = false
            }
        )
    }
}

/**
 * The recipe totals (`.a-card.flat`, mockup `recipeSheet`): the energy in
 * `num-lg` in the `kcal` tone, its unit in a muted caption, the macro
 * letters under it. Shared by the builder and the log sheet.
 */
@Composable
internal fun RecipeTotalsCard(recipe: Recipe, modifier: Modifier = Modifier) {
    val colors = AvenTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(AvenCardShape)
            .background(colors.surfaceContainer)
            .border(AvenSize.hairline, colors.outlineVariant, AvenCardShape)
            .padding(horizontal = AvenSpace.s16, vertical = RecipeTotalsVertical),
        verticalArrangement = Arrangement.spacedBy(RecipeTotalsGap),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(RecipeTotalsGap),
        ) {
            Text(
                energyNumberText(recipe.totalCalories),
                style = AvenType.numLg,
                color = colors.kcal,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                energyUnitLabel(),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
        MacroLetters(
            protein = recipe.totalProtein,
            carbs = recipe.totalCarbs,
            fat = recipe.totalFat,
            style = AvenType.body,
            spacing = AvenSpace.s12,
        )
    }
}

/** `.a-card.flat` padding: 14 above and below; 6 between its parts. */
private val RecipeTotalsVertical = 14.dp
private val RecipeTotalsGap = 6.dp

/**
 * The ingredients of a recipe in ONE list card (`.a-list`), one
 * [IngredientRow] per ingredient split by hairlines; [emptyText] as a muted
 * caption when there is none.
 */
@Composable
internal fun RecipeIngredientList(
    ingredients: List<RecipeIngredient>,
    emptyText: String,
    onChange: (RecipeIngredient) -> Unit,
    onRemove: (RecipeIngredient) -> Unit,
) {
    if (ingredients.isEmpty()) {
        Text(
            emptyText,
            style = AvenType.caption,
            color = AvenTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AvenSpace.s4),
        )
        return
    }
    AvenListCard {
        for (ingredient in ingredients) {
            // Keyed: the amount field's draft follows its ingredient when one
            // above it is removed.
            key(ingredient.id) {
                IngredientRow(
                    ingredient = ingredient,
                    onChange = onChange,
                    onRemove = { onRemove(ingredient) },
                )
            }
        }
    }
}

/**
 * One ingredient (`.a-srow`): a 44 thumbnail, the name in `body`, a muted
 * caption (« 1 tasse · sans grammage · 120 kcal » or just the energy when the
 * weight is known), the macro letters, and ✕ in a 48 target. The amount
 * editor sits under the text: grams / ml for a weighed ingredient, the ×0.25
 * stepper otherwise (48 targets).
 */
@Composable
internal fun IngredientRow(
    ingredient: RecipeIngredient,
    onChange: (RecipeIngredient) -> Unit,
    onRemove: () -> Unit
) {
    var askWeight by remember { mutableStateOf(false) }
    val colors = AvenTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = AvenSpace.s12, end = AvenSpace.s4, top = AvenSpace.s8, bottom = AvenSpace.s8),
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        ) {
            Box(
                Modifier
                    .size(AvenSize.thumbSm)
                    .clip(MaterialTheme.shapes.medium)
                    .background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (ingredient.emoji != null) {
                    Text(ingredient.emoji, style = AvenType.titleSheet, maxLines = 1)
                } else {
                    Icon(AvenIcons.Filled.Restaurant, contentDescription = null, tint = colors.primary, modifier = Modifier.size(AvenSize.iconSm))
                }
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
                Text(ingredient.name, style = AvenType.body, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Weighted ingredients show their energy only (the amount is
                // the field below); legacy rows keep the imported text.
                val amountUnit = if (ingredient.hasWeight) {
                    null
                } else {
                    listOfNotNull(ingredient.amountText, ingredient.unitText)
                        .joinToString(" ")
                        .takeIf { it.isNotEmpty() }
                }
                Text(
                    listOfNotNull(
                        amountUnit,
                        // AvenCals: no weight known, so no grams to show.
                        if (ingredient.hasWeight) null else stringResource(R.string.food_no_weight),
                        energyText(ingredient.calories),
                    ).joinToString(" · "),
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // AvenCals: this ingredient's macros for its current amount.
                MacroLetters(protein = ingredient.protein, carbs = ingredient.carbs, fat = ingredient.fat)
            }

            IconButton(onClick = onRemove) {
                Icon(
                    AvenIcons.Filled.Close,
                    contentDescription = stringResource(R.string.recipe_builder_remove_ingredient),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(AvenSize.iconSm)
                )
            }
        }
        Row(
            Modifier.padding(start = AvenSize.thumbSm + AvenSpace.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (ingredient.hasWeight) {
                IngredientAmountField(ingredient = ingredient, onChange = onChange)
            } else {
                // Unknown weight (older recipes, Mealie imports): the ×0.25
                // multiplier stays the only way to scale, until it is weighed.
                IconButton(
                    onClick = { onChange(ingredient.copy(quantityScale = (ingredient.quantityScale - 0.25).coerceAtLeast(0.25))) },
                ) { Icon(AvenIcons.Filled.Remove, contentDescription = stringResource(R.string.cd_ingredient_decrease), modifier = Modifier.size(AvenSize.iconSm)) }

                Text(
                    stringResource(R.string.recipe_builder_scale_format, ingredient.quantityScale),
                    style = AvenType.numSm,
                    color = colors.onSurface,
                )

                IconButton(
                    onClick = { onChange(ingredient.copy(quantityScale = ingredient.quantityScale + 0.25)) },
                ) { Icon(AvenIcons.Filled.Add, contentDescription = stringResource(R.string.cd_ingredient_increase), modifier = Modifier.size(AvenSize.iconSm)) }

                // AvenCals: weigh a weightless ingredient once; it then edits by grams.
                AvenButton(
                    text = stringResource(R.string.recipe_set_weight),
                    onClick = { askWeight = true },
                    variant = AvenButtonVariant.Text,
                    compact = true,
                )
            }
        }
    }
    if (askWeight) {
        SetIngredientWeightDialog(
            ingredientName = ingredient.name,
            onConfirm = { grams ->
                askWeight = false
                onChange(ingredient.withKnownWeight(grams))
            },
            onDismiss = { askWeight = false },
        )
    }
}

/** Asks the weight of an ingredient's current amount (see [RecipeIngredient.withKnownWeight]). */
@Composable
private fun SetIngredientWeightDialog(
    ingredientName: String,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val grams = parseDecimalValue(text)?.takeIf { it > 0.0 }
    ChompassDialog(onDismissRequest = onDismiss) {
        Text(stringResource(R.string.recipe_set_weight), style = AvenType.titleSheet, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.recipe_set_weight_label, ingredientName)) },
            suffix = { Text("g") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            colors = avenTextFieldColors(),
        )
        ChompassDialogActions(
            primaryText = stringResource(R.string.action_save),
            onPrimary = { grams?.let(onConfirm) },
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
            primaryEnabled = grams != null,
        )
    }
}

/**
 * Amount editor for an ingredient with a known weight: a decimal field
 * ("45") plus a unit chip that toggles g / ml (1 ml = 1 g unless the product
 * gives its density). Every valid edit updates the ingredient at once, so the
 * recipe totals follow live.
 */
@Composable
internal fun IngredientAmountField(
    ingredient: RecipeIngredient,
    onChange: (RecipeIngredient) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(ingredient.id, ingredient.unit) {
        mutableStateOf(formatIngredientAmount(ingredient.amount))
    }
    val gramsLabel = stringResource(R.string.unit_g)
    val mlLabel = stringResource(R.string.unit_ml)
    val amountLabel = stringResource(R.string.recipe_ingredient_amount_label, ingredient.name)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                text = raw
                parseDecimalValue(raw)?.takeIf { it > 0.0 }?.let { onChange(ingredient.withAmount(it)) }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.End),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .width(76.dp)
                .semantics { contentDescription = amountLabel },
            colors = avenTextFieldColors(),
        )
        TextButton(
            onClick = {
                val next = if (ingredient.unit == RecipeIngredient.UNIT_ML) RecipeIngredient.UNIT_GRAMS else RecipeIngredient.UNIT_ML
                onChange(ingredient.withUnit(next))
            },
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier.width(44.dp),
        ) {
            Text(
                if (ingredient.unit == RecipeIngredient.UNIT_ML) mlLabel else gramsLabel,
                style = AvenType.body,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** "45", "12.5": whole numbers without a trailing `.0`, otherwise one decimal. */
internal fun formatIngredientAmount(value: Double?): String {
    if (value == null || !value.isFinite()) return ""
    val rounded = Math.round(value * 10.0) / 10.0
    val asLong = rounded.toLong()
    return if (rounded == asLong.toDouble()) asLong.toString() else rounded.toString()
}

/** Servings count for display: whole numbers without a trailing `.0`. */
private fun formatServings(value: Double): String {
    val asInt = value.toInt()
    return if (value == asInt.toDouble()) asInt.toString() else value.toString()
}

/**
 * Confirms deleting a saved recipe. Shared by the builder's Delete action and
 * the Saved Meals swipe, so both paths ask the same question.
 */
@Composable
internal fun RecipeDeleteConfirmDialog(
    recipeName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ChompassDialog(onDismissRequest = onDismiss) {
        ChompassDialogBubble()
        Text(
            stringResource(R.string.recipe_delete_title, recipeName),
            style = AvenType.titleSheet,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(R.string.recipe_delete_message),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChompassDialogActions(
            primaryText = stringResource(R.string.action_delete),
            onPrimary = onConfirm,
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
            destructive = true,
        )
    }
}
