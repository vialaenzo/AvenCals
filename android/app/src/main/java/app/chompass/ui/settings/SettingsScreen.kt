package app.chompass.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.LocalBackdropHaze
import app.chompass.ui.components.hazeGlassFill
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.navigation.BottomNavScrollPadding
import app.chompass.ui.navigation.ChompassRoutes
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.CapsuleShape

@Composable
fun SettingsScreen(container: AppContainer, nav: NavHostController) {
    val vm: SettingsViewModel = rememberSettingsViewModel(container, nav)
    val ui by vm.ui.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(AvenSpace.s16),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s16),
        ) {
            Text(
                stringResource(R.string.nav_settings),
                style = AvenType.titleScreen,
                color = AvenTheme.colors.onSurface,
            )

            SettingsSearchField(
                query = query,
                onQueryChange = { query = it },
            )

            if (query.isBlank()) {
                if (ui.suggestions.isNotEmpty()) {
                    SuggestionsCard(
                        suggestions = ui.suggestions,
                        onAction = { nav.navigate(it.targetRoute) },
                        onDismiss = vm::dismissSuggestion,
                    )
                }
                SettingsHubLists(onNavigate = { nav.navigate(it) })
            } else {
                SettingsSearchResults(query = query, nav = nav)
            }
            Spacer(Modifier.height(BottomNavScrollPadding))
        }
    }
}

/**
 * The two hub lists of the design v3 mockup (`settings()`): every settings
 * group as an `.a-srow` (bubble, title, summary, chevron), then About,
 * Support and Privacy in a second list 16 below.
 */
@Composable
internal fun SettingsHubLists(onNavigate: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s16)) {
        AvenListCard {
            SettingsHubRow(
                label = stringResource(R.string.settings_section_personal),
                summary = stringResource(R.string.settings_group_personal_summary),
                icon = AvenIcons.Outlined.Person,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_PERSONAL) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_section_goals),
                summary = stringResource(R.string.settings_group_goals_summary),
                icon = AvenIcons.Outlined.Flag,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_GOALS) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_section_nutrition_targets),
                summary = stringResource(R.string.settings_section_nutrition_targets_summary),
                icon = AvenIcons.Outlined.LocalFireDepartment,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_NUTRITION_TARGETS) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_group_food),
                summary = stringResource(R.string.settings_group_food_summary),
                icon = AvenIcons.Outlined.Restaurant,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_FOOD) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_group_app_display),
                summary = stringResource(R.string.settings_group_app_summary),
                icon = AvenIcons.Outlined.Palette,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_APP) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_group_trackers),
                summary = stringResource(R.string.settings_group_trackers_summary),
                icon = AvenIcons.Outlined.Notifications,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_TRACKERS) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_group_ai),
                summary = stringResource(R.string.settings_section_ai_summary),
                icon = AvenIcons.Outlined.AutoAwesome,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_AI) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_section_speech),
                summary = stringResource(R.string.settings_section_speech_summary),
                icon = AvenIcons.Outlined.Mic,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_SPEECH) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_section_health),
                summary = stringResource(R.string.settings_section_health_summary),
                icon = AvenIcons.Outlined.Favorite,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_HEALTH) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_group_data),
                summary = stringResource(R.string.settings_group_data_summary),
                icon = AvenIcons.Outlined.Cloud,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_DATA) },
            )
        }

        AvenListCard {
            SettingsHubRow(
                label = stringResource(R.string.nav_about),
                summary = stringResource(R.string.settings_about_summary),
                icon = AvenIcons.Outlined.Info,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_ABOUT) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_group_support),
                summary = stringResource(R.string.settings_group_support_summary),
                icon = AvenIcons.AutoMirrored.Filled.HelpOutline,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_SUPPORT) },
            )
            SettingsHubRow(
                label = stringResource(R.string.settings_group_legal),
                summary = stringResource(R.string.settings_group_legal_summary),
                icon = AvenIcons.Outlined.Shield,
                onClick = { onNavigate(ChompassRoutes.SETTINGS_LEGAL) },
            )
        }
    }
}

