package app.chompass.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.tabular
import app.chompass.ui.icons.AvenIcons
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.data.SavedFoodIndexEntry
import app.chompass.models.FoodSource
import app.chompass.models.MealType
import app.chompass.models.Recipe
import app.chompass.models.RecipeIngredient
import app.chompass.services.OpenFoodFactsService
import app.chompass.services.ai.toFoodEntry
import app.chompass.services.grounding.DatabaseSearchResult
import app.chompass.services.grounding.FoodSuggestion
import app.chompass.services.grounding.FoodSuggestionRanker
import app.chompass.ui.components.energyText
import app.chompass.ui.components.pressScale
import app.chompass.ui.theme.AvenType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import app.chompass.ui.components.avenTextFieldColors

/** Most result rows shown inline in the builder (it lives inside the sheet's list). */
private const val MAX_INLINE_RESULTS = 8

/**
 * AvenCals: the recipe builder's single way to add an ingredient. One search
 * field over **every** food — the user's history, saved foods and favorites,
 * the bundled databases and Open Food Facts — ranked exactly like Add Food,
 * plus a barcode scan and a manual-entry fallback. A pick is added at its
 * reference weight; the ingredient row's amount field then takes the grams.
 *
 * [recipes] are offered as sub-recipe ingredients (empty = none); [onPickRecipe]
 * receives them.
 */
@Composable
internal fun IngredientSearchPanel(
    container: AppContainer,
    onAdd: (RecipeIngredient) -> Unit,
    onManualEntry: () -> Unit,
    modifier: Modifier = Modifier,
    recipes: List<Recipe> = emptyList(),
    onPickRecipe: (Recipe) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoodSuggestion>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var resolvingKey by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showScanner by remember { mutableStateOf(false) }

    // History + saved foods + favorites, the same index Add Food ranks.
    val savedIndex by produceState(initialValue = emptyList<SavedFoodIndexEntry>(), container) {
        value = runCatching { container.foodRepository.savedFoodIndex() }.getOrDefault(emptyList())
    }

    suspend fun rank(q: String, database: List<DatabaseSearchResult>): List<FoodSuggestion> =
        withContext(Dispatchers.Default) {
            // A logged recipe also sits in the history under its own name; the
            // ranker would keep that flat snapshot over the recipe itself, so
            // drop it here and offer the (linked) recipe instead.
            val recipeNames = recipes.mapTo(HashSet()) { it.name.trim().lowercase() }
            val saved = if (recipeNames.isEmpty()) savedIndex
            else savedIndex.filterNot { it.template.name.trim().lowercase() in recipeNames }
            FoodSuggestionRanker.rank(q, saved, recipes, database)
        }

    LaunchedEffect(query, savedIndex, recipes) {
        val q = query.trim()
        errorText = null
        if (q.length < 2) {
            results = emptyList()
            searching = false
            searched = false
            return@LaunchedEffect
        }
        results = rank(q, emptyList())
        delay(HomeViewModel.OFFLINE_SEARCH_DEBOUNCE_MS)
        searching = true
        val offline = runCatching { container.foodDatabaseSearch.searchOffline(q) }.getOrDefault(emptyList())
        results = rank(q, offline)
        delay(HomeViewModel.ONLINE_SEARCH_DEBOUNCE_MS - HomeViewModel.OFFLINE_SEARCH_DEBOUNCE_MS)
        val online = withTimeoutOrNull(HomeViewModel.ONLINE_SEARCH_BUDGET_MS) {
            runCatching { container.foodDatabaseSearch.searchOnline(q) }.getOrNull()
        }
        results = rank(q, offline + online?.results.orEmpty())
        searching = false
        searched = true
    }

    fun added(ingredient: RecipeIngredient) {
        onAdd(ingredient)
        query = ""
        results = emptyList()
    }

    fun pick(suggestion: FoodSuggestion) {
        if (resolvingKey != null) return
        errorText = null
        when (suggestion) {
            is FoodSuggestion.SavedFood -> added(RecipeIngredient.fromFoodEntry(suggestion.template))
            is FoodSuggestion.SavedRecipe -> {
                onPickRecipe(suggestion.recipe)
                query = ""
                results = emptyList()
            }
            is FoodSuggestion.DatabaseHit -> {
                resolvingKey = suggestion.key
                scope.launch {
                    runCatching { container.foodDatabaseSearch.toAnalysis(suggestion.result) }
                        .onSuccess { added(RecipeIngredient.fromFoodEntry(it.toFoodEntry(FoodSource.SEARCH, MealType.currentMealId))) }
                        .onFailure { errorText = context.getString(R.string.error_search_food_failed) }
                    resolvingKey = null
                }
            }
        }
    }

    fun lookupBarcode(raw: String) {
        resolvingKey = BARCODE_KEY
        errorText = null
        scope.launch {
            runCatching {
                OpenFoodFactsService.lookupWithImage(
                    raw,
                    container.prefs,
                    photoStore = container.barcodePhotoStore,
                    packs = container.packResolver,
                ).analysis
            }
                .onSuccess { added(RecipeIngredient.fromFoodEntry(it.toFoodEntry(FoodSource.BARCODE, MealType.currentMealId))) }
                .onFailure { errorText = context.getString(R.string.recipe_ingredient_barcode_not_found) }
            resolvingKey = null
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showScanner = true
    }

    fun openScanner() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            showScanner = true
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        IngredientSearchPill(
            value = query,
            onValueChange = { query = it },
            onScan = { openScanner() },
        )

        if (searching || resolvingKey == BARCODE_KEY) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        errorText?.let { SheetErrorLine(it) }

        val shown = results.take(MAX_INLINE_RESULTS)
        if (shown.isEmpty() && searched && !searching) {
            Text(
                stringResource(R.string.saved_meals_no_match),
                style = AvenType.caption,
                color = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = AvenSpace.s4),
            )
        }
        if (shown.isNotEmpty()) {
            // Results in one list card (`.a-list`), each with its ⊕.
            AvenListCard {
                for (suggestion in shown) {
                    key(suggestion.key) {
                        IngredientSuggestionRow(
                            suggestion = suggestion,
                            resolving = resolvingKey == suggestion.key,
                            onClick = { pick(suggestion) },
                        )
                    }
                }
            }
        }

        AvenButton(
            onClick = onManualEntry,
            variant = AvenButtonVariant.Text,
            compact = true,
            hasIcon = true,
        ) {
            Icon(AvenIcons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(AvenSize.iconSm))
            Text(stringResource(R.string.recipe_builder_add_manual), style = AvenType.label)
        }
    }

    if (showScanner) {
        BarcodeScannerSheet(
            onBarcode = { code ->
                // The scanner reports from its analyzer thread: hop to the UI scope.
                scope.launch {
                    showScanner = false
                    lookupBarcode(code)
                }
            },
            onDismiss = { showScanner = false },
        )
    }
}

