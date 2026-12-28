package app.taskcalendar.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.taskcalendar.app
import app.taskcalendar.server.ExchangeResult
import java.util.concurrent.TimeUnit

/** Syncs in the background. Waits for a network, so offline changes are sent later. */
class SyncWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result =
        if (applicationContext.app.sync() ==
            ExchangeResult.FAILED
        ) {
            Result.retry()
        } else {
            Result.success()
        }

    companion object {
        const val PERIODIC = "sync-periodic"

        private val constraints =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun requestNow(context: Context) {
            val request =
                OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build()
            WorkManager
                .getInstance(context)
                .enqueueUniqueWork("sync-now", ExistingWorkPolicy.REPLACE, request)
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
            val request =
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .build()
            work.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
