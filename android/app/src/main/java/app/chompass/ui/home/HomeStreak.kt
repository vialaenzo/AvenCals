package app.chompass.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.services.LogStreak
import app.chompass.services.StreakDayState
import app.chompass.ui.components.ChompassDialog
import app.chompass.ui.components.ChompassDialogActions
import app.chompass.ui.components.ChompassDialogTitle
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import java.time.format.TextStyle
import java.util.Locale

/**
 * « 5 j » pill beside « Aujourd'hui » (mockup `.a-streak`): 32 tall on
 * `surface-container-high`, an 18 outlined flame in `primary`, or in
 * `on-surface-variant` while today is still empty (the « wait » state).
 */
@Composable
internal fun StreakChip(streak: LogStreak, onClick: () -> Unit) {
    val days = pluralStringResource(R.plurals.streak_cd_days, streak.current, streak.current)
    val cd = if (streak.todayLogged) days else stringResource(R.string.streak_cd_extend, days)
    Box(
        Modifier
            .heightIn(min = AvenSize.touch)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(32.dp)
                .clip(CircleShape)
                .background(AvenTheme.colors.surfaceContainerHigh)
                .padding(start = 8.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s4),
        ) {
            Icon(
                AvenIcons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = if (streak.todayLogged) AvenTheme.colors.primary else AvenTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                stringResource(R.string.streak_chip, streak.current),
                style = AvenType.labelSm,
                color = AvenTheme.colors.onSurface,
            )
        }
    }
}

/** « Série » dialog: the count, the last seven days, the record and the rule. */
@Composable
internal fun StreakDialog(streak: LogStreak, onDismiss: () -> Unit) {
    ChompassDialog(onDismissRequest = onDismiss) {
        ChompassDialogTitle(stringResource(R.string.streak_title))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                streak.current.toString(),
                style = AvenType.numLg,
                color = AvenTheme.colors.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                pluralStringResource(R.plurals.streak_in_a_row, streak.current),
                style = AvenType.body,
                color = AvenTheme.colors.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
        }
        val weekCd = stringResource(R.string.streak_last_seven_days)
        Row(
            Modifier
                .fillMaxWidth()
                .semantics { contentDescription = weekCd },
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s4),
        ) {
            val locale = Locale.getDefault()
            streak.lastSevenDays.forEachIndexed { index, (date, state) ->
                val isToday = index == streak.lastSevenDays.lastIndex
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
                ) {
                    StreakDot(state = state, isToday = isToday)
                    Text(
                        date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale).uppercase(locale),
                        style = AvenType.overline,
                        color = AvenTheme.colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Text(
            pluralStringResource(R.plurals.streak_record, streak.best, streak.best),
            style = AvenType.body,
            color = AvenTheme.colors.onSurfaceVariant,
        )
        if (!streak.todayLogged) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(AvenRadius.lg))
                    .background(AvenTheme.colors.secondaryContainer)
                    .padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AvenSpace.s12),
            ) {
                Icon(
                    AvenIcons.Outlined.Info,
                    contentDescription = null,
                    tint = AvenTheme.colors.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    pluralStringResource(R.plurals.streak_extend_today, streak.current + 1, streak.current + 1),
                    style = AvenType.caption,
                    color = AvenTheme.colors.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            stringResource(R.string.streak_rule),
            style = AvenType.caption,
            color = AvenTheme.colors.onSurfaceVariant,
        )
        ChompassDialogActions(
            primaryText = stringResource(R.string.action_ok),
            onPrimary = onDismiss,
        )
    }
}

/** A 32 day circle: flame on a `primary` 18 % tint when logged, a 2 `primary` ring for today. */
@Composable
private fun StreakDot(state: StreakDayState, isToday: Boolean) {
    val colors = AvenTheme.colors
    val fill = when (state) {
        StreakDayState.LOGGED -> colors.primary.copy(alpha = 0.18f)
        StreakDayState.EMPTY -> colors.surfaceContainerHigh
        StreakDayState.UNTRACKED -> colors.surfaceContainerHigh.copy(alpha = 0.5f)
    }
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(fill)
            .then(if (isToday) Modifier.border(2.dp, colors.primary, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (state == StreakDayState.LOGGED) {
            Icon(
                AvenIcons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(16.dp),
            )
        } else if (state == StreakDayState.UNTRACKED) {
            Text("–", style = AvenType.labelSm, fontWeight = FontWeight.Bold, color = colors.onSurfaceVariant)
        }
    }
}