private const val BARCODE_KEY = "barcode"

/**
 * The ingredient search field (`.a-search`): a 48 pill on
 * `surface-container-high`, `outline` hairline (`primary` 2 while focused),
 * the search glyph, then Clear (once there is text) and the barcode scan.
 */
@Composable
private fun IngredientSearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    onScan: () -> Unit,
) {
    val colors = AvenTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val placeholder = stringResource(R.string.recipe_ingredient_search_placeholder)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = AvenType.bodyLg.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AvenSize.touch)
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outline, CircleShape)
            .semantics { contentDescription = placeholder },
        decorationBox = { innerTextField ->
            Row(
                Modifier.padding(start = SearchPillStart, end = AvenSpace.s4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SearchPillGap),
            ) {
                Icon(
                    AvenIcons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(AvenSize.iconSm),
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    innerTextField()
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = AvenType.bodyLg,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(AvenIcons.Filled.Close, contentDescription = stringResource(R.string.action_clear), tint = colors.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onScan) {
                    Icon(AvenIcons.Filled.QrCodeScanner, contentDescription = stringResource(R.string.recipe_ingredient_scan), tint = colors.primary)
                }
            }
        },
    )
}

/** `.a-search`: 14 before the glass, 10 between its parts. */
private val SearchPillStart = 14.dp
private val SearchPillGap = 10.dp

/**
 * One search result (`.a-srow`): the 44 thumbnail, the name and a muted
 * « kcal · source » caption, then the ⊕ (`add_circle` 26 `primary`, 48
 * target) that adds it; the whole row adds too.
 */
@Composable
private fun IngredientSuggestionRow(
    suggestion: FoodSuggestion,
    resolving: Boolean,
    onClick: () -> Unit,
) {
    val colors = AvenTheme.colors
    val addLabel = stringResource(R.string.cd_quick_add_food, suggestion.name)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = AvenSize.rowSuggestion)
            .clickable(onClickLabel = addLabel, role = Role.Button, onClick = onClick)
            .padding(start = AvenSpace.s12, end = AvenSpace.s4, top = AvenSpace.s8, bottom = AvenSpace.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
    ) {
        SuggestionThumbnail(suggestion)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
            Text(
                suggestion.name,
                style = AvenType.body,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(energyText(suggestionCalories(suggestion)), suggestionSubtitle(suggestion))
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = AvenType.caption.tabular(),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.size(AvenSize.touch), contentAlignment = Alignment.Center) {
            if (resolving) {
                CircularProgressIndicator(Modifier.size(AvenSize.iconSm), strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = addLabel }) {
                    Icon(
                        AvenIcons.Filled.AddCircle,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(QuickAddIcon),
                    )
                }
            }
        }
    }
}
