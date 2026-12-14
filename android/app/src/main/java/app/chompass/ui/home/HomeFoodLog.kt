package app.chompass.ui.home

import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import app.chompass.ui.components.pressScale
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.chompass.ui.theme.tabular
import app.chompass.models.MacroValueFormatter
import app.chompass.ui.components.MacroLetters
import app.chompass.ui.components.AvenMiniBadge
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chompass.R
import app.chompass.models.FoodEntry
import app.chompass.models.FoodSource
import app.chompass.models.FoodLogMacroChip
import app.chompass.models.ServingUnitOption
import app.chompass.ui.components.rememberFoodThumbnail
import app.chompass.ui.components.energyText
import app.chompass.ui.components.gramsText
import app.chompass.ui.components.culinaryUnitLabels
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenType
import app.chompass.ui.util.clockTimePattern
import java.time.Instant
import java.time.ZoneId
import androidx.compose.ui.semantics.Role
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import app.chompass.ui.theme.AvenCardRadius
import app.chompass.ui.theme.AvenSquareShape

// ── Section headers / cards / rows ──────────────────────────────────

@Composable
internal fun SectionHeader(title: String) {
    // iOS Section header in .insetGrouped List renders the title in sentence case
    // (no uppercase transform), bold, ~22sp on the iOS calorie/food page. Match that.
    // Design v3: the mockup's group title (`.a-ghd`, `title-section`), 4 in from the
    // cards, 8 above them (`.a-grp` gap). The list puts the 24 between groups above it.
    Text(
        title,
        style = AvenType.titleSection,
        color = AvenTheme.colors.onSurface,
        maxLines = 2,
        modifier = Modifier
            .padding(start = AvenSpace.s20, end = AvenSpace.s20, bottom = AvenSpace.s8)
            .semantics { heading() },
    )
}

