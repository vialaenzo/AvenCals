package app.chompass.ui.home

import app.chompass.models.LabelReaderMode
import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import app.chompass.ui.components.AvenBubble
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.components.MacroLetters
import app.chompass.ui.components.avenListCardItem
import app.chompass.ui.theme.AvenCardShape
import app.chompass.ui.theme.tabular
import kotlinx.coroutines.delay
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import app.chompass.ui.components.pressScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import app.chompass.ui.components.avenFocusRing
import app.chompass.ui.components.segmentWidths
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.CapsuleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SheetState
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import app.chompass.R
import app.chompass.models.NutrientSourceKind
import app.chompass.services.grounding.DatabaseSearchResult
import app.chompass.services.grounding.FoodSuggestion
import app.chompass.services.grounding.SuggestionKind
import app.chompass.ui.components.ChompassSheetLazyColumn
import app.chompass.ui.components.energyText
import app.chompass.ui.components.gramsText
import app.chompass.ui.theme.AvenType
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The Add Food sheet's single input: one field over the user's saved foods and
 * the bundled/remote food databases, with the capture tools beside it. Replaces
 * the tile grid that made the user choose a tool before saying what they ate.
 */
@Composable
internal fun AddFoodQueryRow(
    /** Meal planning mode: opens the week planner from the More menu. */
    planningMode: Boolean = false,
    onPlanWeek: () -> Unit = {},
    query: String,
    onQueryChange: (String) -> Unit,
    onPhoto: () -> Unit,
    onVoice: () -> Unit,
    onBarcode: () -> Unit,
    onAnalyze: (String) -> Unit,
    onNote: () -> Unit,
    onSavedMeals: () -> Unit,
    onManual: () -> Unit,
    onCopyFromDay: () -> Unit,
    /** Nutrition label read on the phone (Tesseract), no AI. */
    onReadLabel: (LabelReaderMode) -> Unit = {},
    /** The label reading listed first in « Voir plus » (Réglages › Aliments et saisie). */
    labelReaderFirst: LabelReaderMode = LabelReaderMode.LOCAL,
    onManualActive: () -> Unit,
    onQueue: () -> Unit,
    onGrounded: () -> Unit,
    queuePendingCount: Int,
    groundedEnabled: Boolean,
    aiFeaturesEnabled: Boolean,
    barcodeEnabled: Boolean,
    fieldModifier: Modifier = Modifier,
    /** False while a query is typed: the tool tiles make way for the results. */
    showTools: Boolean = true,
) {
    val submit: (String) -> Unit = { text ->
        if (text.isNotBlank() && aiFeaturesEnabled) onAnalyze(text.trim())
    }
    Column(Modifier.fillMaxWidth()) {
        // Full width: the field is the primary control, and sharing its row with
        // three buttons squeezed the placeholder into an ellipsis.
        AddFoodSearchField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = stringResource(R.string.food_search_placeholder),
            submit = submit,
            leadingIcon = {
                Icon(
                    AvenIcons.Filled.Search,
                    contentDescription = null,
                    tint = AvenTheme.colors.onSurfaceVariant,
                    modifier = Modifier.size(AvenSize.iconSm),
                )
            },
            // The trailing slot carries whatever the field can do for you right
            // now (`.a-search .act`, 40 in `primary`): Dictate while it is
            // empty; once there is text, Analyze on a `primary-container`
            // disc AND Clear side by side (prototype `addSheet`). With the AI
            // features off, only Clear.
            trailingIcon = when {
                query.isEmpty() && aiFeaturesEnabled -> {
                    {
                        SearchFieldAction(onClick = onVoice) {
                            Icon(
                                AvenIcons.Filled.Mic,
                                contentDescription = stringResource(R.string.home_menu_voice),
                                tint = AvenTheme.colors.primary,
                                modifier = Modifier.size(SearchMicIcon),
                            )
                        }
                    }
                }
                query.isEmpty() -> null
                else -> {
                    {
                        if (aiFeaturesEnabled) {
                            SearchFieldAction(onClick = { submit(query) }, disc = true) {
                                Icon(
                                    AvenIcons.Filled.AutoAwesome,
                                    contentDescription = stringResource(R.string.action_analyze),
                                    tint = AvenTheme.colors.onPrimaryContainer,
                                    modifier = Modifier.size(AvenSize.iconSm),
                                )
                            }
                        }
                        SearchFieldAction(onClick = { onQueryChange("") }) {
                            Icon(
                                AvenIcons.Filled.Close,
                                contentDescription = stringResource(R.string.action_clear),
                                tint = AvenTheme.colors.primary,
                                modifier = Modifier.size(AvenSize.iconSm),
                            )
                        }
                    }
                }
            },
            modifier = fieldModifier,
        )
        // The tools and the tabs make way while a query is typed (prototype
        // `addSheet`: `D.q ? '' : tools + seg(…)`); they come back when the
        // field is cleared.
        if (showTools) {
            Spacer(Modifier.height(AvenSpace.s16))
            // Labelled tiles under the field rather than bare glyphs beside it:
            // these are the ways in that are not typing, and they read as choices
            // instead of field decoration. Photo · More · Barcode (E11: the
            // Trackers tile is gone). Each tile is as wide as its label, the rest
            // of the row is shared, and the labels never wrap (R24).
            AddFoodToolRow {
                if (aiFeaturesEnabled) {
                    AddFoodToolTile(
                        icon = AvenIcons.Filled.PhotoCamera,
                        label = stringResource(R.string.add_food_hero_photo),
                        onClick = onPhoto,
                    )
                }
                AddFoodMoreButton(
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
                    aiFeaturesEnabled = aiFeaturesEnabled,
                    groundedEnabled = groundedEnabled,
                    /** Meal planning mode: opens the week planner from the menu. */
                    planningMode = planningMode,
                    onPlanWeek = onPlanWeek,
                )
                if (barcodeEnabled) {
                    AddFoodToolTile(
                        icon = AvenIcons.Filled.QrCodeScanner,
                        label = stringResource(R.string.home_menu_barcode),
                        onClick = onBarcode,
                    )
                }
            }
        }
    }
}

