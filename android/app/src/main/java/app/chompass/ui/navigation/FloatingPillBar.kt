package app.chompass.ui.navigation

import app.chompass.ui.icons.AvenIcons
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import app.chompass.ui.theme.CapsuleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.ui.components.LocalBottomBarHaze
import app.chompass.ui.components.avenDropShadow
import app.chompass.ui.components.avenInnerHighlight
import app.chompass.ui.components.hazeGlassFill
import app.chompass.ui.components.pressScale
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.ChompassTraitsDefaults
import kotlin.math.roundToInt

/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-manager
 *
 * The floating pill bar below is ported from MorpheApp/morphe-manager (GPL-3),
 * adapted for Chompass.
 */

/**
 * One action of the bottom pill.
 *
 * @param icon The icon at rest (outlined, as the mockup's `.a-tab`).
 * @param selected Set for a tab: whether it is on screen, which the pill's indicator
 *   slides under.
 * @param badge Draws the small update-available dot on the icon.
 * @param selectedIcon The icon while [selected] (filled); defaults to [icon].
 */
@Immutable
class FloatingPillItem(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val selected: Boolean? = null,
    val badge: Boolean = false,
    val selectedIcon: ImageVector = icon,
) {
    /** Filled while selected, outlined at rest. */
    fun iconFor(selected: Boolean): ImageVector = if (selected) selectedIcon else icon
}

/**
 * Tabs on a pill floating over the bottom of the content, which scrolls on beneath it to
 * the edge of the screen. The glass fill comes from [LocalBottomBarHaze]'s sources; the
 * bar takes the navigation-bar inset itself, so content under it should not, and should
 * leave room for inset + 16 + 64 dp (see [BottomNavScrollPadding]).
 *
 * As in the mockup (`.a-nav.float`): the pill spans the width less 16 dp on each side,
 * is tinted `nav-bar` (`surface-container-high` with glass off) over the blur, has a
 * hairline, the `shadow-highlight` reflection and the `shadow-fab` drop shadow; tabs
 * share it evenly and show their icon only, outlined at rest and filled when selected
 * (the label stays the tab's accessible name and its tooltip), and the selected tab
 * sits on a 64 x 44 dp `nav-indicator`.
 */
@Composable
fun ChompassFloatingPillBar(items: List<FloatingPillItem>, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shadows = AvenTheme.shadows
            // Mockup `.no-glass`: the bar turns opaque `surface-container-high`.
            val tint = if (ChompassTraitsDefaults.glassBlur()) {
                AvenTheme.colors.navBar
            } else {
                AvenTheme.colors.surfaceContainerHigh
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .height(FloatingPillHeight)
                    // The glass fill is opaque (blur over a solid ground), so the
                    // shadow never darkens the pill itself, as CSS box-shadow.
                    .avenDropShadow(CapsuleShape, shadows.fab)
                    .hazeGlassFill(tint, CapsuleShape, LocalBottomBarHaze.current)
                    .avenInnerHighlight(CapsuleShape, shadows.highlight)
                    .border(AvenSize.hairline, AvenTheme.colors.outlineVariant, CapsuleShape),
                shape = CapsuleShape,
                color = Color.Transparent,
            ) {
                Box(modifier = Modifier.padding(horizontal = PillInset)) {
                    // Horizontal span of each slot from the pill's left edge, which the
                    // selection indicator travels between. Measured from the left on either
                    // layout direction, so the indicator is placed from that edge too rather
                    // than mirrored onto it
                    val slots = remember { mutableStateMapOf<Int, IntRange>() }

                    SelectionIndicator(
                        span = slots[items.indexOfFirst { it.selected == true }],
                        modifier = Modifier.align(AbsoluteAlignment.CenterLeft),
                    )
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        items.forEachIndexed { index, item ->
                            PillAction(
                                item = item,
                                modifier = Modifier.onPlaced { coordinates ->
                                    val left = coordinates.positionInParent().x.roundToInt()
                                    slots[index] = left until left + coordinates.size.width
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fill behind the selected tab: a [PillIndicatorWidth] x [PillIndicatorHeight] capsule
 * centred on the tab's slot (narrower when the slot is), sliding over to the next tab
 * rather than jumping there.
 */
@Composable
private fun SelectionIndicator(span: IntRange?, modifier: Modifier = Modifier) {
    span ?: return
    val density = LocalDensity.current
    val slotWidth = span.last + 1 - span.first
    val indicatorWidth = minOf(slotWidth, with(density) { PillIndicatorWidth.roundToPx() })
    val left by animateIntAsState(
        span.first + (slotWidth - indicatorWidth) / 2,
        AppMotion.spatialSpring(),
        label = "pill_indicator_left",
    )

    Box(
        modifier = modifier
            .absoluteOffset { IntOffset(left, 0) }
            .width(with(density) { indicatorWidth.toDp() })
            .height(PillIndicatorHeight)
            .background(AvenTheme.colors.navIndicator, CapsuleShape),
    )
}

/**
 * One action of the pill: its icon alone, in an equal share of the pill. The selected tab
 * sits on the shared indicator; the label is the action's accessible name and its tooltip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowScope.PillAction(
    item: FloatingPillItem,
    modifier: Modifier = Modifier,
) {
    val isSelected = item.selected == true
    val iconColor by animateColorAsState(
        if (isSelected) AvenTheme.colors.onSurface
        else AvenTheme.colors.onSurfaceVariant,
        label = "pill_icon_color",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val shownIcon = item.iconFor(isSelected)
    val icon: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = shownIcon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(AvenSize.icon),
            )
            // Filled settings cuts a 7.2/24 hub. On the glass pill the ambient
            // field shows through it as a pink speck (#149). The outlined gear's
            // ring is part of the glyph and stays open.
            if (shownIcon == AvenIcons.Filled.Settings) {
                Box(
                    Modifier
                        .size(7.dp)
                        .background(iconColor, CircleShape),
                )
            }
        }
    }

    val action: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(PillActionHeight)
                .pressScale(interactionSource)
                .clip(CapsuleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Tab,
                    onClick = item.onClick,
                )
                .semantics {
                    contentDescription = item.label
                    item.selected?.let { selected = it }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (item.badge) {
                val updateLabel = stringResource(R.string.about_update_available)
                BadgedBox(
                    badge = {
                        // Default anchor is the icon's top-end corner. An inward
                        // offset landed the dot in the gear hole (#149).
                        Badge(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .semantics { contentDescription = updateLabel },
                        )
                    },
                ) {
                    icon()
                }
            } else {
                icon()
            }
        }
    }

    // The weight must land on this Box so Row still sees it as the direct child; TooltipBox
    // applies its own modifier to an inner wrapper, which Row can't see
    Box(modifier = modifier.weight(1f)) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(item.label) } },
            state = rememberTooltipState(),
        ) {
            action()
        }
    }
}

internal val FloatingPillHeight = 64.dp
private val PillActionHeight = 52.dp
private val PillIndicatorWidth = 64.dp
private val PillIndicatorHeight = 44.dp
private val PillInset = 6.dp
