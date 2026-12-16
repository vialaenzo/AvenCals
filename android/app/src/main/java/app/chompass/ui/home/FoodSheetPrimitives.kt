package app.chompass.ui.home

import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.CapsuleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chompass.ChompassApp
import app.chompass.R
import app.chompass.models.CurrentMealCatalog
import app.chompass.models.MealType
import app.chompass.models.ServingUnitOption
import app.chompass.ui.components.isDarkTheme
import app.chompass.ui.components.glassSheetColor
import app.chompass.ui.components.pressScale
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.components.MagnitudeDrafts
import app.chompass.models.MacroValueFormatter
import app.chompass.ui.components.SplitDecimalWheelPicker
import app.chompass.ui.components.UnitWheelPicker
import app.chompass.ui.components.WheelFrame
import app.chompass.ui.components.culinaryUnitLabels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.avenFocusRing
import app.chompass.ui.components.glassMenuColor
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenCardRadius
import app.chompass.ui.theme.AvenCardShape
import app.chompass.ui.theme.tabular

// Shared visual primitives for the food review/edit sheets. Names are
// `Sheet*`-prefixed so they don't collide with the look-alike privates in
// HomeScreen.kt and NutritionDetailSheet.kt.

/**
 * Top chrome for review/edit sheets (`.a-stb` of the design v3 mockup): 56
 * high, « Annuler » as a text button on the left, the `title-sheet` title
 * centred, and an empty end slot as wide as Cancel (the mockup's 48 spacer)
 * so the title stays centred. Pass [primaryLabel]/[onPrimary] to keep the
 * primary action in the toolbar (utility sheets). Food review/edit sheets
 * omit primary here and use [SheetStickyPrimaryBar] instead. [pinned] draws
 * the `outline-variant` hairline under the bar (`.a-stb.pinned`, or once the
 * body has scrolled under it).
 */
