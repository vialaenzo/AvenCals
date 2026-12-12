package app.chompass.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.chompass.ui.theme.AvenOpacity
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.CapsuleShape

/*
 * Base components of the design system (step 4, docs/design-system/README.md).
 *
 * They read the real roles from [AvenTheme.colors]. `MaterialTheme.colorScheme`
 * stays the compatibility projection of step 1 (its `outline` is the divider,
 * its `secondaryContainer` the neutral selection), so every Material control
 * that must look like the design gets its colors here instead of from the
 * Material defaults. Raw `Switch`, `FilterChip` and `FilledTonalButton` calls
 * outside this file are refused by scripts/check_design_tokens.py.
 */

/** Button hierarchy (R6): one primary per view; every variant is a pill. */
internal enum class AvenButtonVariant { Primary, Tonal, Secondary, Text, Danger, DangerText }

/** Standard (48) and compact (36, still a 48 touch target) button heights. */
private val ButtonHeight = AvenSize.touch
private val ButtonHeightCompact = 36.dp

/** Diameter of the loading indicator that replaces the icon. */
private val ButtonSpinnerSize = AvenSize.iconSm

/**
 * Keyboard focus ring (C7): 2 dp in the `focus` role, 2 dp outside the
 * element. [cornerRadius] is the element's radius; null draws a pill.
 */
internal fun Modifier.avenFocusRing(focused: Boolean, color: Color, cornerRadius: Dp? = null): Modifier =
    drawWithContent {
        drawContent()
        if (focused) {
            val stroke = AvenSize.focus.toPx()
            val offset = 2.dp.toPx() + stroke / 2f
            val ringSize = Size(size.width + 2 * offset, size.height + 2 * offset)
            val radius = cornerRadius?.toPx()?.plus(offset) ?: (ringSize.height / 2f)
            drawRoundRect(
                color = color,
                topLeft = Offset(-offset, -offset),
                size = ringSize,
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = stroke),
            )
        }
    }

/** [avenFocusRing] driven by an interaction source the control already uses. */
@Composable
internal fun Modifier.avenFocusRing(interactionSource: InteractionSource, cornerRadius: Dp? = null): Modifier {
    val focused by interactionSource.collectIsFocusedAsState()
    return avenFocusRing(focused, AvenTheme.colors.focus, cornerRadius)
}

/**
 * Design-system button: [variant] picks the roles, [loading] swaps the icon
 * for a 20 dp spinner, keeps the label and ignores clicks, [compact] is the
 * 36 dp in-row size. Content is a [RowScope] like Material's buttons.
 */
@Composable
internal fun AvenButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AvenButtonVariant = AvenButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
    hasIcon: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = AvenTheme.colors
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val horizontal = when {
        variant == AvenButtonVariant.Text || variant == AvenButtonVariant.DangerText -> AvenSpace.s12
        hasIcon || loading -> AvenSpace.s16
        else -> AvenSpace.s24
    }
    val padding = PaddingValues(horizontal = horizontal, vertical = AvenSpace.s8)
    val sized = modifier
        .avenFocusRing(source)
        .pressScale(source, enabled = enabled && !loading)
        .heightIn(min = if (compact) ButtonHeightCompact else ButtonHeight)
    val disabledContainer = colors.onSurface.copy(alpha = AvenOpacity.disabledContainer)
    val disabledContent = colors.onSurface.copy(alpha = AvenOpacity.disabledContent)
    val click = { if (!loading) onClick() }
    val body: @Composable RowScope.() -> Unit = {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(ButtonSpinnerSize),
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(AvenSpace.s8))
        }
        content()
    }
    when (variant) {
        AvenButtonVariant.Secondary -> OutlinedButton(
            onClick = click,
            modifier = sized,
            enabled = enabled,
            shape = CapsuleShape,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = colors.primary,
                disabledContentColor = disabledContent,
            ),
            border = BorderStroke(1.dp, if (enabled) colors.outline else disabledContainer),
            contentPadding = padding,
            interactionSource = source,
            content = body,
        )
        AvenButtonVariant.Text, AvenButtonVariant.DangerText -> TextButton(
            onClick = click,
            modifier = sized,
            enabled = enabled,
            shape = CapsuleShape,
            colors = ButtonDefaults.textButtonColors(
                contentColor = if (variant == AvenButtonVariant.Text) colors.primary else colors.error,
                disabledContentColor = disabledContent,
            ),
            contentPadding = padding,
            interactionSource = source,
            content = body,
        )
        else -> {
            val (container, onContainer) = when (variant) {
                AvenButtonVariant.Tonal -> colors.primaryContainer to colors.onPrimaryContainer
                AvenButtonVariant.Danger -> colors.error to colors.onError
                else -> colors.primary to colors.onPrimary
            }
            Button(
                onClick = click,
                modifier = sized,
                enabled = enabled,
                shape = CapsuleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = container,
                    contentColor = onContainer,
                    disabledContainerColor = disabledContainer,
                    disabledContentColor = disabledContent,
                ),
                contentPadding = padding,
                interactionSource = source,
                content = body,
            )
        }
    }
}

