package com.example.data.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.local.BatTrackDatabase
import com.example.data.local.Match
import com.example.data.local.SyncStateEntity
import kotlinx.coroutines.CancellationException

/**
 * Background WorkManager worker that collects unsynced Room scoring events and
 * event-sourced match projections (Match, Innings, Over, BallEvent) and synchronizes
 * them with the remote cloud gateway once connectivity is available.
 */
class MatchSyncWorker internal constructor(
    appContext: Context,
    workerParams: WorkerParameters,
    private val database: BatTrackDatabase,
    private val gateway: RemoteMatchSyncGateway
) : CoroutineWorker(appContext, workerParams) {

    constructor(
        appContext: Context,
        workerParams: WorkerParameters
    ) : this(
        appContext = appContext,
        workerParams = workerParams,
        database = BatTrackDatabase.getInstance(appContext),
        gateway = UnconfiguredFirestoreSyncGateway
    )

    override suspend fun doWork(): Result {
        val dao = database.dao()
        val eventDao = database.eventSourcedDao()

        return try {
            val pendingEvents = dao.getPendingEventsSync()
            if (pendingEvents.isEmpty()) {
                val now = System.currentTimeMillis()
                dao.upsertSyncState(SyncStateEntity(KEY_SYNC_WORKER_STATUS, STATUS_UP_TO_DATE))
                dao.upsertSyncState(SyncStateEntity(KEY_LAST_SYNC_AT, now.toString()))
                return Result.success(
                    workDataOf(
                        KEY_SYNCED_COUNT to 0,
                        KEY_SYNC_STATUS to STATUS_UP_TO_DATE
                    )
                )
            }

            val batches = pendingEvents
                .groupBy { it.matchId }
                .mapNotNull { (matchId, matchPendingEvents) ->
                    val legacyMatch = dao.getMatchSync(matchId)
                    val eventMatch = eventDao.getMatchById(matchId) ?: legacyMatch?.let { m ->
                        val ruleSet = dao.getRuleSetById(m.ruleSetId)
                        Match(
                            matchId = m.id,
                            teamAId = "",
                            teamBId = "",
                            ruleSetId = m.ruleSetId,
                            oversPerInnings = ruleSet?.oversPerInnings ?: 20,
                            ballsPerOver = ruleSet?.ballsPerOver ?: 6,
                            status = m.status,
                            currentInningsNo = m.currentInningsNo,
                            venue = m.venue,
                            createdAt = m.scheduledAt,
                            updatedAt = m.updatedAt
                        )
                    } ?: return@mapNotNull null

                    MatchSyncSnapshot(
                        match = eventMatch,
                        innings = eventDao.getInningsForMatch(matchId),
                        overs = eventDao.getOversForMatch(matchId),
                        ballEvents = eventDao.getBallEventsForMatch(matchId),
                        pendingEvents = matchPendingEvents,
                        result = dao.getMatchResultSync(matchId)
                    )
                }

            when (val syncResult = gateway.pushPendingBatches(batches)) {
                is RemoteSyncResult.Synced -> {
                    if (syncResult.syncedEventIds.isNotEmpty()) {
                        dao.updateEventsSyncState(syncResult.syncedEventIds, "ACKED")
                    }
                    dao.clearOutbox()
                    dao.upsertSyncState(SyncStateEntity(KEY_LAST_SYNC_AT, syncResult.syncedAtMs.toString()))
                    dao.upsertSyncState(SyncStateEntity(KEY_SYNC_WORKER_STATUS, STATUS_SYNCED))
                    Result.success(
                        workDataOf(
                            KEY_SYNCED_COUNT to syncResult.syncedEventIds.size,
                            KEY_SYNC_STATUS to STATUS_SYNCED
                        )
                    )
                }

                is RemoteSyncResult.TransientFailure -> {
                    Log.w(TAG, "Transient sync failure, scheduling retry: ${syncResult.reason}")
                    dao.upsertSyncState(
                        SyncStateEntity(KEY_SYNC_WORKER_STATUS, "$STATUS_RETRY: ${syncResult.reason}")
                    )
                    Result.retry()
                }

                is RemoteSyncResult.FirebaseNotConfigured -> {
                    Log.i(TAG, syncResult.reason)
                    dao.upsertSyncState(
                        SyncStateEntity(KEY_SYNC_WORKER_STATUS, STATUS_FIREBASE_REQUIRED)
                    )
                    Result.failure(
                        workDataOf(
                            KEY_SYNC_STATUS to STATUS_FIREBASE_REQUIRED,
                            KEY_ERROR_MESSAGE to syncResult.reason
                        )
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during Room sync worker execution", e)
            dao.upsertSyncState(
                SyncStateEntity(
                    KEY_SYNC_WORKER_STATUS,
                    "$STATUS_RETRY: ${e.message ?: "Unknown error"}"
                )
            )
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "MatchSyncWorker"
        const val KEY_SYNC_WORKER_STATUS = "sync_worker_status"
        const val KEY_LAST_SYNC_AT = "last_sync_at"
        const val KEY_SYNCED_COUNT = "synced_count"
        const val KEY_SYNC_STATUS = "sync_status"
        const val KEY_ERROR_MESSAGE = "error_message"

        const val STATUS_UP_TO_DATE = "UP_TO_DATE"
        const val STATUS_SYNCED = "SYNCED"
        const val STATUS_RETRY = "RETRY_SCHEDULED"
        const val STATUS_FIREBASE_REQUIRED = "FIREBASE_NOT_CONFIGURED"
    }
}

/**
 * Custom WorkerFactory allowing tests and DI containers to inject in-memory Room DBs
 * and a RemoteMatchSyncGateway cleanly.
 */
class MatchSyncWorkerFactory(
    private val database: BatTrackDatabase,
    private val gateway: RemoteMatchSyncGateway = UnconfiguredFirestoreSyncGateway
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when (workerClassName) {
            MatchSyncWorker::class.java.name ->
                MatchSyncWorker(appContext, workerParameters, database, gateway)
            else -> null
        }
    }
}
