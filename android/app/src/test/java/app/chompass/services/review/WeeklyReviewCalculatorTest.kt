package app.chompass.services.review

import app.chompass.models.BodyCompositionEntry
import app.chompass.models.BodyFatEntry
import app.chompass.models.DayTargets
import app.chompass.models.FoodEntry
import app.chompass.models.FoodSource
import app.chompass.models.HealthActivityDay
import app.chompass.models.ManualActiveEntry
import app.chompass.models.OpenGymLink
import app.chompass.models.UserProfile
import app.chompass.models.WatchWorkout
import app.chompass.models.WeeklyReview
import app.chompass.models.WeightEntry
import app.chompass.models.WeightGoal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyReviewCalculatorTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val monday = LocalDate.of(2026, 12, 14)
    private fun at(day: LocalDate, hour: Int = 8, minute: Int = 0): Instant = day.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant()

    private val writer = object : WeeklyReviewWriter {
        override fun weightLine(deltaKg: Double, paceDiff: Int?) = "weight $deltaKg pace $paceDiff"
        override fun caloriesLine(avgKcal: Int, daysInTarget: Int, daysLogged: Int) = "kcal $avgKcal $daysInTarget/$daysLogged"
        override fun proteinLine(avgG: Int, daysHit: Int, daysLogged: Int) = "protein $avgG $daysHit/$daysLogged"
        override fun stepsLine(avgSteps: Int, deltaSteps: Int?) = "steps $avgSteps $deltaSteps"
        override fun sleepLine(avgMinutes: Int) = "sleep $avgMinutes"
    }

    private val profile = UserProfile(weightKg = 80.0, goal = WeightGoal.LOSE, weeklyChangeKg = 0.5, goalWeightKg = 75.0)

    private fun food(day: LocalDate, kcal: Int, protein: Double, planned: Boolean = false) = FoodEntry(
        name = "x", calories = kcal, protein = protein, carbs = 200.0, fat = 60.0,
        timestamp = at(day, 12), source = FoodSource.MANUAL, planned = planned,
    )

    private fun compute(input: WeeklyReviewInput): WeeklyReview = WeeklyReviewCalculator.compute(input, writer)

    private fun base() = WeeklyReviewInput(monday = monday, zone = zone, now = at(monday, 9), profile = profile)

    @Test
    fun weekIsTheSevenDaysBeforeTheMonday() {
        val r = compute(base())
        assertEquals("2026-12-07", r.weekStart)
        assertEquals("2026-12-13", r.weekEnd)
    }

    @Test
    fun bodyComparesMondayToMonday() {
        val r = compute(
            base().copy(
                weights = listOf(
                    WeightEntry(date = at(monday.minusDays(28)), weightKg = 82.0),
                    WeightEntry(date = at(monday.minusDays(7)), weightKg = 80.6),
                    // A mid-week weigh-in is not the Monday one: the latest of the window wins.
                    WeightEntry(date = at(monday.minusDays(3)), weightKg = 80.3),
                    WeightEntry(date = at(monday, 7, 30), weightKg = 80.0),
                ),
                bodyFats = listOf(
                    BodyFatEntry(date = at(monday.minusDays(7)), bodyFatFraction = 0.20),
                    BodyFatEntry(date = at(monday, 7, 30), bodyFatFraction = 0.19),
                ),
                compositions = listOf(BodyCompositionEntry(date = at(monday, 7, 30), totalBodyWaterKg = 45.2, boneMassKg = 3.1)),
                bmrScaleKcal = 1720,
            ),
        )
        val b = r.body
        assertEquals(80.0, b.weightKg)
        assertEquals("2026-12-14", b.weightDate)
        assertEquals(80.6, b.previousWeightKg)
        assertEquals(82.0, b.fourWeeksWeightKg)
        assertEquals(-0.5, b.targetWeeklyKg)
        assertEquals(19.0, b.bodyFatPct)
        assertEquals(15.2, b.fatMassKg)
        assertEquals(64.8, b.leanMassKg)
        assertFalse(b.leanMassMeasured)
        assertEquals(45.2, b.bodyWaterKg)
        assertEquals(1720, b.bmrScaleKcal)
        // Katch-McArdle on the Monday's weight and body fat: 370 + 21.6 × 64.8.
        assertEquals(1770, b.bmrAppKcal)
        assertEquals("weight -0.6 pace 0", r.summary.first())
    }

    @Test
    fun tuesdayScaleWeighInBelongsToTheMonday() {
        val tuesday = monday.plusDays(1)
        val r = compute(
            base().copy(
                weights = listOf(
                    WeightEntry(date = at(monday.minusDays(6), 16, 48), weightKg = 78.5),
                    WeightEntry(date = at(monday.minusDays(5), 11, 48), weightKg = 76.0),
                    WeightEntry(date = at(tuesday, 8, 57), weightKg = 78.1),
                    WeightEntry(date = at(tuesday, 11, 2), weightKg = 78.3),
                    // Thursday is too late for this Monday.
                    WeightEntry(date = at(monday.plusDays(3), 8, 0), weightKg = 77.0),
                ),
                bodyFats = listOf(BodyFatEntry(date = at(tuesday, 8, 57), bodyFatFraction = 0.244)),
                compositions = listOf(BodyCompositionEntry(date = at(tuesday, 8, 57), leanMassKg = 59.06)),
            ),
        )
        // The first weigh-in from Monday to Wednesday, against the first of the Monday before (Tue 8).
        assertEquals(78.1, r.body.weightKg)
        assertEquals("2026-12-15", r.body.weightDate)
        assertEquals(78.5, r.body.previousWeightKg)
        assertEquals(24.4, r.body.bodyFatPct)
        assertEquals(59.06, r.body.leanMassKg)
        assertTrue(r.body.leanMassMeasured)
        assertEquals(WeeklyReviewCalculator.VERSION, r.version)
    }

    @Test
    fun skippedMondayFallsBackToTheWeekAndNothingIsInvented() {
        val r = compute(base().copy(weights = listOf(WeightEntry(date = at(monday.minusDays(2)), weightKg = 79.9))))
        assertEquals(79.9, r.body.weightKg)
        assertEquals("2026-12-12", r.body.weightDate)
        assertNull(r.body.previousWeightKg)
        assertNull(r.body.bodyFatPct)
        assertNull(r.body.leanMassKg)
        assertNull(r.body.bmrScaleKcal)
        assertTrue(r.summary.none { it.startsWith("weight") })
    }

    @Test
    fun foodAveragesLoggedDaysAgainstTheirTargets() {
        val days = (1L..7L).map { monday.minusDays(it) }
        val entries = days.take(5).mapIndexed { i, d -> food(d, if (i == 0) 2600 else 2000, if (i < 3) 150.0 else 120.0) } +
            food(days[5], 3000, 10.0, planned = true)
        val activity = days.map { HealthActivityDay(date = it.toString(), activeKcal = 500, totalKcal = 2500, steps = 9000, readAt = "x") }
        val r = compute(
            base().copy(
                food = entries,
                untrackedDays = setOf(days[6]),
                targetsFor = { DayTargets(2000, 140, 220, 65) },
                activityDays = activity,
            ),
        )
        val f = r.food
        assertEquals(5, f.daysLogged)
        assertEquals(1, f.daysUntracked)
        assertEquals(2120, f.avgKcal)
        assertEquals(2000, f.avgTargetKcal)
        assertEquals(4, f.daysInTarget)
        assertEquals(138, f.proteinAvgG)
        assertEquals(3, f.proteinDaysHit)
        assertEquals(2600, f.highestDay?.kcal)
        assertEquals("2026-12-13", f.highestDay?.date)
        // (2 600 + 4 × 2 000) − 5 × 2 500 = −1 900 kcal.
        assertEquals(-1900, f.energyBalanceKcal)
        assertEquals(-0.25, f.theoreticalChangeKg)
    }

    @Test
    fun activityStepsWorkoutsAndOpenGym() {
        val days = (1L..7L).map { monday.minusDays(it) }
        val run = WatchWorkout(
            id = "r", date = days[0].toString(), startMillis = 0, endMillis = 30 * 60_000L,
            type = WatchWorkout.TYPE_RUNNING, activeKcal = 320, distanceMeters = 5000, source = "z", avgHeartRate = 150,
        )
        val activity = days.mapIndexed { i, d ->
            HealthActivityDay(date = d.toString(), activeKcal = 400, steps = if (i < 4) 10_000 else 6_000, readAt = "x", workouts = if (i == 0) listOf(run) else emptyList())
        } + days.map { HealthActivityDay(date = it.minusDays(7).toString(), activeKcal = 300, steps = 7_000, readAt = "x") }
        val gym = ManualActiveEntry(date = days[2].toString(), name = "Push", calories = 180, openGym = OpenGymLink("w", 0, 1))
        val r = compute(base().copy(activityDays = activity, stepGoal = 8000, manualActive = listOf(gym)))
        val a = r.activity
        assertEquals(8286, a.stepsAvg)
        assertEquals(58_000L, a.stepsTotal)
        assertEquals(7000, a.previousStepsAvg)
        assertEquals(4, a.daysOverStepGoal)
        assertEquals(400, a.activeAvgKcal)
        assertEquals(1, a.workouts.count)
        assertEquals(30, a.workouts.durationMin)
        assertEquals(360, a.workouts.avgRunPaceSecPerKm)
        assertEquals(150, a.workouts.avgHeartRate)
        assertEquals(1, a.openGymCount)
        assertEquals(180, a.openGymKcal)
        assertTrue("steps 8286 1286" in r.summary)
    }

    @Test
    fun sleepAveragesBedtimeAcrossMidnight() {
        val d1 = monday.minusDays(2)
        val d2 = monday.minusDays(1)
        val r = compute(
            base().copy(
                recovery = listOf(RecoveryDay(d1, 420, 55), RecoveryDay(d2, 480, 57)),
                sleep = listOf(
                    SleepSpan(at(d1.minusDays(1), 23, 30), at(d1, 7, 0)),
                    SleepSpan(at(d1, 14, 0), at(d1, 14, 30)),
                    SleepSpan(at(d2, 0, 30), at(d2, 8, 0)),
                ),
            ),
        )
        assertEquals(450, r.recovery.sleepAvgMin)
        assertEquals(56, r.recovery.restingHrAvg)
        // 23:30 and 00:30 average to midnight (1 440), not noon; the nap is not a night.
        assertEquals(1440, r.recovery.bedtimeAvgMin)
        assertEquals(450, r.recovery.wakeAvgMin)
    }

    @Test
    fun goalChangeOfTheWeekIsKeptWithItsReason() {
        val change = GoalChange(at(monday, 6).toEpochMilli(), 2100, 2000, "Weight dropping slower than planned")
        val r = compute(base().copy(goalChange = change, targetsFor = { DayTargets(2000, 140, 220, 65) }, streakDays = 12))
        assertEquals(2100, r.goals.caloriesBefore)
        assertEquals(2000, r.goals.caloriesAfter)
        assertEquals("Weight dropping slower than planned", r.goals.adjustmentReason)
        assertEquals(12, r.goals.streakDays)
        val old = compute(base().copy(goalChange = change.copy(atMillis = at(monday.minusDays(20)).toEpochMilli())))
        assertNull(old.goals.adjustmentReason)
    }

    @Test
    fun paceComparison() {
        assertEquals(0, WeeklyReviewCalculator.paceDiff(-0.6, -0.5))
        assertEquals(1, WeeklyReviewCalculator.paceDiff(-0.9, -0.5))
        assertEquals(-1, WeeklyReviewCalculator.paceDiff(0.1, -0.5))
        assertEquals(1, WeeklyReviewCalculator.paceDiff(0.6, 0.25))
        assertNull(WeeklyReviewCalculator.paceDiff(-0.3, 0.0))
    }

    @Test
    fun onlyTheLatestMondayAndUnsettledOrMissingWeeksAreComputed() {
        val today = LocalDate.of(2026, 12, 16)
        assertEquals(monday, WeeklyReviewService.latestMonday(today))
        val settled = WeeklyReview(monday = "2026-12-07", weekStart = "", weekEnd = "", computedAt = at(LocalDate.of(2026, 12, 10), 9).toString(), version = WeeklyReviewCalculator.VERSION)
        // Computed on the Tuesday: the scale may still land until Wednesday night.
        val unsettled = WeeklyReview(monday = "2026-12-14", weekStart = "", weekEnd = "", computedAt = at(monday.plusDays(1), 9).toString(), version = WeeklyReviewCalculator.VERSION)
        assertTrue(WeeklyReviewService.isSettled(settled, zone))
        assertFalse(WeeklyReviewService.isSettled(unsettled, zone))
        // Older rules: recomputed once, however late it was computed.
        assertFalse(WeeklyReviewService.isSettled(settled.copy(version = 1), zone))
        val mondays = WeeklyReviewService.mondaysToCompute(listOf(settled, unsettled), today, zone) { it == LocalDate.of(2026, 11, 23) }
        assertEquals(listOf(monday, LocalDate.of(2026, 11, 23)), mondays)
    }
}
