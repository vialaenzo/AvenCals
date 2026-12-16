package app.chompass.services.review

import app.chompass.models.BodyCompositionEntry
import app.chompass.models.BodyFatEntry
import app.chompass.models.CaffeineEntry
import app.chompass.models.DayTargets
import app.chompass.models.FoodEntry
import app.chompass.models.HealthActivityDay
import app.chompass.models.ManualActiveEntry
import app.chompass.models.NicotineEntry
import app.chompass.models.ReviewActivity
import app.chompass.models.ReviewBody
import app.chompass.models.ReviewDay
import app.chompass.models.ReviewFood
import app.chompass.models.ReviewGoals
import app.chompass.models.ReviewRecovery
import app.chompass.models.ReviewWeekDay
import app.chompass.models.ReviewWorkoutType
import app.chompass.models.ReviewWorkouts
import app.chompass.models.UserProfile
import app.chompass.models.WatchWorkout
import app.chompass.models.WeeklyReview
import app.chompass.models.WeightEntry
import app.chompass.models.WeightGoal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/** One night of sleep from Health Connect: the main session's bounds. */
data class SleepSpan(val start: Instant, val end: Instant)

/** One day of Health Connect recovery signals (sleep minutes, resting heart rate). */
data class RecoveryDay(val date: LocalDate, val sleepMinutes: Int?, val restingHr: Int?)

/** The automatic goal change closest to the review, when it happened that Monday or during the week. */
data class GoalChange(val atMillis: Long, val caloriesBefore: Int, val caloriesAfter: Int, val reason: String?)

/**
 * Everything one review reads. Lists may hold more than the week (whole stores): the
 * calculator picks its own windows. Health Connect lists are empty when nothing was read.
 */
data class WeeklyReviewInput(
    val monday: LocalDate,
    val zone: ZoneId,
    val now: Instant,
    val profile: UserProfile?,
    val weights: List<WeightEntry> = emptyList(),
    val bodyFats: List<BodyFatEntry> = emptyList(),
    val compositions: List<BodyCompositionEntry> = emptyList(),
    /** Newest basal metabolic rate the scale wrote to Health Connect around the Monday, kcal/day. */
    val bmrScaleKcal: Int? = null,
    val photoDate: LocalDate? = null,
    /** Logged (not planned) food entries. */
    val food: List<FoodEntry> = emptyList(),
    val untrackedDays: Set<LocalDate> = emptySet(),
    /** Calorie and macro targets in effect on a day (goal journal), null when unknown. */
    val targetsFor: (LocalDate) -> DayTargets? = { null },
    val activityDays: List<HealthActivityDay> = emptyList(),
    /** Step goal when the steps tracker is on, else null. */
    val stepGoal: Int? = null,
    val manualActive: List<ManualActiveEntry> = emptyList(),
    val recovery: List<RecoveryDay> = emptyList(),
    val sleep: List<SleepSpan> = emptyList(),
    val caffeine: List<CaffeineEntry> = emptyList(),
    val nicotine: List<NicotineEntry> = emptyList(),
    val goalChange: GoalChange? = null,
    val streakDays: Int? = null,
)

/** The localized sentences of a review; Android string resources in the app, plain text in tests. */
interface WeeklyReviewWriter {
    /** « −0,6 kg depuis lundi dernier » + pace comparison ([paceDiff] < 0 slower, > 0 faster, 0 on pace, null no pace). */
    fun weightLine(deltaKg: Double, paceDiff: Int?): String
    fun caloriesLine(avgKcal: Int, daysInTarget: Int, daysLogged: Int): String
    fun proteinLine(avgG: Int, daysHit: Int, daysLogged: Int): String
    fun stepsLine(avgSteps: Int, deltaSteps: Int?): String
    fun sleepLine(avgMinutes: Int): String
}

object WeeklyReviewCalculator {
    /** Energy in one kilogram of body weight change, the app's usual rule of thumb. */
    const val KCAL_PER_KG = 7_700.0

    /** A logged day within this share of its calorie target counts as « in target ». */
    const val TARGET_TOLERANCE = 0.10

