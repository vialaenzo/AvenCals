package app.chompass.ui.components

import app.chompass.ui.icons.AvenIcons
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AvenTheme
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.gestures.snapping.snapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import app.chompass.ui.theme.AvenFieldShape
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.BuildConfig
import app.chompass.R
import app.chompass.models.ServingUnitOption
import app.chompass.models.MacroValueFormatter
import app.chompass.models.LocaleFormat
import app.chompass.ui.theme.AvenType
import kotlinx.coroutines.flow.distinctUntilChanged
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import app.chompass.models.UnitFormat
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.SemanticsProperties

import kotlin.math.roundToInt

/** Height of one wheel row (`.a-wheel`, rows of 40). */
internal val WHEEL_ROW_HEIGHT = 40.dp
private const val VISIBLE_ITEMS = 5
/** Height of a wheel: five rows (200). */
private val WHEEL_HEIGHT = WHEEL_ROW_HEIGHT * VISIBLE_ITEMS
/** Typed-entry field that replaces the wheel on tap: keeps a 48 touch target. */
internal val TYPE_FIELD_HEIGHT = AvenSize.touch
/** Unit wheels and other tiny ranges: kill ballistic fling so a flick is one row. */
private const val SHORT_LIST_ITEM_COUNT = 5
/** Top and bottom fades of the wheel (64 each). */
private val WheelFadeHeight = 64.dp
/** Narrowest wheel column (`.wheel-col`, min-width 64). */
private val WheelColumnMinWidth = 64.dp
/** Side room around the widest label of a column. */
private val WheelColumnPadding = AvenSpace.s8
/** Gap between columns, separators and the unit (`.a-wheel`, gap 4). */
private val WheelGap = AvenSpace.s4
/** Narrowest unit label slot (`min-width: 40px` in the mockup). */
private val WheelUnitMinWidth = 40.dp
/** Inset of the selection band from the wheel sides (8). */
private val WheelBandInset = AvenSpace.s8
/** Opacity of the `primary-container` selection band (prototype: 70 %, decision over the README's 40 %). */
private const val WheelBandAlpha = 0.7f
/** Columns longer than this measure their width on a sample of labels (the ends included). */
private const val WheelWidthSampleCount = 32

/**
 * Frame shared by every wheel (`.a-wheel` of the design v3 mockup): 200 high
 * (five rows of 40), ONE selection band (`primary-container` at 70 %,
 * `radius-md`, 8 from the sides) behind all its columns, and 64 fades at the
 * top and bottom. [content] is a [RowScope]: wheel columns ([WheelPicker] with
 * `showSelectionHighlight = false`), separators ([WheelSeparator]) and the
 * unit ([WheelUnitLabel]), laid out as one group centred in the frame, 4
 * apart. Give columns `Modifier.weight(1f, fill = false)` so a narrow frame
 * shrinks them instead of pushing the unit out.
 *
 * @param fadeColor colour the rows fade to. [Color.Unspecified] (default)
 *   fades the rows themselves to transparent, so the wheel melts into
 *   whatever it sits on (glass sheet, card, dialog). Pass a solid colour to
 *   paint the mockup's `--wheel-bg` gradient instead.
 */
@Composable
fun WheelFrame(
    modifier: Modifier = Modifier,
    fadeColor: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(WHEEL_HEIGHT),
        contentAlignment = Alignment.Center,
    ) {
        WheelSelectionHighlight()
        Row(
            Modifier
                .fillMaxSize()
                .wheelFade(fadeColor),
            horizontalArrangement = Arrangement.spacedBy(WheelGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Top and bottom fades of [WheelFrame] (64 each): a painted gradient, or an alpha mask when unspecified. */
private fun Modifier.wheelFade(fadeColor: Color): Modifier =
    if (fadeColor.isSpecified) {
        drawWithContent {
            drawContent()
            val fade = WheelFadeHeight.toPx().coerceAtMost(size.height / 2f)
            val clear = fadeColor.copy(alpha = 0f)
            drawRect(
                brush = Brush.verticalGradient(listOf(fadeColor, clear), startY = 0f, endY = fade),
                size = Size(size.width, fade),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(clear, fadeColor),
                    startY = size.height - fade,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height - fade),
                size = Size(size.width, fade),
            )
        }
    } else {
        graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (size.height <= 0f) return@drawWithContent
                val fade = (WheelFadeHeight.toPx() / size.height).coerceAtMost(0.5f)
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        fade to Color.Black,
                        1f - fade to Color.Black,
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
    }

/**
 * Unit next to the numbers of a wheel (« kcal », « kg »): `label` in
 * `on-surface-variant`, in a slot of at least 40 so the group keeps its
 * balance.
 */
@Composable
fun WheelUnitLabel(unit: String, modifier: Modifier = Modifier) {
    Text(
        unit,
        style = AvenType.label,
        color = AvenTheme.colors.onSurfaceVariant,
        modifier = modifier.widthIn(min = WheelUnitMinWidth),
        maxLines = 1,
        softWrap = false,
    )
}

/** Separator between two columns of a wheel (decimal comma, clock colon): `num-md` in `on-surface`. */
@Composable
fun WheelSeparator(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = AvenType.numMd,
        color = AvenTheme.colors.onSurface,
        modifier = modifier,
        maxLines = 1,
    )
}

/**
 * Scrolling wheel picker (`.a-wheel` of the design v3 mockup). Items snap to
 * the centre row. Every row reads `num-md` (20/24 bold); only the colour
 * changes: `on-surface` on the selected row, `on-surface-variant` elsewhere.
 *
 * By default the wheel draws its own [WheelFrame] (200 high, the band, the
 * fades) with the column and the optional [unit] centred as a group. With
 * [showSelectionHighlight] = false it is a bare column for a parent
 * [WheelFrame] that holds several columns under one band.
 */
@Composable
fun <T> WheelPicker(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> String = { it.toString() },
    /**
     * When false, the wheel is a bare column without frame, band or fades:
     * put it inside a [WheelFrame] next to its sibling columns.
     */
    showSelectionHighlight: Boolean = true,
    onCenterTap: (() -> Unit)? = null,
    /** Unit right next to the numbers (« kcal »), see [WheelUnitLabel]. */
    unit: String? = null,
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    if (items.isEmpty()) return
    if (showSelectionHighlight) {
        WheelFrame(modifier = modifier, fadeColor = fadeColor) {
            WheelColumn(items, selected, onSelect, label, onCenterTap, Modifier.weight(1f, fill = false))
            if (unit != null) WheelUnitLabel(unit)
        }
    } else if (unit != null) {
        Row(
            modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WheelGap),
        ) {
            WheelColumn(items, selected, onSelect, label, onCenterTap, Modifier.weight(1f, fill = false))
            WheelUnitLabel(unit)
        }
    } else {
        WheelColumn(items, selected, onSelect, label, onCenterTap, modifier)
    }
}

