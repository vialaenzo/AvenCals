package app.chompass.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.theme.AvenCardShape
import app.chompass.ui.theme.AvenFieldShape
import app.chompass.ui.theme.AvenMiniShape
import app.chompass.ui.theme.AvenOpacity
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType

/*
 * Lists, rows, bubbles, labelled fields and badges of the design v3 mockup
 * (`.a-list`, `.a-srow`, `.a-bub`, `.a-field`, `.a-badge`, `.a-mini`).
 * docs/design-system/README.md, « Design v3, composants partagés ».
 */

/** Minimum height of an [AvenListRow] (`.a-srow`, 56). */
private val ListRowMinHeight = 56.dp

/** Icon inside the default 28 bubble (`.a-bub .ic`, 18). */
private val BubbleIconSize = 18.dp

/** Wash of a semantic tint behind a tinted bubble (tracker rows: 18 %). */
private const val BubbleTintAlpha = 0.18f

/** Gap between the label and the input of an [AvenField] (`.a-field`, 6). */
private val FieldLabelGap = 6.dp

/** Height of an [AvenField] input (48) and of a multi-line one (96). */
private val FieldHeight = AvenSize.touch
private val FieldHeightMulti = 96.dp

/** Side padding inside an [AvenField] input (`.a-input`, 14). */
private val FieldPaddingHorizontal = 14.dp

/** Border of an [AvenField]: 1 at rest, 2 when focused or in error. */
private val FieldBorder = 1.dp
private val FieldBorderActive = 2.dp

/** Heights of [AvenBadge] (24) and [AvenMiniBadge] (20). */
private val BadgeHeight = 24.dp
private val MiniBadgeHeight = 20.dp

/** Side padding of an [AvenMiniBadge] (`.a-mini`, 6). */
private val MiniBadgePadding = 6.dp

/**
 * List card (`.a-list`): ONE `surface-container` card (`radius-xl`, 0.5
 * `outline-variant` filet, no shadow) whose rows stay transparent and are
 * split by `outline-variant` hairlines. Put [AvenListRow]s (or any full-width
 * rows) in [content]; hairlines are drawn between non-empty children, so a
 * conditional row that emits nothing leaves no double line.
 *
 * @param low `surface-container-low` ground (`.a-list.low`), for a list on a
 *   `surface-container` card.
 */
@Composable
internal fun AvenListCard(
    modifier: Modifier = Modifier,
    low: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = AvenTheme.colors
    val dividerColor = colors.outlineVariant
    // Row tops (px) of every row after the first, written by the layout and
    // read by the draw pass below.
    val dividers = remember { mutableStateOf(IntArray(0)) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AvenCardShape,
        color = if (low) colors.surfaceContainerLow else colors.surfaceContainer,
        contentColor = colors.onSurface,
        border = BorderStroke(AvenSize.hairline, colors.outlineVariant),
    ) {
        Layout(
            content = content,
            modifier = Modifier.drawWithContent {
                drawContent()
                val stroke = AvenSize.hairline.toPx()
                dividers.value.forEach { y ->
                    drawRect(dividerColor, topLeft = Offset(0f, y.toFloat()), size = Size(size.width, stroke))
                }
            },
        ) { measurables, constraints ->
            val rowConstraints = constraints.copy(
                minWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else 0,
                minHeight = 0,
            )
            val placeables = measurables.map { it.measure(rowConstraints) }
            val width = if (constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                placeables.maxOfOrNull { it.width } ?: constraints.minWidth
            }
            val height = placeables.sumOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
            val tops = mutableListOf<Int>()
            var y = 0
            var seenRow = false
            placeables.forEach { placeable ->
                if (placeable.height > 0) {
                    if (seenRow) tops += y
                    seenRow = true
                }
                y += placeable.height
            }
            val next = tops.toIntArray()
            if (!next.contentEquals(dividers.value)) dividers.value = next
            layout(width, height) {
                var top = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(0, top)
                    top += placeable.height
                }
            }
        }
    }
}