/**
 * One action inside the search field (`.a-search .act`): a 40 circle (on
 * `primary-container` with [disc], the Analyze action), in a 48 touch target.
 */
@Composable
private fun SearchFieldAction(
    onClick: () -> Unit,
    disc: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(AvenSize.touch)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .avenFocusRing(source)
                .size(SearchActionDisc)
                .clip(CircleShape)
                .background(if (disc) AvenTheme.colors.primaryContainer else Color.Transparent)
                .indication(source, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
    }
}

/** Microphone of the empty search field (`mic`, 22). */
private val SearchMicIcon = 22.dp

/** Analyze action disc inside the search field (40, `primary-container`). */
private val SearchActionDisc = 40.dp

/**
 * Lays the tool tiles out as equal shares of the row, so Barcode (the longest
 * label) no longer looks bigger than Photo and More. Only when the widest
 * label would not fit in an equal share (a long translation) does the row fall
 * back to label width plus an equal share of what is left, like the segmented
 * tabs ([segmentWidths]). Every tile gets the height of the tallest one.
 */
@Composable
private fun AddFoodToolRow(content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val count = measurables.size
        if (count == 0) {
            return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        }
        val gapPx = ToolTileGap.roundToPx()
        val gaps = gapPx * (count - 1)
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val rowWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else natural.sum() + gaps
        val widths = toolTileWidths(natural, available = (rowWidth - gaps).coerceAtLeast(0))
        val height = measurables.indices
            .maxOf { index -> measurables[index].minIntrinsicHeight(widths[index]) }
            .coerceIn(constraints.minHeight, constraints.maxHeight)
        val placeables = measurables.mapIndexed { index, measurable ->
            measurable.measure(Constraints.fixed(widths[index], height))
        }
        layout(rowWidth, height) {
            var x = 0
            placeables.forEach { placeable ->
                placeable.placeRelative(x, 0)
                x += placeable.width + gapPx
            }
        }
    }
}

/**
 * Widths of [AddFoodToolRow]'s tiles: equal shares of [available] (the last
 * tile takes the remainder) when every [natural] label width fits in one,
 * else [segmentWidths].
 */
internal fun toolTileWidths(natural: List<Int>, available: Int): List<Int> {
    val count = natural.size
    if (count == 0) return emptyList()
    val share = available / count
    return if (natural.all { it <= share }) {
        List(count) { index -> share + if (index == count - 1) available % count else 0 }
    } else {
        segmentWidths(natural, available)
    }
}

/**
 * The Add Food query field on the search-field chrome (R12): a pill on
 * `surface-container-high` with a 1 dp `outline`, 2 dp `primary` while
 * focused. It stays a pill on one line and rounds to `radius-2xl` as it
 * grows to four. Keyboard and Enter-key submit behavior are unchanged.
 */
@Composable
private fun AddFoodSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    submit: (String) -> Unit,
    leadingIcon: @Composable () -> Unit,
    trailingIcon: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = AvenTheme.colors
    val shape = RoundedCornerShape(AvenRadius.xxl)
    val borderColor = if (focused) colors.primary else colors.outline
    val borderWidth = if (focused) 2.dp else 1.dp
    BasicTextField(
        value = value,
        onValueChange = { next ->
            if (next.any { it == '\n' || it == '\r' }) {
                // Enter stays a submit key: a newline never enters the query.
                val cleaned = next.replace('\n', ' ').replace('\r', ' ')
                onValueChange(cleaned)
                submit(cleaned)
            } else {
                onValueChange(next)
            }
        },
        singleLine = false,
        maxLines = 4,
        textStyle = AvenType.bodyLg.copy(
            color = colors.onSurface,
        ),
        cursorBrush = SolidColor(colors.primary),
        // Whichever action the device's keyboard actually shows — Send,
        // Done, Go, Search — runs the analysis rather than just closing the
        // keyboard.
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(
            onSend = { submit(value) },
            onDone = { submit(value) },
            onGo = { submit(value) },
            onSearch = { submit(value) },
        ),
        interactionSource = interaction,
        // Enter only. Escape conventionally cancels, so leave it to the
        // platform rather than spending an AI call on it.
        modifier = modifier
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyUp) {
                    false
                } else {
                    when (event.key) {
                        Key.Enter, Key.NumPadEnter -> {
                            submit(value)
                            true
                        }
                        else -> false
                    }
                }
            }
            .heightIn(min = AvenSize.touch)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(borderWidth, borderColor, shape),
        decorationBox = { innerTextField ->
            Row(
                Modifier
                    .fillMaxWidth()
                    // `.a-search`: 14 before the glass, 4 after the last
                    // action, 10 between the parts; 12 above and below keep
                    // one line of `body-lg` at 48 as the field grows.
                    .padding(start = SearchFieldStart, end = AvenSpace.s4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SearchFieldGap),
            ) {
                leadingIcon()
                Box(
                    Modifier
                        .weight(1f)
                        .padding(vertical = AvenSpace.s12),
                    contentAlignment = Alignment.CenterStart,
                ) {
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
                if (trailingIcon != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) { trailingIcon() }
                }
            }
        },
    )
}

