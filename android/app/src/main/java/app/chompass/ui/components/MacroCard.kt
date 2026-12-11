package app.chompass.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chompass.R
import app.chompass.models.EnergyFormat
import app.chompass.models.HomeMacroCardLayout
import app.chompass.models.MacroValueFormatter
import app.chompass.ui.navigation.LocalEnergyUnit
import app.chompass.ui.navigation.LocalLaunchFillEpoch
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.tabular

/**
 * A single macro shown as a vertical fill bar (rounded tube that fills bottom-up toward the goal),
 * with the value above and the name + goal beneath.
 */
private data class MacroCardInput(
    val label: String,
    val shortLabel: String,
    val current: Double,
    val goal: Int,
    val unit: String,
    val modifier: Modifier,
    val accentColor: Color,
    val freezeProgress: Boolean,
    val planned: Double,
    val fatFloor: Boolean,
    val isEnergy: Boolean,
)

@Composable
fun MacroCard(
    label: String,
    shortLabel: String,
    current: Double,
    goal: Int,
    unit: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    freezeProgress: Boolean = false,
    /** Planned (not eaten) amount; faint fill under the logged bar. */
    planned: Double = 0.0,
    /** Fat is a floor target: at or above it reads "minimum met", never over. */
    fatFloor: Boolean = false,
    isEnergy: Boolean = false,
    layout: HomeMacroCardLayout? = null,
) {
    val input = MacroCardInput(
        label = label,
        shortLabel = shortLabel,
        current = current,
        goal = goal,
        unit = unit,
        modifier = modifier,
        accentColor = accentColor,
        freezeProgress = freezeProgress,
        planned = planned,
        fatFloor = fatFloor,
        isEnergy = isEnergy,
    )
    when (layout) {
        HomeMacroCardLayout.SLIM_LINE -> SlimLineMacroCard(input)
        HomeMacroCardLayout.CLASSIC -> ClassicMacroCard(input)
        null -> CompactBarsMacroCard(input)
    }
}

/**
 * Text tone of a nutrient: its bar color, except carbs, whose bar tone misses
 * 4.5:1 on light grounds and reads `macro-carbs-text` instead (R21).
 */
@Composable
private fun macroTextColor(accent: Color): Color {
    val colors = AvenTheme.colors
    return if (accent == colors.macroCarbs) colors.macroCarbsText else accent
}

