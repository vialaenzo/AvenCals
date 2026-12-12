package app.chompass.ui.home

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.contentDescription
import app.chompass.ui.theme.AvenCardShape
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.tabular
import app.chompass.ui.icons.AvenIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.ManualActiveEntry
import app.chompass.models.EnergyFormat
import app.chompass.ui.components.ChompassBottomSheet
import app.chompass.ui.components.ChompassDialog
import app.chompass.ui.components.ChompassDialogActions
import app.chompass.ui.components.ChompassTextField
import app.chompass.ui.components.NumericWheelPicker
import app.chompass.ui.components.energyUnitLabel
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.theme.AvenType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay
import androidx.compose.ui.text.style.TextOverflow
import app.chompass.ui.components.AvenInlineSnackbar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualActiveSheet(
    onSave: (name: String, calories: Int) -> Unit,
    onDismiss: () -> Unit,
    initial: ManualActiveEntry? = null,
    todayEntries: List<ManualActiveEntry> = emptyList(),
    day: LocalDate = LocalDate.now(),
    onEdit: ((ManualActiveEntry) -> Unit)? = null,
    onDelete: ((ManualActiveEntry) -> Unit)? = null,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var calories by remember(initial?.id) { mutableStateOf(initial?.calories?.takeIf { it > 0 } ?: 100) }
    val unit = LocalEnergyUnit.current
    val canSave = calories > 0
    val editing = initial != null
    // AvenCals: a delete asks first, then says it happened. The note lives in
    // the sheet because a Home snackbar would sit under the sheet's scrim.
    var pendingDelete by remember { mutableStateOf<ManualActiveEntry?>(null) }
    // The name outlives the note so its fade-out still reads "“Walk” deleted".
    var deletedName by remember { mutableStateOf("") }
    var showDeleted by remember { mutableStateOf(false) }
    var deletedNonce by remember { mutableStateOf(0) }
    LaunchedEffect(deletedNonce) {
        if (showDeleted) {
            delay(DELETED_NOTE_MS)
            showDeleted = false
        }
    }

    ChompassBottomSheet(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                stringResource(if (editing) R.string.manual_active_edit_title else R.string.manual_active_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.manual_active_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            ChompassTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = stringResource(R.string.manual_active_name_hint),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            // Design v3 (mockup « Dépense active »): the kcal wheel sits in a
            // flat card, the day's total and its entries in a list card below.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(AvenCardShape)
                    .background(AvenTheme.colors.surfaceContainer)
                    .border(AvenSize.hairline, AvenTheme.colors.outlineVariant, AvenCardShape)
                    .padding(AvenSpace.s8),
            ) {
                NumericWheelPicker(
                    value = EnergyFormat.quantity(calories, unit),
                    onValueChange = { calories = EnergyFormat.toKcal(it, unit) },
                    min = EnergyFormat.quantity(10, unit),
                    max = EnergyFormat.quantity(2000, unit),
                    step = EnergyFormat.wheelStep(10, unit),
                    unit = energyUnitLabel(),
                )
            }
            Spacer(Modifier.height(16.dp))
            SheetStickyPrimaryBar(
                primaryLabel = stringResource(
                    if (editing) R.string.action_save else R.string.manual_active_save,
                ),
                primaryEnabled = canSave,
                onPrimary = {
                    if (!canSave) return@SheetStickyPrimaryBar
                    onSave(name, calories)
                    onDismiss()
                },
            )
            AnimatedVisibility(visible = showDeleted, enter = fadeIn(), exit = fadeOut()) {
                DeletedNote(deletedName)
            }
            if (!editing && todayEntries.isEmpty() && onDelete != null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.manual_active_history_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = AvenType.body,
                )
                Spacer(Modifier.height(16.dp))
            }
            if (!editing && todayEntries.isNotEmpty() && onEdit != null && onDelete != null) {
                Spacer(Modifier.height(20.dp))
                val dayLabel = remember(day) {
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                        .withLocale(Locale.getDefault())
                        .format(day)
                }
                val totalText = stringResource(
                    R.string.manual_active_history_total,
                    dayLabel,
                    EnergyFormat.quantity(todayEntries.sumOf { it.calories }, unit),
                    energyUnitLabel(),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AvenSpace.s4)
                        .semantics(mergeDescendants = true) { contentDescription = totalText },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(dayLabel, style = AvenType.titleSection, modifier = Modifier.weight(1f))
                    Text(
                        "${EnergyFormat.quantity(todayEntries.sumOf { it.calories }, unit)} ${energyUnitLabel()}",
                        style = AvenType.numMd.tabular(),
                        color = AvenTheme.colors.energyActive,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(AvenCardShape)
                        .background(AvenTheme.colors.surfaceContainer)
                        .border(AvenSize.hairline, AvenTheme.colors.outlineVariant, AvenCardShape),
                ) {
                    todayEntries.forEachIndexed { i, entry ->
                        if (i > 0) HorizontalDivider(thickness = AvenSize.hairline, color = AvenTheme.colors.outlineVariant)
                        ManualActiveHistoryRow(
                            entry = entry,
                            onEdit = { onEdit(entry) },
                            onDelete = { pendingDelete = entry },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    pendingDelete?.let { entry ->
        ChompassDialog(onDismissRequest = { pendingDelete = null }) {
            Text(
                stringResource(R.string.manual_active_delete_title, entry.name),
                style = AvenType.titleSheet,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.manual_active_delete_message),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChompassDialogActions(
                primaryText = stringResource(R.string.action_delete),
                onPrimary = {
                    pendingDelete = null
                    onDelete?.invoke(entry)
                    deletedName = entry.name
                    showDeleted = true
                    deletedNonce++
                },
                dismissText = stringResource(R.string.action_cancel),
                onDismiss = { pendingDelete = null },
                destructive = true,
            )
        }
    }
}

private const val DELETED_NOTE_MS = 3_000L

/** "“Walk” deleted" note shown in the sheet for a few seconds after a delete. */
@Composable
private fun DeletedNote(name: String) {
    AvenInlineSnackbar(
        message = stringResource(R.string.manual_active_deleted, name),
        modifier = Modifier.padding(top = 16.dp),
        icon = AvenIcons.Filled.CheckCircle,
    )
}

@Composable
private fun ManualActiveHistoryRow(
    entry: ManualActiveEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val rowInteraction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = rowInteraction, indication = LocalIndication.current, onClick = onEdit)
            .padding(start = AvenSpace.s16, end = AvenSpace.s4, top = AvenSpace.s8, bottom = AvenSpace.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            AvenIcons.AutoMirrored.Filled.DirectionsRun,
            contentDescription = null,
            tint = AvenTheme.colors.energyActive,
            modifier = Modifier.size(22.dp),
        )
        Text(
            entry.name,
            modifier = Modifier
                .weight(1f)
                .padding(start = AvenSpace.s12),
            style = AvenType.body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "${EnergyFormat.quantity(entry.calories, LocalEnergyUnit.current)} ${energyUnitLabel()}",
            style = AvenType.numSm.tabular(),
            color = AvenTheme.colors.energyActive,
        )
        IconButton(onClick = onDelete) {
            Icon(
                AvenIcons.Filled.Delete,
                contentDescription = stringResource(R.string.cd_delete_manual_active),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