/**
 * Row of a list card (`.a-srow`), free-form: 56 high at least, 12 / 16
 * padding, 12 between ALL children, vertically centred. Transparent: it sits
 * on the [AvenListCard] ground. [onClick] makes it a button (ripple, 48+
 * target); pass `Modifier.toggleable(…)` in [modifier] for a switch row.
 */
@Composable
internal fun AvenListRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    enabled: Boolean = true,
    role: Role = Role.Button,
    content: @Composable RowScope.() -> Unit,
) {
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = LocalIndication.current,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Row(
        modifier
            .fillMaxWidth()
            .then(clickModifier)
            .heightIn(min = ListRowMinHeight)
            .padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s12)
            .alpha(if (enabled) 1f else AvenOpacity.disabledContent),
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Row of a list card (`.a-srow`, prototype `srow`): optional leading bubble
 * ([leadingIcon], see [AvenBubble]) or custom [leading] slot, a title in
 * `body` and an optional [subtitle] in `caption` `on-surface-variant` (2
 * apart), then the [trailing] slot (chevron [AvenListChevron], switch,
 * value…).
 */
@Composable
internal fun AvenListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    enabled: Boolean = true,
    role: Role = Role.Button,
    titleColor: Color = Color.Unspecified,
    titleMaxLines: Int = 2,
    subtitleMaxLines: Int = 2,
) {
    AvenListRow(
        modifier = modifier,
        onClick = onClick,
        onClickLabel = onClickLabel,
        enabled = enabled,
        role = role,
    ) {
        when {
            leading != null -> leading()
            leadingIcon != null -> AvenBubble(leadingIcon)
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
        ) {
            Text(
                title,
                style = AvenType.body,
                color = titleColor.takeOrElse { AvenTheme.colors.onSurface },
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = AvenType.caption,
                    color = AvenTheme.colors.onSurfaceVariant,
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke(this)
    }
}

/** Trailing chevron of a navigation row: `chevron_right` 20 in `on-surface-variant`. */
@Composable
internal fun AvenListChevron(modifier: Modifier = Modifier) {
    Icon(
        AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = AvenTheme.colors.onSurfaceVariant,
        modifier = modifier.size(AvenSize.iconSm),
    )
}

/**
 * Icon bubble (`.a-bub`): a circle, 28 with an 18 icon by default, in
 * `primary-container` / `on-primary-container`. [tint] gives a semantic hue
 * (tracker colour) on an 18 % wash of itself; [containerColor] /
 * [contentColor] override both (the destructive dialog bubble is
 * `error-container` / `on-error-container`, 40 with a 22 icon).
 */
@Composable
internal fun AvenBubble(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = AvenSize.iconBubble,
    iconSize: Dp = BubbleIconSize,
    tint: Color? = null,
    containerColor: Color? = null,
    contentColor: Color? = null,
) {
    val colors = AvenTheme.colors
    val container = containerColor ?: tint?.copy(alpha = BubbleTintAlpha) ?: colors.primaryContainer
    val content = contentColor ?: tint ?: colors.onPrimaryContainer
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(iconSize))
    }
}

/**
 * Labelled text field (`.a-field` + `.a-input`): the [label] in `caption`
 * `on-surface-variant` ABOVE the input, 6 apart; the input is 48 high,
 * `radius-md`, `surface-container-high`, 1 `outline` border, 2 `primary` when
 * focused (2 `error` with [isError]), text in `body-lg`. Single line by
 * default; [singleLine] = false gives a 96 high, top-aligned area. [suffix]
 * sits at the end in `on-surface-variant` (« g », « kcal »).
 * [supportingText] is the help line under the field (the error message when
 * [isError]). [fieldModifier] reaches the editable text itself (focus
 * requester, test tag).
 */
