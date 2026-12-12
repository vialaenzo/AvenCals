package app.chompass.ui.home

import app.chompass.ui.icons.AvenIcons
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.FastingPhase
import app.chompass.models.FastingSession
import app.chompass.ui.components.AnimatedNumberText
import app.chompass.ui.components.AvenTrackerBar
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AppMotion
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.AvenButton
import app.chompass.ui.theme.fasting
import app.chompass.ui.util.formatClockMillis

/**
 * Fasting cycle bar on Home (docs/local/PLAN_FASTING_TRACKER.md §5). Tells the
 * user how long until they can eat (fasting phase) or until the next fast
 * starts (eating phase), with Start / Stop / Cancel. Local-only: nothing is
 * synced or exported. Placement: directly below the calorie hero.
 */
@Composable
fun FastingProgressRow(
    phase: FastingPhase,
    fastHours: Int,
    eatHours: Int,
    fastElapsedMillis: Long,
    eatElapsedMillis: Long,
    nextFastStartMillis: Long?,
    nowMillis: Long,
    goalReached: Boolean,
    autoStarted: Boolean,
    autoMode: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    /** False inside the « Suivis » group, whose bubble already shows the timer. */
    showIcon: Boolean = true,
) {
    val hasGoal = fastHours > 0
    val fastWindowMillis = fastHours * FastingSession.MILLIS_PER_HOUR
    val eatWindowMillis = eatHours * FastingSession.MILLIS_PER_HOUR
    val context = LocalContext.current

    // Mockup `A.trackRow`: the elapsed time in `num-sm` against the goal
    // (« 13 h 20 / 16 h »); the eating window keeps its own wording after the
    // time; idle shows its status muted.
    val value: String?
    val goalPart: String?
    var valueSuffix: String? = null
    val progress: Float
    val countdownHint: String?
    when (phase) {
        FastingPhase.FASTING -> {
            value = fastingDurationLabel(fastElapsedMillis)
            goalPart = if (hasGoal) stringResource(R.string.fasting_duration_h, fastHours) else null
            progress = if (hasGoal) (fastElapsedMillis.toFloat() / fastWindowMillis).coerceIn(0f, 1f) else 0f
            countdownHint = if (goalReached) {
                stringResource(R.string.fasting_goal_reached)
            } else if (hasGoal) {
                stringResource(R.string.fasting_window_opens_in, fastingDurationLabel(fastWindowMillis - fastElapsedMillis))
            } else {
                null
            }
        }
        FastingPhase.EATING -> {
            val remaining = (nextFastStartMillis ?: (nowMillis + eatWindowMillis)).let { (it - nowMillis).coerceAtLeast(0L) }
            val eaten = fastingDurationLabel(eatElapsedMillis)
            val template = stringResource(R.string.fasting_eating_progress, FastingValueSlot, eatHours)
            goalPart = null
            if (template.startsWith(FastingValueSlot)) {
                value = eaten
                valueSuffix = template.removePrefix(FastingValueSlot).ifEmpty { null }
            } else {
                // A locale that leads with words keeps the whole sentence muted.
                value = null
                valueSuffix = template.replace(FastingValueSlot, eaten)
            }
            val denom = if (autoMode && nextFastStartMillis != null) {
                (nextFastStartMillis - (nowMillis - eatElapsedMillis)).coerceAtLeast(1L)
            } else {
                eatWindowMillis
            }
            progress = (eatElapsedMillis.toFloat() / denom).coerceIn(0f, 1f)
            countdownHint = if (autoMode && nextFastStartMillis != null) {
                stringResource(
                    R.string.fasting_fast_starts_at,
                    formatClockMillis(context, nextFastStartMillis),
                    fastingDurationLabel(remaining),
                )
            } else {
                stringResource(R.string.fasting_fast_starts_in, fastingDurationLabel(remaining))
            }
        }
        FastingPhase.IDLE -> {
            value = null
            goalPart = null
            valueSuffix = if (autoMode && nextFastStartMillis != null) {
                stringResource(R.string.fasting_next_fast_at, formatClockMillis(context, nextFastStartMillis))
            } else {
                stringResource(R.string.fasting_idle)
            }
            progress = 0f
            countdownHint = null
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TrackerRowGap),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showIcon) {
                Icon(
                    AvenIcons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.fasting,
                    modifier = Modifier.height(17.dp),
                )
                Spacer(Modifier.padding(start = 6.dp))
            }
            TrackerRowHeader(
                label = stringResource(R.string.fasting),
                value = value.orEmpty(),
                goal = goalPart,
                badge = if (autoStarted) stringResource(R.string.fasting_auto_tag) else null,
                valueSuffix = valueSuffix,
                animateValue = true,
                modifier = Modifier.weight(1f),
            )
        }
        if ((phase == FastingPhase.FASTING && hasGoal) || phase == FastingPhase.EATING) {
            AvenTrackerBar(
                progress = progress,
                color = AvenTheme.colors.fasting,
            )
        }
        if (countdownHint != null) {
            AnimatedNumberText(
                value = countdownHint,
                style = AvenType.caption,
                color = AvenTheme.colors.onSurfaceVariant,
            )
        }
        // Auto mode is self-driving: no Start while idle/eating, no Stop on an
        // auto-started fast. A fast the user started manually (launcher) still
        // shows Stop so it can be ended.
        // One Start/Stop slot so the label crossfades when the fast state
        // flips (Morphe label-swap) instead of two buttons hard-swapping.
        // Mockup: a small secondary button under the row.
        val showStop = phase == FastingPhase.FASTING && !autoStarted
        val showStart = phase != FastingPhase.FASTING && !autoMode
        if (showStop || showStart) {
            AvenButton(
                onClick = if (showStop) onStop else onStart,
                variant = AvenButtonVariant.Secondary,
                compact = true,
                modifier = Modifier.padding(top = AvenSpace.s4),
            ) {
                AnimatedContent(
                    targetState = stringResource(if (showStop) R.string.fasting_stop else R.string.fasting_start),
                    transitionSpec = {
                        (fadeIn(tween(AppMotion.TweenDefaultMs, easing = AppMotion.EasingStandard)))
                            .togetherWith(fadeOut(tween(AppMotion.TweenFastMs, easing = AppMotion.EasingStandard)))
                    },
                    label = "fastingActionLabel",
                ) { label ->
                    Text(label, style = AvenType.labelSm)
                }
            }
        }
    }
}

