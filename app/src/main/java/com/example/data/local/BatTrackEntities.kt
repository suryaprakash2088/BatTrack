package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val phone: String?,
    val email: String?,
    val displayName: String,
    val battingHand: String = "RIGHT",
    val primaryRole: String = "ALL",
    val jerseyNo: Int? = null,
    val locale: String = "en",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val id: String,
    val claimedByUserId: String? = null,
    val fullName: String,
    val battingHand: String = "RIGHT", // RIGHT | LEFT
    val bowlingStyle: String? = null,
    val primaryRole: String = "BAT", // BAT | BOWL | ALL | WK
    val jerseyNo: Int? = null,
    val mergedIntoPlayerId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(tableName = "teams")
data class TeamEntity(
    @PrimaryKey val id: String,
    val name: String,
    val shortCode: String,
    val colourHex: String = "#0B6E4F",
    val ownerUserId: String? = null,
    val isGuestTeam: Boolean = false,
    val inviteCode: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "team_players",
    primaryKeys = ["teamId", "playerId"],
    indices = [Index(value = ["playerId"])]
)
data class TeamPlayerEntity(
    val teamId: String,
    val playerId: String,
    val role: String = "PLAYER", // ADMIN | PLAYER
    val defaultBatOrder: Int? = null,
    val joinedAt: Long
)

@Entity(tableName = "rule_sets")
data class RuleSetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: Int = 1,
    val oversPerInnings: Int = 20,
    val ballsPerOver: Int = 6,
    val playersPerSide: Int = 11,
    val maxOversPerBowler: Int? = 4,
    val widePenalty: Int = 1,
    val noballPenalty: Int = 1,
    val wideRebowl: Boolean = true,
    val noballRebowl: Boolean = true,
    val freeHitOnNoball: Boolean = true,
    val powerplayJson: String = "[{\"fromOver\":1,\"toOver\":6}]",
    val lastManBatting: Boolean = false,
    val superOverEnabled: Boolean = false,
    val isSystemPreset: Boolean = false,
    val updatedAt: Long
)

@Entity(tableName = "tournaments")
data class TournamentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val format: String = "LEAGUE", // LEAGUE | KNOCKOUT | GROUP_KO
    val season: String = "2026",
    val pointsWin: Int = 2,
    val pointsTie: Int = 1,
    val pointsNr: Int = 1,
    val organiserUserId: String? = null,
    val createdAt: Long
)

@Entity(
    tableName = "tournament_teams",
    primaryKeys = ["tournamentId", "teamId"]
)
data class TournamentTeamEntity(
    val tournamentId: String,
    val teamId: String,
    val groupLabel: String? = null
)

@Entity(
    tableName = "matches",
    indices = [Index(value = ["status", "scheduledAt"])]
)
data class MatchEntity(
    @PrimaryKey val id: String,
    val tournamentId: String? = null,
    val ruleSetId: String,
    val ruleSetVersion: Int = 1,
    val status: String, // DRAFT | SCHEDULED | LIVE | INNINGS_BREAK | COMPLETED | ABANDONED
    val scheduledAt: Long,
    val startedAt: Long? = null,
    val endedAt: Long? = null,
    val venue: String = "",
    val tossWinnerTeamId: String? = null,
    val tossDecision: String? = null, // BAT | FIELD
    val currentInningsNo: Int = 0,
    val visibility: String = "LINK",
    val createdBy: String = "local_user",
    val eventSeqHead: Long = 0L,
    val resultLocked: Boolean = false,
    val updatedAt: Long
)

@Entity(
    tableName = "match_teams",
    indices = [Index(value = ["matchId", "side"], unique = true)]
)
data class MatchTeamEntity(
    @PrimaryKey val id: String,
    val matchId: String,
    val teamId: String,
    val side: String, // A | B
    val captainPlayerId: String? = null,
    val keeperPlayerId: String? = null
)

@Entity(
    tableName = "match_players",
    indices = [Index(value = ["matchTeamId", "batOrder"])]
)
data class MatchPlayerEntity(
    @PrimaryKey val id: String,
    val matchTeamId: String,
    val playerId: String,
    val batOrder: Int,
    val isSubstitute: Boolean = false,
    val replacedPlayerId: String? = null
)

@Entity(
    tableName = "innings",
    indices = [Index(value = ["matchId", "inningsNo"], unique = true)]
)
data class InningsEntity(
    @PrimaryKey val id: String,
    val matchId: String,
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
    val targetRuns: Int? = null,
    val status: String = "NOT_STARTED",
    val endReason: String? = null
)