/** Over-goal share of the eaten amount: the hatched end of a full bar (0 when not over). */
private fun MacroCardInput.overFraction(): Float =
    if (goal > 0 && !fatFloor && current > goal) {
        ((current - goal) / current).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

/** Tube height of the classic card. */
private val ClassicTubeHeight = 74.dp

/**
 * Classic tubes with the macro line (R23): the consumed amount in `num-sm`,
 * "/ goal unit" muted under it, the tube, the name in the nutrient tone, then
 * what is left ("38 g left") or, past the goal, "11 g over" in `error` with
 * its icon (hatched over-goal stretch on the tube). Goal or floor met shows a
 * `success` check; no goal shows the value alone.
 */
@Composable
private fun ClassicMacroCard(input: MacroCardInput) {
    with(input) {
    val colors = AvenTheme.colors
    val energyUnit = LocalEnergyUnit.current
    fun formatted(value: Double): String = if (isEnergy) {
        EnergyFormat.quantity(value.toInt(), energyUnit).toString()
    } else {
        MacroValueFormatter.string(value)
    }
    val displayUnit = if (isEnergy) energyUnitLabel() else unit
    val progress = if (goal > 0) (current.toFloat() / goal).coerceIn(0f, 1f) else 0f
    val goalValue = goal.toDouble()
    val animated = rememberMacroAnimation(progress, freezeProgress)
    val textColor = macroTextColor(accentColor)
    val overShare = overFraction()
    val over = overShare > 0f
    val lineAutoSize = TextAutoSize.StepBased(
        minFontSize = 9.sp,
        maxFontSize = AvenType.caption.fontSize,
        stepSize = 0.5.sp,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                formatted(current),
                style = AvenType.numSm,
                color = if (over) colors.error else textColor,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 11.sp,
                    maxFontSize = AvenType.numSm.fontSize,
                    stepSize = 0.5.sp,
                ),
            )
            if (goal > 0) {
                Text(
                    "/ ${formatted(goalValue)} $displayUnit",
                    style = AvenType.caption.tabular(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    autoSize = lineAutoSize,
                )
            }
        }

        Box(
            modifier = Modifier.size(width = 16.dp, height = ClassicTubeHeight),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHighest),
            )
            // Empty macros (0 g, or no goal) render as the bare track: the 16 dp
            // minimum fill only applies once there is progress to show, otherwise
            // an empty card would read as ~22 % full.
            val combined = if (goal > 0) {
                ((current + planned).toFloat() / goal).coerceIn(0f, 1f)
            } else {
                0f
            }
            if (planned > 0.0 && combined > animated) {
                val plannedHeight = (ClassicTubeHeight * combined).coerceAtLeast(16.dp)
                Box(
                    Modifier
                        .width(16.dp)
                        .height(plannedHeight)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.38f)),
                )
            }
            val fillHeight = if (animated > 0f) (ClassicTubeHeight * animated).coerceAtLeast(16.dp) else 0.dp
            Box(
                Modifier
                    .width(16.dp)
                    .height(fillHeight)
                    .clip(CircleShape)
                    .background(accentColor),
            ) {
                if (over) {
                    // Over-goal stretch at the top of the full tube, hatched (C8).
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(fillHeight * overShare)
                            .background(rememberHatchBrush(colors.error)),
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s2),
        ) {
            Text(
                label,
                style = AvenType.labelSm,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val status: String
            val statusColor: Color
            val statusIcon: androidx.compose.ui.graphics.vector.ImageVector?
            when {
                goal <= 0 -> {
                    status = stringResource(R.string.macro_status_no_goal)
                    statusColor = colors.onSurfaceVariant
                    statusIcon = null
                }
                fatFloor && current >= goalValue -> {
                    status = stringResource(R.string.macro_status_floor_met)
                    statusColor = colors.success
                    statusIcon = Icons.Filled.CheckCircle
                }
                current == goalValue -> {
                    status = stringResource(R.string.macro_status_goal_reached)
                    statusColor = colors.success
                    statusIcon = Icons.Filled.CheckCircle
                }
                current < goalValue -> {
                    status = stringResource(
                        R.string.home_macro_line_left,
                        "${formatted(goalValue - current)} $displayUnit",
                    )
                    statusColor = colors.onSurfaceVariant
                    statusIcon = null
                }
                else -> {
                    status = stringResource(
                        R.string.home_macro_line_over,
                        "${formatted(current - goalValue)} $displayUnit",
                    )
                    statusColor = colors.error
                    statusIcon = Icons.Filled.Error
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AvenSpace.s2),
            ) {
                if (statusIcon != null) {
                    Icon(
                        statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    status,
                    style = AvenType.caption.tabular(),
                    color = statusColor,
                    maxLines = 1,
                    // Shrink to fit the card at max font scale: long values + long
                    // suffixes (ru "91,5 g осталось") clip at 1.3x without this.
                    autoSize = lineAutoSize,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
    }
}

/** Shared fill animation: launch-epoch restart + spring; frozen cards hold their value. */
@Composable
private fun rememberMacroAnimation(progress: Float, freezeProgress: Boolean): Float {
    val epoch = LocalLaunchFillEpoch.current
    var lastEpoch by rememberSaveable { mutableIntStateOf(0) }
    val animatable = remember { Animatable(if (lastEpoch == epoch) progress else 0f) }
    LaunchedEffect(epoch, progress) {
        if (freezeProgress) return@LaunchedEffect
        val spec = AppMotion.fillSpring<Float>()
        if (lastEpoch != epoch) {
            animatable.snapTo(0f)
            animatable.animateTo(progress, spec)
            lastEpoch = epoch
        } else {
            animatable.animateTo(progress, spec)
        }
    }
    return if (freezeProgress) progress else animatable.value
}

/** Signed-delta status: "−84" under goal, "+12" over, "✓" met. Null hides the status (no goal). */
private data class MacroStatusGlyph(val text: String, val met: Boolean, val over: Boolean, val a11y: String)

@Composable
private fun macroStatusGlyph(input: MacroCardInput, format: (Double) -> String): MacroStatusGlyph? = with(input) {
    val goalValue = goal.toDouble()
    val displayUnit = if (isEnergy) energyUnitLabel() else unit
    when {
        goal <= 0 -> null
        fatFloor && current >= goalValue -> MacroStatusGlyph("✓", met = true, over = false,
            a11y = stringResource(R.string.macro_status_floor_met))
        current == goalValue -> MacroStatusGlyph("✓", met = true, over = false,
            a11y = stringResource(R.string.macro_status_goal_reached))
        current < goalValue -> MacroStatusGlyph("−" + format(goalValue - current), met = false, over = false,
            a11y = stringResource(R.string.macro_status_left, format(goalValue - current), displayUnit))
        else -> MacroStatusGlyph("+" + format(current - goal), met = false, over = true,
            a11y = stringResource(R.string.macro_status_over, format(current - goal), displayUnit))
    }
}

/**
 * 6dp (`size-bar`) progress bar shared by the band and slim-line layouts:
 * neutral track, `radius-xs` ends (R9), ghost + animated fill, hatched
 * over-goal end (C8).
 */
@Composable
private fun MacroSlimBar(
    animated: Float,
    combined: Float,
    planned: Double,
    accentColor: Color,
    overFraction: Float = 0f,
) {
    val colors = AvenTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AvenSize.bar)
            .clip(RoundedCornerShape(AvenRadius.xs))
            .background(colors.surfaceContainerHighest),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (planned > 0.0 && combined > animated) {
            Box(
                Modifier
                    .fillMaxWidth(combined)
                    .height(AvenSize.bar)
                    .background(accentColor.copy(alpha = 0.38f)),
            )
        }
        // 16dp minimum nub matches the classic tube's visible-fill rule.
        if (animated > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(animated)
                    .widthIn(min = 16.dp)
                    .height(AvenSize.bar)
                    .background(accentColor),
            )
        }
        if (overFraction > 0f && animated > 0f) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(overFraction * animated)
                    .height(AvenSize.bar)
                    .background(rememberHatchBrush(colors.error)),
            )
        }
    }
}