@Composable
internal fun SheetReviewToolbar(
    title: String,
    onCancel: () -> Unit,
    primaryLabel: String? = null,
    secondaryLabel: String? = null,
    primaryEnabled: Boolean = true,
    onPrimary: (() -> Unit)? = null,
    onSecondary: (() -> Unit)? = null,
    /** Action in progress: 20 dp spinner in the action, the other actions stay. */
    primaryLoading: Boolean = false,
    /** Hairline under the bar: a pinned header, or a body scrolled under it. */
    pinned: Boolean = false,
    /** Left action label; « Annuler » by default (« Fermer » for read-only sheets). */
    cancelLabel: String? = null,
) {
    // SheetReviewToolbar (design system step 5): 56 high, Cancel as a text
    // button on the left, the `title-sheet` title centred (two lines then an
    // ellipsis, R15), the optional actions as text buttons on the right. The
    // buttons keep their full label; the title gives way first.
    val compact = LocalConfiguration.current.screenWidthDp < 380
    val outerPadding = if (compact) AvenSpace.s4 else AvenSpace.s8
    val itemGap = if (compact) AvenSpace.s4 else AvenSpace.s8
    val primaryText = primaryLabel
    val primaryClick = onPrimary
    val secondaryText = secondaryLabel
    val secondaryClick = onSecondary
    Layout(
        content = {
            Box(Modifier.layoutId(ToolbarStartId)) {
                AvenButton(onClick = onCancel, variant = AvenButtonVariant.Text) {
                    Text(
                        cancelLabel ?: stringResource(R.string.action_cancel),
                        style = AvenType.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(Modifier.layoutId(ToolbarTitleId), contentAlignment = Alignment.Center) {
                Text(
                    title,
                    style = AvenType.titleSheet,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            Row(
                Modifier.layoutId(ToolbarEndId),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(itemGap),
            ) {
                if (secondaryText != null && secondaryClick != null) {
                    // Weighted (not filled): the Row measures the primary first,
                    // so at large font scales the secondary ellipsizes and the
                    // primary never collapses to 0 (OverflowGateTest).
                    AvenButton(
                        onClick = {
                            MagnitudeDrafts.commitAll()
                            secondaryClick()
                        },
                        modifier = Modifier.weight(1f, fill = false),
                        variant = AvenButtonVariant.Text,
                        enabled = !primaryLoading,
                    ) {
                        Text(secondaryText, style = AvenType.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (primaryText != null && primaryClick != null) {
                    AvenButton(
                        onClick = {
                            MagnitudeDrafts.commitAll()
                            primaryClick()
                        },
                        variant = AvenButtonVariant.Text,
                        enabled = primaryEnabled,
                        loading = primaryLoading,
                    ) {
                        Text(
                            primaryText,
                            style = AvenType.label,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(if (pinned) Modifier.sheetBottomHairline(AvenTheme.colors.outlineVariant) else Modifier)
            .heightIn(min = SheetToolbarHeight)
            .padding(horizontal = outerPadding),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val gap = itemGap.roundToPx()
        val start = measurables.first { it.layoutId == ToolbarStartId }.measure(loose)
        val end = measurables.first { it.layoutId == ToolbarEndId }
            .measure(loose.copy(maxWidth = (width - start.width).coerceAtLeast(0)))
        val side = maxOf(start.width, end.width)
        // Centred title between equal side slots; when the actions are too
        // wide for that, the title takes the space left between them.
        val centred = width - 2 * side - 2 * gap
        val titleWidth: Int
        val titleX: Int
        if (centred >= SheetToolbarMinTitleWidth.roundToPx()) {
            titleWidth = centred
            titleX = side + gap
        } else {
            titleWidth = (width - start.width - end.width - 2 * gap).coerceAtLeast(0)
            titleX = start.width + gap
        }
        val titlePlaceable = measurables.first { it.layoutId == ToolbarTitleId }
            .measure(loose.copy(minWidth = titleWidth, maxWidth = titleWidth))
        val height = maxOf(constraints.minHeight, start.height, end.height, titlePlaceable.height)
        layout(width, height) {
            start.placeRelative(0, (height - start.height) / 2)
            titlePlaceable.placeRelative(titleX, (height - titlePlaceable.height) / 2)
            end.placeRelative(width - end.width, (height - end.height) / 2)
        }
    }
}

/** `outline-variant` hairline along the bottom edge (pinned toolbar). */
private fun Modifier.sheetBottomHairline(color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = AvenSize.hairline.toPx()
    drawRect(color, topLeft = Offset(0f, size.height - stroke), size = Size(size.width, stroke))
}

private const val ToolbarStartId = "start"
private const val ToolbarTitleId = "title"
private const val ToolbarEndId = "end"

/** SheetReviewToolbar height (56) and the narrowest centred title before it shifts aside. */
private val SheetToolbarHeight = 56.dp
private val SheetToolbarMinTitleWidth = 96.dp

/** Dim note in More Nutrition when meal-level micros no longer match the constituent mix. */
@Composable
internal fun StaleCompositionNote(
    onReestimate: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.nutrition_stale_composition),
            style = AvenType.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 18.sp,
        )
        if (onReestimate != null) {
            Text(
                stringResource(R.string.nutrition_stale_reestimate),
                style = AvenType.body,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onReestimate),
            )
        }
    }
}

/**
 * Dim note under the macros card when the fill-missing scan found gaps:
 * "<N> values missing" plus the Fill action that opens the Ask-AI section
 * with the Fill mode preselected (WP2 UX-1).
 */
@Composable
internal fun MissingValuesNote(
    missingCount: Int,
    onFill: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            pluralStringResource(R.plurals.edit_ai_missing_values, missingCount, missingCount),
            style = AvenType.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 18.sp,
        )
        if (onFill != null) {
            Text(
                stringResource(R.string.edit_ai_missing_action),
                style = AvenType.body,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onFill),
            )
        }
    }
}

/**
 * Sticky primary CTA for [FoodResultSheet] / [EditFoodEntrySheet] (`.a-spb`).
 * Sits below the scroll body so Log/Save stays visible with the IME open.
 * Left of the pill: an optional destructive text action in `error`
 * ([destructiveLabel], « Supprimer » of the edit mode in the mockup's
 * `reviewSheet`), then an optional neutral text action.
 */
@Composable
internal fun SheetStickyPrimaryBar(
    primaryLabel: String,
    onPrimary: () -> Unit,
    primaryEnabled: Boolean = true,
    textActionLabel: String? = null,
    onTextAction: (() -> Unit)? = null,
    textActionEnabled: Boolean = true,
    /** Action in progress: 20 dp spinner in the pill, label kept, clicks ignored. */
    primaryLoading: Boolean = false,
    /** Destructive text action on the far left, in `error` (« Supprimer »). */
    destructiveLabel: String? = null,
    onDestructive: (() -> Unit)? = null,
) {
    // SheetStickyPrimaryBar (design system step 5): `glass-sheet` ground, a
    // hairline on top, 16 margins; the text action on the left and the
    // primary pill taking the remaining width (at least 160 on a 360 dp phone).
    val colors = AvenTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(glassSheetColor(colors.surfaceContainer))
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(AvenSize.hairline)
                .background(colors.outlineVariant),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = AvenSpace.s16,
                    end = AvenSpace.s16,
                    top = AvenSpace.s12,
                    bottom = AvenSpace.s16,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        ) {
            if (destructiveLabel != null && onDestructive != null) {
                AvenButton(
                    onClick = onDestructive,
                    modifier = Modifier.widthIn(max = StickyBarTextActionMaxWidth),
                    variant = AvenButtonVariant.DangerText,
                    enabled = !primaryLoading,
                ) {
                    Text(
                        destructiveLabel,
                        style = AvenType.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (textActionLabel != null && onTextAction != null) {
                AvenButton(
                    onClick = {
                        MagnitudeDrafts.commitAll()
                        onTextAction()
                    },
                    modifier = Modifier.widthIn(max = StickyBarTextActionMaxWidth),
                    variant = AvenButtonVariant.Text,
                    enabled = textActionEnabled && !primaryLoading,
                ) {
                    Text(
                        textActionLabel,
                        style = AvenType.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            AvenButton(
                onClick = {
                    MagnitudeDrafts.commitAll()
                    onPrimary()
                },
                modifier = Modifier.weight(1f),
                variant = AvenButtonVariant.Primary,
                enabled = primaryEnabled,
                loading = primaryLoading,
            ) {
                Text(
                    primaryLabel,
                    style = AvenType.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Widest text action of [SheetStickyPrimaryBar]: leaves the pill 160 on a 360 dp phone. */
private val StickyBarTextActionMaxWidth = 168.dp

@Composable
internal fun SheetToolbarPill(
    label: String,
    bold: Boolean = false,
    compact: Boolean = false,
    enabled: Boolean = true,
    maxLines: Int = 1,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {

    val shape = CapsuleShape
    val isDark = isDarkTheme()
    val horizontalPadding = when {
        compact && bold -> 12.dp
        compact -> 10.dp
        else -> 16.dp
    }
    val pillContainer = (if (bold) {
        Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.primary)
    } else {
        Modifier
            .clip(shape)
            .background(AvenTheme.colors.surfaceContainerHigh.copy(alpha = SheetPillFillAlpha))
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    }).alpha(if (enabled) 1f else 0.45f)
    val pillInteraction = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressScale(pillInteraction, enabled = enabled)
            .then(pillContainer)
            .clickable(interactionSource = pillInteraction, indication = LocalIndication.current, enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 8.dp)
    ) {
        Text(
            label,
            color = if (bold) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
            fontSize = if (compact) AvenType.body.fontSize else AvenType.bodyLg.fontSize,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = TextOverflow.Ellipsis,

        )

    }
}

@Composable
internal fun SheetSectionHeader(title: String) {
    // Sheet section heading (`.a-sec`): `overline` in capitals, `on-surface`,
    // 4 from the edge of the cards below it.
    Text(
        title.uppercase(java.util.Locale.getDefault()),
        style = AvenType.overline,
        color = AvenTheme.colors.onSurface,
        modifier = Modifier
            .padding(start = AvenSpace.s4, end = AvenSpace.s4, top = AvenSpace.s8, bottom = AvenSpace.s4)
            .semantics { heading() },
    )
}

@Composable
internal fun SheetPillRow(
    onClick: (() -> Unit)? = null,
    /** TalkBack action label, e.g. "Change meal type". */
    onClickLabel: String? = null,
    /** Announced control state, e.g. Expanded/Collapsed for menu triggers. */
    stateDescription: String? = null,
    content: @Composable RowScope.() -> Unit
) {
    // SheetPillRow (design system step 5): `radius-lg`, light glass
    // (`surface-container-high` at 72 %), hairline, 56 tall, 16 margins.
    val shape = MaterialTheme.shapes.large
    val rowFill = AvenTheme.colors.surfaceContainerHigh.copy(alpha = SheetPillFillAlpha)
    val rowBorder = AvenTheme.colors.outlineVariant
    val rowInteraction = remember { MutableInteractionSource() }
    var base = Modifier
        .fillMaxWidth()
        .avenFocusRing(rowInteraction, cornerRadius = AvenRadius.lg)
        .pressScale(rowInteraction, enabled = onClick != null)
        .clip(shape)
        .background(rowFill)
        .border(AvenSize.hairline, rowBorder, shape)
    if (stateDescription != null) {
        base = base.semantics { this.stateDescription = stateDescription }
    }
    val withClick = if (onClick != null) {
        base.clickable(interactionSource = rowInteraction, indication = LocalIndication.current, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    } else {
        base
    }
    Row(
        withClick
            .heightIn(min = SheetPillRowMinHeight)
            .padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s8),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** Light glass of [SheetPillRow] / [SheetPillCard]: `surface-container-high` at 72 %. */
internal const val SheetPillFillAlpha = 0.72f

/** Minimum height of a [SheetPillRow] (56). */
private val SheetPillRowMinHeight = 56.dp

@Composable
internal fun SheetPillCard(content: @Composable ColumnScope.() -> Unit) {
    // Grouped-list card: fixed `radius-lg` (16, M3 large slot); the rows
    // inside have no radius of their own and are split by [SheetHairline].
    // percent = 50 scaled each corner with the card's smaller side, so
    // multi-row cards (macros, micros, expanded serving or micro wheel) grew
    // 100-180dp circular corners that clipped the kcal label and number on the
    // top rows (6.0.0 beta device pass 2026-10-31).
    val shape = MaterialTheme.shapes.large
    val cardFill = AvenTheme.colors.surfaceContainerHigh.copy(alpha = SheetPillFillAlpha)
    val cardBorder = AvenTheme.colors.outlineVariant
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardFill)
            .border(AvenSize.hairline, cardBorder, shape)
            .padding(vertical = AvenSpace.s4),
        content = content
    )
}

/**
 * Quantity + unit for review/edit sheets. Collapsed by default to a summary
 * row (same pattern as the macro pickers); tap expands the dual wheel.
 * Last wheel-vs-numpad mode (#62) is honored when expanded.
 */
@Composable
internal fun ServingQuantityCard(
    quantityText: String,
    onQuantityChange: (String) -> Unit,
    selectedUnitId: String,
    onSelectedUnitChange: (String) -> Unit,
    servingSizeGrams: Double,
    unitOptions: List<ServingUnitOption>,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    gramUnit: String,
    isLoadingUnits: Boolean = false,
    enabled: Boolean = true,
    /** Set false for hosts that don't resolve deltas/expressions (constituents). */
    showQuantityCalc: Boolean = true,
    /**
     * Opt-in per-entry serving customization (Codeberg #10 follow-up): renames /
     * re-weights the selected unit right in the card. Receives the updated option
     * list plus the new selected unit id (the normalized id follows the name).
     * Hosts without editable options pass null to hide the affordance.
     */
    onUnitOptionsChange: ((List<ServingUnitOption>, String) -> Unit)? = null,
    /** Fired when the expanded quantity editor collapses (input blur) so hosts
     *  on the draft-while-typing model can resolve the pending draft. */
    onQuantityEditingDone: (() -> Unit)? = null,
    /** #159: expand the card and focus the typed amount on first open. */
    focusAmountOnOpen: Boolean = false,
    /** Collapsed summary insets. Ingredient cards pass a tighter value; meal-level callers keep the default. */
    summaryPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    /**
     * AvenCals: the collapsed row's amount is a field typed into directly ([InlineQuantityField]);
     * the rest of the row still opens the wheels (amount and unit). On everywhere: whole-meal
     * amounts, favourites and ingredients.
     */
    inlineQuantityInput: Boolean = true,
) {
    val pickerOptions = ServingUnitOption.pickerOptions(unitOptions)
    val selectedOption = ServingUnitOption.optionMatching(selectedUnitId, unitOptions)
    val parsedQuantity = ServingUnitOption.parseQuantity(quantityText)
    // App-generated "serving" unit (OFF barcode / AI fallback) is English in the
    // model; display the localized label(s) instead (unit_serving / _plural).
    val servingLabel = stringResource(R.string.unit_serving)
    val servingPluralLabel = stringResource(R.string.unit_serving_plural)
    val packageLabel = stringResource(R.string.unit_package)
    val packagePluralLabel = stringResource(R.string.unit_package_plural)
    val culinaryLabels = culinaryUnitLabels()
    val selectedUnitLabel = selectedOption.displayUnit(
        parsedQuantity,
        servingLabel,
        servingPluralLabel,
        packageLabel,
        packagePluralLabel,
        culinaryLabels,
    )
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissKeyboard = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    var expanded by remember { mutableStateOf(focusAmountOnOpen) }
    // Per-entry custom serving: rename / re-weight the selected unit inline.
    // Available on any unit — including plain grams — so a dish without a
    // heuristic or analyzed unit (homemade curry, a stew, ...) can still get a
    // named serving ("bowl" = 300 g). Drafts reset when the selected option
    // changes (its id is the key).
    var editingServing by remember { mutableStateOf(false) }
    val canCustomizeServing = onUnitOptionsChange != null
    var servingNameDraft by remember(selectedUnitId) { mutableStateOf(selectedOption.unit) }
    var servingGramsDraft by remember(selectedUnitId) {
        mutableStateOf(
            ServingUnitOption.formatQuantity(
                if (selectedOption.isGramUnit) {
                    // Starting from plain grams the new serving defaults to the
                    // whole dish's grams (one bowl of the logged amount); manual
                    // entries have no total yet, so fall back to 1.
                    servingSizeGrams.takeIf { it > 0 } ?: 1.0
                } else {
                    selectedOption.gramsPerUnit
                }
            )
        )
    }
    // Commit-only (Codeberg #59): the name and grams fields are drafts; the
    // unit options are only mutated when the checkmark commits, never per
    // keystroke. Committing on every keystroke fed each typed prefix ("s",
    // "sp", "spi", ...) into the unit wheel as a separate entry because a
    // unit's id follows its name. Returns true when the edit was applied so
    // the caller can close the editor, or false to keep it open on rejection
    // (empty name on the grams path, non-positive grams).
    val pushServingEdit: () -> Boolean = {
        val grams = ServingUnitOption.parseQuantity(servingGramsDraft)
        if (grams != null) {
            ServingUnitOption.servingEdit(
                selectedUnitId = selectedUnitId,
                selectedOption = selectedOption,
                unitOptions = unitOptions,
                name = servingNameDraft,
                grams = grams,
            )?.let { result ->
                onUnitOptionsChange?.invoke(result.options, result.updated.id)
                true
            } ?: false
        } else {
            false
        }
    }

    SheetPillCard {
        val maxQuantity = when (selectedOption.normalizedUnit) {
            "g", "gram", "grams", "mg" -> 2000.0
            "kg" -> 5.0
            "ml", "l" -> 2000.0
            "oz", "fl oz", "fl. oz" -> 64.0
            "lb", "lbs", "pound" -> 10.0
            "tbsp" -> 50.0
            "tsp" -> 100.0
            "piece", "pieces", "pc", "pcs" -> 20.0
            "cup", "cups", "c" -> 10.0
            "serving", "servings" -> 10.0
            else -> 100.0
        }
        val currentQty = parsedQuantity ?: 1.0
        val showUnitWheel = pickerOptions.size > 1
        val summaryValue = buildString {
            val qty = parsedQuantity
            if (qty != null) {
                append(ServingUnitOption.formatQuantity(qty))
                append(' ')
            } else if (quantityText.isNotBlank()) {
                append(quantityText.trim())
                append(' ')
            }
            append(selectedUnitLabel)
        }
        val rotation by animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            animationSpec = AppMotion.pressSpring(),
        )

        val layoutDirection = LocalLayoutDirection.current
        val summaryStart = summaryPadding.calculateStartPadding(layoutDirection)
        val summaryEnd = summaryPadding.calculateEndPadding(layoutDirection)
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) {
                    expanded = !expanded
                    if (!expanded) {
                        dismissKeyboard()
                        editingServing = false
                        onQuantityEditingDone?.invoke()
                    }
                }
                .padding(summaryPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // `.a-pillrow` of the mockup: label in `body` muted, value in
            // `body` `on-surface`, muted chevron.
            Text(
                stringResource(R.string.sheet_quantity),
                style = AvenType.body,
                color = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            if (isLoadingUnits && unitOptions.isEmpty()) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            } else if (inlineQuantityInput && !expanded) {
                InlineQuantityField(
                    quantityText = quantityText,
                    onQuantityChange = onQuantityChange,
                    contentDescription = stringResource(R.string.sheet_quantity),
                    enabled = enabled,
                    onEditingDone = onQuantityEditingDone,
                )
                Spacer(Modifier.width(AvenSpace.s8))
                Text(
                    selectedUnitLabel,
                    style = AvenType.body,
                    color = AvenTheme.colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
            } else {
                Text(
                    summaryValue,
                    style = AvenType.body.tabular(),
                    color = AvenTheme.colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
            }
            if (expanded && canCustomizeServing && !editingServing) {
                Icon(
                    AvenIcons.Filled.Edit,
                    contentDescription = stringResource(R.string.cd_edit_serving),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable {
                            dismissKeyboard()
                            editingServing = true
                        },
                )
                Spacer(Modifier.width(8.dp))
            }
            Icon(
                AvenIcons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier
                    .size(AvenSize.iconSm)
                    .graphicsLayer { rotationZ = rotation },
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = AppMotion.spatialSpring()),
            exit = shrinkVertically(animationSpec = AppMotion.spatialSpring()),
        ) {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = summaryStart, end = summaryEnd, bottom = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val quantityValue = currentQty.coerceIn(0.1, maxQuantity)
                    val onQuantityValue: (Double) -> Unit = { newVal ->
                        onQuantityChange(ServingUnitOption.formatQuantity(newVal))
                    }
                    if (showUnitWheel) {
                        // Quantity and unit wheels under ONE band (design v3).
                        WheelFrame {
                            SplitDecimalWheelPicker(
                                value = quantityValue,
                                onValueChange = onQuantityValue,
                                min = 0,
                                max = maxQuantity.toInt(),
                                unit = null,
                                showSelectionHighlight = false,
                                initialTyped = focusAmountOnOpen,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            UnitWheelPicker(
                                options = unitOptions,
                                selectedId = selectedUnitId,
                                onSelect = onSelectedUnitChange,
                                showSelectionHighlight = false,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                    } else {
                        SplitDecimalWheelPicker(
                            value = quantityValue,
                            onValueChange = onQuantityValue,
                            min = 0,
                            max = maxQuantity.toInt(),
                            unit = selectedUnitLabel,
                            initialTyped = focusAmountOnOpen,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (isLoadingUnits && unitOptions.isEmpty()) {
                    SheetHairline()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            stringResource(R.string.entry_analysis_inferring_units),
                            style = AvenType.body,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (canCustomizeServing && editingServing) {
                    SheetHairline()
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.sheet_serving_custom_name),
                                style = AvenType.body,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(92.dp)
                            )
                            BasicTextField(
                                value = servingNameDraft,
                                onValueChange = { servingNameDraft = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = AvenType.bodyLg.fontSize,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.sheet_serving_custom_grams),
                                style = AvenType.body,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(92.dp)
                            )
                            BasicTextField(
                                value = servingGramsDraft,
                                onValueChange = {
                                    servingGramsDraft = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = AvenType.bodyLg.fontSize,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.unit_g),
                                style = AvenType.body,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                AvenIcons.Filled.Check,
                                contentDescription = stringResource(R.string.cd_apply_serving_edit),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        dismissKeyboard()
                                        if (pushServingEdit()) editingServing = false
                                    }
                            )
                            if (!selectedOption.isGramUnit) {
                                Spacer(Modifier.width(10.dp))
                                Icon(
                                    AvenIcons.Filled.Delete,
                                    contentDescription = stringResource(R.string.cd_remove_serving_unit),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            dismissKeyboard()
                                            ServingUnitOption.servingRemove(
                                                selectedUnitId = selectedUnitId,
                                                selectedOption = selectedOption,
                                                unitOptions = unitOptions,
                                            )?.let { result ->
                                                onUnitOptionsChange?.invoke(result.options, result.updated.id)
                                                editingServing = false
                                            }
                                        }
                                )
                            }
                        }
                    }
                } else if (!selectedOption.isGramUnit) {
                    SheetHairline()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.label_total), style = AvenType.bodyLg, modifier = Modifier.weight(1f))
                        Text(
                            "~${MacroValueFormatter.string(servingSizeGrams)} $gramUnit",
                            style = AvenType.bodyLg,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * The « Repas » row of the food sheets (`.a-pillrow` button of the mockup's
 * `reviewSheet`): the label in `body` `on-surface-variant`, the meal's name
 * in `body` `on-surface` and a muted `expand_more` 20; tapping opens the meal
 * menu under the value. [enabled] false keeps the row inert (analysis still
 * running).
 */
@Composable
internal fun SheetMealPickerRow(
    mealType: String,
    onMealTypeChange: (String) -> Unit,
    includeOther: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = AvenTheme.colors
    var expanded by remember { mutableStateOf(false) }
    SheetPillRow(
        onClick = { if (enabled) expanded = true },
        onClickLabel = stringResource(R.string.cd_change_meal_type),
        stateDescription = stringResource(
            if (expanded && enabled) R.string.cd_expanded else R.string.cd_collapsed,
        ),
    ) {
        Text(
            stringResource(R.string.sheet_meal),
            style = AvenType.body,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = AvenSpace.s12),
        )
        // The menu anchors on this cluster, so it opens under the value.
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AvenSpace.s4),
            ) {
                Text(
                    mealLabel(mealType),
                    style = AvenType.body,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    AvenIcons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(AvenSize.iconSm),
                )
            }
            SheetGlassDropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = { expanded = false },
                menuWidth = MealMenuWidth,
            ) {
                for (m in pickerMealIds(includeOther = includeOther)) {
                    SheetGlassDropdownMenuItem(
                        label = mealLabel(m),
                        leadingIcon = sheetMealIcon(m),
                        selected = m == mealType,
                        onClick = {
                            onMealTypeChange(m)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

/**
 * An error line of the food sheets: the `error` icon (20) then the message in
 * `body`, both in the `error` role (never a raw red).
 */
@Composable
internal fun SheetErrorLine(message: String, modifier: Modifier = Modifier) {
    val colors = AvenTheme.colors
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            AvenIcons.Filled.Error,
            contentDescription = null,
            tint = colors.error,
            modifier = Modifier.size(AvenSize.iconSm),
        )
        Text(message, style = AvenType.body, color = colors.error, modifier = Modifier.weight(1f))
    }
}

/** Width of the meal menu of [SheetMealPickerRow]. */
private val MealMenuWidth = 184.dp

/**
 * A label / value row of the food sheets (`.a-pillrow` of the mockup): the
 * label in `body` `on-surface-variant`, the value in `body` `on-surface`
 * (tabular figures) at the end. [onClick] makes it a button (time, date).
 */
@Composable
internal fun SheetValueRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
) {
    SheetPillRow(onClick = onClick, onClickLabel = onClickLabel) {
        Text(
            label,
            style = AvenType.body,
            color = AvenTheme.colors.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = AvenSpace.s12),
        )
        Text(
            value,
            style = AvenType.body.tabular(),
            color = AvenTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Flat card of the food sheets (`.a-card.flat`, nutrition and totals of the
 * mockup): `surface-container`, 0.5 `outline-variant`, `radius-xl`, 14 / 16
 * padding. [onClick] makes it a button (the review's card opens the editable
 * values); [stateDescription] announces that state.
 */
@Composable
internal fun SheetFlatCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    stateDescription: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = AvenTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .avenFocusRing(interaction, cornerRadius = AvenCardRadius)
            .clip(AvenCardShape)
            .background(colors.surfaceContainer)
            .border(AvenSize.hairline, colors.outlineVariant, AvenCardShape)
            .then(
                if (stateDescription != null) {
                    Modifier.semantics { this.stateDescription = stateDescription }
                } else {
                    Modifier
                },
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = AvenSpace.s16, vertical = FlatCardVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** `.a-card.flat` vertical padding in the food sheets (14). */
private val FlatCardVerticalPadding = 14.dp

@Composable
internal fun SheetNutritionRow(
    label: String,
    value: String,
    unit: String,
    dim: Boolean = false,
    accentColor: Color? = null,
) {
    val labelColor = accentColor?.let {
        if (dim) it.copy(alpha = 0.7f) else it
    } ?: if (dim) {
        AvenTheme.colors.onSurfaceVariant
    } else {
        AvenTheme.colors.onSurface
    }
    val valueColor = accentColor ?: AvenTheme.colors.onSurface
    Row(
        Modifier.fillMaxWidth().padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = AvenType.bodyLg,
            color = labelColor,
            modifier = Modifier.weight(1f)
        )
        // Numbers in `num-sm` (tabular), the unit in `body` beside them.
        Text(
            value,
            style = AvenType.numSm,
            color = valueColor
        )
        Spacer(Modifier.width(AvenSpace.s4))
        Text(
            unit,
            style = AvenType.body,
            color = AvenTheme.colors.onSurfaceVariant,
            modifier = Modifier.width(36.dp)
        )
    }
}

@Composable
internal fun SheetHairline() {
    Box(
        Modifier
            .padding(start = AvenSpace.s16)
            .fillMaxWidth()
            .height(AvenSize.hairline)
            .background(AvenTheme.colors.outlineVariant)
    )
}

@Composable
internal fun SheetGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    menuWidth: Dp? = null,
    /** Shift from the anchor's start edge — used to centre a menu on its anchor. */
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    // SheetGlassDropdownMenu (design system step 5): `glass-menu`,
    // `radius-md` (12), hairline, soft shadow, 180 to 280 wide.
    val shape = MaterialTheme.shapes.medium
    val sizedModifier = if (menuWidth != null) {
        modifier.width(menuWidth)
    } else {
        modifier.widthIn(min = GlassMenuMinWidth, max = GlassMenuMaxWidth)
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        shape = shape,
        containerColor = glassMenuColor(),
        tonalElevation = 0.dp,
        shadowElevation = GlassMenuShadow,
        border = BorderStroke(AvenSize.hairline, AvenTheme.colors.outlineVariant),
        modifier = sizedModifier.padding(vertical = AvenSpace.s4),
        content = content
    )
}

private val GlassMenuMinWidth = 180.dp
private val GlassMenuMaxWidth = 280.dp
private val GlassMenuShadow = 3.dp

@Composable
internal fun SheetGlassDropdownMenuItem(
    label: String,
    selected: Boolean = false,
    leadingIcon: ImageVector? = null,
    reserveSelectionSlot: Boolean = false,
    /** Destructive action ("Delete"): label and icon in `error`. */
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    // Menu item: 48 high, 16 margins, optional 20 icon, `body` label (600 when
    // selected), check in `primary`. Hover/press layers come from the ripple.
    val colors = AvenTheme.colors
    val contentColor = if (destructive) colors.error else colors.onSurface
    val iconTint = if (destructive) colors.error else colors.primary
    val itemInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AvenSize.touch)
            .avenFocusRing(itemInteraction, cornerRadius = AvenRadius.xs)
            .clickable(interactionSource = itemInteraction, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            leadingIcon != null -> {
                Icon(
                    leadingIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(AvenSize.iconSm)
                )
                Spacer(Modifier.width(AvenSpace.s12))
            }
            reserveSelectionSlot -> {
                Box(Modifier.size(AvenSize.iconSm), contentAlignment = Alignment.Center) {
                    if (selected) {
                        Icon(
                            AvenIcons.Filled.Check,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(AvenSize.iconSm)
                        )
                    }
                }
                Spacer(Modifier.width(AvenSpace.s12))
            }
        }

        Text(
            label,
            style = AvenType.body,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (selected && leadingIcon != null) {
            Spacer(Modifier.width(AvenSpace.s8))
            Icon(
                AvenIcons.Filled.Check,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(AvenSize.iconSm)
            )
        }
    }
}

/**
 * No-op [OverscrollEffect]: no glow, no stretch, no animations. Used on long
 * sheet lists whose default stretch overscroll spring can get stuck oscillating
 * (endless bounce at the list edge after an overshooting fling until a tap
 * cancels it) when combined with the modal sheet's nested scroll handling.
 *
 * [applyToScroll] must forward the delta to [consume]: the callback performs
 * the actual scroll (nested-scroll pre/post dispatch included). Returning
 * `Offset.Zero` without calling it silently swallows every drag/fling delta —
 * the list never scrolls (foundation's own NoOp does the same forwarding).
 */
private val NoOpOverscrollEffect: OverscrollEffect = object : OverscrollEffect {
    override fun applyToScroll(
        delta: Offset,
        source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
        consume: (Offset) -> Offset,
    ): Offset = consume(delta)

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        performFling(velocity)
    }

    override val isInProgress: Boolean = false
}

/** Renders [content] with the stretch/glow overscroll effect disabled. */
@Composable
internal fun WithoutOverscroll(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalOverscrollFactory provides object : OverscrollFactory {
            override fun createOverscrollEffect(): OverscrollEffect = NoOpOverscrollEffect
            override fun equals(other: Any?): Boolean = this === other
            override fun hashCode(): Int = System.identityHashCode(this)
        },
        content = content,
    )
}

internal fun sheetMealIcon(mealId: String): ImageVector =
    sheetMealIcon(MealType.iconMeal(mealId))

@Composable
private fun rememberedMealCatalog(): app.chompass.models.MealCatalog {
    val app = LocalContext.current.applicationContext as? ChompassApp
    if (app == null) return CurrentMealCatalog.value
    val catalog by app.container.prefs.mealCatalog.collectAsState(initial = CurrentMealCatalog.value)
    return catalog
}

@Composable
internal fun mealLabel(mealId: String): String {
    val def = rememberedMealCatalog().def(mealId)
    val custom = def?.label?.trim().orEmpty()
    if (custom.isNotEmpty()) return custom
    val builtin = MealType.fromId(mealId)
    return if (builtin != null) stringResource(builtin.displayNameRes) else mealId
}

@Composable
internal fun pickerMealIds(includeOther: Boolean = false): List<String> {
    val enabled = rememberedMealCatalog().enabledForPicker().map { it.id }
    val ids = enabled.ifEmpty { listOf(MealType.SNACK.id) }
    return if (includeOther && MealType.OTHER.id !in ids) ids + MealType.OTHER.id else ids
}

internal fun sheetMealIcon(meal: MealType): ImageVector = when (meal) {
    MealType.BREAKFAST -> AvenIcons.Filled.WbTwilight
    MealType.LUNCH -> AvenIcons.Filled.WbSunny
    MealType.DINNER -> AvenIcons.Filled.Bedtime
    MealType.SNACK -> AvenIcons.Filled.LocalCafe
    MealType.OTHER -> AvenIcons.Filled.Restaurant
}
