package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BatTrackDao {

    // Users
    @Query("SELECT * FROM users WHERE deletedAt IS NULL LIMIT 1")
    fun observeCurrentUser(): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserProfileEntity)

    // Players
    @Query("SELECT * FROM players WHERE deletedAt IS NULL AND mergedIntoPlayerId IS NULL ORDER BY fullName ASC")
    fun observeAllPlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE id = :playerId")
    fun observePlayer(playerId: String): Flow<PlayerEntity?>

    @Query("SELECT * FROM players WHERE id = :playerId")
    suspend fun getPlayerById(playerId: String): PlayerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: PlayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayers(players: List<PlayerEntity>)

    // Teams
    @Query("SELECT * FROM teams WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeAllTeams(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE id = :teamId")
    fun observeTeam(teamId: String): Flow<TeamEntity?>

    @Query("SELECT * FROM teams WHERE id = :teamId")
    suspend fun getTeamById(teamId: String): TeamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeam(team: TeamEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeams(teams: List<TeamEntity>)

    @Query("SELECT p.* FROM players p INNER JOIN team_players tp ON p.id = tp.playerId WHERE tp.teamId = :teamId AND p.deletedAt IS NULL AND p.mergedIntoPlayerId IS NULL ORDER BY COALESCE(tp.defaultBatOrder, 999), p.fullName")
    fun observeTeamPlayers(teamId: String): Flow<List<PlayerEntity>>

    @Query("SELECT p.* FROM players p INNER JOIN team_players tp ON p.id = tp.playerId WHERE tp.teamId = :teamId AND p.deletedAt IS NULL AND p.mergedIntoPlayerId IS NULL ORDER BY COALESCE(tp.defaultBatOrder, 999), p.fullName")
    suspend fun getTeamPlayersSync(teamId: String): List<PlayerEntity>

    @Query("SELECT * FROM team_players")
    fun observeAllTeamLinks(): Flow<List<TeamPlayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeamPlayer(link: TeamPlayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeamPlayers(links: List<TeamPlayerEntity>)

    @Query("DELETE FROM team_players WHERE teamId = :teamId AND playerId = :playerId")
    suspend fun removePlayerFromTeam(teamId: String, playerId: String)

    // RuleSets
    @Query("SELECT * FROM rule_sets ORDER BY isSystemPreset DESC, name ASC")
    fun observeRuleSets(): Flow<List<RuleSetEntity>>

    @Query("SELECT * FROM rule_sets WHERE id = :id")
    suspend fun getRuleSetById(id: String): RuleSetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRuleSet(ruleSet: RuleSetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRuleSets(ruleSets: List<RuleSetEntity>)

    // Tournaments
    @Query("SELECT * FROM tournaments ORDER BY createdAt DESC")
    fun observeTournaments(): Flow<List<TournamentEntity>>

    @Query("SELECT * FROM tournament_teams WHERE tournamentId = :tournamentId")
    fun observeTournamentTeams(tournamentId: String): Flow<List<TournamentTeamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTournament(tournament: TournamentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTournamentTeams(links: List<TournamentTeamEntity>)

    // Matches
    @Query("SELECT * FROM matches ORDER BY updatedAt DESC")
    fun observeAllMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE status IN ('COMPLETED', 'ABANDONED') ORDER BY COALESCE(endedAt, updatedAt) DESC")
    fun observeCompletedMatches(): Flow<List<MatchEntity>>

    @Query(
        """
        SELECT DISTINCT m.* FROM matches m
        LEFT JOIN match_teams mt ON mt.matchId = m.id
        LEFT JOIN teams t ON t.id = mt.teamId
        LEFT JOIN match_results mr ON mr.matchId = m.id
        WHERE m.status IN ('COMPLETED', 'ABANDONED')
        AND (
            :queryPattern = '%%'
            OR LOWER(COALESCE(t.name, '')) LIKE LOWER(:queryPattern)
            OR LOWER(COALESCE(t.shortCode, '')) LIKE LOWER(:queryPattern)
            OR LOWER(COALESCE(m.venue, '')) LIKE LOWER(:queryPattern)
            OR LOWER(COALESCE(mr.summaryText, '')) LIKE LOWER(:queryPattern)
            OR LOWER(strftime('%Y-%m-%d', COALESCE(m.endedAt, CASE WHEN m.scheduledAt > 0 THEN m.scheduledAt ELSE m.updatedAt END) / 1000, 'unixepoch', 'localtime')) LIKE LOWER(:queryPattern)
            OR LOWER(strftime('%d/%m/%Y', COALESCE(m.endedAt, CASE WHEN m.scheduledAt > 0 THEN m.scheduledAt ELSE m.updatedAt END) / 1000, 'unixepoch', 'localtime')) LIKE LOWER(:queryPattern)
            OR LOWER(strftime('%m/%d/%Y', COALESCE(m.endedAt, CASE WHEN m.scheduledAt > 0 THEN m.scheduledAt ELSE m.updatedAt END) / 1000, 'unixepoch', 'localtime')) LIKE LOWER(:queryPattern)
            OR (:monthPattern != '' AND strftime('%m', COALESCE(m.endedAt, CASE WHEN m.scheduledAt > 0 THEN m.scheduledAt ELSE m.updatedAt END) / 1000, 'unixepoch', 'localtime') = :monthPattern)
            OR (:dayPattern != '' AND strftime('%d', COALESCE(m.endedAt, CASE WHEN m.scheduledAt > 0 THEN m.scheduledAt ELSE m.updatedAt END) / 1000, 'unixepoch', 'localtime') = :dayPattern)
        )
        ORDER BY COALESCE(m.endedAt, m.updatedAt) DESC
        """
    )
    fun searchCompletedMatches(
        queryPattern: String,
        monthPattern: String = "",
        dayPattern: String = ""
    ): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :matchId")
    fun observeMatch(matchId: String): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE id = :matchId")
    suspend fun getMatchSync(matchId: String): MatchEntity?

    @Query("SELECT * FROM match_teams")
    fun observeAllMatchTeams(): Flow<List<MatchTeamEntity>>

    @Query("SELECT * FROM match_teams WHERE matchId = :matchId")
    suspend fun getMatchTeamsSync(matchId: String): List<MatchTeamEntity>

    @Query("SELECT * FROM match_players WHERE matchTeamId = :matchTeamId ORDER BY batOrder ASC")
    suspend fun getMatchPlayersSync(matchTeamId: String): List<MatchPlayerEntity>

    @Query("SELECT * FROM match_players WHERE matchTeamId IN (SELECT id FROM match_teams WHERE matchId = :matchId) ORDER BY batOrder ASC")
    fun observeMatchPlayers(matchId: String): Flow<List<MatchPlayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: MatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchTeams(teams: List<MatchTeamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchPlayers(players: List<MatchPlayerEntity>)

    // Scoring Events (append-only)
    @Query("SELECT * FROM scoring_events WHERE matchId = :matchId ORDER BY seq ASC")
    fun observeScoringEvents(matchId: String): Flow<List<ScoringEventEntity>>

    @Query("SELECT * FROM scoring_events WHERE matchId = :matchId ORDER BY seq ASC")
    suspend fun getScoringEventsSync(matchId: String): List<ScoringEventEntity>

    @Query("SELECT COUNT(*) FROM scoring_events WHERE syncState = 'PENDING'")
    fun observePendingEventCount(): Flow<Int>

    @Query("SELECT * FROM scoring_events WHERE syncState = 'PENDING' ORDER BY seq ASC")
    suspend fun getPendingEventsSync(): List<ScoringEventEntity>

    @Query("UPDATE scoring_events SET syncState = :syncState WHERE id IN (:ids)")
    suspend fun updateEventsSyncState(ids: List<String>, syncState: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertScoringEvent(event: ScoringEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScoringEvents(events: List<ScoringEventEntity>)

    @Query("UPDATE scoring_events SET voidedByEventId = :voidingId WHERE id = :targetId")
    suspend fun markEventVoided(targetId: String, voidingId: String)

    // Projections
    @Query("SELECT * FROM innings ORDER BY inningsNo ASC")
    fun observeAllInnings(): Flow<List<InningsEntity>>

    @Query("SELECT * FROM innings WHERE matchId = :matchId ORDER BY inningsNo ASC")
    fun observeInningsForMatch(matchId: String): Flow<List<InningsEntity>>

    @Query("SELECT * FROM deliveries WHERE matchId = :matchId ORDER BY deliverySeq ASC")
    fun observeDeliveriesForMatch(matchId: String): Flow<List<DeliveryEntity>>

    @Query("SELECT * FROM batting_entries WHERE matchId = :matchId ORDER BY batOrder ASC")
    fun observeBattingEntriesForMatch(matchId: String): Flow<List<BattingEntryEntity>>

    @Query("SELECT * FROM batting_entries")
    fun observeAllBattingEntries(): Flow<List<BattingEntryEntity>>

    @Query("SELECT * FROM batting_entries WHERE playerId = :playerId")
    fun observeBattingEntriesForPlayer(playerId: String): Flow<List<BattingEntryEntity>>

    @Query("SELECT * FROM bowling_entries WHERE matchId = :matchId")
    fun observeBowlingEntriesForMatch(matchId: String): Flow<List<BowlingEntryEntity>>

    @Query("SELECT * FROM bowling_entries")
    fun observeAllBowlingEntries(): Flow<List<BowlingEntryEntity>>

    @Query("SELECT * FROM deliveries WHERE strikerId = :playerId ORDER BY deliverySeq ASC")
    fun observeDeliveriesForBatter(playerId: String): Flow<List<DeliveryEntity>>

    @Query("SELECT * FROM partnerships WHERE matchId = :matchId ORDER BY wicketNo ASC")
    fun observePartnershipsForMatch(matchId: String): Flow<List<PartnershipEntity>>

    @Query("SELECT * FROM fall_of_wickets WHERE matchId = :matchId ORDER BY wicketNo ASC")
    fun observeFallOfWicketsForMatch(matchId: String): Flow<List<FallOfWicketEntity>>

    @Query("SELECT * FROM match_results")
    fun observeAllMatchResults(): Flow<List<MatchResultEntity>>

    @Query("SELECT * FROM match_results WHERE matchId = :matchId")
    fun observeMatchResult(matchId: String): Flow<MatchResultEntity?>

    @Query("SELECT * FROM match_results WHERE matchId = :matchId")
    suspend fun getMatchResultSync(matchId: String): MatchResultEntity?

    @Query("DELETE FROM innings WHERE matchId = :matchId")
    suspend fun deleteInningsForMatch(matchId: String)

    @Query("DELETE FROM deliveries WHERE matchId = :matchId")
    suspend fun deleteDeliveriesForMatch(matchId: String)

    @Query("DELETE FROM batting_entries WHERE matchId = :matchId")
    suspend fun deleteBattingEntriesForMatch(matchId: String)

    @Query("DELETE FROM bowling_entries WHERE matchId = :matchId")
    suspend fun deleteBowlingEntriesForMatch(matchId: String)

    @Query("DELETE FROM partnerships WHERE matchId = :matchId")
    suspend fun deletePartnershipsForMatch(matchId: String)

    @Query("DELETE FROM fall_of_wickets WHERE matchId = :matchId")
    suspend fun deleteFallOfWicketsForMatch(matchId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInnings(list: List<InningsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeliveries(list: List<DeliveryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBattingEntries(list: List<BattingEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBowlingEntries(list: List<BowlingEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPartnerships(list: List<PartnershipEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFallOfWickets(list: List<FallOfWicketEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatchResult(result: MatchResultEntity)

    @Query("DELETE FROM match_results WHERE matchId = :matchId")
    suspend fun deleteMatchResult(matchId: String)

    // Follows
    @Query("SELECT * FROM follows WHERE userId = :userId")
    fun observeFollows(userId: String): Flow<List<FollowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFollow(follow: FollowEntity)

    @Query("DELETE FROM follows WHERE userId = :userId AND targetType = :targetType AND targetId = :targetId")
    suspend fun deleteFollow(userId: String, targetType: String, targetId: String)

    // Leases & Outbox & SyncState
    @Query("SELECT * FROM scorer_leases WHERE matchId = :matchId")
    fun observeLease(matchId: String): Flow<ScorerLeaseEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLease(lease: ScorerLeaseEntity)

    @Query("SELECT * FROM outbox ORDER BY id ASC")
    fun observeOutbox(): Flow<List<OutboxEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOutbox(item: OutboxEntity)

    @Query("DELETE FROM outbox")
    suspend fun clearOutbox()

    @Query("SELECT * FROM sync_state")
    fun observeSyncState(): Flow<List<SyncStateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncState(item: SyncStateEntity)

    // Setup Drafts
    @Query("SELECT * FROM setup_drafts ORDER BY updatedAt DESC LIMIT 1")
    fun observeLatestDraft(): Flow<SetupDraftEntity?>

    @Query("SELECT * FROM setup_drafts WHERE draftId = :draftId")
    suspend fun getDraft(draftId: String): SetupDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraft(draft: SetupDraftEntity)

    @Query("DELETE FROM setup_drafts WHERE draftId = :draftId")
    suspend fun deleteDraft(draftId: String)

    // Event-sourced Match / Innings / Over / BallEvent projections
    @Query("SELECT * FROM event_matches WHERE matchId = :matchId")
    fun observeEventMatch(matchId: String): Flow<Match?>

    @Query("SELECT * FROM event_innings WHERE matchId = :matchId ORDER BY inningsNo ASC")
    fun observeEventInnings(matchId: String): Flow<List<Innings>>

    @Query("SELECT * FROM overs WHERE matchId = :matchId ORDER BY overNumber ASC")
    fun observeOversForMatch(matchId: String): Flow<List<Over>>

    @Query("SELECT * FROM ball_events WHERE matchId = :matchId ORDER BY sequenceNumber ASC")
    fun observeBallEventsForMatch(matchId: String): Flow<List<BallEvent>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEventMatch(match: Match)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEventInnings(innings: List<Innings>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOvers(overs: List<Over>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBallEvents(events: List<BallEvent>)

    @Query("DELETE FROM event_innings WHERE matchId = :matchId")
    suspend fun deleteEventInningsForMatch(matchId: String)

    @Query("DELETE FROM overs WHERE matchId = :matchId")
    suspend fun deleteOversForMatch(matchId: String)

    @Query("DELETE FROM ball_events WHERE matchId = :matchId")
    suspend fun deleteBallEventsForMatch(matchId: String)

    @Transaction
    suspend fun commitEventAndProjections(
        matchId: String,
        newEvent: ScoringEventEntity,
        voidTargetId: String?,
        newStatus: String,
        currentInningsNo: Int,
        seqHead: Long,
        innings: List<InningsEntity>,
        deliveries: List<DeliveryEntity>,
        battingEntries: List<BattingEntryEntity>,
        bowlingEntries: List<BowlingEntryEntity>,
        partnerships: List<PartnershipEntity>,
        fallOfWickets: List<FallOfWicketEntity>,
        result: MatchResultEntity?,
        eventMatch: Match? = null,
        eventInnings: List<Innings> = emptyList(),
        overs: List<Over> = emptyList(),
        ballEvents: List<BallEvent> = emptyList(),
        now: Long,
        extraEvents: List<ScoringEventEntity> = emptyList(),
        extraVoidTargetIds: List<String> = emptyList()
    ) {
        insertScoringEvent(newEvent)
        if (extraEvents.isNotEmpty()) {
            insertScoringEvents(extraEvents)
        }
        if (voidTargetId != null) {
            markEventVoided(voidTargetId, newEvent.id)
        }
        extraVoidTargetIds.forEach { targetId ->
            markEventVoided(targetId, newEvent.id)
        }
        val existingMatch = getMatchSync(matchId)
        if (existingMatch != null) {
            upsertMatch(
                existingMatch.copy(
                    status = newStatus,
                    currentInningsNo = currentInningsNo,
                    eventSeqHead = seqHead,
                    endedAt = if (newStatus == "COMPLETED" || newStatus == "ABANDONED") (existingMatch.endedAt ?: now) else null,
                    updatedAt = now
                )
            )
        }
        deleteInningsForMatch(matchId)
        deleteDeliveriesForMatch(matchId)
        deleteBattingEntriesForMatch(matchId)
        deleteBowlingEntriesForMatch(matchId)
        deletePartnershipsForMatch(matchId)
        deleteFallOfWicketsForMatch(matchId)
        if (innings.isNotEmpty()) insertInnings(innings)
        if (deliveries.isNotEmpty()) insertDeliveries(deliveries)
        if (battingEntries.isNotEmpty()) insertBattingEntries(battingEntries)
        if (bowlingEntries.isNotEmpty()) insertBowlingEntries(bowlingEntries)
        if (partnerships.isNotEmpty()) insertPartnerships(partnerships)
        if (fallOfWickets.isNotEmpty()) insertFallOfWickets(fallOfWickets)
        if (result != null) {
            upsertMatchResult(result)
        } else {
            deleteMatchResult(matchId)
        }
        if (eventMatch != null) {
            upsertEventMatch(eventMatch)
        }
        deleteEventInningsForMatch(matchId)
        deleteOversForMatch(matchId)
        deleteBallEventsForMatch(matchId)
        if (eventInnings.isNotEmpty()) insertEventInnings(eventInnings)
        if (overs.isNotEmpty()) insertOvers(overs)
        if (ballEvents.isNotEmpty()) insertBallEvents(ballEvents)
    }
}