/** Placeholder the eating-window string is formatted with, then split on. */
private const val FastingValueSlot = "\uE000"

/**
 * Compact fasting control for the Add Food hub sheet — one status line plus
 * Start/Stop (Cancel alongside when running). Mirrors the water quick row's
 * placement: the hub is the "I'm about to eat" moment, so stopping there is
 * ergonomically right.
 */
@Composable
fun FastingHubControl(
    phase: FastingPhase,
    fastHours: Int,
    eatHours: Int,
    fastElapsedMillis: Long,
    eatElapsedMillis: Long,
    nextFastStartMillis: Long?,
    nowMillis: Long,
    goalReached: Boolean,
    autoStarted: Boolean,
    autoMode: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fastWindowMillis = fastHours * FastingSession.MILLIS_PER_HOUR
    val context = LocalContext.current
    val status = when (phase) {
        FastingPhase.FASTING ->
            if (goalReached) {
                stringResource(R.string.fasting_goal_reached)
            } else if (fastHours > 0) {
                stringResource(R.string.fasting_goal_progress, fastingDurationLabel(fastElapsedMillis), fastHours)
            } else {
                fastingDurationLabel(fastElapsedMillis)
            }
        FastingPhase.EATING -> {
            val remaining = (nextFastStartMillis ?: nowMillis).let { (it - nowMillis).coerceAtLeast(0L) }
            if (autoMode && nextFastStartMillis != null) {
                stringResource(
                    R.string.fasting_fast_starts_at,
                    formatClockMillis(context, nextFastStartMillis),
                    fastingDurationLabel(remaining),
                )
            } else {
                stringResource(R.string.fasting_fast_starts_in, fastingDurationLabel(remaining))
            }
        }
        FastingPhase.IDLE -> if (autoMode && nextFastStartMillis != null) {
            stringResource(R.string.fasting_next_fast_at, formatClockMillis(context, nextFastStartMillis))
        } else {
            stringResource(R.string.fasting_idle)
        }
    }
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                AvenIcons.Outlined.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.fasting,
                modifier = Modifier.height(18.dp),
            )
            Spacer(Modifier.padding(start = 8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.fasting),
                    fontWeight = FontWeight.SemiBold,
                    style = AvenType.body,
                )
                Text(
                    status,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = AvenType.caption,
                )
            }
            // Auto mode is self-driving: Start only in manual mode; Stop only
            // for a fast the user started manually (launcher), never an
            // auto-started one.
            // Same single-slot Start/Stop crossfade as the Home fasting card.
            val showStop = phase == FastingPhase.FASTING && !autoStarted
            val showStart = phase != FastingPhase.FASTING && !autoMode
            if (showStop || showStart) {
                Button(
                    onClick = if (showStop) onStop else onStart,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.fasting,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp),
                ) {
                    AnimatedContent(
                        targetState = stringResource(if (showStop) R.string.fasting_stop else R.string.fasting_start),
                        transitionSpec = {
                            (fadeIn(tween(AppMotion.TweenDefaultMs, easing = AppMotion.EasingStandard)))
                                .togetherWith(fadeOut(tween(AppMotion.TweenFastMs, easing = AppMotion.EasingStandard)))
                        },
                        label = "fastingActionLabel",
                    ) { label ->
                        Text(label, style = AvenType.body)
                    }
                }
            }
        }
    }
}

/** Localized "12 h 34 m" / "45 m" / "2 h". */
@Composable
private fun fastingDurationLabel(millis: Long): String {
    val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0L && minutes > 0L -> stringResource(R.string.fasting_duration_h_m, hours, minutes)
        hours > 0L -> stringResource(R.string.fasting_duration_h, hours)
        else -> stringResource(R.string.fasting_duration_m, minutes)
    }
}
