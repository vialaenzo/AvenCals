package app.chompass.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import app.chompass.ui.icons.AvenIcons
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonDefaults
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
import app.chompass.ui.theme.AvenTheme
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.BorderStroke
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

/**
 * Screen card (`.a-card` of the design v3 mockup): `surface-container`, a
 * 0.5 `outline-variant` filet, no shadow, `radius-xl` (20, [AvenCardRadius])
 * and 16 padding by default. Content reads `on-surface`.
 */
@Composable
fun ChompassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AvenCardRadius,
    padding: Dp = AvenSpace.s16,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val colors = AvenTheme.colors
    Surface(
        modifier = modifier,
        shape = shape,
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
        border = BorderStroke(AvenSize.hairline, colors.outlineVariant),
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

/** [ChompassSurface] whose content is a [Column]. */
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

/** Dialog width range (Dialog component: 280 to 400). */
internal val ChompassDialogMinWidth = 280.dp
internal val ChompassDialogMaxWidth = 400.dp

/**
 * The single dialog template (`ChompassDialog`, design system step 5): scrim,
 * a `glass-dialog` card at `radius-2xl` (28) with a hairline and a 24 margin,
 * 280 to 400 wide, scale 0.95 → 1 + fade in 220 ms `easing-exit`.
 *
 * Content is a [ColumnScope] with 16 between rows, in this order:
 * [ChompassDialogTitle] (`title-sheet`, two lines then an ellipsis, R15),
 * optional [ChompassDialogMessage] (`body`, `on-surface-variant`), optional
 * content (a field, wheels, a list), then [ChompassDialogActions]. Unstyled
 * text inside reads `body`. The four variants of the design:
 * - confirmation: [ChompassConfirmDialog] (`destructive` opens on the
 *   [ChompassDialogBubble] and fills the action in `error`); a hand-built
 *   destructive dialog starts its content with [ChompassDialogBubble] too;
 * - input: title + [ChompassTextField] + actions with `primaryEnabled` = valid;
 * - wheels: title + wheel pickers (unit on the right) + actions;
 * - information: [ChompassInfoDialog] (a single OK).
 */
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
        // Enter-only scale+fade on first composition (Dialog: 0.95 → 1,
        // `duration-base`, `easing-exit`). Exit keeps the platform window
        // fade — window exits cannot be intercepted composable-side.
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        AnimatedVisibility(
            visible = shown,
            enter = scaleIn(
                tween(AppMotion.TweenDefaultMs, easing = AppMotion.EasingDecelerate),
                initialScale = 0.95f,
            ) + fadeIn(tween(AppMotion.TweenDefaultMs, easing = AppMotion.EasingDecelerate)),
        ) {
        val colors = AvenTheme.colors
        Surface(
            modifier = Modifier
                .padding(horizontal = AvenSpace.s24)
                .widthIn(min = ChompassDialogMinWidth, max = ChompassDialogMaxWidth)
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = glassDialogColor(colors.surfaceContainerHigh),
            contentColor = colors.onSurface,
            border = BorderStroke(AvenSize.hairline, colors.outlineVariant),
        ) {
            CompositionLocalProvider(LocalTextStyle provides AvenType.body) {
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
}

/** Title of a dialog (and of a sheet without a toolbar): `title-sheet`, two lines then an ellipsis (R15). */
@Composable
fun ChompassDialogTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    Text(
        text,
        modifier = modifier,
        style = AvenType.titleSheet,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Leading bubble of a dialog (mockup `confirmDlg`): a 40 circle with a 22
 * icon, `error-container` / `on-error-container` with `delete` by default
 * (destructive confirmation). Put it first in the [ChompassDialog] content;
 * the column gap puts the title 16 below it.
 */
@Composable
fun ChompassDialogBubble(
    modifier: Modifier = Modifier,
    icon: ImageVector = AvenIcons.Outlined.Delete,
    destructive: Boolean = true,
) {
    val colors = AvenTheme.colors
    AvenBubble(
        icon = icon,
        modifier = modifier,
        size = DialogBubbleSize,
        iconSize = DialogBubbleIconSize,
        containerColor = if (destructive) colors.errorContainer else colors.primaryContainer,
        contentColor = if (destructive) colors.onErrorContainer else colors.onPrimaryContainer,
    )
}

/** [ChompassDialogBubble]: 40 circle, 22 icon. */
private val DialogBubbleSize = 40.dp
private val DialogBubbleIconSize = 22.dp

/** Supporting text of a dialog: `body` in `on-surface-variant`. */
@Composable
fun ChompassDialogMessage(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = AvenType.body,
        color = AvenTheme.colors.onSurfaceVariant,
    )
}

/**
 * Confirmation variant of [ChompassDialog]: title, optional message, "Cancel"
 * as a text button and the action as a pill. [destructive] (mockup
 * `confirmDlg`) opens on the [ChompassDialogBubble] (16 above the title),
 * fills the action in `error` and gives Cancel the initial keyboard focus.
 * The Cancel button calls [onCancel] (defaults to [onDismissRequest]).
 */
@Composable
fun ChompassConfirmDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    message: String? = null,
    dismissText: String = stringResource(R.string.action_cancel),
    onCancel: () -> Unit = onDismissRequest,
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
) {
    ChompassDialog(onDismissRequest = onDismissRequest) {
        // Design v3 (mockup « Supprimer ? »): a destructive confirm opens on
        // a 40 dp `error-container` bubble with the bin; the column gap (16)
        // separates it from the title.
        if (destructive) ChompassDialogBubble()
        ChompassDialogTitle(title)
        if (message != null) ChompassDialogMessage(message)
        ChompassDialogActions(
            primaryText = confirmText,
            onPrimary = onConfirm,
            dismissText = dismissText,
            onDismiss = onCancel,
            destructive = destructive,
            primaryEnabled = confirmEnabled,
        )
    }
}

/** Information variant of [ChompassDialog]: title, message and a single OK. */
@Composable
fun ChompassInfoDialog(
    title: String,
    message: String,
    onDismissRequest: () -> Unit,
    confirmText: String = stringResource(R.string.action_ok),
) {
    ChompassDialog(onDismissRequest = onDismissRequest) {
        ChompassDialogTitle(title)
        ChompassDialogMessage(message)
        ChompassDialogActions(primaryText = confirmText, onPrimary = onDismissRequest)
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

/**
 * Action row of [ChompassDialog]: right-aligned, 8 apart. The dismiss action
 * is a text button in `primary`, the main action a pill (`primary`, or a
 * filled `error` pill when [destructive]). Long labels wrap to two lines; when
 * the pair does not fit on one line the main action moves to its own line
 * (Codeberg #164). A destructive pair gives the dismiss action the initial
 * focus when the dialog is driven from a keyboard ([focusDismiss]).
 */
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
    /** Action in progress: spinner in the main button, the other action disabled. */
    primaryLoading: Boolean = false,
    /** Initial keyboard focus on the dismiss action (mockup: Cancel is `data-autofocus`). */
    focusDismiss: Boolean = destructive,
) {
    val dismissFocus = remember { FocusRequester() }
    val inputModes = LocalInputModeManager.current
    val wantsDismissFocus = focusDismiss && dismissText != null && onDismiss != null
    LaunchedEffect(wantsDismissFocus) {
        // Keyboard only: a touch user gets no stray focus ring.
        if (wantsDismissFocus && inputModes.inputMode == InputMode.Keyboard) {
            runCatching { dismissFocus.requestFocus() }
        }
    }
    // Typed wheel/numpad drafts must flush before the host's onPrimary reads
    // state — same sink as SheetStickyPrimaryBar / SheetReviewToolbar.
    val commitPrimary = {
        MagnitudeDrafts.commitAll()
        onPrimary()
    }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (dismissText != null && onDismiss != null) {
            AvenButton(
                onClick = onDismiss,
                modifier = Modifier.focusRequester(dismissFocus),
                variant = AvenButtonVariant.Text,
                enabled = !primaryLoading,
            ) {
                DialogActionLabel(dismissText)
            }
        }
        AvenButton(
            onClick = commitPrimary,
            variant = if (destructive) AvenButtonVariant.Danger else AvenButtonVariant.Primary,
            enabled = primaryEnabled,
            loading = primaryLoading,
        ) {
            DialogActionLabel(primaryText)
        }
    }
}

@Composable
private fun DialogActionLabel(text: String) {
    Text(
        text,
        style = AvenType.label,
        maxLines = 2,
        softWrap = true,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
    )
}