/** `.a-search`: 14 before the glass, 10 between the glass, the text and the actions. */
private val SearchFieldStart = 14.dp
private val SearchFieldGap = 10.dp

/** `.a-tile`: 6 between the tiles and inside their sides, 22 icon. */
private val ToolTileGap = 6.dp
private val ToolTileIcon = 22.dp

/**
 * One tool tile under the search field (Button tile): 64 high, a 22 icon in
 * `primary` over a `label-sm` label on one line, `surface-container-high`
 * with a hairline `outline-variant`, `radius-md`. [AddFoodToolRow] sizes it.
 */
@Composable
private fun AddFoodToolTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AvenTheme.colors
    val shape = MaterialTheme.shapes.medium
    val toolInteraction = remember { MutableInteractionSource() }
    Column(
        modifier
            .avenFocusRing(toolInteraction, cornerRadius = AvenRadius.md)
            .heightIn(min = AvenSize.tile)
            .pressScale(toolInteraction)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(AvenSize.hairline, colors.outlineVariant, shape)
            .clickable(interactionSource = toolInteraction, indication = LocalIndication.current, onClick = onClick, role = Role.Button)
            .padding(horizontal = ToolTileGap, vertical = AvenSpace.s8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(ToolTileIcon))
        Text(
            label,
            style = AvenType.labelSm,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The Open Food Facts on-state chip on the "Search food databases" heading
 * (5.0.0 MUST 4). With the search on, this is the fast privacy-off: one tap
 * on the heading line turns the packaged-products feed back off — no full
 * row, no detour into Settings. The Settings > Food & Entry switch keeps the
 * authority; this only mirrors and flips it, so the two never disagree.
 *
 * The off state is the heading's existing inline hint (settings link), so
 * both states occupy the same single heading line and the results list below
 * never gains or loses a row to the toggle. Role.Switch lets TalkBack read
 * the on/off state; the label is the source's own name — the same resource
 * the Settings row, the off-hint and the result badges use.
 */
@Composable
private fun PackagedSearchOffChip(onOff: () -> Unit) {
    // A selected filter chip (Chip, step 7): `primary-container` pill with a
    // check, `label-sm`. 48 dp touch target around a 32 dp chip: the heading
    // grows into its own tap area, the chip stays a one-line accent.
    val colors = AvenTheme.colors
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .heightIn(min = AvenSize.touch)
            .toggleable(
                value = true,
                interactionSource = source,
                indication = null,
                role = Role.Switch,
                onValueChange = { onOff() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .avenFocusRing(source)
                .heightIn(min = OffChipHeight)
                .clip(CapsuleShape)
                .background(colors.primaryContainer)
                .padding(horizontal = AvenSpace.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                AvenIcons.Filled.Check,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(AvenSize.iconXs),
            )
            Spacer(Modifier.width(AvenSpace.s4))
            Text(
                stringResource(R.string.food_search_source_off),
                style = AvenType.labelSm,
                color = colors.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Visual height of a chip (Chip: 32, inside a 48 touch target). */
private val OffChipHeight = 32.dp

/**
 * The unified result list. It fills whatever the fixed-height rows above and
 * below leave over and never changes size itself, so results streaming in
 * cannot move the search field. Scrolling a long list expands the sheet.
 *
 * Search results carry rows from every source at once, so they are split into
 * labelled sections. The zero-query list is one source already — whichever tab
 * is selected above it — and stays a plain list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddFoodSuggestionList(
    suggestions: List<FoodSuggestion>,
    networkPending: Boolean,
    /** True when the last packaged leg ended without reaching Open Food Facts. */
    networkUnreachable: Boolean = false,
    /** True when the last packaged leg reached Open Food Facts and found nothing. */
    networkEmpty: Boolean = false,
    /** False renders the zero-query saved-meals rows. */
    searching: Boolean,
    /**
     * Disarms the grow-on-scroll gesture whenever the list underneath changes.
     * Must vary with the query, not just with search-vs-saved, or editing a
     * query collapses a sheet the user scrolled open.
     */
    listIdentity: Any,
    /** Non-null lets scrolling expand the sheet itself. */
    sheetState: SheetState? = null,
    /** State of the Open Food Facts opt-in under the databases heading. */
    packagedSearchEnabled: Boolean = false,
    onPackagedSearchChange: (Boolean) -> Unit = {},
    onOpenFoodSettings: () -> Unit = {},
    /** Meal planning mode: saved rows carry a Plan-for-a-day action. */
    planningMode: Boolean = false,
    onPlanSuggestion: ((FoodSuggestion) -> Unit)? = null,
    /**
     * Trailing space below the last row. Lives inside the scroll range, so it
     * is only reached by scrolling to the end of the list — the pane itself
     * still runs to the bottom edge of the sheet.
     */
    bottomSpace: Dp = 0.dp,
    modifier: Modifier = Modifier,
    /** Row tap: open the review sheet. */
    onReview: (FoodSuggestion) -> Unit,
    /** The row's ⊕: add it now (saved foods and recipes). */
    onQuickAdd: (FoodSuggestion) -> Unit,
) {
    val sections = remember(suggestions, searching) {
        if (searching) groupSuggestions(suggestions) else emptyList()
    }
    // The databases block is pulled out of the ordered run because it is the
    // only one that renders on an empty hand: it carries the Open Food Facts
    // opt-in, and an opt-in the user cannot find when nothing matched is no
    // opt-in at all. The ranker's score bands already sort it last, so pinning
    // it there changes no order anyone has seen.
    val localSections = remember(sections) {
        sections.filterNot { it.group == AddFoodGroup.DATABASES }
    }
    val databaseRows = remember(sections) {
        sections.firstOrNull { it.group == AddFoodGroup.DATABASES }?.rows.orEmpty()
    }
    val listState = rememberLazyListState()
    // Scrolling a long list asks the SHEET to expand, rather than growing this
    // pane and letting the sheet chase the new size. M3 animates its own offset
    // between anchors properly; it only settles when the anchors themselves
    // move, which is what content-height growth caused.
    val worthExpanding = suggestions.size >= EXPAND_MIN_ROWS
    val scrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    // Only the user's own scrolling moves the sheet. Swapping the list
    // underneath — switching tab, editing the query, results streaming in —
    // parks the new list at the top, and a `scrolled == false` reading there is
    // the list sitting where it was placed, not the user asking for the sheet
    // back. So the gesture stays disarmed until the user actually scrolls this
    // list, and every identity change disarms it again.
    //
    // Both halves matter. Without the arming flag, the first results to land
    // after a keystroke re-run this effect and collapse the sheet; without the
    // query in [listIdentity], only the first keystroke of a query disarms and
    // every later one collapses a sheet the user had scrolled open. The
    // packaged-products opt-in is in that identity for the same reason: it
    // swaps the list without touching the query.
    val lastIdentity = remember { mutableStateOf(listIdentity) }
    val armed = remember { mutableStateOf(false) }
    LaunchedEffect(scrolled, worthExpanding, sheetState, listIdentity) {
        if (sheetState == null) return@LaunchedEffect
        if (lastIdentity.value != listIdentity) {
            lastIdentity.value = listIdentity
            armed.value = false
            return@LaunchedEffect
        }
        if (scrolled) armed.value = true
        if (!armed.value) return@LaunchedEffect
        runCatching {
            when (sheetGrowAction(scrolled = scrolled, worthExpanding = worthExpanding)) {
                SheetGrow.EXPAND -> sheetState.expand()
                SheetGrow.COLLAPSE -> sheetState.partialExpand()
                SheetGrow.KEEP -> Unit
            }
        }
    }

    Column(modifier.fillMaxWidth()) {
        // No glass band over the top of the list any more: it showed as a
        // blurred bar as soon as the rows scrolled (user feedback 2026-12-13).
        Box(modifier.fillMaxWidth()) {
        // Everything lives inside the one lazy list. Each source is ONE list
        // card (`.a-list`): its rows are lazy items that paint their own slice
        // of the card (avenListCardItem), hairlines between them; blocks
        // (section title, card, note) sit 12 apart (prototype `addList`).
        ChompassSheetLazyColumn(
            listState = listState,
            // Fills whatever the fixed-height rows above and below leave over.
            // Nothing here ever changes size, so results streaming in cannot
            // move the search field, and switching between the saved list and
            // the search results cannot resize the sheet.
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomSpace),
        ) {
            var blocks = 0
            // Space above the next block: none for the first one, 12 after.
            fun nextGap(): Dp = if (blocks++ == 0) 0.dp else AddFoodBlockGap
            fun LazyListScope.card(rows: List<FoodSuggestion>) {
                val gap = nextGap()
                itemsIndexed(rows, key = { _, row -> row.key }, contentType = { _, row -> row.kind }) { index, suggestion ->
                    AddFoodSuggestionRow(
                        suggestion = suggestion,
                        first = index == 0,
                        last = index == rows.lastIndex,
                        modifier = if (index == 0) Modifier.padding(top = gap) else Modifier,
                        onReview = { onReview(suggestion) },
                        onQuickAdd = { onQuickAdd(suggestion) },
                        planningMode = planningMode,
                        onPlanSuggestion = onPlanSuggestion,
                    )
                }
            }
            if (searching) {
                localSections.forEach { section ->
                    val gap = nextGap()
                    item(key = "section:${section.group.name}") {
                        AddFoodSectionLabel(section.group, Modifier.padding(top = gap))
                    }
                    card(section.rows)
                }
                // Always, matched or not. The label lands ahead of its rows so
                // a wait has somewhere to show and the rows fill in underneath
                // it. Either opt-in state stays on this one heading line (5.0.0
                // MUST 4): off, a muted hint links to the setting; on, the
                // Open Food Facts chip on the same line turns it back off.
                val headingGap = nextGap()
                item(key = "section:DATABASES") {
                    AddFoodSectionLabel(
                        AddFoodGroup.DATABASES,
                        modifier = Modifier.padding(top = headingGap),
                        pending = networkPending,
                        trailing = if (packagedSearchEnabled) {
                            { PackagedSearchOffChip(onOff = { onPackagedSearchChange(false) }) }
                        } else {
                            {
                                val settingsInteraction = remember { MutableInteractionSource() }
                                Row(
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .pressScale(settingsInteraction)
                                        .clickable(interactionSource = settingsInteraction, indication = LocalIndication.current, onClick = onOpenFoodSettings, role = Role.Button)
                                        .padding(AvenSpace.s4),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AvenSpace.s4),
                                ) {
                                    Text(
                                        stringResource(R.string.food_search_source_off),
                                        style = AvenType.caption,
                                        color = AvenTheme.colors.onSurfaceVariant,
                                    )
                                    Icon(
                                        AvenIcons.Outlined.Settings,
                                        contentDescription = null,
                                        tint = AvenTheme.colors.onSurfaceVariant,
                                        modifier = Modifier.size(AvenSize.iconXs),
                                    )
                                }
                            }
                        },
                    )
                }
                // Said right under the databases heading: the rows above are
                // local and complete, so an empty packaged section here means
                // OFF did not answer, not that nothing matched (Codeberg #120
                // facet).
                if (networkUnreachable && !networkPending) {
                    val gap = nextGap()
                    item(key = "off_unreachable") {
                        AddFoodNote(R.string.add_food_off_unreachable, Modifier.padding(top = gap))
                    }
                }
                // The quiet sibling of the unreachable note: Open Food Facts
                // answered and found nothing, so the rows above are everything
                // there is. Without it the sheet reads as "the app only has
                // USDA / Swiss data" whenever OFF's own index comes up empty.
                if (packagedSearchEnabled && !networkPending && !networkUnreachable && networkEmpty) {
                    val gap = nextGap()
                    item(key = "off_no_match") {
                        AddFoodNote(R.string.add_food_off_no_match, Modifier.padding(top = gap))
                    }
                }
                when {
                    databaseRows.isNotEmpty() -> card(databaseRows)
                    // Still waiting and nothing to show yet: two skeleton rows
                    // in the card the results will fill (`.a-skel`).
                    networkPending -> {
                        val gap = nextGap()
                        item(key = "skeleton") {
                            AvenListCard(Modifier.padding(top = gap)) {
                                repeat(SKELETON_ROWS) { AddFoodSkeletonRow() }
                            }
                        }
                    }
                    // Nothing of yours and nothing in the databases: the
                    // empty card (`low`, 56 `search_off` bubble). Superseded
                    // by the unreachable note: "OFF is down" is not "nothing
                    // matched".
                    localSections.isEmpty() && !networkUnreachable -> {
                        val gap = nextGap()
                        item(key = "empty") {
                            AddFoodEmptyCard(Modifier.padding(top = gap))
                        }
                    }
                }
            } else {
                card(suggestions)
                if (suggestions.isEmpty()) {
                    item(key = "empty") { AddFoodNote(R.string.add_food_quick_relog_empty) }
                }
            }
        }
        }
    }
}

/** Space between two blocks of the list (prototype `#addlist`, gap 12). */
private val AddFoodBlockGap = AvenSpace.s12

/** Skeleton rows shown while the databases are still answering. */
private const val SKELETON_ROWS = 2

/** What an armed scroll reading asks of the sheet. See [sheetGrowAction]. */
internal enum class SheetGrow { EXPAND, COLLAPSE, KEEP }

/**
 * The grow-on-scroll decision, extracted from the effect that applies it so it
 * can be reasoned about and tested without a sheet.
 *
 * [KEEP] is the case worth naming. The inputs change for two different reasons:
 * the user scrolling, and the list underneath them growing or shrinking as
 * legs of the search land, get switched off, or get switched on. Only the
 * first is a request. A list that has just dropped below the expand threshold
 * because its rows went away says nothing about whether the user still wants
 * the sheet they opened — collapsing there is how toggling the packaged-product
 * opt-in used to shut a sheet the user had scrolled up.
 */
internal fun sheetGrowAction(scrolled: Boolean, worthExpanding: Boolean): SheetGrow = when {
    scrolled && worthExpanding -> SheetGrow.EXPAND
    // Back at the top under their own finger: they are done with the list.
    !scrolled -> SheetGrow.COLLAPSE
    else -> SheetGrow.KEEP
}


/** A muted note of the list (`caption muted`, 4 from the card edge). */
@Composable
private fun AddFoodNote(@StringRes textRes: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(textRes),
        style = AvenType.caption,
        color = AvenTheme.colors.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AvenSpace.s4),
    )
}

/**
 * Nothing matched anywhere (prototype `addList`): a `low` card, centred, a
 * 56 `search_off` bubble over the « no match » line.
 */
@Composable
private fun AddFoodEmptyCard(modifier: Modifier = Modifier) {
    val colors = AvenTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(AvenCardShape)
            .background(colors.surfaceContainerLow)
            .border(AvenSize.hairline, colors.outlineVariant, AvenCardShape)
            .padding(AvenSpace.s20),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
    ) {
        AvenBubble(AvenIcons.Filled.SearchOff, size = EmptyBubble, iconSize = EmptyBubbleIcon)
        Text(
            stringResource(R.string.saved_meals_no_match),
            style = AvenType.body,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Empty-state bubble (56) and its `search_off` glyph (28). */
private val EmptyBubble = 56.dp
private val EmptyBubbleIcon = 28.dp

/** Skeleton row (`.a-skel`): a 44 square and two bars, pulsing. */
@Composable
private fun AddFoodSkeletonRow() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = SKELETON_PULSE_LOW,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SKELETON_PULSE_MS),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonPulse",
    )
    val fill = AvenTheme.colors.surfaceContainerHigh
    AvenListRow(Modifier.graphicsLayer { alpha = pulse }) {
        Box(
            Modifier
                .size(AvenSize.thumbSm)
                .clip(MaterialTheme.shapes.small)
                .background(fill),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SkeletonBarGap)) {
            Box(
                Modifier
                    .fillMaxWidth(SKELETON_LONG)
                    .height(SkeletonBarTall)
                    .clip(MaterialTheme.shapes.small)
                    .background(fill),
            )
            Box(
                Modifier
                    .fillMaxWidth(SKELETON_SHORT)
                    .height(SkeletonBarShort)
                    .clip(MaterialTheme.shapes.small)
                    .background(fill),
            )
        }
    }
}

