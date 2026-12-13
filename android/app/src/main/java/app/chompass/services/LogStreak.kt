package app.chompass.services

import app.chompass.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import java.time.LocalDate
import java.time.ZoneId

/** One of the last seven days in the « Série » dialog. */
enum class StreakDayState { LOGGED, EMPTY, UNTRACKED }

/**
 * The logging streak shown next to « Aujourd'hui »: [current] days in a row
 * with at least one logged food, the [best] run ever, whether [todayLogged],
 * and the last seven days oldest first (today last).
 */
data class LogStreak(
    val current: Int,
    val best: Int,
    val todayLogged: Boolean,
    val lastSevenDays: List<Pair<LocalDate, StreakDayState>>,
)

/**
 * Pure streak rule.
 *
 * - A day counts as soon as one food is logged (planned food does not count;
 *   callers pass only logged days).
 * - Today does not break the streak before midnight: with nothing logged yet,
 *   the count starts from yesterday.
 * - A day the user marked untracked neither counts nor breaks the streak.
 * - Any other empty day breaks it. [best] includes the current run.
 */
fun computeLogStreak(
    loggedDays: Set<LocalDate>,
    untrackedDays: Set<LocalDate>,
    today: LocalDate,
): LogStreak {
    val todayLogged = today in loggedDays

    var current = 0
    var day = if (todayLogged) today else today.minusDays(1)
    val earliest = loggedDays.minOrNull()
    while (earliest != null && !day.isBefore(earliest)) {
        when {
            day in loggedDays -> current++
            day in untrackedDays -> Unit
            else -> break
        }
        day = day.minusDays(1)
    }

    var best = current
    var run = 0
    if (earliest != null) {
        var d: LocalDate = earliest
        while (!d.isAfter(today)) {
            when {
                d in loggedDays -> { run++; if (run > best) best = run }
                d in untrackedDays || d == today -> Unit
                else -> run = 0
            }
            d = d.plusDays(1)
        }
    }

    val week = (6 downTo 0).map { back ->
        val d = today.minusDays(back.toLong())
        d to when {
            d in loggedDays -> StreakDayState.LOGGED
            d in untrackedDays -> StreakDayState.UNTRACKED
            else -> StreakDayState.EMPTY
        }
    }
    return LogStreak(current, best, todayLogged, week)
}

/** Live streak from the diary and the untracked days, recomputed off the main thread. */
fun logStreakFlow(container: AppContainer, today: LocalDate): Flow<LogStreak> =
    combine(container.foodRepository.entries, container.prefs.untrackedDays) { entries, untracked ->
        val zone = ZoneId.systemDefault()
        val logged = entries.asSequence()
            .filter { !it.planned }
            .map { it.timestamp.atZone(zone).toLocalDate() }
            .toHashSet()
        val skipped = untracked.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toHashSet()
        computeLogStreak(logged, skipped, today)
    }.distinctUntilChanged().flowOn(Dispatchers.Default)
