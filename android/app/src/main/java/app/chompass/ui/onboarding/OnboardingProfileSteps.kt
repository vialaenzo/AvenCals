package app.chompass.ui.onboarding

import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.Gender
import app.chompass.ui.components.ChompassMark
import app.chompass.ui.components.DateWheelPicker
import app.chompass.ui.components.DecimalWheelPicker
import app.chompass.ui.components.UnitToggle
import androidx.compose.ui.draw.clip
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.components.AvenBubble
import androidx.compose.ui.text.style.TextAlign
import java.time.LocalDate
import app.chompass.ui.components.AvenSwitch

@Composable
internal fun WelcomeStep() {
    // Mockup « Bienvenue »: content from the top (56 above the logo disc), the
    // title alone, the tagline, then the three benefits. This is the only
    // surface that plays the mark's full intro (ring draw → needle turns →
    // chomp → sway). Scrolls on short screens instead of squeezing.
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(56.dp))
        // Design R19: fixed 128 environment, a `primary-container` disc behind
        // the 88 mark (the intro already freezes under reduced motion).
        Box(
            Modifier
                .size(128.dp)
                .clip(CircleShape)
                .background(AvenTheme.colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            ChompassMark(
                modifier = Modifier.size(88.dp),
                playIntro = true,
                contentDescription = stringResource(R.string.onboarding_logo_description),
            )
        }
        Spacer(Modifier.height(AvenSpace.s24))
        Text(
            stringResource(R.string.onboarding_welcome_title),
            style = AvenType.titleScreen,
            color = AvenTheme.colors.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.onboarding_welcome_subtitle),
            style = AvenType.bodyLg,
            color = AvenTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = AvenSpace.s16, end = AvenSpace.s16, top = AvenSpace.s8, bottom = 28.dp),
        )
        // Quick feature tour — everything is free and already unlocked (iOS parity).
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AvenSpace.s12)) {
            WelcomeFeatureRow(AvenIcons.Outlined.PhotoCamera, stringResource(R.string.onboarding_feature_snap))
            WelcomeFeatureRow(AvenIcons.Outlined.MonitorHeart, stringResource(R.string.onboarding_feature_library))
            WelcomeFeatureRow(AvenIcons.Outlined.Widgets, stringResource(R.string.onboarding_feature_widgets))
        }
        Spacer(Modifier.height(AvenSpace.s16))
    }
}

@Composable
private fun WelcomeFeatureRow(icon: ImageVector, text: String) {
    // Design v3 (mockup « Bienvenue »): a 40 `.a-bub` (`primary-container`,
    // icon 20), 14 to the `body-lg` text.
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvenBubble(icon = icon, size = 40.dp, iconSize = AvenSize.iconSm)
        Spacer(Modifier.width(14.dp))
        Text(
            text,
            style = AvenType.bodyLg,
            color = AvenTheme.colors.onSurface,
        )
    }
}

@Composable
internal fun GenderStep(selected: Gender, onSelect: (Gender) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        StepHeader(
            stringResource(R.string.onboarding_gender_title),
            subtitle = stringResource(R.string.onboarding_gender_subtitle)
        )
        for (g in Gender.values()) {
            SelectionCard(
                icon = when (g) {
                    Gender.MALE -> AvenIcons.Outlined.Man
                    Gender.FEMALE -> AvenIcons.Outlined.Woman
                    Gender.OTHER -> AvenIcons.Outlined.Accessibility
                },
                title = stringResource(g.displayNameRes),
                selected = g == selected
            ) { onSelect(g) }
            Spacer(Modifier.height(SelectionCardGap))
        }
    }
}

@Composable
internal fun BirthdayStep(current: LocalDate, onChange: (LocalDate) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        StepHeader(
            stringResource(R.string.onboarding_birthday_title),
            subtitle = stringResource(R.string.onboarding_birthday_subtitle)
        )
        Spacer(Modifier.weight(1f))
        DateWheelPicker(selected = current, onSelect = onChange)
        Spacer(Modifier.weight(1f))
    }
}

