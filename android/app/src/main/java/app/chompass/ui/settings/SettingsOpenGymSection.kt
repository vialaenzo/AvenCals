package app.chompass.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.data.OpenGymRepository
import app.chompass.services.opengym.OpenGymClient
import app.chompass.ui.components.AvenBubble
import app.chompass.ui.components.avenTextFieldColors
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.theme.AvenType
import kotlinx.coroutines.launch

/** Connection test result shown under the OpenGym rows. */
internal sealed interface OpenGymStatus {
    object Idle : OpenGymStatus
    object Busy : OpenGymStatus
    data class Ok(val account: OpenGymClient.Account) : OpenGymStatus
    data class Failed(val failure: OpenGymClient.Failure) : OpenGymStatus
}

/**
 * Settings › Health data › OpenGym: server address + scoped token (tested before
 * they are saved), then the choices that drive the workout card and the weigh-in
 * push. Self-contained: reads and writes [OpenGymRepository] directly.
 */
@Composable
internal fun SettingsOpenGymSection(container: AppContainer) {
    val repo = container.openGymRepository
    val workouts = container.openGymWorkoutRepository
    val settings by repo.settings.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<OpenGymStatus>(OpenGymStatus.Idle) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var urlField by rememberSaveable { mutableStateOf("") }
    var tokenField by rememberSaveable { mutableStateOf("") }

    val current = settings ?: return
    val connected = current.connected

    // Re-check a saved connection each time the screen opens: a revoked token or an
    // unreachable server shows here instead of failing silently on the home screen.
    LaunchedEffect(connected) {
        if (!connected) return@LaunchedEffect
        status = OpenGymStatus.Busy
        status = runCatching { repo.account() }.fold(
            onSuccess = { it?.let(OpenGymStatus::Ok) ?: OpenGymStatus.Idle },
            onFailure = { OpenGymStatus.Failed(it as? OpenGymClient.Failure ?: OpenGymClient.Failure.Unreachable(it)) },
        )
    }

    fun connect() {
        status = OpenGymStatus.Busy
        scope.launch {
            status = runCatching { repo.connect(urlField, tokenField) }.fold(
                onSuccess = {
                    editing = false
                    tokenField = ""
                    // Read the workouts at once: the Home card is there on return.
                    scope.launch { workouts.refresh(force = true) }
                    OpenGymStatus.Ok(it)
                },
                onFailure = { OpenGymStatus.Failed(it as? OpenGymClient.Failure ?: OpenGymClient.Failure.Unreachable(it)) },
            )
        }
    }

    OpenGymSectionContent(
        settings = current,
        status = status,
        editing = editing,
        urlField = urlField,
        tokenField = tokenField,
        onUrlChange = { urlField = it },
        onTokenChange = { tokenField = it },
        onConnect = ::connect,
        onStartEdit = {
            urlField = current.baseUrl
            tokenField = ""
            editing = true
        },
        onCancelEdit = { editing = false },
        onDisconnect = {
            scope.launch {
                repo.disconnect()
                status = OpenGymStatus.Idle
            }
        },
        onDetectChange = { v ->
            scope.launch {
                repo.setDetectWorkouts(v)
                if (v) workouts.refresh(force = true)
            }
        },
        // A new percentage also moves the burns already added for yesterday and
        // today (unless their total was typed).
        onPercentChange = { v ->
            scope.launch {
                repo.setLowEstimatePercent(v)
                workouts.recalculateAdded()
            }
        },
        onSendWeightsChange = { v ->
            scope.launch {
                repo.setSendWeights(v)
                if (v) {
                    workouts.resetWeightWriteDenied()
                    workouts.refresh(force = true)
                }
            }
        },
    )
}

