package app.chompass.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AvenCardRadius
import app.chompass.ui.theme.AvenFieldShape
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenType

/** Scrim alpha of the remove-photo X badge shown over image thumbnails. */
const val PhotoRemoveBadgeScrimAlpha = 0.62f

@Composable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun ChompassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AvenCardRadius,
    padding: Dp = AvenSpace.s16,
    contentAlignment: Alignment = Alignment.TopStart,
    elevated: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (elevated) 1.dp else 0.dp,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

@Composable
fun ChompassSurfaceColumn(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AvenCardRadius,
    padding: Dp = AvenSpace.s16,
    content: @Composable ColumnScope.() -> Unit,
) {
    ChompassSurface(
        modifier = modifier,
        cornerRadius = cornerRadius,
        padding = 0.dp,
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun ChompassIconBubble(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    iconSize: Dp = 19.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun ChompassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
    ),
    accentColor: Color? = null,
    /** Optional field affordances (search glyph, clear button) — see AddFoodQueryRow. */
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    /** Error state (TextField): 2 dp `error` border; [supportingText] then reads in `error`. */
    isError: Boolean = false,
    /** Help line under the field (`caption`), or the error message when [isError]. */
    supportingText: String? = null,
) {
    val fieldAccent = accentColor ?: MaterialTheme.colorScheme.primary
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        placeholder = {
            if (placeholder.isNotBlank()) {
                Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        textStyle = textStyle,
        shape = AvenFieldShape,
        isError = isError,
        supportingText = if (supportingText != null) {
            { Text(supportingText, style = AvenType.caption) }
        } else {
            null
        },
        colors = avenTextFieldColors(accent = fieldAccent),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChompassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    /** Cap the dialog height to the window and scroll the content when it overflows. */
    scrollable: Boolean = false,
    /**
     * Window inset dispatch for dialogs whose content pads itself from the raw
     * insets (e.g. [androidx.compose.foundation.layout.imePadding] so the Save
     * row clears the keyboard). Floating dialog windows default to
     * decor-fitting, which swallows the IME inset before Compose sees it.
     */
    decorFitsSystemWindows: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = decorFitsSystemWindows,
        ),
    ) {
        // Enter-only scale+fade on first composition (Morphe dialog spec).
        // Exit keeps the platform window fade — window exits cannot be
        // intercepted composable-side.
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        AnimatedVisibility(
            visible = shown,
            enter = scaleIn(
                tween(AppMotion.TweenDefaultMs, easing = AppMotion.EasingStandard),
                initialScale = 0.95f,
            ) + fadeIn(tween(AppMotion.TweenDefaultMs, easing = AppMotion.EasingStandard)),
        ) {
        // M3 AlertDialog recipe (AlertDialogContent in material3 1.4.0):
        // extraLarge shape, surfaceContainerHigh ground, zero tonal
        // elevation, 560dp dialog max width. The free-form content stays a
        // ColumnScope so call sites keep composing title/body rows directly.
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = AvenSpace.s24),
            shape = MaterialTheme.shapes.extraLarge,
            color = glassDialogColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .padding(AvenSpace.s24)
                        .then(
                            if (scrollable) {
                                Modifier
                                    .heightIn(max = maxHeight - 16.dp)
                                    .verticalScroll(rememberScrollState())
                            } else {
                                Modifier
                            }
                        ),
                    verticalArrangement = Arrangement.spacedBy(AvenSpace.s16),
                    content = content,
                )
            }
        }
        }
    }
}

/**
 * The view's single primary action: [AvenButton] in its primary variant
 * (48 dp pill, `primary` / `on-primary`). [loading] swaps the icon for a
 * spinner, keeps the label and ignores clicks.
 */
@Composable
fun ChompassPrimaryButton(
    text: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    enabled: Boolean = true,
    height: Dp = AvenSize.touch,
    icon: ImageVector? = null,
    flushDrafts: Boolean = false,
    loading: Boolean = false,
    content: (@Composable RowScope.() -> Unit)? = null,
) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val label = text ?: androidx.compose.ui.res.stringResource(R.string.action_save)
    AvenButton(
        onClick = {
            if (flushDrafts) {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                MagnitudeDrafts.commitAll()
            }
            onClick()
        },
        modifier = modifier.height(height),
        variant = AvenButtonVariant.Primary,
        enabled = enabled,
        loading = loading,
        hasIcon = icon != null,
    ) {
        when {
            content != null -> content()
            icon != null -> {
                if (!loading) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(AvenSize.iconSm))
                    Spacer(Modifier.width(AvenSpace.s8))
                }
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            else -> Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun ChompassTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = color),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChompassDialogActions(
    primaryText: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = null,
    onDismiss: (() -> Unit)? = null,
    destructive: Boolean = false,
    primaryEnabled: Boolean = true,
) {
    // Typed wheel/numpad drafts must flush before the host's onPrimary reads
    // state — same sink as SheetStickyPrimaryBar / SheetReviewToolbar.
    val commitPrimary = {
        MagnitudeDrafts.commitAll()
        onPrimary()
    }
    // FlowRow instead of Row: long-locale pairs (e.g. "Продолжить редактирование"
    // + "Всё равно анализировать") used to clip the primary button off the right
    // edge; now the primary wraps onto a second line (Codeberg #164). Single-row
    // rendering is unchanged: end-aligned with the same 6 dp gap.
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (dismissText != null && onDismiss != null) {
            TextButton(onClick = onDismiss) {
                Text(dismissText, maxLines = 2, softWrap = true, overflow = TextOverflow.Ellipsis)
            }
        }
        if (destructive) {
            TextButton(
                onClick = commitPrimary,
                enabled = primaryEnabled,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(primaryText, maxLines = 2, softWrap = true, overflow = TextOverflow.Ellipsis)
            }
        } else {
            TextButton(onClick = commitPrimary, enabled = primaryEnabled) {
                Text(primaryText, maxLines = 2, softWrap = true, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
