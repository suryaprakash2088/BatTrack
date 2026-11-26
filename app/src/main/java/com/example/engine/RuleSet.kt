package com.example.engine

import kotlin.math.ceil

data class PowerplayRange(
    val fromOver: Int,
    val toOver: Int
)

data class RuleSet(
    val id: String,
    val name: String,
    val version: Int = 1,
    val oversPerInnings: Int = 20,
    val ballsPerOver: Int = 6,
    val playersPerSide: Int = 11,
    val maxOversPerBowler: Int? = ceil(oversPerInnings / 5.0).toInt().coerceAtLeast(1),
    val widePenalty: Int = 1,
    val noballPenalty: Int = 1,
    val wideRebowl: Boolean = true,
    val noballRebowl: Boolean = true,
    val freeHitOnNoball: Boolean = true,
    val powerplays: List<PowerplayRange> = listOf(PowerplayRange(1, 6)),
    val lastManBatting: Boolean = false,
    val superOverEnabled: Boolean = false
) {
    val maxWickets: Int
        get() = if (lastManBatting) playersPerSide else (playersPerSide - 1).coerceAtLeast(1)

    val totalBallsPerInnings: Int
        get() = oversPerInnings * ballsPerOver
}

object PresetRuleSets {
    val Standard = RuleSet(
        id = "rule_standard",
        name = "Standard 20",
        version = 1,
        oversPerInnings = 20,
        ballsPerOver = 6,
        playersPerSide = 11,
        maxOversPerBowler = 4,
        powerplays = listOf(PowerplayRange(1, 6)),
        superOverEnabled = true
    )

    val Short = RuleSet(
        id = "rule_short",
        name = "Short 10",
        version = 1,
        oversPerInnings = 10,
        ballsPerOver = 6,
        playersPerSide = 11,
        maxOversPerBowler = 2,
        powerplays = listOf(PowerplayRange(1, 3)),
        superOverEnabled = true
    )

    val Street = RuleSet(
        id = "rule_street",
        name = "Street 6",
        version = 1,
        oversPerInnings = 6,
        ballsPerOver = 6,
        playersPerSide = 8,
        maxOversPerBowler = 2,
        powerplays = listOf(PowerplayRange(1, 2)),
        lastManBatting = true,
        superOverEnabled = false
    )

    val AllPresets = listOf(Standard, Short, Street)
}

enum class ExtraType {
    WIDE,
    NOBALL,
    BYE,
    LEGBYE,
    PENALTY
}

enum class DismissalType(val label: String, val creditedToBowler: Boolean) {
    BOWLED("Bowled", true),
    CAUGHT("Caught", true),
    LBW("LBW", true),
    RUN_OUT("Run out", false),
    STUMPED("Stumped", true),
    HIT_WICKET("Hit wicket", true),
    RETIRED_OUT("Retired out", false),
    OBSTRUCTING("Obstructing field", false),
    HIT_BALL_TWICE("Hit ball twice", false),
    TIMED_OUT("Timed out", false)
}

enum class RetiredKind {
    HURT,
    OUT
}

enum class TossDecision {
    BAT,
    FIELD
}

enum class MatchStatus {
    DRAFT,
    SCHEDULED,
    LIVE,
    INNINGS_BREAK,
    COMPLETED,
    ABANDONED
}

enum class InningsStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED
}

enum class EndReason {
    ALL_OUT,
    OVERS_DONE,
    TARGET_REACHED,
    DECLARED,
    ABANDONED
}

enum class ResultType {
    WIN,
    TIE,
    NO_RESULT,
    ABANDONED,
    DRAW
}

enum class MarginType {
    RUNS,
    WICKETS,
    SUPER_OVER
}

enum class BatterStatus {
    DID_NOT_BAT,
    BATTING,
    OUT,
    RETIRED_HURT,
    RETIRED_OUT,
    NOT_OUT
}

enum class ErrorCode {
    E_NO_BOWLER,
    E_BOWLER_QUOTA,
    E_SAME_BOWLER,
    E_OVER_COMPLETE,
    E_INNINGS_CLOSED,
    E_INVALID_DISMISSAL,
    E_BATTER_MISSING,
    E_RUNS_RANGE,
    E_STALE_EPOCH,
    E_INVALID_STATE
}
