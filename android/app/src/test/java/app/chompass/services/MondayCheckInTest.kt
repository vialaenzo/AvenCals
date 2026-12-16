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
}
