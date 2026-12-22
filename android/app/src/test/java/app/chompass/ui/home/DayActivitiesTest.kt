package app.chompass.ui.home

import app.chompass.models.ActivityTrackerContent
import app.chompass.models.ManualActiveEntry
import app.chompass.models.OpenGymLink
import app.chompass.models.WatchWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayActivitiesTest {
    private val hour = 3_600_000L
    private val minute = 60_000L

    private fun watch(id: String, type: String, start: Long, minutes: Int, kcal: Int?, steps: Long? = null, meters: Int? = null) =
        WatchWorkout(
            id = id, date = "2026-12-22", startMillis = start, endMillis = start + minutes * minute,
            type = type, activeKcal = kcal, steps = steps, distanceMeters = meters,
            source = "com.huami.watch.hmwatchmanager",
        )

    private val run = watch("run", WatchWorkout.TYPE_RUNNING, 7 * hour, 20, 214, steps = 3264, meters = 3200)
    private val ride = watch("ride", WatchWorkout.TYPE_CYCLING, 9 * hour, 25, 118, meters = 6400)
    private val gym = ManualActiveEntry(
        id = "gym", date = "2026-12-22", name = "Upper Force", calories = 215,
        createdAtMillis = 19 * hour,
        openGym = OpenGymLink("og1", startMillis = 17 * hour, endMillis = 18 * hour + 29 * minute, sets = 22),
    )
    private val stretch = ManualActiveEntry(id = "s", date = "2026-12-22", name = "Étirements", calories = 40, createdAtMillis = 21 * hour)
    private val old = ManualActiveEntry(id = "o", date = "2026-12-22", name = "Sans heure", calories = 30)

    private fun day(content: ActivityTrackerContent = ActivityTrackerContent(), entries: List<ManualActiveEntry> = listOf(stretch, gym)) =
        dayActivities(content, entries, listOf(ride, run), measuredActiveKcal = 432)

    @Test
    fun everythingIsListedByDefaultInTheDaysOrder() {
        val d = day()
        assertEquals(listOf("run", "ride", "gym", "s"), d.items.map { it.id() })
        // 432 measured, 214 + 118 in the workouts: 100 for the rest of the day.
        assertEquals(100, d.restKcal)
        // With everything shown, the listed kcal are the day total of « Dépense active ».
        assertEquals(activeBurnBreakdown(listOf(stretch, gym), 432, listOf(ride, run)).totalKcal, d.listedKcal)
        assertEquals(20 + 25 + 89, d.totalMinutes)
        assertEquals(9600, d.distanceMeters)
        assertFalse(d.isEmpty)
    }

    @Test
    fun eachFamilyCanBeLeftOut() {
        assertEquals(listOf("gym", "s"), day(ActivityTrackerContent(watchWorkouts = false)).items.map { it.id() })
        assertEquals(listOf("run", "ride", "s"), day(ActivityTrackerContent(openGymWorkouts = false)).items.map { it.id() })
        assertEquals(listOf("run", "ride", "gym"), day(ActivityTrackerContent(manualBurns = false)).items.map { it.id() })
        assertEquals(0, day(ActivityTrackerContent(restOfDay = false)).restKcal)
    }

    @Test
    fun theRestOfTheDayStaysWhatWasMeasuredOutsideEveryWorkout() {
        // Hiding the watch workouts does not move their kcal into the rest of the day.
        val d = day(ActivityTrackerContent(watchWorkouts = false))
        assertEquals(100, d.restKcal)
        assertEquals(215 + 40 + 100, d.listedKcal)
        assertEquals(0, d.distanceMeters)
    }

    @Test
    fun aBurnWithoutATimeGoesLast() {
        assertEquals(listOf("run", "ride", "s", "o"), day(entries = listOf(old, stretch)).items.map { it.id() })
    }

    @Test
    fun nothingToListIsEmpty() {
        val nothing = dayActivities(ActivityTrackerContent(), emptyList(), emptyList(), measuredActiveKcal = 0)
        assertTrue(nothing.isEmpty)
        val hiddenAll = day(ActivityTrackerContent(false, false, false, false))
        assertTrue(hiddenAll.isEmpty)
        // Only the rest of the day: not an activity, but something to list.
        val restOnly = dayActivities(ActivityTrackerContent(), emptyList(), emptyList(), measuredActiveKcal = 180)
        assertTrue(restOnly.items.isEmpty())
        assertEquals(180, restOnly.restKcal)
        assertFalse(restOnly.isEmpty)
    }

    @Test
    fun contentIsStoredAsWhatIsHidden() {
        assertEquals("", ActivityTrackerContent().toStorage())
        assertEquals(ActivityTrackerContent(), ActivityTrackerContent.fromStorage(null))
        assertEquals(ActivityTrackerContent(), ActivityTrackerContent.fromStorage(""))
        val some = ActivityTrackerContent(manualBurns = false, restOfDay = false)
        assertEquals("manual,rest", some.toStorage())
        assertEquals(some, ActivityTrackerContent.fromStorage("manual,rest"))
        // An unknown family (a newer build) is ignored, the known ones still apply.
        assertEquals(ActivityTrackerContent(watchWorkouts = false), ActivityTrackerContent.fromStorage("watch, sleep"))
        assertTrue(ActivityTrackerContent().showsEverything)
        assertTrue(ActivityTrackerContent(false, false, false, false).showsNothing)
        assertFalse(some.showsEverything)
        assertFalse(some.showsNothing)
    }

    private fun DayActivity.id(): String = when (this) {
        is DayActivity.Watch -> workout.id
        is DayActivity.OpenGym -> entry.id
        is DayActivity.Manual -> entry.id
    }
}
