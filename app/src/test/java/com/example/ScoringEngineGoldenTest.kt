package com.example

import com.example.engine.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Verifies all 18 golden-file acceptance scenarios (T01..T18) from BatTrack PRD Section 8.11.
 */
class ScoringEngineGoldenTest {

    private val engine = ScoringEngine()
    private val rules = PresetRuleSets.Standard

    private fun startMatch(customRules: RuleSet = rules): MatchState {
        val ev1 = MatchStarted("e1", 1, "teamA", "teamB", "teamA", TossDecision.BAT)
        val ev2 = InningsStarted("e2", 2, 1, "teamA", "teamB", "p1", "p2", "b1")
        return (engine.replay("m1", customRules, listOf(ev1, ev2)) as EngineResult.Ok).state
    }

    @Test
    fun `T01 single off bat on ball 1 swaps strike`() {
        val s0 = startMatch()
        val ok = engine.reduce(s0, Delivery("d1", 3, batRuns = 1, runsRun = 1)) as EngineResult.Ok
        val inn = ok.state.currentInnings!!
        assertEquals(1, inn.runs)
        assertEquals(1, inn.batters["p1"]!!.balls)
        assertEquals("p2", inn.strikerId)
        assertEquals("p1", inn.nonStrikerId)
    }

    @Test
    fun `T02 four boundary increments fours and keeps strike`() {
        val s0 = startMatch()
        val ok = engine.reduce(s0, Delivery("d1", 3, batRuns = 4, isBoundary = true, runsRun = 0)) as EngineResult.Ok
        val inn = ok.state.currentInnings!!
        assertEquals(4, inn.runs)
        assertEquals(1, inn.batters["p1"]!!.fours)
        assertEquals("p1", inn.strikerId)
    }

    @Test
    fun `T03 wide with no extra runs`() {
        val s0 = startMatch()
        val ok = engine.reduce(s0, Delivery("d1", 3, batRuns = 0, extra = ExtraType.WIDE, extraRuns = 1, runsRun = 0)) as EngineResult.Ok
        val inn = ok.state.currentInnings!!
        assertEquals(1, inn.runs)
        assertEquals(1, inn.bowlers["b1"]!!.runsConceded)
        assertEquals(0, inn.legalBalls)
        assertEquals(0, inn.batters["p1"]!!.balls)
    }

    @Test
    fun `T04 wide plus 2 runs run keeps strike`() {
        val s0 = startMatch()
        val ok = engine.reduce(s0, Delivery("d1", 3, batRuns = 0, extra = ExtraType.WIDE, extraRuns = 3, runsRun = 2)) as EngineResult.Ok
        val inn = ok.state.currentInnings!!
        assertEquals(3, inn.runs)
        assertEquals("p1", inn.strikerId)
    }

    @Test
    fun `T05 noball bat hits 6 sets free hit`() {
        val s0 = startMatch()
        val ok = engine.reduce(s0, Delivery("d1", 3, batRuns = 6, extra = ExtraType.NOBALL, extraRuns = 1, isBoundary = true, runsRun = 0)) as EngineResult.Ok
        val inn = ok.state.currentInnings!!
        assertEquals(7, inn.runs)
        assertEquals(6, inn.batters["p1"]!!.runs)
        assertEquals(7, inn.bowlers["b1"]!!.runsConceded)
        assertEquals(0, inn.legalBalls)
        assertTrue(inn.freeHitPending)
        assertTrue(ok.signals.contains(Signal.FreeHitNext))
    }

    @Test
    fun `T06 free hit rejects bowled and legal ball clears free hit`() {
        val s0 = startMatch()
        val s1 = (engine.reduce(s0, Delivery("d1", 3, batRuns = 0, extra = ExtraType.NOBALL, extraRuns = 1, runsRun = 0)) as EngineResult.Ok).state
        val rejected = engine.reduce(s1, Delivery("d2", 4, batRuns = 0, wicket = WicketInput(DismissalType.BOWLED)))
        assertTrue(rejected is EngineResult.Rejected)
        assertEquals(ErrorCode.E_INVALID_DISMISSAL, (rejected as EngineResult.Rejected).code)

        val cleared = engine.reduce(s1, Delivery("d3", 4, batRuns = 0)) as EngineResult.Ok
        assertFalse(cleared.state.currentInnings!!.freeHitPending)
    }