/** `.a-skel`: bars of 12 and 10, 6 apart, 70 % and 45 % wide; 1.2 s pulse. */
private val SkeletonBarTall = 12.dp
private val SkeletonBarShort = 10.dp
private val SkeletonBarGap = 6.dp
private const val SKELETON_LONG = 0.7f
private const val SKELETON_SHORT = 0.45f
private const val SKELETON_PULSE_MS = 1200
private const val SKELETON_PULSE_LOW = 0.5f

/**
 * Section title of the list (`.a-sec`, `overline` in capitals, `on-surface`,
 * 4 from the card edge), left-aligned; [trailing] sits at the end of the
 * same line (the Open Food Facts chip). While its rows are [pending], a 12
 * spinner in `primary` follows the title.
 */
@Composable
private fun AddFoodSectionLabel(
    group: AddFoodGroup,
    modifier: Modifier = Modifier,
    pending: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = AvenSpace.s4, end = AvenSpace.s4, top = AvenSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SectionSpinnerGap),
        ) {
            Text(
                stringResource(group.labelRes).uppercase(Locale.getDefault()),
                style = AvenType.overline,
                color = AvenTheme.colors.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            if (pending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(SectionSpinner),
                    color = AvenTheme.colors.primary,
                    strokeWidth = SectionSpinnerStroke,
                )
            }
        }
        trailing?.invoke()
    }
}