@Entity(
    tableName = "scoring_events",
    indices = [Index(value = ["matchId", "seq"], unique = true)]
)
data class ScoringEventEntity(
    @PrimaryKey val id: String,
    val matchId: String,
    val seq: Long,
    val type: String,
    val payload: String,
    val voidedByEventId: String? = null,
    val deviceId: String,
    val leaseEpoch: Int,
    val clientTs: Long,
    val syncState: String = "PENDING" // PENDING | SENT | ACKED | REJECTED
)

@Entity(
    tableName = "deliveries",
    indices = [
        Index(value = ["inningsId", "deliverySeq"]),
        Index(value = ["strikerId"]),
        Index(value = ["bowlerId"])
    ]
)
data class DeliveryEntity(
    @PrimaryKey val id: String,
    val matchId: String,
    val inningsId: String,
    val overNo: Int,
    val ballInOver: Int,
    val deliverySeq: Int,
    val bowlerId: String,
    val strikerId: String,
    val nonStrikerId: String,
    val batRuns: Int,
    val extraType: String? = null,
    val extraRuns: Int = 0,
    val isLegal: Boolean,
    val isBoundaryFour: Boolean,
    val isBoundarySix: Boolean,
    val isFreeHit: Boolean,
    val wicketType: String? = null,
    val outPlayerId: String? = null,
    val fielderId: String? = null,
    val shotZone: Int? = null,
    val comment: String? = null,
    val scoreAfterRuns: Int,
    val scoreAfterWickets: Int,
    val label: String
)

@Entity(
    tableName = "batting_entries",
    primaryKeys = ["inningsId", "playerId"]
)
data class BattingEntryEntity(
    val inningsId: String,
    val matchId: String,
    val playerId: String,
    val batOrder: Int,
    val runs: Int = 0,
    val ballsFaced: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0,
    val dots: Int = 0,
    val status: String = "DID_NOT_BAT",
    val dismissalType: String? = null,
    val dismissedByPlayerId: String? = null,
    val fielderId: String? = null,
    val dismissedDeliveryId: String? = null,
    val strikeRate: Double = 0.0
)

@Entity(
    tableName = "bowling_entries",
    primaryKeys = ["inningsId", "playerId"]
)
data class BowlingEntryEntity(
    val inningsId: String,
    val matchId: String,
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
)

@Entity(tableName = "partnerships")
data class PartnershipEntity(
    @PrimaryKey val id: String,
    val inningsId: String,
    val matchId: String,
    val wicketNo: Int,
    val batter1Id: String,
    val batter2Id: String,
    val runs: Int,
    val balls: Int,
    val b1Runs: Int,
    val b2Runs: Int,
    val extras: Int
)

@Entity(
    tableName = "fall_of_wickets",
    primaryKeys = ["inningsId", "wicketNo"]
)
data class FallOfWicketEntity(
    val inningsId: String,
    val matchId: String,
    val wicketNo: Int,
    val score: Int,
    val overText: String,
    val playerId: String
)

@Entity(tableName = "match_results")
data class MatchResultEntity(
    @PrimaryKey val matchId: String,
    val resultType: String,
    val winnerTeamId: String? = null,
    val marginType: String? = null,
    val marginValue: Int? = null,
    val playerOfMatchId: String? = null,
    val summaryText: String,
    val confirmedAt: Long
)

@Entity(tableName = "scorer_leases")
data class ScorerLeaseEntity(
    @PrimaryKey val matchId: String,
    val holderUserId: String,
    val holderDeviceId: String,
    val epoch: Int,
    val expiresAt: Long
)

@Entity(
    tableName = "follows",
    primaryKeys = ["userId", "targetType", "targetId"]
)
data class FollowEntity(
    val userId: String,
    val targetType: String, // MATCH | TEAM | PLAYER | TOURNAMENT
    val targetId: String,
    val createdAt: Long
)

@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entity: String,
    val entityId: String,
    val op: String, // UPSERT | DELETE
    val payload: String,
    val attempts: Int = 0,
    val lastError: String? = null,
    val nextRetryAt: Long = 0L
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "setup_drafts")
data class SetupDraftEntity(
    @PrimaryKey val draftId: String,
    val teamAId: String? = null,
    val teamBId: String? = null,
    val ruleSetId: String = "rule_standard",
    val oversOverride: Int = 20,
    val venue: String = "",
    val tournamentId: String? = null,
    val tossWinnerTeamId: String? = null,
    val tossDecision: String = "BAT",
    val teamAPlayerIdsCsv: String = "",
    val teamBPlayerIdsCsv: String = "",
    val captainAId: String? = null,
    val keeperAId: String? = null,
    val captainBId: String? = null,
    val keeperBId: String? = null,
    val strikerId: String? = null,
    val nonStrikerId: String? = null,
    val openingBowlerId: String? = null,
    val step: Int = 0,
    val updatedAt: Long
)
