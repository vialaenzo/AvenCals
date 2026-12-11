package app.chompass.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.chompass.ui.theme.AppThemeColor
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.ChompassTheme

/*
 * One preview per component state of the design-system step 4 (the Android
 * half of web/app/dev/components.html). Light and dark, plum accent.
 */

@Composable
private fun ControlsFrame(content: @Composable () -> Unit) {
    ChompassTheme(themeColor = AppThemeColor.PLUM, useDynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(AvenSpace.s16),
                verticalArrangement = Arrangement.spacedBy(AvenSpace.s12),
            ) {
                content()
            }
        }
    }
}

@Preview(name = "Buttons light", showBackground = true, widthDp = 360)
@Preview(name = "Buttons dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AvenButtonsPreview() {
    ControlsFrame {
        AvenButtonVariant.entries.forEach { variant ->
            Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                AvenButton(text = variant.name, onClick = {}, variant = variant)
                AvenButton(text = variant.name, onClick = {}, variant = variant, enabled = false)
            }
        }
        AvenButton(text = "Icon", onClick = {}, icon = Icons.Filled.Check)
        AvenButton(text = "Loading", onClick = {}, loading = true, icon = Icons.Filled.Check)
        AvenButton(text = "Compact", onClick = {}, variant = AvenButtonVariant.Secondary, compact = true)
        ChompassPrimaryButton(text = "Primary (sheet)", onClick = {})
    }
}

@Preview(name = "FAB", showBackground = true)
@Composable
private fun AvenFabPreview() {
    ControlsFrame {
        AvenFab(onClick = {}) {
            Icon(Icons.Filled.Add, contentDescription = null)
        }
    }
}

@Preview(name = "Text fields light", showBackground = true, widthDp = 360)
@Preview(name = "Text fields dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AvenTextFieldsPreview() {
    ControlsFrame {
        ChompassTextField(value = "", onValueChange = {}, placeholder = "Nom de l'aliment")
        ChompassTextField(value = "120", onValueChange = {}, supportingText = "Grammes, poids cru")
        ChompassTextField(value = "-4", onValueChange = {}, isError = true, supportingText = "Valeur positive attendue")
    }
}

@Preview(name = "Chips", showBackground = true, widthDp = 360)
@Composable
private fun AvenChipsPreview() {
    ControlsFrame {
        Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            AvenFilterChip(selected = false, onClick = {}, label = { Text("7 j") })
            AvenFilterChip(selected = true, onClick = {}, label = { Text("30 j") })
            AvenFilterChip(selected = false, onClick = {}, label = { Text("1 an") }, enabled = false)
        }
    }
}

@Preview(name = "Switch, checkbox, radio", showBackground = true)
@Preview(name = "Switch, checkbox, radio dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AvenSelectionControlsPreview() {
    ControlsFrame {
        Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            AvenSwitch(checked = false, onCheckedChange = {})
            AvenSwitch(checked = true, onCheckedChange = {})
            AvenSwitch(checked = true, onCheckedChange = {}, enabled = false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
            Checkbox(checked = false, onCheckedChange = {})
            Checkbox(checked = true, onCheckedChange = {})
            RadioButton(selected = false, onClick = {})
            RadioButton(selected = true, onClick = {})
        }
    }
}

@Preview(name = "Segmented tabs", showBackground = true, widthDp = 360)
@Preview(name = "Segmented tabs 320 dp", showBackground = true, widthDp = 320)
@Preview(name = "Segmented tabs dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AvenSegmentedTabsPreview() {
    ControlsFrame {
        ChompassSegmentedTabs(
            options = listOf("Récents", "Fréquents", "Favoris", "Recettes"),
            selected = "Fréquents",
            onSelect = {},
            label = { it },
        )
        UnitToggle(leftLabel = "kg", rightLabel = "lb", isLeft = true, onSelect = {})
    }
}

@Preview(name = "Wheel and slider", showBackground = true, widthDp = 360)
@Composable
private fun AvenWheelAndSliderPreview() {
    ControlsFrame {
        NumericWheelPicker(value = 172, onValueChange = {}, min = 120, max = 220, unit = "cm", modifier = Modifier.width(160.dp))
        Slider(value = 0.4f, onValueChange = {}, colors = avenSliderColors())
    }
}