/**
 * One column of a wheel: the snapping list, 200 high, as wide as its widest
 * label (at least 64). No band and no fade: [WheelFrame] draws them once for
 * all its columns.
 */
@Composable
internal fun <T> WheelColumn(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    onCenterTap: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val initialIndex = items.indexOf(selected).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    // Always compose both flings so a list that grows past SHORT_LIST_ITEM_COUNT
    // (custom unit added) does not change the remember count.
    val defaultFling = rememberSnapFlingBehavior(lazyListState = listState)
    val shortDecay = remember { exponentialDecay<Float>(frictionMultiplier = 8f) }
    val shortSnap = remember { spring<Float>(stiffness = Spring.StiffnessMediumLow) }
    val shortProvider = remember(listState) { SnapLayoutInfoProvider(lazyListState = listState) }
    val shortFling = remember(shortProvider, shortDecay, shortSnap) {
        snapFlingBehavior(
            snapLayoutInfoProvider = shortProvider,
            decayAnimationSpec = shortDecay,
            snapAnimationSpec = shortSnap,
        )
    }
    val fling = if (items.size <= SHORT_LIST_ITEM_COUNT) shortFling else defaultFling

    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val centerIndex by remember {
        derivedStateOf { listState.centeredIndex() ?: listState.firstVisibleItemIndex }
    }

    // rememberUpdatedState forwards the latest onSelect / selected into the
    // LaunchedEffect without restarting it. Without this, the effect captures
    // the first-composition closure and fires stale state when sibling wheels
    // (e.g. year + day in a date picker) move independently.
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selected)
    val currentItems by rememberUpdatedState(items)

    // Commit the centered row whenever it changes, settle or mid-scroll.
    // centeredIndex() is the capsule row (unlike firstVisibleItemIndex, which
    // is the top visible row — Codeberg #42), so mid-scroll commits are safe
    // and keep the caller's state in sync with the visible highlight. Waiting
    // for the snap to settle let a Save button fire while the wheel was still
    // animating, persisting the pre-scroll value (fast-start time, water goal,
    // reminder lead minutes). The external-follow effect below is guarded by
    // isScrollInProgress, so these commits never fight the user's gesture.
    LaunchedEffect(listState) {
        snapshotFlow { listState.centeredIndex() }
            .distinctUntilChanged()
            .collect { idx ->
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                val snapped = currentItems.getOrNull(idx ?: return@collect) ?: return@collect
                if (snapped != currentSelected) currentOnSelect(snapped)
            }
    }

    // Follow externally-changed selection (e.g. Reset to Auto-balance in the
    // goals picker): the list state is pinned to the first composition's index,
    // so a programmatic change would otherwise leave the wheel on a stale row.
    // Skipped while the user is dragging — the gesture wins, and the scroll
    // collector above re-syncs the parent state when it settles.
    LaunchedEffect(selected, items) {
        val targetIndex = items.indexOf(selected)
        if (targetIndex >= 0 &&
            listState.centeredIndex() != targetIndex &&
            !listState.isScrollInProgress
        ) {
            listState.scrollToItem(targetIndex)
        }
    }

    // Column width: the widest label in `num-md` (sampled on long numeric
    // ranges, whose ends carry the most digits), at least 64. A fixed width
    // keeps the centred group still while the wheel turns.
    val sampleLabels = wheelWidthSampleIndices(items.size).map { label(items[it]) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val rowStyle = AvenType.numMd
    val columnWidth = remember(sampleLabels, rowStyle, density) {
        val widest = sampleLabels.maxOfOrNull { text ->
            measurer.measure(text, rowStyle, maxLines = 1, softWrap = false).size.width
        } ?: 0
        with(density) { widest.toDp() } + WheelColumnPadding * 2
    }.coerceAtLeast(WheelColumnMinWidth)

    // A11y (audit H1): focus on the wheel container announces the live center
    // value as the state, so TalkBack reads the picker without scrolling it.
    val currentStateLabel = label(selected)
    Box(
        modifier = modifier
            .width(columnWidth)
            .height(WHEEL_HEIGHT)
            .semantics {
                stateDescription = currentStateLabel
                // Debug-only: dumps otherwise show only the centered row, which
                // can differ from the committed selection mid-scroll.
                if (BuildConfig.DEBUG) contentDescription = "wheel value: $currentStateLabel"
            },
        contentAlignment = Alignment.Center
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = fling,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = WHEEL_ROW_HEIGHT * (VISIBLE_ITEMS / 2)),
            modifier = Modifier.fillMaxSize()
        ) {
            // Keyed by value: day lists change size (31→30) and an unkeyed
            // count-based item scope recycles rows across shifted positions
            // (stale animations/selection mid-scroll).
            items(items.size, key = { items[it] as Any }) { index ->
                val item = items[index]
                val isSelected = index == centerIndex
                val rowText = label(item)
                // Design v3: one size for every row (`num-md`); only the colour
                // tells the selected row apart.
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        AvenTheme.colors.onSurface
                    } else {
                        AvenTheme.colors.onSurfaceVariant
                    },
                    label = "wheelTextColor"
                )
                Box(
                    modifier = Modifier
                        .height(WHEEL_ROW_HEIGHT)
                        .fillMaxWidth()
                        .then(
                            if (isSelected && onCenterTap != null) {
                                Modifier.clickable(onClick = onCenterTap)
                            } else {
                                Modifier
                            }
                        )
                        // A11y (audit H1): each row announces its label and
                        // selected state; contentDescription replaces the bare
                        // text announcement TalkBack had before.
                        .semantics(mergeDescendants = true) {
                            this[SemanticsProperties.Selected] = isSelected
                            // Debug builds append the real selected state: the
                            // accessibility bridge reports selected="false" for
                            // every row, so the label is the only dump-visible
                            // channel. Release keeps the normal announced label.
                            contentDescription =
                                if (BuildConfig.DEBUG && isSelected) "$rowText, selected" else rowText
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        rowText,
                        style = AvenType.numMd,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Indices whose labels size a wheel column: all of them, or an even sample
 * that includes both ends. Independent of the selection, so the column keeps
 * its width while the wheel turns.
 */
internal fun wheelWidthSampleIndices(size: Int): List<Int> {
    if (size <= 0) return emptyList()
    if (size <= WheelWidthSampleCount) return (0 until size).toList()
    val step = (size - 1).toDouble() / (WheelWidthSampleCount - 1)
    return (0 until WheelWidthSampleCount).map { (it * step).roundToInt() }.distinct()
}

/** Day / month / year column in [DateWheelPicker]. */
enum class DateWheelColumn { DAY, MONTH, YEAR }

/**
 * Column order for [locale], from the best pattern for skeleton `dMMMMyyyy`.
 * First occurrence of d, M/L, and y wins. Missing fields append in day, month, year.
 */
fun dateWheelColumnOrder(locale: Locale): List<DateWheelColumn> =
    dateWheelColumnOrderFromPattern(DateFormat.getBestDateTimePattern(locale, "dMMMMyyyy"))

internal fun dateWheelColumnOrderFromPattern(pattern: String): List<DateWheelColumn> {
    val seen = mutableListOf<DateWheelColumn>()
    var quoted = false
    for (ch in pattern) {
        if (ch == '\'') {
            quoted = !quoted
            continue
        }
        if (quoted) continue
        val column = when (ch) {
            'd', 'D' -> DateWheelColumn.DAY
            'M', 'L' -> DateWheelColumn.MONTH
            'y', 'Y' -> DateWheelColumn.YEAR
            else -> null
        }
        if (column != null && column !in seen) seen += column
    }
    for (fallback in DateWheelColumn.entries) {
        if (fallback !in seen) seen += fallback
    }
    return seen
}

/**
 * Three date wheels. Column order follows the locale's best date pattern
 * (en: month, day, year; de: day, month, year). Any wheel change updates
 * the caller. The selection band spans all three columns. Center-tap flips
 * to typed digit entry ([DateTypeField]), mirroring [ClockTimeWheelPicker].
 */
@Composable
fun DateWheelPicker(
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    minYear: Int = 1920,
    maxYear: Int = LocalDate.now().year,
    modifier: Modifier = Modifier,
    onTypedDraftChange: (digits: String?) -> Unit = {},
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    val locale = Locale.getDefault()
    val months = remember { (1..12).toList() }
    val years = remember(minYear, maxYear) { (minYear..maxYear).toList().reversed() }
    val daysInMonth = remember(selected.year, selected.monthValue) {
        YearMonth.of(selected.year, selected.monthValue).lengthOfMonth()
    }
    val days = remember(daysInMonth) { (1..daysInMonth).toList() }
    val monthNames = remember(locale) {
        java.time.Month.entries.map { m ->
            m.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, locale)
                .replaceFirstChar { it.uppercase(locale) }
        }
    }
    val columnOrder = remember(locale) { dateWheelColumnOrder(locale) }
    val (typed, setTyped) = rememberMagnitudePickerMode()
    val typeCd = stringResource(R.string.picker_type_value)
    if (typed) {
        DateTypeField(
            date = selected,
            order = columnOrder,
            minYear = minYear,
            maxYear = maxYear,
            onChange = onSelect,
            onFlipToWheel = {
                onTypedDraftChange(null)
                setTyped(false)
            },
            onTypedDraftChange = onTypedDraftChange,
            contentDescription = typeCd,
            modifier = modifier,
        )
        return
    }
    MagnitudeWheelChrome(showHint = false, onType = { setTyped(true) }, modifier = modifier) {
        // One band and one pair of fades across the three columns.
        WheelFrame(fadeColor = fadeColor) {
            columnOrder.forEach { column ->
                when (column) {
                    DateWheelColumn.DAY -> WheelColumn(
                        items = days,
                        selected = selected.dayOfMonth.coerceAtMost(daysInMonth),
                        onSelect = { d -> onSelect(LocalDate.of(selected.year, selected.monthValue, d)) },
                        label = { it.toString() },
                        onCenterTap = { setTyped(true) },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    DateWheelColumn.MONTH -> WheelColumn(
                        items = months,
                        selected = selected.monthValue,
                        onSelect = { m ->
                            val clampedDay = selected.dayOfMonth.coerceAtMost(
                                YearMonth.of(selected.year, m).lengthOfMonth()
                            )
                            onSelect(LocalDate.of(selected.year, m, clampedDay))
                        },
                        label = { monthNames[it - 1] },
                        onCenterTap = { setTyped(true) },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    DateWheelColumn.YEAR -> WheelColumn(
                        items = years,
                        selected = selected.year,
                        onSelect = { y ->
                            val clampedDay = selected.dayOfMonth.coerceAtMost(
                                YearMonth.of(y, selected.monthValue).lengthOfMonth()
                            )
                            onSelect(LocalDate.of(y, selected.monthValue, clampedDay))
                        },
                        label = { it.toString() },
                        onCenterTap = { setTyped(true) },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

/**
 * Typed-mode date field: digits fill the locale's wheel column order
 * (en: MM/DD/YYYY, de: DD.MM.YYYY order as DD/MM/YYYY, ja: YYYY/MM/DD) and
 * the separators are drawn automatically, mirroring the clock field's
 * positional HHMM entry. A complete, valid date commits live; Done commits
 * whatever parses and keeps the previous value otherwise.
 */
@Composable
private fun DateTypeField(
    date: LocalDate,
    order: List<DateWheelColumn>,
    minYear: Int,
    maxYear: Int,
    onChange: (LocalDate) -> Unit,
    onFlipToWheel: () -> Unit,
    onTypedDraftChange: (digits: String?) -> Unit = {},
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    // Unkeyed: a live commit must NOT re-pad these digits (that froze re-entry
    // on the clock field). Fresh instance per dialog open / wheel flip gives
    // the correct initial value from [date].
    val initial = formatDateDigits(date, order)
    var draft by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        onTypedDraftChange(initial.filter { it.isDigit() })
        focus.requestFocus()
        keyboard?.show()
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(TYPE_FIELD_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            WheelSelectionHighlight(Modifier.align(Alignment.Center))
            BasicTextField(
                value = draft,
                onValueChange = { value ->
                    val digits = value.text.filter { it.isDigit() }.take(8)
                    val shown = formatDateDigits(digits, order)
                    draft = TextFieldValue(shown, TextRange(shown.length))
                    onTypedDraftChange(digits)
                    // Live-commit only a complete, valid date so partial digits
                    // never bounce back into the field.
                    if (digits.length == 8) parseDateDigits(digits, order, minYear, maxYear)?.let(onChange)
                },
                singleLine = true,
                textStyle = AvenType.numMd.copy(
                    color = AvenTheme.colors.onSurface,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(AvenTheme.colors.onSurface),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    parseDateDigits(draft.text, order, minYear, maxYear)?.let(onChange)
                    keyboard?.hide()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .semantics { this.contentDescription = contentDescription }
                    .focusRequester(focus),
            )
        }
        Box(
            Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false, radius = 18.dp),
                    onClick = onFlipToWheel,
                )
                .padding(4.dp),
        ) {
            MagnitudeHintIcon(typedMode = true)
        }
    }
}

/** Locale-order digit string for a date: 2026-11-05 typed as MDY → "11052026". */
private fun dateWheelDigits(date: LocalDate, order: List<DateWheelColumn>): String =
    order.joinToString("") { column ->
        when (column) {
            DateWheelColumn.DAY -> String.format(java.util.Locale.US, "%02d", date.dayOfMonth)
            DateWheelColumn.MONTH -> String.format(java.util.Locale.US, "%02d", date.monthValue)
            DateWheelColumn.YEAR -> String.format(java.util.Locale.US, "%04d", date.year)
        }
    }

/** Positional locale-order mask, "/" between columns: "1105" → "11/05", "20261" → "2026/1". */
private fun formatDateDigits(digits: String, order: List<DateWheelColumn>): String {
    val d = digits.filter { it.isDigit() }.take(8)
    var i = 0
    val segments = order.map { column ->
        if (i >= d.length) {
            ""
        } else {
            val width = if (column == DateWheelColumn.YEAR) 4 else 2
            val end = minOf(i + width, d.length)
            val segment = d.substring(i, end)
            i = end
            segment
        }
    }
    return segments.filter { it.isNotEmpty() }.joinToString("/")
}

private fun formatDateDigits(date: LocalDate, order: List<DateWheelColumn>): String =
    formatDateDigits(dateWheelDigits(date, order), order)

/**
 * The selection band of a wheel (`.a-wheel .band`): one row high (40),
 * `primary-container` at 70 %, `radius-md`, 8 from the sides.
 */
@Composable
internal fun WheelSelectionHighlight(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = WheelBandInset)
            .height(WHEEL_ROW_HEIGHT)
            .clip(AvenFieldShape)
            .background(AvenTheme.colors.primaryContainer.copy(alpha = WheelBandAlpha))
    )
}

/** Single-column wheel picker specialized for a numeric range with optional unit suffix. */
@Composable
fun NumericWheelPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    min: Int,
    max: Int,
    unit: String? = null,
    modifier: Modifier = Modifier,
    step: Int = 1,
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    val clamped = value.coerceIn(min, max)
    val items = remember(min, max, step, clamped) {
        val grid = (min..max step step.coerceAtLeast(1)).toList()
        if (clamped in grid) grid else (grid + clamped).sorted()
    }
    val (typed, setTyped) = rememberMagnitudePickerMode()
    val sep = remember { LocaleFormat.decimalSeparator() }
    val typeCd = stringResource(R.string.picker_type_value)
    if (typed) {
        MagnitudeTypeField(
            display = clamped.toString(),
            decimal = false,
            onCommitRaw = { raw ->
                val parsed = parseMagnitudeInt(raw, min, max, step, sep)
                if (parsed != null) {
                    onValueChange(parsed)
                    true
                } else false
            },
            onFlipToWheel = { setTyped(false) },
            unit = unit,
            contentDescription = typeCd,
            modifier = modifier,
        )
        return
    }
    MagnitudeWheelChrome(showHint = false, onType = { setTyped(true) }, modifier = modifier) {
        WheelPicker(
            items = items,
            selected = clamped,
            onSelect = onValueChange,
            onCenterTap = { setTyped(true) },
            unit = unit,
            fadeColor = fadeColor,
        )
    }
}

/**
 * Imperial height picker — feet + inches dual wheel. Converts to/from total cm
 * externally so the ViewModel only ever stores one source of truth (cm).
 */
@Composable
fun FeetInchesWheelPicker(
    cm: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    // Use round-trip-safe math: round() for both directions so 5'7" -> 170cm -> 5'7" instead
    // of truncating to 5'6".
    val totalInches = UnitFormat.cmToInchesRounded(cm).coerceIn(36, 95) // 3'0" to 7'11"
    val feet = totalInches / 12
    val inches = totalInches % 12

    // Feet and inches share one band.
    WheelFrame(modifier = modifier, fadeColor = fadeColor) {
        WheelColumn(
            items = (3..7).toList(),
            selected = feet,
            onSelect = { f ->
                val newTotal = f * 12 + inches
                onValueChange(UnitFormat.inchesToCmRounded(newTotal))
            },
            label = { stringResource(R.string.ft_label_format, it) },
            onCenterTap = null,
            modifier = Modifier.weight(1f, fill = false),
        )
        WheelColumn(
            items = (0..11).toList(),
            selected = inches,
            onSelect = { i ->
                val newTotal = feet * 12 + i
                onValueChange(UnitFormat.inchesToCmRounded(newTotal))
            },
            label = { stringResource(R.string.in_label_format, it) },
            onCenterTap = null,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/**
 * Split decimal picker — integer wheel + tenths wheel + unit label, under ONE
 * band (e.g. 72 , 4 kg). Much nicer than a single 2000-row DecimalWheelPicker
 * for weight.
 *
 * With [showSelectionHighlight] = false the columns come bare (no frame, no
 * band, no fades, and a typed field without its own band), for a parent
 * [WheelFrame] that adds more columns (quantity + unit wheel).
 */
@Composable
fun SplitDecimalWheelPicker(
    value: Double,
    onValueChange: (Double) -> Unit,
    min: Int,
    max: Int,
    unit: String? = null,
    modifier: Modifier = Modifier,
    showSelectionHighlight: Boolean = true,
    initialTyped: Boolean = false,
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    val (intPart, tenthsPart) = splitDecimalParts(value, min, max)
    val ints = remember(min, max) { (min..max).toList() }
    val tenths = remember { (0..9).toList() }
    val decimalSeparator = remember { LocaleFormat.decimalSeparator() }
    val (typed, setTyped) = rememberMagnitudePickerMode(initialTyped)
    val typeCd = stringResource(R.string.picker_type_value)
    if (typed) {
        val display = buildString {
            append(intPart)
            append(decimalSeparator)
            append(tenthsPart)
        }
        MagnitudeTypeField(
            display = display,
            decimal = true,
            onCommitRaw = { raw ->
                val parsed = parseMagnitude(raw, min.toDouble(), max.toDouble(), 0.1, decimalSeparator)
                if (parsed != null) {
                    onValueChange(parsed)
                    true
                } else false
            },
            onFlipToWheel = { setTyped(false) },
            unit = unit,
            contentDescription = typeCd,
            modifier = modifier,
            showBand = showSelectionHighlight,
        )
        return
    }
    val columns: @Composable RowScope.() -> Unit = {
        WheelColumn(
            items = ints,
            selected = intPart,
            onSelect = { newInt -> onValueChange(newInt + tenthsPart / 10.0) },
            label = { it.toString() },
            onCenterTap = { setTyped(true) },
            modifier = Modifier.weight(1f, fill = false),
        )
        WheelSeparator(decimalSeparator.toString())
        WheelColumn(
            items = tenths,
            selected = tenthsPart,
            onSelect = { newTenth -> onValueChange(intPart + newTenth / 10.0) },
            label = { it.toString() },
            onCenterTap = { setTyped(true) },
            modifier = Modifier.weight(1f, fill = false),
        )
        if (unit != null) WheelUnitLabel(unit)
    }
    if (showSelectionHighlight) {
        MagnitudeWheelChrome(showHint = false, onType = { setTyped(true) }, modifier = modifier) {
            WheelFrame(fadeColor = fadeColor, content = columns)
        }
    } else {
        Row(
            modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WheelGap),
            content = columns,
        )
    }
}

/** Decimal (one-digit-precision) wheel picker. Stores as Int*10 under the hood. */
@Composable
fun DecimalWheelPicker(
    value: Double,
    onValueChange: (Double) -> Unit,
    min: Double,
    max: Double,
    step: Double = 0.1,
    unit: String? = null,
    modifier: Modifier = Modifier,
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    val scaled = remember(step) { (1.0 / step).toInt() }
    val items = remember(min, max, scaled) {
        val start = (min * scaled).toInt()
        val end = (max * scaled).toInt()
        (start..end).toList()
    }
    val currentScaled = (value * scaled).roundToInt().coerceIn(items.first(), items.last())
    val (typed, setTyped) = rememberMagnitudePickerMode()
    val sep = remember { LocaleFormat.decimalSeparator() }
    val typeCd = stringResource(R.string.picker_type_value)
    if (typed) {
        val shown = (currentScaled.toDouble() / scaled).toString().replace('.', sep)
        MagnitudeTypeField(
            display = shown,
            decimal = true,
            onCommitRaw = { raw ->
                val parsed = parseMagnitude(raw, min, max, step, sep)
                if (parsed != null) {
                    onValueChange(parsed)
                    true
                } else false
            },
            onFlipToWheel = { setTyped(false) },
            unit = unit,
            contentDescription = typeCd,
            modifier = modifier,
        )
        return
    }
    MagnitudeWheelChrome(showHint = false, onType = { setTyped(true) }, modifier = modifier) {
        WheelPicker(
            items = items,
            selected = currentScaled,
            onSelect = { onValueChange(it.toDouble() / scaled) },
            label = { LocaleFormat.decimal(it.toDouble() / scaled, 1) },
            onCenterTap = { setTyped(true) },
            unit = unit,
            fadeColor = fadeColor,
        )
    }
}

/**
 * Time wheel picker — single column with 15-minute steps, locale-aware 12h/24h format.
 * Used for meal time boundaries (breakfast/lunch/dinner/snack start times).
 */
@Composable
fun TimeWheelPicker(
    minutes: Int,
    onChange: (Int) -> Unit,
    is24Hour: Boolean = false,
    modifier: Modifier = Modifier,
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    val items = remember { (0..1439 step 15).toList() }
    val formatter = remember(is24Hour) {
        java.time.format.DateTimeFormatter.ofPattern(
            if (is24Hour) "HH:mm" else "h:mm a",
            java.util.Locale.getDefault()
        )
    }
    val clampedMinutes = minutes.coerceIn(0, 1439)
    val snapped = ((clampedMinutes + 7) / 15) * 15
    val selected = snapped.coerceIn(0, 1439)

    WheelPicker(
        items = items,
        selected = selected,
        onSelect = onChange,
        label = { m ->
            val time = java.time.LocalTime.of(m / 60, m % 60)
            time.format(formatter)
        },
        modifier = modifier,
        fadeColor = fadeColor,
    )
}

/**
 * Compact hour:minute wheels (00–23 : 00–59) with the same tap-to-type memory
 * as [NumericWheelPicker]. Used for meal log time, not the 15-minute meal-start wheel.
 */
@Composable
fun ClockTimeWheelPicker(
    time: java.time.LocalTime,
    onChange: (java.time.LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    onTypedDraftChange: (digits: String?) -> Unit = {},
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    val hours = remember { (0..23).toList() }
    val minutes = remember { (0..59).toList() }
    val locale = remember { java.util.Locale.getDefault() }
    val (typed, setTyped) = rememberMagnitudePickerMode()
    val typeCd = stringResource(R.string.picker_type_value)
    if (typed) {
        ClockTimeTypeField(
            time = time,
            onChange = onChange,
            onFlipToWheel = {
                onTypedDraftChange(null)
                setTyped(false)
            },
            onTypedDraftChange = onTypedDraftChange,
            contentDescription = typeCd,
            modifier = modifier,
        )
        return
    }

    MagnitudeWheelChrome(showHint = false, onType = { setTyped(true) }, modifier = modifier) {
        var hour by remember(time) { mutableStateOf(time.hour) }
        var minute by remember(time) { mutableStateOf(time.minute) }
        // Hours and minutes share one band, the colon between them.
        WheelFrame(fadeColor = fadeColor) {
            WheelColumn(
                items = hours,
                selected = time.hour,
                onSelect = {
                    hour = it
                    onChange(java.time.LocalTime.of(hour, minute))
                },
                label = { String.format(locale, "%02d", it) },
                onCenterTap = { setTyped(true) },
                modifier = Modifier.weight(1f, fill = false),
            )
            WheelSeparator(":")
            WheelColumn(
                items = minutes,
                selected = time.minute,
                onSelect = {
                    minute = it
                    onChange(java.time.LocalTime.of(hour, minute))
                },
                label = { String.format(locale, "%02d", it) },
                onCenterTap = { setTyped(true) },
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * Typed-mode clock field: digits fill HH then MM left to right and the colon
 * is drawn automatically, so 1200 lands as 12:00 and 930 as 09:30.
 */
@Composable
private fun ClockTimeTypeField(
    time: java.time.LocalTime,
    onChange: (java.time.LocalTime) -> Unit,
    onFlipToWheel: () -> Unit,
    onTypedDraftChange: (digits: String?) -> Unit = {},
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    // Unkeyed: a live commit must NOT re-pad these digits (that froze re-entry
    // at 00:00 — every keystroke overflowed the 4-digit cap). Fresh instance per
    // dialog open / wheel flip gives the correct initial value from [time].
    val initial = formatClockDigits(String.format(java.util.Locale.US, "%02d%02d", time.hour, time.minute))
    var draft by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        onTypedDraftChange(initial.filter { it.isDigit() })
        focus.requestFocus()
        keyboard?.show()
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(TYPE_FIELD_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            WheelSelectionHighlight(
                Modifier
                    .align(Alignment.Center)
                    .width(184.dp),
            )
            BasicTextField(
                value = draft,
                onValueChange = { value ->
                    val digits = value.text.filter { it.isDigit() }.take(4)
                    val shown = formatClockDigits(digits)
                    draft = TextFieldValue(shown, TextRange(shown.length))
                    onTypedDraftChange(digits)
                    // Live-commit only a complete, valid HHMM so partial digits
                    // never bounce back into the field.
                    if (digits.length == 4) parseClockDigits(digits)?.let(onChange)
                },
                singleLine = true,
                textStyle = AvenType.numMd.copy(
                    color = AvenTheme.colors.onSurface,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(AvenTheme.colors.onSurface),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    parseClockDigits(draft.text)?.let(onChange)
                    keyboard?.hide()
                }),
                modifier = Modifier
                    .width(184.dp)
                    .semantics { this.contentDescription = contentDescription }
                    .focusRequester(focus),
            )
        }
        val flipCd = stringResource(R.string.picker_use_wheel)
        Box(
            Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false, radius = 18.dp),
                    onClick = onFlipToWheel,
                )
                .padding(4.dp),
        ) {
            MagnitudeHintIcon(typedMode = true)
        }
    }
}

/** Positional HHMM mask: 1200→"12:00", 930→"9:30", 12→"12" (Android time-entry style). */
private fun formatClockDigits(digits: String): String = when (digits.length) {
    0, 1, 2 -> digits
    3 -> "${digits.take(1)}:${digits.drop(1)}"
    else -> "${digits.take(2)}:${digits.drop(2)}"
}

internal fun parseClockDigits(digits: String): java.time.LocalTime? {
    val d = digits.filter { it.isDigit() }
    val (hour, minute) = when (d.length) {
        1, 2 -> d.toInt() to 0
        3 -> d.take(1).toInt() to d.drop(1).toInt()
        4 -> d.take(2).toInt() to d.drop(2).toInt()
        else -> return null
    }
    if (hour !in 0..23 || minute !in 0..59) return null
    return java.time.LocalTime.of(hour, minute)
}

/**
 * Complete 8-digit date typed in the given column order. Month/day are
 * validated (month 1–12, day within the month length) and the year is clamped
 * into [minYear, maxYear] before the day is checked, mirroring how the wheels
 * coerce an impossible day when a sibling column moves. Partial or invalid
 * input → null.
 */
internal fun parseDateDigits(
    digits: String,
    order: List<DateWheelColumn>,
    minYear: Int,
    maxYear: Int,
): LocalDate? {
    val d = digits.filter { it.isDigit() }
    if (d.length != 8) return null
    val parts = mutableMapOf<DateWheelColumn, Int>()
    var i = 0
    for (column in order) {
        val width = if (column == DateWheelColumn.YEAR) 4 else 2
        parts[column] = d.substring(i, i + width).toInt()
        i += width
    }
    val year = parts.getValue(DateWheelColumn.YEAR).coerceIn(minYear, maxYear)
    val month = parts.getValue(DateWheelColumn.MONTH)
    val day = parts.getValue(DateWheelColumn.DAY)
    if (month !in 1..12) return null
    if (day !in 1..YearMonth.of(year, month).lengthOfMonth()) return null
    return LocalDate.of(year, month, day)
}

/**
 * OK-time application of a live typed-date draft in the device's column order.
 * Partial, non-digit-only, or invalid input → null (caller keeps the picked
 * date), mirroring the clock dialog's length-4 re-parse at Done. [order]
 * defaults to the device lookup; tests inject it because
 * [DateFormat.getBestDateTimePattern] is unimplemented on the plain JVM.
 */
internal fun parseTypedDate(
    digits: String?,
    minYear: Int,
    maxYear: Int,
    order: List<DateWheelColumn> = dateWheelColumnOrder(Locale.getDefault()),
): LocalDate? {
    val d = digits?.filter { it.isDigit() } ?: return null
    if (d.length != 8) return null
    return parseDateDigits(d, order, minYear, maxYear)
}

/**
 * Macro wheel picker — NumericWheelPicker with an accent color for the unit label
 * and selected row highlight. Used in 2x2 grid for Calories/Protein/Carbs/Fat.
 */
@Composable
fun MacroWheelPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    min: Int,
    max: Int,
    unit: String,
    accentColor: androidx.compose.ui.graphics.Color,
    step: Int = 1,
    modifier: Modifier = Modifier
) {
    NumericWheelPicker(
        value = value,
        onValueChange = onValueChange,
        min = min,
        max = max,
        unit = unit,
        modifier = modifier,
        step = step,
    )
}

/**
 * Expandable macro picker — shows a summary row with label, current value, and unit.
 * On tap, expands to show a full-width wheel picker. The summary row already
 * names the nutrient, so the expanded state does not reprint the title.
 */
@Composable
fun ExpandableMacroPicker(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    min: Int,
    max: Int,
    unit: String,
    accentColor: androidx.compose.ui.graphics.Color,
    step: Int = 1,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Summary row - tap to expand/collapse
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .clickable { onExpandChange(!expanded) }
                .background(Color.Transparent, MaterialTheme.shapes.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Label with accent color indicator
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    label,
                    style = AvenType.bodyLg,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.weight(1f))
            // Current value + unit
            Text(
                "$value $unit",
                style = AvenType.bodyLg,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
            Spacer(Modifier.width(8.dp))
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = AppMotion.spatialSpring()
            )
            Icon(
                AvenIcons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier
                    .graphicsLayer { rotationZ = rotation }
            )
        }

        // Expanded wheel picker
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = AppMotion.spatialSpring()),
            exit = shrinkVertically(animationSpec = AppMotion.spatialSpring())
        ) {
            NumericWheelPicker(
                value = value,
                onValueChange = onValueChange,
                min = min,
                max = max,
                unit = unit,
                step = step,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 16.dp)
            )
        }
    }
}

/**
 * Expandable gram picker for protein/carbs/fat. Summary prints real grams
 * ([MacroValueFormatter]); the wheel is [SplitDecimalWheelPicker] — whole grams
 * plus a tenths column — so 80 g is one flick, not 800 rows of 0.1.
 */
@Composable
fun ExpandableDecimalMacroPicker(
    label: String,
    value: Double,
    onValueChange: (Double) -> Unit,
    min: Double,
    max: Double,
    unit: String,
    accentColor: androidx.compose.ui.graphics.Color,
    step: Double = 0.1,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .clickable { onExpandChange(!expanded) }
                .background(Color.Transparent, MaterialTheme.shapes.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    label,
                    style = AvenType.bodyLg,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "${MacroValueFormatter.string(value)} $unit",
                style = AvenType.bodyLg,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
            Spacer(Modifier.width(8.dp))
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = AppMotion.spatialSpring()
            )
            Icon(
                AvenIcons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier
                    .graphicsLayer { rotationZ = rotation }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = AppMotion.spatialSpring()),
            exit = shrinkVertically(animationSpec = AppMotion.spatialSpring())
        ) {
            SplitDecimalWheelPicker(
                value = value,
                onValueChange = onValueChange,
                min = min.toInt(),
                max = max.toInt(),
                unit = unit,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 16.dp)
            )
        }
    }
}

