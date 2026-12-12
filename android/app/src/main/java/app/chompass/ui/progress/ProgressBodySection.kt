package app.chompass.ui.progress

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenRadius
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.icons.AvenIcons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.BodyFatEntry
import app.chompass.models.BodyMeasurement
import app.chompass.models.WeightEntry
import app.chompass.models.UnitFormat
import app.chompass.ui.theme.AppColors
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.tabular
import app.chompass.ui.components.AvenFilterChip

internal fun formatPercent(fraction: Double): String =
    UnitFormat.percent(fraction * 100)

internal fun formatPercentValue(percent: Double): String =
    UnitFormat.percent(percent)

internal fun formatPercentChange(deltaPercent: Double): String =
    "${UnitFormat.signedDelta(deltaPercent)}%"

/** Fixed overlay color for a series key: weight keeps the theme accent, body
 *  fat takes ChartSeries[0], measurement sites cycle the remaining hues. */
internal fun overlaySeriesColor(key: String): Color = when (key) {
    OVERLAY_KEY_WEIGHT -> AppColors.Calorie
    OVERLAY_KEY_BODY_FAT -> AppColors.ChartSeries[0]
    else -> {
        val ordinal = BodyMeasurement.Site.fromStorageId(key)?.ordinal ?: 0
        AppColors.ChartSeries[1 + ordinal % (AppColors.ChartSeries.size - 1)]
    }
}

