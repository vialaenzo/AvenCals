package app.chompass.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.EnergyFormat
import app.chompass.models.ManualActiveEntry
import app.chompass.models.WatchWorkout
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.AvenField
import app.chompass.ui.components.AvenInlineSnackbar
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.components.AvenSheetBody
import app.chompass.ui.components.ChompassConfirmDialog
import app.chompass.ui.components.ChompassPinnedFooterSheet
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.components.LocalPinnedToolbarHeight
import app.chompass.ui.components.NumericWheelPicker
import app.chompass.ui.components.avenSheetBodyPadding
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.tabular
import app.chompass.ui.util.formatClockMillis
import kotlinx.coroutines.delay

/**
 * « Dépense active » sheet (design v3 mockup `activeSheet()`): pinned
 * « Annuler » · title toolbar, then the optional name, the kcal
 * wheel, the tonal « Ajouter au budget » button, the day's total and what it
 * adds up: « Ajouté par vous » (the day's entries) and « Mesuré par la
 * montre » (the measured burn: watch workouts, then the rest of the day).
 * Adding keeps the sheet open (the name is cleared, the list
 * updates); deleting asks first, then shows a 3 s in-sheet note with
 * « Défaire » ([onUndoDelete]). A tap on a watch workout opens its detail.
 *
 * With [initial] the sheet edits that entry (Android-only): same chrome, the
 * button saves and closes, no total or list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualActiveSheet(
    onSave: (name: String, calories: Int) -> Unit,
    onDismiss: () -> Unit,
    initial: ManualActiveEntry? = null,
    todayEntries: List<ManualActiveEntry> = emptyList(),
    onEdit: ((ManualActiveEntry) -> Unit)? = null,
    onDelete: ((ManualActiveEntry) -> Unit)? = null,
    onUndoDelete: ((ManualActiveEntry) -> Unit)? = null,
    /** Opens an OpenGym workout's detail sheet (rows with [ManualActiveEntry.openGym]). */
    onOpenOpenGym: ((ManualActiveEntry) -> Unit)? = null,
    /** AvenCals: the day's workouts started on a watch, read-only rows of the measured burn. */
    watchWorkouts: List<WatchWorkout> = emptyList(),
    /** The day's measured active kcal (counted in the total) and steps the watch workouts are a share of. */
    dayMeasuredActiveKcal: Int = 0,
    daySteps: Long = 0L,
    useMetric: Boolean = true,
) {
    val editing = initial != null
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var calories by remember(initial?.id) {
        mutableIntStateOf(initial?.calories?.takeIf { it > 0 } ?: DEFAULT_KCAL)
    }
    val unit = LocalEnergyUnit.current
    // 0 sits on the wheel (mockup range 0–1500) but adds nothing.
    val canSave = calories > 0
    // AvenCals: a delete asks first, then says it happened. The note lives in
    // the sheet because a Home snackbar would sit under the sheet's scrim.
    var pendingDelete by remember { mutableStateOf<ManualActiveEntry?>(null) }
    // The entry outlives the note so its fade-out still reads "“Walk” deleted".
    var deleted by remember { mutableStateOf<ManualActiveEntry?>(null) }
    var showDeleted by remember { mutableStateOf(false) }
    var deletedNonce by remember { mutableIntStateOf(0) }
    var openWorkout by remember { mutableStateOf<WatchWorkout?>(null) }
    LaunchedEffect(deletedNonce) {
        if (showDeleted) {
            delay(DELETED_NOTE_MS)
            showDeleted = false
        }
    }
    val title = stringResource(if (editing) R.string.manual_active_edit_title else R.string.home_menu_manual_active)

    ChompassPinnedFooterSheet(
        onDismiss = onDismiss,
        toolbar = { SheetReviewToolbar(title = title, onCancel = onDismiss, pinned = true) },
        // The host zeroes the insets: the (empty) footer keeps the body above
        // the navigation bar and the keyboard.
        footer = { Spacer(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // Tall sheet (mockup `tall`): the body takes the height the
                // sheet allows, so adding a row does not move the sheet.
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalPinnedToolbarHeight.current)
                .avenSheetBodyPadding(),
            verticalArrangement = AvenSheetBody.arrangement,
        ) {
            AvenField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.manual_active_name_hint),
            )
            ChompassSurface(padding = AvenSpace.s8) {
                NumericWheelPicker(
                    value = EnergyFormat.quantity(calories, unit),
                    onValueChange = { calories = EnergyFormat.toKcal(it, unit) },
                    min = 0,
                    // An older entry above the range keeps its value.
                    max = EnergyFormat.quantity(maxOf(MAX_KCAL, initial?.calories ?: 0), unit),
                    step = EnergyFormat.wheelStep(KCAL_STEP, unit),
                    unit = energyUnitLabel(),
                    fadeColor = AvenTheme.colors.surfaceContainer,
                )
            }
            AvenButton(
                text = stringResource(if (editing) R.string.action_save else R.string.manual_active_save),
                onClick = {
                    if (!canSave) return@AvenButton
                    onSave(name, calories)
                    if (editing) {
                        onDismiss()
                    } else {
                        // Mockup `act-add`: the sheet stays open, the name and
                        // the note clear, the list shows the new row.
                        name = ""
                        showDeleted = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                variant = AvenButtonVariant.Tonal,
                enabled = canSave,
                icon = if (editing) null else AvenIcons.Filled.Add,
                iconSize = 18.dp,
            )
            if (!editing && onDelete != null) {
                // The total is the « N actif » figure under the gauge: what the user added plus
                // what was measured. Watch workouts are inside the measured burn, counted once.
                val burn = remember(todayEntries, dayMeasuredActiveKcal, watchWorkouts) {
                    activeBurnBreakdown(todayEntries, dayMeasuredActiveKcal, watchWorkouts)
                }
                val grouped = burn.measuredKcal > 0 || watchWorkouts.isNotEmpty()
                DayTotalRow(burn)
                if (todayEntries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                        // Named only next to the measured group; alone, the list is the total above.
                        if (grouped) {
                            BurnGroupHeader(
                                stringResource(R.string.manual_active_group_added),
                                burn.addedKcal.takeIf { burn.measuredKcal > 0 },
                            )
                        }
                        AvenListCard {
                            todayEntries.forEach { entry ->
                                if (entry.openGym != null && onOpenOpenGym != null) {
                                    // Mockup `act-del` on a workout: no question, the
                                    // Home card comes back; the note still offers « Défaire ».
                                    OpenGymActiveRow(
                                        entry = entry,
                                        onOpen = { onOpenOpenGym(entry) },
                                        onDelete = {
                                            onDelete(entry)
                                            deleted = entry
                                            showDeleted = true
                                            deletedNonce++
                                        },
                                    )
                                } else {
                                    ManualActiveHistoryRow(
                                        entry = entry,
                                        onEdit = onEdit?.let { { it(entry) } },
                                        onDelete = { pendingDelete = entry },
                                    )
                                }
                            }
                        }
                    }
                }
                MeasuredBurnSection(
                    workouts = watchWorkouts,
                    burn = burn,
                    onOpenWorkout = { openWorkout = it },
                )
            }
            AnimatedVisibility(visible = showDeleted, enter = fadeIn(), exit = fadeOut()) {
                deleted?.let { entry ->
                    AvenInlineSnackbar(
                        message = stringResource(R.string.manual_active_deleted, entry.name),
                        actionLabel = onUndoDelete?.let { stringResource(R.string.action_undo) },
                        onAction = onUndoDelete?.let {
                            {
                                showDeleted = false
                                it(entry)
                            }
                        },
                    )
                }
            }
        }
    }

    openWorkout?.let { workout ->
        WatchWorkoutDialog(
            workout = workout,
            daySteps = daySteps,
            dayMeasuredActiveKcal = dayMeasuredActiveKcal,
            useMetric = useMetric,
            onDismiss = { openWorkout = null },
        )
    }

    pendingDelete?.let { entry ->
        ChompassConfirmDialog(
            title = stringResource(R.string.manual_active_delete_title, entry.name),
            confirmText = stringResource(R.string.action_delete),
            onConfirm = {
                pendingDelete = null
                onDelete?.invoke(entry)
                deleted = entry
                showDeleted = true
                deletedNonce++
            },
            onDismissRequest = { pendingDelete = null },
            destructive = true,
        )
    }
}