/**
 * [AvenButton] with a label and an optional leading icon (20 dp by default,
 * hidden while loading). The tonal block button of the mockup (« Ajouter au
 * budget ») is `AvenButton(text, onClick, Modifier.fillMaxWidth(), variant =
 * AvenButtonVariant.Tonal, icon = AvenIcons.Filled.Add, iconSize = 18.dp)`:
 * `primary-container` / `on-primary-container`, 48 high, pill.
 */
@Composable
internal fun AvenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AvenButtonVariant = AvenButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
    icon: ImageVector? = null,
    iconSize: Dp = AvenSize.iconSm,
) {
    AvenButton(
        onClick = onClick,
        modifier = modifier,
        variant = variant,
        enabled = enabled,
        loading = loading,
        compact = compact,
        hasIcon = icon != null,
    ) {
        if (icon != null && !loading) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
            Spacer(Modifier.width(AvenSpace.s8))
        }
        Text(
            text,
            style = if (compact) AvenType.labelSm else AvenType.label,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Floating action button (Fab), the mockup's `.a-fab`: a 56 dp circle in
 * `primary` / `on-primary` by default, its icon at 28 dp, lifted by
 * `shadow-fab` plus the `shadow-glow` halo (the primary at the token's alpha)
 * instead of Material's elevation. Another container keeps `shadow-fab` alone.
 * [shape] lets the extended "continue" chip keep its pill (content as given).
 */
@Composable
internal fun AvenFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = AvenTheme.colors.primary,
    contentColor: Color = AvenTheme.colors.onPrimary,
    shape: Shape = CircleShape,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val shadows = AvenTheme.shadows
    val primary = AvenTheme.colors.primary
    // CSS draws the first box-shadow on top: `shadow-fab, shadow-glow`, so the
    // glow goes down first.
    val lifted = if (containerColor == primary) {
        Modifier
            .avenDropShadow(shape, shadows.glow, primary.copy(alpha = shadows.glow.color.alpha))
            .avenDropShadow(shape, shadows.fab)
    } else {
        Modifier.avenDropShadow(shape, shadows.fab)
    }
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier
            .avenFocusRing(source)
            .pressScale(source)
            .then(lifted),
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        interactionSource = source,
    ) {
        if (shape == CircleShape) {
            // The 24 dp vector is stretched to the mockup's 28 (`.a-fab .ic`).
            androidx.compose.foundation.layout.Box(
                Modifier.size(AvenFabIconSize),
                contentAlignment = androidx.compose.ui.Alignment.Center,
                propagateMinConstraints = true,
            ) { content() }
        } else {
            content()
        }
    }
}

private val AvenFabIconSize = 28.dp

/**
 * Switch (Switch): off = `surface-container-highest` track with a 2 dp
 * `outline` border and an `outline` thumb; on = `primary` track, `on-primary`
 * thumb. Material's defaults would read the projected (divider) outline.
 */
@Composable
internal fun avenSwitchColors(): SwitchColors {
    val c = AvenTheme.colors
    return SwitchDefaults.colors(
        checkedThumbColor = c.onPrimary,
        checkedTrackColor = c.primary,
        checkedBorderColor = c.primary,
        checkedIconColor = c.primary,
        uncheckedThumbColor = c.outline,
        uncheckedTrackColor = c.surfaceContainerHighest,
        uncheckedBorderColor = c.outline,
        uncheckedIconColor = c.surfaceContainerHighest,
    )
}

@Composable
internal fun AvenSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.avenFocusRing(source),
        enabled = enabled,
        colors = avenSwitchColors(),
        interactionSource = source,
    )
}

