package com.example.data.repository

import com.example.data.local.*
import com.example.engine.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class MatchCardSummary(
    val match: MatchEntity,
    val teamA: TeamEntity?,
    val teamB: TeamEntity?,
    val ruleSet: RuleSetEntity?,
    val innings: List<InningsEntity>,
    val result: MatchResultEntity?
)

data class PlayerAggregateStats(
    val player: PlayerEntity,
    val inningsCount: Int,
    val notOuts: Int,
    val runs: Int,
    val balls: Int,
    val fours: Int,
    val sixes: Int,
    val fifties: Int,
    val hundreds: Int,
    val highestScore: Int,
    val highestNotOut: Boolean,
    val wickets: Int,
    val ballsBowled: Int,
    val runsConceded: Int
) {
    val average: Double?
        get() {
            val dismissals = (inningsCount - notOuts).coerceAtLeast(0)
            return if (dismissals == 0) null else runs.toDouble() / dismissals
        }
    val strikeRate: Double
        get() = if (balls == 0) 0.0 else (runs.toDouble() / balls) * 100.0
    val bowlingEconomy: Double
        get() = if (ballsBowled == 0) 0.0 else (runsConceded.toDouble() * 6.0) / ballsBowled
}

data class PointsTableRow(
    val team: TeamEntity,
    val played: Int,
    val won: Int,
    val lost: Int,
    val tied: Int,
    val points: Int,
    val nrr: Double
)

data class MatchLiveBundle(
    val match: MatchEntity,
    val rules: RuleSet,
    val state: MatchState,
    val teamA: TeamEntity?,
    val teamB: TeamEntity?,
    val playersById: Map<String, PlayerEntity>,
    val teamAPlayerIds: List<String>,
    val teamBPlayerIds: List<String>,
    val events: List<ScoringEventEntity>,
    val result: MatchResultEntity?
)

