package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BallEvent
import com.example.data.local.BatTrackDatabase
import com.example.data.local.Innings
import com.example.data.local.Match
import com.example.data.local.Over
import com.example.data.repository.BatTrackRepository
import com.example.data.repository.EventSourcedMatchRepository
import com.example.engine.DismissalType
import com.example.engine.EngineResult
import com.example.engine.ScoringEngine
import com.example.ui.components.MatchSummaryCard
import com.example.ui.components.computeRunRateSeries
import com.example.ui.screens.CompletedMatchesScreen
import com.example.ui.screens.LiveScoreboardScreen
import com.example.ui.screens.LiveScoringViewModel
import com.example.ui.screens.MatchDetailAndLiveScreen
import com.example.ui.theme.BatTrackTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveScoreboardAndCrudTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `EventSourcedMatchRepository handles full CRUD for Match Innings Over and BallEvent`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = EventSourcedMatchRepository(db.eventSourcedDao())
            val now = 1_700_000_000_000L

            // CREATE
            val match = Match(
                matchId = "m_crud_1",
                teamAId = "t_a",
                teamBId = "t_b",
                ruleSetId = "rule_std",
                oversPerInnings = 20,
                ballsPerOver = 6,
                status = "LIVE",
                currentInningsNo = 1,
                venue = "City Oval",
                createdAt = now,
                updatedAt = now
            )
            repo.createMatch(match)

            val innings = Innings(
                inningsId = "m_crud_1_inn_1",
                matchId = "m_crud_1",
                inningsNo = 1,
                battingTeamId = "t_a",
                bowlingTeamId = "t_b",
                totalRuns = 10,
                wicketsLost = 0,
                legalBalls = 6,
                extrasTotal = 1,
                targetRuns = null,
                status = "IN_PROGRESS"
            )
            repo.createInnings(innings)

            val over = Over(
                overId = "m_crud_1_inn_1_ov_0",
                matchId = "m_crud_1",
                inningsId = "m_crud_1_inn_1",
                overNumber = 1,
                bowlerId = "bowler_1",
                runsScored = 10,
                wicketsTaken = 0,
                legalBallsCount = 6,
                isMaiden = false,
                isCompleted = true
            )
            repo.createOver(over)

            val ball = BallEvent(
                eventId = "ev_ball_1",
                matchId = "m_crud_1",
                inningsId = "m_crud_1_inn_1",
                overId = "m_crud_1_inn_1_ov_0",
                overNumber = 1,
                ballInOver = 1,
                sequenceNumber = 1L,
                eventType = "DELIVERY",
                strikerId = "bat_1",
                nonStrikerId = "bat_2",
                bowlerId = "bowler_1",
                runsOffBat = 4,
                isBoundary = true,
                timestamp = now
            )
            repo.createBallEvent(ball)

            // READ
            assertEquals("City Oval", repo.getMatch("m_crud_1")?.venue)
            assertEquals(10, repo.getInnings("m_crud_1_inn_1")?.totalRuns)
            assertEquals(1, repo.observeOversForInnings("m_crud_1_inn_1").first().size)
            assertEquals(4, repo.observeBallEventsForOver("m_crud_1_inn_1_ov_0").first().single().runsOffBat)

            // UPDATE
            repo.updateMatch(match.copy(status = "COMPLETED", updatedAt = now + 5000))
            assertEquals("COMPLETED", repo.observeMatch("m_crud_1").first()?.status)

            repo.updateInnings(innings.copy(totalRuns = 16, wicketsLost = 1))
            assertEquals(16, repo.getInnings("m_crud_1_inn_1")?.totalRuns)

            repo.updateOver(over.copy(runsScored = 16, wicketsTaken = 1))
            assertEquals(1, repo.getOver("m_crud_1_inn_1_ov_0")?.wicketsTaken)

            repo.updateBallEvent(ball.copy(runsOffBat = 6))
            assertEquals(6, repo.getBallEvent("ev_ball_1")?.runsOffBat)
            repo.voidBallEvent("ev_ball_1", voided = true)
            assertTrue(repo.getBallEvent("ev_ball_1")?.isVoided == true)

            // DELETE (individual + cascade)
            repo.deleteBallEventById("ev_ball_1")
            assertNull(repo.getBallEvent("ev_ball_1"))

            repo.deleteOverById("m_crud_1_inn_1_ov_0")
            assertNull(repo.getOver("m_crud_1_inn_1_ov_0"))

            repo.deleteInningsById("m_crud_1_inn_1")
            assertNull(repo.getInnings("m_crud_1_inn_1"))

            repo.deleteMatchGraph("m_crud_1")
            assertNull(repo.getMatch("m_crud_1"))
            assertTrue(repo.observeAllMatches().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `LiveScoreboardScreen observes LiveScoringViewModel and displays runs wickets and current over`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val engine = ScoringEngine()
            val repo = BatTrackRepository(db, engine)
            val liveMatchId = runBlocking {
                repo.ensureSeeded()
                repo.observeMatchSummaries().first().first { it.match.status == "LIVE" }.match.id
            }
            val initialBundle = runBlocking { repo.observeMatchBundle(liveMatchId).first()!! }
            val expectedInn = initialBundle.state.currentInnings!!
            val vm = LiveScoringViewModel(liveMatchId, repo, engine)

            composeTestRule.setContent {
                BatTrackTheme {
                    LiveScoreboardScreen(
                        viewModel = vm,
                        isGuest = false,
                        onBack = {},
                        onOpenScoring = {},
                        onOpenScorecard = {},
                        onOpenPlayer = {}
                    )
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("score_hero_text").assertExists()
                    true
                }.getOrDefault(false)
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("score_hero_text")
                .assertIsDisplayed()
                .assertTextContains("${expectedInn.runs}/${expectedInn.wickets}")

            composeTestRule.onNodeWithTag("scoreboard_current_over_card").assertIsDisplayed()
            composeTestRule.onNodeWithTag("scoreboard_current_over_label").assertIsDisplayed()
            composeTestRule.onNodeWithTag("scoreboard_batters_card").performScrollTo().assertIsDisplayed()

            // Mutate via ViewModel and verify scoreboard & Last 5 Balls list update reactively
            runBlocking {
                vm.processRuns(4)
                vm.processWide(additionalRuns = 1)
            }
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("score_hero_text")
                        .assertTextContains("${expectedInn.runs + 6}/${expectedInn.wickets}")
                    true
                }.getOrDefault(false)
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("scoreboard_last_five_balls_card").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithTag("last_ball_item_0").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithText("Wide (+2)", substring = true).assertExists()
            composeTestRule.onNodeWithTag("last_ball_item_4").performScrollTo().assertIsDisplayed()
            assertNotNull(runBlocking { db.eventSourcedDao().getMatchById(liveMatchId) })
        } finally {
            db.close()
        }
    }

    @Test
    fun `CompletedMatchesScreen fetches historical completed matches from Room via BatTrackRepository`() {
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
                    CompletedMatchesScreen(
                        repository = repo,
                        onBack = {},
                        onOpenMatchDetail = {}
                    )
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("completed_match_card_$completedId").assertExists()
                    true
                }.getOrDefault(false)
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("completed_match_card_$completedId").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    fun `Completed MatchDetailAndLiveScreen displays Vico RunRateProgressionChart and computes accurate CRR`() {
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
            val bundle = runBlocking { repo.observeMatchBundle(completedId).first()!! }
            val firstInn = bundle.state.inningsList.first()
            val rrSeries = computeRunRateSeries(firstInn, bundle.rules.ballsPerOver)
            assertEquals(2, rrSeries.size)
            assertEquals(1, rrSeries[0].overNumber)
            assertEquals(17.0, rrSeries[0].runRate, 0.01)
            assertEquals(2, rrSeries[1].overNumber)
            assertEquals(16.0, rrSeries[1].runRate, 0.01)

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
            composeTestRule.onNodeWithTag("summary_lazy_column")
                .performScrollToNode(hasTestTag("summary_run_rate_card"))
            composeTestRule.onNodeWithTag("summary_run_rate_card").assertIsDisplayed()
            composeTestRule.onNodeWithTag("run_rate_progression_chart").assertIsDisplayed()

            // Switch to Charts tab and confirm Vico RunRateProgressionChart is rendered there too
            composeTestRule.onNodeWithTag("match_tab_charts").performScrollTo().performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("charts_run_rate_card").assertExists()
                    true
                }.getOrDefault(false)
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("charts_run_rate_card").assertIsDisplayed()
            composeTestRule.onNodeWithTag("run_rate_progression_chart").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    fun `MatchSummaryCard displays teams final score date result and handles clicks`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BatTrackRepository(db, ScoringEngine())
            val summary = runBlocking {
                repo.ensureSeeded()
                repo.observeCompletedMatchSummaries().first().first()
            }
            var clicked = false

            composeTestRule.setContent {
                BatTrackTheme {
                    MatchSummaryCard(
                        summary = summary,
                        onClick = { clicked = true }
                    )
                }
            }

            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("match_summary_card_${summary.match.id}").assertIsDisplayed()
            composeTestRule.onNodeWithTag("match_summary_date_${summary.match.id}", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("match_summary_result_${summary.match.id}", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithText(summary.teamA!!.name, substring = true).assertIsDisplayed()
            composeTestRule.onNodeWithText(summary.teamB!!.name, substring = true).assertIsDisplayed()
            summary.result?.summaryText?.let { resText ->
                composeTestRule.onNodeWithText(resText, substring = true).assertIsDisplayed()
            }

            composeTestRule.onNodeWithTag("match_summary_card_${summary.match.id}").performClick()
            assertTrue(clicked)
        } finally {
            db.close()
        }
    }

    @Test
    fun `LiveScoringViewModel undoLastBall removes last BallEvent from Room and recalculates innings state`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val engine = ScoringEngine()
            val repo = BatTrackRepository(db, engine)
            repo.ensureSeeded()

            val liveMatchId = repo.observeMatchSummaries().first().first { it.match.status == "LIVE" }.match.id
            val vm = LiveScoringViewModel(liveMatchId, repo, engine)

            val beforeBundle = repo.observeMatchBundle(liveMatchId).first()!!
            val beforeInn = beforeBundle.state.currentInnings!!
            val beforeBalls = db.eventSourcedDao().observeBallEventsForMatch(liveMatchId).first()
            val beforeInningsRow = db.eventSourcedDao().observeInningsForMatch(liveMatchId).first()
                .first { it.inningsNo == beforeInn.inningsNo }

            // Add 3 deliveries: 4 runs, Wide (+1 extra), and Caught wicket
            assertTrue(vm.processRuns(4) is EngineResult.Ok)
            assertTrue(vm.processWide(additionalRuns = 1) is EngineResult.Ok)
            val nextBatterId = vm.availableNextBatters(repo.observeMatchBundle(liveMatchId).first()!!).first().id
            assertTrue(
                vm.processWicket(
                    dismissalType = DismissalType.CAUGHT,
                    outPlayerId = null,
                    fielderId = null,
                    runsCompleted = 0,
                    extraType = null,
                    nextBatterId = nextBatterId,
                    nextBatterAtStrikerEnd = true
                ) is EngineResult.Ok
            )

            val afterAddBalls = db.eventSourcedDao().observeBallEventsForMatch(liveMatchId).first()
            assertEquals(beforeBalls.size + 3, afterAddBalls.size)
            val wicketBallId = afterAddBalls.last().eventId
            val wideBallId = afterAddBalls[afterAddBalls.size - 2].eventId
            val fourBallId = afterAddBalls[afterAddBalls.size - 3].eventId

            val afterAddInningsRow = db.eventSourcedDao().observeInningsForMatch(liveMatchId).first()
                .first { it.inningsNo == beforeInn.inningsNo }
            assertEquals(beforeInningsRow.totalRuns + 6, afterAddInningsRow.totalRuns)
            assertEquals(beforeInningsRow.wicketsLost + 1, afterAddInningsRow.wicketsLost)
            assertEquals(beforeInningsRow.legalBalls + 2, afterAddInningsRow.legalBalls)

            // Undo 1: removes wicket BallEvent from Room and restores wickets & legalBalls
            assertTrue(vm.undoLastBall() is EngineResult.Ok)
            assertNull(db.eventSourcedDao().getBallEventById(wicketBallId))
            val ballsAfterUndo1 = db.eventSourcedDao().observeBallEventsForMatch(liveMatchId).first()
            assertEquals(beforeBalls.size + 2, ballsAfterUndo1.size)
            val innAfterUndo1 = db.eventSourcedDao().observeInningsForMatch(liveMatchId).first()
                .first { it.inningsNo == beforeInn.inningsNo }
            assertEquals(beforeInningsRow.wicketsLost, innAfterUndo1.wicketsLost)
            assertEquals(beforeInningsRow.legalBalls + 1, innAfterUndo1.legalBalls)
            assertEquals(beforeInningsRow.totalRuns + 6, innAfterUndo1.totalRuns)

            // Undo 2: removes wide BallEvent from Room and restores runs & extras
            assertTrue(vm.undoLastBall() is EngineResult.Ok)
            assertNull(db.eventSourcedDao().getBallEventById(wideBallId))
            val innAfterUndo2 = db.eventSourcedDao().observeInningsForMatch(liveMatchId).first()
                .first { it.inningsNo == beforeInn.inningsNo }
            assertEquals(beforeInningsRow.totalRuns + 4, innAfterUndo2.totalRuns)
            assertEquals(beforeInningsRow.extrasTotal, innAfterUndo2.extrasTotal)

            // Undo 3: removes 4-run BallEvent from Room and restores exact initial innings state
            assertTrue(vm.undoLastBall() is EngineResult.Ok)
            assertNull(db.eventSourcedDao().getBallEventById(fourBallId))
            val ballsAfterUndo3 = db.eventSourcedDao().observeBallEventsForMatch(liveMatchId).first()
            assertEquals(beforeBalls.size, ballsAfterUndo3.size)
            val innAfterUndo3 = db.eventSourcedDao().observeInningsForMatch(liveMatchId).first()
                .first { it.inningsNo == beforeInn.inningsNo }
            assertEquals(beforeInningsRow.totalRuns, innAfterUndo3.totalRuns)
            assertEquals(beforeInningsRow.wicketsLost, innAfterUndo3.wicketsLost)
            assertEquals(beforeInningsRow.legalBalls, innAfterUndo3.legalBalls)
            assertEquals(beforeInningsRow.extrasTotal, innAfterUndo3.extrasTotal)
        } finally {
            db.close()
        }
    }
}