    @Test
    fun `T07 free hit run out is out and bowler not credited`() {
        val s0 = startMatch()
        val s1 = (engine.reduce(s0, Delivery("d1", 3, batRuns = 0, extra = ExtraType.NOBALL, extraRuns = 1, runsRun = 0)) as EngineResult.Ok).state
        val ok = engine.reduce(s1, Delivery("d2", 4, batRuns = 0, wicket = WicketInput(DismissalType.RUN_OUT, outPlayerId = "p1", nextBatterId = "p3"))) as EngineResult.Ok
        val inn = ok.state.currentInnings!!
        assertEquals(1, inn.wickets)
        assertEquals(0, inn.bowlers["b1"]!!.wickets)
        assertFalse(inn.freeHitPending)
    }

    @Test
    fun `T08 bye 1 on 6th legal ball keeps original striker`() {
        var st = startMatch()
        repeat(5) { i ->
            st = (engine.reduce(st, Delivery("d$i", 3L + i, batRuns = 0)) as EngineResult.Ok).state
        }
        val ok = engine.reduce(st, Delivery("d6", 8, batRuns = 0, extra = ExtraType.BYE, extraRuns = 1, runsRun = 1)) as EngineResult.Ok
        val inn = ok.state.currentInnings!!
        assertEquals(1, inn.runs)
        assertEquals("p1", inn.strikerId)
        assertTrue(ok.signals.contains(Signal.OverCompleted))
    }

    @Test
    fun `T09 over of 5 dots plus 1 leg bye is maiden`() {
        var st = startMatch()
        repeat(5) { i ->
            st = (engine.reduce(st, Delivery("d$i", 3L + i, batRuns = 0)) as EngineResult.Ok).state
        }
        val ok = engine.reduce(st, Delivery("d6", 8, batRuns = 0, extra = ExtraType.LEGBYE, extraRuns = 1, runsRun = 1)) as EngineResult.Ok
        assertEquals(1, ok.state.currentInnings!!.bowlers["b1"]!!.maidens)
    }

    @Test
    fun `T10 caught with crossed flag places new batter at selected end`() {
        val s0 = startMatch()
        val ok = engine.reduce(
            s0,
            Delivery(
                "d1", 3, batRuns = 0,
                wicket = WicketInput(DismissalType.CAUGHT, fielderId = "b2", nextBatterId = "p3", nextBatterAtStrikerEnd = false)
            )
        ) as EngineResult.Ok
        val inn = ok.state.currentInnings!!
        assertEquals(1, inn.fallOfWickets.size)
        assertEquals("p2", inn.strikerId)
        assertEquals("p3", inn.nonStrikerId)
    }

    @Test
    fun `T11 tenth wicket falls suggests ALL_OUT without batter arrived`() {
        var st = startMatch()
        for (i in 1..9) {
            st = (engine.reduce(st, Delivery("w$i", 2L + i, batRuns = 0, wicket = WicketInput(DismissalType.BOWLED, nextBatterId = "p${i + 2}"))) as EngineResult.Ok).state
            if (i % 6 == 0) {
                st = (engine.reduce(st, BowlerSelected("bw$i", 100L + i, "b${(i / 6) + 2}")) as EngineResult.Ok).state
            }
        }
        val ok = engine.reduce(st, Delivery("w10", 200, batRuns = 0, wicket = WicketInput(DismissalType.BOWLED))) as EngineResult.Ok
        assertTrue(ok.signals.contains(Signal.InningsEndSuggested(EndReason.ALL_OUT)))
    }

    @Test
    fun `T12 chase reaches target suggests TARGET_REACHED`() {
        val events = listOf(
            MatchStarted("e1", 1, "teamA", "teamB", "teamA", TossDecision.BAT),
            InningsStarted("e2", 2, 1, "teamA", "teamB", "p1", "p2", "b1"),
            Delivery("e3", 3, batRuns = 4, isBoundary = true, runsRun = 0),
            InningsEnded("e4", 4, EndReason.DECLARED),
            InningsStarted("e5", 5, 2, "teamB", "teamA", "b1", "b2", "p1", targetRuns = 5),
            Delivery("e6", 6, batRuns = 6, isBoundary = true, runsRun = 0)
        )
        val res = engine.replay("m1", rules, events) as EngineResult.Ok
        assertTrue(res.signals.contains(Signal.InningsEndSuggested(EndReason.TARGET_REACHED)))
    }

    @Test
    fun `T13 undo wicket restores batter wickets and partnership`() {
        val events = listOf(
            MatchStarted("e1", 1, "teamA", "teamB", "teamA", TossDecision.BAT),
            InningsStarted("e2", 2, 1, "teamA", "teamB", "p1", "p2", "b1"),
            Delivery("d1", 3, batRuns = 4, isBoundary = true),
            Delivery("d2", 4, batRuns = 0, wicket = WicketInput(DismissalType.BOWLED, nextBatterId = "p3")),
            EventVoided("v1", 5, targetEventId = "d2")
        )
        val res = engine.replay("m1", rules, events) as EngineResult.Ok
        val inn = res.state.currentInnings!!
        assertEquals(0, inn.wickets)
        assertEquals(0, inn.bowlers["b1"]!!.wickets)
        assertEquals("p1", inn.strikerId)
        assertEquals(BatterStatus.BATTING, inn.batters["p1"]!!.status)
    }

