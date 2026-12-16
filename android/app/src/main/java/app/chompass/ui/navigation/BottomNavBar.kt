package app.chompass.ui.navigation

import app.chompass.ui.icons.AvenIcons
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.chompass.R

/**
 * One bottom tab. As in the mockup (`.a-tab`), the icon is outlined at rest and
 * filled ([selectedIcon]) on the current tab.
 */
data class BottomTab(
    val route: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    @get:StringRes val labelRes: Int,
)

val BottomTabs = listOf(
    BottomTab(ChompassRoutes.HOME, AvenIcons.Outlined.Home, AvenIcons.Filled.Home, R.string.nav_home),
    BottomTab(
        ChompassRoutes.PROGRESS,
        AvenIcons.AutoMirrored.Outlined.ShowChart,
        AvenIcons.AutoMirrored.Filled.ShowChart,
        R.string.nav_progress,
    ),
    // AvenCals « Bilan »: the weekly review, between Progress and Settings.
    BottomTab(ChompassRoutes.REVIEW, AvenIcons.Outlined.Event, AvenIcons.Filled.Event, R.string.nav_review),
    BottomTab(ChompassRoutes.SETTINGS, AvenIcons.Outlined.Settings, AvenIcons.Filled.Settings, R.string.nav_settings),
)

/** AvenCals fork: the Coach tab is gone, so every tab always shows. */
fun bottomTabs(): List<BottomTab> = BottomTabs

/**
 * Bottom padding of a screen's scroll content: 120 dp above the navigation-bar
 * inset, as the mockup's `.view` (`padding-bottom: 120px`). That is the classic
 * bar's footprint (80) plus 40 dp of air (48 over the 16 + 56 pill), so the last row clears the pill at max
 * scroll. The pill takes the navigation-bar inset itself, so this must repeat
 * it — a plain constant left the last scroll item sitting `inset` low, its
 * bottom corners hidden behind the pill. The classic bar (80 + inset) gets the
 * same 120, i.e. 40 dp of air too.
 */
val BottomNavScrollPadding: Dp
    @Composable get() = 120.dp + with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }

/**
 * Height the bottom bar takes above the navigation-bar inset: the classic bar's 80 dp,
 * which also covers the pill (16 dp margin + 56 dp), so overlays sit clear of either.
 */
val BottomNavDockedControlPadding = 80.dp

/**
 * Docked overlays (FAB, chips, snackbar) sit this far above the navigation-bar
 * inset: 96 dp, the mockup's `.fabs` (`bottom: calc(96px + inset)`), i.e. 16 dp
 * above the pill.
 */
val BottomOverlayPadding = BottomNavDockedControlPadding + 16.dp

/**
 * Extra clearance for whatever must stay above a docked FAB: the 56 dp button
 * plus 8 dp of air. The snackbar host sits [BottomOverlayPadding] + this, so an
 * Undo tap never lands on the Add button (audit R2); the food log scrolls
 * [BottomNavScrollPadding] + this, which leaves its last row 32 dp above the
 * button at max scroll (#156: the button used to cover the row's trailing chips).
 */
val BottomFabScrollClearance = 64.dp

/**
 * Codeberg #158: the classic docked Material 3 navigation bar — the standard Android
 * bottom bar the floating pill replaced, driven by the same [FloatingPillItem]s as the
 * pill (outlined icon at rest, filled when selected). [NavigationBar] consumes the
 * navigation-bar inset itself, so its 80 dp height plus the inset equals the pill's
 * footprint and no content padding constant changes with the style. The update badge
 * mirrors the pill's 8 dp dot.
 */
@Composable
fun ChompassClassicBottomBar(items: List<FloatingPillItem>, modifier: Modifier = Modifier) {
    NavigationBar(modifier = modifier) {
        items.forEach { item ->
            NavigationBarItem(
                selected = item.selected == true,
                onClick = item.onClick,
                icon = {
                    if (item.badge) {
                        val updateLabel = stringResource(R.string.about_update_available)
                        BadgedBox(
                            badge = {
                                Badge(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .semantics { contentDescription = updateLabel },
                                )
                            },
                        ) {
                            Icon(item.iconFor(item.selected == true), contentDescription = null)
                        }
                    } else {
                        Icon(item.iconFor(item.selected == true), contentDescription = null)
                    }
                },
                label = { Text(item.label) },
            )
        }
    }
}
