package app.chompass.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import app.chompass.R
import app.chompass.data.NAV_BAR_STYLE_CLASSIC
import app.chompass.data.NAV_BAR_STYLE_PILL
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListChevron
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.components.AvenSwitch
import app.chompass.ui.components.ChompassSegmentedTabs
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.components.isDarkTheme
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.navigation.ChompassRoutes
import app.chompass.ui.progress.TimeRange
import app.chompass.ui.theme.AmbientContrast
import app.chompass.ui.theme.AmbientIntensity
import app.chompass.ui.theme.AmbientPalette
import app.chompass.ui.theme.AmbientSaturation
import app.chompass.ui.theme.AmbientSpeed
import app.chompass.ui.theme.AppThemeColor
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenTokens
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.GlassStrength
import app.chompass.ui.theme.avenAccent

/** Appearance choices, in the mockup's order (Système · Clair · Sombre · OLED). */
private val AppearanceModes = listOf("system", "light", "dark", "oled")

/**
 * « App et affichage » (prototype `settings()`, sub-page `app`): four groups,
 * each a `caption` heading over a card, rows without icon bubbles.
 * - Apparence: inline segmented control in a 12-padded card.
 * - Couleur du thème: a row of 40 swatches (`.swatch`) with a selection ring;
 *   the Android-only fixed launcher icon switch sits under it.
 * - Verre dépoli: frosted glass switch, its « Intensité » segmented control
 *   190 wide on the same row, then the ambient background switch and its
 *   Android-only tuning (intensity, contrast, saturation, speed, palette, tilt).
 * - Barre de navigation: two radio rows.
 * The other Android settings of the page (language, Home and Progress
 * customisation, system pickers) follow in a « Général » group.
 */