/** The 12 spinner beside a pending section title (`.a-spin`), 6 after the title. */
private val SectionSpinner = 12.dp
private val SectionSpinnerStroke = 2.dp
private val SectionSpinnerGap = 6.dp

/**
 * One suggestion (`sugRow`): a row of the list card. Tapping the row opens
 * the review sheet; the ⊕ (bare `add_circle` 26 in `primary`, 48 target)
 * adds it at once, turns into a `success` check for 1.2 s and the sheet says
 * so in a snackbar (SuggestionRow). A database hit still needs its portion
 * confirmed, so its ⊕ opens the review sheet too.
 */
@Composable
private fun AddFoodSuggestionRow(
    suggestion: FoodSuggestion,
    first: Boolean,
    last: Boolean,
    onReview: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
    /** Meal planning mode: saved rows carry a Plan-for-a-day action. */
    planningMode: Boolean = false,
    onPlanSuggestion: ((FoodSuggestion) -> Unit)? = null,
) {
    val colors = AvenTheme.colors
    val reviewLabel = stringResource(R.string.sheet_review_food)
    var added by remember(suggestion.key) { mutableStateOf(false) }
    LaunchedEffect(added) {
        if (added) {
            delay(QUICK_ADD_CHECK_MS)
            added = false
        }
    }
    Row(
        modifier
            .fillMaxWidth()
            .avenListCardItem(first = first, last = last)
            .heightIn(min = AvenSize.rowSuggestion)
            .padding(end = AvenSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = AvenSize.rowSuggestion)
                .clickable(onClickLabel = reviewLabel, role = Role.Button, onClick = onReview)
                .padding(start = AvenSpace.s12, end = AvenSpace.s12, top = AvenSpace.s8, bottom = AvenSpace.s8),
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
                // « 320 kcal · Récents · 150 g »: the kcal in their tint.
                val kcal = energyText(suggestionCalories(suggestion))
                val subtitle = suggestionSubtitle(suggestion)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = colors.kcal, fontWeight = FontWeight.SemiBold)) {
                            append(kcal)
                        }
                        if (subtitle.isNotBlank()) append(" · $subtitle")
                    },
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                suggestionMacroGrams(suggestion)?.let { (p, c, f) ->
                    MacroLetters(protein = p, carbs = c, fat = f)
                }
            }
        }
        // Plan action (meal planning mode): saved meals/recipes only — a
        // database hit is not yet anything the app remembers to plan with.
        if (planningMode && onPlanSuggestion != null &&
            suggestion !is FoodSuggestion.DatabaseHit
        ) {
            IconButton(onClick = { onPlanSuggestion(suggestion) }) {
                Icon(
                    AvenIcons.Outlined.EventAvailable,
                    contentDescription = stringResource(R.string.cd_plan_suggestion),
                    tint = colors.primary,
                )
            }
        }
        val quickAddLabel = stringResource(R.string.cd_quick_add_food, suggestion.name)
        val plusInteraction = remember { MutableInteractionSource() }
        IconButton(
            onClick = {
                if (suggestion is FoodSuggestion.DatabaseHit) {
                    onReview()
                } else {
                    added = true
                    onQuickAdd()
                }
            },
            modifier = Modifier
                .pressScale(plusInteraction)
                .semantics { contentDescription = quickAddLabel },
            interactionSource = plusInteraction,
        ) {
            Icon(
                if (added) AvenIcons.Filled.CheckCircle else AvenIcons.Filled.AddCircle,
                contentDescription = null,
                tint = if (added) colors.success else colors.primary,
                modifier = Modifier.size(QuickAddIcon),
            )
        }
    }
}

