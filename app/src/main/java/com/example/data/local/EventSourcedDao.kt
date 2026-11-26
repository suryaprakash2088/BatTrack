package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Room Data Access Object (DAO) handling full CRUD operations for the
 * event-sourced entities: Match, Innings, Over, and BallEvent.
 */
@Dao
interface EventSourcedDao {

    // ---- Match CRUD ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatch(match: Match)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatches(matches: List<Match>)

    @Query("SELECT * FROM event_matches ORDER BY updatedAt DESC")
    fun observeAllMatches(): Flow<List<Match>>

    @Query("SELECT * FROM event_matches WHERE matchId = :matchId")
    fun observeMatchById(matchId: String): Flow<Match?>

    @Query("SELECT * FROM event_matches WHERE matchId = :matchId")
    suspend fun getMatchById(matchId: String): Match?

    @Update
    suspend fun updateMatch(match: Match): Int

    @Delete
    suspend fun deleteMatch(match: Match): Int

    @Query("DELETE FROM event_matches WHERE matchId = :matchId")
    suspend fun deleteMatchById(matchId: String): Int

    // ---- Innings CRUD ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInnings(innings: Innings)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllInnings(inningsList: List<Innings>)

    @Query("SELECT * FROM event_innings WHERE matchId = :matchId ORDER BY inningsNo ASC")
    fun observeInningsForMatch(matchId: String): Flow<List<Innings>>

    @Query("SELECT * FROM event_innings WHERE matchId = :matchId ORDER BY inningsNo ASC")
    suspend fun getInningsForMatch(matchId: String): List<Innings>

    @Query("SELECT * FROM event_innings WHERE inningsId = :inningsId")
    fun observeInningsById(inningsId: String): Flow<Innings?>

    @Query("SELECT * FROM event_innings WHERE inningsId = :inningsId")
    suspend fun getInningsById(inningsId: String): Innings?

    @Update
    suspend fun updateInnings(innings: Innings): Int

    @Delete
    suspend fun deleteInnings(innings: Innings): Int

    @Query("DELETE FROM event_innings WHERE inningsId = :inningsId")
    suspend fun deleteInningsById(inningsId: String): Int

    @Query("DELETE FROM event_innings WHERE matchId = :matchId")
    suspend fun deleteInningsForMatch(matchId: String): Int

    // ---- Over CRUD ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOver(over: Over)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOvers(overs: List<Over>)

    @Query("SELECT * FROM overs WHERE matchId = :matchId ORDER BY inningsId ASC, overNumber ASC")
    fun observeOversForMatch(matchId: String): Flow<List<Over>>

    @Query("SELECT * FROM overs WHERE matchId = :matchId ORDER BY inningsId ASC, overNumber ASC")
    suspend fun getOversForMatch(matchId: String): List<Over>

    @Query("SELECT * FROM overs WHERE inningsId = :inningsId ORDER BY overNumber ASC")
    fun observeOversForInnings(inningsId: String): Flow<List<Over>>

    @Query("SELECT * FROM overs WHERE overId = :overId")
    fun observeOverById(overId: String): Flow<Over?>

    @Query("SELECT * FROM overs WHERE overId = :overId")
    suspend fun getOverById(overId: String): Over?

    @Update
    suspend fun updateOver(over: Over): Int

    @Delete
    suspend fun deleteOver(over: Over): Int

    @Query("DELETE FROM overs WHERE overId = :overId")
    suspend fun deleteOverById(overId: String): Int

    @Query("DELETE FROM overs WHERE matchId = :matchId")
    suspend fun deleteOversForMatch(matchId: String): Int

    // ---- BallEvent CRUD ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBallEvent(ballEvent: BallEvent)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBallEvents(ballEvents: List<BallEvent>)

    @Query("SELECT * FROM ball_events WHERE matchId = :matchId ORDER BY sequenceNumber ASC")
    fun observeBallEventsForMatch(matchId: String): Flow<List<BallEvent>>

    @Query("SELECT * FROM ball_events WHERE matchId = :matchId ORDER BY sequenceNumber ASC")
    suspend fun getBallEventsForMatch(matchId: String): List<BallEvent>

    @Query("SELECT * FROM ball_events WHERE overId = :overId ORDER BY sequenceNumber ASC")
    fun observeBallEventsForOver(overId: String): Flow<List<BallEvent>>

    @Query("SELECT * FROM ball_events WHERE eventId = :eventId")
    fun observeBallEventById(eventId: String): Flow<BallEvent?>

    @Query("SELECT * FROM ball_events WHERE eventId = :eventId")
    suspend fun getBallEventById(eventId: String): BallEvent?

    @Query("SELECT * FROM ball_events WHERE matchId = :matchId AND isVoided = 0 ORDER BY sequenceNumber DESC LIMIT 1")
    suspend fun getLastActiveBallEvent(matchId: String): BallEvent?

    @Update
    suspend fun updateBallEvent(ballEvent: BallEvent): Int

    @Query("UPDATE ball_events SET isVoided = :isVoided WHERE eventId = :eventId")
    suspend fun setBallEventVoided(eventId: String, isVoided: Boolean = true): Int

    @Delete
    suspend fun deleteBallEvent(ballEvent: BallEvent): Int

    @Query("DELETE FROM ball_events WHERE eventId = :eventId")
    suspend fun deleteBallEventById(eventId: String): Int

    @Query("DELETE FROM ball_events WHERE matchId = :matchId")
    suspend fun deleteBallEventsForMatch(matchId: String): Int

    // ---- Transactional Cascade Helper ----

    @Transaction
    suspend fun deleteMatchCascade(matchId: String) {
        deleteBallEventsForMatch(matchId)
        deleteOversForMatch(matchId)
        deleteInningsForMatch(matchId)
        deleteMatchById(matchId)
    }
}
