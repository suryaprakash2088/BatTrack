package com.example.data.local

import com.example.engine.*
import kotlinx.coroutines.flow.first
import java.util.UUID

class SampleDataSeeder(
    private val dao: BatTrackDao,
    private val engine: ScoringEngine
) {
    suspend fun seedIfEmpty() {
        val existingRules = dao.observeRuleSets().first()
        if (existingRules.isNotEmpty()) return

        val now = System.currentTimeMillis()

        // 1. Seed Preset RuleSets
        dao.upsertRuleSets(
            listOf(
                PresetRuleSets.Standard.toEntity(isSystemPreset = true, updatedAt = now),
                PresetRuleSets.Short.toEntity(isSystemPreset = true, updatedAt = now),
                PresetRuleSets.Street.toEntity(isSystemPreset = true, updatedAt = now)
            )
        )

        // 2. Seed Teams
        val teams = listOf(
            TeamEntity("team_ns", "Northside Strikers", "NSTR", "#0B6E4F", "local_user", false, "NS2026", now, now),
            TeamEntity("team_mr", "Metro Rovers", "MROV", "#1E56A0", "local_user", false, "MR2026", now, now),
            TeamEntity("team_hu", "Harbor United", "HUTD", "#C85A17", "local_user", false, "HU2026", now, now),
            TeamEntity("team_aa", "Apex Athletic", "APEX", "#6A359C", "local_user", false, "AA2026", now, now)
        )
        dao.upsertTeams(teams)

        // 3. Seed Players (11 per top 2 teams + 8 each for other 2)
        val nsNames = listOf(
            "Kabir Sharma" to "BAT",
            "Rohan Verma" to "ALL",
            "Aarav Patel" to "BAT",
            "Vikram Singh" to "WK",
            "Dev Mehta" to "BAT",
            "Nikhil Rao" to "ALL",
            "Siddharth Nair" to "BOWL",
            "Karan Joshi" to "BOWL",
            "Ishaan Gupta" to "BOWL",
            "Pranav Iyer" to "ALL",
            "Tarun Das" to "BOWL"
        )
        val mrNames = listOf(
            "Arjun Malhotra" to "BAT",
            "Zaid Khan" to "ALL",
            "Neeraj Kapoor" to "WK",
            "Yash Chauhan" to "BAT",
            "Harshvardhan Roy" to "ALL",
            "Manish Tiwari" to "BAT",
            "Farhan Ali" to "BOWL",
            "Deepak Yadav" to "BOWL",
            "Gaurav Sen" to "BOWL",
            "Rishabh Jain" to "ALL",
            "Sameer Kulkarni" to "BOWL"
        )
        val huNames = listOf(
            "Vivek Menon" to "BAT", "Ankit Bose" to "ALL", "Suresh Raina" to "BAT",
            "Kunal Shah" to "WK", "Pankaj Mishra" to "BOWL", "Raghav Pillai" to "BOWL",
            "Tushar Negi" to "ALL", "Omkar Kulkarni" to "BOWL"
        )
        val aaNames = listOf(
            "Lakshay Arora" to "BAT", "Mayank Soni" to "WK", "Sanket Deshmukh" to "ALL",
            "Nitin Rawat" to "BAT", "Varun Bhatt" to "BOWL", "Aditya Saxena" to "BOWL",
            "Chetan Pandey" to "ALL", "Mohit Bansal" to "BOWL"
        )

        val players = mutableListOf<PlayerEntity>()
        val links = mutableListOf<TeamPlayerEntity>()

        fun addSquad(teamId: String, prefix: String, squad: List<Pair<String, String>>) {
            squad.forEachIndexed { idx, (name, role) ->
                val pid = "${prefix}_p${idx + 1}"
                players.add(
                    PlayerEntity(
                        id = pid,
                        claimedByUserId = if (pid == "ns_p1") "local_user" else null,
                        fullName = name,
                        battingHand = if (idx % 3 == 1) "LEFT" else "RIGHT",
                        bowlingStyle = if (role == "BOWL" || role == "ALL") (if (idx % 2 == 0) "RF" else "OB") else null,
                        primaryRole = role,
                        jerseyNo = 7 + idx * 3,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                links.add(
                    TeamPlayerEntity(
                        teamId = teamId,
                        playerId = pid,
                        role = if (idx == 1) "ADMIN" else "PLAYER",
                        defaultBatOrder = idx + 1,
                        joinedAt = now
                    )
                )
            }
        }
        addSquad("team_ns", "ns", nsNames)
        addSquad("team_mr", "mr", mrNames)
        addSquad("team_hu", "hu", huNames)
        addSquad("team_aa", "aa", aaNames)

        dao.upsertPlayers(players)
        dao.upsertTeamPlayers(links)

        // 4. Seed Tournament
        dao.upsertTournament(
            TournamentEntity(
                id = "trn_metro_2026",
                name = "Metro Premier Cup 2026",
                format = "LEAGUE",
                season = "2026",
                pointsWin = 2,
                pointsTie = 1,
                pointsNr = 1,
                organiserUserId = "local_user",
                createdAt = now - 86_400_000L * 5
            )
        )
        dao.upsertTournamentTeams(
            teams.map { TournamentTeamEntity("trn_metro_2026", it.id, "Group A") }
        )

        // 5. Seed Completed Match (Short 10 overs: Northside Strikers vs Harbor United)
        seedCompletedMatch(now - 86_400_000L, nsNames.indices.map { "ns_p${it + 1}" }, huNames.indices.map { "hu_p${it + 1}" })

        // 6. Seed Live Match (Short 10 overs: Northside Strikers vs Metro Rovers, 2nd innings chase in progress!)
        seedLiveMatch(now - 1_800_000L, nsNames.indices.map { "ns_p${it + 1}" }, mrNames.indices.map { "mr_p${it + 1}" })

        // 7. Seed Upcoming Match
        dao.upsertMatch(
            MatchEntity(
                id = "match_upcoming_1",
                tournamentId = "trn_metro_2026",
                ruleSetId = PresetRuleSets.Standard.id,
                ruleSetVersion = 1,
                status = "SCHEDULED",
                scheduledAt = now + 86_400_000L,
                venue = "Central Turf Ground 2",
                visibility = "PUBLIC",
                updatedAt = now
            )
        )
        dao.upsertMatchTeams(
            listOf(
                MatchTeamEntity("mt_up_a", "match_upcoming_1", "team_mr", "A", "mr_p1", "mr_p3"),
                MatchTeamEntity("mt_up_b", "match_upcoming_1", "team_aa", "B", "aa_p1", "aa_p2")
            )
        )
    }

    private suspend fun seedCompletedMatch(baseTs: Long, nsIds: List<String>, huIds: List<String>) {
        val matchId = "match_completed_1"
        val rules = PresetRuleSets.Short
        dao.upsertMatch(
            MatchEntity(
                id = matchId,
                tournamentId = "trn_metro_2026",
                ruleSetId = rules.id,
                ruleSetVersion = rules.version,
                status = "LIVE",
                scheduledAt = baseTs,
                startedAt = baseTs,
                venue = "Riverside Pitch A",
                tossWinnerTeamId = "team_ns",
                tossDecision = "BAT",
                currentInningsNo = 1,
                visibility = "PUBLIC",
                updatedAt = baseTs
            )
        )
        dao.upsertMatchTeams(
            listOf(
                MatchTeamEntity("mt_c1_a", matchId, "team_ns", "A", "ns_p2", "ns_p4"),
                MatchTeamEntity("mt_c1_b", matchId, "team_hu", "B", "hu_p1", "hu_p4")
            )
        )
        val mp = nsIds.mapIndexed { i, pid -> MatchPlayerEntity("mp_c1_a_$i", "mt_c1_a", pid, i + 1) } +
            huIds.mapIndexed { i, pid -> MatchPlayerEntity("mp_c1_b_$i", "mt_c1_b", pid, i + 1) }
        dao.upsertMatchPlayers(mp)

        val events = mutableListOf<ScoringEvent>()
        var seq = 1L
        fun nextId() = UUID.randomUUID().toString()

        events += MatchStarted(nextId(), seq++, "team_ns", "team_hu", "team_ns", TossDecision.BAT, clientTs = baseTs)
        events += InningsStarted(nextId(), seq++, 1, "team_ns", "team_hu", "ns_p1", "ns_p2", "hu_p5", clientTs = baseTs + 1000)

        // Over 1 by hu_p5 (Kabir scores briskly)
        val over1 = listOf(4 to true, 1 to false, 6 to true, 0 to false, 2 to false, 4 to true)
        over1.forEachIndexed { idx, (r, bnd) ->
            events += Delivery(nextId(), seq++, batRuns = r, isBoundary = bnd, shotZone = (idx % 8) + 1, clientTs = baseTs + 5000 + seq * 1000)
        }
        events += BowlerSelected(nextId(), seq++, "hu_p6", clientTs = baseTs + seq * 1000)
        // Over 2 by hu_p6 with a wicket
        events += Delivery(nextId(), seq++, batRuns = 1, shotZone = 2, clientTs = baseTs + seq * 1000)
        events += Delivery(
            nextId(), seq++, batRuns = 0,
            wicket = WicketInput(DismissalType.CAUGHT, fielderId = "hu_p2", nextBatterId = "ns_p3", nextBatterAtStrikerEnd = true),
            clientTs = baseTs + seq * 1000
        )
        events += Delivery(nextId(), seq++, batRuns = 4, isBoundary = true, shotZone = 4, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, extra = ExtraType.WIDE, extraRuns = 1, runsRun = 0, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 2, shotZone = 5, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 6, isBoundary = true, shotZone = 7, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 1, shotZone = 1, clientTs = baseTs + seq * 1000)
        events += InningsEnded(nextId(), seq++, EndReason.DECLARED, clientTs = baseTs + seq * 1000)

        // Innings 2: Harbor United chases 32
        events += InningsStarted(nextId(), seq++, 2, "team_hu", "team_ns", "hu_p1", "hu_p2", "ns_p7", targetRuns = 32, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 4, isBoundary = true, shotZone = 3, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, wicket = WicketInput(DismissalType.BOWLED, nextBatterId = "hu_p3"), clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 2, shotZone = 6, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 6, isBoundary = true, shotZone = 8, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 1, shotZone = 2, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, wicket = WicketInput(DismissalType.LBW, nextBatterId = "hu_p4"), clientTs = baseTs + seq * 1000)
        events += BowlerSelected(nextId(), seq++, "ns_p8", clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 4, isBoundary = true, shotZone = 1, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 2, shotZone = 4, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 1, shotZone = 3, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 4, isBoundary = true, shotZone = 5, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 2, shotZone = 6, clientTs = baseTs + seq * 1000)
        events += InningsEnded(nextId(), seq++, EndReason.OVERS_DONE, clientTs = baseTs + seq * 1000)
        events += MatchEnded(
            nextId(), seq++,
            resultType = ResultType.WIN,
            winnerTeamId = "team_ns",
            marginType = MarginType.RUNS,
            marginValue = 5,
            playerOfMatchId = "ns_p1",
            clientTs = baseTs + seq * 1000
        )

        persistSeededEvents(matchId, rules, events, baseTs + 600_000L, syncState = "ACKED")
    }

    private suspend fun seedLiveMatch(baseTs: Long, nsIds: List<String>, mrIds: List<String>) {
        val matchId = "match_live_1"
        val rules = PresetRuleSets.Short
        dao.upsertMatch(
            MatchEntity(
                id = matchId,
                tournamentId = "trn_metro_2026",
                ruleSetId = rules.id,
                ruleSetVersion = rules.version,
                status = "LIVE",
                scheduledAt = baseTs,
                startedAt = baseTs,
                venue = "Metro Stadium Pitch 1",
                tossWinnerTeamId = "team_ns",
                tossDecision = "BAT",
                currentInningsNo = 1,
                visibility = "PUBLIC",
                updatedAt = baseTs
            )
        )
        dao.upsertMatchTeams(
            listOf(
                MatchTeamEntity("mt_l1_a", matchId, "team_ns", "A", "ns_p2", "ns_p4"),
                MatchTeamEntity("mt_l1_b", matchId, "team_mr", "B", "mr_p1", "mr_p3")
            )
        )
        val mp = nsIds.mapIndexed { i, pid -> MatchPlayerEntity("mp_l1_a_$i", "mt_l1_a", pid, i + 1) } +
            mrIds.mapIndexed { i, pid -> MatchPlayerEntity("mp_l1_b_$i", "mt_l1_b", pid, i + 1) }
        dao.upsertMatchPlayers(mp)

        val events = mutableListOf<ScoringEvent>()
        var seq = 1L
        fun nextId() = UUID.randomUUID().toString()

        events += MatchStarted(nextId(), seq++, "team_ns", "team_mr", "team_ns", TossDecision.BAT, clientTs = baseTs)
        events += InningsStarted(nextId(), seq++, 1, "team_ns", "team_mr", "ns_p1", "ns_p2", "mr_p7", clientTs = baseTs + 1000)

        // Quick 3-over 1st innings for live match demo -> 42/2
        listOf(4 to true, 2 to false, 6 to true, 1 to false, 0 to false, 4 to true).forEachIndexed { idx, (r, b) ->
            events += Delivery(nextId(), seq++, batRuns = r, isBoundary = b, shotZone = (idx % 8) + 1, clientTs = baseTs + seq * 1000)
        }
        events += BowlerSelected(nextId(), seq++, "mr_p8", clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 6, isBoundary = true, shotZone = 2, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, wicket = WicketInput(DismissalType.CAUGHT, fielderId = "mr_p4", nextBatterId = "ns_p3"), clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 4, isBoundary = true, shotZone = 6, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 1, shotZone = 1, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, extra = ExtraType.NOBALL, extraRuns = 1, batRuns_Unused_Ignore = Unit)
        events += Delivery(nextId(), seq++, batRuns = 4, isBoundary = true, shotZone = 4, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 1, shotZone = 3, clientTs = baseTs + seq * 1000)
        events += InningsEnded(nextId(), seq++, EndReason.OVERS_DONE, clientTs = baseTs + seq * 1000)

        // 2nd innings chase in progress (target 38): currently 18/1 in 1.3 overs!
        events += InningsStarted(nextId(), seq++, 2, "team_mr", "team_ns", "mr_p1", "mr_p2", "ns_p7", targetRuns = 38, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 4, isBoundary = true, shotZone = 3, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 1, shotZone = 5, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, wicket = WicketInput(DismissalType.BOWLED, nextBatterId = "mr_p3"), clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 6, isBoundary = true, shotZone = 7, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 2, shotZone = 1, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 1, shotZone = 2, clientTs = baseTs + seq * 1000)
        events += BowlerSelected(nextId(), seq++, "ns_p8", clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, extra = ExtraType.WIDE, extraRuns = 1, runsRun = 0, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 4, isBoundary = true, shotZone = 8, clientTs = baseTs + seq * 1000)
        events += Delivery(nextId(), seq++, batRuns = 0, shotZone = 4, clientTs = baseTs + seq * 1000)

        persistSeededEvents(matchId, rules, events, baseTs + 300_000L, syncState = "PENDING")
    }

    // Small helper to avoid typo above
    @Suppress("UNUSED_PARAMETER")
    private fun Delivery(
        id: String,
        seq: Long,
        batRuns: Int,
        extra: ExtraType? = null,
        extraRuns: Int = 0,
        batRuns_Unused_Ignore: Unit
    ) = Delivery(id = id, seq = seq, batRuns = batRuns, extra = extra, extraRuns = extraRuns, isBoundary = false)

    private suspend fun persistSeededEvents(
        matchId: String,
        rules: RuleSet,
        events: List<ScoringEvent>,
        now: Long,
        syncState: String
    ) {
        val entities = events.map { ev ->
            ScoringEventEntity(
                id = ev.id,
                matchId = matchId,
                seq = ev.seq,
                type = EventSerializer.eventTypeName(ev),
                payload = EventSerializer.toJson(ev),
                deviceId = "local_device",
                leaseEpoch = 1,
                clientTs = ev.clientTs,
                syncState = syncState
            )
        }
        dao.insertScoringEvents(entities)
        val res = engine.replay(matchId, rules, events)
        if (res is EngineResult.Ok) {
            val state = res.state
            dao.commitEventAndProjections(
                matchId = matchId,
                newEvent = entities.last(),
                voidTargetId = null,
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
                eventMatch = state.toEventMatch(matchId, "", now),
                eventInnings = state.inningsList.map { it.toEventInnings(matchId) },
                overs = state.buildOverEntities(matchId),
                ballEvents = state.buildBallEventEntities(matchId, now),
                now = now
            )
        }
    }
}

fun InningsState.toEntity(matchId: String) = InningsEntity(
    id = "${matchId}_inn_${inningsNo}",
    matchId = matchId,
    inningsNo = inningsNo,
    battingTeamId = battingTeamId,
    bowlingTeamId = bowlingTeamId,
    runs = runs,
    wickets = wickets,
    legalBalls = legalBalls,
    extrasWide = extrasWide,
    extrasNoball = extrasNoball,
    extrasBye = extrasBye,
    extrasLegbye = extrasLegbye,
    extrasPenalty = extrasPenalty,
    targetRuns = targetRuns,
    status = status.name,
    endReason = endReason?.name
)

fun DeliveryRecord.toEntity(matchId: String, inningsId: String) = DeliveryEntity(
    id = id,
    matchId = matchId,
    inningsId = inningsId,
    overNo = overNo,
    ballInOver = ballInOver,
    deliverySeq = deliverySeq,
    bowlerId = bowlerId,
    strikerId = strikerId,
    nonStrikerId = nonStrikerId,
    batRuns = batRuns,
    extraType = extraType?.name,
    extraRuns = extraRuns,
    isLegal = isLegal,
    isBoundaryFour = isBoundaryFour,
    isBoundarySix = isBoundarySix,
    isFreeHit = isFreeHit,
    wicketType = wicketType?.name,
    outPlayerId = outPlayerId,
    fielderId = fielderId,
    shotZone = shotZone,
    comment = comment,
    scoreAfterRuns = scoreAfterRuns,
    scoreAfterWickets = scoreAfterWickets,
    label = label
)

fun BatterState.toEntity(matchId: String, inningsId: String) = BattingEntryEntity(
    inningsId = inningsId,
    matchId = matchId,
    playerId = playerId,
    batOrder = batOrder,
    runs = runs,
    ballsFaced = balls,
    fours = fours,
    sixes = sixes,
    dots = dots,
    status = status.name,
    dismissalType = dismissalType?.name,
    dismissedByPlayerId = dismissedByBowlerId,
    fielderId = fielderId,
    dismissedDeliveryId = dismissedDeliveryId,
    strikeRate = strikeRate
)

fun BowlerState.toEntity(matchId: String, inningsId: String) = BowlingEntryEntity(
    inningsId = inningsId,
    matchId = matchId,
    playerId = playerId,
    legalBalls = legalBalls,
    maidens = maidens,
    runsConceded = runsConceded,
    wickets = wickets,
    wides = wides,
    noballs = noballs,
    dots = dots,
    foursConceded = foursConceded,
    sixesConceded = sixesConceded
)

fun PartnershipRecord.toEntity(matchId: String, inningsId: String) = PartnershipEntity(
    id = "${inningsId}_p_${wicketNo}",
    inningsId = inningsId,
    matchId = matchId,
    wicketNo = wicketNo,
    batter1Id = batter1Id,
    batter2Id = batter2Id,
    runs = runs,
    balls = balls,
    b1Runs = batter1Runs,
    b2Runs = batter2Runs,
    extras = extras
)

fun FallOfWicket.toEntity(matchId: String, inningsId: String) = FallOfWicketEntity(
    inningsId = inningsId,
    matchId = matchId,
    wicketNo = wicketNo,
    score = score,
    overText = overText,
    playerId = playerId
)

fun MatchResultDraft.toEntity(matchId: String, now: Long) = MatchResultEntity(
    matchId = matchId,
    resultType = resultType.name,
    winnerTeamId = winnerTeamId,
    marginType = marginType?.name,
    marginValue = marginValue,
    playerOfMatchId = playerOfMatchId,
    summaryText = summaryText,
    confirmedAt = now
)

fun MatchState.toEventMatch(matchId: String, venue: String, now: Long) = Match(
    matchId = matchId,
    teamAId = sideATeamId,
    teamBId = sideBTeamId,
    ruleSetId = rules.id,
    oversPerInnings = rules.oversPerInnings,
    ballsPerOver = rules.ballsPerOver,
    status = status.name,
    currentInningsNo = currentInningsNo,
    venue = venue,
    createdAt = now,
    updatedAt = now
)

fun InningsState.toEventInnings(matchId: String) = Innings(
    inningsId = "${matchId}_inn_${inningsNo}",
    matchId = matchId,
    inningsNo = inningsNo,
    battingTeamId = battingTeamId,
    bowlingTeamId = bowlingTeamId,
    totalRuns = runs,
    wicketsLost = wickets,
    legalBalls = legalBalls,
    extrasTotal = totalExtras,
    targetRuns = targetRuns,
    status = status.name
)

fun MatchState.buildOverEntities(matchId: String): List<Over> {
    val result = mutableListOf<Over>()
    inningsList.forEach { inn ->
        val inningsId = "${matchId}_inn_${inn.inningsNo}"
        inn.deliveries.groupBy { it.overNo }.forEach { (overNo, list) ->
            val legalCount = list.count { it.isLegal }
            val bowlerRuns = list.sumOf { d ->
                when (d.extraType) {
                    ExtraType.WIDE -> d.extraRuns
                    ExtraType.NOBALL -> rules.noballPenalty + d.batRuns
                    ExtraType.BYE, ExtraType.LEGBYE, ExtraType.PENALTY -> 0
                    null -> d.batRuns
                }
            }
            val illegalCount = list.count { it.extraType == ExtraType.WIDE || it.extraType == ExtraType.NOBALL }
            val completed = legalCount >= rules.ballsPerOver
            result += Over(
                overId = "${inningsId}_ov_${overNo}",
                matchId = matchId,
                inningsId = inningsId,
                overNumber = overNo + 1,
                bowlerId = list.first().bowlerId,
                runsScored = list.sumOf { it.batRuns + it.extraRuns },
                wicketsTaken = list.count { it.wicketType != null },
                legalBallsCount = legalCount,
                isMaiden = completed && bowlerRuns == 0 && illegalCount == 0,
                isCompleted = completed
            )
        }
    }
    return result
}

fun MatchState.buildBallEventEntities(matchId: String, now: Long): List<BallEvent> {
    return inningsList.flatMap { inn ->
        val inningsId = "${matchId}_inn_${inn.inningsNo}"
        inn.deliveries.map { d ->
            BallEvent(
                eventId = d.id,
                matchId = matchId,
                inningsId = inningsId,
                overId = "${inningsId}_ov_${d.overNo}",
                overNumber = d.overNo + 1,
                ballInOver = d.ballInOver,
                sequenceNumber = d.seq,
                eventType = if (d.wicketType != null) "WICKET" else if (d.extraType != null) "EXTRA" else "DELIVERY",
                strikerId = d.strikerId,
                nonStrikerId = d.nonStrikerId,
                bowlerId = d.bowlerId,
                runsOffBat = d.batRuns,
                extraType = d.extraType?.name,
                extraRuns = d.extraRuns,
                isLegalBall = d.isLegal,
                isBoundary = d.isBoundaryFour || d.isBoundarySix,
                isWicket = d.wicketType != null,
                dismissalType = d.wicketType?.name,
                dismissedPlayerId = d.outPlayerId,
                fielderId = d.fielderId,
                isVoided = false,
                timestamp = now
            )
        }
    }
}

