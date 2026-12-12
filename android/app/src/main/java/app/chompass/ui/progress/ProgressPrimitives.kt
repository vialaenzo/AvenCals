package app.chompass.ui.progress

import app.chompass.ui.theme.tabular
import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chompass.BuildConfig
import app.chompass.R
import app.chompass.ui.components.AnimatedNumberText
import app.chompass.ui.components.LocalBackdropHaze
import app.chompass.ui.components.hazeGlassFill
import app.chompass.ui.components.pressScale
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.components.ChompassSegmentedTabs
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import app.chompass.ui.theme.AvenCardShape

/**
 * uiautomator reports every Compose FilterChip as selected="false". Debug
 * builds append the real state to the description so device passes can assert
 * it from a dump; release keeps the normal announced label.
 */
internal fun Modifier.debugChipState(label: String, selected: Boolean): Modifier =
    if (BuildConfig.DEBUG) semantics { contentDescription = "$label, selected=$selected" }
    else this

/**
 * Chip semantics for labels that are symbols or abbreviations: the announced
 * name stays the full series name, while debug builds append the selected
 * state for uiautomator (Compose FilterChip always dumps selected="false").
 */
internal fun Modifier.chipAccessibility(label: String, selected: Boolean): Modifier =
    if (BuildConfig.DEBUG) semantics { contentDescription = "$label, selected=$selected" }
    else semantics { contentDescription = label }

/** Compact `+` beside a measurement card title: opens that site's value wheel. */
@Composable
internal fun MeasurementAddButton(siteLabel: String, onClick: () -> Unit) {
    val description = stringResource(R.string.progress_log_measurement_format, siteLabel)
    val addInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .pressScale(addInteraction)
            .clickable(interactionSource = addInteraction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AvenIcons.Filled.AddCircle,
            contentDescription = null,
            tint = AvenTheme.colors.primary,
            modifier = Modifier.size(17.dp),
        )
    }
}

/**
 * Period row (design system v2, step 8): the shared segmented tabs, each
 * segment as wide as its label (R24); selection in `primary-container`.
 */
@Composable
internal fun TimeRangePicker(selected: TimeRange, onSelect: (TimeRange) -> Unit) {
    ChompassSegmentedTabs(
        options = TimeRange.entries,
        selected = selected,
        onSelect = onSelect,
        label = { range -> stringResource(range.labelRes) },
    )
}

@Composable
internal fun CardSection(content: @Composable () -> Unit) {
    // Frosted over the ambient wax field; glass off (or no blur source)
    // composites surfaceContainerLow over surfaceContainerLow — exactly the
    // fill the old ChompassSurface card rendered.
    Box(
        Modifier
            .fillMaxWidth()
            .hazeGlassFill(
                AvenTheme.colors.surfaceContainerLow,
                AvenCardShape,
                LocalBackdropHaze.current,
            ),
    ) {
        Box(Modifier.fillMaxWidth().padding(16.dp)) { content() }
    }
}

@Composable
internal fun StatBadgeRow(
    items: List<Pair<String, String>>,
    /** Change shown under the first tile's value: text and whether it is good news. */
    firstDelta: Pair<String, Boolean>? = null,
    /** Direction of [firstDelta]: true = down. */
    firstDeltaDown: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { i, (label, value) ->
            StatBadge(
                label = label,
                value = value,
                modifier = Modifier.weight(1f),
                delta = if (i == 0) firstDelta else null,
                deltaDown = firstDeltaDown,
            )
        }
    }
}

/**
 * StatBadge (design v3, mockup « Corps »): a `surface-container-high` tile,
 * radius-md, caption label on top in `on-surface-variant`, value in `num-md`
 * (shrinks to fit, never cut), then an optional change line in `success` /
 * `warning` with its arrow.
 */
@Composable
internal fun StatBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    delta: Pair<String, Boolean>? = null,
    deltaDown: Boolean = true,
) {
    Column(
        modifier = modifier
            .background(AvenTheme.colors.surfaceContainerHigh, StatBadgeShape)
            .padding(AvenSpace.s12),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            label,
            modifier = Modifier.fillMaxWidth(),
            style = AvenType.caption,
            color = AvenTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = AvenType.caption.fontSize, stepSize = 0.5.sp)
        )
        AnimatedNumberText(
            value = value,
            modifier = Modifier.fillMaxWidth(),
            style = AvenType.numMd,
            color = AvenTheme.colors.onSurface,
            textAlign = TextAlign.Start,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = AvenType.numMd.fontSize, stepSize = 0.5.sp)
        )
        delta?.let { (text, good) ->
            val tone = if (good) AvenTheme.colors.success else AvenTheme.colors.warning
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(
                    if (deltaDown) AvenIcons.Filled.ArrowDownward else AvenIcons.Filled.ArrowUpward,
                    contentDescription = null,
                    tint = tone,
                    modifier = Modifier.size(16.dp),
                )
                Text(text, style = AvenType.caption.tabular(), color = tone, maxLines = 1)
            }
        }
    }
}

private val StatBadgeShape = RoundedCornerShape(AvenRadius.md)

/**
 * Collapse affordance for Progress section headers (audit M11): the whole
 * header row toggles, and TalkBack reads the expanded/collapsed state (same
 * state strings as the Add Food trackers pill).
 */
@Composable
internal fun Modifier.progressCollapseHeader(expanded: Boolean, onToggle: () -> Unit): Modifier {
    val expandedLabel = stringResource(R.string.cd_expanded)
    val collapsedLabel = stringResource(R.string.cd_collapsed)
    return this
        .clickable(onClick = onToggle)
        .semantics(mergeDescendants = true) {
            stateDescription = if (expanded) expandedLabel else collapsedLabel
        }
}

@Composable
internal fun CollapseChevron(expanded: Boolean) {
    Icon(
        if (expanded) AvenIcons.Filled.KeyboardArrowDown
        else AvenIcons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = AvenTheme.colors.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
    )
}
