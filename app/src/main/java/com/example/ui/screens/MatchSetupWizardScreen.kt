package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.data.repository.BatTrackRepository
import com.example.engine.TossDecision
import com.example.ui.theme.LocalBatTrackColors
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchSetupWizardScreen(
    repository: BatTrackRepository,
    draftId: String?,
    onBack: () -> Unit,
    onMatchStarted: (String) -> Unit
) {
    val teams by repository.observeAllTeams().collectAsStateWithLifecycle(emptyList())
    val ruleSets by repository.observeRuleSets().collectAsStateWithLifecycle(emptyList())
    val tournaments by repository.observeTournaments().collectAsStateWithLifecycle(emptyList())
    val latestDraft by repository.observeLatestDraft().collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()

    val effectiveDraftId = remember(draftId) { draftId ?: "draft_${UUID.randomUUID().toString().take(8)}" }

    var step by remember { mutableIntStateOf(0) } // 0: Teams & Format, 1: Lineups, 2: Openers & Bowler
    var teamAId by remember { mutableStateOf<String?>(null) }
    var teamBId by remember { mutableStateOf<String?>(null) }
    var ruleSetId by remember { mutableStateOf("rule_short") }
    var overs by remember { mutableIntStateOf(10) }
    var venue by remember { mutableStateOf("Metro Turf Pitch") }
    var tournamentId by remember { mutableStateOf<String?>(null) }
    var tossWinnerId by remember { mutableStateOf<String?>(null) }
    var tossDecision by remember { mutableStateOf(TossDecision.BAT) }

    var teamAOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    var teamBOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    var captainAId by remember { mutableStateOf<String?>(null) }
    var keeperAId by remember { mutableStateOf<String?>(null) }
    var captainBId by remember { mutableStateOf<String?>(null) }
    var keeperBId by remember { mutableStateOf<String?>(null) }

    var strikerId by remember { mutableStateOf<String?>(null) }
    var nonStrikerId by remember { mutableStateOf<String?>(null) }
    var openingBowlerId by remember { mutableStateOf<String?>(null) }

    var showQuickTeamDialog by remember { mutableStateOf(false) }
    var quickTeamTargetSide by remember { mutableStateOf("B") }
    var draftLoaded by remember { mutableStateOf(false) }

    // Restore saved draft if resuming
    LaunchedEffect(draftId, latestDraft, teams) {
        if (!draftLoaded && draftId != null && latestDraft != null && latestDraft?.draftId == draftId) {
            val d = latestDraft!!
            step = d.step
            teamAId = d.teamAId
            teamBId = d.teamBId
            ruleSetId = d.ruleSetId
            overs = d.oversOverride
            venue = d.venue
            tournamentId = d.tournamentId
            tossWinnerId = d.tossWinnerTeamId
            tossDecision = runCatching { TossDecision.valueOf(d.tossDecision) }.getOrDefault(TossDecision.BAT)
            teamAOrder = d.teamAPlayerIdsCsv.split(",").filter { it.isNotBlank() }
            teamBOrder = d.teamBPlayerIdsCsv.split(",").filter { it.isNotBlank() }
            captainAId = d.captainAId
            keeperAId = d.keeperAId
            captainBId = d.captainBId
            keeperBId = d.keeperBId
            strikerId = d.strikerId
            nonStrikerId = d.nonStrikerId
            openingBowlerId = d.openingBowlerId
            draftLoaded = true
        } else if (!draftLoaded && teams.size >= 2 && teamAId == null) {
            teamAId = teams[0].id
            teamBId = teams[1].id
            tossWinnerId = teams[0].id
            draftLoaded = true
        }
    }

    val teamAPlayers by remember(teamAId) {
        teamAId?.let { repository.observeTeamPlayers(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())

    val teamBPlayers by remember(teamBId) {
        teamBId?.let { repository.observeTeamPlayers(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())

    LaunchedEffect(teamAPlayers) {
        if (teamAPlayers.isNotEmpty() && teamAOrder.none { id -> teamAPlayers.any { it.id == id } }) {
            teamAOrder = teamAPlayers.map { it.id }
            captainAId = teamAPlayers.firstOrNull()?.id
            keeperAId = teamAPlayers.firstOrNull { it.primaryRole == "WK" }?.id ?: teamAPlayers.getOrNull(1)?.id
        }
    }
    LaunchedEffect(teamBPlayers) {
        if (teamBPlayers.isNotEmpty() && teamBOrder.none { id -> teamBPlayers.any { it.id == id } }) {
            teamBOrder = teamBPlayers.map { it.id }
            captainBId = teamBPlayers.firstOrNull()?.id
            keeperBId = teamBPlayers.firstOrNull { it.primaryRole == "WK" }?.id ?: teamBPlayers.getOrNull(1)?.id
        }
    }

    // Persist wizard draft whenever fields change
    LaunchedEffect(step, teamAId, teamBId, ruleSetId, overs, venue, tossWinnerId, tossDecision, teamAOrder, teamBOrder, strikerId, nonStrikerId, openingBowlerId) {
        if (teamAId != null || teamBId != null) {
            repository.saveSetupDraft(
                SetupDraftEntity(
                    draftId = effectiveDraftId,
                    teamAId = teamAId,
                    teamBId = teamBId,
                    ruleSetId = ruleSetId,
                    oversOverride = overs,
                    venue = venue,
                    tournamentId = tournamentId,
                    tossWinnerTeamId = tossWinnerId,
                    tossDecision = tossDecision.name,
                    teamAPlayerIdsCsv = teamAOrder.joinToString(","),
                    teamBPlayerIdsCsv = teamBOrder.joinToString(","),
                    captainAId = captainAId,
                    keeperAId = keeperAId,
                    captainBId = captainBId,
                    keeperBId = keeperBId,
                    strikerId = strikerId,
                    nonStrikerId = nonStrikerId,
                    openingBowlerId = openingBowlerId,
                    step = step,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    BackHandler(enabled = step > 0) {
        step--
    }

    val teamA = teams.firstOrNull { it.id == teamAId }
    val teamB = teams.firstOrNull { it.id == teamBId }

    val battingFirstSideIsA = remember(tossWinnerId, tossDecision, teamAId, teamBId) {
        (tossWinnerId == teamAId && tossDecision == TossDecision.BAT) ||
            (tossWinnerId == teamBId && tossDecision == TossDecision.FIELD)
    }

    val battingPlayers = if (battingFirstSideIsA) {
        teamAOrder.mapNotNull { id -> teamAPlayers.firstOrNull { it.id == id } }
    } else {
        teamBOrder.mapNotNull { id -> teamBPlayers.firstOrNull { it.id == id } }
    }
    val bowlingPlayers = if (battingFirstSideIsA) {
        teamBOrder.mapNotNull { id -> teamBPlayers.firstOrNull { it.id == id } }
    } else {
        teamAOrder.mapNotNull { id -> teamAPlayers.firstOrNull { it.id == id } }
    }

    LaunchedEffect(step, battingPlayers, bowlingPlayers) {
        if (step == 2) {
            if (strikerId == null || battingPlayers.none { it.id == strikerId }) {
                strikerId = battingPlayers.getOrNull(0)?.id
            }
            if (nonStrikerId == null || battingPlayers.none { it.id == nonStrikerId } || nonStrikerId == strikerId) {
                nonStrikerId = battingPlayers.firstOrNull { it.id != strikerId }?.id
            }
            if (openingBowlerId == null || bowlingPlayers.none { it.id == openingBowlerId }) {
                openingBowlerId = bowlingPlayers.lastOrNull { it.primaryRole == "BOWL" || it.primaryRole == "ALL" }?.id
                    ?: bowlingPlayers.lastOrNull()?.id
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when (step) {
                                0 -> "Match Setup (1/3)"
                                1 -> "Lineup & Order (2/3)"
                                else -> "Openers & Bowler (3/3)"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        LinearProgressIndicator(
                            progress = { (step + 1) / 3f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, end = 16.dp)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (step > 0) step-- else onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (step) {
                0 -> StepTeamsAndFormat(
                    teams = teams,
                    ruleSets = ruleSets,
                    tournaments = tournaments,
                    teamAId = teamAId,
                    teamBId = teamBId,
                    ruleSetId = ruleSetId,
                    overs = overs,
                    venue = venue,
                    tournamentId = tournamentId,
                    tossWinnerId = tossWinnerId,
                    tossDecision = tossDecision,
                    onSelectTeamA = {
                        teamAId = it
                        if (tossWinnerId == null || tossWinnerId == teamBId) tossWinnerId = it
                    },
                    onSelectTeamB = { teamBId = it },
                    onQuickAddTeam = { side ->
                        quickTeamTargetSide = side
                        showQuickTeamDialog = true
                    },
                    onSelectRuleSet = { rs ->
                        ruleSetId = rs.id
                        overs = rs.oversPerInnings
                    },
                    onOversChange = { overs = it.coerceIn(1, 50) },
                    onVenueChange = { venue = it },
                    onSelectTournament = { tournamentId = it },
                    onTossWinner = { tossWinnerId = it },
                    onTossDecision = { tossDecision = it },
                    modifier = Modifier.weight(1f)
                )
                1 -> StepLineupOrder(
                    teamA = teamA,
                    teamB = teamB,
                    teamAPlayers = teamAPlayers,
                    teamBPlayers = teamBPlayers,
                    teamAOrder = teamAOrder,
                    teamBOrder = teamBOrder,
                    captainAId = captainAId,
                    keeperAId = keeperAId,
                    captainBId = captainBId,
                    keeperBId = keeperBId,
                    onUpdateOrderA = { teamAOrder = it },
                    onUpdateOrderB = { teamBOrder = it },
                    onCaptainA = { captainAId = it },
                    onKeeperA = { keeperAId = it },
                    onCaptainB = { captainBId = it },
                    onKeeperB = { keeperBId = it },
                    onQuickAddPlayer = { tid, name ->
                        scope.launch {
                            val p = repository.addPlayerToTeam(tid, name, "ALL", "RIGHT", null)
                            if (tid == teamAId) teamAOrder = teamAOrder + p.id
                            if (tid == teamBId) teamBOrder = teamBOrder + p.id
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                2 -> StepOpenersAndBowler(
                    battingTeamName = if (battingFirstSideIsA) teamA?.name ?: "Team A" else teamB?.name ?: "Team B",
                    bowlingTeamName = if (battingFirstSideIsA) teamB?.name ?: "Team B" else teamA?.name ?: "Team A",
                    battingPlayers = battingPlayers,
                    bowlingPlayers = bowlingPlayers,
                    strikerId = strikerId,
                    nonStrikerId = nonStrikerId,
                    openingBowlerId = openingBowlerId,
                    onSelectStriker = { strikerId = it },
                    onSelectNonStriker = { nonStrikerId = it },
                    onSelectBowler = { openingBowlerId = it },
                    modifier = Modifier.weight(1f)
                )
            }

            // Bottom Stepper Bar
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step-- },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Back")
                        }
                    }
                    val canProceed = when (step) {
                        0 -> teamAId != null && teamBId != null && teamAId != teamBId
                        1 -> teamAOrder.size >= 2 && teamBOrder.size >= 2
                        else -> strikerId != null && nonStrikerId != null && strikerId != nonStrikerId && openingBowlerId != null
                    }
                    Button(
                        onClick = {
                            if (step < 2) {
                                step++
                            } else {
                                val aId = teamAId ?: return@Button
                                val bId = teamBId ?: return@Button
                                val sId = strikerId ?: return@Button
                                val nsId = nonStrikerId ?: return@Button
                                val bwId = openingBowlerId ?: return@Button
                                scope.launch {
                                    val matchId = repository.startNewMatch(
                                        teamAId = aId,
                                        teamBId = bId,
                                        ruleSetId = ruleSetId,
                                        oversOverride = overs,
                                        venue = venue,
                                        tournamentId = tournamentId,
                                        tossWinnerTeamId = tossWinnerId ?: aId,
                                        tossDecision = tossDecision,
                                        teamAOrder = teamAOrder,
                                        teamBOrder = teamBOrder,
                                        captainAId = captainAId,
                                        keeperAId = keeperAId,
                                        captainBId = captainBId,
                                        keeperBId = keeperBId,
                                        strikerId = sId,
                                        nonStrikerId = nsId,
                                        openingBowlerId = bwId,
                                        draftIdToDelete = effectiveDraftId
                                    )
                                    onMatchStarted(matchId)
                                }
                            }
                        },
                        enabled = canProceed,
                        colors = if (step == 2) ButtonDefaults.buttonColors(
                            containerColor = LocalBatTrackColors.current.boundaryAccent,
                            contentColor = Color(0xFF1F1600)
                        ) else ButtonDefaults.buttonColors(),
                        modifier = Modifier
                            .weight(2f)
                            .height(50.dp)
                            .testTag(if (step == 2) "wizard_start_innings_button" else "wizard_next_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (step == 2) "Start Innings" else "Next",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }

    if (showQuickTeamDialog) {
        var guestName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickTeamDialog = false },
            title = { Text("Add Opponent Quickly") },
            text = {
                OutlinedTextField(
                    value = guestName,
                    onValueChange = { guestName = it },
                    label = { Text("Team Name (e.g. City Knights)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = guestName.isNotBlank(),
                    onClick = {
                        scope.launch {
                            val created = repository.createTeam(
                                name = guestName,
                                shortCode = guestName.take(3).uppercase(),
                                colourHex = "#1E56A0",
                                isGuest = true
                            )
                            repository.createGuestSquadIfEmpty(created.id, created.shortCode, 8)
                            if (quickTeamTargetSide == "A") teamAId = created.id else teamBId = created.id
                            showQuickTeamDialog = false
                        }
                    }
                ) { Text("Create & Add Squad") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickTeamDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StepTeamsAndFormat(
    teams: List<TeamEntity>,
    ruleSets: List<RuleSetEntity>,
    tournaments: List<TournamentEntity>,
    teamAId: String?,
    teamBId: String?,
    ruleSetId: String,
    overs: Int,
    venue: String,
    tournamentId: String?,
    tossWinnerId: String?,
    tossDecision: TossDecision,
    onSelectTeamA: (String) -> Unit,
    onSelectTeamB: (String) -> Unit,
    onQuickAddTeam: (String) -> Unit,
    onSelectRuleSet: (RuleSetEntity) -> Unit,
    onOversChange: (Int) -> Unit,
    onVenueChange: (String) -> Unit,
    onSelectTournament: (String?) -> Unit,
    onTossWinner: (String) -> Unit,
    onTossDecision: (TossDecision) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Select Teams", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

        TeamSelectorCard("Home / Team A", teams, teamAId, onSelectTeamA, onQuickAdd = { onQuickAddTeam("A") })
        TeamSelectorCard("Away / Team B", teams, teamBId, onSelectTeamB, onQuickAdd = { onQuickAddTeam("B") })

        if (teamAId != null && teamAId == teamBId) {
            Text("Please select two different teams.", color = ext.wicketDanger, style = MaterialTheme.typography.labelMedium)
        }

        HorizontalDivider()

        Text("Rule Set & Overs", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ruleSets.take(3).forEach { rs ->
                FilterChip(
                    selected = ruleSetId == rs.id,
                    onClick = { onSelectRuleSet(rs) },
                    label = { Text("${rs.name} (${rs.oversPerInnings})") }
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Overs per Innings", style = MaterialTheme.typography.titleSmall)
                    Text("Range 1–50 overs", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = { onOversChange(overs - 1) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease overs")
                    }
                    Text(
                        text = "$overs",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    FilledTonalIconButton(onClick = { onOversChange(overs + 1) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase overs")
                    }
                }
            }
        }

        OutlinedTextField(
            value = venue,
            onValueChange = onVenueChange,
            label = { Text("Venue / Ground") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (tournaments.isNotEmpty()) {
            Text("Tournament (Optional)", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tournamentId == null,
                    onClick = { onSelectTournament(null) },
                    label = { Text("Friendly") }
                )
                tournaments.forEach { trn ->
                    FilterChip(
                        selected = tournamentId == trn.id,
                        onClick = { onSelectTournament(trn.id) },
                        label = { Text(trn.name) }
                    )
                }
            }
        }

        HorizontalDivider()

        Text("Toss", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        val teamA = teams.firstOrNull { it.id == teamAId }
        val teamB = teams.firstOrNull { it.id == teamBId }
        if (teamA != null && teamB != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tossWinnerId == teamA.id,
                    onClick = { onTossWinner(teamA.id) },
                    label = { Text("${teamA.shortCode} won toss") }
                )
                FilterChip(
                    selected = tossWinnerId == teamB.id,
                    onClick = { onTossWinner(teamB.id) },
                    label = { Text("${teamB.shortCode} won toss") }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tossDecision == TossDecision.BAT,
                    onClick = { onTossDecision(TossDecision.BAT) },
                    label = { Text("Elected to Bat") }
                )
                FilterChip(
                    selected = tossDecision == TossDecision.FIELD,
                    onClick = { onTossDecision(TossDecision.FIELD) },
                    label = { Text("Elected to Field") }
                )
            }
        }
    }
}

@Composable
private fun TeamSelectorCard(
    label: String,
    teams: List<TeamEntity>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onQuickAdd: () -> Unit
) {
    val ext = LocalBatTrackColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = onQuickAdd) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Quick Team")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                teams.take(4).forEach { team ->
                    FilterChip(
                        selected = selectedId == team.id,
                        onClick = { onSelect(team.id) },
                        label = { Text(team.shortCode) }
                    )
                }
            }
            teams.firstOrNull { it.id == selectedId }?.let {
                Text(it.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun StepLineupOrder(
    teamA: TeamEntity?,
    teamB: TeamEntity?,
    teamAPlayers: List<PlayerEntity>,
    teamBPlayers: List<PlayerEntity>,
    teamAOrder: List<String>,
    teamBOrder: List<String>,
    captainAId: String?,
    keeperAId: String?,
    captainBId: String?,
    keeperBId: String?,
    onUpdateOrderA: (List<String>) -> Unit,
    onUpdateOrderB: (List<String>) -> Unit,
    onCaptainA: (String) -> Unit,
    onKeeperA: (String) -> Unit,
    onCaptainB: (String) -> Unit,
    onKeeperB: (String) -> Unit,
    onQuickAddPlayer: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSide by remember { mutableIntStateOf(0) }
    var newPlayerName by remember { mutableStateOf("") }

    val currentTeam = if (activeSide == 0) teamA else teamB
    val currentPlayers = if (activeSide == 0) teamAPlayers else teamBPlayers
    val currentOrder = if (activeSide == 0) teamAOrder else teamBOrder
    val captainId = if (activeSide == 0) captainAId else captainBId
    val keeperId = if (activeSide == 0) keeperAId else keeperBId

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeSide) {
            Tab(
                selected = activeSide == 0,
                onClick = { activeSide = 0 },
                text = { Text("${teamA?.shortCode ?: "Team A"} (${teamAOrder.size})") }
            )
            Tab(
                selected = activeSide == 1,
                onClick = { activeSide = 1 },
                text = { Text("${teamB?.shortCode ?: "Team B"} (${teamBOrder.size})") }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newPlayerName,
                onValueChange = { newPlayerName = it },
                placeholder = { Text("Add player to ${currentTeam?.shortCode ?: "team"}") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                enabled = newPlayerName.isNotBlank() && currentTeam != null,
                onClick = {
                    onQuickAddPlayer(currentTeam!!.id, newPlayerName)
                    newPlayerName = ""
                }
            ) {
                Text("Add")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(currentOrder, key = { _, id -> id }) { idx, pid ->
                val player = currentPlayers.firstOrNull { it.id == pid } ?: return@itemsIndexed
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = LocalBatTrackColors.current.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.width(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(player.fullName, style = MaterialTheme.typography.titleSmall)
                            Text(player.primaryRole, style = MaterialTheme.typography.labelSmall, color = LocalBatTrackColors.current.mutedText)
                        }
                        FilterChip(
                            selected = captainId == pid,
                            onClick = { if (activeSide == 0) onCaptainA(pid) else onCaptainB(pid) },
                            label = { Text("C") },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        FilterChip(
                            selected = keeperId == pid,
                            onClick = { if (activeSide == 0) onKeeperA(pid) else onKeeperB(pid) },
                            label = { Text("WK") }
                        )
                        IconButton(
                            enabled = idx > 0,
                            onClick = {
                                val mutable = currentOrder.toMutableList()
                                val tmp = mutable[idx - 1]
                                mutable[idx - 1] = mutable[idx]
                                mutable[idx] = tmp
                                if (activeSide == 0) onUpdateOrderA(mutable) else onUpdateOrderB(mutable)
                            }
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up")
                        }
                        IconButton(
                            enabled = idx < currentOrder.lastIndex,
                            onClick = {
                                val mutable = currentOrder.toMutableList()
                                val tmp = mutable[idx + 1]
                                mutable[idx + 1] = mutable[idx]
                                mutable[idx] = tmp
                                if (activeSide == 0) onUpdateOrderA(mutable) else onUpdateOrderB(mutable)
                            }
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepOpenersAndBowler(
    battingTeamName: String,
    bowlingTeamName: String,
    battingPlayers: List<PlayerEntity>,
    bowlingPlayers: List<PlayerEntity>,
    strikerId: String?,
    nonStrikerId: String?,
    openingBowlerId: String?,
    onSelectStriker: (String) -> Unit,
    onSelectNonStriker: (String) -> Unit,
    onSelectBowler: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Batting First: $battingTeamName", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        PlayerPickerSection("Striker", battingPlayers, strikerId, disabledId = nonStrikerId, onSelect = onSelectStriker)
        PlayerPickerSection("Non-Striker", battingPlayers, nonStrikerId, disabledId = strikerId, onSelect = onSelectNonStriker)

        HorizontalDivider()

        Text("Bowling First: $bowlingTeamName", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        PlayerPickerSection("Opening Bowler", bowlingPlayers, openingBowlerId, disabledId = null, onSelect = onSelectBowler)
    }
}

@Composable
private fun PlayerPickerSection(
    title: String,
    players: List<PlayerEntity>,
    selectedId: String?,
    disabledId: String?,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        players.forEach { p ->
            val selected = p.id == selectedId
            val enabled = p.id != disabledId
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else LocalBatTrackColors.current.cardSurface,
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { onSelect(p.id) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = p.fullName,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else LocalBatTrackColors.current.mutedText.copy(alpha = 0.5f)
                    )
                    Text(p.primaryRole, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