@Composable
internal fun SettingsAppSection(
    ui: SettingsUiState,
    vm: SettingsViewModel,
    nav: NavHostController,
    onOpenSheet: (SettingsSheet) -> Unit,
) {
    Column {
        SettingsSectionLabel(stringResource(R.string.settings_appearance))
        ChompassSurface(modifier = Modifier.fillMaxWidth(), padding = AvenSpace.s12) {
            ChompassSegmentedTabs(
                options = AppearanceModes,
                selected = ui.appearanceMode.takeIf { it in AppearanceModes } ?: "system",
                onSelect = vm::setAppearanceMode,
                label = { appearanceLabel(it) },
            )
        }
    }

    Column {
        SettingsSectionLabel(stringResource(R.string.settings_theme_color))
        AvenListCard {
            ThemeSwatchRow(selected = ui.appThemeColor, onSelect = vm::setAppThemeColor)
            SettingsSwitchListRow(
                title = stringResource(R.string.settings_fixed_launcher_icon),
                subtitle = stringResource(R.string.settings_fixed_launcher_icon_subtitle),
                checked = ui.fixedLauncherIcon,
                onCheckedChange = vm::setFixedLauncherIcon,
            )
        }
    }

    Column {
        SettingsSectionLabel(stringResource(R.string.settings_glass_blur))
        AvenListCard {
            SettingsSwitchListRow(
                title = stringResource(R.string.settings_glass_blur),
                subtitle = stringResource(R.string.settings_glass_blur_subtitle),
                checked = ui.glassBlurEnabled,
                onCheckedChange = vm::setGlassBlurEnabled,
            )
            if (ui.glassBlurEnabled) {
                InlineSegmentListRow(
                    title = stringResource(R.string.settings_frost_strength),
                    options = GlassStrength.entries.toList(),
                    selected = ui.glassStrength,
                    onSelect = vm::setGlassStrength,
                ) { stringResource(it.labelRes) }
            }
            SettingsSwitchListRow(
                title = stringResource(R.string.settings_ambient_motion),
                subtitle = stringResource(R.string.settings_ambient_motion_subtitle),
                checked = ui.ambientMotionEnabled,
                onCheckedChange = vm::setAmbientMotionEnabled,
            )
            if (ui.ambientMotionEnabled) {
                StackedSegmentListRow(
                    title = stringResource(R.string.settings_ambient_intensity),
                    options = AmbientIntensity.entries.toList(),
                    selected = ui.ambientIntensity,
                    onSelect = vm::setAmbientIntensity,
                ) { stringResource(it.labelRes) }
                StackedSegmentListRow(
                    title = stringResource(R.string.settings_ambient_contrast),
                    subtitle = stringResource(R.string.settings_ambient_contrast_subtitle),
                    options = AmbientContrast.entries.toList(),
                    selected = ui.ambientContrast,
                    onSelect = vm::setAmbientContrast,
                ) { stringResource(it.labelRes) }
                StackedSegmentListRow(
                    title = stringResource(R.string.settings_ambient_saturation),
                    subtitle = stringResource(R.string.settings_ambient_saturation_subtitle),
                    options = AmbientSaturation.entries.toList(),
                    selected = ui.ambientSaturation,
                    onSelect = vm::setAmbientSaturation,
                ) { stringResource(it.labelRes) }
                StackedSegmentListRow(
                    title = stringResource(R.string.settings_ambient_speed),
                    options = AmbientSpeed.entries.toList(),
                    selected = ui.ambientSpeed,
                    onSelect = vm::setAmbientSpeed,
                ) { stringResource(it.labelRes) }
                StackedSegmentListRow(
                    title = stringResource(R.string.settings_ambient_palette),
                    options = AmbientPalette.entries.toList(),
                    selected = ui.ambientPalette,
                    onSelect = vm::setAmbientPalette,
                ) { stringResource(it.labelRes) }
                SettingsSwitchListRow(
                    title = stringResource(R.string.settings_ambient_tilt),
                    subtitle = stringResource(R.string.settings_ambient_tilt_subtitle),
                    checked = ui.ambientTiltEnabled,
                    onCheckedChange = vm::setAmbientTiltEnabled,
                )
            }
        }
    }

    // Codeberg #158: the bottom bar stays a floating pill or returns to the
    // classic docked Material bar.
    Column {
        SettingsSectionLabel(stringResource(R.string.settings_nav_bar))
        AvenListCard(modifier = Modifier.selectableGroup()) {
            listOf(NAV_BAR_STYLE_PILL, NAV_BAR_STYLE_CLASSIC).forEach { style ->
                SettingsRadioListRow(
                    title = stringResource(
                        if (style == NAV_BAR_STYLE_CLASSIC) R.string.settings_nav_bar_classic
                        else R.string.settings_nav_bar_pill,
                    ),
                    selected = ui.navBarStyle == style,
                    onSelect = { vm.setNavBarStyle(style) },
                )
            }
        }
    }

    Column {
        SettingsSectionLabel(stringResource(R.string.settings_app_group_general))
        AvenListCard {
            AvenListRow(
                title = stringResource(R.string.settings_language_title),
                subtitle = when (ui.appLanguage) {
                    "" -> stringResource(R.string.settings_language_system)
                    else -> ui.appLanguage
                },
                onClick = { onOpenSheet(SettingsSheet.LANGUAGE) },
                trailing = { AvenListChevron() },
            )
            AvenListRow(
                title = stringResource(R.string.settings_home_display),
                onClick = { nav.navigate(ChompassRoutes.HOME_DISPLAY) },
                trailing = { AvenListChevron() },
            )
            AvenListRow(
                title = stringResource(R.string.settings_customize_progress),
                subtitle = stringResource(
                    R.string.settings_customize_progress_summary,
                    stringResource(TimeRange.fromStorageId(ui.progressDefaultRangeId).labelRes),
                    stringResource(
                        if (ui.progressMeasurementSites.isEmpty()) R.string.settings_progress_plots_off
                        else R.string.settings_progress_plots_count,
                        ui.progressMeasurementSites.size,
                    ),
                ),
                onClick = { nav.navigate(ChompassRoutes.CUSTOMIZE_PROGRESS) },
                trailing = { AvenListChevron() },
            )
            SettingsSwitchListRow(
                title = stringResource(R.string.settings_system_date_time_pickers),
                subtitle = stringResource(R.string.settings_system_date_time_pickers_subtitle),
                checked = ui.useSystemDateTimePickers,
                onCheckedChange = vm::setUseSystemDateTimePickers,
            )
        }
    }
}

@Composable
private fun appearanceLabel(mode: String): String = stringResource(
    when (mode) {
        "light" -> R.string.settings_appearance_light
        "dark" -> R.string.settings_appearance_dark
        "oled" -> R.string.settings_appearance_oled
        else -> R.string.settings_appearance_system
    },
)

/**
 * Switch row (prototype `row(t, sw(…), s)`): title in `body`, optional
 * `caption` subtitle, the switch at the end; the whole row toggles.
 */
@Composable
private fun SettingsSwitchListRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    AvenListRow(
        title = title,
        subtitle = subtitle,
        // Explanations are read in full, not cut after two lines.
        subtitleMaxLines = Int.MAX_VALUE,
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        trailing = { AvenSwitch(checked = checked, onCheckedChange = null) },
    )
}

