package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.export.ExportFormat
import com.example.data.export.MatchFileExporter
import com.example.data.local.FollowEntity
import com.example.data.repository.BatTrackRepository
import com.example.data.repository.MatchLiveBundle
import com.example.engine.*
import com.example.ui.components.*
import com.example.ui.theme.LocalBatTrackColors
import com.example.ui.theme.TabularStatStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailAndLiveScreen(
    matchId: String,
    initialLiveMode: Boolean,
    repository: BatTrackRepository,
    isGuest: Boolean,
    onBack: () -> Unit,
    onOpenScoring: (String) -> Unit,
    onOpenPlayer: (String) -> Unit
) {
    val bundle by repository.observeMatchBundle(matchId).collectAsStateWithLifecycle(null)
    val follows by repository.observeFollows().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val isFollowed = follows.any { it.targetType == "MATCH" && it.targetId == matchId }
    val tabs = listOf("Summary", "Scorecard", "Commentary", "Partnerships", "Charts")

    val b = bundle
    if (b == null) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text("Match") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }) { p ->
            Box(modifier = Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    var selectedTab by remember(matchId) {
        mutableIntStateOf(if (initialLiveMode || b.state.status == MatchStatus.COMPLETED) 0 else 1)
    }
    var showExportDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val isLive = b.state.status == MatchStatus.LIVE || b.state.status == MatchStatus.INNINGS_BREAK
    val ext = LocalBatTrackColors.current

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "${b.teamA?.shortCode ?: "A"} vs ${b.teamB?.shortCode ?: "B"}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = b.match.venue.ifBlank { b.rules.name },
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { scope.launch { repository.toggleFollowMatch(matchId, isFollowed) } },
                        modifier = Modifier.testTag("follow_match_button")
                    ) {
                        Icon(
                            imageVector = if (isFollowed) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                            contentDescription = if (isFollowed) "Unfollow match" else "Follow match",
                            tint = if (isFollowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.testTag("share_scorecard_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Export and share match")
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
            // Live / Result Header
            val currentInn = b.state.currentInnings ?: b.state.inningsList.lastOrNull()
            if (currentInn != null) {
                val batTeam = if (currentInn.battingTeamId == b.teamA?.id) b.teamA else b.teamB
                ScoreHeader(
                    teamCode = batTeam?.shortCode ?: "BAT",
                    teamName = batTeam?.name ?: "Batting",
                    runs = currentInn.runs,
                    wickets = currentInn.wickets,
                    oversText = currentInn.oversText(b.rules.ballsPerOver),
                    crr = currentInn.currentRunRate(b.rules.ballsPerOver),
                    targetRuns = currentInn.targetRuns,
                    ballsRemaining = currentInn.ballsRemaining(b.rules),
                    rrr = currentInn.requiredRunRate(b.rules),
                    freeHitPending = currentInn.freeHitPending,
                    inningsNo = currentInn.inningsNo
                )
            }

            if (isLive && !isGuest) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PulsingLiveBadge()
                            Spacer(Modifier.width(8.dp))
                            Text("Match is live", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(onClick = { onOpenScoring(matchId) }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                            Text("Open Scorer")
                        }
                    }
                }
            }

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("match_tab_${title.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                0 -> SummaryTab(bundle = b, onOpenPlayer = onOpenPlayer)
                1 -> ScorecardTab(bundle = b, onOpenPlayer = onOpenPlayer)
                2 -> CommentaryTab(bundle = b)
                3 -> PartnershipsTab(bundle = b)
                else -> ChartsTab(bundle = b)
            }
        }
    }

    if (showExportDialog) {
        val teamTitle = "${b.teamA?.shortCode ?: "TeamA"}_vs_${b.teamB?.shortCode ?: "TeamB"}_${b.match.id}"
        val subjectTitle = "${b.teamA?.name ?: "Team A"} vs ${b.teamB?.name ?: "Team B"}"
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(stringResource(R.string.export_match_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.export_match_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.mutedText
                    )
                    Button(
                        onClick = {
                            showExportDialog = false
                            scope.launch {
                                val csv = repository.buildScorecardCsv(b)
                                val exported = MatchFileExporter.exportAndShare(
                                    context = context,
                                    baseFileName = "scorecard_$teamTitle",
                                    format = ExportFormat.CSV,
                                    content = csv,
                                    subject = "BatTrack Scorecard CSV: $subjectTitle",
                                    chooserTitle = "Share Scorecard CSV File"
                                )
                                snackbarHostState.showSnackbar("Ready to share ${exported.fileName}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_match_csv_button")
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.export_csv_action))
                    }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            scope.launch {
                                val json = repository.buildMatchExportJson(matchId)
                                val exported = MatchFileExporter.exportAndShare(
                                    context = context,
                                    baseFileName = "match_backup_$teamTitle",
                                    format = ExportFormat.JSON,
                                    content = json,
                                    subject = "BatTrack Match Backup JSON: $subjectTitle",
                                    chooserTitle = "Share Match JSON File"
                                )
                                snackbarHostState.showSnackbar("Ready to share ${exported.fileName}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_match_json_button")
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.export_json_action))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Close") }
            },
            modifier = Modifier.testTag("export_match_dialog")
        )
    }
}

