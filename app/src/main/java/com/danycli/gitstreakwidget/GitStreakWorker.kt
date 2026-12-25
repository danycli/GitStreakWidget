package com.danycli.gitstreakwidget

import android.content.Context
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

internal const val PERIODIC_WORK = "streak-refresh"
internal const val IMMEDIATE_WORK = "streak-refresh-now"

/** Tag of every job that v1.1 and older scheduled. */
internal const val LEGACY_TAG = "GitStreakSync"

private const val KEY_TRIGGER = "trigger"
private const val MAX_ATTEMPTS = 3

class GitStreakWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val trigger = SyncTrigger.entries.firstOrNull { it.name == inputData.getString(KEY_TRIGGER) }
            ?: SyncTrigger.BACKGROUND
        val error = StreakSync.sync(applicationContext, trigger)
        val retry = error?.canRetry == true && runAttemptCount + 1 < MAX_ATTEMPTS
        // Someone who tapped refresh sees the error at once. The periodic job tries again later.
        return if (retry && trigger != SyncTrigger.MANUAL) Result.retry() else Result.success()
    }
}

/**
 * Keeps the widget fresh in the background. 15 minutes is the shortest interval Android allows.
 * Most runs after the first contribution of the day end without a request, see [SyncTrigger].
 */
internal fun schedulePeriodicSync(context: Context) {
    val workManager = WorkManager.getInstance(context)
    val request = PeriodicWorkRequestBuilder<GitStreakWorker>(15, TimeUnit.MINUTES)
        .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
        .build()
    workManager.enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    workManager.cancelAllWorkByTag(LEGACY_TAG)
}

internal fun requestSync(context: Context, trigger: SyncTrigger) {
    val manual = trigger == SyncTrigger.MANUAL
    val request = OneTimeWorkRequestBuilder<GitStreakWorker>()
        .setInputData(workDataOf(KEY_TRIGGER to trigger.name))
        .apply {
            if (!manual) {
                setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // No network constraint: offline, a tap should say so instead of spinning forever.
                setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }
        }
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        IMMEDIATE_WORK,
        if (manual) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
        request
    )
}

internal fun cancelSync(context: Context) {
    WorkManager.getInstance(context).run {
        cancelUniqueWork(PERIODIC_WORK)
        cancelUniqueWork(IMMEDIATE_WORK)
        cancelAllWorkByTag(LEGACY_TAG)
    }
}