class BatTrackRepository(
    private val db: BatTrackDatabase,
    private val engine: ScoringEngine,
    private val onLocalDataChanged: () -> Unit = {}
) {
    private val dao = db.dao()
    val eventSourcedDao: EventSourcedDao = db.eventSourcedDao()
    val eventSourced: EventSourcedMatchRepository = EventSourcedMatchRepository(eventSourcedDao)

    suspend fun ensureSeeded() {
        SampleDataSeeder(dao, engine).seedIfEmpty()
    }

    fun observeMatchSummaries(): Flow<List<MatchCardSummary>> = combine(
        dao.observeAllMatches(),
        dao.observeAllMatchTeams(),
        dao.observeAllTeams(),
        dao.observeRuleSets(),
        dao.observeAllInnings(),
        dao.observeAllMatchResults()
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val matches = arr[0] as List<MatchEntity>
        @Suppress("UNCHECKED_CAST")
        val matchTeams = arr[1] as List<MatchTeamEntity>
        @Suppress("UNCHECKED_CAST")
        val teams = (arr[2] as List<TeamEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val rules = (arr[3] as List<RuleSetEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val innings = (arr[4] as List<InningsEntity>).groupBy { it.matchId }
        @Suppress("UNCHECKED_CAST")
        val results = (arr[5] as List<MatchResultEntity>).associateBy { it.matchId }

        matches.map { m ->
            val mts = matchTeams.filter { it.matchId == m.id }
            val sideA = mts.firstOrNull { it.side == "A" }?.teamId?.let { teams[it] }
            val sideB = mts.firstOrNull { it.side == "B" }?.teamId?.let { teams[it] }
            MatchCardSummary(
                match = m,
                teamA = sideA,
                teamB = sideB,
                ruleSet = rules[m.ruleSetId],
                innings = innings[m.id].orEmpty().sortedBy { it.inningsNo },
                result = results[m.id]
            )
        }
    }

    fun observeCompletedMatchSummaries(): Flow<List<MatchCardSummary>> =
        searchCompletedMatchSummaries("")

    fun searchCompletedMatchSummaries(query: String): Flow<List<MatchCardSummary>> {
        val trimmed = query.trim()
        val queryPattern = if (trimmed.isEmpty()) "%%" else "%$trimmed%"
        val monthPattern = if (trimmed.isEmpty()) "" else extractMonthNumberPattern(trimmed)
        val dayPattern = if (trimmed.isEmpty()) "" else extractDayNumberPattern(trimmed)

        return combine(
            dao.searchCompletedMatches(
                queryPattern = queryPattern,
                monthPattern = monthPattern,
                dayPattern = dayPattern
            ),
            dao.observeAllMatchTeams(),
            dao.observeAllTeams(),
            dao.observeRuleSets(),
            dao.observeAllInnings(),
            dao.observeAllMatchResults()
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            val matches = arr[0] as List<MatchEntity>
            @Suppress("UNCHECKED_CAST")
            val matchTeams = arr[1] as List<MatchTeamEntity>
            @Suppress("UNCHECKED_CAST")
            val teams = (arr[2] as List<TeamEntity>).associateBy { it.id }
            @Suppress("UNCHECKED_CAST")
            val rules = (arr[3] as List<RuleSetEntity>).associateBy { it.id }
            @Suppress("UNCHECKED_CAST")
            val innings = (arr[4] as List<InningsEntity>).groupBy { it.matchId }
            @Suppress("UNCHECKED_CAST")
            val results = (arr[5] as List<MatchResultEntity>).associateBy { it.matchId }

            val summaries = matches.map { m ->
                val mts = matchTeams.filter { it.matchId == m.id }
                val sideA = mts.firstOrNull { it.side == "A" }?.teamId?.let { teams[it] }
                val sideB = mts.firstOrNull { it.side == "B" }?.teamId?.let { teams[it] }
                MatchCardSummary(
                    match = m,
                    teamA = sideA,
                    teamB = sideB,
                    ruleSet = rules[m.ruleSetId],
                    innings = innings[m.id].orEmpty().sortedBy { it.inningsNo },
                    result = results[m.id]
                )
            }
            if (trimmed.isEmpty()) {
                summaries
            } else {
                summaries.filter { matchesSearchQuery(it, trimmed) }
            }
        }
    }

    private fun matchesSearchQuery(summary: MatchCardSummary, query: String): Boolean {
        val q = query.lowercase(Locale.getDefault())
        if (summary.teamA?.name?.lowercase(Locale.getDefault())?.contains(q) == true) return true
        if (summary.teamA?.shortCode?.lowercase(Locale.getDefault())?.contains(q) == true) return true
        if (summary.teamB?.name?.lowercase(Locale.getDefault())?.contains(q) == true) return true
        if (summary.teamB?.shortCode?.lowercase(Locale.getDefault())?.contains(q) == true) return true
        if (summary.match.venue.lowercase(Locale.getDefault()).contains(q)) return true
        if (summary.result?.summaryText?.lowercase(Locale.getDefault())?.contains(q) == true) return true

        val ts = summary.match.endedAt
            ?: summary.match.scheduledAt.takeIf { it > 0L }
            ?: summary.match.updatedAt
        val date = Date(ts)
        val dateFormats = listOf(
            "dd MMM yyyy",
            "d MMM yyyy",
            "dd MMMM yyyy",
            "d MMMM yyyy",
            "yyyy-MM-dd",
            "dd/MM/yyyy",
            "MM/dd/yyyy"
        )
        return dateFormats.any { pattern ->
            SimpleDateFormat(pattern, Locale.getDefault())
                .format(date)
                .lowercase(Locale.getDefault())
                .contains(q)
        }
    }

    private fun extractMonthNumberPattern(query: String): String {
        val lower = query.lowercase(Locale.getDefault())
        val monthMap = listOf(
            "jan" to "01",
            "feb" to "02",
            "mar" to "03",
            "apr" to "04",
            "may" to "05",
            "jun" to "06",
            "jul" to "07",
            "aug" to "08",
            "sep" to "09",
            "oct" to "10",
            "nov" to "11",
            "dec" to "12"
        )
        return monthMap.firstOrNull { (abbr, _) -> lower.contains(abbr) }?.second ?: ""
    }

    private fun extractDayNumberPattern(query: String): String {
        val token = Regex("\\b([1-9]|[12][0-9]|3[01])\\b").find(query)?.groupValues?.getOrNull(1)
            ?: return ""
        return token.padStart(2, '0')
    }

    fun observeMatchBundle(matchId: String): Flow<MatchLiveBundle?> = combine(
        dao.observeMatch(matchId),
        dao.observeAllMatchTeams(),
        dao.observeAllTeams(),
        dao.observeAllPlayers(),
        dao.observeMatchPlayers(matchId),
        dao.observeScoringEvents(matchId),
        dao.observeRuleSets(),
        dao.observeMatchResult(matchId)
    ) { arr ->
        val match = arr[0] as? MatchEntity ?: return@combine null
        @Suppress("UNCHECKED_CAST")
        val allMatchTeams = arr[1] as List<MatchTeamEntity>
        @Suppress("UNCHECKED_CAST")
        val teams = (arr[2] as List<TeamEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val players = (arr[3] as List<PlayerEntity>).associateBy { it.id }
        @Suppress("UNCHECKED_CAST")
        val matchPlayers = arr[4] as List<MatchPlayerEntity>
        @Suppress("UNCHECKED_CAST")
        val eventEntities = arr[5] as List<ScoringEventEntity>
        @Suppress("UNCHECKED_CAST")
        val ruleSets = (arr[6] as List<RuleSetEntity>).associateBy { it.id }
        val resultEntity = arr[7] as? MatchResultEntity

        val rules = ruleSets[match.ruleSetId]?.toDomain() ?: PresetRuleSets.Standard
        val mts = allMatchTeams.filter { it.matchId == matchId }
        val mtA = mts.firstOrNull { it.side == "A" }
        val mtB = mts.firstOrNull { it.side == "B" }
        val domainEvents = eventEntities.map { EventSerializer.fromJson(it.payload) }
        val state = when (val res = engine.replay(matchId, rules, domainEvents)) {
            is EngineResult.Ok -> res.state
            is EngineResult.Rejected -> MatchState(matchId = matchId, rules = rules)
        }
        MatchLiveBundle(
            match = match,
            rules = rules,
            state = state,
            teamA = mtA?.teamId?.let { teams[it] },
            teamB = mtB?.teamId?.let { teams[it] },
            playersById = players,
            teamAPlayerIds = matchPlayers.filter { it.matchTeamId == mtA?.id }.sortedBy { it.batOrder }.map { it.playerId },
            teamBPlayerIds = matchPlayers.filter { it.matchTeamId == mtB?.id }.sortedBy { it.batOrder }.map { it.playerId },
            events = eventEntities,
            result = resultEntity
        )
    }

    fun observeAllTeams(): Flow<List<TeamEntity>> = dao.observeAllTeams()
    fun observeTeam(teamId: String): Flow<TeamEntity?> = dao.observeTeam(teamId)
    fun observeTeamPlayers(teamId: String): Flow<List<PlayerEntity>> = dao.observeTeamPlayers(teamId)
    fun observeAllPlayers(): Flow<List<PlayerEntity>> = dao.observeAllPlayers()
    fun observePlayer(playerId: String): Flow<PlayerEntity?> = dao.observePlayer(playerId)
    fun observeAllTeamLinks(): Flow<List<TeamPlayerEntity>> = dao.observeAllTeamLinks()
    fun observeRuleSets(): Flow<List<RuleSetEntity>> = dao.observeRuleSets()
    fun observeTournaments(): Flow<List<TournamentEntity>> = dao.observeTournaments()
    fun observeTournamentTeams(tournamentId: String): Flow<List<TournamentTeamEntity>> = dao.observeTournamentTeams(tournamentId)
    fun observeFollows(): Flow<List<FollowEntity>> = dao.observeFollows("local_user")
    fun observePendingEventCount(): Flow<Int> = dao.observePendingEventCount()
    fun observeSyncState(): Flow<List<SyncStateEntity>> = dao.observeSyncState()
    fun observeLatestDraft(): Flow<SetupDraftEntity?> = dao.observeLatestDraft()
    fun observeEventMatch(matchId: String): Flow<Match?> = eventSourced.observeMatch(matchId)
    fun observeEventInnings(matchId: String): Flow<List<Innings>> = eventSourced.observeInningsForMatch(matchId)
    fun observeOversForMatch(matchId: String): Flow<List<Over>> = eventSourced.observeOversForMatch(matchId)
    fun observeBallEventsForMatch(matchId: String): Flow<List<BallEvent>> = eventSourced.observeBallEventsForMatch(matchId)

    fun observePlayerStats(playerId: String): Flow<PlayerAggregateStats?> = combine(
        dao.observePlayer(playerId),
        dao.observeBattingEntriesForPlayer(playerId),
        dao.observeAllBowlingEntries()
    ) { player, batList, allBowl ->
        if (player == null) return@combine null
        val bowlList = allBowl.filter { it.playerId == playerId }
        val activeBat = batList.filter { it.status != "DID_NOT_BAT" }
        var high = 0
        var highNotOut = false
        activeBat.forEach { entry ->
            if (entry.runs > high || (entry.runs == high && entry.status != "OUT")) {
                high = entry.runs
                highNotOut = entry.status != "OUT"
            }
        }
        PlayerAggregateStats(
            player = player,
            inningsCount = activeBat.size,
            notOuts = activeBat.count { it.status == "NOT_OUT" || it.status == "RETIRED_HURT" || it.status == "BATTING" },
            runs = activeBat.sumOf { it.runs },
            balls = activeBat.sumOf { it.ballsFaced },
            fours = activeBat.sumOf { it.fours },
            sixes = activeBat.sumOf { it.sixes },
            fifties = activeBat.count { it.runs in 50..99 },
            hundreds = activeBat.count { it.runs >= 100 },
            highestScore = high,
            highestNotOut = highNotOut,
            wickets = bowlList.sumOf { it.wickets },
            ballsBowled = bowlList.sumOf { it.legalBalls },
            runsConceded = bowlList.sumOf { it.runsConceded }
        )
    }

    fun observeAllPlayerStats(): Flow<List<PlayerAggregateStats>> = combine(
        dao.observeAllPlayers(),
        dao.observeAllBattingEntries(),
        dao.observeAllBowlingEntries()
    ) { players, batEntries, bowlEntries ->
        val batByPlayer = batEntries.groupBy { it.playerId }
        val bowlByPlayer = bowlEntries.groupBy { it.playerId }
        players.map { player ->
            val activeBat = batByPlayer[player.id].orEmpty().filter { it.status != "DID_NOT_BAT" }
            val bowlList = bowlByPlayer[player.id].orEmpty()
            var high = 0
            var highNotOut = false
            activeBat.forEach { entry ->
                if (entry.runs > high || (entry.runs == high && entry.status != "OUT")) {
                    high = entry.runs
                    highNotOut = entry.status != "OUT"
                }
            }
            PlayerAggregateStats(
                player = player,
                inningsCount = activeBat.size,
                notOuts = activeBat.count { it.status == "NOT_OUT" || it.status == "RETIRED_HURT" || it.status == "BATTING" },
                runs = activeBat.sumOf { it.runs },
                balls = activeBat.sumOf { it.ballsFaced },
                fours = activeBat.sumOf { it.fours },
                sixes = activeBat.sumOf { it.sixes },
                fifties = activeBat.count { it.runs in 50..99 },
                hundreds = activeBat.count { it.runs >= 100 },
                highestScore = high,
                highestNotOut = highNotOut,
                wickets = bowlList.sumOf { it.wickets },
                ballsBowled = bowlList.sumOf { it.legalBalls },
                runsConceded = bowlList.sumOf { it.runsConceded }
            )
        }
    }

    fun observePlayerDeliveries(playerId: String): Flow<List<DeliveryEntity>> =
        dao.observeDeliveriesForBatter(playerId)

    fun observePlayerBattingEntries(playerId: String): Flow<List<BattingEntryEntity>> =
        dao.observeBattingEntriesForPlayer(playerId)

    fun observeTournamentPointsTable(tournamentId: String): Flow<List<PointsTableRow>> = combine(
        dao.observeTournamentTeams(tournamentId),
        dao.observeAllTeams(),
        observeMatchSummaries(),
        dao.observeTournaments()
    ) { tTeams, allTeams, summaries, tournaments ->
        val trn = tournaments.firstOrNull { it.id == tournamentId }
        val winPts = trn?.pointsWin ?: 2
        val tiePts = trn?.pointsTie ?: 1
        val teamMap = allTeams.associateBy { it.id }
        val trnMatches = summaries.filter { it.match.tournamentId == tournamentId && it.match.status == "COMPLETED" }

        tTeams.mapNotNull { link ->
            val team = teamMap[link.teamId] ?: return@mapNotNull null
            var played = 0
            var won = 0
            var lost = 0
            var tied = 0
            var runsFor = 0
            var ballsFor = 0
            var runsAgainst = 0
            var ballsAgainst = 0

            trnMatches.forEach { summary ->
                val isParticipant = summary.teamA?.id == team.id || summary.teamB?.id == team.id
                if (!isParticipant) return@forEach
                played++
                val res = summary.result
                when {
                    res?.resultType == "TIE" -> tied++
                    res?.winnerTeamId == team.id -> won++
                    res?.winnerTeamId != null -> lost++
                }
                val bpo = summary.ruleSet?.ballsPerOver ?: 6
                val maxBalls = (summary.ruleSet?.oversPerInnings ?: 20) * bpo
                summary.innings.forEach { inn ->
                    val effectiveBalls = if (inn.endReason == "ALL_OUT") maxBalls else inn.legalBalls.coerceAtLeast(1)
                    if (inn.battingTeamId == team.id) {
                        runsFor += inn.runs
                        ballsFor += effectiveBalls
                    } else {
                        runsAgainst += inn.runs
                        ballsAgainst += effectiveBalls
                    }
                }
            }
            val rrFor = if (ballsFor == 0) 0.0 else runsFor.toDouble() / (ballsFor / 6.0)
            val rrAg = if (ballsAgainst == 0) 0.0 else runsAgainst.toDouble() / (ballsAgainst / 6.0)
            PointsTableRow(
                team = team,
                played = played,
                won = won,
                lost = lost,
                tied = tied,
                points = won * winPts + tied * tiePts,
                nrr = rrFor - rrAg
            )
        }.sortedWith(compareByDescending<PointsTableRow> { it.points }.thenByDescending { it.nrr })
    }

    suspend fun toggleFollowMatch(matchId: String, currentlyFollowed: Boolean) {
        if (currentlyFollowed) {
            dao.deleteFollow("local_user", "MATCH", matchId)
        } else {
            dao.upsertFollow(FollowEntity("local_user", "MATCH", matchId, System.currentTimeMillis()))
        }
    }

    suspend fun saveSetupDraft(draft: SetupDraftEntity) = dao.upsertDraft(draft)
    suspend fun deleteSetupDraft(draftId: String) = dao.deleteDraft(draftId)

    suspend fun createTeam(name: String, shortCode: String, colourHex: String, isGuest: Boolean = false): TeamEntity {
        val now = System.currentTimeMillis()
        val id = "team_${UUID.randomUUID().toString().take(8)}"
        val code = shortCode.uppercase().take(4).ifBlank { name.take(3).uppercase() }
        val team = TeamEntity(
            id = id,
            name = name.trim(),
            shortCode = code,
            colourHex = colourHex,
            ownerUserId = "local_user",
            isGuestTeam = isGuest,
            inviteCode = code + (1000..9999).random(),
            createdAt = now,
            updatedAt = now
        )
        dao.upsertTeam(team)
        return team
    }

    suspend fun addPlayerToTeam(
        teamId: String,
        fullName: String,
        role: String,
        battingHand: String,
        jerseyNo: Int?
    ): PlayerEntity {
        val now = System.currentTimeMillis()
        val player = PlayerEntity(
            id = "p_${UUID.randomUUID().toString().take(8)}",
            fullName = fullName.trim(),
            battingHand = battingHand,
            primaryRole = role,
            jerseyNo = jerseyNo,
            createdAt = now,
            updatedAt = now
        )
        val currentCount = dao.getTeamPlayersSync(teamId).size
        dao.upsertPlayer(player)
        dao.upsertTeamPlayer(
            TeamPlayerEntity(
                teamId = teamId,
                playerId = player.id,
                role = "PLAYER",
                defaultBatOrder = currentCount + 1,
                joinedAt = now
            )
        )
        return player
    }

    suspend fun createGuestSquadIfEmpty(teamId: String, prefix: String, count: Int = 8) {
        val existing = dao.getTeamPlayersSync(teamId)
        if (existing.size >= count) return
        val needed = count - existing.size
        repeat(needed) { idx ->
            addPlayerToTeam(
                teamId = teamId,
                fullName = "$prefix Player ${existing.size + idx + 1}",
                role = if (idx == 0) "WK" else if (idx > count - 4) "BOWL" else "BAT",
                battingHand = "RIGHT",
                jerseyNo = existing.size + idx + 1
            )
        }
    }

    suspend fun saveRuleSet(ruleSet: RuleSet) {
        dao.upsertRuleSet(ruleSet.toEntity(isSystemPreset = false, updatedAt = System.currentTimeMillis()))
    }

    suspend fun createTournament(name: String, format: String, teamIds: List<String>): TournamentEntity {
        val now = System.currentTimeMillis()
        val trn = TournamentEntity(
            id = "trn_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            format = format,
            season = "2026",
            organiserUserId = "local_user",
            createdAt = now
        )
        dao.upsertTournament(trn)
        dao.upsertTournamentTeams(teamIds.map { TournamentTeamEntity(trn.id, it) })
        return trn
    }

    suspend fun startNewMatch(
        teamAId: String,
        teamBId: String,
        ruleSetId: String,
        oversOverride: Int,
        venue: String,
        tournamentId: String?,
        tossWinnerTeamId: String,
        tossDecision: TossDecision,
        teamAOrder: List<String>,
        teamBOrder: List<String>,
        captainAId: String?,
        keeperAId: String?,
        captainBId: String?,
        keeperBId: String?,
        strikerId: String,
        nonStrikerId: String,
        openingBowlerId: String,
        draftIdToDelete: String?
    ): String {
        val now = System.currentTimeMillis()
        val matchId = "match_${UUID.randomUUID().toString().take(10)}"

        // Ensure custom rule version if overs overridden from preset
        val baseRule = dao.getRuleSetById(ruleSetId)?.toDomain() ?: PresetRuleSets.Standard
        val effectiveRuleId = if (baseRule.oversPerInnings != oversOverride) {
            val customId = "rule_match_${matchId}"
            val customRule = baseRule.copy(
                id = customId,
                name = "${baseRule.name} (${oversOverride}ov)",
                oversPerInnings = oversOverride,
                maxOversPerBowler = kotlin.math.ceil(oversOverride / 5.0).toInt().coerceAtLeast(1)
            )
            dao.upsertRuleSet(customRule.toEntity(isSystemPreset = false, updatedAt = now))
            customId
        } else {
            ruleSetId
        }

        val match = MatchEntity(
            id = matchId,
            tournamentId = tournamentId,
            ruleSetId = effectiveRuleId,
            ruleSetVersion = 1,
            status = "LIVE",
            scheduledAt = now,
            startedAt = now,
            venue = venue.ifBlank { "Club Ground" },
            tossWinnerTeamId = tossWinnerTeamId,
            tossDecision = tossDecision.name,
            currentInningsNo = 1,
            updatedAt = now
        )
        dao.upsertMatch(match)

        val mtAId = "mt_${matchId}_A"
        val mtBId = "mt_${matchId}_B"
        dao.upsertMatchTeams(
            listOf(
                MatchTeamEntity(mtAId, matchId, teamAId, "A", captainAId, keeperAId),
                MatchTeamEntity(mtBId, matchId, teamBId, "B", captainBId, keeperBId)
            )
        )
        val matchPlayers = teamAOrder.mapIndexed { idx, pid ->
            MatchPlayerEntity("mp_${matchId}_A_$idx", mtAId, pid, idx + 1)
        } + teamBOrder.mapIndexed { idx, pid ->
            MatchPlayerEntity("mp_${matchId}_B_$idx", mtBId, pid, idx + 1)
        }
        dao.upsertMatchPlayers(matchPlayers)

        dao.upsertLease(
            ScorerLeaseEntity(
                matchId = matchId,
                holderUserId = "local_user",
                holderDeviceId = "local_device",
                epoch = 1,
                expiresAt = now + 3_600_000L
            )
        )

        val firstBattingTeamId = if (
            (tossWinnerTeamId == teamAId && tossDecision == TossDecision.BAT) ||
            (tossWinnerTeamId == teamBId && tossDecision == TossDecision.FIELD)
        ) teamAId else teamBId
        val firstBowlingTeamId = if (firstBattingTeamId == teamAId) teamBId else teamAId

        appendEvent(matchId) { seq ->
            MatchStarted(
                id = UUID.randomUUID().toString(),
                seq = seq,
                sideATeamId = teamAId,
                sideBTeamId = teamBId,
                tossWinnerTeamId = tossWinnerTeamId,
                decision = tossDecision,
                clientTs = now
            )
        }
        appendEvent(matchId) { seq ->
            InningsStarted(
                id = UUID.randomUUID().toString(),
                seq = seq,
                inningsNo = 1,
                battingTeamId = firstBattingTeamId,
                bowlingTeamId = firstBowlingTeamId,
                strikerId = strikerId,
                nonStrikerId = nonStrikerId,
                bowlerId = openingBowlerId,
                clientTs = now + 10
            )
        }

        if (draftIdToDelete != null) {
            dao.deleteDraft(draftIdToDelete)
        }
        return matchId
    }

    suspend fun appendEvent(
        matchId: String,
        eventFactory: (nextSeq: Long) -> ScoringEvent
    ): EngineResult {
        val match = dao.getMatchSync(matchId)
            ?: return EngineResult.Rejected(ErrorCode.E_INVALID_STATE, "Match not found.")
        val rules = dao.getRuleSetById(match.ruleSetId)?.toDomain() ?: PresetRuleSets.Standard
        val existingEntities = dao.getScoringEventsSync(matchId)
        val nextSeq = (existingEntities.maxOfOrNull { it.seq } ?: 0L) + 1L
        val newEvent = eventFactory(nextSeq)
        val domainEvents = existingEntities.map { EventSerializer.fromJson(it.payload) } + newEvent

        val replayResult = engine.replay(matchId, rules, domainEvents)
        if (replayResult is EngineResult.Rejected) {
            return replayResult
        }
        val state = (replayResult as EngineResult.Ok).state
        val now = System.currentTimeMillis()
        val newEntity = ScoringEventEntity(
            id = newEvent.id,
            matchId = matchId,
            seq = newEvent.seq,
            type = EventSerializer.eventTypeName(newEvent),
            payload = EventSerializer.toJson(newEvent),
            deviceId = "local_device",
            leaseEpoch = newEvent.leaseEpoch,
            clientTs = newEvent.clientTs.takeIf { it > 0L } ?: now,
            syncState = "PENDING"
        )
        val voidTargetId = (newEvent as? EventVoided)?.targetEventId
        dao.commitEventAndProjections(
            matchId = matchId,
            newEvent = newEntity,
            voidTargetId = voidTargetId,
            newStatus = state.status.name,
            currentInningsNo = state.currentInningsNo,
            seqHead = state.lastSeq,
            innings = state.inningsList.map { it.toEntity(matchId) },
            deliveries = state.inningsList.flatMap { inn ->
                inn.deliveries.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            battingEntries = state.inningsList.flatMap { inn ->
                inn.batters.values.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            bowlingEntries = state.inningsList.flatMap { inn ->
                inn.bowlers.values.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            partnerships = state.inningsList.flatMap { inn ->
                val allP = inn.partnerships + listOfNotNull(inn.currentPartnership)
                allP.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            fallOfWickets = state.inningsList.flatMap { inn ->
                inn.fallOfWickets.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            result = state.resultDraft?.takeIf { state.status == MatchStatus.COMPLETED || state.status == MatchStatus.ABANDONED }
                ?.toEntity(matchId, now),
            eventMatch = state.toEventMatch(matchId, match.venue, now),
            eventInnings = state.inningsList.map { it.toEventInnings(matchId) },
            overs = state.buildOverEntities(matchId),
            ballEvents = state.buildBallEventEntities(matchId, now),
            now = now
        )
        onLocalDataChanged()
        return replayResult
    }

    suspend fun undoLastScoringAction(matchId: String): Pair<EngineResult, ScoringEvent?> {
        val entities = dao.getScoringEventsSync(matchId)
        val domainEvents = entities.map { EventSerializer.fromJson(it.payload) }
        val active = engine.resolveActiveEvents(domainEvents)
        // Protect MatchStarted and first InningsStarted from accidental undo
        val lastUndoable = active.lastOrNull { ev ->
            ev !is MatchStarted && !(ev is InningsStarted && ev.inningsNo == 1)
        } ?: return EngineResult.Rejected(ErrorCode.E_INVALID_STATE, "Nothing to undo.") to null

        val res = appendEvent(matchId) { seq ->
            EventVoided(
                id = UUID.randomUUID().toString(),
                seq = seq,
                targetEventId = lastUndoable.id,
                clientTs = System.currentTimeMillis()
            )
        }
        return res to lastUndoable
    }

    /**
     * Removes the last added BallEvent from Room and recalculates the full innings & match state.
     */
    suspend fun undoLastBallEvent(matchId: String): Pair<EngineResult, ScoringEvent?> {
        val match = dao.getMatchSync(matchId)
            ?: return EngineResult.Rejected(ErrorCode.E_INVALID_STATE, "Match not found.") to null
        val rules = dao.getRuleSetById(match.ruleSetId)?.toDomain() ?: PresetRuleSets.Standard
        val lastBall = eventSourced.getLastActiveBallEvent(matchId)
        val existingEntities = dao.getScoringEventsSync(matchId)
        val domainEvents = existingEntities.map { EventSerializer.fromJson(it.payload) }
        val active = engine.resolveActiveEvents(domainEvents)

        val targetDelivery = (lastBall?.let { lb ->
            active.lastOrNull { it is Delivery && it.id == lb.eventId }
        } ?: active.lastOrNull { it is Delivery }) as? Delivery

        if (targetDelivery == null) {
            if (lastBall != null) {
                eventSourced.deleteBallEventById(lastBall.eventId)
                val replayRes = engine.replay(matchId, rules, domainEvents)
                return replayRes to null
            }
            return EngineResult.Rejected(ErrorCode.E_INVALID_STATE, "No ball events to undo.") to null
        }

        val trailingTransitions = active.filter { ev ->
            ev.seq > targetDelivery.seq &&
                (ev is BowlerSelected || ev is BatterArrived || ev is InningsEnded || ev is MatchEnded)
        }
        val targetsToVoid = listOf(targetDelivery) + trailingTransitions
        val baseSeq = (existingEntities.maxOfOrNull { it.seq } ?: 0L) + 1L
        val now = System.currentTimeMillis()
        val voidEvents = targetsToVoid.mapIndexed { index, target ->
            EventVoided(
                id = UUID.randomUUID().toString(),
                seq = baseSeq + index,
                targetEventId = target.id,
                clientTs = now
            )
        }

        val replayResult = engine.replay(matchId, rules, domainEvents + voidEvents)
        if (replayResult is EngineResult.Rejected) {
            return replayResult to null
        }
        val state = (replayResult as EngineResult.Ok).state
        val voidEntities = voidEvents.map { ev ->
            ScoringEventEntity(
                id = ev.id,
                matchId = matchId,
                seq = ev.seq,
                type = EventSerializer.eventTypeName(ev),
                payload = EventSerializer.toJson(ev),
                deviceId = "local_device",
                leaseEpoch = ev.leaseEpoch,
                clientTs = now,
                syncState = "PENDING"
            )
        }
        val primaryVoid = voidEntities.first()
        val extraVoids = voidEntities.drop(1)

        dao.commitEventAndProjections(
            matchId = matchId,
            newEvent = primaryVoid,
            voidTargetId = targetDelivery.id,
            newStatus = state.status.name,
            currentInningsNo = state.currentInningsNo,
            seqHead = state.lastSeq,
            innings = state.inningsList.map { it.toEntity(matchId) },
            deliveries = state.inningsList.flatMap { inn ->
                inn.deliveries.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            battingEntries = state.inningsList.flatMap { inn ->
                inn.batters.values.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            bowlingEntries = state.inningsList.flatMap { inn ->
                inn.bowlers.values.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            partnerships = state.inningsList.flatMap { inn ->
                val allP = inn.partnerships + listOfNotNull(inn.currentPartnership)
                allP.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            fallOfWickets = state.inningsList.flatMap { inn ->
                inn.fallOfWickets.map { it.toEntity(matchId, "${matchId}_inn_${inn.inningsNo}") }
            },
            result = state.resultDraft?.takeIf { state.status == MatchStatus.COMPLETED || state.status == MatchStatus.ABANDONED }
                ?.toEntity(matchId, now),
            eventMatch = state.toEventMatch(matchId, match.venue, now),
            eventInnings = state.inningsList.map { it.toEventInnings(matchId) },
            overs = state.buildOverEntities(matchId),
            ballEvents = state.buildBallEventEntities(matchId, now),
            now = now,
            extraEvents = extraVoids,
            extraVoidTargetIds = trailingTransitions.map { it.id }
        )

        onLocalDataChanged()
        return replayResult to targetDelivery
    }

    suspend fun redoEvent(matchId: String, voidedEvent: ScoringEvent): EngineResult {
        return appendEvent(matchId) { seq ->
            val freshId = UUID.randomUUID().toString()
            when (voidedEvent) {
                is Delivery -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is BowlerSelected -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is BatterArrived -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is StrikeOverride -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is Retired -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is PenaltyRuns -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is OverEndedEarly -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is TargetRevised -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is InningsEnded -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                is MatchEnded -> voidedEvent.copy(id = freshId, seq = seq, clientTs = System.currentTimeMillis())
                else -> voidedEvent
            }
        }
    }

    suspend fun editHistoricalDelivery(
        matchId: String,
        targetEventId: String,
        newBatRuns: Int,
        newExtra: ExtraType?,
        newExtraRuns: Int,
        newIsBoundary: Boolean
    ): EngineResult {
        val entities = dao.getScoringEventsSync(matchId)
        val original = entities.firstOrNull { it.id == targetEventId }
            ?.let { EventSerializer.fromJson(it.payload) as? Delivery }
            ?: return EngineResult.Rejected(ErrorCode.E_INVALID_STATE, "Delivery not found.")

        val replacement = original.copy(
            id = UUID.randomUUID().toString(),
            batRuns = newBatRuns,
            extra = newExtra,
            extraRuns = newExtraRuns,
            isBoundary = newIsBoundary,
            runsRun = if (newIsBoundary) 0 else newBatRuns
        )
        return appendEvent(matchId) { seq ->
            EventVoided(
                id = UUID.randomUUID().toString(),
                seq = seq,
                targetEventId = targetEventId,
                replacementEvent = replacement,
                clientTs = System.currentTimeMillis()
            )
        }
    }

    suspend fun confirmSyncLocalCheckpoint(): Int {
        val pending = dao.getPendingEventsSync()
        if (pending.isNotEmpty()) {
            dao.updateEventsSyncState(pending.map { it.id }, "ACKED")
        }
        dao.clearOutbox()
        dao.upsertSyncState(SyncStateEntity("last_sync_at", System.currentTimeMillis().toString()))
        return pending.size
    }

    suspend fun buildMatchExportJson(matchId: String): String {
        val match = dao.getMatchSync(matchId) ?: return "{}"
        return buildSingleMatchJsonObject(match).toString(2)
    }

    suspend fun buildAllMatchesExportJson(onlyCompleted: Boolean = false): String {
        val matches = if (onlyCompleted) {
            dao.observeCompletedMatches().first()
        } else {
            dao.observeAllMatches().first()
        }
        val root = JSONObject()
        root.put("format", "battrack_offline_backup_v1")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("matchCount", matches.size)
        val arr = JSONArray()
        matches.forEach { m ->
            arr.put(buildSingleMatchJsonObject(m))
        }
        root.put("matches", arr)
        return root.toString(2)
    }

    private suspend fun buildSingleMatchJsonObject(match: MatchEntity): JSONObject {
        val matchId = match.id
        val events = dao.getScoringEventsSync(matchId)
        val matchTeams = dao.getMatchTeamsSync(matchId)
        val teamMap = dao.observeAllTeams().first().associateBy { it.id }
        val ruleSet = dao.getRuleSetById(match.ruleSetId)
        val inningsList = dao.observeInningsForMatch(matchId).first()
        val result = dao.getMatchResultSync(matchId)

        val sideA = matchTeams.firstOrNull { it.side == "A" }?.teamId?.let { teamMap[it] }
        val sideB = matchTeams.firstOrNull { it.side == "B" }?.teamId?.let { teamMap[it] }

        val root = JSONObject()
        root.put("matchId", match.id)
        root.put("status", match.status)
        root.put("venue", match.venue)
        root.put("scheduledAt", match.scheduledAt)
        root.put("startedAt", match.startedAt ?: JSONObject.NULL)
        root.put("endedAt", match.endedAt ?: JSONObject.NULL)
        root.put("updatedAt", match.updatedAt)
        root.put("ruleSetId", match.ruleSetId)
        ruleSet?.let { rs ->
            root.put("ruleSet", JSONObject().apply {
                put("id", rs.id)
                put("name", rs.name)
                put("oversPerInnings", rs.oversPerInnings)
                put("ballsPerOver", rs.ballsPerOver)
                put("playersPerSide", rs.playersPerSide)
            })
        }
        root.put("teams", JSONObject().apply {
            sideA?.let { t ->
                put("teamA", JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("shortCode", t.shortCode)
                })
            }
            sideB?.let { t ->
                put("teamB", JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("shortCode", t.shortCode)
                })
            }
        })
        root.put("innings", JSONArray().apply {
            inningsList.sortedBy { it.inningsNo }.forEach { inn ->
                put(JSONObject().apply {
                    put("inningsNo", inn.inningsNo)
                    put("battingTeamId", inn.battingTeamId)
                    put("bowlingTeamId", inn.bowlingTeamId)
                    put("runs", inn.runs)
                    put("wickets", inn.wickets)
                    put("legalBalls", inn.legalBalls)
                    put("targetRuns", inn.targetRuns ?: JSONObject.NULL)
                    put("status", inn.status)
                })
            }
        })
        result?.let { r ->
            root.put("result", JSONObject().apply {
                put("resultType", r.resultType)
                put("winnerTeamId", r.winnerTeamId ?: JSONObject.NULL)
                put("marginType", r.marginType ?: JSONObject.NULL)
                put("marginValue", r.marginValue ?: JSONObject.NULL)
                put("summaryText", r.summaryText)
            })
        }
        val arr = JSONArray()
        events.forEach { ev ->
            arr.put(JSONObject().apply {
                put("id", ev.id)
                put("seq", ev.seq)
                put("type", ev.type)
                put("voidedByEventId", ev.voidedByEventId ?: JSONObject.NULL)
                put("clientTs", ev.clientTs)
                put("payload", JSONObject(ev.payload))
            })
        }
        root.put("events", arr)
        return root
    }

    suspend fun buildScorecardCsv(bundle: MatchLiveBundle): String {
        val sb = StringBuilder()
        val matchDateTs = bundle.match.endedAt
            ?: bundle.match.scheduledAt.takeIf { it > 0L }
            ?: bundle.match.updatedAt
        val matchDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(matchDateTs))
        sb.appendLine("${csvEscape("${bundle.teamA?.name ?: "Team A"} vs ${bundle.teamB?.name ?: "Team B"}")},${csvEscape(bundle.match.venue)},${csvEscape(matchDate)},${csvEscape(bundle.match.status)}")
        bundle.result?.summaryText?.let { sb.appendLine("Result,${csvEscape(it)}") }
        bundle.state.inningsList.forEach { inn ->
            val teamName = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamA.name else bundle.teamB?.name ?: "Team"
            sb.appendLine()
            sb.appendLine("${csvEscape("Innings ${inn.inningsNo} - $teamName")},${csvEscape("${inn.runs}/${inn.wickets} (${inn.oversText(bundle.rules.ballsPerOver)} ov)")}")
            sb.appendLine("Batter,Status,Runs,Balls,4s,6s,SR")
            inn.batters.values.sortedBy { it.batOrder }.forEach { b ->
                val name = bundle.playersById[b.playerId]?.fullName ?: b.playerId
                sb.appendLine("${csvEscape(name)},${csvEscape(b.status.name)},${b.runs},${b.balls},${b.fours},${b.sixes},${"%.1f".format(Locale.US, b.strikeRate)}")
            }
            sb.appendLine("Bowler,Overs,Maidens,Runs,Wickets,Econ")
            inn.bowlers.values.forEach { bw ->
                val name = bundle.playersById[bw.playerId]?.fullName ?: bw.playerId
                sb.appendLine("${csvEscape(name)},${csvEscape(bw.oversText(bundle.rules.ballsPerOver))},${bw.maidens},${bw.runsConceded},${bw.wickets},${"%.2f".format(Locale.US, bw.economy(bundle.rules.ballsPerOver))}")
            }
            if (inn.fallOfWickets.isNotEmpty()) {
                sb.appendLine("Fall of Wickets,Score,Over,Batter")
                inn.fallOfWickets.forEach { fow ->
                    val name = bundle.playersById[fow.playerId]?.fullName ?: fow.playerId
                    sb.appendLine("Wicket ${fow.wicketNo},${fow.score}-${fow.wicketNo},${csvEscape(fow.overText)},${csvEscape(name)}")
                }
            }
        }
        return sb.toString()
    }

    suspend fun buildAllMatchesExportCsv(onlyCompleted: Boolean = false): String {
        val summaries = if (onlyCompleted) {
            observeCompletedMatchSummaries().first()
        } else {
            observeMatchSummaries().first()
        }
        val sb = StringBuilder()
        sb.appendLine("Match ID,Date,Status,Format,Team A,Score A,Team B,Score B,Venue,Result")
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        summaries.forEach { s ->
            val bpo = s.ruleSet?.ballsPerOver ?: 6
            val ts = s.match.endedAt ?: s.match.scheduledAt.takeIf { it > 0L } ?: s.match.updatedAt
            val dateText = dateFormat.format(Date(ts))
            val innA = s.innings.firstOrNull { it.battingTeamId == s.teamA?.id }
            val innB = s.innings.firstOrNull { it.battingTeamId == s.teamB?.id }
            val scoreA = innA?.let { "${it.runs}/${it.wickets} (${OversFormatter.format(it.legalBalls, bpo)} ov)" } ?: "-"
            val scoreB = innB?.let { "${it.runs}/${it.wickets} (${OversFormatter.format(it.legalBalls, bpo)} ov)" } ?: "-"
            sb.appendLine(
                listOf(
                    csvEscape(s.match.id),
                    csvEscape(dateText),
                    csvEscape(s.match.status),
                    csvEscape(s.ruleSet?.name ?: s.match.ruleSetId),
                    csvEscape(s.teamA?.name ?: "Team A"),
                    csvEscape(scoreA),
                    csvEscape(s.teamB?.name ?: "Team B"),
                    csvEscape(scoreB),
                    csvEscape(s.match.venue),
                    csvEscape(s.result?.summaryText ?: "-")
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvEscape(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (!needsQuotes) raw else "\"${raw.replace("\"", "\"\"")}\""
    }

    fun checkDatabaseIntegrity(): String = db.runIntegrityCheck()
}
