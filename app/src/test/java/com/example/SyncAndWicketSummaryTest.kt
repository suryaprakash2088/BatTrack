package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.BackoffPolicy
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.local.BatTrackDatabase
import com.example.data.local.PlayerEntity
import com.example.data.repository.BatTrackRepository
import com.example.data.sync.MatchSyncSnapshot
import com.example.data.sync.MatchSyncWorker
import com.example.data.sync.MatchSyncWorkerFactory
import com.example.data.sync.RemoteMatchSyncGateway
import com.example.data.sync.RemoteSyncResult
import com.example.data.sync.SyncScheduler
import com.example.data.sync.UnconfiguredFirestoreSyncGateway
import com.example.engine.BatterState
import com.example.engine.BatterStatus
import com.example.engine.DismissalType
import com.example.engine.FallOfWicket
import com.example.engine.ScoringEngine
import com.example.ui.components.WicketSummary
import com.example.ui.screens.MatchDetailAndLiveScreen
import com.example.ui.theme.BatTrackTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncAndWicketSummaryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `WicketSummary displays player name total score and handles click`() {
        val fows = listOf(
            FallOfWicket(wicketNo = 1, score = 18, overText = "1.2", playerId = "p1"),
            FallOfWicket(wicketNo = 2, score = 45, overText = "6.4", playerId = "p2")
        )
        val players = mapOf(
            "p1" to PlayerEntity("p1", fullName = "Rohan Verma", createdAt = 0L, updatedAt = 0L),
            "p2" to PlayerEntity("p2", fullName = "Aarav Patel", createdAt = 0L, updatedAt = 0L),
            "bw1" to PlayerEntity("bw1", fullName = "Raghav Pillai", createdAt = 0L, updatedAt = 0L)
        )
        val batters = mapOf(
            "p1" to BatterState("p1", 2, runs = 11, balls = 6, status = BatterStatus.OUT, dismissalType = DismissalType.BOWLED, dismissedByBowlerId = "bw1")
        )
        var clickedPlayer: String? = null

        composeTestRule.setContent {
            BatTrackTheme {
                WicketSummary(
                    fallOfWickets = fows,
                    playersById = players,
                    battersById = batters,
                    teamName = "Northside Strikers",
                    inningsNo = 1,
                    onPlayerClick = { clickedPlayer = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("wicket_summary_card_inn_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wicket_summary_player_1_1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Rohan Verma", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("18-1", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Aarav Patel", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("45-2", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("6.4 ov", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("wicket_summary_row_1_2").performClick()
        assertEquals("p2", clickedPlayer)
    }

    @Test
    fun `Completed MatchDetailAndLiveScreen integrates WicketSummary on Summary and Scorecard tabs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BatTrackRepository(db, ScoringEngine())
            val completedId = runBlocking {
                repo.ensureSeeded()
                repo.observeCompletedMatchSummaries().first().first().match.id
            }

            composeTestRule.setContent {
                BatTrackTheme {
                    MatchDetailAndLiveScreen(
                        matchId = completedId,
                        initialLiveMode = false,
                        repository = repo,
                        isGuest = false,
                        onBack = {},
                        onOpenScoring = {},
                        onOpenPlayer = {}
                    )
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("summary_lazy_column").assertExists()
                    true
                }.getOrDefault(false)
            }
            composeTestRule.waitForIdle()

            // Verify WicketSummary appears in SummaryTab for completed match innings
            composeTestRule.onNodeWithTag("summary_lazy_column")
                .performScrollToNode(hasTestTag("wicket_summary_card_inn_1"))
            composeTestRule.onNodeWithTag("wicket_summary_card_inn_1").assertIsDisplayed()
            composeTestRule.onNodeWithText("Rohan Verma", substring = true).assertIsDisplayed()
            composeTestRule.onNodeWithText("18-1", substring = true).assertIsDisplayed()

            composeTestRule.onNodeWithTag("summary_lazy_column")
                .performScrollToNode(hasTestTag("wicket_summary_card_inn_2"))
            composeTestRule.onNodeWithTag("wicket_summary_card_inn_2").assertIsDisplayed()
            composeTestRule.onNodeWithText("Vivek Menon", substring = true).assertIsDisplayed()
            composeTestRule.onNodeWithText("Ankit Bose", substring = true).assertIsDisplayed()

            // Switch to Scorecard tab and verify WicketSummary is integrated there too
            composeTestRule.onNodeWithTag("match_tab_scorecard").performScrollTo().performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("scorecard_lazy_column").assertExists()
                    true
                }.getOrDefault(false)
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("scorecard_lazy_column")
                .performScrollToNode(hasTestTag("wicket_summary_card_inn_1"))
            composeTestRule.onNodeWithTag("wicket_summary_card_inn_1").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    fun `MatchSyncWorker synchronizes pending Room events and Match graphs through gateway`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BatTrackRepository(db, ScoringEngine())
            repo.ensureSeeded()
            val pendingBefore = db.dao().getPendingEventsSync()
            assertTrue(pendingBefore.isNotEmpty())

            var capturedBatches: List<MatchSyncSnapshot> = emptyList()
            val fakeSuccessGateway = object : RemoteMatchSyncGateway {
                override val isCloudConfigured: Boolean = true
                override suspend fun pushPendingBatches(batches: List<MatchSyncSnapshot>): RemoteSyncResult {
                    capturedBatches = batches
                    val ids = batches.flatMap { b -> b.pendingEvents.map { it.id } }
                    return RemoteSyncResult.Synced(
                        syncedEventIds = ids,
                        syncedMatchCount = batches.size,
                        syncedAtMs = 1_750_000_000_000L
                    )
                }
            }

            val worker = TestListenableWorkerBuilder<MatchSyncWorker>(context)
                .setWorkerFactory(MatchSyncWorkerFactory(db, fakeSuccessGateway))
                .build()

            val result = worker.doWork()
            assertTrue(result is ListenableWorker.Result.Success)
            assertTrue(capturedBatches.isNotEmpty())
            assertTrue(capturedBatches.first().ballEvents.isNotEmpty())
            assertTrue(capturedBatches.first().overs.isNotEmpty())
            assertTrue(db.dao().getPendingEventsSync().isEmpty())

            val statusEntry = db.dao().observeSyncState().first()
                .firstOrNull { it.key == MatchSyncWorker.KEY_SYNC_WORKER_STATUS }
            assertEquals(MatchSyncWorker.STATUS_SYNCED, statusEntry?.value)
        } finally {
            db.close()
        }
    }

    @Test
    fun `MatchSyncWorker retries on transient failure and preserves Room pending queue when Firebase unconfigured`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BatTrackRepository(db, ScoringEngine())
            repo.ensureSeeded()
            val pendingCount = db.dao().getPendingEventsSync().size
            assertTrue(pendingCount > 0)

            val transientGateway = object : RemoteMatchSyncGateway {
                override val isCloudConfigured: Boolean = true
                override suspend fun pushPendingBatches(batches: List<MatchSyncSnapshot>): RemoteSyncResult =
                    RemoteSyncResult.TransientFailure("Network timeout")
            }

            val retryWorker = TestListenableWorkerBuilder<MatchSyncWorker>(context)
                .setWorkerFactory(MatchSyncWorkerFactory(db, transientGateway))
                .build()
            assertEquals(ListenableWorker.Result.retry(), retryWorker.doWork())
            assertEquals(pendingCount, db.dao().getPendingEventsSync().size)

            val unconfiguredWorker = TestListenableWorkerBuilder<MatchSyncWorker>(context)
                .setWorkerFactory(MatchSyncWorkerFactory(db, UnconfiguredFirestoreSyncGateway))
                .build()
            val unconfiguredResult = unconfiguredWorker.doWork()
            assertTrue(unconfiguredResult is ListenableWorker.Result.Failure)
            assertEquals(pendingCount, db.dao().getPendingEventsSync().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `SyncScheduler enforces CONNECTED network constraint and enqueues unique WorkManager sync`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)

        val scheduler = SyncScheduler(context)
        val immediateReq = scheduler.buildImmediateSyncRequest()
        assertEquals(NetworkType.CONNECTED, immediateReq.workSpec.constraints.requiredNetworkType)
        assertEquals(BackoffPolicy.EXPONENTIAL, immediateReq.workSpec.backoffPolicy)

        val periodicReq = scheduler.buildPeriodicSyncRequest()
        assertEquals(NetworkType.CONNECTED, periodicReq.workSpec.constraints.requiredNetworkType)
        assertTrue(periodicReq.workSpec.isPeriodic)

        val wm = WorkManager.getInstance(context)
        scheduler.enqueueImmediateSync(wm)
        val workInfos = wm.getWorkInfosForUniqueWork(SyncScheduler.UNIQUE_IMMEDIATE_WORK_NAME).get()
        assertTrue(workInfos.isNotEmpty())
        assertTrue(
            workInfos.first().state == WorkInfo.State.ENQUEUED ||
                workInfos.first().state == WorkInfo.State.RUNNING ||
                workInfos.first().state == WorkInfo.State.FAILED
        )
    }
}
