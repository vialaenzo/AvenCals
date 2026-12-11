package app.chompass.ui.home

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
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

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.recipe_ingredient_search_placeholder)) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                    IconButton(onClick = { openScanner() }) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = stringResource(R.string.recipe_ingredient_scan))
                    }
                }
            },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
            colors = avenTextFieldColors(),
        )

        if (searching || resolvingKey == BARCODE_KEY) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        errorText?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = AvenType.body)
        }

        val shown = results.take(MAX_INLINE_RESULTS)
        if (shown.isEmpty() && searched && !searching) {
            Text(
                stringResource(R.string.saved_meals_no_match),
                style = AvenType.body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        for (suggestion in shown) {
            IngredientSuggestionRow(
                suggestion = suggestion,
                resolving = resolvingKey == suggestion.key,
                onClick = { pick(suggestion) },
            )
        }

        TextButton(onClick = onManualEntry) {
            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                stringResource(R.string.recipe_builder_add_manual),
                modifier = Modifier.padding(start = 6.dp),
            )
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

@Composable
private fun IngredientSuggestionRow(
    suggestion: FoodSuggestion,
    resolving: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .pressScale(interaction)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                suggestion.name,
                style = AvenType.numSm,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                suggestionSubtitle(suggestion),
                style = AvenType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (resolving) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
            Text(
                energyText(suggestionCalories(suggestion)),
                style = AvenType.body,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
