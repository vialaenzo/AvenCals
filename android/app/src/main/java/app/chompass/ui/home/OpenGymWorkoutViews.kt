package app.chompass.ui.home

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.data.OpenGymWorkoutRepository
import app.chompass.data.OpenGymWorkoutRepository.Detected
import app.chompass.models.EnergyFormat
import app.chompass.models.ManualActiveEntry
import app.chompass.models.UnitFormat
import app.chompass.services.opengym.ExerciseBurn
import app.chompass.services.opengym.OpenGymSet
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.components.AvenSheetBody
import app.chompass.ui.components.ChompassDialog
import app.chompass.ui.components.ChompassDialogActions
import app.chompass.ui.components.ChompassDialogTitle
import app.chompass.ui.components.ChompassPinnedFooterSheet
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.components.ChompassTextField
import app.chompass.ui.components.LocalPinnedToolbarHeight
import app.chompass.ui.components.avenSheetBodyPadding
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.tabular
import app.chompass.ui.util.formatClockMillis
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import kotlin.math.roundToInt

/*
 * OpenGym on Home (design v3 mockup, proposition 1): a full-width card under
 * the gauge for each finished workout not yet added or ignored, the « Séance »
 * detail sheet, the « Total de la séance » dialog, and the workout's row in the
 * « Dépense active » sheet once added.
 */

/**
 * The cards for the viewed day: today's view lists yesterday's and today's
 * pending workouts, another day only its own. Self-contained: reads and writes
 * [OpenGymWorkoutRepository]. Adding or ignoring confirms in a Home snackbar.
 */
@Composable
internal fun OpenGymWorkoutCards(
    container: AppContainer,
    selectedDate: LocalDate,
    snackbarHostState: SnackbarHostState,
    onOpenDetail: (workoutId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val repo = container.openGymWorkoutRepository
    val pending by repo.pending.collectAsState(initial = emptyList())
    val today = LocalDate.now()
    val shown = pending.filter { if (selectedDate == today) true else it.date == selectedDate }
    if (shown.isEmpty()) return
    val actions = rememberOpenGymActions(repo, snackbarHostState)
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
        shown.forEach { d ->
            OpenGymWorkoutCard(
                detected = d,
                today = today,
                onDetails = { onOpenDetail(d.workout.id) },
                onEditTotal = { editing = d.workout.id },
                onIgnore = { actions.ignore(d) },
                onAdd = { actions.add(d) },
            )
        }
    }
    shown.firstOrNull { it.workout.id == editing }?.let { d ->
        OpenGymTotalDialog(
            detected = d,
            onConfirm = { kcal -> actions.setTotal(d, kcal); editing = null },
            onDismiss = { editing = null },
        )
    }
}

/** Add / ignore / total actions shared by the card and the sheet. */
internal class OpenGymActions(
    val add: (Detected) -> Unit,
    val ignore: (Detected) -> Unit,
    val setTotal: (Detected, Int?) -> Unit,
)

@Composable
internal fun rememberOpenGymActions(
    repo: OpenGymWorkoutRepository,
    snackbarHostState: SnackbarHostState,
): OpenGymActions {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val unit = LocalEnergyUnit.current
    val unitLabel = energyUnitLabel()
    val fallbackName = stringResource(R.string.opengym_default_name)
    val ignoredText = stringResource(R.string.opengym_ignored_snack)
    val cancelText = stringResource(R.string.action_cancel)
    return remember(repo, snackbarHostState, unit, unitLabel, fallbackName) {
        OpenGymActions(
            add = { d ->
                scope.launch {
                    repo.add(d, fallbackName)
                    val name = ManualActiveEntry.normalizedName(d.workout.name, fallbackName)
                    snackbarHostState.showSnackbar(
                        context.getString(
                            R.string.opengym_added_snack,
                            name,
                            "${EnergyFormat.quantity(d.kcal, unit)} $unitLabel",
                        ),
                    )
                }
            },
            ignore = { d ->
                scope.launch {
                    repo.ignore(d.workout.id)
                    val result = snackbarHostState.showSnackbar(
                        message = ignoredText,
                        actionLabel = cancelText,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) repo.unignore(d.workout.id)
                }
            },
            setTotal = { d, kcal -> scope.launch { repo.setTotal(d, kcal) } },
        )
    }
}

