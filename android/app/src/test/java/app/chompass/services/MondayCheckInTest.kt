package app.chompass.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MondayCheckInTest {
    @Test
    fun listsOnlyWhatIsStillMissing() {
        // The scale already synced weight and body fat: only the photo is asked for.
        assertEquals(
            listOf(CheckInItem.PHOTO),
            mondayCheckInMissing(
                weightWanted = true, weightDone = true,
                bodyFatWanted = true, bodyFatDone = true,
                photoWanted = true, photoDone = false,
            ),
        )
        assertEquals(
            listOf(CheckInItem.WEIGHT, CheckInItem.BODY_FAT, CheckInItem.PHOTO),
            mondayCheckInMissing(true, false, true, false, true, false),
        )
    }

    @Test
    fun nothingMissingMeansNoNotification() {
        assertTrue(mondayCheckInMissing(true, true, true, true, true, true).isEmpty())
    }

    @Test
    fun switchedOffItemsAreNeverAsked() {
        assertEquals(
            listOf(CheckInItem.WEIGHT),
            mondayCheckInMissing(
                weightWanted = true, weightDone = false,
                bodyFatWanted = false, bodyFatDone = false,
                photoWanted = false, photoDone = false,
            ),
        )
    }

    @Test
    fun armedWhileAnyItemIsOn() {
        assertTrue(mondayCheckInActive(weightWanted = true, bodyFatWanted = false, photoWanted = false))
        assertTrue(mondayCheckInActive(weightWanted = false, bodyFatWanted = false, photoWanted = true))
        assertFalse(mondayCheckInActive(weightWanted = false, bodyFatWanted = false, photoWanted = false))
    }

    @Test
    fun tapOpensTheCameraOnlyWhenThePhotoIsAllThatIsLeft() {
        assertEquals(
            NotificationService.DESTINATION_PROGRESS_PHOTO_CAPTURE,
            mondayCheckInDestination(listOf(CheckInItem.PHOTO)),
        )
        assertEquals(
            NotificationService.DESTINATION_PROGRESS,
            mondayCheckInDestination(listOf(CheckInItem.BODY_FAT, CheckInItem.PHOTO)),
        )
    }

    private fun review(weight: Double? = null, previous: Double? = null, kcal: Int? = null, steps: Int? = null) =
        app.chompass.models.WeeklyReview(
            monday = "2026-12-14", weekStart = "2026-12-07", weekEnd = "2026-12-13", computedAt = "2026-12-14T07:00:00Z",
            body = app.chompass.models.ReviewBody(weightKg = weight, previousWeightKg = previous),
            food = app.chompass.models.ReviewFood(avgKcal = kcal),
            activity = app.chompass.models.ReviewActivity(stepsAvg = steps),
        )

    @Test
    fun reviewFiguresAreAnnouncedEvenWhenNothingIsMissing() {
        val figures = mondayFigures(review(weight = 80.0, previous = 80.6, kcal = 2120, steps = 9400))!!
        assertEquals(-0.6, figures.weightDeltaKg!!, 1e-9)
        assertEquals(2120, figures.avgKcal)
        assertEquals(9400, figures.stepsAvg)
        assertTrue(mondayCheckInShouldPost(emptyList(), figures))
        assertEquals(NotificationService.DESTINATION_REVIEW, mondayCheckInDestination(listOf(CheckInItem.PHOTO), hasReview = true))
    }

    @Test
    fun aReviewWithoutFiguresIsNotAnnounced() {
        assertEquals(null, mondayFigures(review(weight = 80.0)))
        assertEquals(null, mondayFigures(null))
        assertFalse(mondayCheckInShouldPost(emptyList(), null))
        assertTrue(mondayCheckInShouldPost(listOf(CheckInItem.WEIGHT), null))
    }
}
