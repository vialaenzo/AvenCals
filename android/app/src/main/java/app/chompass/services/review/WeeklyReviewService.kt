package app.chompass.services.review

import android.content.Context
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.models.HealthActivityDay
import app.chompass.models.LocaleFormat
import app.chompass.models.MacroPlanResolver
import app.chompass.models.WeeklyReview
import app.chompass.data.loadLastGoalChangeSheet
import app.chompass.services.ProgressPhotoStore
import app.chompass.services.computeLogStreak
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

/**
 * AvenCals « Bilan »: keeps the stored weekly reviews up to date.
 *
 * - The review of the latest Monday is recomputed on every [refresh] from that Monday to the
 *   Wednesday (the scale's weigh-in often lands on the Tuesday, the photo or the goal adjustment
 *   later in the day); the first refresh from the Thursday on freezes it, so an old review never
 *   moves when data changes afterwards. A review computed with older rules is recomputed once.
 * - Past Mondays without a review are backfilled, up to [BACKFILL_WEEKS], when the week has any
 *   logged food or weigh-in. Health Connect figures may be missing for old weeks: they stay hidden.
 */
object WeeklyReviewService {
    const val BACKFILL_WEEKS = 8
    private const val KEEP_WEEKS = 104
    private val lock = Mutex()

    /** The Monday of [today]'s week (today when it is a Monday). */
    fun latestMonday(today: LocalDate): LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** True once the review was computed, with the current rules, from the Thursday after its Monday on. */
    fun isSettled(review: WeeklyReview, zone: ZoneId): Boolean {
        if (review.version < WeeklyReviewCalculator.VERSION) return false
        val computed = runCatching { Instant.parse(review.computedAt) }.getOrNull() ?: return false
        val thursday = LocalDate.parse(review.monday)
            .plusDays(WeeklyReviewCalculator.WEIGH_IN_DAYS_AFTER + 1).atStartOfDay(zone).toInstant()
        return !computed.isBefore(thursday)
    }

    /** Mondays to (re)compute: unsettled or missing ones, newest first. */
    fun mondaysToCompute(stored: List<WeeklyReview>, today: LocalDate, zone: ZoneId, hasData: (LocalDate) -> Boolean): List<LocalDate> {
        val byMonday = stored.associateBy { it.monday }
        val latest = latestMonday(today)
        return (0 until BACKFILL_WEEKS).map { latest.minusWeeks(it.toLong()) }.filter { m ->
            val existing = byMonday[m.toString()]
            when {
                existing != null -> !isSettled(existing, zone)
                else -> m == latest || hasData(m)
            }
        }
    }

