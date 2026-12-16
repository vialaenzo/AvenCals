package app.chompass.models

import kotlinx.serialization.Serializable

/**
 * « Bilan » (AvenCals): the weekly review shown on the Bilan tab, frozen once computed so an old
 * review never moves when data changes later (and Health Connect only keeps ~30 days).
 *
 * It covers the week Monday–Sunday **before** [monday], plus that Monday's weigh-in and photo:
 * the user weighs once a week, around Monday, so the body figures compare Monday to Monday. The
 * scale often lands on the Tuesday: the weigh-in of a Monday is the first one from that Monday to
 * the Wednesday after (else the latest of the week before), see [WeeklyReviewCalculator.mondayReading].
 * Every figure is nullable: what was not recorded (or what Zepp does not write) is hidden.
 * The same snapshot is synced (sync 1.8) and the PWA shows it as is, so the [summary] lines are
 * stored already localized in the app language.
 */
@Serializable
data class WeeklyReview(
    /** The Monday the review belongs to (YYYY-MM-DD). */
    val monday: String,
    /** First and last day of the reviewed week (the Monday and Sunday before [monday]). */
    val weekStart: String,
    val weekEnd: String,
    /** When it was computed (UTC instant); a review computed on its Monday or earlier is refreshed once more. */
    val computedAt: String,
    /** Rules the review was computed with; an older one is recomputed while within the backfill. */
    val version: Int = 1,
    /** Up to three ready-to-read lines (« −0,6 kg, un peu plus vite que le rythme visé »). */
    val summary: List<String> = emptyList(),
    val body: ReviewBody = ReviewBody(),
    val food: ReviewFood = ReviewFood(),
    val activity: ReviewActivity = ReviewActivity(),
    val recovery: ReviewRecovery = ReviewRecovery(),
    val goals: ReviewGoals = ReviewGoals(),
    /** The seven days of the week, Monday first, for the day-by-day bars (version 3 on; empty before). */
    val days: List<ReviewWeekDay> = emptyList(),
)

/** One day of the reviewed week: what was eaten against that day's target, and the steps. */
@Serializable
data class ReviewWeekDay(
    val date: String,
    /** Calories logged that day; null when nothing was logged. */
    val kcal: Int? = null,
    /** Calorie target in effect that day, when known. */
    val targetKcal: Int? = null,
    /** Marked « not tracked » (nothing logged on purpose). */
    val untracked: Boolean = false,
    val steps: Int? = null,
)

/** Weigh-in of [WeeklyReview.monday] against the Monday before and four weeks before. */
@Serializable
data class ReviewBody(
    val weightKg: Double? = null,
    /** Day of the weigh-in used (the Monday, or the latest day of the week before when skipped). */
    val weightDate: String? = null,
    val previousWeightKg: Double? = null,
    val fourWeeksWeightKg: Double? = null,
    val goalWeightKg: Double? = null,
    /** First weigh-in ever recorded (up to this one): the start of the goal bar. */
    val startWeightKg: Double? = null,
    /** Chosen pace, kg per week (negative to lose). */
    val targetWeeklyKg: Double? = null,
    /** Body fat as a percentage (18.3), this Monday and the one before. */
    val bodyFatPct: Double? = null,
    val previousBodyFatPct: Double? = null,
    val fatMassKg: Double? = null,
    val previousFatMassKg: Double? = null,
    val leanMassKg: Double? = null,
    val previousLeanMassKg: Double? = null,
    /** True when [leanMassKg] comes from the scale, false when derived from weight and body fat. */
    val leanMassMeasured: Boolean = false,
    val bodyWaterKg: Double? = null,
    val boneMassKg: Double? = null,
    /** Basal metabolic rate AvenCals uses for the goals, and the scale's own estimate if written. */
    val bmrAppKcal: Int? = null,
    val bmrScaleKcal: Int? = null,
    /** Day of the progress photo of [WeeklyReview.monday], when one was taken. */
    val photoDate: String? = null,
)

