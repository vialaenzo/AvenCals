package app.chompass.data

import androidx.datastore.preferences.core.Preferences
import app.chompass.models.MealType
import kotlinx.coroutines.flow.Flow

/**
 * Meal reminders: one switch (off by default) and a clock time per meal, kept
 * as minutes of the day. A reminder only posts when nothing is logged for its
 * meal yet (see app.chompass.services.MealReminderPlanner).
 */
object MealReminderDefaults {
    /** The meals that get a reminder, in the order of the day. */
    val MEALS: List<MealType> = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.SNACK, MealType.DINNER)

    /** 10:00, 13:00, 17:00, 21:00. */
    fun minutes(meal: MealType): Int = when (meal) {
        MealType.BREAKFAST -> 10 * 60
        MealType.LUNCH -> 13 * 60
        MealType.SNACK -> 17 * 60
        MealType.DINNER -> 21 * 60
        MealType.OTHER -> 12 * 60
    }
}

internal fun mealReminderKey(meal: MealType): Preferences.Key<Int> = when (meal) {
    MealType.BREAKFAST -> Keys.MEAL_REMINDER_BREAKFAST_MINUTES
    MealType.LUNCH -> Keys.MEAL_REMINDER_LUNCH_MINUTES
    MealType.SNACK -> Keys.MEAL_REMINDER_SNACK_MINUTES
    MealType.DINNER, MealType.OTHER -> Keys.MEAL_REMINDER_DINNER_MINUTES
}

val PreferencesStore.mealRemindersEnabled: Flow<Boolean>
    get() = boolPref(Keys.MEAL_REMINDERS_ENABLED, false)

suspend fun PreferencesStore.setMealRemindersEnabled(v: Boolean) =
    setBoolPref(Keys.MEAL_REMINDERS_ENABLED, v)

fun PreferencesStore.mealReminderMinutes(meal: MealType): Flow<Int> =
    intPref(mealReminderKey(meal), MealReminderDefaults.minutes(meal))

suspend fun PreferencesStore.setMealReminderMinutes(meal: MealType, minutes: Int) =
    setIntPref(mealReminderKey(meal), minutes.coerceIn(0, 24 * 60 - 1))
