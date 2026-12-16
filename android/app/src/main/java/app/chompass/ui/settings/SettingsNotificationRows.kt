package app.chompass.ui.settings

import app.chompass.models.MealType
import app.chompass.data.MealReminderDefaults
import app.chompass.ui.icons.AvenIcons
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.ui.util.clockTimePattern
import app.chompass.ui.util.formatMinutesOfDay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun NotificationTypeRows(
    ui: SettingsUiState,
    vm: SettingsViewModel,
    onOpenSheet: (SettingsSheet) -> Unit,
    onOpenWater: () -> Unit,
    onOpenHealth: () -> Unit,
) {
    val context = LocalContext.current
    Text(
        stringResource(R.string.settings_notification_types),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
    ToggleRow(
        stringResource(R.string.settings_notif_food_reminders),
        ui.streakReminderEnabled,
        icon = AvenIcons.Outlined.LocalDining,
        onChange = vm::setStreakReminderEnabled
    )
    if (ui.streakReminderEnabled) {
        ReminderTimeRow(
            titleRes = R.string.settings_notif_weight_reminder_time,
            hour = ui.streakReminderHour,
            minute = ui.streakReminderMinute,
        ) { onOpenSheet(SettingsSheet.FOOD_REMINDER_TIME) }
    }
    SettingsDivider()
    // One reminder per meal, each at its own time; a meal that already has a
    // logged food stays quiet.
    ToggleRow(
        stringResource(R.string.settings_notif_meal_reminders),
        ui.mealRemindersEnabled,
        icon = AvenIcons.Outlined.Restaurant,
        description = stringResource(R.string.settings_notif_meal_reminders_desc),
        onChange = vm::setMealRemindersEnabled
    )
    if (ui.mealRemindersEnabled) {
        MealReminderDefaults.MEALS.forEach { meal ->
            val minutes = ui.mealReminderMinutes[meal] ?: MealReminderDefaults.minutes(meal)
            ReminderTimeRow(
                titleRes = meal.displayNameRes,
                hour = minutes / 60,
                minute = minutes % 60,
            ) { onOpenSheet(mealReminderSheet(meal)) }
        }
    }
    SettingsDivider()
    ToggleRow(
        stringResource(R.string.settings_notif_daily_summary),
        ui.dailySummaryEnabled,
        icon = AvenIcons.Outlined.GraphicEq,
        onChange = vm::setDailySummaryEnabled
    )
    if (ui.dailySummaryEnabled) {
        ReminderTimeRow(
            titleRes = R.string.settings_notif_daily_summary_time,
            hour = ui.dailySummaryHour,
            minute = ui.dailySummaryMinute,
        ) { onOpenSheet(SettingsSheet.DAILY_SUMMARY_TIME) }
    }
    if (ui.dailySummaryEnabled &&
        ui.healthConnectEnabled &&
        ui.healthBackgroundReadAvailable &&
        !ui.healthBackgroundReadGranted
    ) {
        Text(
            stringResource(
                R.string.settings_notif_daily_summary_needs_hc_background,
                stringResource(R.string.settings_group_data),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                .clickable(onClick = onOpenHealth),
        )
    }
    SettingsDivider()
    ToggleRow(
        stringResource(R.string.settings_notif_ongoing),
        ui.ongoingSummaryEnabled,
        icon = AvenIcons.Outlined.NotificationsActive,
        description = stringResource(R.string.notif_channel_ongoing_desc),
        onChange = vm::setOngoingSummaryEnabled
    )
    SettingsDivider()
    // « Bilan du lundi » (AvenCals): weight, body fat and photo share one Monday
    // notification at one time; each toggle says whether the check-in asks for it.
    ToggleRow(
        stringResource(R.string.settings_notif_weight_reminder),
        ui.weightReminderEnabled,
        icon = AvenIcons.Outlined.MonitorWeight,
        description = stringResource(R.string.settings_notif_checkin_item_desc),
        onChange = vm::setWeightReminderEnabled
    )
    SettingsDivider()
    ToggleRow(
        stringResource(R.string.settings_notif_body_fat_reminder),
        ui.bodyFatReminderEnabled,
        icon = AvenIcons.Outlined.Percent,
        description = stringResource(R.string.settings_notif_checkin_item_desc),
        onChange = vm::setBodyFatReminderEnabled
    )
    SettingsDivider()
    ToggleRow(
        stringResource(R.string.settings_notif_progress_photo),
        ui.progressPhotoReminderEnabled,
        icon = AvenIcons.Outlined.PhotoCamera,
        description = stringResource(R.string.settings_notif_checkin_item_desc),
        onChange = vm::setProgressPhotoReminderEnabled
    )
    if (ui.weightReminderEnabled || ui.bodyFatReminderEnabled || ui.progressPhotoReminderEnabled) {
        ReminderTimeRow(
            titleRes = R.string.settings_notif_checkin_time,
            hour = ui.progressPhotoReminderMinutes / 60,
            minute = ui.progressPhotoReminderMinutes % 60,
        ) { onOpenSheet(SettingsSheet.PROGRESS_PHOTO_REMINDER_TIME) }
        // AvenCals: without background reads a scale weigh-in is only imported when the app
        // opens, so the check-in could ask for a weight the scale already sent.
        if ((ui.weightReminderEnabled || ui.bodyFatReminderEnabled) && ui.healthConnectEnabled &&
            !ui.healthBackgroundSyncEnabled
        ) {
            SettingFootnote(stringResource(R.string.settings_notif_checkin_background_hint))
        }
    }
    SettingsDivider()
    // Always visible: when water tracking is off this is disabled with a link to
    // the Water screen instead of being hidden (cross-link rule: never hide a
    // dependency — disable it and point at its owner).
    ToggleRow(
        stringResource(R.string.settings_notif_water_reminder),
        ui.waterTrackingEnabled && ui.waterReminderEnabled,
        icon = AvenIcons.Outlined.WaterDrop,
        enabled = ui.waterTrackingEnabled,
        onChange = vm::setWaterReminderEnabled,
    )
    if (!ui.waterTrackingEnabled) {
        Text(
            stringResource(R.string.settings_needs_water_tracking),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                .clickable(onClick = onOpenWater),
        )
    }
    SettingsDivider()
    if (ui.waterReminderEnabled) {
        SettingRow(
            stringResource(R.string.settings_water_drinking_window),
            drinkingWindowSummary(ui, context),
            icon = AvenIcons.Outlined.Schedule,
        ) { onOpenSheet(SettingsSheet.WATER_REMINDER_PLAN) }
        SettingsDivider()
    }
    ToggleRow(
        stringResource(R.string.settings_notif_goal_alerts),
        ui.goalReachedNotificationsEnabled,
        icon = AvenIcons.Outlined.TrackChanges,
        onChange = vm::setGoalReachedNotificationsEnabled
    )
    SettingsDivider()
    ToggleRow(
        stringResource(R.string.settings_notif_app_updates),
        ui.appUpdateNotificationsEnabled,
        icon = AvenIcons.Outlined.SystemUpdate,
        onChange = vm::setAppUpdateNotificationsEnabled
    )
    val waterReminderEffective = ui.waterTrackingEnabled && ui.waterReminderEnabled
    val noneSelected = !ui.streakReminderEnabled &&
        !ui.mealRemindersEnabled &&
        !ui.progressPhotoReminderEnabled &&
        !ui.dailySummaryEnabled &&
        !ui.ongoingSummaryEnabled &&
        !ui.weightReminderEnabled &&
        !ui.bodyFatReminderEnabled &&
        !waterReminderEffective &&
        !ui.goalReachedNotificationsEnabled &&
        !ui.appUpdateNotificationsEnabled
    if (noneSelected) {
        SettingFootnote(stringResource(R.string.settings_notif_none_selected))
    }
}

/** The time sheet that edits [meal]'s reminder. */
internal fun mealReminderSheet(meal: MealType): SettingsSheet = when (meal) {
    MealType.BREAKFAST -> SettingsSheet.MEAL_REMINDER_BREAKFAST
    MealType.LUNCH -> SettingsSheet.MEAL_REMINDER_LUNCH
    MealType.SNACK -> SettingsSheet.MEAL_REMINDER_SNACK
    MealType.DINNER, MealType.OTHER -> SettingsSheet.MEAL_REMINDER_DINNER
}

@Composable
private fun drinkingWindowSummary(ui: SettingsUiState, context: android.content.Context): String {
    fun fmt(minutes: Int): String = formatMinutesOfDay(context, minutes)
    return stringResource(
        R.string.settings_water_drinking_window_summary,
        fmt(ui.waterAwakeStartMinutes),
        fmt(ui.waterAwakeEndMinutes),
    )
}

@Composable
private fun ReminderTimeRow(
    @StringRes titleRes: Int,
    hour: Int,
    minute: Int,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val time = remember(hour, minute, context) {
        DateTimeFormatter.ofPattern(clockTimePattern(context), Locale.getDefault())
            .format(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
    }
    SettingRow(
        stringResource(titleRes),
        time,
        icon = AvenIcons.Outlined.Schedule,
    ) { onClick() }
}
