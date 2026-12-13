package app.chompass.services

import app.chompass.AppContainer
import app.chompass.data.MealReminderDefaults
import app.chompass.data.mealReminderMinutes
import app.chompass.data.mealRemindersEnabled
import app.chompass.models.FoodEntry
import app.chompass.models.MealType
import kotlinx.coroutines.flow.first

/**
 * Meal reminders (breakfast, lunch, snack, dinner): a daily alarm per meal at
 * its own clock time, posted only when nothing is logged for that meal yet
 * today. Every caller (app start, Settings re-sync, boot, the fire itself)
 * re-derives the alarms from live prefs, like [WaterReminderPlanner].
 */
object MealReminderPlanner {
    /** Arms every meal's alarm when the reminders are on, else cancels them all. */
    suspend fun rearm(container: AppContainer) {
        if (!active(container)) {
            cancelAll(container.notifications)
            return
        }
        MealReminderDefaults.MEALS.forEach { arm(container, it) }
    }

    /** After a fire: arm this meal again for tomorrow, or drop it when switched off. */
    suspend fun rearmMeal(container: AppContainer, meal: MealType) {
        if (active(container)) arm(container, meal) else container.notifications.cancelMealReminder(meal)
    }

    fun cancelAll(notifications: NotificationService) {
        MealReminderDefaults.MEALS.forEach { notifications.cancelMealReminder(it) }
    }

    private suspend fun active(container: AppContainer): Boolean =
        container.prefs.notificationsEnabled.first() &&
            container.notifications.canPostNotifications() &&
            container.prefs.mealRemindersEnabled.first()

    private suspend fun arm(container: AppContainer, meal: MealType) {
        val minutes = container.prefs.mealReminderMinutes(meal).first()
        container.notifications.scheduleMealReminder(meal, minutes / 60, minutes % 60)
    }
}

/**
 * Pure gate for a meal reminder: post unless the day is marked untracked or a
 * logged (not just planned) entry already sits in [meal] today.
 */
fun shouldNotifyMeal(todayEntries: List<FoodEntry>, meal: MealType, todayUntracked: Boolean = false): Boolean =
    !todayUntracked && todayEntries.none { !it.planned && it.mealType == meal.id }