/** The ⊕ of a suggestion row (`.a-plus`, `add_circle` 26) and its check time. */
internal val QuickAddIcon = 26.dp
private const val QUICK_ADD_CHECK_MS = 1_200L

/**
 * Square emoji/glyph tile, matching the Saved Meals row thumbnail so one food
 * looks the same wherever it is listed. Database hits carry no emoji of their
 * own, so they show the search glyph rather than a generic plate.
 */
@Composable
internal fun SuggestionThumbnail(suggestion: FoodSuggestion) {
    // `size-thumb-sm` (44), `radius-md`, `surface-container-high`.
    Box(
        Modifier
            .size(AvenSize.thumbSm)
            .clip(MaterialTheme.shapes.medium)
            .background(AvenTheme.colors.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val emoji = suggestionEmoji(suggestion)
        if (emoji != null) {
            Text(emoji, style = AvenType.titleSheet)
        } else {
            Icon(
                AvenIcons.Filled.Search,
                contentDescription = null,
                tint = AvenTheme.colors.primary,
                modifier = Modifier.size(AvenSize.iconSm),
            )
        }
    }
}

/**
 * "More options" as a pill beside the capture tools, opening the entries that
 * are not part of "say what you ate": manual entry, copying a past day,
 * non-food logging and the analysis queue.
 *
 * A dropdown rather than an inline panel on purpose — a menu is an overlay, so
 * opening it cannot change the sheet's height. The inline version had to be
 * animated out whenever the results pane grew, and any height it contributed
 * fought the pane's own animation.
 */
@Composable
private fun AddFoodMoreButton(
    onNote: () -> Unit,
    onSavedMeals: () -> Unit,
    onManual: () -> Unit,
    onCopyFromDay: () -> Unit,
    /** Nutrition label read on the phone (Tesseract), no AI. */
    onReadLabel: (LabelReaderMode) -> Unit = {},
    /** The label reading listed first in « Voir plus » (Réglages › Aliments et saisie). */
    labelReaderFirst: LabelReaderMode = LabelReaderMode.LOCAL,
    onManualActive: () -> Unit,
    onQueue: () -> Unit,
    onGrounded: () -> Unit,
    queuePendingCount: Int,
    aiFeaturesEnabled: Boolean,
    groundedEnabled: Boolean,
    /** Meal planning mode: opens the week planner from the menu. */
    planningMode: Boolean = false,
    onPlanWeek: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    // DropdownMenu anchors to its parent's start edge, which left the menu
    // hanging off to the right of a third-width pill. Measuring the anchor lets
    // us shift it back by half the difference so it sits centred on the pill.
    val density = LocalDensity.current
    var anchorWidth by remember { mutableStateOf(0.dp) }
    val menuOffset = DpOffset(x = (anchorWidth - ADD_FOOD_MENU_WIDTH) / 2, y = 4.dp)
    Box(modifier.onSizeChanged { anchorWidth = with(density) { it.width.toDp() } }) {
        AddFoodToolTile(
            icon = AvenIcons.Filled.MoreHoriz,
            label = stringResource(R.string.home_view_more),
            onClick = { open = true },
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
        )
        SheetGlassDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            menuWidth = ADD_FOOD_MENU_WIDTH,
            offset = menuOffset,
        ) {
            // The note sheet is not just another way to type a food: it stages
            // a prompt (optional label photo, grams) and offers the 7-day
            // prompt history to re-run (Codeberg #53), none of which the search
            // field's one-tap Analyze can do.
            if (aiFeaturesEnabled) {
                SheetGlassDropdownMenuItem(
                    label = stringResource(R.string.add_food_hero_note),
                    leadingIcon = AvenIcons.Filled.Edit,
                ) { open = false; onNote() }
            }
            // The inline tabs list the rows; the full sheet is still the only
            // way to search them, re-sort them (Codeberg #76), edit a favorite
            // (Codeberg #66) or create a recipe.
            SheetGlassDropdownMenuItem(
                label = stringResource(R.string.home_menu_saved_meals),
                leadingIcon = AvenIcons.Filled.Bookmarks,
            ) { open = false; onSavedMeals() }
            if (planningMode) {
                SheetGlassDropdownMenuItem(
                    label = stringResource(R.string.plan_week_title),
                    leadingIcon = AvenIcons.Outlined.EventAvailable,
                ) { open = false; onPlanWeek() }
            }
            SheetGlassDropdownMenuItem(
                label = stringResource(R.string.home_menu_manual_entry),
                leadingIcon = AvenIcons.Filled.DriveFileRenameOutline,
            ) { open = false; onManual() }
            SheetGlassDropdownMenuItem(
                label = stringResource(R.string.home_menu_copy_from_day),
                leadingIcon = AvenIcons.Filled.CalendarMonth,
            ) { open = false; onCopyFromDay() }
            // Label reading, both ways: on the phone (Tesseract, works with AI
            // off) and, when AI is on, with the AI. The one chosen in Settings
            // comes first.
            val labelModes = buildList {
                add(LabelReaderMode.LOCAL)
                if (aiFeaturesEnabled) add(LabelReaderMode.AI)
            }.sortedBy { if (it == labelReaderFirst) 0 else 1 }
            labelModes.forEach { mode ->
                SheetGlassDropdownMenuItem(
                    label = stringResource(
                        if (mode == LabelReaderMode.AI) R.string.home_menu_read_label_ai else R.string.home_menu_read_label_local,
                    ),
                    leadingIcon = if (mode == LabelReaderMode.AI) AvenIcons.Filled.AutoAwesome else AvenIcons.Filled.Description,
                ) { open = false; onReadLabel(mode) }
            }
            SheetGlassDropdownMenuItem(
                label = stringResource(R.string.home_menu_manual_active),
                leadingIcon = AvenIcons.AutoMirrored.Filled.DirectionsRun,
            ) { open = false; onManualActive() }
            if (aiFeaturesEnabled) {
                SheetGlassDropdownMenuItem(
                    label = if (queuePendingCount > 0) {
                        stringResource(R.string.analysis_queue_tile_label_count, queuePendingCount)
                    } else {
                        stringResource(R.string.analysis_queue_tile_label)
                    },
                    leadingIcon = AvenIcons.Filled.Schedule,
                ) { open = false; onQueue() }
            }
            if (groundedEnabled) {
                SheetGlassDropdownMenuItem(
                    label = stringResource(R.string.home_menu_grounded),
                    leadingIcon = AvenIcons.Filled.Science,
                ) { open = false; onGrounded() }
            }
        }
    }
}

