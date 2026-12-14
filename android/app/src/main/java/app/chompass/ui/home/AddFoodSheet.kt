package app.chompass.ui.home

import app.chompass.models.LabelReaderMode
import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import app.chompass.R
import app.chompass.services.grounding.FoodSuggestion
import app.chompass.services.grounding.GroundedEntryFeature
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.AvenInlineSnackbar
import app.chompass.ui.components.AvenSheetBody
import app.chompass.ui.components.ChompassBottomSheet
import app.chompass.ui.components.ChompassSheetDefaults
import app.chompass.ui.components.rememberChompassSheetState
import app.chompass.ui.theme.AvenSpace

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodSheet(
    onPhoto: (String) -> Unit,
    onNote: () -> Unit,
    onSavedMeals: () -> Unit,
    /** AvenCals: Recipes tab actions — start a new recipe / open the recipe list. */
    onNewRecipe: () -> Unit = {},
    onManageRecipes: () -> Unit = {},
    onVoice: () -> Unit,
    onBarcode: () -> Unit,
    onManual: () -> Unit,
    onCopyFromDay: () -> Unit,
    onReadLabel: (LabelReaderMode) -> Unit = {},
    /** The label reading listed first in « Voir plus » (Réglages › Aliments et saisie). */
    labelReaderFirst: LabelReaderMode = LabelReaderMode.LOCAL,
    onManualActive: () -> Unit = {},
    onGrounded: () -> Unit = {},
    onQueue: () -> Unit = {},
    queuePendingCount: Int = 0,
    onDismiss: () -> Unit,
    aiFeaturesEnabled: Boolean = true,
    barcodeEnabled: Boolean = true,
    savedTab: SavedTab = SavedTab.RECENTS,
    savedRows: List<FoodSuggestion> = emptyList(),
    onSavedTabChange: (SavedTab) -> Unit = {},
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    suggestions: List<FoodSuggestion> = emptyList(),
    suggestionsNetworkPending: Boolean = false,
    suggestionsNetworkUnreachable: Boolean = false,
    suggestionsNetworkEmpty: Boolean = false,
    packagedSearchEnabled: Boolean = false,
    onPackagedSearchChange: (Boolean) -> Unit = {},
    onOpenFoodSettings: () -> Unit = {},
    /** Row tap: review the suggestion before logging it. */
    onReviewSuggestion: (FoodSuggestion) -> Unit = {},
    /**
     * The row's ⊕: log the suggestion at once. `onAdded` receives the meal it
     * landed in, for the sheet's confirmation snackbar.
     */
    onQuickAddSuggestion: (FoodSuggestion, onAdded: (mealId: String) -> Unit) -> Unit = { _, _ -> },
    /** Meal planning mode: saved suggestion rows carry a Plan action. */
    planningMode: Boolean = false,
    onPlanSuggestion: (FoodSuggestion) -> Unit = {},
    /** Plan week canvas (meal planning mode only). */
    onPlanWeek: () -> Unit = {},
    onAnalyzeQuery: (String) -> Unit = {},
) {
    // Two anchors, and a content height that never changes. The sheet animates
    // its own offset between them (expand/partialExpand), which is the only
    // motion M3 actually animates: anchors are derived from content size and
    // settled to, so growing the body made the sheet lag the content and then
    // snap at the end of the tween. The top corners stay at 28 at every
    // anchor (`.a-sheet`), the expanded one included.
    val sheetState = rememberChompassSheetState(skipPartiallyExpanded = false)
    ChompassBottomSheet(
        onDismiss = onDismiss,
        sheetState = sheetState,
        // Codeberg #6: this sheet's content pads itself with imePadding, so
        // the default chrome insets feed the M3 feedback loop — consumeWindowInsets(0,0,0,max(0,offset))
        // changes as the sheet moves, which re-pads the content, which
        // re-measures it, which moves the anchors and re-bases the offset. That
        // is what made the grow-on-scroll expansion snap instead of glide.
        // Every other self-padding sheet here zeroes these for the same reason.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        AddFoodSheetContent(
            autoFocusQuery = true,
            sheetState = sheetState,
            onCancel = onDismiss,
            onPhoto = { onDismiss(); onPhoto(query) },
            onNote = { onDismiss(); onNote() },
            onSavedMeals = { onDismiss(); onSavedMeals() },
            onNewRecipe = { onDismiss(); onNewRecipe() },
            onManageRecipes = { onDismiss(); onManageRecipes() },
            onVoice = { onDismiss(); onVoice() },
            onBarcode = { onDismiss(); onBarcode() },
            onManual = { onDismiss(); onManual() },
            onCopyFromDay = { onDismiss(); onCopyFromDay() },
            onReadLabel = { mode -> onDismiss(); onReadLabel(mode) },
            labelReaderFirst = labelReaderFirst,
            onManualActive = { onDismiss(); onManualActive() },
            onGrounded = { onDismiss(); onGrounded() },
            onQueue = { onDismiss(); onQueue() },
            queuePendingCount = queuePendingCount,
            aiFeaturesEnabled = aiFeaturesEnabled,
            barcodeEnabled = barcodeEnabled,
            savedTab = savedTab,
            savedRows = savedRows,
            // Switching tabs stays in the sheet, like typing does.
            onSavedTabChange = onSavedTabChange,
            // Typing must not close the sheet — unlike every other callback
            // here, this one is not an action that leaves for a destination.
            query = query,
            onQueryChange = onQueryChange,
            suggestions = suggestions,
            suggestionsNetworkPending = suggestionsNetworkPending,
            suggestionsNetworkUnreachable = suggestionsNetworkUnreachable,
            suggestionsNetworkEmpty = suggestionsNetworkEmpty,
            packagedSearchEnabled = packagedSearchEnabled,
            // Toggling the opt-in re-runs the search; it must not dismiss.
            onPackagedSearchChange = onPackagedSearchChange,
            // Leaves for a destination like every callback above, so it
            // dismisses first: a sheet left open behind the settings screen is
            // recomposed the moment a back gesture starts bringing Home back,
            // and its window taking focus cancels that gesture. The user then
            // sees the sheet flash up and the settings screen stay put.
            onOpenFoodSettings = { onDismiss(); onOpenFoodSettings() },
            onReviewSuggestion = { s -> onDismiss(); onReviewSuggestion(s) },
            // The ⊕ adds and stays: the sheet keeps its query and says so.
            onQuickAddSuggestion = onQuickAddSuggestion,
            planningMode = planningMode,
            onPlanSuggestion = { s -> onDismiss(); onPlanSuggestion(s) },
            onPlanWeek = { onDismiss(); onPlanWeek() },
            onAnalyzeQuery = { text -> onDismiss(); onAnalyzeQuery(text) },
        )
    }
}

