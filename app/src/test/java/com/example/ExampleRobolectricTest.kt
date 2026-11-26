package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BatTrackDatabase
import com.example.data.preferences.AppColorPalette
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemeMode
import com.example.data.repository.BatTrackRepository
import com.example.engine.*
import com.example.ui.screens.LiveScoringViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("BatTrack", appName)
    }

    @Test
    fun `offline room repository seeds and persists Match Innings Over BallEvent`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BatTrackRepository(db, ScoringEngine())
            repo.ensureSeeded()

            val summaries = repo.observeMatchSummaries().first()
            assertTrue(summaries.size >= 3)

            val live = summaries.first { it.match.status == "LIVE" }
            val beforeBundle = repo.observeMatchBundle(live.match.id).first()!!
            val beforeRuns = beforeBundle.state.currentInnings!!.runs

            val eventMatch = db.dao().observeEventMatch(live.match.id).first()
            assertNotNull(eventMatch)
            assertEquals("LIVE", eventMatch!!.status)

            val eventInnings = db.dao().observeEventInnings(live.match.id).first()
            assertTrue(eventInnings.isNotEmpty())

            val oversBefore = repo.observeOversForMatch(live.match.id).first()
            val ballsBefore = repo.observeBallEventsForMatch(live.match.id).first()
            assertTrue(oversBefore.isNotEmpty())
            assertTrue(ballsBefore.isNotEmpty())

            val res = repo.appendEvent(live.match.id) { seq ->
                Delivery(
                    id = UUID.randomUUID().toString(),
                    seq = seq,
                    batRuns = 4,
                    isBoundary = true,
                    runsRun = 0
                )
            }
            assertTrue(res is EngineResult.Ok)
            val afterBundle = repo.observeMatchBundle(live.match.id).first()!!
            assertEquals(beforeRuns + 4, afterBundle.state.currentInnings!!.runs)

            val ballsAfter = repo.observeBallEventsForMatch(live.match.id).first()
            assertEquals(ballsBefore.size + 1, ballsAfter.size)
            assertTrue(ballsAfter.last().isBoundary)
            assertEquals(4, ballsAfter.last().runsOffBat)
        } finally {
            db.close()
        }
    }

    @Test
    fun `LiveScoringViewModel processes runs wides noballs and wickets per rules`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val engine = ScoringEngine()
            val repo = BatTrackRepository(db, engine)
            repo.ensureSeeded()

            val live = repo.observeMatchSummaries().first().first { it.match.status == "LIVE" }
            val vm = LiveScoringViewModel(live.match.id, repo, engine)
            val collectJob = backgroundScope.launch { vm.bundle.collect {} }

            val initial = repo.observeMatchBundle(live.match.id).first()!!
            val initialRuns = initial.state.currentInnings!!.runs
            val initialLegalBalls = initial.state.currentInnings!!.legalBalls
            val initialWickets = initial.state.currentInnings!!.wickets

            // 1. Score 2 runs
            val runRes = vm.processRuns(2)
            assertTrue(runRes is EngineResult.Ok)
            var updated = repo.observeMatchBundle(live.match.id).first()!!.state.currentInnings!!
            assertEquals(initialRuns + 2, updated.runs)
            assertEquals(initialLegalBalls + 1, updated.legalBalls)

            // 2. Score Wide + 1 extra run (adds 1 wide penalty + 1 = 2 runs, does not consume legal ball)
            val wideRes = vm.processWide(additionalRuns = 1)
            assertTrue(wideRes is EngineResult.Ok)
            updated = repo.observeMatchBundle(live.match.id).first()!!.state.currentInnings!!
            assertEquals(initialRuns + 4, updated.runs)
            assertEquals(initialLegalBalls + 1, updated.legalBalls)

            // 3. Score No-Ball + 4 off bat (adds 1 nb penalty + 4 = 5 runs, arms Free Hit, does not consume legal ball)
            val nbRes = vm.processNoBall(runsOffBat = 4)
            assertTrue(nbRes is EngineResult.Ok)
            updated = repo.observeMatchBundle(live.match.id).first()!!.state.currentInnings!!
            assertEquals(initialRuns + 9, updated.runs)
            assertEquals(initialLegalBalls + 1, updated.legalBalls)
            assertTrue(updated.freeHitPending)

            // 4. Bowled on Free Hit must be rejected by ScoringEngine
            val nextBatterId = vm.availableNextBatters(repo.observeMatchBundle(live.match.id).first()!!).firstOrNull()?.id
            val freeHitWicket = vm.processWicket(
                dismissalType = DismissalType.BOWLED,
                outPlayerId = null,
                fielderId = null,
                runsCompleted = 0,
                extraType = null,
                nextBatterId = nextBatterId,
                nextBatterAtStrikerEnd = true
            )
            assertTrue(freeHitWicket is EngineResult.Rejected)

            // 5. Consume Free Hit with dot ball, then process valid Caught wicket
            val dotRes = vm.processRuns(0)
            assertTrue(dotRes is EngineResult.Ok)
            val wicketRes = vm.processWicket(
                dismissalType = DismissalType.CAUGHT,
                outPlayerId = null,
                fielderId = null,
                runsCompleted = 0,
                extraType = null,
                nextBatterId = nextBatterId,
                nextBatterAtStrikerEnd = true
            )
            assertTrue(wicketRes is EngineResult.Ok)
            updated = repo.observeMatchBundle(live.match.id).first()!!.state.currentInnings!!
            assertEquals(initialWickets + 1, updated.wickets)
            collectJob.cancel()
        } finally {
            db.close()
        }
    }

    @Test
    fun `AppPreferences defaults to Light theme and switches theme mode dynamic color and palettes`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(ThemeMode.LIGHT, com.example.data.preferences.UserPreferences().themeMode)

        val prefs = AppPreferences(context)
        assertEquals(ThemeMode.LIGHT, prefs.preferences.first().themeMode)

        prefs.updateTheme(ThemeMode.DARK)
        prefs.setDynamicColor(true)
        var current = prefs.preferences.first()
        assertEquals(ThemeMode.DARK, current.themeMode)
        assertTrue(current.dynamicColorEnabled)

        prefs.updateColorPalette(AppColorPalette.CRIMSON_TURF)
        current = prefs.preferences.first()
        assertEquals(AppColorPalette.CRIMSON_TURF, current.colorPalette)
        assertFalse(current.dynamicColorEnabled)
    }
}