private fun suggestionEmoji(suggestion: FoodSuggestion): String? = when (suggestion) {
    is FoodSuggestion.SavedFood -> suggestion.template.emoji ?: "🍽"
    is FoodSuggestion.SavedRecipe -> suggestion.recipe.emoji ?: "🍲"
    is FoodSuggestion.DatabaseHit -> null
}

internal fun suggestionCalories(suggestion: FoodSuggestion): Int = when (suggestion) {
    is FoodSuggestion.SavedFood -> suggestion.template.calories
    is FoodSuggestion.SavedRecipe -> suggestion.recipe.totalCalories
    is FoodSuggestion.DatabaseHit -> suggestion.result.displayCalories
}

@Composable
internal fun suggestionSubtitle(suggestion: FoodSuggestion): String {
    val label = when (suggestion) {
        is FoodSuggestion.SavedFood -> when (suggestion.kind) {
            SuggestionKind.FAVORITE -> stringResource(R.string.home_swipe_favorite)
            SuggestionKind.FREQUENT -> stringResource(R.string.saved_meals_tab_frequent)
            else -> stringResource(R.string.saved_meals_sort_recent)
        }
        is FoodSuggestion.SavedRecipe -> stringResource(R.string.saved_meals_tab_recipes)
        is FoodSuggestion.DatabaseHit -> resultSourceSubtitle(suggestion.result)
    }
    // AvenCals: the weight the kcal refer to, or "no weight" (such a food is
    // then scaled by a portion multiplier instead of grams).
    val grams = suggestionGrams(suggestion)
    val weight = if (grams != null) gramsText(grams) else stringResource(R.string.food_no_weight)
    return listOf(label, weight).filter { it.isNotBlank() }.joinToString(" · ")
}