@Composable
internal fun AvenField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    placeholder: String? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val colors = AvenTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderWidth = if (focused || isError) FieldBorderActive else FieldBorder
    val borderColor = when {
        isError -> colors.error
        focused -> colors.primary
        else -> colors.outline
    }
    Column(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else AvenOpacity.disabledContent),
        verticalArrangement = Arrangement.spacedBy(FieldLabelGap),
    ) {
        // The label is announced by the field itself (contentDescription below).
        Text(
            label,
            style = AvenType.caption,
            color = colors.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {},
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
            enabled = enabled,
            readOnly = readOnly,
            singleLine = singleLine,
            minLines = 1,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            textStyle = AvenType.bodyLg.copy(color = colors.onSurface),
            cursorBrush = SolidColor(if (isError) colors.error else colors.primary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            interactionSource = interaction,
            decorationBox = { innerTextField ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (singleLine) FieldHeight else FieldHeightMulti)
                        .clip(AvenFieldShape)
                        .background(colors.surfaceContainerHigh)
                        .border(borderWidth, borderColor, AvenFieldShape)
                        .padding(
                            horizontal = FieldPaddingHorizontal,
                            vertical = if (singleLine) 0.dp else AvenSpace.s12,
                        ),
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                style = AvenType.bodyLg,
                                color = colors.onSurfaceVariant,
                                maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                    if (suffix != null) {
                        Text(suffix, style = AvenType.bodyLg, color = colors.onSurfaceVariant, maxLines = 1)
                    }
                }
            },
        )
        if (supportingText != null) {
            Text(
                supportingText,
                style = AvenType.caption,
                color = if (isError) colors.error else colors.onSurfaceVariant,
            )
        }
    }
}

/** Tone of an [AvenBadge] (`.a-badge`, `.ok`, `.warn`, `.err`). */
internal enum class AvenBadgeTone { Neutral, Ok, Warn, Error }

/** Default icon of a badge tone: `verified`, `warning`, `error`, none for neutral. */
internal fun AvenBadgeTone.defaultIcon(): ImageVector? = when (this) {
    AvenBadgeTone.Neutral -> null
    AvenBadgeTone.Ok -> AvenIcons.Filled.Verified
    AvenBadgeTone.Warn -> AvenIcons.Outlined.Warning
    AvenBadgeTone.Error -> AvenIcons.Filled.Error
}

/**
 * Badge (`.a-badge`): 24 high, `radius-sm` (8), 8 side padding, `label-sm`,
 * an optional 16 icon 4 before the text. Tones: [AvenBadgeTone.Neutral]
 * `surface-container-high` / `on-surface-variant`; [AvenBadgeTone.Ok]
 * `success-container` / `success` with `verified` (« Open Food Facts »,
 * « Ancré · USDA »); [AvenBadgeTone.Warn] `surface-container-high` /
 * `warning`; [AvenBadgeTone.Error] `error-container` / `on-error-container`.
 * Pass `icon = null` to drop the tone's icon.
 */
@Composable
internal fun AvenBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: AvenBadgeTone = AvenBadgeTone.Neutral,
    icon: ImageVector? = tone.defaultIcon(),
) {
    val colors = AvenTheme.colors
    val (container, content) = when (tone) {
        AvenBadgeTone.Neutral -> colors.surfaceContainerHigh to colors.onSurfaceVariant
        AvenBadgeTone.Ok -> colors.successContainer to colors.success
        AvenBadgeTone.Warn -> colors.surfaceContainerHigh to colors.warning
        AvenBadgeTone.Error -> colors.errorContainer to colors.onErrorContainer
    }
    Row(
        modifier
            .height(BadgeHeight)
            .clip(AvenMiniShape)
            .background(container)
            .padding(horizontal = AvenSpace.s8),
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(AvenSize.iconXs))
            }
            Text(text, style = AvenType.labelSm, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Mini pill badge (`.a-mini`): 20 high, `radius-sm` (8), 6 side padding,
 * `secondary-container` / `on-secondary-container`, `label-sm` (« PRÉVU »,
 * « Automatique » next to a row title). Upper-case the string at the call
 * site where the mockup shows capitals.
 */
@Composable
internal fun AvenMiniBadge(text: String, modifier: Modifier = Modifier) {
    val colors = AvenTheme.colors
    Box(
        modifier
            .height(MiniBadgeHeight)
            .clip(AvenMiniShape)
            .background(colors.secondaryContainer)
            .padding(horizontal = MiniBadgePadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = AvenType.labelSm,
            color = colors.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
