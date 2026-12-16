package app.chompass.ui.review

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewPhotoWeeksTest {
    @Test
    fun eachComparedMondayTakesTheLatestPhotoOfItsWeek() {
        val monday = LocalDate.of(2026, 12, 14)
        val photos = listOf(
            monday,
            monday.minusDays(9), // Saturday 5 — counts for the Monday of the 7th
            monday.minusDays(7),
            monday.minusWeeks(4).minusDays(1),
        )
        assertEquals(
            listOf(
                0 to monday,
                1 to monday.minusDays(7),
                4 to monday.minusWeeks(4).minusDays(1),
                8 to null,
            ),
            reviewPhotoWeeks(monday, photos),
        )
    }
}