@Composable
internal fun MealSectionHeader(
    meal: String,
    totalCalories: Int? = null,
    totalProtein: Double = 0.0,
    totalCarbs: Double = 0.0,
    totalFat: Double = 0.0,
    totalFiber: Double = 0.0,
    totalSugar: Double = 0.0,
    macroChips: List<FoodLogMacroChip> = FoodLogMacroChip.DefaultSelection,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // iOS layout: small dim icon + sentence-case label, regular weight ~17sp.
    val nutritionCd = stringResource(R.string.nutrition_details_title)
    val calories = totalCalories
    val summaryOnOwnLine = calories != null && macroChips.size >= 4
    val headerInteraction = remember { MutableInteractionSource() }
    Column(
        modifier
            .fillMaxWidth()
            .pressScale(headerInteraction, enabled = onClick != null)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = headerInteraction, indication = LocalIndication.current, role = Role.Button, onClickLabel = nutritionCd, onClick = onClick)
                } else {
                    Modifier
                },
            )
    ) {
        // Mockup `.a-meal`: 4 in from the list card (20 from the screen), 4 above,
        // 8 above the list.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = AvenSpace.s20, end = AvenSpace.s20, top = AvenSpace.s4, bottom = if (summaryOnOwnLine) 0.dp else AvenSpace.s8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Meal icon in a 32dp `surface-container-high` bubble, title in
            // `title-section` (design system v2, Home diary).
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(AvenTheme.colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    sheetMealIcon(meal),
                    contentDescription = null,
                    tint = AvenTheme.colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                mealLabel(meal),
                modifier = Modifier.weight(1f),
                style = AvenType.titleSection,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = AvenTheme.colors.onSurface
            )
            // Combined nutrients for this meal (issue #103: chicken + pasta + sauce = one total)
            if (calories != null && !summaryOnOwnLine) {
                Text(
                    mealMacroSummary(calories, macroChips, totalProtein, totalCarbs, totalFat, totalFiber, totalSugar),
                    style = AvenType.caption,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (calories != null && macroChips.size >= 4) {
            Text(
                mealMacroSummary(calories, macroChips, totalProtein, totalCarbs, totalFat, totalFiber, totalSugar),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 62.dp, end = AvenSpace.s20, bottom = AvenSpace.s8),
                style = AvenType.caption,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun mealMacroSummary(
    totalCalories: Int,
    macroChips: List<FoodLogMacroChip>,
    totalProtein: Double,
    totalCarbs: Double,
    totalFat: Double,
    totalFiber: Double,
    totalSugar: Double,
): androidx.compose.ui.text.AnnotatedString {
    val chipGlyphs = macroChips.associateWith { stringResource(it.glyphRes()) }
    // Mockup `A.mealHeader`: kcal in `on-surface`, then the macro letters of
    // `A.mac` (value in the muted caption, bold letter in the macro's tone).
    return buildAnnotatedString {
        withStyle(SpanStyle(color = AvenTheme.colors.onSurface)) {
            append(energyText(totalCalories))
        }
        if (macroChips.isNotEmpty()) {
            append(" · ")
            macroChips.forEachIndexed { index, chip ->
                if (index > 0) append(' ')
                val value = chip.valueFromMeal(
                    totalProtein,
                    totalCarbs,
                    totalFat,
                    totalFiber,
                    totalSugar,
                ).roundToInt()
                // R21: carbs letters read macro-carbs-text.
                val color = chip.macroKind()?.textColor() ?: MaterialTheme.colorScheme.primary
                append(value.toString())
                append('\u200A')
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(chipGlyphs[chip].orEmpty()) }
            }
        }
    }
}

internal data class FoodLogMealGroup(
    val id: String,
    val meal: String,
    val entries: List<FoodEntry>
) {
    // Combined nutrients for this meal group (issue #103: chicken + pasta + sauce = one total).
    // Computed once at construction — per-access sumOf re-ran six list scans
    // on every recomposition of every meal header.
    val totalCalories: Int = entries.sumOf { it.calories }
    val totalProtein: Double = entries.sumOf { it.protein }
    val totalCarbs: Double = entries.sumOf { it.carbs }
    val totalFat: Double = entries.sumOf { it.fat }
    val totalFiber: Double = entries.sumOf { it.fiber ?: 0.0 }
    val totalSugar: Double = entries.sumOf { it.sugar ?: 0.0 }
}

/**
 * Groups diary rows for the home food log.
 *
 * - [FoodLogSortOrder.STANDARD]: meal slots Breakfast → Lunch → Dinner → Snack → Other,
 *   with oldest entries first inside each slot (latest meals last).
 * - [FoodLogSortOrder.LATEST_MEALS_FIRST]: contiguous meal-type runs after sorting by
 *   timestamp descending (newest meal group and newest items within a run first).
 *
 * Day entries from [app.chompass.data.FoodRepository.entriesForDate] arrive latest-first;
 * STANDARD must re-sort within each meal so the two modes stay opposites, not mixed.
 */
internal fun foodLogMealGroups(
    entries: List<FoodEntry>,
    sortOrder: FoodLogSortOrder
): List<FoodLogMealGroup> = when (sortOrder) {
    FoodLogSortOrder.STANDARD -> {
        val grouped = entries.groupBy { it.mealType }
        val order = app.chompass.models.CurrentMealCatalog.value.displayOrderIds()
        val known = order.mapNotNull { meal ->
                val mealEntries = grouped[meal].orEmpty()
                    .sortedWith(compareBy<FoodEntry> { it.timestamp }.thenBy { it.id })
                if (mealEntries.isEmpty()) null else FoodLogMealGroup(
                    id = "standard-$meal",
                    meal = meal,
                    entries = mealEntries
                )
            }
        val orphans = grouped.keys.filter { it !in order }.sorted().mapNotNull { meal ->
            val mealEntries = grouped[meal].orEmpty()
                .sortedWith(compareBy<FoodEntry> { it.timestamp }.thenBy { it.id })
            if (mealEntries.isEmpty()) null else FoodLogMealGroup(
                id = "standard-$meal",
                meal = meal,
                entries = mealEntries,
            )
        }
        known + orphans
    }
    FoodLogSortOrder.LATEST_MEALS_FIRST -> latestMealRuns(entries)
}

private fun latestMealRuns(entries: List<FoodEntry>): List<FoodLogMealGroup> {
    val sortedEntries = entries.sortedWith(
        compareByDescending<FoodEntry> { it.timestamp }.thenByDescending { it.id }
    )
    val groups = mutableListOf<FoodLogMealGroup>()
    var currentMeal: String? = null
    val currentEntries = mutableListOf<FoodEntry>()

    fun appendCurrentGroup() {
        val meal = currentMeal ?: return
        if (currentEntries.isEmpty()) return
        groups += FoodLogMealGroup(
            // Stable identity: anchored on the run's meal and newest entry id
            // (Codeberg #56). The old scheme embedded the run index
            // (`groups.size`), so ANY add/edit/delete renamed every run after
            // the change point and the LazyColumn tore down and re-parented
            // headers/rows on every meal-type edit — the exact reshuffle that
            // could drop a card from the composition on a slow device.
            // Unaffected runs now keep their key; a single entry moving between
            // meals only renames the source run (if it loses its newest entry)
            // and the destination run (if the moved entry becomes its newest).
            id = "latest-${meal}-${currentEntries.first().id}",
            meal = meal,
            entries = currentEntries.toList()
        )
    }

    for (entry in sortedEntries) {
        if (entry.mealType == currentMeal) {
            currentEntries += entry
        } else {
            appendCurrentGroup()
            currentMeal = entry.mealType
            currentEntries.clear()
            currentEntries += entry
        }
    }

    appendCurrentGroup()
    return groups
}

internal fun sectionCardShape(isFirst: Boolean, isLast: Boolean): RoundedCornerShape {
    // Grouped-list rounding: the meal card is a screen card (AvenCardRadius).
    return when {
        isFirst && isLast -> RoundedCornerShape(AvenCardRadius)
        isFirst -> RoundedCornerShape(topStart = AvenCardRadius, topEnd = AvenCardRadius)
        isLast -> RoundedCornerShape(bottomStart = AvenCardRadius, bottomEnd = AvenCardRadius)
        else -> AvenSquareShape
    }
}

/**
 * One row's slice of a list card that spans several LazyColumn items (mockup
 * `.a-list.low`): the `surface-container-low` fill (none when [transparent]:
 * the row paints its own), the card's 0.5 `outline-variant` border cut to
 * this slice (top and its corners on the first row, bottom on the last), and
 * a full-width hairline above every row but the first. One border around the
 * whole list, not one per row.
 */
@Composable
internal fun SectionCardWrapper(
    isFirst: Boolean,
    isLast: Boolean,
    transparent: Boolean = false,
    content: @Composable () -> Unit
) {
    val shape = sectionCardShape(isFirst, isLast)
    val line = AvenTheme.colors.outlineVariant
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(if (transparent) Color.Transparent else AvenTheme.colors.surfaceContainerLow)
            .drawWithContent {
                drawContent()
                val stroke = AvenSize.hairline.toPx()
                val radius = AvenCardRadius.toPx()
                // The whole card's outline, pushed past this slice's open
                // edges so only its own part lands inside the clip.
                val above = if (isFirst) 0f else 2 * radius + stroke
                val below = if (isLast) 0f else 2 * radius + stroke
                drawRoundRect(
                    color = line,
                    topLeft = Offset(stroke / 2f, stroke / 2f - above),
                    size = Size(size.width - stroke, size.height - stroke + above + below),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(width = stroke),
                )
                if (!isFirst) {
                    drawRect(line, topLeft = Offset.Zero, size = Size(size.width, stroke))
                }
            }
    ) { content() }
}

/** Shared Planned label for diary rows and the week-plan canvas. */
@Composable
internal fun DiaryPlannedChip() {
    Text(
        stringResource(R.string.diary_planned).uppercase(Locale.getDefault()),
        style = AvenType.overline,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .border(
                0.5.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                MaterialTheme.shapes.small,
            )
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/**
 * Swipe-to-action wrapper around FoodRow.
 *
 * - Swipe right-to-left (trailing) past threshold → delete (mirrors iOS swipeActions
 *   trailing destructive button).
 * - Swipe left-to-right (leading) past threshold → toggle favorite (mirrors iOS
 *   .swipeActions secondary heart button).
 * - Tap → open EditFoodEntrySheet (matches iOS .onTapGesture).
 *
 * The dismiss state is reset on a no-confirm swing-back so partial swipes don't
 * leave the row stuck mid-flight when the user releases short of the threshold.
 */
private class SwipeAction(val label: String, val action: () -> Unit)

@Composable
internal fun SwipeableFoodRow(
    entry: FoodEntry,
    isFavorite: Boolean,
    rowShape: RoundedCornerShape,
    macroChips: List<FoodLogMacroChip>,
    compact: Boolean = false,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit,
    /** Meal planning mode: planned rows show the chip and the Log-now action. */
    planningMode: Boolean = false,
    onLogNow: ((FoodEntry) -> Unit)? = null,
) {
    val density = LocalDensity.current
    var offsetPx by remember(entry.id) { mutableFloatStateOf(0f) }
    val deleteLabel = stringResource(R.string.home_swipe_delete)
    val favoriteLabel = stringResource(
        if (isFavorite) R.string.home_swipe_unfavorite else R.string.home_swipe_favorite
    )
    val logNowLabel = stringResource(R.string.entry_log_now)

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
    ) {
        val rowWidthPx = with(density) { maxWidth.toPx() }
        val maxSwipePx = rowWidthPx * 0.72f
        // Triggers are fractions of the row width so they stay reachable inside
        // maxSwipePx on every screen size (a fixed dp threshold can exceed the clamp
        // on narrow phones and make the action impossible to fire).
        val favoriteTriggerPx = rowWidthPx * 0.30f
        val deleteTriggerPx = rowWidthPx * 0.55f
        Box(Modifier.fillMaxWidth()) {
            SwipeBackground(offsetPx = offsetPx, isFavorite = isFavorite, rowShape = rowShape)
            val swipeInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetPx.roundToInt(), 0) }
                    .pointerInput(entry.id, maxSwipePx) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                offsetPx = (offsetPx + dragAmount).coerceIn(-maxSwipePx, maxSwipePx)
                            },
                            onDragEnd = {
                                val finalOffset = offsetPx
                                offsetPx = 0f
                                when {
                                    finalOffset <= -deleteTriggerPx -> onDelete()
                                    finalOffset >= favoriteTriggerPx -> onToggleFavorite()
                                }
                            },
                            onDragCancel = {
                                offsetPx = 0f
                            }
                        )
                    }
                    .pressScale(swipeInteraction)
                    .combinedClickable(
                        interactionSource = swipeInteraction,
                        indication = LocalIndication.current,
                        onClick = onTap,
                        onLongClick = onLongPress
                    )
                    .semantics {
                        // TalkBack fallback for the swipe gestures (UI-audit 2.7):
                        // expose delete/favorite as custom actions so screen-reader
                        // users can trigger them without swiping.
                        val actions = buildList {
                            add(SwipeAction(deleteLabel, onDelete))
                            add(SwipeAction(favoriteLabel, onToggleFavorite))
                            if (planningMode && entry.planned && onLogNow != null) {
                                add(SwipeAction(logNowLabel) { onLogNow(entry) })
                            }
                        }
                        customActions = actions.map { action ->
                            CustomAccessibilityAction(action.label) {
                                action.action()
                                true
                            }
                        }
                    }
            ) {
                FoodRow(
                    entry = entry,
                    isFavorite = isFavorite,
                    rowShape = rowShape,
                    macroChips = macroChips,
                    compact = compact,
                    planningMode = planningMode,
                    onLogNow = onLogNow,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.SwipeBackground(
    offsetPx: Float,
    isFavorite: Boolean,
    rowShape: RoundedCornerShape,
) {
    if (offsetPx == 0f) {
        Box(Modifier.matchParentSize())
        return
    }
    // Delete on `error-container`, favorite on `primary-container`, each icon
    // in its on-container tone (design system v2, FoodRow).
    val colors = AvenTheme.colors
    val (bg, icon, label) = if (offsetPx < 0f) {
        Triple(
            colors.errorContainer,
            AvenIcons.Filled.Delete,
            stringResource(R.string.home_swipe_delete)
        )
    } else {
        Triple(
            colors.primaryContainer,
            if (isFavorite) AvenIcons.Filled.FavoriteBorder else AvenIcons.Filled.Favorite,
            if (isFavorite) stringResource(R.string.home_swipe_unfavorite) else stringResource(R.string.home_swipe_favorite)
        )
    }
    val iconTint = if (offsetPx < 0f) colors.onErrorContainer else colors.onPrimaryContainer
    // iOS Mail-style trailing reveal, painted as the card's own background:
    // one full-row silhouette in the row's shape, the icon centered in the
    // strip the foreground has slid off of (maintainer finding M1 2026-10-08:
    // a separate reveal-width tile read as a second card next to the row).
    val widthPx = kotlin.math.abs(offsetPx)
    val widthDp = with(LocalDensity.current) { widthPx.toDp() }
    val alignment = if (offsetPx < 0f) Alignment.CenterEnd else Alignment.CenterStart

    Box(
        Modifier
            .matchParentSize()
            .background(bg, rowShape)
    ) {
        Box(
            Modifier
                .align(alignment)
                .fillMaxHeight()
                .width(widthDp),
            contentAlignment = Alignment.Center
        ) {
            if (widthPx > 24f) {
                Icon(icon, contentDescription = label, tint = iconTint)
            }
        }
    }
}

/**
 * One diary row (mockup `.a-food`): the thumbnail (56, or 72 in the classic
 * layout), then four lines: the name in `body` with the favourite heart, the
 * time in the muted caption (and « PLANNED » in planning mode), the kcal in
 * `num-sm` `kcal` with the portion muted beside it, the macro letters. The
 * row is opaque `surface-container-low` so the swipe reveal stays under it;
 * its list card ([SectionCardWrapper]) draws the border and hairlines.
 */
@Composable
internal fun FoodRow(
    entry: FoodEntry,
    isFavorite: Boolean = false,
    rowShape: RoundedCornerShape = RoundedCornerShape(AvenCardRadius),
    isSelected: Boolean = false,
    macroChips: List<FoodLogMacroChip> = FoodLogMacroChip.DefaultSelection,
    compact: Boolean = false,
    /** Meal planning mode: planned rows show the chip and the Log-now action. */
    planningMode: Boolean = false,
    onLogNow: ((FoodEntry) -> Unit)? = null,
) {
    val colors = AvenTheme.colors
    val ctx = LocalContext.current
    val timeFmt = remember(ctx) {
        DateTimeFormatter.ofPattern(clockTimePattern(ctx), Locale.getDefault())
            .withZone(ZoneId.systemDefault())
    }
    val container = (ctx.applicationContext as? app.chompass.ChompassApp)?.container
    val bitmap = rememberFoodThumbnail(entry.imageFilename, container?.imageStore)
    val rowFill = if (isSelected) {
        // Mockup `.a-food.sel`: primary-container at 60 % over the row, 2 primary inside.
        colors.primaryContainer.copy(alpha = 0.6f).compositeOver(colors.surfaceContainerLow)
    } else {
        colors.surfaceContainerLow
    }
        val echo = ServingUnitOption.homeDisplaySelection(
            entry.selectedServingUnit,
            entry.selectedServingQuantity,
            entry.servingSizeGrams?.takeIf { it > 0 },
            entry.servingUnitOptions,
        )
        val servingText = echo?.let { (qty, option) ->
            "${ServingUnitOption.formatQuantity(qty)} " + option.displayUnit(
                qty,
                stringResource(R.string.unit_serving),
                stringResource(R.string.unit_serving_plural),
                stringResource(R.string.unit_package),
                stringResource(R.string.unit_package_plural),
                culinaryUnitLabels(),
            ) + (entry.servingSizeGrams?.takeIf { it > 0 }?.let { " (" + gramsText(it) + ")" } ?: "")
        } ?: entry.servingSizeGrams?.takeIf { it > 0 }?.let { gramsText(it) }
    val timeText = timeFmt.format(entry.timestamp).lowercase(Locale.getDefault())
    Row(
        Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(rowFill)
            .then(
                if (isSelected) Modifier.border(AvenSize.focus, colors.primary, rowShape) else Modifier,
            )
            .padding(horizontal = AvenSpace.s12, vertical = if (compact) AvenSpace.s8 else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12)
    ) {
        Box(
            Modifier
                // Compact 44 (`size-thumb-sm`), classic 72 (`size-thumb-lg`), radius-md.
                .size(if (compact) AvenSize.thumbSm else AvenSize.thumbLg)
                .clip(MaterialTheme.shapes.medium)
                .background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            when {
                bitmap != null -> androidx.compose.foundation.Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = entry.name,
                    contentScale = if (entry.source == FoodSource.BARCODE) {
                        androidx.compose.ui.layout.ContentScale.Fit
                    } else {
                        androidx.compose.ui.layout.ContentScale.Crop
                    },
                    modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium)
                )
                entry.emoji != null -> Text(entry.emoji ?: "", fontSize = if (compact) 22.sp else 36.sp)
                else -> Icon(
                    AvenIcons.Filled.Restaurant,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(if (compact) 20.dp else 28.dp)
                )
            }
        }

        if (compact) {
            CompactFoodRowText(
                modifier = Modifier.weight(1f),
                entry = entry,
                isFavorite = isFavorite,
                timeText = timeText,
                servingText = servingText,
                macroChips = macroChips,
                showPlanned = planningMode && entry.planned,
            )
        } else Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    entry.name,
                    style = AvenType.body,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isFavorite) {
                    Icon(
                        AvenIcons.Filled.Favorite,
                        contentDescription = stringResource(R.string.cd_favorited),
                        tint = colors.primary,
                        modifier = Modifier.size(AvenSize.iconXs)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    timeText,
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                )
                if (planningMode && entry.planned) {
                    AvenMiniBadge(stringResource(R.string.diary_planned).uppercase(Locale.getDefault()))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    energyText(entry.calories),
                    style = AvenType.numSm,
                    color = colors.kcal,
                    maxLines = 1,
                    softWrap = false,
                )
                if (servingText != null) {
                    Text(
                        servingText,
                        style = AvenType.caption,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            if (macroChips.isNotEmpty()) {
                FoodRowMacroLetters(macroChips, entry)
            }
        }

        if (planningMode && entry.planned && onLogNow != null) {
            // Mockup `.a-plus`: check_circle 24 in `primary`, 48 target.
            IconButton(onClick = { onLogNow(entry) }) {
                Icon(
                    AvenIcons.Outlined.CheckCircle,
                    contentDescription = stringResource(R.string.entry_log_now),
                    tint = colors.primary,
                    modifier = Modifier.size(AvenSize.icon),
                )
            }
        }
    }
}

/**
 * Compact food-log row text: two lines instead of four. Name (+ favorite,
 * planned badge) with the time at the trailing edge; then kcal and serving
 * with the macro letters at the trailing edge.
 */
@Composable
private fun CompactFoodRowText(
    modifier: Modifier,
    entry: FoodEntry,
    isFavorite: Boolean,
    timeText: String,
    servingText: String?,
    macroChips: List<FoodLogMacroChip>,
    showPlanned: Boolean,
) {
    val colors = AvenTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                entry.name,
                style = AvenType.body,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isFavorite) {
                Icon(
                    AvenIcons.Filled.Favorite,
                    contentDescription = stringResource(R.string.cd_favorited),
                    tint = colors.primary,
                    modifier = Modifier.size(AvenSize.iconXs)
                )
            }
            if (showPlanned) {
                AvenMiniBadge(stringResource(R.string.diary_planned).uppercase(Locale.getDefault()))
            }
            Text(
                timeText,
                style = AvenType.caption.tabular(),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                energyText(entry.calories),
                style = AvenType.numSm,
                color = colors.kcal,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                servingText.orEmpty(),
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (macroChips.isNotEmpty()) {
                FoodRowMacroLetters(macroChips, entry)
            }
        }
    }
}