/**
 * Unified body card: weight, body fat, and measurement sites as series chips
 * over one normalized overlay chart. Multi-select; the last chip toggled on
 * becomes the primary series whose stat badges render under the chart. The
 * legend is this card's chip row — the canvas draws no per-series labels.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BodySection(
    weights: List<WeightEntry>,
    bodyFats: List<BodyFatEntry>,
    measurements: List<BodyMeasurement>,
    sites: List<BodyMeasurement.Site>,
    selectedKeys: Set<String>,
    onToggleSeries: (String) -> Unit,
    weightStats: WeightSummaryStats,
    bodyFatStats: BodyFatSummaryStats,
    profileBodyFatFraction: Double?,
    goalWeightKg: Double?,
    goalBodyFatFraction: Double?,
    showGoalRule: Boolean = true,
    useMetricWeight: Boolean,
    useMetricLength: Boolean,
    bodyFatAvailable: Boolean,
    chartsImmediate: Boolean = false,
    /** False while the first repository emission is still outstanding. */
    dataLoaded: Boolean = true,
    /** Day-type/untracked marker lane inputs (UI-UX §10). */
    dayTypeByDay: Map<String, String> = emptyMap(),
    untrackedDays: Set<String> = emptySet(),
    typeColorOf: (String) -> Color = { Color.Transparent },
    onLogWeight: () -> Unit = {},
    onLogBodyFat: () -> Unit = {},
    /** All-time entry counts; the history caption shows when non-zero. */
    weightCount: Int = 0,
    bodyFatCount: Int = 0,
    onOpenWeightHistory: () -> Unit = {},
    onOpenBodyFatHistory: () -> Unit = {},
) {
    // Last chip toggled on becomes primary; falls back to weight when the
    // selection changes underneath (pref restore, range without data).
    var primary by rememberSaveable { mutableStateOf(OVERLAY_KEY_WEIGHT) }

    val weightUnitSuffix = " " + stringResource(if (useMetricWeight) R.string.unit_kg else R.string.unit_lbs)
    val lengthUnitSuffix = " " + stringResource(if (useMetricLength) R.string.unit_cm else R.string.unit_in)
    val weightLabel = stringResource(R.string.progress_metric_weight)
    val bodyFatLabel = stringResource(R.string.progress_metric_body_fat)
    val siteLabels = sites.associate { it.storageId to stringResource(it.labelRes) }
    val siteShortLabels = sites.associate { it.storageId to stringResource(it.shortLabelRes) }
    val selectedSites = remember(sites, selectedKeys) { sites.filter { it.storageId in selectedKeys } }

    val model = remember(
        weights, bodyFats, measurements, selectedSites, selectedKeys,
        goalWeightKg, goalBodyFatFraction, useMetricWeight, useMetricLength,
        weightLabel, bodyFatLabel, siteLabels, weightUnitSuffix, lengthUnitSuffix,
        dayTypeByDay, untrackedDays, typeColorOf,
    ) {
        val meta = buildMap {
            for (key in selectedKeys) {
                val seriesMeta = when {
                    key == OVERLAY_KEY_WEIGHT ->
                        OverlaySeriesMeta(weightLabel, weightUnitSuffix, overlaySeriesColor(key))
                    key == OVERLAY_KEY_BODY_FAT ->
                        OverlaySeriesMeta(bodyFatLabel, "%", overlaySeriesColor(key))
                    else -> siteLabels[key]?.let {
                        OverlaySeriesMeta(it, lengthUnitSuffix, overlaySeriesColor(key))
                    }
                }
                if (seriesMeta != null) put(key, seriesMeta)
            }
        }
        buildOverlayChartModel(
            weights = weights,
            bodyFats = bodyFats,
            measurements = measurements,
            sites = selectedSites,
            goalWeightKg = goalWeightKg,
            goalBodyFatFraction = goalBodyFatFraction,
            useMetricWeight = useMetricWeight,
            useMetricLength = useMetricLength,
            meta = meta,
            dayTypeByDay = dayTypeByDay,
            untrackedDays = untrackedDays,
            typeColorOf = typeColorOf,
        )
    }
    // Last chip toggled on becomes primary; falls back through the series
    // that actually has data when the selection changes underneath (pref
    // restore, range without data) — never fabricates weight stats from a
    // series with no readings.
    val effectivePrimary = if (primary in selectedKeys) {
        primary
    } else {
        model.series.firstOrNull()?.key ?: OVERLAY_KEY_WEIGHT
    }
    val primarySeries = model.series.firstOrNull { it.key == effectivePrimary }

    // Design v3 (mockup « Corps »): header (title + log buttons), stat
    // tiles, curve, then the history caption. The series chips (Android
    // extra) sit between the tiles and the curve they drive.
    CardSection {
        Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s12)) {
            // Static header: title anchors the card, the buttons add entries.
            // No collapse toggle — tapping the title used to fold the chart
            // away, which read as a broken affordance.
            Row(verticalAlignment = Alignment.Top) {
                // Centered on the first button row (48 touch height).
                Box(Modifier.heightIn(min = AvenSize.touch), contentAlignment = Alignment.CenterStart) {
                    Text(
                        stringResource(R.string.progress_body_section),
                        style = AvenType.titleSection,
                        color = AvenTheme.colors.onSurface,
                        maxLines = 1,
                    )
                }
                // Right-aligned; the body-fat button wraps under the weight
                // one when both do not fit beside the title (the 48 touch
                // targets already space the rows).
                FlowRow(
                    modifier = Modifier.weight(1f).padding(start = AvenSpace.s12),
                    horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8, Alignment.End),
                ) {
                    LogButton(stringResource(R.string.progress_log_weight), onLogWeight)
                    if (bodyFatAvailable) {
                        LogButton(bodyFatLabel, onLogBodyFat)
                    }
                }
            }
            if (dataLoaded || model.series.isNotEmpty()) {
                PrimaryStatBadges(
                    series = primarySeries,
                    primary = effectivePrimary,
                    weightStats = weightStats,
                    bodyFatStats = bodyFatStats,
                    profileBodyFatFraction = profileBodyFatFraction,
                    goalWeightKg = goalWeightKg,
                    goalBodyFatFraction = goalBodyFatFraction,
                    useMetricWeight = useMetricWeight,
                    bodyFatAvailable = bodyFatAvailable,
                )
            }
            // Series chips only when there is a choice: a lone weight chip
            // would sit above the curve meaning nothing.
            val seriesChoices = 1 + (if (bodyFatAvailable) 1 else 0) + sites.size
            if (seriesChoices > 1) FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
            ) {
                SeriesChip(
                    icon = AvenIcons.Filled.MonitorWeight,
                    accessibilityLabel = weightLabel,
                    selected = OVERLAY_KEY_WEIGHT in selectedKeys,
                    enabled = true,
                    onClick = {
                        if (OVERLAY_KEY_WEIGHT !in selectedKeys) {
                            primary = OVERLAY_KEY_WEIGHT
                        }
                        onToggleSeries(OVERLAY_KEY_WEIGHT)
                    },
                )
                if (bodyFatAvailable) {
                    SeriesChip(
                        icon = AvenIcons.Filled.Percent,
                        accessibilityLabel = bodyFatLabel,
                        selected = OVERLAY_KEY_BODY_FAT in selectedKeys,
                        enabled = true,
                        onClick = {
                            if (OVERLAY_KEY_BODY_FAT !in selectedKeys) {
                                primary = OVERLAY_KEY_BODY_FAT
                            }
                            onToggleSeries(OVERLAY_KEY_BODY_FAT)
                        },
                    )
                }
                for (site in sites) {
                    val key = site.storageId
                    SeriesChip(
                        label = siteShortLabels.getValue(key),
                        accessibilityLabel = siteLabels.getValue(key),
                        selected = key in selectedKeys,
                        enabled = true,
                        onClick = {
                            if (key !in selectedKeys) primary = key
                            onToggleSeries(key)
                        },
                    )
                }
            }
            if (model.series.isEmpty() && dataLoaded) {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = AvenSpace.s24),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(
                            when {
                                selectedKeys.isEmpty() -> R.string.progress_no_series_selected
                                weights.isEmpty() -> R.string.progress_log_first_weight
                                else -> R.string.progress_no_entries_in_range
                            }
                        ),
                        style = AvenType.body,
                        color = AvenTheme.colors.onSurfaceVariant,
                    )
                }
            } else if (model.series.isNotEmpty()) {
                DeferredChart(immediate = chartsImmediate) {
                    OverlayChartCanvas(
                        model = model,
                        immediate = chartsImmediate,
                        title = stringResource(R.string.progress_body_section),
                        untrackedDays = untrackedDays,
                        showGoalRules = showGoalRule,
                    )
                }
                // Legend only when several series share the canvas (one
                // series reads from the tiles above): real value + signed
                // range delta per series. Sign coloring is neutral (no
                // good/bad read): negative takes the accent, positive stays
                // on-surface.
                if (model.series.size > 1) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AvenSpace.s16),
                    ) {
                        // The swatch repeats the series' stroke pattern so the
                        // legend reads without color (design system v2, 2.2).
                        model.series.forEachIndexed { seriesIndex, series ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SeriesLegendSwatch(series.color, seriesIndex)
                                Text(
                                    "${series.label} ${series.currentValue?.let { formatTick(it) + series.unitLabel } ?: "–"}",
                                    style = AvenType.caption,
                                    color = AvenTheme.colors.onSurfaceVariant,
                                )
                                series.deltaOverRange?.let { delta ->
                                    Text(
                                        UnitFormat.signedDelta(delta) + series.unitLabel,
                                        style = AvenType.caption.tabular(),
                                        color = if (delta < 0) AvenTheme.colors.primary
                                        else AvenTheme.colors.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            // Mockup « Historique du poids · N entrées · touchez pour voir ou
            // supprimer »: the caption itself opens the history sheet.
            if (weightCount > 0 || bodyFatCount > 0) {
                Column {
                    if (weightCount > 0) {
                        HistoryCaption(
                            title = stringResource(R.string.progress_weight_history),
                            count = weightCount,
                            onClick = onOpenWeightHistory,
                        )
                    }
                    if (bodyFatCount > 0) {
                        HistoryCaption(
                            title = stringResource(R.string.progress_body_fat_history),
                            count = bodyFatCount,
                            onClick = onOpenBodyFatHistory,
                        )
                    }
                }
            }
        }
    }
}

/** Small tonal log button of the « Corps » header (mockup `.a-btn--tonal.a-btn--sm`: 36 high, 48 touch target). */
@Composable
private fun LogButton(label: String, onClick: () -> Unit) {
    AvenButton(
        onClick = onClick,
        variant = AvenButtonVariant.Tonal,
        compact = true,
        hasIcon = true,
    ) {
        Icon(AvenIcons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(AvenSpace.s8))
        Text(label, style = AvenType.label, maxLines = 1)
    }
}

/**
 * History entry point at the foot of the « Corps » card: a muted caption
 * (« Historique du poids · N entrées · touchez pour voir ou supprimer ») on
 * a 48 dp touch row that opens the history sheet.
 */
@Composable
private fun HistoryCaption(title: String, count: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AvenSize.touch)
            .clip(RoundedCornerShape(AvenRadius.sm))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            title + " · " + stringResource(R.string.progress_history_count_format, count),
            style = AvenType.caption,
            color = AvenTheme.colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun SeriesChip(
    label: String? = null,
    icon: ImageVector? = null,
    accessibilityLabel: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AvenFilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            } else {
                Text(
                    label.orEmpty(),
                    style = AvenType.caption,
                    maxLines = 1,
                )
            }
        },
        modifier = Modifier.chipAccessibility(accessibilityLabel, selected),
    )
}