/** Width of the inline segmented control (prototype « Intensité », 190). */
private val InlineSegmentWidth = 190.dp

/** Label on the left, a [InlineSegmentWidth] segmented control on the right (prototype « Intensité »). */
@Composable
private fun <T> InlineSegmentListRow(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    labelFor: @Composable (T) -> String,
) {
    AvenListRow {
        Text(
            title,
            style = AvenType.body,
            color = AvenTheme.colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        ChompassSegmentedTabs(
            options = options,
            selected = selected,
            onSelect = onSelect,
            label = labelFor,
            modifier = Modifier.width(InlineSegmentWidth),
        )
    }
}

/**
 * Android-only ambient tuning: title (and subtitle) over a full-width
 * segmented control, in the `.a-srow` padding.
 */
@Composable
private fun <T> StackedSegmentListRow(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    subtitle: String? = null,
    labelFor: @Composable (T) -> String,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s12),
    ) {
        Text(title, style = AvenType.body, color = AvenTheme.colors.onSurface)
        if (subtitle != null) {
            Spacer(Modifier.height(AvenSpace.s2))
            Text(subtitle, style = AvenType.caption, color = AvenTheme.colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(AvenSpace.s8))
        ChompassSegmentedTabs(
            options = options,
            selected = selected,
            onSelect = onSelect,
            label = labelFor,
        )
    }
}

/** Radio row (prototype `radio(v, t)`): the 20 radio, then the title in `body`. */
@Composable
private fun SettingsRadioListRow(title: String, selected: Boolean, onSelect: () -> Unit) {
    AvenListRow(
        title = title,
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        leading = { RadioMark(selected) },
    )
}

/** Radio size (`.a-radio`): 20 ring, 2 border, 10 dot. */
private val RadioSize = 20.dp
private val RadioBorder = 2.dp
private val RadioDot = 10.dp

@Composable
private fun RadioMark(selected: Boolean) {
    val colors = AvenTheme.colors
    Box(
        Modifier
            .size(RadioSize)
            .border(RadioBorder, if (selected) colors.primary else colors.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(RadioDot)
                    .background(colors.primary, CircleShape),
            )
        }
    }
}

/** Swatch (`.swatch`): 40 disc; the 2 gap + 2 `primary` ring of the selected one fit its 48 target. */
private val SwatchSize = 40.dp
private val SwatchTarget = AvenSize.touch
private val SwatchRing = 2.dp

/**
 * Accent swatches (prototype `accents`): System first (a sweep of four
 * accents), then each accent's `primary` for the current light / dark theme;
 * the selected one wears the ring and a check in its `on-primary`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSwatchRow(selected: AppThemeColor, onSelect: (AppThemeColor) -> Unit) {
    val dark = isDarkTheme()
    // Row padding 12 / 16 / 16 and 12 between discs, less the 4 of each 48 target.
    FlowRow(
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .padding(start = AvenSpace.s12, top = AvenSpace.s8, end = AvenSpace.s12, bottom = AvenSpace.s12),
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s4),
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
    ) {
        AppThemeColor.entries.forEach { themeColor ->
            ThemeSwatch(
                themeColor = themeColor,
                dark = dark,
                selected = themeColor == selected,
                onClick = { onSelect(themeColor) },
            )
        }
    }
}

@Composable
private fun ThemeSwatch(
    themeColor: AppThemeColor,
    dark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val name = stringResource(themeColor.displayNameRes)
    val fill: Modifier
    val checkColor: Color
    if (themeColor.usesSystemPalette) {
        // `.sys-sw`: conic sweep of Prune, Bleu, Vert, Pêche.
        val stops = listOf("plum", "blue", "green", "peach", "plum")
            .map { AvenTokens.accents.getValue(it).light.primary }
        fill = Modifier.background(Brush.sweepGradient(stops))
        checkColor = AvenTokens.accents.getValue(AppThemeColor.DEFAULT_KEY).light.onPrimary
    } else {
        val palette = avenAccent(themeColor).let { if (dark) it.dark else it.light }
        fill = Modifier.background(palette.primary)
        checkColor = palette.onPrimary
    }
    Box(
        Modifier
            .size(SwatchTarget)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .border(SwatchRing, if (selected) AvenTheme.colors.primary else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(SwatchSize)
                .clip(CircleShape)
                .then(fill),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    AvenIcons.Filled.Check,
                    contentDescription = null,
                    tint = checkColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
