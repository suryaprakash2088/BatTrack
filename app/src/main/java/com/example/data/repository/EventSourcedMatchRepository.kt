package com.example.data.repository

import com.example.data.local.BallEvent
import com.example.data.local.EventSourcedDao
import com.example.data.local.Innings
import com.example.data.local.Match
import com.example.data.local.Over
import kotlinx.coroutines.flow.Flow

/**
 * Repository layer interfacing with Room via [EventSourcedDao] to handle
 * CRUD operations for Match, Innings, Over, and BallEvent entities.
 */
class EventSourcedMatchRepository(
    private val dao: EventSourcedDao
) {

    // ---- Match CRUD ----

    suspend fun createMatch(match: Match) = dao.insertMatch(match)

    suspend fun createMatches(matches: List<Match>) = dao.insertMatches(matches)

    fun observeAllMatches(): Flow<List<Match>> = dao.observeAllMatches()

    fun observeMatch(matchId: String): Flow<Match?> = dao.observeMatchById(matchId)

    suspend fun getMatch(matchId: String): Match? = dao.getMatchById(matchId)

    suspend fun updateMatch(match: Match): Int = dao.updateMatch(match)

    suspend fun deleteMatch(match: Match): Int = dao.deleteMatch(match)

    suspend fun deleteMatchById(matchId: String): Int = dao.deleteMatchById(matchId)

    // ---- Innings CRUD ----

    suspend fun createInnings(innings: Innings) = dao.insertInnings(innings)

    suspend fun createAllInnings(inningsList: List<Innings>) = dao.insertAllInnings(inningsList)

    fun observeInningsForMatch(matchId: String): Flow<List<Innings>> =
        dao.observeInningsForMatch(matchId)

    fun observeInnings(inningsId: String): Flow<Innings?> = dao.observeInningsById(inningsId)

    suspend fun getInnings(inningsId: String): Innings? = dao.getInningsById(inningsId)

    suspend fun updateInnings(innings: Innings): Int = dao.updateInnings(innings)

    suspend fun deleteInnings(innings: Innings): Int = dao.deleteInnings(innings)

    suspend fun deleteInningsById(inningsId: String): Int = dao.deleteInningsById(inningsId)

    // ---- Over CRUD ----

    suspend fun createOver(over: Over) = dao.insertOver(over)

    suspend fun createOvers(overs: List<Over>) = dao.insertOvers(overs)

    fun observeOversForMatch(matchId: String): Flow<List<Over>> = dao.observeOversForMatch(matchId)

    fun observeOversForInnings(inningsId: String): Flow<List<Over>> =
        dao.observeOversForInnings(inningsId)

    fun observeOver(overId: String): Flow<Over?> = dao.observeOverById(overId)

    suspend fun getOver(overId: String): Over? = dao.getOverById(overId)

    suspend fun updateOver(over: Over): Int = dao.updateOver(over)

    suspend fun deleteOver(over: Over): Int = dao.deleteOver(over)

    suspend fun deleteOverById(overId: String): Int = dao.deleteOverById(overId)

    // ---- BallEvent CRUD ----

    suspend fun createBallEvent(ballEvent: BallEvent) = dao.insertBallEvent(ballEvent)

    suspend fun createBallEvents(ballEvents: List<BallEvent>) = dao.insertBallEvents(ballEvents)

    fun observeBallEventsForMatch(matchId: String): Flow<List<BallEvent>> =
        dao.observeBallEventsForMatch(matchId)

    fun observeBallEventsForOver(overId: String): Flow<List<BallEvent>> =
        dao.observeBallEventsForOver(overId)

    fun observeBallEvent(eventId: String): Flow<BallEvent?> = dao.observeBallEventById(eventId)

    suspend fun getBallEvent(eventId: String): BallEvent? = dao.getBallEventById(eventId)

    suspend fun getLastActiveBallEvent(matchId: String): BallEvent? = dao.getLastActiveBallEvent(matchId)

    suspend fun updateBallEvent(ballEvent: BallEvent): Int = dao.updateBallEvent(ballEvent)

    suspend fun voidBallEvent(eventId: String, voided: Boolean = true): Int =
        dao.setBallEventVoided(eventId, voided)

    suspend fun deleteBallEvent(ballEvent: BallEvent): Int = dao.deleteBallEvent(ballEvent)

    suspend fun deleteBallEventById(eventId: String): Int = dao.deleteBallEventById(eventId)

    // ---- Cascade ----

    suspend fun deleteMatchGraph(matchId: String) = dao.deleteMatchCascade(matchId)
}
