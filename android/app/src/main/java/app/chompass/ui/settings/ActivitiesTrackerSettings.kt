package app.chompass.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.models.ActivityTrackerContent
import app.chompass.ui.components.AvenListCard
import app.chompass.ui.components.AvenListRow
import app.chompass.ui.components.AvenSheetBody
import app.chompass.ui.components.AvenSwitch
import app.chompass.ui.components.ChompassPinnedFooterSheet
import app.chompass.ui.components.LocalPinnedToolbarHeight
import app.chompass.ui.components.avenSheetBodyPadding
import app.chompass.ui.home.SheetReviewToolbar
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType

// Settings of the « Activités physiques » tracker (AvenCals, mockup `.set-split` and
// `actsContentSheet()`): one row in two zones — the text opens the choice of what the
// tracker lists, the switch shows or removes the tracker — and the sheet of that choice.

/**
 * A settings row in two zones split by a hairline: tapping the text ([label] over
 * [summary]) opens a choice, the switch acts at once. Each zone is its own control.
 */
@Composable
internal fun SplitToggleRow(
    label: String,
    summary: String,
    checked: Boolean,
    onOpenLabel: String,
    switchLabel: String,
    onOpen: () -> Unit,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AvenTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = SplitRowMinHeight)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClickLabel = onOpenLabel, role = Role.Button, onClick = onOpen)
                .padding(start = AvenSpace.s16, end = AvenSpace.s12, top = AvenSpace.s8, bottom = AvenSpace.s8),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s2, Alignment.CenterVertically),
        ) {
            Text(label, style = AvenType.body, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                summary,
                style = AvenType.caption,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .padding(vertical = SplitRowDividerInset)
                .width(SplitRowDividerWidth)
                .fillMaxHeight()
                .background(colors.outlineVariant),
        )
        AvenSwitch(
            checked = checked,
            onCheckedChange = onChange,
            modifier = Modifier
                .padding(start = SplitRowDividerInset, end = AvenSpace.s16)
                .semantics { contentDescription = switchLabel },
        )
    }
}

private val SplitRowMinHeight = 56.dp
private val SplitRowDividerInset = 14.dp
private val SplitRowDividerWidth = 1.dp

/**
 * What the tracker lists, in a few words, under its name: « Tout le contenu est affiché »,
 * the families still shown (« Montre, OpenGym »), or « Aucun contenu choisi ».
 */
@Composable
internal fun activitiesContentSummary(content: ActivityTrackerContent): String = when {
    content.showsEverything -> stringResource(R.string.home_display_activities_all)
    content.showsNothing -> stringResource(R.string.home_display_activities_none)
    else -> listOfNotNull(
        stringResource(R.string.activities_source_watch).takeIf { content.watchWorkouts },
        stringResource(R.string.settings_opengym_title).takeIf { content.openGymWorkouts },
        stringResource(R.string.activities_short_manual).takeIf { content.manualBurns },
        stringResource(R.string.watch_rest_of_day).takeIf { content.restOfDay },
    ).joinToString(", ")
}

/**
 * The choice of what « Activités physiques » lists (« Fermer » · the tracker's name): one
 * switch per family, all on by default. A change applies at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivitiesContentSheet(
    content: ActivityTrackerContent,
    onChange: (ActivityTrackerContent) -> Unit,
    onDismiss: () -> Unit,
) {
    ChompassPinnedFooterSheet(
        onDismiss = onDismiss,
        toolbar = {
            SheetReviewToolbar(
                title = stringResource(R.string.activities_title),
                onCancel = onDismiss,
                pinned = true,
                cancelLabel = stringResource(R.string.action_close),
            )
        },
        footer = { Spacer(Modifier.fillMaxWidth().navigationBarsPadding()) },
    ) {
        ActivitiesContentBody(
            content = content,
            onChange = onChange,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = LocalPinnedToolbarHeight.current)
                .avenSheetBodyPadding(),
        )
    }
}

/** Body of [ActivitiesContentSheet] (rendered on its own in previews). */
@Composable
internal fun ActivitiesContentBody(
    content: ActivityTrackerContent,
    onChange: (ActivityTrackerContent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AvenTheme.colors
    Column(modifier, verticalArrangement = AvenSheetBody.arrangement) {
        Text(
            stringResource(R.string.activities_content_intro),
            style = AvenType.body,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AvenSpace.s4),
        )
        AvenListCard {
            ContentSwitchRow(
                title = stringResource(R.string.watch_workouts_title),
                subtitle = stringResource(R.string.activities_kind_watch_desc),
                checked = content.watchWorkouts,
                onChange = { onChange(content.copy(watchWorkouts = it)) },
            )
            ContentSwitchRow(
                title = stringResource(R.string.activities_kind_opengym),
                subtitle = stringResource(R.string.activities_kind_opengym_desc),
                checked = content.openGymWorkouts,
                onChange = { onChange(content.copy(openGymWorkouts = it)) },
            )
            ContentSwitchRow(
                title = stringResource(R.string.activities_kind_manual),
                subtitle = stringResource(R.string.activities_kind_manual_desc),
                checked = content.manualBurns,
                onChange = { onChange(content.copy(manualBurns = it)) },
            )
            ContentSwitchRow(
                title = stringResource(R.string.watch_rest_of_day),
                subtitle = stringResource(R.string.activities_kind_rest_desc),
                checked = content.restOfDay,
                onChange = { onChange(content.copy(restOfDay = it)) },
            )
        }
        Text(
            stringResource(R.string.activities_content_note),
            style = AvenType.caption,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AvenSpace.s4),
        )
    }
}

/** A family of the tracker: its name over what it holds, and its switch; the whole row toggles. */
@Composable
private fun ContentSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    AvenListRow(
        title = title,
        subtitle = subtitle,
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        trailing = { AvenSwitch(checked = checked, onCheckedChange = null) },
    )
}