@Composable
private fun SummaryTab(bundle: MatchLiveBundle, onOpenPlayer: (String) -> Unit) {
    val ext = LocalBatTrackColors.current
    val bpo = bundle.rules.ballsPerOver
    LazyColumn(
        modifier = Modifier.testTag("summary_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        bundle.state.resultDraft?.let { res ->
            item {
                val winner = listOfNotNull(bundle.teamA, bundle.teamB).firstOrNull { it.id == res.winnerTeamId }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = ext.boundaryAccent)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (winner != null) "${winner.name} • ${res.summaryText}" else res.summaryText,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            res.playerOfMatchId?.let { potmId ->
                                Text(
                                    text = "Player of the Match: ${bundle.playersById[potmId]?.fullName ?: potmId}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        items(bundle.state.inningsList, key = { it.inningsNo }) { inn ->
            val team = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamA else bundle.teamB
            val topBatters = inn.batters.values.sortedByDescending { it.runs }.take(2)
            val topBowlers = inn.bowlers.values.sortedByDescending { it.wickets }.take(2)
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${team?.name ?: "Innings ${inn.inningsNo}"} (Inn ${inn.inningsNo})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${inn.runs}/${inn.wickets} (${inn.oversText(bpo)})",
                            style = TabularStatStyle.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    HorizontalDivider()
                    topBatters.forEach { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenPlayer(b.playerId) },
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(bundle.playersById[b.playerId]?.fullName ?: b.playerId, style = MaterialTheme.typography.bodyMedium)
                            Text("${b.runs} (${b.balls})", style = TabularStatStyle)
                        }
                    }
                    topBowlers.forEach { bw ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenPlayer(bw.playerId) },
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(bundle.playersById[bw.playerId]?.fullName ?: bw.playerId, style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                            Text("${bw.wickets}/${bw.runsConceded} (${bw.oversText(bpo)})", style = TabularStatStyle.copy(fontSize = 12.sp), color = ext.mutedText)
                        }
                    }
                }
            }
        }

        val inningsWithWickets = bundle.state.inningsList.filter { it.fallOfWickets.isNotEmpty() }
        items(inningsWithWickets, key = { "fow_summary_${it.inningsNo}" }) { inn ->
            val team = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamA else bundle.teamB
            WicketSummary(
                fallOfWickets = inn.fallOfWickets,
                playersById = bundle.playersById,
                battersById = inn.batters,
                teamName = team?.name ?: "Innings ${inn.inningsNo}",
                inningsNo = inn.inningsNo,
                onPlayerClick = onOpenPlayer
            )
        }

        if (bundle.state.inningsList.any { it.deliveries.isNotEmpty() }) {
            item {
                val teamNames = bundle.state.inningsList.map { inn ->
                    val team = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamA else bundle.teamB
                    team?.shortCode ?: "Inn ${inn.inningsNo}"
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("summary_run_rate_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Run Rate Progression",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(10.dp))
                        RunRateProgressionChart(
                            inningsList = bundle.state.inningsList,
                            teamNames = teamNames,
                            ballsPerOver = bpo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorecardTab(bundle: MatchLiveBundle, onOpenPlayer: (String) -> Unit) {
    val ext = LocalBatTrackColors.current
    val bpo = bundle.rules.ballsPerOver
    var innIndex by remember { mutableIntStateOf(0) }
    val inningsList = bundle.state.inningsList
    if (inningsList.isEmpty()) {
        EmptyState(Icons.Rounded.SportsCricket, "No innings recorded yet", "Start scoring to view the live scorecard.")
        return
    }
    val inn = inningsList[innIndex.coerceIn(0, inningsList.lastIndex)]

    LazyColumn(
        modifier = Modifier.testTag("scorecard_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (inningsList.size > 1) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    inningsList.forEachIndexed { idx, i ->
                        val team = if (i.battingTeamId == bundle.teamA?.id) bundle.teamA else bundle.teamB
                        FilterChip(
                            selected = innIndex == idx,
                            onClick = { innIndex = idx },
                            label = { Text("${team?.shortCode ?: "Inn ${i.inningsNo}"} ${i.runs}/${i.wickets}") }
                        )
                    }
                }
            }
        }

        // Batting table header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Batting", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("BATTER", style = MaterialTheme.typography.labelSmall, color = ext.mutedText, modifier = Modifier.weight(1f))
                        listOf("R" to 34.dp, "B" to 30.dp, "4s" to 26.dp, "6s" to 26.dp, "SR" to 44.dp).forEach { (h, w) ->
                            Text(h, style = MaterialTheme.typography.labelSmall, color = ext.mutedText, modifier = Modifier.width(w), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    inn.batters.values.sortedBy { it.batOrder }.forEach { b ->
                        val name = bundle.playersById[b.playerId]?.fullName ?: b.playerId
                        val dismissalLine = when (b.status) {
                            BatterStatus.OUT -> {
                                val bowler = b.dismissedByBowlerId?.let { bundle.playersById[it]?.fullName?.substringBefore(' ') }
                                val fielder = b.fielderId?.let { bundle.playersById[it]?.fullName?.substringBefore(' ') }
                                when (b.dismissalType) {
                                    DismissalType.CAUGHT -> "c ${fielder ?: "sub"} b ${bowler ?: ""}"
                                    DismissalType.BOWLED -> "b ${bowler ?: ""}"
                                    DismissalType.LBW -> "lbw b ${bowler ?: ""}"
                                    DismissalType.STUMPED -> "st ${fielder ?: "wk"} b ${bowler ?: ""}"
                                    DismissalType.RUN_OUT -> "run out (${fielder ?: "sub"})"
                                    else -> b.dismissalType?.label ?: "Out"
                                }
                            }
                            BatterStatus.BATTING -> "not out *"
                            BatterStatus.NOT_OUT -> "not out"
                            BatterStatus.RETIRED_HURT -> "retired hurt"
                            BatterStatus.RETIRED_OUT -> "retired out"
                            BatterStatus.DID_NOT_BAT -> "did not bat"
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPlayer(b.playerId) }
                                .padding(vertical = 6.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text("${b.runs}", style = TabularStatStyle.copy(fontWeight = FontWeight.Bold), modifier = Modifier.width(34.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                Text("${b.balls}", style = TabularStatStyle, modifier = Modifier.width(30.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                Text("${b.fours}", style = TabularStatStyle, modifier = Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                Text("${b.sixes}", style = TabularStatStyle, modifier = Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                Text("%.0f".format(b.strikeRate), style = TabularStatStyle, modifier = Modifier.width(44.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                            }
                            Text(dismissalLine, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "Extras: ${inn.totalExtras} (wd ${inn.extrasWide}, nb ${inn.extrasNoball}, b ${inn.extrasBye}, lb ${inn.extrasLegbye}, p ${inn.extrasPenalty})",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.mutedText
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("${inn.runs}/${inn.wickets} (${inn.oversText(bpo)} ov)", style = TabularStatStyle.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }

        // Fall of Wickets
        if (inn.fallOfWickets.isNotEmpty()) {
            item {
                val batTeam = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamA else bundle.teamB
                WicketSummary(
                    fallOfWickets = inn.fallOfWickets,
                    playersById = bundle.playersById,
                    battersById = inn.batters,
                    teamName = batTeam?.name,
                    inningsNo = inn.inningsNo,
                    onPlayerClick = onOpenPlayer
                )
            }
        }

        // Bowling table
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Bowling", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("BOWLER", style = MaterialTheme.typography.labelSmall, color = ext.mutedText, modifier = Modifier.weight(1f))
                        listOf("O" to 38.dp, "M" to 26.dp, "R" to 34.dp, "W" to 28.dp, "ECON" to 46.dp).forEach { (h, w) ->
                            Text(h, style = MaterialTheme.typography.labelSmall, color = ext.mutedText, modifier = Modifier.width(w), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    inn.bowlers.values.forEach { bw ->
                        val name = bundle.playersById[bw.playerId]?.fullName ?: bw.playerId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPlayer(bw.playerId) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(bw.oversText(bpo), style = TabularStatStyle, modifier = Modifier.width(38.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                            Text("${bw.maidens}", style = TabularStatStyle, modifier = Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                            Text("${bw.runsConceded}", style = TabularStatStyle, modifier = Modifier.width(34.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                            Text("${bw.wickets}", style = TabularStatStyle.copy(fontWeight = FontWeight.Bold), modifier = Modifier.width(28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                            Text("%.1f".format(bw.economy(bpo)), style = TabularStatStyle, modifier = Modifier.width(46.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentaryTab(bundle: MatchLiveBundle) {
    val allDeliveries = remember(bundle.state.inningsList) {
        bundle.state.inningsList.flatMap { it.deliveries }.reversed()
    }
    if (allDeliveries.isEmpty()) {
        EmptyState(Icons.Rounded.Forum, "No commentary yet", "Ball-by-ball commentary appears automatically as deliveries are scored.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(allDeliveries, key = { it.id }) { d ->
            val bowler = bundle.playersById[d.bowlerId]?.fullName?.substringBefore(' ') ?: "Bowler"
            val striker = bundle.playersById[d.strikerId]?.fullName?.substringBefore(' ') ?: "Batter"
            val desc = d.comment ?: buildAutoCommentary(d, bowler, striker)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = LocalBatTrackColors.current.cardSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${d.overNo}.${d.ballInOver}",
                        style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.width(44.dp)
                    )
                    BallChip(
                        ball = BallInOver(
                            deliveryId = d.id,
                            label = d.label,
                            batRuns = d.batRuns,
                            extra = d.extraType,
                            extraRuns = d.extraRuns,
                            isLegal = d.isLegal,
                            isBoundary = d.isBoundaryFour || d.isBoundarySix,
                            isWicket = d.wicketType != null
                        )
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(desc, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun buildAutoCommentary(d: DeliveryRecord, bowler: String, striker: String): String {
    return when {
        d.wicketType != null -> "OUT! $bowler to $striker — ${d.wicketType.label}!"
        d.isBoundarySix -> "SIX! $striker launches $bowler over the fence!"
        d.isBoundaryFour -> "FOUR! Crisp boundary by $striker off $bowler."
        d.extraType != null -> "${d.extraType.name.lowercase().replaceFirstChar { it.uppercase() }}! $bowler to $striker, ${d.batRuns + d.extraRuns} runs."
        d.batRuns == 0 -> "$bowler to $striker, dot ball."
        else -> "$bowler to $striker, ${d.batRuns} run${if (d.batRuns == 1) "" else "s"}."
    }
}

@Composable
private fun PartnershipsTab(bundle: MatchLiveBundle) {
    val ext = LocalBatTrackColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        bundle.state.inningsList.forEach { inn ->
            item {
                Text("Innings ${inn.inningsNo} Partnerships", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            val list = inn.partnerships + listOfNotNull(inn.currentPartnership)
            items(list, key = { "${inn.inningsNo}_${it.wicketNo}" }) { p ->
                val b1 = bundle.playersById[p.batter1Id]?.fullName?.substringBefore(' ') ?: p.batter1Id
                val b2 = bundle.playersById[p.batter2Id]?.fullName?.substringBefore(' ') ?: p.batter2Id
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Wicket ${p.wicketNo}: $b1 & $b2", style = MaterialTheme.typography.titleSmall)
                            Text("${p.runs} (${p.balls}b)", style = TabularStatStyle.copy(fontWeight = FontWeight.Bold))
                        }
                        Spacer(Modifier.height(6.dp))
                        val total = p.runs.coerceAtLeast(1)
                        LinearProgressIndicator(
                            progress = { p.batter1Runs.toFloat() / total },
                            modifier = Modifier.fillMaxWidth().height(8.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("$b1: ${p.batter1Runs}", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            Text("Extras: ${p.extras}", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            Text("$b2: ${p.batter2Runs}", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartsTab(bundle: MatchLiveBundle) {
    val ext = LocalBatTrackColors.current
    val inningsList = bundle.state.inningsList
    if (inningsList.isEmpty()) {
        EmptyState(Icons.Rounded.BarChart, "No chart data yet", "Score overs to unlock Manhattan, Worm, and Wagon Wheel analytics.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            val teamNames = inningsList.map { inn ->
                val team = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamA else bundle.teamB
                team?.shortCode ?: "Inn ${inn.inningsNo}"
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("charts_run_rate_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Run Rate Progression (CRR per Over)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(Modifier.height(10.dp))
                    RunRateProgressionChart(
                        inningsList = inningsList,
                        teamNames = teamNames,
                        ballsPerOver = bundle.rules.ballsPerOver
                    )
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Worm — Cumulative Runs", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(10.dp))
                    WormChart(inningsList = inningsList, ballsPerOver = bundle.rules.ballsPerOver)
                }
            }
        }
        items(inningsList, key = { it.inningsNo }) { inn ->
            val team = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamA else bundle.teamB
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Manhattan — ${team?.name ?: "Innings ${inn.inningsNo}"}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    ManhattanChart(innings = inn)
                    HorizontalDivider()
                    Text("Scoring Zones (Wagon Wheel)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    WagonWheelChart(deliveries = inn.deliveries)
                }
            }
        }
    }
}