/**
 * Search pill (`.a-search` on `glass-menu`, prototype `settings()`): 48 high,
 * 1 `outline` border, frosted over the ambient field when glass is on; 20
 * magnifier in `on-surface-variant`, `body-lg` text, inline clear button.
 */
@Composable
internal fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val colors = AvenTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .height(AvenSize.touch)
            .hazeGlassFill(colors.glassMenu, CapsuleShape, LocalBackdropHaze.current)
            .border(SearchBorder, colors.outline, CapsuleShape)
            .padding(start = SearchPaddingStart, end = AvenSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SearchGap),
    ) {
        Icon(
            AvenIcons.Outlined.Search,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(AvenSize.iconSm),
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = AvenType.bodyLg.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
        ) {
            if (query.isEmpty()) {
                Text(
                    stringResource(R.string.settings_search_hint),
                    style = AvenType.bodyLg,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            it()
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(SearchActionSize),
            ) {
                Icon(
                    AvenIcons.Filled.Close,
                    contentDescription = stringResource(R.string.action_clear),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(AvenSize.iconSm),
                )
            }
        }
    }
}

/** `.a-search`: 1 border, 14 before the magnifier, 10 between items, 40 action. */
private val SearchBorder = 1.dp
private val SearchPaddingStart = 14.dp
private val SearchGap = 10.dp
private val SearchActionSize = 40.dp

/** Offline index match against [query]; each result shows its group as context. */
@Composable
private fun SettingsSearchResults(query: String, nav: NavHostController) {
    // F perf (device walk 2026-08-24): fold the whole index once per locale
    // ([resolveSettingsIndex]); per-keystroke matching then folds the query
    // exactly once and scans, instead of re-folding labels/keywords and the
    // query for every entry on every recomposition.
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0]
    val context = LocalContext.current
    val foldedIndex = remember(locale, context) { resolveSettingsIndex(context) }
    val foldedQuery = settingsSearchFold(query)
    val matched = remember(query, foldedIndex) {
        buildList {
            for (folded in foldedIndex) {
                if (settingsSearchMatchesFolded(folded, foldedQuery)) {
                    add(folded.entry to folded.label)
                }
            }
        }
    }
    if (matched.isEmpty()) {
        Text(
            stringResource(R.string.settings_search_empty),
            style = AvenType.body,
            color = AvenTheme.colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AvenSpace.s4),
        )
        return
    }
    AvenListCard {
        matched.forEach { (entry, label) ->
            SettingsHubRow(
                label = label,
                summary = stringResource(entry.groupRes),
                icon = entry.icon,
                onClick = { nav.navigate(entry.route) },
            )
        }
    }
}

/**
 * Dismissible hub list proposing beneficial-but-optional setups (max 3 rows),
 * Android-only: a caption heading over an `.a-list` whose rows carry the
 * action as a text button and a dismiss ✕.
 */
@Composable
private fun SuggestionsCard(
    suggestions: List<SettingsSuggestion>,
    onAction: (SettingsSuggestion) -> Unit,
    onDismiss: (String) -> Unit,
) {
    Column {
        SettingsSectionLabel(stringResource(R.string.settings_suggestions))
        AvenListCard {
            suggestions.forEach { suggestion ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = SuggestionRowMinHeight)
                        .padding(start = AvenSpace.s16, end = AvenSpace.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        suggestion.title,
                        modifier = Modifier.weight(1f),
                        style = AvenType.body,
                        color = AvenTheme.colors.onSurface,
                    )
                    TextButton(onClick = { onAction(suggestion) }) {
                        Text(
                            suggestion.actionLabel,
                            style = AvenType.label,
                            color = AvenTheme.colors.primary,
                        )
                    }
                    IconButton(onClick = { onDismiss(suggestion.id) }) {
                        Icon(
                            AvenIcons.Filled.Close,
                            contentDescription = stringResource(R.string.settings_suggestions_dismiss),
                            tint = AvenTheme.colors.onSurfaceVariant,
                            modifier = Modifier.size(AvenSize.iconXs),
                        )
                    }
                }
            }
        }
    }
}

/** `.a-srow` minimum height. */
private val SuggestionRowMinHeight = 56.dp