/** « 16:42 – 18:11 », prefixed « Hier » for yesterday's workout. */
internal fun openGymTimeRange(context: Context, start: Instant, end: Instant, date: LocalDate, today: LocalDate): String {
    val a = formatClockMillis(context, start.toEpochMilli())
    val b = formatClockMillis(context, end.toEpochMilli())
    return if (date == today.minusDays(1)) context.getString(R.string.opengym_yesterday_range, a, b)
    else context.getString(R.string.opengym_time_range, a, b)
}

/** « 1 h 29 min » / « 45 min ». */
@Composable
internal fun openGymDuration(seconds: Long): String {
    val minutes = (seconds / 60).coerceAtLeast(0)
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> stringResource(R.string.fasting_duration_h_m, h, m)
        h > 0 -> stringResource(R.string.fasting_duration_h, h)
        else -> stringResource(R.string.fasting_duration_m, m)
    }
}

@Composable
private fun kcalText(kcal: Int): String =
    "${EnergyFormat.quantity(kcal, LocalEnergyUnit.current)} ${energyUnitLabel()}"

/** The total as shown: « ≈ 215 » for the calculation, « 240 » once typed. */
@Composable
private fun totalValue(d: Detected): String {
    val n = EnergyFormat.quantity(d.kcal, LocalEnergyUnit.current).toString()
    return if (d.manualTotal) n else stringResource(R.string.opengym_approx, n)
}

/** Mockup `gymCard()`: icon, overline, name, time · duration · sets, editable total, actions. */
@Composable
internal fun OpenGymWorkoutCard(
    detected: Detected,
    today: LocalDate,
    onDetails: () -> Unit,
    onEditTotal: () -> Unit,
    onIgnore: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val w = detected.workout
    val name = ManualActiveEntry.normalizedName(w.name, stringResource(R.string.opengym_default_name))
    val meta = stringResource(
        R.string.opengym_meta,
        openGymTimeRange(context, w.start, w.end, detected.date, today),
        openGymDuration(w.durationSeconds),
        pluralStringResource(R.plurals.opengym_sets, w.doneSets, w.doneSets),
    )
    val total = totalValue(detected)
    val cardDescription = stringResource(R.string.cd_opengym_card, name, "$total ${energyUnitLabel()}")
    ChompassSurface(modifier = modifier.fillMaxWidth().semantics { contentDescription = cardDescription }) {
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12), verticalAlignment = Alignment.Top) {
                OpenGymIconBubble()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
                    Text(
                        stringResource(R.string.opengym_card_overline),
                        style = AvenType.overline,
                        color = AvenTheme.colors.onSurfaceVariant,
                    )
                    Text(name, style = AvenType.titleSection, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(meta, style = AvenType.caption.tabular(), color = AvenTheme.colors.onSurfaceVariant)
                }
                Column(
                    Modifier
                        .clip(RoundedCornerShape(AvenRadius.sm))
                        .clickable(onClickLabel = stringResource(R.string.cd_opengym_edit_total), onClick = onEditTotal)
                        .heightIn(min = AvenSize.touch)
                        .padding(horizontal = AvenSpace.s4),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(total, style = AvenType.numMd.tabular(), color = AvenTheme.colors.energyActive, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
                        Text(energyUnitLabel(), style = AvenType.caption, color = AvenTheme.colors.onSurfaceVariant)
                        Icon(
                            AvenIcons.Outlined.Edit,
                            contentDescription = null,
                            tint = AvenTheme.colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(AvenSpace.s12))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvenButton(text = stringResource(R.string.opengym_details), onClick = onDetails, variant = AvenButtonVariant.Text)
                Spacer(Modifier.weight(1f))
                AvenButton(
                    text = stringResource(R.string.opengym_ignore),
                    onClick = onIgnore,
                    variant = AvenButtonVariant.Secondary,
                    compact = true,
                )
                Spacer(Modifier.size(AvenSpace.s8))
                AvenButton(
                    text = stringResource(R.string.opengym_add),
                    onClick = onAdd,
                    compact = true,
                    icon = AvenIcons.Filled.Add,
                    iconSize = 18.dp,
                )
            }
        }
    }
}

