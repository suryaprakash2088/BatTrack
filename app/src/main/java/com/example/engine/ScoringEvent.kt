package com.example.engine

data class WicketInput(
    val type: DismissalType,
    val outPlayerId: String? = null,
    val fielderId: String? = null,
    val nextBatterId: String? = null,
    val nextBatterAtStrikerEnd: Boolean? = null
)

sealed interface ScoringEvent {
    val id: String
    val seq: Long
    val schemaVersion: Int
    val clientTs: Long
    val leaseEpoch: Int
}

data class MatchStarted(
    override val id: String,
    override val seq: Long,
    val sideATeamId: String,
    val sideBTeamId: String,
    val tossWinnerTeamId: String,
    val decision: TossDecision,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class InningsStarted(
    override val id: String,
    override val seq: Long,
    val inningsNo: Int,
    val battingTeamId: String,
    val bowlingTeamId: String,
    val strikerId: String,
    val nonStrikerId: String,
    val bowlerId: String,
    val targetRuns: Int? = null,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class Delivery(
    override val id: String,
    override val seq: Long,
    val batRuns: Int,
    val extra: ExtraType? = null,
    val extraRuns: Int = 0,
    val isBoundary: Boolean = false,
    val wicket: WicketInput? = null,
    val shotZone: Int? = null,
    val runsRun: Int = if (isBoundary) 0 else batRuns,
    val comment: String? = null,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class BowlerSelected(
    override val id: String,
    override val seq: Long,
    val bowlerId: String,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class BatterArrived(
    override val id: String,
    override val seq: Long,
    val playerId: String,
    val atStrikerEnd: Boolean = true,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class StrikeOverride(
    override val id: String,
    override val seq: Long,
    val newStrikerId: String,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class Retired(
    override val id: String,
    override val seq: Long,
    val playerId: String,
    val kind: RetiredKind,
    val nextBatterId: String? = null,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class PenaltyRuns(
    override val id: String,
    override val seq: Long,
    val runs: Int,
    val awardedToBatting: Boolean = true,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class Substitution(
    override val id: String,
    override val seq: Long,
    val outPlayerId: String,
    val inPlayerId: String,
    val role: String,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class OverEndedEarly(
    override val id: String,
    override val seq: Long,
    val reason: String,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class TargetRevised(
    override val id: String,
    override val seq: Long,
    val newTarget: Int,
    val newOvers: Int? = null,
    val reason: String,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class InningsEnded(
    override val id: String,
    override val seq: Long,
    val reason: EndReason,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class MatchEnded(
    override val id: String,
    override val seq: Long,
    val resultType: ResultType,
    val winnerTeamId: String? = null,
    val marginType: MarginType? = null,
    val marginValue: Int? = null,
    val playerOfMatchId: String? = null,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent

data class EventVoided(
    override val id: String,
    override val seq: Long,
    val targetEventId: String,
    val replacementEvent: ScoringEvent? = null,
    override val schemaVersion: Int = 1,
    override val clientTs: Long = 0L,
    override val leaseEpoch: Int = 1
) : ScoringEvent
