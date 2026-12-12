package app.chompass.ui.onboarding

import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.ui.components.ChompassSurface
import app.chompass.ui.components.NumericWheelPicker
import app.chompass.ui.components.SplitDecimalWheelPicker
import androidx.compose.material3.Icon
import app.chompass.models.UnitFormat
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.components.AvenSwitch
import app.chompass.ui.components.AvenBubble
import app.chompass.ui.components.AvenButton
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.CapsuleShape

/**
 * Step title (mockup « Objectif »): `title-screen`, then the subtitle in `body`
 * `on-surface-variant` 6 below, and 20 before the step's content.
 */
@Composable
internal fun StepHeader(title: String, subtitle: String? = null) {
    Column {
        Text(
            title,
            style = AvenType.titleScreen,
            color = AvenTheme.colors.onSurface,
        )
        subtitle?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                it,
                style = AvenType.body,
                color = AvenTheme.colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(AvenSpace.s20))
    }
}

/** Gap between the cards of a choice list (mockup `.col` gap 10). */
internal val SelectionCardGap = 10.dp

/** Leading bubble of a [SelectionCard] (`.a-selcard .lead`). */
private val SelectionLeadSize = 40.dp

/**
 * Design v3 `SelectionCard` (prototype `.a-selcard`): `surface-container` card
 * at `radius-lg`, 1 `outline-variant` at rest, 56 high at least, 14 / 16
 * padding, 12 between the parts. A 40 `surface-container-high` bubble with
 * the 20 icon leads; title `body-lg` 600, then the optional badge and the
 * `caption` subtitle in `on-surface-variant`. Selected = 2 `primary` border,
 * `primary-container` at 55 % over the card and a filled `primary` check of 24
 * (an empty 24 slot at rest, so the text never shifts).
 */
@Composable
internal fun SelectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    badge: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvenTheme.colors
    val shape = RoundedCornerShape(AvenRadius.lg)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(colors.surfaceContainer)
            .then(selectionFill(selected))
            .border(selectionBorder(selected), shape)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(horizontal = AvenSpace.s16, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
    ) {
        AvenBubble(
            icon = icon,
            size = SelectionLeadSize,
            iconSize = AvenSize.iconSm,
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AvenSpace.s2)) {
            Text(
                title,
                style = AvenType.bodyLg,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            badge?.let {
                Text(
                    it,
                    style = AvenType.labelSm,
                    color = colors.primary
                )
            }
            subtitle?.let {
                Text(
                    it,
                    style = AvenType.caption,
                    color = colors.onSurfaceVariant
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = AvenIcons.Filled.CheckCircle,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(AvenSize.icon)
            )
        } else {
            Spacer(Modifier.size(AvenSize.icon))
        }
    }
}

/** Selected wash of a selectable card: `primary-container` at 55 % over the card. */
@Composable
private fun selectionFill(selected: Boolean): Modifier =
    if (selected) Modifier.background(AvenTheme.colors.primaryContainer.copy(alpha = 0.55f)) else Modifier

/** 2 `primary` when selected, else the 1 `outline-variant` hairline. */
@Composable
private fun selectionBorder(selected: Boolean): BorderStroke =
    if (selected) {
        BorderStroke(2.dp, AvenTheme.colors.primary)
    } else {
        BorderStroke(1.dp, AvenTheme.colors.outlineVariant)
    }

/** Height of the onboarding call to action (prototype: 52). */
private val OnboardingCtaHeight = 52.dp

/** Elevation of the primary CTA's `shadow-glow` halo (0 6 18, tinted `primary`). */
private val OnboardingCtaGlow = 6.dp

/**
 * Bottom bar of an onboarding step (prototype `cta()`): 16 from the sides and
 * max(24, navigation bar) from the bottom; the primary button and its optional
 * text action are stacked 4 apart.
 */
@Composable
internal fun OnboardingFooter(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .only(WindowInsetsSides.Bottom)
                    .union(WindowInsets(bottom = AvenSpace.s24))
            )
            .padding(horizontal = AvenSpace.s16),
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
        content = content,
    )
}

/**
 * Primary call to action of the onboarding (`.a-btn--primary.a-btn--block`,
 * 52 high): the shared primary pill with its `primary` glow, dropped when
 * disabled like the mockup's disabled button.
 */
@Composable
internal fun OnboardingPrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val glow = AvenTheme.colors.primary
    AvenButton(
        text = text,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(OnboardingCtaHeight)
            .then(
                if (enabled) {
                    Modifier.shadow(OnboardingCtaGlow, CapsuleShape, clip = false, ambientColor = glow, spotColor = glow)
                } else {
                    Modifier
                }
            ),
        enabled = enabled,
    )
}

/** Height reserved by [OnboardingFooter] around a lone primary button. */
internal val OnboardingCtaSlot = OnboardingCtaHeight

/** Width of the start stripe of a warning [OnboardingBanner]. */
private val BannerStripeWidth = 3.dp

/**
 * Banner of the onboarding (prototype `.a-banner.neutral`): `radius-lg`,
 * `surface-container-high` with the `outline-variant` hairline, 48 high at
 * least, 20 icon in `on-surface`, 12 to the text. [warning] adds the 3
 * `warning` start stripe and tints the icon (Banner « Avertissement »), for
 * a real caution rather than a notice. Text is the caller's (`caption`
 * paragraphs, a `label` title), so long notices are never cut.
 */