/** Default band card: label / 6dp bar / value + status line. */
@Composable
private fun CompactBarsMacroCard(input: MacroCardInput) {
    with(input) {
        val energyUnit = LocalEnergyUnit.current
        fun formatted(value: Double): String = if (isEnergy) {
            EnergyFormat.quantity(value.toInt(), energyUnit).toString()
        } else {
            MacroValueFormatter.string(value)
        }
        val displayUnit = if (isEnergy) energyUnitLabel() else unit
        val progress = if (goal > 0) (current.toFloat() / goal).coerceIn(0f, 1f) else 0f
        val combined = if (goal > 0) ((current + planned).toFloat() / goal).coerceIn(0f, 1f) else 0f
        val animated = rememberMacroAnimation(progress, freezeProgress)
        val status = macroStatusGlyph(input) { formatted(it) }

        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    shortLabel,
                    style = AvenType.overline,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    // Full-name mode can overflow the band row at 4 cards;
                    // the name yields first (capped share), then the unit.
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    displayUnit,
                    style = AvenType.overline,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            MacroSlimBar(
                animated = animated,
                combined = combined,
                planned = planned,
                accentColor = accentColor,
                overFraction = overFraction(),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnimatedNumberText(
                    value = formatted(current),
                    fontSize = AvenType.caption.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = macroTextColor(accentColor),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = AvenType.caption.fontSize, stepSize = 0.5.sp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .alignByBaseline(),
                )
                if (status != null) {
                    Text(
                        status.text,
                        style = AvenType.caption,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = AvenType.overline.fontSize, stepSize = 0.5.sp),
                        color = when {
                            status.over -> AvenTheme.colors.error
                            status.met -> AvenTheme.colors.success
                            else -> AvenTheme.colors.onSurfaceVariant
                        },
                        modifier = Modifier
                            .alignByBaseline()
                            .semantics { contentDescription = status.a11y },
                    )
                }
            }
        }
    }
}

/** Two-line slim card: label + value + status on one line, the bar under it. */
@Composable
private fun SlimLineMacroCard(input: MacroCardInput) {
    with(input) {
        val energyUnit = LocalEnergyUnit.current
        fun formatted(value: Double): String = if (isEnergy) {
            EnergyFormat.quantity(value.toInt(), energyUnit).toString()
        } else {
            MacroValueFormatter.string(value)
        }
        val displayUnit = if (isEnergy) energyUnitLabel() else unit
        val progress = if (goal > 0) (current.toFloat() / goal).coerceIn(0f, 1f) else 0f
        val combined = if (goal > 0) ((current + planned).toFloat() / goal).coerceIn(0f, 1f) else 0f
        val animated = rememberMacroAnimation(progress, freezeProgress)
        val status = macroStatusGlyph(input) { formatted(it) }

        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        shortLabel,
                        style = AvenType.overline,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        // Full-name mode can overflow the slim row at 4 cards;
                        // the name yields first (capped share), then the unit.
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    AnimatedNumberText(
                        value = formatted(current),
                        fontSize = AvenType.caption.fontSize,
                        fontWeight = FontWeight.Bold,
                        color = macroTextColor(accentColor),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = AvenType.caption.fontSize, stepSize = 0.5.sp),
                    )
                    Text(
                        displayUnit,
                        style = AvenType.overline,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                if (status != null) {
                    Text(
                        status.text,
                        style = AvenType.caption,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                        color = when {
                            status.over -> AvenTheme.colors.error
                            status.met -> AvenTheme.colors.success
                            else -> AvenTheme.colors.onSurfaceVariant
                        },
                        modifier = Modifier.semantics { contentDescription = status.a11y },
                    )
                }
            }
            MacroSlimBar(
                animated = animated,
                combined = combined,
                planned = planned,
                accentColor = accentColor,
                overFraction = overFraction(),
            )
        }
    }
}