@Composable
private fun OpenGymIconBubble() {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(AvenTheme.colors.energyActive.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AvenIcons.Outlined.FitnessCenter,
            contentDescription = null,
            tint = AvenTheme.colors.energyActive,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * Mockup `gymSheet()` host for [workoutId]: the cached workout with its
 * calculation, or (older than the cache) just the added entry.
 */
@Composable
internal fun OpenGymWorkoutSheetHost(
    container: AppContainer,
    workoutId: String,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
) {
    val repo = container.openGymWorkoutRepository
    val detected by repo.detected.collectAsState(initial = null)
    val entries by container.manualActiveRepository.entries.collectAsState(initial = emptyList())
    val useMetric by container.prefs.useMetric.collectAsState(initial = true)
    val actions = rememberOpenGymActions(repo, snackbarHostState)
    var editing by rememberSaveable { mutableStateOf(false) }
    val list = detected ?: return
    val d = list.firstOrNull { it.workout.id == workoutId }
    val entry = d?.entry ?: entries.firstOrNull { it.openGym?.workoutId == workoutId }
    if (d == null && entry == null) {
        onDismiss()
        return
    }
    OpenGymWorkoutSheet(
        detected = d,
        fallbackEntry = entry,
        useMetric = useMetric,
        onDismiss = onDismiss,
        onEditTotal = { editing = true },
        onIgnore = { d?.let { actions.ignore(it) }; onDismiss() },
        onAdd = { d?.let { actions.add(it) }; onDismiss() },
    )
    if (editing && d != null) {
        OpenGymTotalDialog(
            detected = d,
            onConfirm = { kcal -> actions.setTotal(d, kcal); editing = false },
            onDismiss = { editing = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OpenGymWorkoutSheet(
    detected: Detected?,
    fallbackEntry: ManualActiveEntry?,
    useMetric: Boolean,
    onDismiss: () -> Unit,
    onEditTotal: () -> Unit,
    onIgnore: () -> Unit,
    onAdd: () -> Unit,
) {
    ChompassPinnedFooterSheet(
        onDismiss = onDismiss,
        toolbar = {
            SheetReviewToolbar(
                title = stringResource(R.string.opengym_sheet_title),
                onCancel = onDismiss,
                pinned = true,
                cancelLabel = stringResource(R.string.action_close),
            )
        },
        footer = { Spacer(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) },
    ) {
        OpenGymWorkoutSheetBody(
            detected = detected,
            fallbackEntry = fallbackEntry,
            useMetric = useMetric,
            onEditTotal = onEditTotal,
            onIgnore = onIgnore,
            onAdd = onAdd,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalPinnedToolbarHeight.current)
                .avenSheetBodyPadding(),
        )
    }
}

/** Body of [OpenGymWorkoutSheet] (rendered on its own in tests). */
@Composable
internal fun OpenGymWorkoutSheetBody(
    detected: Detected?,
    fallbackEntry: ManualActiveEntry?,
    useMetric: Boolean,
    onEditTotal: () -> Unit,
    onIgnore: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val added = detected?.added ?: true
    val link = detected?.entry?.openGym ?: fallbackEntry?.openGym
    val rawName = detected?.workout?.name ?: fallbackEntry?.name.orEmpty()
    val name = ManualActiveEntry.normalizedName(rawName, stringResource(R.string.opengym_default_name))
    val start = detected?.workout?.start ?: link?.let { Instant.ofEpochMilli(it.startMillis) }
    val end = detected?.workout?.end ?: link?.let { Instant.ofEpochMilli(it.endMillis) }
    val date = detected?.date ?: fallbackEntry?.localDate() ?: today
    val sets = detected?.workout?.doneSets ?: link?.sets ?: 0
    val meta = if (start != null && end != null) {
        stringResource(
            R.string.opengym_meta,
            openGymTimeRange(context, start, end, date, today),
            openGymDuration((end.epochSecond - start.epochSecond).coerceAtLeast(0)),
            pluralStringResource(R.plurals.opengym_sets, sets, sets),
        )
    } else null

    run {
        Column(modifier, verticalArrangement = AvenSheetBody.arrangement) {
            Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s4)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AvenSpace.s4)) {
                    Icon(
                        AvenIcons.Outlined.FitnessCenter,
                        contentDescription = null,
                        tint = AvenTheme.colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        stringResource(if (added) R.string.settings_opengym_title else R.string.opengym_card_overline),
                        style = AvenType.overline,
                        color = AvenTheme.colors.onSurfaceVariant,
                    )
                }
                Text(name, style = AvenType.titleSheet, color = AvenTheme.colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                meta?.let { Text(it, style = AvenType.body.tabular(), color = AvenTheme.colors.onSurfaceVariant) }
            }

            val totalKcal = detected?.kcal ?: fallbackEntry?.calories ?: 0
            val manual = detected?.manualTotal ?: (link?.manualTotal == true)
            val totalShown = EnergyFormat.quantity(totalKcal, LocalEnergyUnit.current).toString()
                .let { if (manual) it else stringResource(R.string.opengym_approx, it) }
            ChompassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AvenRadius.lg))
                    .let { if (detected != null) it.clickable(onClickLabel = stringResource(R.string.cd_opengym_edit_total), onClick = onEditTotal) else it },
                padding = 0.dp,
            ) {
                Row(
                    Modifier.padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
                        Text(
                            stringResource(if (added) R.string.opengym_total_added else R.string.opengym_total_to_add),
                            style = AvenType.label,
                        )
                        Text(
                            if (manual) stringResource(R.string.opengym_total_manual)
                            else stringResource(R.string.opengym_total_low, detected?.percent ?: 75),
                            style = AvenType.caption,
                            color = AvenTheme.colors.onSurfaceVariant,
                        )
                    }
                    Text(
                        "$totalShown ${energyUnitLabel()}",
                        style = AvenType.numLg.tabular(),
                        color = AvenTheme.colors.energyActive,
                        maxLines = 1,
                    )
                    if (detected != null) {
                        Spacer(Modifier.size(AvenSpace.s4))
                        Icon(
                            AvenIcons.Outlined.Edit,
                            contentDescription = null,
                            tint = AvenTheme.colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (detected == null) {
                Text(
                    stringResource(R.string.opengym_detail_unavailable),
                    style = AvenType.caption,
                    color = AvenTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = AvenSpace.s4),
                )
            } else {
                Text(
                    stringResource(R.string.opengym_breakdown_title),
                    style = AvenType.titleSection,
                    color = AvenTheme.colors.onSurface,
                    modifier = Modifier.padding(start = AvenSpace.s4, end = AvenSpace.s4, top = AvenSpace.s4),
                )
                AvenListCard {
                    detected.burn.exercises.forEach { ex -> ExerciseRow(ex, useMetric) }
                    if (detected.burn.roundedTransitionKcal > 0) {
                        BreakdownRow(
                            title = stringResource(R.string.opengym_transition),
                            subtitle = stringResource(
                                R.string.opengym_transition_desc,
                                openGymDuration(detected.burn.transitionSeconds),
                            ),
                            value = kcalText(detected.burn.roundedTransitionKcal),
                        )
                    }
                    BreakdownRow(
                        title = stringResource(R.string.opengym_full),
                        value = kcalText(detected.burn.fullKcal),
                        strong = true,
                    )
                    BreakdownRow(
                        title = stringResource(R.string.opengym_low_row, detected.percent),
                        subtitle = stringResource(R.string.opengym_low_row_desc),
                        value = kcalText(detected.calculatedKcal),
                        strong = true,
                        accent = true,
                    )
                }
                Text(
                    stringResource(R.string.opengym_footnote, UnitFormat.weight(detected.burn.weightKg, useMetric)),
                    style = AvenType.caption,
                    color = AvenTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = AvenSpace.s4),
                )
                if (!added) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8, Alignment.End)) {
                        AvenButton(
                            text = stringResource(R.string.opengym_ignore),
                            onClick = onIgnore,
                            variant = AvenButtonVariant.Secondary,
                        )
                        AvenButton(
                            text = stringResource(R.string.opengym_add_kcal, "$totalShown ${energyUnitLabel()}"),
                            onClick = onAdd,
                            icon = AvenIcons.Filled.Add,
                            iconSize = 18.dp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(AvenSpace.s24))
        }
    }
}

