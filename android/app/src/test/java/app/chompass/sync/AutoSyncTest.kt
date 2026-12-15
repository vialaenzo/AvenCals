package app.chompass.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class AutoSyncTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 7, 31)

    @Test
    fun tracksRevisionsWhenUrlIsSetRegardlessOfAutoSync() {
        assertFalse(shouldTrackSyncRevisions(""))
        assertFalse(shouldTrackSyncRevisions("   "))
        assertTrue(shouldTrackSyncRevisions("https://dav.example/chompass.json"))
        assertTrue(shouldTrackSyncRevisions("dav.example/chompass.json"))
    }

    @Test
    fun skipsWhenDisabledOrNotConfigured() {
        assertFalse(
            shouldAutoRunOnOpen(
                enabled = false,
                configured = true,
                today = today,
                lastRunAtIso = null,
                lastAutoRunDayIso = null,
                zone = zone,
            ),
        )
        assertFalse(
            shouldAutoRunOnOpen(
                enabled = true,
                configured = false,
                today = today,
                lastRunAtIso = null,
                lastAutoRunDayIso = null,
                zone = zone,
            ),
        )
    }

    @Test
    fun runsOncePerDayWhenEnabled() {
        assertTrue(
            shouldAutoRunOnOpen(
                enabled = true,
                configured = true,
                today = today,
                lastRunAtIso = null,
                lastAutoRunDayIso = null,
                zone = zone,
            ),
        )
        assertFalse(
            shouldAutoRunOnOpen(
                enabled = true,
                configured = true,
                today = today,
                lastRunAtIso = null,
                lastAutoRunDayIso = "2026-07-31",
                zone = zone,
            ),
        )
    }

    @Test
    fun skipsWhenAlreadySyncedToday() {
        assertFalse(
            shouldAutoRunOnOpen(
                enabled = true,
                configured = true,
                today = today,
                lastRunAtIso = "2026-07-31T08:00:00Z",
                lastAutoRunDayIso = null,
                zone = zone,
            ),
        )
    }

    @Test
    fun allowsNextDayAfterYesterdayAttempt() {
        assertTrue(
            shouldAutoRunOnOpen(
                enabled = true,
                configured = true,
                today = today,
                lastRunAtIso = "2026-07-30T22:00:00Z",
                lastAutoRunDayIso = "2026-07-30",
                zone = zone,
            ),
        )
    }
    // --- AvenCals: automatic WebDAV sync on every open (no more once a day) ---

    private val now = Instant.parse("2026-12-15T12:00:00Z")

    @Test
    fun openSyncSkipsWhenDisabledOrNotConfigured() {
        assertFalse(shouldAutoSyncWebDavOnOpen(enabled = false, configured = true, now = now, lastSyncAtIso = null))
        assertFalse(shouldAutoSyncWebDavOnOpen(enabled = true, configured = false, now = now, lastSyncAtIso = null))
    }

    @Test
    fun openSyncRunsWithoutAPreviousSyncOrAfterTheMinimumGap() {
        assertTrue(shouldAutoSyncWebDavOnOpen(enabled = true, configured = true, now = now, lastSyncAtIso = null))
        assertTrue(
            shouldAutoSyncWebDavOnOpen(enabled = true, configured = true, now = now, lastSyncAtIso = "2026-12-15T11:59:00Z"),
        )
        // Several times the same day: the old once-a-day gate is gone.
        assertTrue(
            shouldAutoSyncWebDavOnOpen(enabled = true, configured = true, now = now, lastSyncAtIso = "2026-12-15T08:00:00Z"),
        )
    }

    @Test
    fun openSyncSkipsRightAfterAnotherSync() {
        assertFalse(
            shouldAutoSyncWebDavOnOpen(enabled = true, configured = true, now = now, lastSyncAtIso = "2026-12-15T11:59:30Z"),
        )
    }

    @Test
    fun openSyncIgnoresAnUnreadableOrFutureLastSync() {
        assertTrue(shouldAutoSyncWebDavOnOpen(enabled = true, configured = true, now = now, lastSyncAtIso = "hier"))
        assertTrue(
            shouldAutoSyncWebDavOnOpen(enabled = true, configured = true, now = now, lastSyncAtIso = "2026-12-16T12:00:00Z"),
        )
    }
}
