package app.chompass.ui.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import app.chompass.services.grounding.GroundedEntryFeature
import app.chompass.ui.components.pressScale
import app.chompass.ui.theme.AppMotion
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import app.chompass.R
import app.chompass.services.grounding.FoodSuggestion

import app.chompass.ui.components.ChompassBottomSheet
import app.chompass.ui.components.ChompassSheetCornerRadius
import app.chompass.ui.components.rememberChompassSheetState
import androidx.compose.ui.text.style.TextOverflow
import app.chompass.ui.components.ChompassSheetDefaults
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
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
    onPickSuggestion: (FoodSuggestion) -> Unit = {},
    onReviewSuggestion: (FoodSuggestion) -> Unit = {},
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
    // snap at the end of the tween.
    val sheetState = rememberChompassSheetState(skipPartiallyExpanded = false)
    // At the expanded anchor the sheet covers the screen, and rounded top
    // corners then have nothing to sit against — they cut two notches out of
    // the display's own corners. Flatten them as it settles there so the sheet
    // reads as a screen, and round them back on the way down. Keyed on
    // targetValue, so the corners travel with the sheet instead of squaring off
    // after it has already landed.
    val topCornerRadius by animateDpAsState(
        targetValue = if (sheetState.targetValue == SheetValue.Expanded) 0.dp else ChompassSheetCornerRadius,
        animationSpec = tween(AppMotion.TweenDefaultMs),
        label = "addFoodSheetCorner",
    )
    ChompassBottomSheet(
        onDismiss = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = topCornerRadius, topEnd = topCornerRadius),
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
            onPhoto = { onDismiss(); onPhoto(query) },
            onNote = { onDismiss(); onNote() },
            onSavedMeals = { onDismiss(); onSavedMeals() },
            onNewRecipe = { onDismiss(); onNewRecipe() },
            onManageRecipes = { onDismiss(); onManageRecipes() },
            onVoice = { onDismiss(); onVoice() },
            onBarcode = { onDismiss(); onBarcode() },
            onManual = { onDismiss(); onManual() },
            onCopyFromDay = { onDismiss(); onCopyFromDay() },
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
            onPickSuggestion = { s -> onDismiss(); onPickSuggestion(s) },
            onReviewSuggestion = { s -> onDismiss(); onReviewSuggestion(s) },
            planningMode = planningMode,
            onPlanSuggestion = { s -> onDismiss(); onPlanSuggestion(s) },
            onPlanWeek = { onDismiss(); onPlanWeek() },
            onAnalyzeQuery = { text -> onDismiss(); onAnalyzeQuery(text) },
        )
    }
}

/** Sheet body without ModalBottomSheet — used for JVM screenshot capture. */
@OptIn(ExperimentalMaterial3Api::class)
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
    onPhoto: () -> Unit = {},
    onNote: () -> Unit = {},
    onSavedMeals: () -> Unit = {},
    onNewRecipe: () -> Unit = {},
    onManageRecipes: () -> Unit = {},
    onVoice: () -> Unit = {},
    onBarcode: () -> Unit = {},
    onManual: () -> Unit = {},
    onCopyFromDay: () -> Unit = {},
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
    onPickSuggestion: (FoodSuggestion) -> Unit = {},
    onReviewSuggestion: (FoodSuggestion) -> Unit = {},
    /** Meal planning mode: saved suggestion rows carry a Plan action. */
    planningMode: Boolean = false,
    onPlanSuggestion: (FoodSuggestion) -> Unit = {},
    /** Plan week canvas (meal planning mode only). */
    onPlanWeek: () -> Unit = {},
    onAnalyzeQuery: (String) -> Unit = {},
    autoFocusQuery: Boolean = false,
) {
    val searching = query.isNotBlank()
    val scope = rememberCoroutineScope()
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
    val expandLabel = stringResource(R.string.home_view_more)
    Column(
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
            .imePadding()
            .padding(horizontal = AvenSpace.s16)
            .padding(top = AvenSpace.s4)
    ) {
        Text(
            stringResource(R.string.add_food_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(AvenSpace.s12))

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
            onManualActive = onManualActive,
            onQueue = onQueue,
            onGrounded = onGrounded,
            queuePendingCount = queuePendingCount,
            groundedEnabled = GroundedEntryFeature.ENABLED,
            planningMode = planningMode,
            onPlanWeek = onPlanWeek,
            aiFeaturesEnabled = aiFeaturesEnabled,
            barcodeEnabled = barcodeEnabled,
        )

        // The tabs' slot out of search. In search it keeps only enough height
        // to stay a tap target, because the band has nothing to say any more:
        // the "still searching" signal moved into the database section's own
        // label, down in the results, and so did the packaged-products opt-in.
        // The results pane takes the height this gives up (it is the weighted
        // child), so the sheet itself does not resize when a query starts —
        // only the split inside it changes.
        //
        // It swallows the spacers that used to sit either side of it so the
        // whole strip between the tool pills and the results is one target:
        // tapping it expands the sheet. Children with their own click handler
        // (the tabs) win, so only the dead space around them expands.
        val src = remember { MutableInteractionSource() }
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (searching) 16.dp else 64.dp)
                .pressScale(src, enabled = sheetState != null)
                .clickable(
                    interactionSource = src,
                    indication = null,
                    enabled = sheetState != null,
                    onClickLabel = expandLabel,
                    role = Role.Button,
                ) {
                    scope.launch { runCatching { sheetState?.expand() } }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (!searching) {
                SegmentedTabs(
                    selected = savedTab,
                    // The tabs are a "show me what I already have" gesture; the
                    // keyboard has nothing left to contribute once it is made.
                    onSelect = { tab -> dismissKeyboard(); onSavedTabChange(tab) },
                )
            }
        }

        // AvenCals: the Recipes tab is the direct way in — create a recipe or
        // open the full list (edit / duplicate / delete) right from here.
        if (!searching && savedTab == SavedTab.RECIPES) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = AvenSpace.s8),
                horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvenButton(
                    text = stringResource(R.string.recipe_new),
                    onClick = { dismissKeyboard(); onNewRecipe() },
                    variant = AvenButtonVariant.Tonal,
                    compact = true,
                    icon = Icons.Filled.Add,
                )
                AvenButton(
                    text = stringResource(R.string.recipe_manage),
                    onClick = { dismissKeyboard(); onManageRecipes() },
                    variant = AvenButtonVariant.Text,
                    compact = true,
                )
            }
        }

        // The list is the bottom-most element now, so it always carries the
        // trailing space.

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
            onPick = onPickSuggestion,
            onReview = onReviewSuggestion,
            planningMode = planningMode,
            onPlanSuggestion = onPlanSuggestion,
        )

    }
}

/**
 * Breathing room below the last row of whichever part of the sheet scrolls.
 * The sheet draws under the system navigation bar, so this is what keeps the
 * final row clear of it — but only once the user has scrolled that far, rather
 * than costing the pane the same height at every scroll position.
 */
private val ADD_FOOD_BOTTOM_SPACE = 60.dp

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
