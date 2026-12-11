package app.chompass.ui.settings

import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.AvenCardRadius

/**
 * SettingRow stress layout for release screenshot previews: long label + long
 * value rows (the German food-log sort row, the home-display rows) rendered in
 * a narrow column at large font scale. Pins the no-letter-stacking rule:
 * labels must wrap, values must ellipsize — never zero-width vertical text.
 */
@Composable
internal fun SettingRowStressPreviewContent() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChompassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AvenCardRadius,
            padding = 0.dp,
                    ) {
            Column(Modifier.padding(vertical = 4.dp)) {
                SettingRow(
                    label = stringResource(R.string.settings_food_log_sort),
                    value = stringResource(R.string.sort_standard),
                    icon = AvenIcons.Filled.UnfoldMore,
                ) {}
                HorizontalDivider()
                SettingRow(
                    label = stringResource(R.string.home_display_nutrient_cards),
                    value = stringResource(R.string.home_display_show_active_calories_desc),
                ) {}
            }
        }
    }
}

/**
 * SettingRow alignment guard for release screenshot previews: real personal + AI
 * rows with different label lengths. Locks in the rule that the value + trailing
 * icon are pinned to the row's right edge and line up at the same x across rows
 * (no mid-row floating after the dac1d20 label-wrap change).
 */
@Composable
internal fun SettingRowAlignmentPreviewContent() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChompassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AvenCardRadius,
            padding = 0.dp,
                    ) {
            Column(Modifier.padding(vertical = 4.dp)) {
                SettingRow(
                    label = stringResource(R.string.settings_gender),
                    value = "Männlich",
                    icon = AvenIcons.Outlined.Person,
                    inlineMenu = true,
                ) {}
                HorizontalDivider()
                SettingRow(
                    label = stringResource(R.string.settings_height),
                    value = "194 cm",
                    icon = AvenIcons.Outlined.Height,
                ) {}
                HorizontalDivider()
                SettingRow(
                    label = stringResource(R.string.settings_weight),
                    value = "93.4 kg",
                    icon = AvenIcons.Outlined.MonitorWeight,
                ) {}
                HorizontalDivider()
                SettingRow(
                    label = stringResource(R.string.settings_ai_model),
                    value = "gemini-3.6-flash",
                    icon = AvenIcons.Outlined.Tune,
                ) {}
                HorizontalDivider()
                SettingRow(
                    label = stringResource(R.string.settings_api_key),
                    value = "••••••••••••",
                    icon = AvenIcons.Outlined.Key,
                ) {}
            }
        }
    }
}

/** Static settings hub layout for release screenshot previews. */
@Composable
internal fun SettingsScreenPreviewContent(
    @Suppress("UNUSED_PARAMETER") ui: SettingsUiState,
    @Suppress("UNUSED_PARAMETER") latestMeasurementWaistCm: Double? = null,
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.nav_settings),
                style = AvenType.titleScreen,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )

            SettingsSearchField(query = "", onQueryChange = {})

            ChompassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AvenCardRadius,
                padding = 0.dp,
                            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SettingsHubRow(
                        label = stringResource(R.string.settings_section_personal),
                        summary = stringResource(R.string.settings_group_personal_summary),
                        icon = AvenIcons.Outlined.Person,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_section_goals),
                        summary = stringResource(R.string.settings_group_goals_summary),
                        icon = AvenIcons.Outlined.Equalizer,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_section_nutrition_targets),
                        summary = stringResource(R.string.settings_section_nutrition_targets_summary),
                        icon = AvenIcons.Outlined.LocalFireDepartment,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_group_food),
                        summary = stringResource(R.string.settings_group_food_summary),
                        icon = AvenIcons.Outlined.Restaurant,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_group_app_display),
                        summary = stringResource(R.string.settings_group_app_summary),
                        icon = AvenIcons.Outlined.Settings,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_group_trackers),
                        summary = stringResource(R.string.settings_group_trackers_summary),
                        icon = AvenIcons.Outlined.TrackChanges,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_group_ai),
                        summary = stringResource(R.string.settings_section_ai_summary),
                        icon = AvenIcons.Outlined.SmartToy,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_section_speech),
                        summary = stringResource(R.string.settings_section_speech_summary),
                        icon = AvenIcons.Outlined.Mic,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_section_health),
                        summary = stringResource(R.string.settings_section_health_summary),
                        icon = AvenIcons.Outlined.Favorite,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_group_data),
                        summary = stringResource(R.string.settings_group_data_summary),
                        icon = AvenIcons.Outlined.FolderOpen,
                        onClick = {},
                    )
                }
            }

            ChompassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AvenCardRadius,
                padding = 0.dp,
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    SettingsHubRow(
                        label = stringResource(R.string.nav_about),
                        summary = stringResource(R.string.settings_about_summary),
                        icon = AvenIcons.Outlined.Info,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_group_support),
                        summary = stringResource(R.string.settings_group_support_summary),
                        icon = AvenIcons.Outlined.BugReport,
                        onClick = {},
                    )
                    HorizontalDivider()
                    SettingsHubRow(
                        label = stringResource(R.string.settings_group_legal),
                        summary = stringResource(R.string.settings_group_legal_summary),
                        icon = AvenIcons.Outlined.Lock,
                        onClick = {},
                    )
                }
            }
        }
    }
}
