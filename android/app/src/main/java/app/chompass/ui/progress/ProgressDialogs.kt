package app.chompass.ui.progress

import app.chompass.ui.theme.AvenTheme
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.chompass.models.LocaleFormat
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.Alignment
import app.chompass.ui.theme.AppMotion
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.ui.components.DateWheelPicker
import app.chompass.ui.components.DecimalWheelPicker
import app.chompass.ui.components.parseTypedDate
import app.chompass.ui.components.ChompassDialog
import app.chompass.ui.components.ChompassDialogActions
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.ChompassTextField
import app.chompass.ui.components.MagnitudeDrafts
import app.chompass.ui.components.SplitDecimalWheelPicker
import app.chompass.ui.components.UnitToggle
import app.chompass.ui.theme.AvenType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import app.chompass.models.UnitFormat
import app.chompass.models.BodyCompositionEntry
import androidx.compose.ui.text.style.TextOverflow

@Composable
internal fun AddWeightDialog(
    useMetric: Boolean,
    initialKg: Double,
    onUnitChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (Double, Instant) -> Unit
) {
    var pickerKg by remember { mutableStateOf(initialKg) }
    var metric by remember { mutableStateOf(useMetric) }
    var advanced by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf(LocalDate.now()) }
    var typedDateDigits by remember { mutableStateOf<String?>(null) }
    var hourText by remember { mutableStateOf(LocalTime.now().hour.toString().padStart(2, '0')) }
    var minuteText by remember { mutableStateOf(LocalTime.now().minute.toString().padStart(2, '0')) }
    ChompassDialog(onDismissRequest = onDismiss, scrollable = true) {
        Text(stringResource(R.string.progress_log_weight_title), style = AvenType.titleSheet, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        // kg / lb (Android extra): a small segmented control; a fixed width
        // gives each segment room around its label (mockup `.a-seg`).
        UnitToggle(
            stringResource(R.string.unit_kg),
            stringResource(R.string.unit_lbs),
            metric,
            { metric = it; onUnitChange(it) },
            Modifier.width(UnitToggleWidth),
        )
        if (metric) {
            SplitDecimalWheelPicker(
                value = pickerKg.coerceIn(30.0, 250.0),
                onValueChange = { pickerKg = it },
                min = 30,
                max = 250,
                unit = stringResource(R.string.unit_kg)
            )
        } else {
            val lbs = (UnitFormat.kgToLbs(pickerKg)).coerceIn(60.0, 500.0)
            SplitDecimalWheelPicker(
                value = lbs,
                onValueChange = { newLbs -> pickerKg = UnitFormat.lbsToKg(newLbs) },
                min = 60,
                max = 500,
                unit = stringResource(R.string.unit_lbs)
            )
        }
        AdvancedDateRow(advanced = advanced, pickedDate = pickedDate, onToggle = { advanced = !advanced })
        AnimatedVisibility(
            visible = advanced,
            enter = expandVertically(expandFrom = Alignment.Top, animationSpec = AppMotion.spatialSpring()),
            exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = AppMotion.spatialSpring()),
        ) {
            DateWheelPicker(
                selected = pickedDate,
                onSelect = { pickedDate = it },
                minYear = LocalDate.now().year - 10,
                maxYear = LocalDate.now().year,
                onTypedDraftChange = { typedDateDigits = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChompassTextField(
                    value = hourText,
                    onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                    placeholder = stringResource(R.string.placeholder_hour),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                ChompassTextField(
                    value = minuteText,
                    onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                    placeholder = stringResource(R.string.placeholder_minute),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        // Design v3 (mockup `weightDlg`): Cancel as a `primary` text button,
        // Save as a pill sized to its label.
        ChompassDialogActions(
            primaryText = stringResource(R.string.action_save),
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
            onPrimary = {
                    // Typed mode keeps the draft until Done / flip-to-wheel; Save must flush it
                    // or type-then-Save writes the previous kg (Codeberg #63).
                    MagnitudeDrafts.commitAll()
                    val hour = hourText.toIntOrNull()?.coerceIn(0, 23) ?: LocalTime.now().hour
                    val minute = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: LocalTime.now().minute
                    val loggedAt = if (advanced) {
                        (parseTypedDate(typedDateDigits, LocalDate.now().year - 10, LocalDate.now().year)
                            ?: pickedDate)
                            .atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant()
                    } else {
                        Instant.now()
                    }
                    onSubmit(pickerKg, loggedAt)
            },
        )
    }
}

@Composable
internal fun AddBodyFatDialog(
    initialFraction: Double,
    onDismiss: () -> Unit,
    onSubmit: (Double, Instant) -> Unit
) {
    var pct by remember { mutableStateOf(initialFraction * 100) }
    var advanced by remember { mutableStateOf(false) }
    var pickedDate by remember { mutableStateOf(LocalDate.now()) }
    var typedDateDigits by remember { mutableStateOf<String?>(null) }
    var hourText by remember { mutableStateOf(LocalTime.now().hour.toString().padStart(2, '0')) }
    var minuteText by remember { mutableStateOf(LocalTime.now().minute.toString().padStart(2, '0')) }
    ChompassDialog(onDismissRequest = onDismiss, scrollable = true) {
        Text(stringResource(R.string.progress_log_body_fat_title), style = AvenType.titleSheet, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        DecimalWheelPicker(
            value = pct.coerceIn(3.0, 60.0),
            onValueChange = { pct = it },
            min = 3.0,
            max = 60.0,
            step = 0.1,
            unit = stringResource(R.string.unit_percent)
        )
        AdvancedDateRow(advanced = advanced, pickedDate = pickedDate, onToggle = { advanced = !advanced })
        AnimatedVisibility(
            visible = advanced,
            enter = expandVertically(expandFrom = Alignment.Top, animationSpec = AppMotion.spatialSpring()),
            exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = AppMotion.spatialSpring()),
        ) {
            DateWheelPicker(
                selected = pickedDate,
                onSelect = { pickedDate = it },
                minYear = LocalDate.now().year - 10,
                maxYear = LocalDate.now().year,
                onTypedDraftChange = { typedDateDigits = it },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChompassTextField(
                    value = hourText,
                    onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                    placeholder = stringResource(R.string.placeholder_hour),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                ChompassTextField(
                    value = minuteText,
                    onValueChange = { minuteText = it.filter(Char::isDigit).take(2) },
                    placeholder = stringResource(R.string.placeholder_minute),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        ChompassDialogActions(
            primaryText = stringResource(R.string.action_save),
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
            onPrimary = {
                    MagnitudeDrafts.commitAll()
                    val hour = hourText.toIntOrNull()?.coerceIn(0, 23) ?: LocalTime.now().hour
                    val minute = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: LocalTime.now().minute
                    val loggedAt = if (advanced) {
                        (parseTypedDate(typedDateDigits, LocalDate.now().year - 10, LocalDate.now().year)
                            ?: pickedDate)
                            .atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant()
                    } else {
                        Instant.now()
                    }
                    onSubmit(pct / 100.0, loggedAt)
            },
        )
    }
}

/**
 * Manual scale-metrics entry: five optional fields (bone mass, total body water,
 * muscle mass, lean mass in kg/lb, plus the unitless visceral-fat rating). Saving
 * upserts the row for the day (the repository merges same-day metrics), and an
 * empty submit is a plain dismiss — no zero row is ever written.
 */
@Composable
internal fun AddBodyCompositionDialog(
    useMetric: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (BodyCompositionEntry) -> Unit,
) {
    var metric by remember { mutableStateOf(useMetric) }
    val drafts = remember {
        mutableStateMapOf<BodyCompositionEntry.CompositionMetric, String>().apply {
            BodyCompositionEntry.CompositionMetric.entries.forEach { put(it, "") }
        }
    }

    /** Draft text → kg (or the raw rating); null when blank or unparsable. */
    fun parsed(m: BodyCompositionEntry.CompositionMetric): Double? {
        val raw = drafts[m]?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: return null
        if (!raw.isFinite() || raw <= 0) return null
        return if (m.isMass && !metric) UnitFormat.lbsToKg(raw) else raw
    }

    ChompassDialog(
        onDismissRequest = onDismiss,
        // Device pass 2026-10-29: with the keyboard open the Save row sat
        // under the IME. Scrolling the content is not enough — lift the whole
        // dialog above the keyboard. imePadding only sees the inset when the
        // dialog window stops decor-fitting, hence decorFitsSystemWindows =
        // false; scoped to this dialog, not ChompassDialog's default.
        modifier = Modifier.imePadding(),
        decorFitsSystemWindows = false,
        scrollable = true,
    ) {
        Text(
            stringResource(R.string.progress_log_scale_metrics_title),
            style = AvenType.titleSheet,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        UnitToggle(
            stringResource(R.string.unit_kg),
            stringResource(R.string.unit_lbs),
            metric,
            { metric = it },
            Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        for (m in BodyCompositionEntry.CompositionMetric.entries) {
            ChompassTextField(
                value = drafts[m].orEmpty(),
                onValueChange = { input ->
                    drafts[m] = input.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
                },
                placeholder = stringResource(m.labelRes),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
        ChompassDialogActions(
            primaryText = stringResource(R.string.action_save),
            dismissText = stringResource(R.string.action_cancel),
            onDismiss = onDismiss,
            onPrimary = {
                val entry = BodyCompositionEntry.CompositionMetric.entries.fold(
                    BodyCompositionEntry()
                ) { acc, m -> acc.setting(m, parsed(m)) }
                // Empty submit is a no-op dismiss; the repo would reject it anyway.
                if (!entry.hasAnyValue) onDismiss() else onSubmit(entry)
            },
        )
    }
}

/**
 * « Avancé » row of the log dialogs (mockup `weightDlg`): a text button that
 * reveals the date and time fields, and on the right the muted caption of
 * the date the entry goes to (« Aujourd’hui » until another day is picked).
 */
@Composable
private fun AdvancedDateRow(advanced: Boolean, pickedDate: LocalDate, onToggle: () -> Unit) {
    val expandedLabel = stringResource(R.string.cd_expanded)
    val collapsedLabel = stringResource(R.string.cd_collapsed)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AvenButton(
            text = stringResource(R.string.action_advanced),
            onClick = onToggle,
            modifier = Modifier.semantics { stateDescription = if (advanced) expandedLabel else collapsedLabel },
            variant = AvenButtonVariant.Text,
        )
        Spacer(Modifier.weight(1f))
        Text(
            if (!advanced || pickedDate == LocalDate.now()) {
                stringResource(R.string.home_today)
            } else {
                LocaleFormat.mediumDate().format(pickedDate)
            },
            style = AvenType.caption,
            color = AvenTheme.colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** Width of the kg / lb toggle: two segments of about 66 with the 4 inset. */
private val UnitToggleWidth = 144.dp