/**
 * Weight in grams the suggestion's kcal refer to, or null when unknown.
 * Database hits without a serving size are per 100 g.
 */
internal fun suggestionGrams(suggestion: FoodSuggestion): Double? = when (suggestion) {
    is FoodSuggestion.SavedFood -> suggestion.template.servingSizeGrams?.takeIf { it > 0 }
    is FoodSuggestion.SavedRecipe -> suggestion.recipe.ingredients
        .takeIf { it.isNotEmpty() && it.all { ing -> ing.hasWeight } }
        ?.sumOf { it.grams ?: 0.0 }
    is FoodSuggestion.DatabaseHit -> suggestion.result.servingGrams?.takeIf { it > 0 } ?: 100.0
}

/**
 * Protein, carbs and fat (g) of a suggestion for its [MacroLetters], or null
 * when a database hit lacks one of them (an Open Food Facts product often
 * does): a missing macro must not read as 0 g.
 */
internal fun suggestionMacroGrams(suggestion: FoodSuggestion): Triple<Double, Double, Double>? = when (suggestion) {
    is FoodSuggestion.SavedFood -> suggestion.template.let { Triple(it.protein, it.carbs, it.fat) }
    is FoodSuggestion.SavedRecipe -> suggestion.recipe.let { Triple(it.totalProtein, it.totalCarbs, it.totalFat) }
    is FoodSuggestion.DatabaseHit -> suggestion.result.let { r ->
        val p = r.proteinPerServing
        val c = r.carbsPerServing
        val f = r.fatPerServing
        if (p != null && c != null && f != null) Triple(p, c, f) else null
    }
}

/*
 * Row text helpers, moved here verbatim when the standalone "Search food" sheet
 * folded into the unified Add Food suggestion list. Same package, so
 * FoodDatabaseSearchMacroLineTest keeps compiling untouched.
 */

@Composable
internal fun resultSourceSubtitle(result: DatabaseSearchResult): String {
    val source = when (result.sourceKind) {
        NutrientSourceKind.OPEN_FOOD_FACTS -> stringResource(R.string.food_search_source_off)
        NutrientSourceKind.USDA -> stringResource(R.string.food_search_source_usda)
        NutrientSourceKind.SWISS -> stringResource(R.string.food_search_source_swiss)
        else -> result.sourceKind.name
    }
    return listOfNotNull(
        result.brand,
        source,
        result.lang?.takeIf { it != "en" }?.uppercase(Locale.ROOT),
    ).joinToString(" · ")
}

internal fun resultMacroLine(result: DatabaseSearchResult): String {
    fun v(x: Double?) = x?.let { it.roundToInt().toString() } ?: "—"
    val macros = listOf(
        v(result.proteinPerServing),
        v(result.carbsPerServing),
        v(result.fatPerServing),
    )
    // Always a 3-element list: OFF hits routinely lack one or two macros
    // (incompleteEnergy), and a fixed `macros[2]` on a shorter list crashed
    // the sheet with IndexOutOfBoundsException while rendering (Codeberg #26).
    return if (macros.all { it == "—" }) "P · C · F" else "P ${macros[0]} · C ${macros[1]} · F ${macros[2]}"
}

/** Rows below which expanding the sheet on scroll is more disruptive than useful. */
private const val EXPAND_MIN_ROWS = 8

/** Width of the More options menu; wide enough for its longest localized row. */
private val ADD_FOOD_MENU_WIDTH = 240.dp