    fun compute(input: WeeklyReviewInput, writer: WeeklyReviewWriter): WeeklyReview {
        val monday = input.monday
        val weekStart = monday.minusDays(7)
        val weekEnd = monday.minusDays(1)
        val days = (0L until 7L).map { weekStart.plusDays(it) }
        val body = body(input)
        val food = food(input, days)
        val activity = activity(input, days)
        val recovery = recovery(input, days)
        val goals = goals(input)
        val review = WeeklyReview(
            monday = monday.toString(),
            weekStart = weekStart.toString(),
            weekEnd = weekEnd.toString(),
            computedAt = input.now.toString(),
            version = VERSION,
            body = body,
            food = food,
            activity = activity,
            recovery = recovery,
            goals = goals,
            days = weekDays(input, days),
        )
        return review.copy(summary = summary(review, writer))
    }

    // -- Body: Monday to Monday ------------------------------------------------------------

    /**
     * Version of these rules, stored in each review ([WeeklyReview.version]). 2: Monday–Wednesday
     * weigh-in. 3: day-by-day [WeeklyReview.days], week-before food averages, start weight,
     * workouts per type.
     */
    const val VERSION = 3

    /** Days after the Monday still counted as its weigh-in (the scale often lands on the Tuesday). */
    const val WEIGH_IN_DAYS_AFTER = 2L

    /**
     * The reading of [monday]: the first one from the Monday to the Wednesday after, else the
     * latest of the six days before the Monday (a weigh-in skipped that week).
     */
    fun <T> mondayReading(items: List<T>, monday: LocalDate, zone: ZoneId, at: (T) -> Instant): T? {
        fun start(d: LocalDate) = d.atStartOfDay(zone).toInstant()
        fun inRange(t: Instant, from: LocalDate, toExclusive: LocalDate) = !t.isBefore(start(from)) && t.isBefore(start(toExclusive))
        return items.filter { inRange(at(it), monday, monday.plusDays(WEIGH_IN_DAYS_AFTER + 1)) }.minByOrNull(at)
            ?: items.filter { inRange(at(it), monday.minusDays(6), monday) }.maxByOrNull(at)
    }

    /** Same rule for a day-only value (the progress photo). */
    fun mondayDay(days: List<LocalDate>, monday: LocalDate): LocalDate? =
        days.filter { !it.isBefore(monday) && !it.isAfter(monday.plusDays(WEIGH_IN_DAYS_AFTER)) }.minOrNull()
            ?: days.filter { !it.isBefore(monday.minusDays(6)) && it.isBefore(monday) }.maxOrNull()

    private fun body(input: WeeklyReviewInput): ReviewBody {
        val zone = input.zone
        val m = input.monday
        fun weightAt(day: LocalDate) = mondayReading(input.weights, day, zone) { it.date }
        fun fatAt(day: LocalDate) = mondayReading(input.bodyFats, day, zone) { it.date }
        fun compAt(day: LocalDate, pick: (BodyCompositionEntry) -> Double?) =
            mondayReading(input.compositions.filter { pick(it) != null }, day, zone) { it.date }?.let(pick)

        val weight = weightAt(m)
        val previous = weightAt(m.minusDays(7))
        val fourWeeks = weightAt(m.minusDays(28))
        val lastDay = m.plusDays(WEIGH_IN_DAYS_AFTER + 1).atStartOfDay(zone).toInstant()
        val start = input.weights.filter { it.date.isBefore(lastDay) }.minByOrNull { it.date }
        val fat = fatAt(m)?.bodyFatFraction
        val previousFat = fatAt(m.minusDays(7))?.bodyFatFraction
        val measuredLean = compAt(m) { it.leanMassKg }
        val previousMeasuredLean = compAt(m.minusDays(7)) { it.leanMassKg }
        val kg = weight?.weightKg
        val previousKg = previous?.weightKg
        val fatMass = if (kg != null && fat != null) kg * fat else null
        val previousFatMass = if (previousKg != null && previousFat != null) previousKg * previousFat else null
        val lean = measuredLean ?: fatMass?.let { kg!! - it }
        val previousLean = previousMeasuredLean ?: previousFatMass?.let { previousKg!! - it }
        val profile = input.profile
        val bmrApp = profile?.let { p ->
            p.copy(
                weightKg = kg ?: p.weightKg,
                bodyFatPercentage = fat ?: p.bodyFatPercentage,
            ).bmr.roundToInt().takeIf { it > 0 }
        }
        return ReviewBody(
            weightKg = kg?.round(2),
            weightDate = weight?.date?.atZone(zone)?.toLocalDate()?.toString(),
            previousWeightKg = previousKg?.round(2),
            fourWeeksWeightKg = fourWeeks?.weightKg?.round(2),
            goalWeightKg = profile?.goalWeightKg,
            startWeightKg = start?.weightKg?.round(2),
            targetWeeklyKg = profile?.let(::signedWeeklyKg),
            bodyFatPct = fat?.let { (it * 100).round(1) },
            previousBodyFatPct = previousFat?.let { (it * 100).round(1) },
            fatMassKg = fatMass?.round(2),
            previousFatMassKg = previousFatMass?.round(2),
            leanMassKg = lean?.round(2),
            previousLeanMassKg = previousLean?.round(2),
            leanMassMeasured = measuredLean != null,
            bodyWaterKg = compAt(m) { it.totalBodyWaterKg }?.round(2),
            boneMassKg = compAt(m) { it.boneMassKg }?.round(2),
            bmrAppKcal = bmrApp,
            bmrScaleKcal = input.bmrScaleKcal?.takeIf { it > 0 },
            photoDate = input.photoDate?.toString(),
        )
    }

