package app.chompass.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

/** Monday photo reminder timing and photo file naming. */
class ProgressPhotoReminderTest {
    private val zone = ZoneId.of("Europe/Paris")

    private fun millis(at: LocalDateTime) = at.atZone(zone).toInstant().toEpochMilli()
    private fun fire(now: LocalDateTime) =
        LocalDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(
                nextWeeklyFireMillis(DayOfWeek.MONDAY, 8, 0, millis(now), zone),
            ),
            zone,
        )

    @Test
    fun midweek_firesNextMonday() {
        // Wednesday 16 Dec 2026 → Monday 21 Dec 08:00.
        assertEquals(LocalDateTime.of(2026, 12, 21, 8, 0), fire(LocalDateTime.of(2026, 12, 16, 12, 0)))
    }

    @Test
    fun mondayBeforeTheTime_firesToday() {
        assertEquals(LocalDateTime.of(2026, 12, 14, 8, 0), fire(LocalDateTime.of(2026, 12, 14, 7, 30)))
    }

    @Test
    fun mondayAtOrAfterTheTime_firesNextWeek() {
        assertEquals(LocalDateTime.of(2026, 12, 21, 8, 0), fire(LocalDateTime.of(2026, 12, 14, 8, 0)))
        assertEquals(LocalDateTime.of(2026, 12, 21, 8, 0), fire(LocalDateTime.of(2026, 12, 14, 20, 0)))
    }

    @Test
    fun sunday_firesTheNextDay() {
        assertEquals(LocalDateTime.of(2026, 12, 14, 8, 0), fire(LocalDateTime.of(2026, 12, 13, 22, 0)))
    }

    @Test
    fun photoName_roundTrips() {
        val at = LocalDateTime.of(2026, 12, 14, 8, 5, 12)
        val name = ProgressPhotoStore.fileName(at)
        assertEquals("2026-12-14_080512.jpg", name)
        assertEquals(at, ProgressPhotoStore.parseTakenAt(name))
    }

    @Test
    fun foreignFiles_areIgnored() {
        assertNull(ProgressPhotoStore.parseTakenAt("notes.txt"))
        assertNull(ProgressPhotoStore.parseTakenAt("2026-12-14_080512.png"))
        assertNull(ProgressPhotoStore.parseTakenAt("photo.jpg"))
    }
}