@Composable
internal fun OnboardingBanner(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    warning: Boolean = false,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AvenTheme.colors
    val shape = RoundedCornerShape(AvenRadius.lg)
    val stripe = colors.warning
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = AvenSize.touch)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(AvenSize.hairline, colors.outlineVariant, shape)
            .then(
                if (warning) {
                    Modifier.drawBehind { drawRect(stripe, size = Size(BannerStripeWidth.toPx(), size.height)) }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = AvenSpace.s16, vertical = AvenSpace.s12),
        verticalAlignment = verticalAlignment,
        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (warning) colors.warning else colors.onSurface,
            modifier = Modifier.size(AvenSize.iconSm),
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
            content = content,
        )
    }
}

/** Paragraph of an [OnboardingBanner]: `caption` in `on-surface`. */
@Composable
internal fun BannerText(text: String, emphasized: Boolean = false) {
    Text(
        text,
        style = if (emphasized) AvenType.label else AvenType.caption,
        color = AvenTheme.colors.onSurface,
    )
}

@Composable
internal fun ChoiceRow(label: String, subtitle: String? = null, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(AvenTheme.colors.surfaceContainer)
            .then(selectionFill(selected))
            .border(selectionBorder(selected), MaterialTheme.shapes.large)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .padding(3.dp)
            ) {
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.95f))
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    )
                }
            }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                subtitle?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun ToggleCard(label: String, subtitle: String, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    ChompassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!enabled) },
        cornerRadius = AvenRadius.xl,
        padding = 0.dp
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AvenSwitch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
internal fun WheeledColumn(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@Composable
internal fun OnboardingWeightWheel(kg: Double, weightMetric: Boolean, onWeightChange: (Double) -> Unit) {
    if (weightMetric) {
        SplitDecimalWheelPicker(
            value = kg.coerceIn(30.0, 250.0),
            onValueChange = onWeightChange,
            min = 30,
            max = 250,
            unit = stringResource(R.string.unit_kg)
        )
    } else {
        val lbs = (UnitFormat.kgToLbs(kg)).coerceIn(60.0, 500.0)
        SplitDecimalWheelPicker(
            value = lbs,
            onValueChange = { newLbs -> onWeightChange(UnitFormat.lbsToKg(newLbs)) },
            min = 60,
            max = 500,
            unit = stringResource(R.string.unit_lbs)
        )
    }
}

@Composable
internal fun HeightWeightMetricWheels(
    cm: Int,
    kg: Double,
    weightMetric: Boolean,
    onHeightChange: (Int) -> Unit,
    onWeightChange: (Double) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        WheeledColumn(label = stringResource(R.string.onboarding_height), modifier = Modifier.weight(0.9f)) {
            NumericWheelPicker(value = cm, onValueChange = onHeightChange, min = 100, max = 250, unit = stringResource(R.string.unit_cm))
        }
        // Weight column gets extra width — it has int + "." + tenths + unit (4 cells)
        // vs the height column's int + unit (2 cells), so 1f / 1f cramped the digits.
        WheeledColumn(label = stringResource(R.string.onboarding_weight), modifier = Modifier.weight(1.4f)) {
            OnboardingWeightWheel(kg = kg, weightMetric = weightMetric, onWeightChange = onWeightChange)
        }
    }
}

@Composable
internal fun HeightWeightImperialWheels(
    cm: Int,
    kg: Double,
    weightMetric: Boolean,
    onHeightChange: (Int) -> Unit,
    onWeightChange: (Double) -> Unit
) {
    // Round to nearest inch both ways, or 5'7" (170 cm) snaps back to 5'6".
    val totalInches = UnitFormat.cmToInchesRounded(cm).coerceIn(36, 96)
    val feet = (totalInches / 12).coerceIn(3, 8)
    val inches = (totalInches % 12).coerceIn(0, 11)

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        WheeledColumn(label = stringResource(R.string.onboarding_feet), modifier = Modifier.weight(0.7f)) {
            NumericWheelPicker(
                value = feet,
                onValueChange = { newFt ->
                    val newCm = UnitFormat.inchesToCmRounded(newFt * 12 + inches)
                    onHeightChange(newCm)
                },
                min = 3,
                max = 8,
                unit = stringResource(R.string.unit_ft)
            )
        }
        WheeledColumn(label = stringResource(R.string.onboarding_inches), modifier = Modifier.weight(0.7f)) {
            NumericWheelPicker(
                value = inches,
                onValueChange = { newIn ->
                    val newCm = UnitFormat.inchesToCmRounded(feet * 12 + newIn)
                    onHeightChange(newCm)
                },
                min = 0,
                max = 11,
                unit = stringResource(R.string.unit_in)
            )
        }
        // Weight column needs ~50% of the row — three-digit lbs (e.g. 152) plus
        // "." + tenths + "lbs" can't fit when all three columns share width 1:1:1.
        WheeledColumn(label = stringResource(R.string.onboarding_weight), modifier = Modifier.weight(1.6f)) {
            OnboardingWeightWheel(kg = kg, weightMetric = weightMetric, onWeightChange = onWeightChange)
        }
    }
}