    /** Chosen pace in kg per week, negative to lose; 0 to maintain. */
    fun signedWeeklyKg(profile: UserProfile): Double = when (profile.goal) {
        WeightGoal.MAINTAIN -> 0.0
        WeightGoal.LOSE -> -(profile.weeklyChangeKg ?: 0.5)
        WeightGoal.GAIN -> profile.weeklyChangeKg ?: 0.5
    }

    // -- Food -----------------------------------------------------------------------------

    private fun loggedByDay(input: WeeklyReviewInput, days: List<LocalDate>): Map<LocalDate, List<FoodEntry>> {
        val week = days.toSet()
        return input.food.filter { !it.planned }
            .groupBy { it.timestamp.atZone(input.zone).toLocalDate() }
            .filterKeys { it in week }
    }

    /** The seven days for the bars: calories against that day's target, untracked mark, steps. */
    private fun weekDays(input: WeeklyReviewInput, days: List<LocalDate>): List<ReviewWeekDay> {
        val byDay = loggedByDay(input, days)
        val steps = input.activityDays.associate { it.date to it.steps }
        return days.map { d ->
            val logged = byDay[d]
            ReviewWeekDay(
                date = d.toString(),
                kcal = logged?.sumOf { it.calories },
                targetKcal = input.targetsFor(d)?.calories?.takeIf { it > 0 },
                untracked = logged == null && d in input.untrackedDays,
                steps = steps[d.toString()]?.toInt(),
            )
        }
    }

