package app.taskcalendar.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.taskcalendar.app
import app.taskcalendar.core.retryDelayMillis
import app.taskcalendar.core.spreadMillis
import app.taskcalendar.server.ExchangeResult
import java.util.concurrent.TimeUnit

private const val PERIOD_MINUTES = 15L
private const val NOW = "sync-now"
private const val RETRY = "retry"

/** Syncs in the background. Waits for a network, so offline changes are sent later. */
class SyncWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (applicationContext.app.sync() == ExchangeResult.FAILED) retryLater()
        return Result.success()
    }

    /** Plans the next try of a failed sync, when one can help. */
    private fun retryLater() {
        val settings = SyncSettings(applicationContext)
        val retry = inputData.getInt(RETRY, 0) + 1
        val status = SyncError.statusFor(settings.status.value.error)
        val delay = retryDelayMillis(retry, status, settings.seed) ?: return
        val request =
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(RETRY to retry))
                .build()
        WorkManager
            .getInstance(applicationContext)
            .enqueueUniqueWork(NOW, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    companion object {
        const val PERIODIC = "sync-periodic"

        private val constraints =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun requestNow(context: Context) {
            val request =
                OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(constraints).build()
            WorkManager
                .getInstance(context)
                .enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
        }

        /** Keeps the periodic sync while signed in, and removes it otherwise. */
        fun schedulePeriodic(
            context: Context,
            signedIn: Boolean,
        ) {
            val work = WorkManager.getInstance(context)
            if (!signedIn) {
                work.cancelUniqueWork(PERIODIC)
                return
            }
            val period = TimeUnit.MINUTES.toMillis(PERIOD_MINUTES)
            val request =
                PeriodicWorkRequestBuilder<SyncWorker>(PERIOD_MINUTES, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .setInitialDelay(
                        spreadMillis(SyncSettings(context).seed, period),
                        TimeUnit.MILLISECONDS,
                    ).build()
            work.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
