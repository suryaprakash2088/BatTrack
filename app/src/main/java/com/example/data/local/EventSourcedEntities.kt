package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Core Room entity classes for event-sourced match storage:
 * Match, Innings, Over, and BallEvent.
 */

@Entity(tableName = "event_matches")
data class Match(
    @PrimaryKey val matchId: String,
    val teamAId: String,
    val teamBId: String,
    val ruleSetId: String,
    val oversPerInnings: Int,
    val ballsPerOver: Int,
    val status: String,
    val currentInningsNo: Int,
    val venue: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "event_innings",
    indices = [Index(value = ["matchId", "inningsNo"], unique = true)]
)
data class Innings(
    @PrimaryKey val inningsId: String,
    val matchId: String,
    val inningsNo: Int,
    val battingTeamId: String,
    val bowlingTeamId: String,
    val totalRuns: Int,
    val wicketsLost: Int,
    val legalBalls: Int,
    val extrasTotal: Int,
    val targetRuns: Int? = null,
    val status: String
)

@Entity(
    tableName = "overs",
    indices = [Index(value = ["inningsId", "overNumber"], unique = true)]
)
data class Over(
    @PrimaryKey val overId: String,
    val matchId: String,
    val inningsId: String,
    val overNumber: Int,
    val bowlerId: String,
    val runsScored: Int,
    val wicketsTaken: Int,
    val legalBallsCount: Int,
    val isMaiden: Boolean,
    val isCompleted: Boolean
)

@Entity(
    tableName = "ball_events",
    indices = [
        Index(value = ["matchId", "sequenceNumber"], unique = true),
        Index(value = ["inningsId", "overNumber"])
    ]
)
data class BallEvent(
    @PrimaryKey val eventId: String,
    val matchId: String,
    val inningsId: String,
    val overId: String,
    val overNumber: Int,
    val ballInOver: Int,
    val sequenceNumber: Long,
    val eventType: String,
    val strikerId: String,
    val nonStrikerId: String,
    val bowlerId: String,
    val runsOffBat: Int,
    val extraType: String? = null,
    val extraRuns: Int = 0,
    val isLegalBall: Boolean = true,
    val isBoundary: Boolean = false,
    val isWicket: Boolean = false,
    val dismissalType: String? = null,
    val dismissedPlayerId: String? = null,
    val fielderId: String? = null,
    val isVoided: Boolean = false,
    val timestamp: Long
)