/** One day of the week, for the highest / lowest day lines. */
@Serializable
data class ReviewDay(val date: String, val kcal: Int)

@Serializable
data class ReviewFood(
    /** Days with logged food, and days marked untracked, out of 7. */
    val daysLogged: Int = 0,
    val daysUntracked: Int = 0,
    /** Averages over the logged days. */
    val avgKcal: Int? = null,
    val avgTargetKcal: Int? = null,
    /** The same averages for the week before, for the change shown next to them. */
    val previousAvgKcal: Int? = null,
    val previousProteinAvgG: Int? = null,
    /** Logged days within ±10 % of that day's calorie target. */
    val daysInTarget: Int = 0,
    val proteinAvgG: Int? = null,
    val proteinTargetG: Int? = null,
    val proteinPerKg: Double? = null,
    val proteinDaysHit: Int = 0,
    val carbsAvgG: Int? = null,
    val carbsTargetG: Int? = null,
    val fatAvgG: Int? = null,
    val fatTargetG: Int? = null,
    val fiberAvgG: Double? = null,
    val highestDay: ReviewDay? = null,
    val lowestDay: ReviewDay? = null,
    /** Eaten minus total burned over the days having both (negative = deficit). */
    val energyBalanceKcal: Int? = null,
    /** [energyBalanceKcal] / 7 700 kcal per kg. */
    val theoreticalChangeKg: Double? = null,
    /** Only when the tracker is on. */
    val caffeineAvgMg: Int? = null,
    val nicotineAvgCount: Double? = null,
)

@Serializable
data class ReviewWorkouts(
    val count: Int = 0,
    val durationMin: Int = 0,
    val distanceM: Int = 0,
    val activeKcal: Int = 0,
    /** Runs only: distance-weighted average pace and the best session's pace, s/km. */
    val avgRunPaceSecPerKm: Int? = null,
    val bestRunPaceSecPerKm: Int? = null,
    /** Mean of the sessions' average heart rates. */
    val avgHeartRate: Int? = null,
    /** The same figures per workout type (WatchWorkout.TYPE_*), most sessions first. */
    val byType: List<ReviewWorkoutType> = emptyList(),
)

@Serializable
data class ReviewWorkoutType(
    val type: String,
    val count: Int = 0,
    val durationMin: Int = 0,
    val distanceM: Int = 0,
    val activeKcal: Int = 0,
    /** Distance-weighted average pace, s/km, for types with a distance (running, walking, hiking). */
    val avgPaceSecPerKm: Int? = null,
    val avgHeartRate: Int? = null,
)

@Serializable
data class ReviewActivity(
    val stepsAvg: Int? = null,
    val stepsTotal: Long? = null,
    val previousStepsAvg: Int? = null,
    val stepGoal: Int? = null,
    val daysOverStepGoal: Int = 0,
    val activeAvgKcal: Int? = null,
    val previousActiveAvgKcal: Int? = null,
    val workouts: ReviewWorkouts = ReviewWorkouts(),
    /** OpenGym sessions of the week, and the active kcal they added. */
    val openGymCount: Int = 0,
    val openGymKcal: Int = 0,
)

@Serializable
data class ReviewRecovery(
    val sleepAvgMin: Int? = null,
    val previousSleepAvgMin: Int? = null,
    /** Average bedtime / wake time, minutes after midnight (bedtime may exceed 1 440 past midnight). */
    val bedtimeAvgMin: Int? = null,
    val wakeAvgMin: Int? = null,
    val restingHrAvg: Int? = null,
    val previousRestingHrAvg: Int? = null,
)

@Serializable
data class ReviewGoals(
    /** Calorie target before / after this week's automatic adjustment (equal when unchanged). */
    val caloriesBefore: Int? = null,
    val caloriesAfter: Int? = null,
    /** Why it changed, or why it did not (localized). */
    val adjustmentReason: String? = null,
    val proteinG: Int? = null,
    val carbsG: Int? = null,
    val fatG: Int? = null,
    val streakDays: Int? = null,
)