/**
 * Filter chip (Chip): pill, 1 dp `outline` border and `on-surface-variant`
 * label at rest; selected = `primary-container` / `on-primary-container`
 * without border. Tracker chips keep their semantic tint through
 * [selectedContainerColor] / [selectedLabelColor].
 */
@Composable
internal fun AvenFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    selectedContainerColor: Color = AvenTheme.colors.primaryContainer,
    selectedLabelColor: Color = AvenTheme.colors.onPrimaryContainer,
) {
    val c = AvenTheme.colors
    val source = remember { MutableInteractionSource() }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier.avenFocusRing(source),
        enabled = enabled,
        leadingIcon = leadingIcon,
        shape = CapsuleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = c.onSurfaceVariant,
            selectedContainerColor = selectedContainerColor,
            selectedLabelColor = selectedLabelColor,
            selectedLeadingIconColor = selectedLabelColor,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = c.outline,
            selectedBorderColor = Color.Transparent,
        ),
        interactionSource = source,
    )
}

/**
 * Text and search fields (TextField, C15 / R12): `surface-container-high`
 * ground, 1 dp `outline` at rest, 2 dp [accent] when focused, `error` border
 * and help text in error.
 */
@Composable
internal fun avenTextFieldColors(accent: Color = AvenTheme.colors.primary): TextFieldColors {
    val c = AvenTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.onSurface,
        unfocusedTextColor = c.onSurface,
        disabledTextColor = c.onSurface.copy(alpha = AvenOpacity.disabledContent),
        focusedContainerColor = c.surfaceContainerHigh,
        unfocusedContainerColor = c.surfaceContainerHigh,
        disabledContainerColor = c.surfaceContainerHigh,
        errorContainerColor = c.surfaceContainerHigh,
        cursorColor = accent,
        errorCursorColor = c.error,
        focusedBorderColor = accent,
        unfocusedBorderColor = c.outline,
        disabledBorderColor = c.onSurface.copy(alpha = AvenOpacity.disabledContainer),
        errorBorderColor = c.error,
        focusedLabelColor = accent,
        unfocusedLabelColor = c.onSurfaceVariant,
        errorLabelColor = c.error,
        focusedPlaceholderColor = c.onSurfaceVariant,
        unfocusedPlaceholderColor = c.onSurfaceVariant,
        focusedSupportingTextColor = c.onSurfaceVariant,
        unfocusedSupportingTextColor = c.onSurfaceVariant,
        errorSupportingTextColor = c.error,
        focusedSuffixColor = c.onSurfaceVariant,
        unfocusedSuffixColor = c.onSurfaceVariant,
    )
}

/**
 * Slider (Slider): `primary` thumb and active track, `surface-container-highest`
 * inactive track. [activeColor] lets a semantic slider (water) keep its hue.
 */
@Composable
internal fun avenSliderColors(activeColor: Color = AvenTheme.colors.primary): SliderColors {
    val c = AvenTheme.colors
    return SliderDefaults.colors(
        thumbColor = activeColor,
        activeTrackColor = activeColor,
        inactiveTrackColor = c.surfaceContainerHighest,
        activeTickColor = c.onPrimary,
        inactiveTickColor = c.onSurfaceVariant,
    )
}
