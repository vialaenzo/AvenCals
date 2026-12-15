package app.chompass.sync

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * True when a WebDAV URL is set, so touch/tombstone should record revisions.
 * Auto-sync is a separate toggle: Sync Now still runs without it, and deletes
 * must tombstone or the next pull re-injects the row (#39).
 */
fun shouldTrackSyncRevisions(webDavUrl: String): Boolean =
    normalizeWebDavUrl(webDavUrl).isNotEmpty()

/** Minimum gap between two automatic WebDAV syncs triggered by opening the app. */
const val AUTO_SYNC_OPEN_MIN_INTERVAL_SECONDS = 60L

/** Quiet time after the last local change before the automatic WebDAV sync runs. */
const val AUTO_SYNC_DEBOUNCE_MS = 20_000L

/**
 * Decides whether the opt-in automatic WebDAV sync should run when the app comes to the
 * foreground (AvenCals): every open, unless a sync already finished less than
 * [minIntervalSeconds] ago (the sync on leaving the app, or a quick back-and-forth).
 * Edits and leaving the app schedule their own syncs, see [SyncRepository.scheduleAutoSync].
 */
fun shouldAutoSyncWebDavOnOpen(
    enabled: Boolean,
    configured: Boolean,
    now: Instant,
    lastSyncAtIso: String?,
    minIntervalSeconds: Long = AUTO_SYNC_OPEN_MIN_INTERVAL_SECONDS,
): Boolean {
    if (!enabled || !configured) return false
    val last = lastSyncAtIso?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return true
    if (last.isAfter(now)) return true
    return java.time.Duration.between(last, now).seconds >= minIntervalSeconds
}

/**
 * Decides whether the opt-in local backup should run on this app open.
 * At most once per local calendar day; skipped if a successful run already happened today.
 */
fun shouldAutoRunOnOpen(
    enabled: Boolean,
    configured: Boolean,
    today: LocalDate,
    lastRunAtIso: String?,
    lastAutoRunDayIso: String?,
    zone: ZoneId = ZoneId.systemDefault(),
): Boolean {
    if (!enabled || !configured) return false
    if (lastAutoRunDayIso == today.toString()) return false
    val lastRunDay = lastRunAtIso
        ?.let { runCatching { Instant.parse(it).atZone(zone).toLocalDate() }.getOrNull() }
    if (lastRunDay == today) return false
    return true
}
