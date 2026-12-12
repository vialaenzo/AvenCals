package app.chompass.ui.progress

import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.components.rememberChompassSheetState
import app.chompass.ui.components.ChompassBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.LocaleFormat
import app.chompass.models.BodyFatEntry
import app.chompass.models.WeightEntry
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.components.ChompassConfirmDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.AvenCardRadius
import app.chompass.ui.components.ChompassSheetDefaults
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AllWeightHistorySheet(
    entries: List<WeightEntry>,
    useMetric: Boolean,
    onDelete: (java.util.UUID) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberChompassSheetState()
    val fmt = LocaleFormat.mediumDateZoned()
    val sheetSurface = ChompassSheetDefaults.containerColor
    // Design v3: a delete asks first (shared destructive confirmation).
    var pendingDelete by remember { mutableStateOf<WeightEntry?>(null) }
    pendingDelete?.let { entry ->
        HistoryDeleteDialog(
            value = formatWeight(entry.weightKg, useMetric),
            date = fmt.format(entry.date),
            onConfirm = {
                onDelete(entry.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
    ChompassBottomSheet(
        onDismiss = onDismiss,
        sheetState = state,
        containerColor = sheetSurface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.progress_weight_history), style = AvenType.bodyLg, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done), color = AvenTheme.colors.primary) }
            }
            Spacer(Modifier.height(12.dp))
            ChompassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AvenCardRadius,
                padding = 0.dp
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .padding(vertical = 4.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(formatWeight(entry.weightKg, useMetric), style = AvenType.bodyLg, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(2.dp))
                                Text(fmt.format(entry.date), style = AvenType.body, color = AvenTheme.colors.onSurfaceVariant)
                            }
                            IconButton(onClick = { pendingDelete = entry }) {
                                Icon(
                                    AvenIcons.Filled.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = AvenTheme.colors.outlineVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(AvenTheme.colors.onSurface.copy(alpha = 0.08f)))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AllBodyFatHistorySheet(
    entries: List<BodyFatEntry>,
    onDelete: (java.util.UUID) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberChompassSheetState()
    val fmt = LocaleFormat.mediumDateZoned()
    val sheetSurface = ChompassSheetDefaults.containerColor
    val percentUnit = stringResource(R.string.unit_percent)
    var pendingDelete by remember { mutableStateOf<BodyFatEntry?>(null) }
    pendingDelete?.let { entry ->
        HistoryDeleteDialog(
            value = "${LocaleFormat.decimal(entry.bodyFatPercent, 1)}$percentUnit",
            date = fmt.format(entry.date),
            onConfirm = {
                onDelete(entry.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
    ChompassBottomSheet(
        onDismiss = onDismiss,
        sheetState = state,
        containerColor = sheetSurface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.progress_body_fat_history), style = AvenType.bodyLg, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done), color = AvenTheme.colors.primary) }
            }
            Spacer(Modifier.height(12.dp))
            ChompassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AvenCardRadius,
                padding = 0.dp
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .padding(vertical = 4.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${LocaleFormat.decimal(entry.bodyFatPercent, 1)}${stringResource(R.string.unit_percent)}", style = AvenType.bodyLg, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(2.dp))
                                Text(fmt.format(entry.date), style = AvenType.body, color = AvenTheme.colors.onSurfaceVariant)
                            }
                            IconButton(onClick = { pendingDelete = entry }) {
                                Icon(
                                    AvenIcons.Filled.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = AvenTheme.colors.outlineVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(AvenTheme.colors.onSurface.copy(alpha = 0.08f)))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Destructive confirmation before a history entry is deleted (mockup `confirmDlg`). */
@Composable
private fun HistoryDeleteDialog(value: String, date: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ChompassConfirmDialog(
        title = stringResource(R.string.progress_history_delete_title, value),
        message = stringResource(R.string.progress_history_delete_message, date),
        confirmText = stringResource(R.string.action_delete),
        onConfirm = onConfirm,
        onDismissRequest = onDismiss,
        destructive = true,
    )
}