/** One exercise: name, « 4 × 8 · 80 kg », its kcal (full calculation, rounded to 5). */
@Composable
private fun ExerciseRow(ex: ExerciseBurn, useMetric: Boolean) {
    BreakdownRow(
        title = ex.info.displayName().replaceFirstChar { it.titlecase(java.util.Locale.getDefault()) },
        subtitle = setsSummary(ex.sets, useMetric),
        value = kcalText(ex.roundedKcal),
    )
}

@Composable
private fun BreakdownRow(
    title: String,
    value: String,
    subtitle: String? = null,
    strong: Boolean = false,
    accent: Boolean = false,
) {
    AvenListRow(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
            Text(title, style = if (strong) AvenType.label else AvenType.body)
            subtitle?.let {
                Text(it, style = AvenType.caption.tabular(), color = AvenTheme.colors.onSurfaceVariant)
            }
        }
        Text(
            value,
            style = AvenType.numSm.tabular(),
            color = when {
                accent -> AvenTheme.colors.energyActive
                strong -> AvenTheme.colors.onSurface
                else -> AvenTheme.colors.onSurfaceVariant
            },
            maxLines = 1,
            modifier = Modifier.widthIn(min = 48.dp),
        )
    }
}

/** « 4 × 8 · 80 kg », « 3 × 6–8 · 60 kg », « 30 min · 10 km/h ». */
@Composable
internal fun setsSummary(sets: List<OpenGymSet>, useMetric: Boolean): String {
    val timed = sets.filter { it.isTimed }
    val reps = sets.filterNot { it.isTimed }
    val parts = mutableListOf<String>()
    if (reps.isNotEmpty()) {
        val lo = reps.minOf { it.totalReps }
        val hi = reps.maxOf { it.totalReps }
        parts += stringResource(R.string.opengym_sets_reps, reps.size, if (lo == hi) "$lo" else "$lo–$hi")
        val top = reps.maxOf { it.weightKg }
        if (top > 0) {
            val v = if (useMetric) top else UnitFormat.kgToLbs(top)
            parts += "${number(v)} ${stringResource(if (useMetric) R.string.unit_kg else R.string.unit_lbs)}"
        }
    }
    if (timed.isNotEmpty()) {
        parts += stringResource(R.string.opengym_minutes, number(timed.sumOf { it.minutes ?: 0.0 }))
        timed.mapNotNull { it.speedKmh }.maxOrNull()?.let { parts += stringResource(R.string.opengym_speed, number(it)) }
    }
    return parts.joinToString(" · ")
}