/** Localized cup / tbsp / tsp labels for [ServingUnitOption.displayUnit]. */
@Composable
fun culinaryUnitLabels(): Map<String, Pair<String, String>> = mapOf(
    "cup" to (stringResource(R.string.unit_cup) to stringResource(R.string.unit_cup_plural)),
    "tbsp" to (stringResource(R.string.unit_tbsp) to stringResource(R.string.unit_tbsp)),
    "tsp" to (stringResource(R.string.unit_tsp) to stringResource(R.string.unit_tsp)),
)

/**
 * Always-visible unit wheel (g, serving, slice, …). No summary chrome — the
 * serving card already names Quantity. Pass [showSelectionHighlight] false
 * when a parent paints one capsule across quantity + unit.
 */
@Composable
fun UnitWheelPicker(
    options: List<ServingUnitOption>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    showSelectionHighlight: Boolean = true,
) {
    val pickerOptions = remember(options) { ServingUnitOption.pickerOptions(options) }
    val selectedOption = remember(selectedId, pickerOptions) {
        ServingUnitOption.optionMatching(selectedId, options)
    }
    val servingLabel = stringResource(R.string.unit_serving)
    val servingPluralLabel = stringResource(R.string.unit_serving_plural)
    val packageLabel = stringResource(R.string.unit_package)
    val packagePluralLabel = stringResource(R.string.unit_package_plural)
    val culinaryLabels = culinaryUnitLabels()
    WheelPicker(
        items = pickerOptions,
        selected = selectedOption,
        onSelect = { onSelect(it.id) },
        label = {
            it.displayUnit(
                null,
                servingLabel,
                servingPluralLabel,
                packageLabel,
                packagePluralLabel,
                culinaryLabels,
            )
        },
        modifier = modifier,
        showSelectionHighlight = showSelectionHighlight,
    )
}