/** Sheet body without ModalBottomSheet — used for JVM screenshot capture. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AddFoodSheetContent(
    /** Non-null lets the results pane expand the sheet itself. */
    sheetState: SheetState? = null,
    /**
     * Fixed pane height for hosts that wrap their content instead of bounding
     * it — the release screenshot harness draws this body in a plain Surface,
     * where filling the height would stretch it over the whole screen and a
     * weighted child has no remainder to divide.
     */
    fixedPaneHeight: Dp? = null,
    /** « Annuler » of the header bar: closes the sheet. */
    onCancel: () -> Unit = {},
    onPhoto: () -> Unit = {},
    onNote: () -> Unit = {},
    onSavedMeals: () -> Unit = {},
    onNewRecipe: () -> Unit = {},
    onManageRecipes: () -> Unit = {},
    onVoice: () -> Unit = {},
    onBarcode: () -> Unit = {},
    onManual: () -> Unit = {},
    onCopyFromDay: () -> Unit = {},
    onReadLabel: (LabelReaderMode) -> Unit = {},
    /** The label reading listed first in « Voir plus » (Réglages › Aliments et saisie). */
    labelReaderFirst: LabelReaderMode = LabelReaderMode.LOCAL,
    onManualActive: () -> Unit = {},
    onGrounded: () -> Unit = {},
    /** Codeberg #53: open the analysis queue (pending badge in the label). */
    onQueue: () -> Unit = {},
    queuePendingCount: Int = 0,
    /** Codeberg #20 phase 2: false hides the AI logging tiles (photo/note/voice);
     *  barcode, search, manual, recents and copy-from-day all stay. */
    aiFeaturesEnabled: Boolean = true,
    barcodeEnabled: Boolean = true,
    savedTab: SavedTab = SavedTab.RECENTS,
    savedRows: List<FoodSuggestion> = emptyList(),
    onSavedTabChange: (SavedTab) -> Unit = {},
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    suggestions: List<FoodSuggestion> = emptyList(),
    suggestionsNetworkPending: Boolean = false,
    suggestionsNetworkUnreachable: Boolean = false,
    suggestionsNetworkEmpty: Boolean = false,
    packagedSearchEnabled: Boolean = false,
    onPackagedSearchChange: (Boolean) -> Unit = {},
    onOpenFoodSettings: () -> Unit = {},
    /** Row tap: review the suggestion before logging it. */
    onReviewSuggestion: (FoodSuggestion) -> Unit = {},
    /**
     * The row's ⊕: log the suggestion at once. `onAdded` receives the meal it
     * landed in, for the sheet's confirmation snackbar.
     */
    onQuickAddSuggestion: (FoodSuggestion, onAdded: (mealId: String) -> Unit) -> Unit = { _, _ -> },
    /** Meal planning mode: saved suggestion rows carry a Plan action. */
    planningMode: Boolean = false,
    onPlanSuggestion: (FoodSuggestion) -> Unit = {},
    /** Plan week canvas (meal planning mode only). */
    onPlanWeek: () -> Unit = {},
    onAnalyzeQuery: (String) -> Unit = {},
    autoFocusQuery: Boolean = false,
) {
    val searching = query.isNotBlank()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissKeyboard = {
        focusManager.clearFocus()
        keyboard?.hide()
        Unit
    }
    val queryFocus = remember { FocusRequester() }
    // Modal open: arrive tall with the field focused and the keyboard up.
    // The expand waits out the sheet's own entrance settle to the partial
    // anchor first — racing it head-on gets overridden by that settle — then
    // animates past it. Keyboard dismissal returns to the user (back gesture
    // or the field).
    LaunchedEffect(autoFocusQuery) {
        if (!autoFocusQuery) return@LaunchedEffect
        queryFocus.requestFocus()
        keyboard?.show()
        delay(250)
        sheetState?.expand()
    }
    // The ⊕ confirmation (SuggestionRow « Ajouté »): the sheet stays open, so
    // the snackbar is drawn inside it; a new add restarts the 3 s.
    var quickAdded by remember { mutableStateOf<QuickAddAck?>(null) }
    LaunchedEffect(quickAdded) {
        if (quickAdded != null) {
            delay(QUICK_ADD_SNACK_MS)
            quickAdded = null
        }
    }
    var quickAddCount by remember { mutableStateOf(0) }
    val quickAdd: (FoodSuggestion) -> Unit = { suggestion ->
        onQuickAddSuggestion(suggestion) { mealId ->
            quickAddCount += 1
            quickAdded = QuickAddAck(mealId, quickAddCount)
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            // Constant height, so the sheet's anchors are computed once and
            // never move. Everything inside divides this space up; nothing
            // changes the total.
            .then(if (fixedPaneHeight == null) Modifier.fillMaxHeight() else Modifier)
            // No bottom padding and no navigationBarsPadding: the content runs
            // to the bottom edge and draws under the system navigation bar, so
            // the pane is never shortened by a margin the user cannot see past.
            // The breathing room lives at the end of the scrolling content
            // instead (ADD_FOOD_BOTTOM_SPACE), where it is only reached by
            // scrolling all the way down. imePadding stays, because the
            // keyboard must not cover the field it is typing into.
            .imePadding(),
    ) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (fixedPaneHeight == null) Modifier.fillMaxHeight() else Modifier),
    ) {
        // `.a-stb`: « Annuler », the title, and a 48 spacer (E7).
        SheetReviewToolbar(
            title = stringResource(R.string.add_food_sheet_title),
            onCancel = onCancel,
        )
        // `.a-sbody`: 20 on the sides, 8 on top, 16 between the blocks.
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (fixedPaneHeight == null) Modifier.weight(1f) else Modifier)
                .padding(
                    start = AvenSheetBody.horizontal,
                    end = AvenSheetBody.horizontal,
                    top = AvenSheetBody.top,
                ),
            verticalArrangement = AvenSheetBody.arrangement,
        ) {
        // E11 (decided in the design system): no Trackers pill and no
        // quick-log zone here. Water, nicotine and caffeine quick-log from the
        // history sheet their Home card opens; fasting starts and stops on its
        // Home card.
        AddFoodQueryRow(
            query = query,
            onQueryChange = onQueryChange,
            fieldModifier = Modifier.focusRequester(queryFocus),
            onPhoto = onPhoto,
            onVoice = onVoice,
            onBarcode = onBarcode,
            onAnalyze = onAnalyzeQuery,
            onNote = onNote,
            onSavedMeals = onSavedMeals,
            onManual = onManual,
            onCopyFromDay = onCopyFromDay,
            onReadLabel = onReadLabel,
            labelReaderFirst = labelReaderFirst,
            onManualActive = onManualActive,
            onQueue = onQueue,
            onGrounded = onGrounded,
            queuePendingCount = queuePendingCount,
            groundedEnabled = GroundedEntryFeature.ENABLED,
            planningMode = planningMode,
            onPlanWeek = onPlanWeek,
            aiFeaturesEnabled = aiFeaturesEnabled,
            barcodeEnabled = barcodeEnabled,
            showTools = !searching,
        )

        // The tabs make way while a query is typed, like the tools (prototype
        // `addSheet`). The results pane takes the height they give up (it is
        // the weighted child), so the sheet itself does not resize when a
        // query starts — only the split inside it changes.
        if (!searching) {
            SegmentedTabs(
                selected = savedTab,
                // The tabs are a "show me what I already have" gesture; the
                // keyboard has nothing left to contribute once it is made.
                onSelect = { tab -> dismissKeyboard(); onSavedTabChange(tab) },
            )
        }

        // AvenCals: the Recipes tab is the direct way in — create a recipe or
        // open the full list (edit / duplicate / delete) right from here.
        if (!searching && savedTab == SavedTab.RECIPES) {
            // Centred under the tabs, like the tabs themselves.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvenButton(
                    text = stringResource(R.string.recipe_new),
                    onClick = { dismissKeyboard(); onNewRecipe() },
                    variant = AvenButtonVariant.Tonal,
                    compact = true,
                    icon = AvenIcons.Filled.Add,
                )
                AvenButton(
                    text = stringResource(R.string.recipe_manage),
                    onClick = { dismissKeyboard(); onManageRecipes() },
                    variant = AvenButtonVariant.Text,
                    compact = true,
                )
            }
        }

        // One pane, two data sources, one reserved height. Showing the saved
        // meals here rather than a shorter hub means the sheet is already the
        // size the search results need, so the first keystroke swaps the rows
        // without resizing the sheet and shoving the input field upward.
        AddFoodSuggestionList(
            suggestions = if (searching) suggestions else savedRows,
            networkPending = suggestionsNetworkPending,
            networkUnreachable = suggestionsNetworkUnreachable,
            networkEmpty = suggestionsNetworkEmpty,
            searching = searching,
            // The query itself, not just "searching": every edit re-parks the
            // list at the top, and each one has to disarm the grow-on-scroll
            // gesture or it reads that as the user collapsing the sheet. The
            // opt-in rides along for a narrower reason: switching it off takes
            // rows away, and a list that loses enough of them clamps its own
            // scroll back toward the top. That clamp is not the user asking for
            // the sheet back either.
            listIdentity = if (searching) query to packagedSearchEnabled else savedTab,
            sheetState = sheetState,
            packagedSearchEnabled = packagedSearchEnabled,
            onPackagedSearchChange = onPackagedSearchChange,
            onOpenFoodSettings = onOpenFoodSettings,
            bottomSpace = ADD_FOOD_BOTTOM_SPACE,
            // Takes the space the fixed-height rows above and below leave over.
            modifier = if (fixedPaneHeight == null) {
                Modifier.weight(1f)
            } else {
                Modifier.height(fixedPaneHeight)
            },
            onReview = onReviewSuggestion,
            onQuickAdd = quickAdd,
            planningMode = planningMode,
            onPlanSuggestion = onPlanSuggestion,
        )
        }
    }
        // Bottom of the sheet, centred: the ⊕ confirmation, then « Terminer ».
        // The ⊕ adds and keeps the sheet open, so after one or more adds the
        // way out is « Terminer », not « Annuler » (nothing is undone). It
        // steps aside while the keyboard is up, where it would sit on the rows.
        val imeVisible = WindowInsets.isImeVisible
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(AvenSpace.s16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        ) {
            quickAdded?.let { ack ->
                AvenInlineSnackbar(
                    message = stringResource(R.string.add_food_quick_added, mealLabel(ack.mealId)),
                    icon = AvenIcons.Filled.CheckCircle,
                )
            }
            if (!imeVisible) {
                AvenButton(
                    text = stringResource(R.string.add_food_done),
                    onClick = { dismissKeyboard(); onCancel() },
                )
            }
        }
    }
}

