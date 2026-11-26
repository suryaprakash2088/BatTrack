package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        PlayerEntity::class,
        TeamEntity::class,
        TeamPlayerEntity::class,
        RuleSetEntity::class,
        TournamentEntity::class,
        TournamentTeamEntity::class,
        MatchEntity::class,
        MatchTeamEntity::class,
        MatchPlayerEntity::class,
        InningsEntity::class,
        ScoringEventEntity::class,
        DeliveryEntity::class,
        BattingEntryEntity::class,
        BowlingEntryEntity::class,
        PartnershipEntity::class,
        FallOfWicketEntity::class,
        MatchResultEntity::class,
        ScorerLeaseEntity::class,
        FollowEntity::class,
        OutboxEntity::class,
        SyncStateEntity::class,
        SetupDraftEntity::class,
        Match::class,
        Innings::class,
        Over::class,
        BallEvent::class
    ],
    version = 2,
    exportSchema = false
)
abstract class BatTrackDatabase : RoomDatabase() {
    abstract fun dao(): BatTrackDao
    abstract fun eventSourcedDao(): EventSourcedDao

    fun runIntegrityCheck(): String {
        return try {
            val cursor = openHelper.readableDatabase.query("PRAGMA integrity_check")
            cursor.use {
                if (it.moveToFirst()) it.getString(0) else "unknown"
            }
        } catch (e: Exception) {
            "error: ${e.message}"
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: BatTrackDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `event_matches` (
                        `matchId` TEXT NOT NULL PRIMARY KEY,
                        `teamAId` TEXT NOT NULL,
                        `teamBId` TEXT NOT NULL,
                        `ruleSetId` TEXT NOT NULL,
                        `oversPerInnings` INTEGER NOT NULL,
                        `ballsPerOver` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `currentInningsNo` INTEGER NOT NULL,
                        `venue` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `event_innings` (
                        `inningsId` TEXT NOT NULL PRIMARY KEY,
                        `matchId` TEXT NOT NULL,
                        `inningsNo` INTEGER NOT NULL,
                        `battingTeamId` TEXT NOT NULL,
                        `bowlingTeamId` TEXT NOT NULL,
                        `totalRuns` INTEGER NOT NULL,
                        `wicketsLost` INTEGER NOT NULL,
                        `legalBalls` INTEGER NOT NULL,
                        `extrasTotal` INTEGER NOT NULL,
                        `targetRuns` INTEGER,
                        `status` TEXT NOT NULL
                    )"""
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_event_innings_matchId_inningsNo` ON `event_innings` (`matchId`, `inningsNo`)")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `overs` (
                        `overId` TEXT NOT NULL PRIMARY KEY,
                        `matchId` TEXT NOT NULL,
                        `inningsId` TEXT NOT NULL,
                        `overNumber` INTEGER NOT NULL,
                        `bowlerId` TEXT NOT NULL,
                        `runsScored` INTEGER NOT NULL,
                        `wicketsTaken` INTEGER NOT NULL,
                        `legalBallsCount` INTEGER NOT NULL,
                        `isMaiden` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL
                    )"""
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_overs_inningsId_overNumber` ON `overs` (`inningsId`, `overNumber`)")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `ball_events` (
                        `eventId` TEXT NOT NULL PRIMARY KEY,
                        `matchId` TEXT NOT NULL,
                        `inningsId` TEXT NOT NULL,
                        `overId` TEXT NOT NULL,
                        `overNumber` INTEGER NOT NULL,
                        `ballInOver` INTEGER NOT NULL,
                        `sequenceNumber` INTEGER NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `strikerId` TEXT NOT NULL,
                        `nonStrikerId` TEXT NOT NULL,
                        `bowlerId` TEXT NOT NULL,
                        `runsOffBat` INTEGER NOT NULL,
                        `extraType` TEXT,
                        `extraRuns` INTEGER NOT NULL,
                        `isLegalBall` INTEGER NOT NULL,
                        `isBoundary` INTEGER NOT NULL,
                        `isWicket` INTEGER NOT NULL,
                        `dismissalType` TEXT,
                        `dismissedPlayerId` TEXT,
                        `fielderId` TEXT,
                        `isVoided` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )"""
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_ball_events_matchId_sequenceNumber` ON `ball_events` (`matchId`, `sequenceNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ball_events_inningsId_overNumber` ON `ball_events` (`inningsId`, `overNumber`)")
            }
        }

        fun getInstance(context: Context): BatTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BatTrackDatabase::class.java,
                    "battrack_room.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
