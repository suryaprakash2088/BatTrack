package com.example.engine

import java.security.MessageDigest
import kotlin.math.roundToInt

data class BatterState(
    val playerId: String,
    val batOrder: Int,
    val runs: Int = 0,
    val balls: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0,
    val dots: Int = 0,
    val status: BatterStatus = BatterStatus.DID_NOT_BAT,
    val dismissalType: DismissalType? = null,
    val dismissedByBowlerId: String? = null,
    val fielderId: String? = null,
    val dismissedDeliveryId: String? = null
) {
    val strikeRate: Double
        get() = if (balls == 0) 0.0 else (runs.toDouble() / balls) * 100.0

    val boundaryPercentage: Double
        get() = if (balls == 0) 0.0 else ((fours + sixes).toDouble() / balls) * 100.0

    val dotPercentage: Double
        get() = if (balls == 0) 0.0 else (dots.toDouble() / balls) * 100.0
}

data class BowlerState(
    val playerId: String,
    val legalBalls: Int = 0,
    val maidens: Int = 0,
    val runsConceded: Int = 0,
    val wickets: Int = 0,
    val wides: Int = 0,
    val noballs: Int = 0,
    val dots: Int = 0,
    val foursConceded: Int = 0,
    val sixesConceded: Int = 0
) {
    fun oversText(ballsPerOver: Int): String = OversFormatter.format(legalBalls, ballsPerOver)

    fun economy(ballsPerOver: Int): Double =
        if (legalBalls == 0) 0.0 else (runsConceded.toDouble() * ballsPerOver) / legalBalls
}

data class BallInOver(
    val deliveryId: String,
    val label: String,
    val batRuns: Int,
    val extra: ExtraType? = null,
    val extraRuns: Int = 0,
    val isLegal: Boolean = true,
    val isBoundary: Boolean = false,
    val isWicket: Boolean = false
)

data class DeliveryRecord(
    val id: String,
    val seq: Long,
    val inningsNo: Int,
    val overNo: Int,
    val ballInOver: Int,
    val deliverySeq: Int,
    val bowlerId: String,
    val strikerId: String,
    val nonStrikerId: String,
    val batRuns: Int,
    val extraType: ExtraType?,
    val extraRuns: Int,
    val isLegal: Boolean,
    val isBoundaryFour: Boolean,
    val isBoundarySix: Boolean,
    val isFreeHit: Boolean,
    val wicketType: DismissalType?,
    val outPlayerId: String?,
    val fielderId: String?,
    val shotZone: Int?,
    val comment: String?,
    val scoreAfterRuns: Int,
    val scoreAfterWickets: Int,
    val label: String
)

data class PartnershipRecord(
    val wicketNo: Int,
    val batter1Id: String,
    val batter2Id: String,
    val runs: Int = 0,
    val balls: Int = 0,
    val batter1Runs: Int = 0,
    val batter2Runs: Int = 0,
    val extras: Int = 0
)

data class FallOfWicket(
    val wicketNo: Int,
    val score: Int,
    val overText: String,
    val playerId: String
)

