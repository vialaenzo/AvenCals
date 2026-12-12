package app.chompass.ui.settings

import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.ui.components.contentMaxWidth
import app.chompass.ui.navigation.BottomNavScrollPadding
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListChevron
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import androidx.compose.ui.text.style.TextOverflow

/**
 * Pinned bar for a pushed settings screen. [backContentDescription] is where
 * Back returns (the parent screen name), not a visible "< Settings" chip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
    backContentDescription: String = stringResource(R.string.nav_settings),
) {
    // Prototype sub-page header: 48 back target with a 22 arrow, then the
    // title in `title-sheet`, on the page ground (no scrolled state there).
    TopAppBar(
        title = {
            Text(
                title,
                style = AvenType.titleSheet,
                color = AvenTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    AvenIcons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = backContentDescription,
                    tint = AvenTheme.colors.onSurface,
                    modifier = Modifier.size(BackIconSize),
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
        ),
    )
}

/** Back arrow of the sub-page header (prototype `arrow_back`, 22). */
private val BackIconSize = 22.dp

/**
 * Shared scaffold for settings drill-down screens: top bar, then a vertically
 * scrolling column of section cards. Optional [snackbarHost] for one-shot
 * notices (e.g. the keto→day-types pause snackbar on Goals).
 */
@Composable
fun SettingsSubScreen(
    title: String,
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.nav_settings),
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = snackbarHost,
        topBar = { SettingsTopBar(title = title, onBack = onBack, backContentDescription = backLabel) },
    ) { padding ->
        Column(
            Modifier
                .contentMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AvenSpace.s16)
                .padding(top = AvenSpace.s8),
            // Groups sit 16 apart (prototype: `padding-top: 16px` on each heading).
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s16),
        ) {
            content()
            Spacer(Modifier.height(BottomNavScrollPadding))
        }
    }
}

/**
 * Back label for cross-linked settings sub-screens, keyed by the `from` nav
 * argument so users can retrace their path (e.g. Goals → Water → back to Goals).
 */
@Composable
internal fun settingsBackLabel(from: String): String = when (from) {
    "goals" -> stringResource(R.string.settings_section_goals)
    "water" -> stringResource(R.string.settings_water_title)
    "nicotine" -> stringResource(R.string.settings_nicotine_title)
    "caffeine" -> stringResource(R.string.settings_caffeine_title)
    "notifications" -> stringResource(R.string.settings_notifications)
    "data" -> stringResource(R.string.settings_group_data)
    "health" -> stringResource(R.string.settings_section_health)
    "trackers" -> stringResource(R.string.settings_group_trackers)
    "ai" -> stringResource(R.string.settings_group_ai)
    "food" -> stringResource(R.string.settings_group_food)
    else -> stringResource(R.string.nav_settings)
}

/** A related-settings link row (Rule C cross-link footer). */
internal data class RelatedLink(
    val label: String,
    val onClick: () -> Unit,
)

/** "Related" footer shown at the bottom of settings sub-screens. */
@Composable
internal fun RelatedLinks(rows: List<RelatedLink>) {
    Column {
        SettingsSectionLabel(stringResource(R.string.settings_related))
        AvenListCard {
            rows.forEach { row ->
                AvenListRow(
                    title = row.label,
                    onClick = row.onClick,
                    trailing = { AvenListChevron() },
                )
            }
        }
    }
}

/** Hub navigation row (`.a-srow`, prototype `srow`): bubble, title, summary, chevron. */
@Composable
internal fun SettingsHubRow(
    label: String,
    summary: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    AvenListRow(
        title = label,
        subtitle = summary.takeIf { it.isNotBlank() },
        leadingIcon = icon,
        onClick = onClick,
        trailing = { AvenListChevron() },
    )
}