    private fun food(input: WeeklyReviewInput, days: List<LocalDate>): ReviewFood {
        val zone = input.zone
        val week = days.toSet()
        val byDay = loggedByDay(input, days)
        val before = loggedByDay(input, days.map { it.minusDays(7) })
        val previousKcal = before.values.takeIf { it.isNotEmpty() }?.let { l -> (l.sumOf { d -> d.sumOf { it.calories } } / l.size.toDouble()).roundToInt() }
        val previousProtein = before.values.takeIf { it.isNotEmpty() }?.let { l -> (l.sumOf { d -> d.sumOf { it.protein } } / l.size).roundToInt() }
        val logged = days.filter { it in byDay }
        val untracked = days.count { it in input.untrackedDays && it !in byDay }
        if (logged.isEmpty()) {
            return ReviewFood(daysUntracked = untracked, previousAvgKcal = previousKcal, previousProteinAvgG = previousProtein, caffeineAvgMg = caffeineAvg(input, week), nicotineAvgCount = nicotineAvg(input, week))
        }
        val kcal = logged.associateWith { d -> byDay.getValue(d).sumOf { it.calories } }
        val protein = logged.associateWith { d -> byDay.getValue(d).sumOf { it.protein } }
        val targets = logged.associateWith { input.targetsFor(it)?.takeIf { t -> t.calories > 0 } }
        val withTarget = logged.filter { targets[it] != null }
        val inTarget = withTarget.count { d ->
            val t = targets.getValue(d)!!.calories
            abs(kcal.getValue(d) - t) <= t * TARGET_TOLERANCE
        }
        val proteinHit = logged.count { d ->
            val t = targets[d]?.proteinG ?: return@count false
            t > 0 && protein.getValue(d) >= t
        }
        val n = logged.size.toDouble()
        val avgProtein = protein.values.sum() / n
        val weight = mondayReading(input.weights, input.monday, zone) { it.date }?.weightKg ?: input.profile?.weightKg
        val totals = input.activityDays.associate { it.date to it.totalKcal }
        val balanceDays = logged.filter { (totals[it.toString()] ?: 0) > 0 }
        val balance = if (balanceDays.isEmpty()) null else balanceDays.sumOf { kcal.getValue(it) - totals.getValue(it.toString())!! }
        val fiberDays = logged.filter { d -> byDay.getValue(d).any { it.fiber != null } }
        val highest = logged.maxBy { kcal.getValue(it) }
        val lowest = logged.minBy { kcal.getValue(it) }
        return ReviewFood(
            daysLogged = logged.size,
            daysUntracked = untracked,
            avgKcal = (kcal.values.sum() / n).roundToInt(),
            avgTargetKcal = withTarget.takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { targets.getValue(it)!!.calories } / l.size },
            previousAvgKcal = previousKcal,
            previousProteinAvgG = previousProtein,
            daysInTarget = inTarget,
            proteinAvgG = avgProtein.roundToInt(),
            proteinTargetG = withTarget.takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { targets.getValue(it)!!.proteinG } / l.size },
            proteinPerKg = weight?.takeIf { it > 0 }?.let { (avgProtein / it).round(2) },
            proteinDaysHit = proteinHit,
            carbsAvgG = (logged.sumOf { d -> byDay.getValue(d).sumOf { it.carbs } } / n).roundToInt(),
            carbsTargetG = withTarget.takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { targets.getValue(it)!!.carbsG } / l.size },
            fatAvgG = (logged.sumOf { d -> byDay.getValue(d).sumOf { it.fat } } / n).roundToInt(),
            fatTargetG = withTarget.takeIf { it.isNotEmpty() }?.let { l -> l.sumOf { targets.getValue(it)!!.fatG } / l.size },
            fiberAvgG = fiberDays.takeIf { it.isNotEmpty() }?.let { l ->
                (l.sumOf { d -> byDay.getValue(d).sumOf { it.fiber ?: 0.0 } } / l.size).round(1)
            },
            highestDay = if (logged.size > 1) ReviewDay(highest.toString(), kcal.getValue(highest)) else null,
            lowestDay = if (logged.size > 1) ReviewDay(lowest.toString(), kcal.getValue(lowest)) else null,
            energyBalanceKcal = balance,
            theoreticalChangeKg = balance?.let { (it / KCAL_PER_KG).round(2) },
            caffeineAvgMg = caffeineAvg(input, week),
            nicotineAvgCount = nicotineAvg(input, week),
        )
    }

    private fun caffeineAvg(input: WeeklyReviewInput, week: Set<LocalDate>): Int? {
        val inWeek = input.caffeine.filter { it.date.atZone(input.zone).toLocalDate() in week }
        return if (inWeek.isEmpty()) null else (inWeek.sumOf { it.mg } / 7.0).roundToInt()
    }

    private fun nicotineAvg(input: WeeklyReviewInput, week: Set<LocalDate>): Double? {
        val inWeek = input.nicotine.filter { it.date.atZone(input.zone).toLocalDate() in week }
        return if (inWeek.isEmpty()) null else (inWeek.sumOf { it.count } / 7.0).round(1)
    }

    // -- Activity -------------------------------------------------------------------------

    private fun activity(input: WeeklyReviewInput, days: List<LocalDate>): ReviewActivity {
        val byDate = input.activityDays.associateBy { it.date }
        fun window(ds: List<LocalDate>) = ds.mapNotNull { byDate[it.toString()] }
        val week = window(days)
        val before = window(days.map { it.minusDays(7) })
        val steps = week.mapNotNull { it.steps }
        val previousSteps = before.mapNotNull { it.steps }
        val active = week.map { it.activeKcal }
        val previousActive = before.map { it.activeKcal }
        val workouts = week.flatMap { it.workouts }
        val weekDates = days.map { it.toString() }.toSet()
        val openGym = input.manualActive.filter { it.openGym != null && it.date in weekDates }
        val goal = input.stepGoal?.takeIf { it > 0 }
        return ReviewActivity(
            stepsAvg = steps.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() },
            stepsTotal = steps.takeIf { it.isNotEmpty() }?.sum(),
            previousStepsAvg = previousSteps.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() },
            stepGoal = goal,
            daysOverStepGoal = if (goal == null) 0 else steps.count { it >= goal },
            activeAvgKcal = active.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() },
            previousActiveAvgKcal = previousActive.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() },
            workouts = workouts(workouts),
            openGymCount = openGym.size,
            openGymKcal = openGym.sumOf { it.calories },
        )
    }

    private fun workouts(list: List<WatchWorkout>): ReviewWorkouts {
        if (list.isEmpty()) return ReviewWorkouts()
        val runs = list.filter { it.type == WatchWorkout.TYPE_RUNNING && it.paceSecondsPerKm != null }
        val runMeters = runs.sumOf { it.distanceMeters ?: 0 }
        val runSeconds = runs.sumOf { (it.endMillis - it.startMillis) / 1000.0 }
        val hr = list.mapNotNull { it.avgHeartRate }
        return ReviewWorkouts(
            count = list.size,
            durationMin = (list.sumOf { it.endMillis - it.startMillis } / 60_000L).toInt(),
            distanceM = list.sumOf { it.distanceMeters ?: 0 },
            activeKcal = list.sumOf { it.activeKcal ?: 0 },
            avgRunPaceSecPerKm = if (runMeters > 0) (runSeconds * 1000.0 / runMeters).toInt() else null,
            bestRunPaceSecPerKm = runs.mapNotNull { it.paceSecondsPerKm }.minOrNull(),
            avgHeartRate = hr.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() },
            byType = list.groupBy { it.type }.map { (type, ws) ->
                val paced = ws.filter { (it.distanceMeters ?: 0) > 0 && it.paceSecondsPerKm != null }
                val meters = paced.sumOf { it.distanceMeters ?: 0 }
                val seconds = paced.sumOf { (it.endMillis - it.startMillis) / 1000.0 }
                val typeHr = ws.mapNotNull { it.avgHeartRate }
                ReviewWorkoutType(
                    type = type,
                    count = ws.size,
                    durationMin = (ws.sumOf { it.endMillis - it.startMillis } / 60_000L).toInt(),
                    distanceM = ws.sumOf { it.distanceMeters ?: 0 },
                    activeKcal = ws.sumOf { it.activeKcal ?: 0 },
                    avgPaceSecPerKm = if (meters > 0) (seconds * 1000.0 / meters).toInt() else null,
                    avgHeartRate = typeHr.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() },
                )
            }.sortedWith(compareByDescending<ReviewWorkoutType> { it.count }.thenByDescending { it.durationMin }),
        )
    }

    // -- Recovery -------------------------------------------------------------------------

    private fun recovery(input: WeeklyReviewInput, days: List<LocalDate>): ReviewRecovery {
        val byDate = input.recovery.associateBy { it.date }
        fun avg(ds: List<LocalDate>, pick: (RecoveryDay) -> Int?): Int? =
            ds.mapNotNull { byDate[it]?.let(pick) }.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() }
        val previous = days.map { it.minusDays(7) }
        // A night belongs to the day it ends on; the longest session of that day is the night.
        val week = days.toSet()
        val nights = input.sleep
            .groupBy { it.end.atZone(input.zone).toLocalDate() }
            .filterKeys { it in week }
            .mapNotNull { (_, spans) -> spans.maxByOrNull { it.end.toEpochMilli() - it.start.toEpochMilli() } }
        fun minutes(t: Instant) = t.atZone(input.zone).toLocalTime().let { it.hour * 60 + it.minute }
        // Bedtime past midnight counts after 24:00 so 23:30 and 00:30 average to 24:00, not noon.
        val bedtimes = nights.map { minutes(it.start).let { m -> if (m < 12 * 60) m + 24 * 60 else m } }
        val wakes = nights.map { minutes(it.end) }
        return ReviewRecovery(
            sleepAvgMin = avg(days) { it.sleepMinutes },
            previousSleepAvgMin = avg(previous) { it.sleepMinutes },
            bedtimeAvgMin = bedtimes.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() },
            wakeAvgMin = wakes.takeIf { it.isNotEmpty() }?.let { (it.sum() / it.size.toDouble()).roundToInt() },
            restingHrAvg = avg(days) { it.restingHr },
            previousRestingHrAvg = avg(previous) { it.restingHr },
        )
    }

    // -- Goals ----------------------------------------------------------------------------

    private fun goals(input: WeeklyReviewInput): ReviewGoals {
        val m = input.monday
        val from = m.minusDays(7).atStartOfDay(input.zone).toInstant().toEpochMilli()
        val to = m.plusDays(1).atStartOfDay(input.zone).toInstant().toEpochMilli()
        val change = input.goalChange?.takeIf { it.atMillis in from until to }
        val current = input.targetsFor(m)
        val before = change?.caloriesBefore ?: input.targetsFor(m.minusDays(1))?.calories
        return ReviewGoals(
            caloriesBefore = before?.takeIf { it > 0 },
            caloriesAfter = (change?.caloriesAfter ?: current?.calories)?.takeIf { it > 0 },
            adjustmentReason = change?.reason?.takeIf { it.isNotBlank() },
            proteinG = current?.proteinG?.takeIf { it > 0 },
            carbsG = current?.carbsG?.takeIf { it > 0 },
            fatG = current?.fatG?.takeIf { it > 0 },
            streakDays = input.streakDays,
        )
    }

    // -- Summary --------------------------------------------------------------------------

    /**
     * Up to three lines, most telling first: the weight change (with the pace), then calories,
     * protein, steps and sleep while there is room. Lines without data are skipped.
     */
    fun summary(review: WeeklyReview, writer: WeeklyReviewWriter): List<String> {
        val lines = mutableListOf<String>()
        val b = review.body
        if (b.weightKg != null && b.previousWeightKg != null) {
            val delta = b.weightKg - b.previousWeightKg
            lines += writer.weightLine(delta.round(1), paceDiff(delta, b.targetWeeklyKg))
        }
        val f = review.food
        if (f.avgKcal != null && f.daysLogged > 0) lines += writer.caloriesLine(f.avgKcal, f.daysInTarget, f.daysLogged)
        if (f.proteinAvgG != null && f.proteinTargetG != null && f.daysLogged > 0) {
            lines += writer.proteinLine(f.proteinAvgG, f.proteinDaysHit, f.daysLogged)
        }
        val a = review.activity
        if (a.stepsAvg != null) lines += writer.stepsLine(a.stepsAvg, a.previousStepsAvg?.let { a.stepsAvg - it })
        review.recovery.sleepAvgMin?.let { lines += writer.sleepLine(it) }
        return lines.take(3)
    }

    /**
     * Real change against the chosen pace: 0 within 0.2 kg of it, 1 further in the goal's direction
     * (faster), −1 behind it (slower); null when maintaining or without a pace.
     */
    fun paceDiff(deltaKg: Double, targetWeeklyKg: Double?): Int? {
        if (targetWeeklyKg == null || targetWeeklyKg == 0.0) return null
        val gap = deltaKg - targetWeeklyKg
        if (abs(gap) <= 0.2) return 0
        val faster = if (targetWeeklyKg < 0) gap < 0 else gap > 0
        return if (faster) 1 else -1
    }

    private fun Double.round(decimals: Int): Double {
        var f = 1.0
        repeat(decimals) { f *= 10 }
        return (this * f).roundToInt() / f
    }
}