@Composable
internal fun HeightWeightStep(
    cm: Int,
    kg: Double,
    heightMetric: Boolean,
    weightMetric: Boolean,
    onHeightChange: (Int) -> Unit,
    onWeightChange: (Double) -> Unit,
    onToggle: (Boolean) -> Unit
) {
    // iOS combines height + weight onto a single onboarding step. The
    // Imperial layout shows three columns (Feet | Inches | Weight) and the
    // Metric layout shows two (Height | Weight). Match that. The height and
    // weight wheels each follow their own unit pref (mixed configs are valid);
    // the single toggle shows Metric only when both are metric, and writes both.
    Column(Modifier.fillMaxSize()) {
        StepHeader(
            stringResource(R.string.onboarding_height_weight_title),
            subtitle = stringResource(R.string.onboarding_height_weight_subtitle)
        )
        UnitToggle(
            leftLabel = stringResource(R.string.onboarding_imperial),
            rightLabel = stringResource(R.string.onboarding_metric),
            // metric=false → Imperial selected (left segment).
            isLeft = !(heightMetric && weightMetric),
            onSelect = { isLeftSel -> onToggle(!isLeftSel) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.weight(1f))
        if (heightMetric) {
            HeightWeightMetricWheels(
                cm = cm,
                kg = kg,
                weightMetric = weightMetric,
                onHeightChange = onHeightChange,
                onWeightChange = onWeightChange
            )
        } else {
            HeightWeightImperialWheels(
                cm = cm,
                kg = kg,
                weightMetric = weightMetric,
                onHeightChange = onHeightChange,
                onWeightChange = onWeightChange
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
internal fun BodyFatStep(
    bodyFat: Double?,
    goalBodyFat: Double?,
    onChange: (Double?) -> Unit,
    onGoalChange: (Double?) -> Unit
) {
    // Mirrors iOS: Yes/No SelectionCards. "No" reveals a small explanatory
    // ƒ(x) message; "Yes" reveals a body-fat % wheel picker + an optional Goal toggle.
    val knows = bodyFat != null
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        StepHeader(
            stringResource(R.string.onboarding_body_fat_title),
            subtitle = stringResource(R.string.onboarding_body_fat_subtitle)
        )
        SelectionCard(
            icon = AvenIcons.Outlined.CheckCircle,
            title = stringResource(R.string.onboarding_yes),
            selected = knows,
            onClick = { if (!knows) onChange(0.20) }
        )
        Spacer(Modifier.height(SelectionCardGap))
        SelectionCard(
            icon = AvenIcons.Outlined.Cancel,
            title = stringResource(R.string.onboarding_no),
            selected = !knows,
            onClick = { if (knows) onChange(null) }
        )
        Spacer(Modifier.height(20.dp))
        if (knows) {
            DecimalWheelPicker(
                value = (bodyFat ?: 0.20) * 100,
                onValueChange = { onChange(it / 100.0) },
                min = 3.0,
                max = 60.0,
                step = 0.1,
                unit = stringResource(R.string.unit_percent)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.onboarding_body_fat_ranges),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            // Optional goal sub-section. Off by default — the toggle defaults
            // the goal value to the current body-fat % so the wheel has a sane
            // starting point. Goal body fat is display-only (Progress chart
            // overlay) and does NOT participate in BMR/TDEE/macro math.
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.onboarding_goal_optional),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                AvenSwitch(
                    checked = goalBodyFat != null,
                    onCheckedChange = { isOn ->
                        onGoalChange(if (isOn) bodyFat else null)
                    },
                )
            }
            if (goalBodyFat != null) {
                Spacer(Modifier.height(8.dp))
                DecimalWheelPicker(
                    value = goalBodyFat * 100,
                    onValueChange = { onGoalChange(it / 100.0) },
                    min = 3.0,
                    max = 60.0,
                    step = 0.1,
                    unit = stringResource(R.string.unit_percent)
                )
            } else {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.onboarding_goal_set_later),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "ƒ(x)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.onboarding_body_fat_no_worries),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
