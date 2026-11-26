package com.example.data.sync

import com.example.data.local.BallEvent
import com.example.data.local.Innings
import com.example.data.local.Match
import com.example.data.local.MatchResultEntity
import com.example.data.local.Over
import com.example.data.local.ScoringEventEntity

/**
 * Snapshot of unsynced Room match state and pending scoring events ready for remote synchronization.
 */
data class MatchSyncSnapshot(
    val match: Match,
    val innings: List<Innings>,
    val overs: List<Over>,
    val ballEvents: List<BallEvent>,
    val pendingEvents: List<ScoringEventEntity>,
    val result: MatchResultEntity?
)

/**
 * Result of pushing local Room batches to a remote cloud backend.
 */
sealed interface RemoteSyncResult {
    data class Synced(
        val syncedEventIds: List<String>,
        val syncedMatchCount: Int,
        val syncedAtMs: Long
    ) : RemoteSyncResult

    data class TransientFailure(val reason: String) : RemoteSyncResult

    data class FirebaseNotConfigured(val reason: String) : RemoteSyncResult
}

/**
 * Abstraction for remote cloud persistence (Firebase Firestore when provisioned).
 */
interface RemoteMatchSyncGateway {
    val isCloudConfigured: Boolean
    suspend fun pushPendingBatches(batches: List<MatchSyncSnapshot>): RemoteSyncResult
}

/**
 * Fallback gateway used when Firebase Firestore has not been provisioned.
 * Keeps all pending events queued safely in Room without making unprovisioned cloud calls.
 */
object UnconfiguredFirestoreSyncGateway : RemoteMatchSyncGateway {
    override val isCloudConfigured: Boolean = false

    override suspend fun pushPendingBatches(batches: List<MatchSyncSnapshot>): RemoteSyncResult {
        return RemoteSyncResult.FirebaseNotConfigured(
            "Firebase Firestore setup is not enabled. ${batches.sumOf { it.pendingEvents.size }} event(s) remain queued safely in Room."
        )
    }
}
