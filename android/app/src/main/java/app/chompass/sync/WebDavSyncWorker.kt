package app.chompass.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.chompass.ChompassApp
import java.util.concurrent.TimeUnit

/**
 * Automatic WebDAV sync when the user leaves the app (AvenCals). WorkManager rather than a
 * coroutine so the sync still finishes once the activity is stopped and the process is
 * backgrounded: what was just logged on the phone reaches the other devices without waiting
 * for the next open. Runs only with a network; a failed sync is retried twice with backoff.
 * [SyncRepository.syncNow] holds its own lock, so this never overlaps another sync.
 */
class WebDavSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as? ChompassApp)?.container ?: return Result.failure()
        val sync = container.syncRepository
        if (!sync.autoSyncReady()) return Result.success()
        return when (sync.syncNow()) {
            is SyncRepository.SyncResult.Success -> Result.success()
            is SyncRepository.SyncResult.Failed ->
                if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_NAME = "webdav_sync_on_leave"
        private const val DELAY_SECONDS = 3L
        private const val MAX_RETRIES = 2

        /**
         * Enqueues one sync a few seconds after leaving the app. KEEP: leaving again while one
         * is already waiting does not stack a second run.
         */
        fun scheduleOnLeave(context: Context) {
            val request = OneTimeWorkRequestBuilder<WebDavSyncWorker>()
                .setInitialDelay(DELAY_SECONDS, TimeUnit.SECONDS)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_NAME,
                ExistingWorkPolicy.KEEP,
                request,
            )
        }
    }
}