/** Stat badges for the primary series. Weight follows the mockup « Corps »
 *  tiles: Weight (with its range change), Goal, Body fat (when body fat is
 *  tracked), "—" for a missing value. Body fat keeps Current / Goal / Net
 *  Change / Average in percent, sites show Current / Δ / Average from their
 *  overlay series. */
@Composable
private fun PrimaryStatBadges(
    series: OverlaySeries?,
    primary: String,
    weightStats: WeightSummaryStats,
    bodyFatStats: BodyFatSummaryStats,
    profileBodyFatFraction: Double?,
    goalWeightKg: Double?,
    goalBodyFatFraction: Double?,
    useMetricWeight: Boolean,
    bodyFatAvailable: Boolean,
) {
    val currentLabel = stringResource(R.string.progress_stat_current)
    val goalLabel = stringResource(R.string.progress_stat_goal)
    val netChangeLabel = stringResource(R.string.progress_stat_net_change)
    val averageLabel = stringResource(R.string.progress_stat_average)
    val weightLabel = stringResource(R.string.progress_metric_weight)
    val bodyFatLabel = stringResource(R.string.progress_metric_body_fat)
    when {
        primary == OVERLAY_KEY_WEIGHT -> {
            // The range change sits under the current weight, good news when
            // it heads toward the goal (or down, with no goal).
            val current = weightStats.currentKg
            val net = weightStats.netChangeKg
            val delta = if (current != null && net != 0.0) {
                val good = goalWeightKg?.let { goal ->
                    kotlin.math.abs(current - goal) <= kotlin.math.abs(current - net - goal)
                } ?: (net <= 0.0)
                formatWeight(kotlin.math.abs(net), useMetricWeight) to good
            } else {
                null
            }
            StatBadgeRow(
                buildList {
                    add(weightLabel to (current?.let { formatWeight(it, useMetricWeight) } ?: NoValue))
                    add(goalLabel to (goalWeightKg?.let { formatWeight(it, useMetricWeight) } ?: NoValue))
                    if (bodyFatAvailable) {
                        add(
                            bodyFatLabel to
                                ((bodyFatStats.currentFraction ?: profileBodyFatFraction)?.let(::formatPercent) ?: NoValue)
                        )
                    }
                },
                firstDelta = delta,
                firstDeltaDown = net <= 0.0,
            )
        }
        primary == OVERLAY_KEY_BODY_FAT -> StatBadgeRow(
            buildList {
                (bodyFatStats.currentFraction ?: profileBodyFatFraction)?.let {
                    add(currentLabel to formatPercent(it))
                }
                goalBodyFatFraction?.let { add(goalLabel to formatPercent(it)) }
                if (bodyFatStats.currentFraction != null) {
                    add(netChangeLabel to formatPercentChange(bodyFatStats.netChangePercent))
                    add(averageLabel to formatPercentValue(bodyFatStats.averagePercent))
                }
            }
        )
        series != null -> {
            val unit = series.unitLabel
            val avg = series.points.map { it.value }.average()
            StatBadgeRow(
                listOf(
                    currentLabel to (series.currentValue?.let { formatTick(it) + unit } ?: "–"),
                    netChangeLabel to (series.deltaOverRange?.let { UnitFormat.signedDelta(it) + unit } ?: "–"),
                    averageLabel to (formatTick(avg) + unit),
                )
            )
        }
    }
}

/** Missing tile value (mockup: an em dash). */
private const val NoValue = "—"
