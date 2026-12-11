package app.chompass.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.HabitPreset
import app.chompass.models.HabitPresetCatalog
import app.chompass.models.HabitPresetDomain
import app.chompass.models.WaterAmountFormat
import app.chompass.models.WaterQuickPresets
import app.chompass.ui.components.AnimatedNumberText
import app.chompass.ui.components.avenSliderColors
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.caffeine
import app.chompass.ui.theme.warning
import app.chompass.ui.theme.water
import kotlin.math.roundToInt

/*
 * Quick-log rows of the trackers (water, nicotine, caffeine). They used to sit
 * in a "Trackers" zone of the Add Food sheet; that zone is gone (E11, decided
 * in the design system), so each row now opens its tracker's own history
 * sheet, reached from the tracker card on Home. Same presets, same Custom
 * path, same callbacks: only the place changed.
 */

/** Light glass container of a quick-log row ([SheetPillRow] look). */
@Composable
private fun Modifier.quickLogContainer(): Modifier {
    val shape = MaterialTheme.shapes.large
    return this
        .fillMaxWidth()
        .clip(shape)
        .background(AvenTheme.colors.surfaceContainerHigh.copy(alpha = SheetPillFillAlpha))
        .border(AvenSize.hairline, AvenTheme.colors.outlineVariant, shape)
}

/** Water: a slider over the quick presets, + to log the amount, a Custom button. */
@Composable
internal fun WaterQuickLogRow(
    presetsMl: List<Int>,
    useMetric: Boolean,
    onWater: (Int) -> Unit,
    onWaterCustom: () -> Unit,
) {
    val presets = remember(presetsMl) {
        WaterQuickPresets(presetsMl).validatedOrDefault().amountsMl
    }
    var selectedIndex by remember(presets) {
        mutableIntStateOf((presets.size / 2).coerceAtMost(presets.lastIndex).coerceAtLeast(0))
    }
    LaunchedEffect(presets) {
        selectedIndex = selectedIndex.coerceIn(0, presets.lastIndex)
    }
    val selectedMl = presets[selectedIndex]

    Row(
        Modifier
            .quickLogContainer()
            .padding(start = AvenSpace.s12, end = AvenSpace.s4, top = AvenSpace.s4, bottom = AvenSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.WaterDrop,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.water,
            modifier = Modifier.size(AvenSize.iconSm),
        )
        if (presets.size > 1) {
            Slider(
                value = selectedIndex.toFloat(),
                onValueChange = { selectedIndex = it.roundToInt().coerceIn(0, presets.lastIndex) },
                valueRange = 0f..presets.lastIndex.toFloat(),
                steps = (presets.size - 2).coerceAtLeast(0),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = AvenSpace.s4),
                colors = avenSliderColors(),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        AnimatedNumberText(
            value = quickWaterAmountLabel(selectedMl, useMetric),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = AvenTheme.colors.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 52.dp),
        )
        IconButton(onClick = { onWater(selectedMl) }) {
            Icon(
                Icons.Filled.Add,
                contentDescription = stringResource(R.string.cd_log_water),
                tint = AvenTheme.colors.primary,
                modifier = Modifier.size(AvenSize.icon),
            )
        }
        IconButton(onClick = onWaterCustom) {
            Icon(
                Icons.Filled.DriveFileRenameOutline,
                contentDescription = stringResource(R.string.water_custom_short),
                tint = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(AvenSize.iconSm),
            )
        }
    }
}

@Composable
private fun quickWaterAmountLabel(ml: Int, useMetric: Boolean): String =
    if (useMetric) {
        stringResource(R.string.water_amount_ml, ml)
    } else {
        stringResource(R.string.water_amount_fl_oz, WaterAmountFormat.flOzFromMl(ml))
    }

/**
 * Nicotine: one +1 chip per quick kind and a Custom button. Nothing renders
 * when every quick kind is deselected (MUST 2): Custom stays on the sheet.
 */
@Composable
internal fun NicotineQuickLogRow(
    quickKinds: List<String>,
    presets: List<HabitPreset>,
    onNicotine: (String) -> Unit,
    onNicotineCustom: () -> Unit,
) {
    val chips = remember(quickKinds, presets) {
        HabitPresetDomain.NICOTINE.hubPresets(quickKinds, HabitPresetCatalog(presets))
    }
    if (chips.isEmpty()) return
    FlowRow(
        Modifier
            .quickLogContainer()
            .padding(horizontal = AvenSpace.s12, vertical = AvenSpace.s4),
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
    ) {
        chips.forEach { preset ->
            AssistChip(
                onClick = { onNicotine(preset.id) },
                label = {
                    Text(
                        stringResource(
                            R.string.nicotine_quick_plus_one,
                            trackerPresetLabel(presets, preset.id, HabitPresetDomain.NICOTINE),
                        ),
                        maxLines = 1,
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.warning.copy(alpha = 0.12f),
                ),
            )
        }
        IconButton(onClick = onNicotineCustom) {
            Icon(
                Icons.Filled.DriveFileRenameOutline,
                contentDescription = stringResource(R.string.nicotine_custom_short),
                tint = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(AvenSize.iconSm),
            )
        }
    }
}

/**
 * Caffeine: one +1 chip per quick kind (the kind's default mg) and a Custom
 * button. Nothing renders when every quick kind is deselected.
 */
@Composable
internal fun CaffeineQuickLogRow(
    quickKinds: List<String>,
    presets: List<HabitPreset>,
    onCaffeine: (String) -> Unit,
    onCaffeineCustom: () -> Unit,
) {
    val chips = remember(quickKinds, presets) {
        HabitPresetDomain.CAFFEINE.hubPresets(quickKinds, HabitPresetCatalog(presets))
    }
    if (chips.isEmpty()) return
    FlowRow(
        Modifier
            .quickLogContainer()
            .padding(horizontal = AvenSpace.s12, vertical = AvenSpace.s4),
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
    ) {
        chips.forEach { preset ->
            AssistChip(
                onClick = { onCaffeine(preset.id) },
                label = {
                    Text(
                        stringResource(
                            R.string.caffeine_quick_plus_one,
                            trackerPresetLabel(presets, preset.id, HabitPresetDomain.CAFFEINE),
                        ),
                        maxLines = 1,
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.caffeine.copy(alpha = 0.12f),
                ),
            )
        }
        IconButton(onClick = onCaffeineCustom) {
            Icon(
                Icons.Filled.DriveFileRenameOutline,
                contentDescription = stringResource(R.string.caffeine_custom_short),
                tint = AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(AvenSize.iconSm),
            )
        }
    }
}