data class InningsState(
    val inningsNo: Int,
    val battingTeamId: String,
    val bowlingTeamId: String,
    val runs: Int = 0,
    val wickets: Int = 0,
    val legalBalls: Int = 0,
    val extrasWide: Int = 0,
    val extrasNoball: Int = 0,
    val extrasBye: Int = 0,
    val extrasLegbye: Int = 0,
    val extrasPenalty: Int = 0,
    val strikerId: String? = null,
    val nonStrikerId: String? = null,
    val bowlerId: String? = null,
    val lastBowlerId: String? = null,
    val overBalls: List<BallInOver> = emptyList(),
    val currentOverBowlerRuns: Int = 0,
    val currentOverIllegalCount: Int = 0,
    val overComplete: Boolean = false,
    val awaitingBatterAtStrikerEnd: Boolean? = null,
    val batters: Map<String, BatterState> = emptyMap(),
    val bowlers: Map<String, BowlerState> = emptyMap(),
    val deliveries: List<DeliveryRecord> = emptyList(),
    val currentPartnership: PartnershipRecord? = null,
    val partnerships: List<PartnershipRecord> = emptyList(),
    val fallOfWickets: List<FallOfWicket> = emptyList(),
    val freeHitPending: Boolean = false,
    val targetRuns: Int? = null,
    val revisedOvers: Int? = null,
    val status: InningsStatus = InningsStatus.NOT_STARTED,
    val endReason: EndReason? = null
) {
    val totalExtras: Int
        get() = extrasWide + extrasNoball + extrasBye + extrasLegbye + extrasPenalty

    fun oversText(ballsPerOver: Int): String = OversFormatter.format(legalBalls, ballsPerOver)

    fun currentRunRate(ballsPerOver: Int): Double? =
        if (legalBalls == 0) null else (runs.toDouble() * ballsPerOver) / legalBalls

    fun requiredRuns(): Int? = targetRuns?.let { (it - runs).coerceAtLeast(0) }

    fun ballsRemaining(rules: RuleSet): Int {
        val total = (revisedOvers ?: rules.oversPerInnings) * rules.ballsPerOver
        return (total - legalBalls).coerceAtLeast(0)
    }

    fun requiredRunRate(rules: RuleSet): Double? {
        val target = targetRuns ?: return null
        val rem = ballsRemaining(rules)
        if (rem == 0) return null
        val needed = (target - runs).coerceAtLeast(0)
        return (needed.toDouble() * rules.ballsPerOver) / rem
    }

    fun projectedScore(rules: RuleSet): Int? {
        if (legalBalls < rules.ballsPerOver * 3) return null
        val crr = currentRunRate(rules.ballsPerOver) ?: return null
        val remOvers = ballsRemaining(rules).toDouble() / rules.ballsPerOver
        return (runs + crr * remOvers).roundToInt()
    }
}

data class MatchResultDraft(
    val resultType: ResultType,
    val winnerTeamId: String? = null,
    val marginType: MarginType? = null,
    val marginValue: Int? = null,
    val playerOfMatchId: String? = null,
    val summaryText: String = ""
)

data class MatchState(
    val matchId: String,
    val rules: RuleSet,
    val status: MatchStatus = MatchStatus.DRAFT,
    val sideATeamId: String = "",
    val sideBTeamId: String = "",
    val tossWinnerTeamId: String? = null,
    val tossDecision: TossDecision? = null,
    val inningsList: List<InningsState> = emptyList(),
    val currentInningsNo: Int = 0,
    val activeLeaseEpoch: Int = 1,
    val lastSeq: Long = 0L,
    val appliedEventIds: Set<String> = emptySet(),
    val resultDraft: MatchResultDraft? = null,
    val substitutions: List<Substitution> = emptyList(),
    val teamPenaltyRuns: Map<String, Int> = emptyMap()
) {
    val currentInnings: InningsState?
        get() = inningsList.firstOrNull { it.inningsNo == currentInningsNo }

    fun stateHash(): String {
        val sb = StringBuilder()
        sb.append(matchId).append('|').append(status.name).append('|').append(currentInningsNo)
        inningsList.forEach { inn ->
            sb.append('|').append(inn.inningsNo)
                .append(':').append(inn.runs)
                .append('/').append(inn.wickets)
                .append('@').append(inn.legalBalls)
                .append(':').append(inn.strikerId)
                .append(':').append(inn.nonStrikerId)
                .append(':').append(inn.bowlerId)
                .append(':').append(inn.freeHitPending)
            inn.batters.values.sortedBy { it.batOrder }.forEach { b ->
                sb.append(';').append(b.playerId).append('=').append(b.runs).append('(').append(b.balls).append(')').append(b.status.name)
            }
            inn.bowlers.values.sortedBy { it.playerId }.forEach { bw ->
                sb.append(',').append(bw.playerId).append('=').append(bw.legalBalls).append('-').append(bw.maidens).append('-').append(bw.runsConceded).append('-').append(bw.wickets)
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(16)
    }
}

sealed interface EngineResult {
    data class Ok(
        val state: MatchState,
        val signals: List<Signal> = emptyList()
    ) : EngineResult

    data class Rejected(
        val code: ErrorCode,
        val message: String
    ) : EngineResult
}

sealed interface Signal {
    data object OverCompleted : Signal
    data class WicketFell(val batterId: String, val wicketNo: Int) : Signal
    data class Milestone(val playerId: String, val runs: Int) : Signal
    data class InningsEndSuggested(val reason: EndReason) : Signal
    data object FreeHitNext : Signal
    data object SuperOverSuggested : Signal
}

object OversFormatter {
    fun format(legalBalls: Int, ballsPerOver: Int): String {
        val bpo = ballsPerOver.coerceAtLeast(1)
        val completed = legalBalls / bpo
        val remainder = legalBalls % bpo
        return "$completed.$remainder"
    }
}
