package app.chompass.services

import app.chompass.models.WeeklyReview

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
 * Key figures of the week for the Monday notification (AvenCals « Bilan »): the weight change
 * since last Monday, the average calories and the average steps, each only when known.
 */
internal data class MondayFigures(val weightDeltaKg: Double?, val avgKcal: Int?, val stepsAvg: Int?)

/** The figures of [review], or null when it has none of them (nothing worth announcing). */
internal fun mondayFigures(review: WeeklyReview?): MondayFigures? {
    if (review == null) return null
    val b = review.body
    val delta = if (b.weightKg != null && b.previousWeightKg != null) b.weightKg - b.previousWeightKg else null
    val figures = MondayFigures(delta, review.food.avgKcal, review.activity.stepsAvg)
    return figures.takeIf { delta != null || it.avgKcal != null || it.stepsAvg != null }
}

/** Post when something is missing or when there is a review to announce. */
internal fun mondayCheckInShouldPost(missing: List<CheckInItem>, figures: MondayFigures?): Boolean =
    missing.isNotEmpty() || figures != null

/**
 * Where the notification's tap leads: the « Bilan » tab when there is a review to read; otherwise
 * the progress photo camera when the photo is all that is missing, the Progress screen (weigh-in)
 * otherwise. The weigh-in and photo actions still lead straight to their screens.
 */
internal fun mondayCheckInDestination(missing: List<CheckInItem>, hasReview: Boolean = false): String =
    if (hasReview) {
        NotificationService.DESTINATION_REVIEW
    } else if (missing == listOf(CheckInItem.PHOTO)) {
        NotificationService.DESTINATION_PROGRESS_PHOTO_CAPTURE
    } else {
        NotificationService.DESTINATION_PROGRESS
    }