/** Mockup wheel: 0–1500 kcal by 10, opening on 260. */
private const val DEFAULT_KCAL = 260
private const val MAX_KCAL = 1500
private const val KCAL_STEP = 10
private const val DELETED_NOTE_MS = 3_000L

/**
 * « Total du jour » (`title-section`) and the day's kcal (`num-md`, `energy-active`), 0 included:
 * added + measured. With both parts, a caption spells the sum out (« 285 ajoutés par vous +
 * 366 mesurés par la montre »).
 */
@Composable
private fun DayTotalRow(burn: ActiveBurnBreakdown) {
    val unit = LocalEnergyUnit.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = AvenSpace.s4, end = AvenSpace.s4, top = AvenSpace.s4)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.manual_active_day_total),
                style = AvenType.titleSection,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${EnergyFormat.quantity(burn.totalKcal, unit)} ${energyUnitLabel()}",
                style = AvenType.numMd.tabular(),
                color = AvenTheme.colors.energyActive,
                maxLines = 1,
            )
        }
        if (burn.addedKcal > 0 && burn.measuredKcal > 0) {
            Text(
                stringResource(
                    R.string.manual_active_day_total_split,
                    EnergyFormat.quantity(burn.addedKcal, unit).toString(),
                    EnergyFormat.quantity(burn.measuredKcal, unit).toString(),
                ),
                style = AvenType.caption.tabular(),
                color = AvenTheme.colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * Row of the day's list (`.a-srow`): run icon, name over its time (`caption`,
 * muted, tabular; none for entries logged before times were kept), kcal and
 * a 48 bin. Tapping the row edits the entry (Android-only).
 */
@Composable
private fun ManualActiveHistoryRow(
    entry: ManualActiveEntry,
    onEdit: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val time = remember(entry.createdAtMillis) {
        entry.createdAtMillis?.let { formatClockMillis(context, it) }
    }
    AvenListRow(
        onClick = onEdit,
        onClickLabel = stringResource(R.string.manual_active_edit_title),
    ) {
        Icon(
            AvenIcons.AutoMirrored.Filled.DirectionsRun,
            contentDescription = null,
            tint = AvenTheme.colors.energyActive,
            modifier = Modifier.size(22.dp),
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
        ) {
            Text(
                entry.name,
                style = AvenType.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (time != null) {
                Text(
                    time,
                    style = AvenType.caption.tabular(),
                    color = AvenTheme.colors.onSurfaceVariant,
                )
            }
        }
        Text(
            "${EnergyFormat.quantity(entry.calories, LocalEnergyUnit.current)} ${energyUnitLabel()}",
            style = AvenType.numSm.tabular(),
            color = AvenTheme.colors.energyActive,
            maxLines = 1,
        )
        IconButton(onClick = onDelete, modifier = Modifier.size(AvenSize.touch)) {
            Icon(
                AvenIcons.Outlined.Delete,
                contentDescription = stringResource(R.string.cd_delete_manual_active_named, entry.name),
                tint = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(AvenSize.iconSm),
            )
        }
    }
}
