package app.chompass.services

/**
 * « Bilan du lundi » (AvenCals): one Monday notification for the weekly weigh-in, body fat and
 * progress photo, replacing the daily weight and body-fat reminders. It lists only what is still
 * missing for the day (a scale synced through Health Connect usually covers weight and body fat
 * already) and is not posted at all when nothing is missing.
 */
enum class CheckInItem { WEIGHT, BODY_FAT, PHOTO }

/**
 * What the Monday notification still asks for, in display order. An item counts only when its
 * reminder is on ([weightWanted], [bodyFatWanted] — itself only with body fat tracked in the
 * profile —, [photoWanted]) and nothing was recorded for it today.
 */
internal fun mondayCheckInMissing(
    weightWanted: Boolean,
    weightDone: Boolean,
    bodyFatWanted: Boolean,
    bodyFatDone: Boolean,
    photoWanted: Boolean,
    photoDone: Boolean,
): List<CheckInItem> = buildList {
    if (weightWanted && !weightDone) add(CheckInItem.WEIGHT)
    if (bodyFatWanted && !bodyFatDone) add(CheckInItem.BODY_FAT)
    if (photoWanted && !photoDone) add(CheckInItem.PHOTO)
}

/** True when the Monday alarm has anything to check (otherwise it is not armed). */
internal fun mondayCheckInActive(weightWanted: Boolean, bodyFatWanted: Boolean, photoWanted: Boolean): Boolean =
    weightWanted || bodyFatWanted || photoWanted

/**
 * Where the notification's tap leads: the progress photo camera when the photo is all that is
 * missing, the Progress screen (weigh-in) otherwise.
 */
internal fun mondayCheckInDestination(missing: List<CheckInItem>): String =
    if (missing == listOf(CheckInItem.PHOTO)) {
        NotificationService.DESTINATION_PROGRESS_PHOTO_CAPTURE
    } else {
        NotificationService.DESTINATION_PROGRESS
    }