    suspend fun refresh(container: AppContainer, now: Instant = Instant.now()): List<WeeklyReview> = lock.withLock {
        val zone = ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate()
        val prefs = container.prefs
        val stored = prefs.weeklyReviews.first()

        val weights = container.weightRepository.entries.first()
        val food = container.foodRepository.entries.first().filter { !it.planned }
        val foodDays = food.map { it.timestamp.atZone(zone).toLocalDate() }.toHashSet()
        val weightDays = weights.map { it.date.atZone(zone).toLocalDate() }.toHashSet()
        fun hasData(m: LocalDate) = (1L..7L).any { m.minusDays(it) in foodDays } ||
            (0L..WeeklyReviewCalculator.WEIGH_IN_DAYS_AFTER).any { m.plusDays(it) in weightDays }
        val mondays = mondaysToCompute(stored, today, zone, ::hasData)
        if (mondays.isEmpty()) return@withLock stored

        val profile = container.profileRepository.current()
        val bodyFats = container.bodyFatRepository.entries.first()
        val compositions = container.bodyCompositionRepository.entries.first()
        val untracked = prefs.untrackedDays.first().mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toHashSet()
        val journal = prefs.goalJournal.first()
        val display = prefs.homeDisplayPreferences.first()
        val manualActive = container.manualActiveRepository.entries.first()
        val caffeine = container.caffeineRepository.entries.first()
        val nicotine = container.nicotineRepository.entries.first()
        val sheet = runCatching { prefs.loadLastGoalChangeSheet() }.getOrNull()
        val goalChange = sheet?.let {
            GoalChange(it.savedAtMillis, it.before.let(MacroPlanResolver::baseTargets).calories, it.result.calories, it.result.reason)
        }
        val photos = runCatching { ProgressPhotoStore.list(container.appContext) }.getOrDefault(emptyList())
            .map { it.takenAt.toLocalDate() }

        // Health Connect: one read covering the oldest week to compute and the week before it.
        val oldest = mondays.min().minusDays(14)
        val healthOn = runCatching { prefs.healthConnectEnabled.first() && container.health.isAvailable() }.getOrDefault(false)
        val activityDays: List<HealthActivityDay> = buildList {
            addAll(prefs.healthActivityDaysCache())
            if (healthOn) {
                val span = ChronoUnit.DAYS.between(oldest, today).toInt() + 1
                runCatching { container.health.readActivityDays(span.coerceAtMost(70)) }.getOrNull()?.let { fresh ->
                    val dates = fresh.map { it.date }.toSet()
                    removeAll { it.date in dates }
                    addAll(fresh)
                }
            }
        }
        val from = oldest.atStartOfDay(zone).toInstant()
        val to = today.plusDays(1).atStartOfDay(zone).toInstant()
        val recovery = if (healthOn) runCatching { container.health.readRecoveryDays(oldest, today, zone) }.getOrDefault(emptyList()) else emptyList()
        val sleep = if (healthOn) runCatching { container.health.readSleepSpans(from, to) }.getOrDefault(emptyList()) else emptyList()
        val writer = AndroidWeeklyReviewWriter(container.appContext)

        val computed = mondays.map { monday ->
            val bmrScale = if (healthOn) {
                // Same window as the weigh-in: Monday to Wednesday, else the week before.
                fun start(d: LocalDate) = d.atStartOfDay(zone).toInstant()
                runCatching {
                    container.health.readLatestBmr(start(monday), start(monday.plusDays(WeeklyReviewCalculator.WEIGH_IN_DAYS_AFTER + 1)))
                        ?: container.health.readLatestBmr(start(monday.minusDays(6)), start(monday))
                }.getOrNull()
            } else null
            val weekEnd = monday.minusDays(1)
            val streak = computeLogStreak(foodDays.filterTo(HashSet()) { !it.isAfter(weekEnd) }, untracked, weekEnd).current
            WeeklyReviewCalculator.compute(
                WeeklyReviewInput(
                    monday = monday,
                    zone = zone,
                    now = now,
                    profile = profile,
                    weights = weights,
                    bodyFats = bodyFats,
                    compositions = compositions,
                    bmrScaleKcal = bmrScale,
                    photoDate = WeeklyReviewCalculator.mondayDay(photos, monday),
                    food = food,
                    untrackedDays = untracked,
                    targetsFor = { d -> MacroPlanResolver.targetsForJournaled(journal, profile, d, today).targets },
                    activityDays = activityDays,
                    stepGoal = if (display.showSteps) display.stepGoal else null,
                    manualActive = manualActive,
                    recovery = recovery,
                    sleep = sleep,
                    caffeine = caffeine,
                    nicotine = nicotine,
                    goalChange = goalChange,
                    streakDays = streak.takeIf { it > 0 },
                ),
                writer,
            )
        }
        val merged = (stored.associateBy { it.monday } + computed.associateBy { it.monday })
            .values.sortedByDescending { it.monday }.take(KEEP_WEEKS)
        prefs.setWeeklyReviews(merged)
        merged
    }
}

/** [WeeklyReviewWriter] over the app's string resources, in the app language. */
class AndroidWeeklyReviewWriter(private val context: Context) : WeeklyReviewWriter {
    private val locale: Locale get() = LocaleFormat.displayLocale()

    private fun signed(value: Double, decimals: Int): String {
        val text = String.format(locale, "%.${decimals}f", abs(value))
        return when {
            value > 0 -> "+$text"
            value < 0 -> "−$text"
            else -> text
        }
    }

    override fun weightLine(deltaKg: Double, paceDiff: Int?): String {
        val base = context.getString(R.string.review_line_weight, signed(deltaKg, 1))
        val pace = when (paceDiff) {
            1 -> context.getString(R.string.review_line_pace_faster)
            -1 -> context.getString(R.string.review_line_pace_slower)
            0 -> context.getString(R.string.review_line_pace_on)
            else -> return base
        }
        return "$base, $pace"
    }

    override fun caloriesLine(avgKcal: Int, daysInTarget: Int, daysLogged: Int): String =
        context.resources.getQuantityString(R.plurals.review_line_calories, daysInTarget, LocaleFormat.integer(avgKcal), daysInTarget, daysLogged)

    override fun proteinLine(avgG: Int, daysHit: Int, daysLogged: Int): String =
        context.resources.getQuantityString(R.plurals.review_line_protein, daysHit, avgG, daysHit, daysLogged)

    override fun stepsLine(avgSteps: Int, deltaSteps: Int?): String {
        val steps = LocaleFormat.integer(avgSteps)
        if (deltaSteps == null || deltaSteps == 0) return context.getString(R.string.review_line_steps, steps)
        val delta = (if (deltaSteps > 0) "+" else "−") + LocaleFormat.integer(abs(deltaSteps))
        return context.getString(R.string.review_line_steps_delta, steps, delta)
    }

    override fun sleepLine(avgMinutes: Int): String =
        context.getString(R.string.review_line_sleep, context.getString(R.string.review_duration_hm, avgMinutes / 60, avgMinutes % 60))
}