/**
 * Split integer picker — thousands wheel + remainder wheel.
 * For large integer ranges like calories (0-5000). Much faster than single 5000-row wheel.
 */
@Composable
fun SplitIntegerWheelPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    max: Int = 5000,
    unit: String? = null,
    modifier: Modifier = Modifier,
    /** See [WheelFrame]. */
    fadeColor: Color = Color.Unspecified,
) {
    val thousands = value / 1000
    val remainder = value % 1000
    val maxThousands = max / 1000
    val thousandItems = remember(maxThousands) { (0..maxThousands).toList() }
    val remainderItems = remember { (0..999).toList() }

    WheelFrame(modifier = modifier, fadeColor = fadeColor) {
        WheelColumn(
            items = thousandItems,
            selected = thousands,
            onSelect = { newThousand -> onValueChange(newThousand * 1000 + remainder) },
            label = { "${it}K" },
            onCenterTap = null,
            modifier = Modifier.weight(1f, fill = false),
        )
        WheelSeparator(",")
        WheelColumn(
            items = remainderItems,
            selected = remainder,
            onSelect = { newRemainder -> onValueChange(thousands * 1000 + newRemainder) },
            label = { it.toString() },
            onCenterTap = null,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (unit != null) WheelUnitLabel(unit)
    }
}
