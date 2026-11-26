package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.BatTrackRepository
import com.example.data.repository.PlayerAggregateStats
import com.example.ui.components.EmptyState
import com.example.ui.components.MatchCard
import com.example.ui.theme.LocalBatTrackColors
import com.example.ui.theme.TabularStatStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsAndLeaderboardsScreen(
    repository: BatTrackRepository,
    onOpenPlayer: (String) -> Unit,
    onOpenTournaments: () -> Unit
) {
    val allStats by repository.observeAllPlayerStats().collectAsStateWithLifecycle(emptyList())
    val metrics = listOf("Most Runs", "Strike Rate", "Boundaries", "Wickets")
    var selectedMetric by remember { mutableIntStateOf(0) }
    val ext = LocalBatTrackColors.current

    val sortedStats = remember(allStats, selectedMetric) {
        val active = allStats.filter { it.inningsCount > 0 || it.wickets > 0 }
        when (selectedMetric) {
            0 -> active.sortedByDescending { it.runs }
            1 -> active.filter { it.balls >= 3 }.sortedByDescending { it.strikeRate }
            2 -> active.sortedByDescending { it.fours + it.sixes }
            else -> active.sortedByDescending { it.wickets }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Stats & Leaderboards", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)) },
                actions = {
                    TextButton(onClick = onOpenTournaments, modifier = Modifier.testTag("open_tournaments_button")) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Leagues")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = selectedMetric, edgePadding = 12.dp) {
                metrics.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedMetric == idx,
                        onClick = { selectedMetric = idx },
                        text = { Text(label) }
                    )
                }
            }

            if (sortedStats.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.Leaderboard,
                    title = "No player stats yet",
                    subtitle = "Score balls in a match to populate batting and bowling leaderboards."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(sortedStats, key = { _, s -> s.player.id }) { idx, stat ->
                        LeaderboardRowCard(
                            rank = idx + 1,
                            stat = stat,
                            metricIndex = selectedMetric,
                            onClick = { onOpenPlayer(stat.player.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(
    rank: Int,
    stat: PlayerAggregateStats,
    metricIndex: Int,
    onClick: () -> Unit
) {
    val ext = LocalBatTrackColors.current
    val highlight = when (metricIndex) {
        0 -> "${stat.runs} runs"
        1 -> "%.1f SR".format(stat.strikeRate)
        2 -> "${stat.fours + stat.sixes} (${stat.fours}×4, ${stat.sixes}×6)"
        else -> "${stat.wickets} wkts"
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("leaderboard_row_${stat.player.id}"),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (rank == 1) ext.boundaryContainer else MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$rank",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (rank == 1) ext.boundaryAccent else MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stat.player.fullName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    text = "${stat.inningsCount} inn • Avg ${stat.average?.let { "%.1f".format(it) } ?: "–"} • HS ${stat.highestScore}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText
                )
            }
            Text(
                text = highlight,
                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentsScreen(
    repository: BatTrackRepository,
    onBack: () -> Unit,
    onOpenMatch: (String) -> Unit
) {
    val tournaments by repository.observeTournaments().collectAsStateWithLifecycle(emptyList())
    val teams by repository.observeAllTeams().collectAsStateWithLifecycle(emptyList())
    val matches by repository.observeMatchSummaries().collectAsStateWithLifecycle(emptyList())
    var selectedTournamentId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ext = LocalBatTrackColors.current

    LaunchedEffect(tournaments) {
        if (selectedTournamentId == null && tournaments.isNotEmpty()) {
            selectedTournamentId = tournaments.first().id
        }
    }

    val activeTrnId = selectedTournamentId
    val pointsTable by remember(activeTrnId) {
        activeTrnId?.let { repository.observeTournamentPointsTable(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tournaments & Tables") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create tournament")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (tournaments.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.EmojiEvents,
                        title = "No tournaments yet",
                        subtitle = "Create a league or knockout tournament to track fixtures and points.",
                        actionLabel = "Create Tournament",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tournaments.forEach { t ->
                            FilterChip(
                                selected = activeTrnId == t.id,
                                onClick = { selectedTournamentId = t.id },
                                label = { Text(t.name) }
                            )
                        }
                    }
                }

                // Points Table Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Points Table", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("TEAM", style = MaterialTheme.typography.labelSmall, color = ext.mutedText, modifier = Modifier.weight(1f))
                                listOf("P" to 26.dp, "W" to 26.dp, "L" to 26.dp, "NRR" to 52.dp, "PTS" to 34.dp).forEach { (h, w) ->
                                    Text(h, style = MaterialTheme.typography.labelSmall, color = ext.mutedText, modifier = Modifier.width(w), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            pointsTable.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(row.team.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text("${row.played}", style = TabularStatStyle, modifier = Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                    Text("${row.won}", style = TabularStatStyle, modifier = Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                    Text("${row.lost}", style = TabularStatStyle, modifier = Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                    Text("%+.2f".format(row.nrr), style = TabularStatStyle, modifier = Modifier.width(52.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                    Text("${row.points}", style = TabularStatStyle.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(34.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            }
                        }
                    }
                }

                // Fixtures
                val trnMatches = matches.filter { it.match.tournamentId == activeTrnId }
                if (trnMatches.isNotEmpty()) {
                    item {
                        Text("Fixtures & Results", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    items(trnMatches, key = { it.match.id }) { m ->
                        MatchCard(summary = m, onClick = { onOpenMatch(m.match.id) })
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var format by remember { mutableStateOf("LEAGUE") }
        val selectedTeams = remember { mutableStateListOf<String>().apply { addAll(teams.take(4).map { it.id }) } }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Tournament") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tournament Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LEAGUE", "KNOCKOUT", "GROUP_KO").forEach { f ->
                            FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f) })
                        }
                    }
                    Text("Participating Teams (${selectedTeams.size})", style = MaterialTheme.typography.labelMedium)
                    teams.take(6).forEach { t ->
                        val checked = t.id in selectedTeams
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (checked) selectedTeams.remove(t.id) else selectedTeams.add(t.id)
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                if (it) selectedTeams.add(t.id) else selectedTeams.remove(t.id)
                            })
                            Text(t.name)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && selectedTeams.size >= 2,
                    onClick = {
                        scope.launch {
                            val created = repository.createTournament(name, format, selectedTeams.toList())
                            selectedTournamentId = created.id
                            showCreateDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}