private fun number(v: Double): String {
    val nf = NumberFormat.getNumberInstance()
    nf.maximumFractionDigits = if (v == v.roundToInt().toDouble()) 0 else 1
    return nf.format(v)
}

/**
 * Mockup `gymEditDlg()`: the session total in the display energy unit.
 * « Revenir au calcul » shows once a total was typed; [onConfirm] gets null for it.
 */
@Composable
internal fun OpenGymTotalDialog(
    detected: Detected,
    onConfirm: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val unit = LocalEnergyUnit.current
    var text by rememberSaveable(detected.workout.id) {
        mutableStateOf(EnergyFormat.quantity(detected.kcal, unit).toString())
    }
    val typed = text.trim().toIntOrNull()?.let { EnergyFormat.toKcal(it, unit) }
    val valid = typed != null && typed in 0..OpenGymWorkoutRepository.MAX_TOTAL_KCAL
    val name = ManualActiveEntry.normalizedName(detected.workout.name, stringResource(R.string.opengym_default_name))
    ChompassDialog(onDismissRequest = onDismiss) {
        ChompassDialogTitle(stringResource(R.string.opengym_edit_title))
        Text(
            stringResource(R.string.opengym_edit_body, name, kcalText(detected.calculatedKcal)),
            style = AvenType.body,
            color = AvenTheme.colors.onSurfaceVariant,
        )
        ChompassTextField(
            value = text,
            onValueChange = { v -> text = v.filter(Char::isDigit).take(5) },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            trailingIcon = { Text(energyUnitLabel(), style = AvenType.label, color = AvenTheme.colors.onSurfaceVariant) },
        )
        if (detected.manualTotal) {
            AvenButton(
                text = stringResource(R.string.opengym_edit_reset),
                onClick = { onConfirm(null) },
                variant = AvenButtonVariant.Text,
                modifier = Modifier.align(Alignment.End),
            )
        }
        ChompassDialogActions(
            primaryText = stringResource(R.string.opengym_edit_confirm),
            onPrimary = { if (valid) onConfirm(typed) },
            primaryEnabled = valid,
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
        )
    }
}