    @Test
    fun `T14 edit historical ball recomputes score and strike`() {
        val d1 = Delivery("d1", 3, batRuns = 1, runsRun = 1)
        val d2 = Delivery("d2", 4, batRuns = 0)
        val edit = EventVoided("v1", 5, targetEventId = "d1", replacementEvent = Delivery("d1_edit", 3, batRuns = 4, isBoundary = true, runsRun = 0))
        val events = listOf(
            MatchStarted("e1", 1, "teamA", "teamB", "teamA", TossDecision.BAT),
            InningsStarted("e2", 2, 1, "teamA", "teamB", "p1", "p2", "b1"),
            d1, d2, edit
        )
        val res = engine.replay("m1", rules, events) as EngineResult.Ok
        val inn = res.state.currentInnings!!
        assertEquals(4, inn.runs)
        assertEquals("p1", inn.strikerId)
    }

    @Test
    fun `T15 bowler exceeding max overs rejected with E_BOWLER_QUOTA`() {
        val customRules = PresetRuleSets.Street.copy(oversPerInnings = 10, maxOversPerBowler = 1)
        var st = startMatch(customRules)
        repeat(6) { i -> st = (engine.reduce(st, Delivery("d$i", 3L + i, 0)) as EngineResult.Ok).state }
        st = (engine.reduce(st, BowlerSelected("bw2", 10, "b2")) as EngineResult.Ok).state
        repeat(6) { i -> st = (engine.reduce(st, Delivery("e$i", 11L + i, 0)) as EngineResult.Ok).state }
        val rejected = engine.reduce(st, BowlerSelected("bw3", 20, "b1"))
        assertTrue(rejected is EngineResult.Rejected)
        assertEquals(ErrorCode.E_BOWLER_QUOTA, (rejected as EngineResult.Rejected).code)
    }

    @Test
    fun `T16 offline 40 events produce identical stateHash on replay`() {
        val events = mutableListOf<ScoringEvent>(
            MatchStarted("e1", 1, "teamA", "teamB", "teamA", TossDecision.BAT),
            InningsStarted("e2", 2, 1, "teamA", "teamB", "p1", "p2", "b1")
        )
        var seq = 3L
        var bowlerIdx = 1
        repeat(38) { idx ->
            events += Delivery("d$idx", seq++, batRuns = idx % 4, runsRun = idx % 4)
            if ((idx + 1) % 6 == 0) {
                bowlerIdx = if (bowlerIdx == 1) 2 else 1
                events += BowlerSelected("bw$idx", seq++, "b$bowlerIdx")
            }
        }
        val r1 = engine.replay("m1", rules, events) as EngineResult.Ok
        val r2 = engine.replay("m1", rules, events) as EngineResult.Ok
        assertEquals(r1.state.stateHash(), r2.state.stateHash())
    }

    @Test
    fun `T17 duplicate event id is idempotent`() {
        val s0 = startMatch()
        val d = Delivery("dup_1", 3, batRuns = 4, isBoundary = true)
        val s1 = (engine.reduce(s0, d) as EngineResult.Ok).state
        val s2 = (engine.reduce(s1, d) as EngineResult.Ok).state
        assertEquals(4, s2.currentInnings!!.runs)
        assertEquals(1, s2.currentInnings!!.deliveries.size)
    }

    @Test
    fun `T18 tied scores suggest super over when enabled`() {
        val superRules = PresetRuleSets.Short.copy(superOverEnabled = true)
        val events = listOf(
            MatchStarted("e1", 1, "teamA", "teamB", "teamA", TossDecision.BAT),
            InningsStarted("e2", 2, 1, "teamA", "teamB", "p1", "p2", "b1"),
            Delivery("e3", 3, batRuns = 4, isBoundary = true),
            InningsEnded("e4", 4, EndReason.DECLARED),
            InningsStarted("e5", 5, 2, "teamB", "teamA", "b1", "b2", "p1", targetRuns = 5),
            Delivery("e6", 6, batRuns = 4, isBoundary = true),
            InningsEnded("e7", 7, EndReason.OVERS_DONE)
        )
        val res = engine.replay("m1", superRules, events) as EngineResult.Ok
        assertEquals(ResultType.TIE, res.state.resultDraft?.resultType)
        assertTrue(res.signals.contains(Signal.SuperOverSuggested))
    }
}