/**
 * The row's macro letters (mockup `A.mac`): the shared [MacroLetters] for the
 * default protein / carbs / fat, the same look for any other pick of the
 * Settings chips (fiber, sugar): value in the muted caption, bold letter in
 * the nutrient's text tone.
 */
@Composable
private fun FoodRowMacroLetters(chips: List<FoodLogMacroChip>, entry: FoodEntry) {
    if (chips == FoodLogMacroChip.DefaultSelection) {
        MacroLetters(protein = entry.protein, carbs = entry.carbs, fat = entry.fat)
        return
    }
    val colors = AvenTheme.colors
    val glyphs = chips.map { stringResource(it.glyphRes()) }
    val names = chips.map { stringResource(it.kindLabelRes()) }
    val grams = chips.map { gramsText(it.valueFrom(entry)) }
    val description = chips.indices.joinToString(", ") { i -> names[i] + " " + grams[i] }
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
    ) {
        chips.forEachIndexed { i, chip ->
            val letterColor = chip.macroKind()?.textColor() ?: colors.primary
            Text(
                buildAnnotatedString {
                    append(MacroValueFormatter.string(chip.valueFrom(entry)))
                    append('\u200A')
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = letterColor)) {
                        append(glyphs[i])
                    }
                },
                style = AvenType.caption.tabular(),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Static swipe-reveal layout for release screenshot previews (no gesture state). */
@Composable
internal fun SwipeRevealScreenshotContent() {
    val entry = FoodEntry(
        name = "Greek yogurt with berries",
        calories = 280,
        protein = 22.0,
        carbs = 32.0,
        fat = 6.0,
        timestamp = Instant.parse("2026-06-15T12:00:00Z"),
        source = FoodSource.MANUAL,
        emoji = "\uD83E\uDD63",
    )
    Column(
        Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Single-row group: all four card corners rounded — delete reveal.
        SwipeRevealRow(entry, offsetPx = -400f, isFavorite = false, isFirst = true, isLast = true)
        // First row of a group (top corners rounded) — delete reveal.
        SwipeRevealRow(entry, offsetPx = -320f, isFavorite = false, isFirst = true, isLast = false)
        // Last row of a group (bottom corners rounded) — favorite reveal.
        SwipeRevealRow(entry, offsetPx = 320f, isFavorite = false, isFirst = false, isLast = true)
    }
}

/** Mirrors the SwipeableFoodRow structure (SectionCardWrapper clip + offset card). */
@Composable
private fun SwipeRevealRow(
    entry: FoodEntry,
    offsetPx: Float,
    isFavorite: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
) {
    val rowShape = sectionCardShape(isFirst, isLast)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(rowShape)
    ) {
        SwipeBackground(offsetPx = offsetPx, isFavorite = isFavorite, rowShape = rowShape)
        Box(Modifier.offset { IntOffset(offsetPx.roundToInt(), 0) }) {
            FoodRow(entry = entry, isFavorite = isFavorite, rowShape = rowShape)
        }
    }
}