/** Stateless body of [SettingsOpenGymSection] (rendered on its own in tests). */
@Composable
internal fun OpenGymSectionContent(
    settings: OpenGymRepository.Settings,
    status: OpenGymStatus,
    editing: Boolean,
    urlField: String,
    tokenField: String,
    onUrlChange: (String) -> Unit,
    onTokenChange: (String) -> Unit,
    onConnect: () -> Unit,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onDisconnect: () -> Unit,
    onDetectChange: (Boolean) -> Unit,
    onPercentChange: (Int) -> Unit,
    onSendWeightsChange: (Boolean) -> Unit,
) {
    val current = settings
    val connected = current.connected
    val showForm = !connected || editing
    val account = (status as? OpenGymStatus.Ok)?.account
    SectionCard(title = stringResource(R.string.settings_opengym_title)) {
        Text(
            stringResource(R.string.settings_opengym_blurb),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        )
        if (showForm) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = urlField,
                    onValueChange = onUrlChange,
                    label = { Text(stringResource(R.string.settings_opengym_url)) },
                    placeholder = { Text(stringResource(R.string.settings_opengym_url_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                    colors = avenTextFieldColors(),
                )
                OutlinedTextField(
                    value = tokenField,
                    onValueChange = onTokenChange,
                    label = { Text(stringResource(R.string.settings_opengym_token)) },
                    placeholder = { Text(OpenGymClient.TOKEN_PREFIX + "…") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    colors = avenTextFieldColors(),
                )
                Text(
                    stringResource(R.string.settings_opengym_token_help),
                    style = AvenType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val busy = status == OpenGymStatus.Busy
            val canConnect = !busy && urlField.isNotBlank() && tokenField.isNotBlank()
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canConnect, onClick = onConnect)
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvenBubble(icon = AvenIcons.Outlined.Link)
                Spacer(Modifier.width(SettingsIconGap))
                Text(
                    stringResource(if (busy) R.string.settings_opengym_connecting else R.string.settings_opengym_connect),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (canConnect || busy) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                )
            }
        } else {
            SettingRow(
                label = stringResource(R.string.settings_opengym_server),
                value = current.baseUrl.substringAfter("://"),
                icon = AvenIcons.Outlined.FitnessCenter,
                onClick = onStartEdit,
            )
        }
        OpenGymStatusLine(status, connected)
        // The choices only mean something once a server is linked: hidden until then.
        if (!connected) return@SectionCard
        SettingsDivider()
        SettingRow(
            label = stringResource(if (editing) R.string.action_cancel else R.string.settings_opengym_disconnect),
            value = "",
            onClick = if (editing) onCancelEdit else onDisconnect,
        )
        SettingsDivider()
        ToggleRow(
            label = stringResource(R.string.settings_opengym_detect),
            checked = current.detectWorkouts,
            description = stringResource(R.string.settings_opengym_detect_desc),
            onChange = onDetectChange,
        )
        SettingsDivider()
        LowEstimateRow(
            percent = current.lowEstimatePercent,
            enabled = true,
            onChange = onPercentChange,
        )
        SettingsDivider()
        ToggleRow(
            label = stringResource(R.string.settings_opengym_send_weights),
            checked = current.sendWeights,
            description = stringResource(
                if (account != null && !account.canWriteBodyweight) R.string.settings_opengym_send_weights_no_scope
                else R.string.settings_opengym_send_weights_desc,
            ),
            onChange = onSendWeightsChange,
        )
        SettingFootnote(stringResource(R.string.settings_opengym_weight_footnote))
    }
}

@Composable
private fun OpenGymStatusLine(status: OpenGymStatus, connected: Boolean) {
    val context = LocalContext.current
    val (text, isError) = when (status) {
        OpenGymStatus.Idle -> return
        OpenGymStatus.Busy -> if (connected) stringResource(R.string.settings_opengym_checking) to false else return
        is OpenGymStatus.Ok -> {
            val a = status.account
            if (!a.canReadWorkouts) {
                stringResource(R.string.settings_opengym_error_no_workouts) to true
            } else {
                val who = if (a.profileName.isBlank()) stringResource(R.string.settings_opengym_connected)
                else stringResource(R.string.settings_opengym_connected_profile, a.profileName)
                val scopes = stringResource(
                    R.string.settings_opengym_scopes,
                    levelLabel(context, a.workouts),
                    levelLabel(context, a.bodyweight),
                )
                "$who · $scopes" to false
            }
        }
        is OpenGymStatus.Failed -> failureText(context, status.failure) to true
    }
    Text(
        text,
        style = AvenType.caption,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun LowEstimateRow(percent: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.settings_opengym_low_estimate),
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
            )
            Text(
                stringResource(R.string.settings_opengym_low_estimate_desc),
                style = AvenType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            val canDown = enabled && percent > OpenGymRepository.MIN_LOW_ESTIMATE_PERCENT
            val canUp = enabled && percent < OpenGymRepository.MAX_LOW_ESTIMATE_PERCENT
            IconButton(onClick = { onChange(percent - OpenGymRepository.LOW_ESTIMATE_STEP) }, enabled = canDown) {
                Icon(AvenIcons.Filled.Remove, contentDescription = stringResource(R.string.cd_decrease))
            }
            Text(
                stringResource(R.string.settings_opengym_percent, percent),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                modifier = Modifier.widthIn(min = 52.dp),
            )
            IconButton(onClick = { onChange(percent + OpenGymRepository.LOW_ESTIMATE_STEP) }, enabled = canUp) {
                Icon(AvenIcons.Filled.Add, contentDescription = stringResource(R.string.cd_increase))
            }
        }
    }
}

private fun levelLabel(context: android.content.Context, level: OpenGymClient.Level): String =
    context.getString(
        when (level) {
            OpenGymClient.Level.OFF -> R.string.settings_opengym_level_off
            OpenGymClient.Level.VIEW -> R.string.settings_opengym_level_view
            OpenGymClient.Level.APPLY -> R.string.settings_opengym_level_apply
        },
    )

internal fun failureText(context: android.content.Context, failure: OpenGymClient.Failure): String = when (failure) {
    OpenGymClient.Failure.TokenRejected -> context.getString(R.string.settings_opengym_error_token)
    is OpenGymClient.Failure.Unreachable -> context.getString(R.string.settings_opengym_error_unreachable)
    OpenGymClient.Failure.InsecureHttp -> context.getString(R.string.ai_error_insecure_http_blocked)
    OpenGymClient.Failure.RateLimited -> context.getString(R.string.settings_opengym_error_rate)
    is OpenGymClient.Failure.Server -> context.getString(R.string.settings_opengym_error_server, failure.status)
    is OpenGymClient.Failure.Conflict -> context.getString(R.string.settings_opengym_error_server, 409)
}