/**
 * Row of an added OpenGym workout in the « Dépense active » list (mockup
 * `activeSheet()` `a.gym`): dumbbell, name over « 16:42 – 18:11 · 1 h 29 ·
 * OpenGym », kcal, chevron; tapping opens the detail. [onDelete] brings the card back.
 */
@Composable
internal fun OpenGymActiveRow(
    entry: ManualActiveEntry,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val link = entry.openGym ?: return
    val start = Instant.ofEpochMilli(link.startMillis)
    val end = Instant.ofEpochMilli(link.endMillis)
    val meta = stringResource(
        R.string.opengym_row_meta,
        openGymTimeRange(context, start, end, entry.localDate(), entry.localDate()),
        openGymDuration((end.epochSecond - start.epochSecond).coerceAtLeast(0)),
    )
    val kcal = kcalText(entry.calories)
    AvenListRow(
        onClick = onOpen,
        onClickLabel = stringResource(R.string.cd_opengym_row, entry.name, kcal),
    ) {
        Icon(
            AvenIcons.Outlined.FitnessCenter,
            contentDescription = null,
            tint = AvenTheme.colors.energyActive,
            modifier = Modifier.size(22.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
            Text(entry.name, style = AvenType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = AvenType.caption.tabular(), color = AvenTheme.colors.onSurfaceVariant)
        }
        Text(kcal, style = AvenType.numSm.tabular(), color = AvenTheme.colors.energyActive, maxLines = 1)
        Icon(
            AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AvenTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        androidx.compose.material3.IconButton(onClick = onDelete, modifier = Modifier.size(AvenSize.touch)) {
            Icon(
                AvenIcons.Outlined.Delete,
                contentDescription = stringResource(R.string.cd_delete_manual_active_named, entry.name),
                tint = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(AvenSize.iconSm),
            )
        }
    }
}