/** What the ⊕ just added, for the sheet's snackbar ([count] restarts its timer). */
private data class QuickAddAck(val mealId: String, val count: Int)

/** How long the ⊕ confirmation stays (snackbar, 3 s). */
private const val QUICK_ADD_SNACK_MS = 3_000L

/**
 * Breathing room below the last row of whichever part of the sheet scrolls.
 * The sheet draws under the system navigation bar and « Terminer » floats over
 * its bottom, so this is what keeps the final row clear of both — but only once
 * the user has scrolled that far, rather than costing the pane the same height
 * at every scroll position. 60 for the bar, plus the 48 button and its 16.
 */
private val ADD_FOOD_BOTTOM_SPACE = 124.dp

/** Home with a static add-food sheet overlay for release screenshots (no ModalBottomSheet). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeAddFoodScreenshotContent(
    ui: HomeUiState,
    weekStartsOnMonday: Boolean = true,
    savedRows: List<FoodSuggestion> = emptyList(),
    /** Screenshot host wraps its content, so the pane needs a concrete height. */
    fixedPaneHeight: Dp = 320.dp,
    /** Non-blank renders the search state instead of the zero-query tabs. */
    query: String = "",
    suggestions: List<FoodSuggestion> = emptyList(),
    /** Renders the packaged-products toggle in its on state. */
    packagedSearchEnabled: Boolean = false,
) {
    Box(Modifier.fillMaxSize()) {
        HomeScreenPreviewContent(ui = ui, weekStartsOnMonday = weekStartsOnMonday)
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f))
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = ChompassSheetDefaults.containerColor,
        ) {
            AddFoodSheetContent(
                savedRows = savedRows,
                fixedPaneHeight = fixedPaneHeight,
                query = query,
                suggestions = suggestions,
                packagedSearchEnabled = packagedSearchEnabled,
            )
        }
    }
}
