package com.example.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

/**
 * Coordinates WorkManager one-shot and periodic Room-to-cloud sync requests
 * with NetworkType.CONNECTED constraints and exponential backoff.
 */
class SyncScheduler(private val context: Context) {

    fun connectedConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun buildImmediateSyncRequest(): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<MatchSyncWorker>()
            .setConstraints(connectedConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .addTag(TAG_MATCH_SYNC)
            .build()

    fun buildPeriodicSyncRequest(): PeriodicWorkRequest =
        PeriodicWorkRequestBuilder<MatchSyncWorker>(15L, TimeUnit.MINUTES)
            .setConstraints(connectedConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .addTag(TAG_MATCH_SYNC)
            .build()

    fun enqueueImmediateSync(workManager: WorkManager = WorkManager.getInstance(context)) {
        workManager.enqueueUniqueWork(
            UNIQUE_IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            buildImmediateSyncRequest()
        )
    }

    fun schedulePeriodicSync(workManager: WorkManager = WorkManager.getInstance(context)) {
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            buildPeriodicSyncRequest()
        )
    }

    fun observeImmediateSyncWorkInfo(
        workManager: WorkManager = WorkManager.getInstance(context)
    ): Flow<List<WorkInfo>> = workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_IMMEDIATE_WORK_NAME)

    companion object {
        const val UNIQUE_IMMEDIATE_WORK_NAME = "battrack_room_cloud_sync_immediate"
        const val UNIQUE_PERIODIC_WORK_NAME = "battrack_room_cloud_sync_periodic"
        const val TAG_MATCH_SYNC = "match_sync"
    }
}
