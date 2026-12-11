package app.chompass.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType

/*
 * Messages of the design system (step 5): banners and the in-sheet snackbar.
 * The screen snackbar is [ChompassSnackbarHost]. Both read the real roles
 * from [AvenTheme.colors].
 */

/** Banner variants (Banner component). */
internal enum class AvenBannerVariant {
    /** Tip or information: `surface-container-high`, `on-surface`, icon `primary`. */
    Info,

    /** Highlight: `secondary-container` / `on-secondary-container`. */
    Highlight,

    /** Warning: `surface-container-high` with a 3 dp `warning` stripe on the start edge. */
    Warning,

    /** Error: `error-container` / `on-error-container`, icon `error`. */
    Error,
}

/** Width of the start stripe of a [AvenBannerVariant.Warning] banner. */
private val BannerStripeWidth = 3.dp

/**
 * Banner (design system step 5): `radius-lg` card, 20 dp icon, `body` text on
 * two lines at most, optional text action and a ✕ with a 48 dp target. The
 * banner never covers content: the caller places it in the flow (or above
 * the FAB on Home). The whole banner is clickable when [onClick] is set.
 */
@Composable
internal fun AvenBanner(
    text: String,
    modifier: Modifier = Modifier,
    variant: AvenBannerVariant = AvenBannerVariant.Info,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    dismissContentDescription: String? = null,
) {
    val colors = AvenTheme.colors
    val container: Color
    val content: Color
    val iconTint: Color
    when (variant) {
        AvenBannerVariant.Info, AvenBannerVariant.Warning -> {
            container = colors.surfaceContainerHigh
            content = colors.onSurface
            iconTint = if (variant == AvenBannerVariant.Warning) colors.warning else colors.primary
        }
        AvenBannerVariant.Highlight -> {
            container = colors.secondaryContainer
            content = colors.onSecondaryContainer
            iconTint = colors.onSecondaryContainer
        }
        AvenBannerVariant.Error -> {
            container = colors.errorContainer
            content = colors.onErrorContainer
            iconTint = colors.error
        }
    }
    val shape = MaterialTheme.shapes.large
    val outlined = variant == AvenBannerVariant.Info || variant == AvenBannerVariant.Warning
    val stripe = colors.warning
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(container)
            .then(if (outlined) Modifier.border(AvenSize.hairline, colors.outlineVariant, shape) else Modifier)
            .then(
                if (variant == AvenBannerVariant.Warning) {
                    Modifier.drawBehind {
                        drawRect(stripe, size = Size(BannerStripeWidth.toPx(), size.height))
                    }
                } else {
                    Modifier
                }
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = AvenSize.touch)
            .padding(
                start = AvenSpace.s16,
                end = if (onDismiss != null) AvenSpace.s4 else AvenSpace.s16,
                top = AvenSpace.s4,
                bottom = AvenSpace.s4,
            )
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(AvenSize.iconSm))
            Spacer(Modifier.width(AvenSpace.s12))
        }
        Text(
            text,
            modifier = Modifier.weight(1f),
            style = AvenType.body,
            fontWeight = FontWeight.Medium,
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (actionLabel != null && onAction != null) {
            AvenButton(onClick = onAction, variant = AvenButtonVariant.Text, compact = true) {
                Text(actionLabel, style = AvenType.label, maxLines = 1)
            }
        }
        if (onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(AvenSize.touch)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = dismissContentDescription,
                    tint = content,
                    modifier = Modifier.size(AvenSize.iconSm),
                )
            }
        }
    }
}

/**
 * Snackbar shown inside a sheet (e.g. "« X » deleted" in Active energy):
 * same look as [ChompassSnackbarHost] — opaque `surface-container-highest`,
 * `radius-lg`, hairline — with an optional 20 dp state icon (`success` by
 * default) and text action. Announced politely.
 */
@Composable
internal fun AvenInlineSnackbar(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = AvenTheme.colors.success,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = AvenTheme.colors
    val shape = MaterialTheme.shapes.large
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerHighest)
            .border(AvenSize.hairline, colors.outlineVariant, shape)
            .heightIn(min = AvenSize.touch)
            .padding(
                start = AvenSpace.s16,
                end = if (actionLabel != null) AvenSpace.s4 else AvenSpace.s16,
                top = AvenSpace.s4,
                bottom = AvenSpace.s4,
            )
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(AvenSize.iconSm))
            Spacer(Modifier.width(AvenSpace.s12))
        }
        Text(
            message,
            modifier = Modifier.weight(1f),
            style = AvenType.body,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (actionLabel != null && onAction != null) {
            AvenButton(onClick = onAction, variant = AvenButtonVariant.Text) {
                Text(actionLabel, style = AvenType.label, maxLines = 1)
            }
        }
    }
}
