package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PlayerEntity
import com.example.data.local.TeamEntity
import com.example.data.repository.BatTrackRepository
import com.example.engine.*
import com.example.ui.components.EmptyState
import com.example.ui.components.StatTile
import com.example.ui.components.WagonWheelChart
import com.example.ui.theme.LocalBatTrackColors
import com.example.ui.theme.TabularStatStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsListScreen(
    repository: BatTrackRepository,
    onOpenTeam: (String) -> Unit
) {
    val teams by repository.observeAllTeams().collectAsStateWithLifecycle(emptyList())
    val teamLinks by repository.observeAllTeamLinks().collectAsStateWithLifecycle(emptyList())
    var showCreateDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ext = LocalBatTrackColors.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Teams & Squads", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("create_team_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create team")
            }
        }
    ) { padding ->
        if (teams.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Groups,
                title = "Create your first team",
                subtitle = "Add squads, assign batting orders, and invite players.",
                actionLabel = "Create Team",
                onAction = { showCreateDialog = true },
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(teams, key = { it.id }) { team ->
                    val count = teamLinks.count { it.teamId == team.id }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTeam(team.id) }
                            .testTag("team_card_${team.id}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = team.shortCode,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(team.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    text = "$count players • Code ${team.inviteCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.mutedText
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = ext.mutedText)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Team") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Team Name") }, singleLine = true)
                    OutlinedTextField(value = code, onValueChange = { if (it.length <= 4) code = it.uppercase() }, label = { Text("Short Code (3–4 chars)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            repository.createTeam(name, code, "#0B6E4F")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDetailScreen(
    teamId: String,
    repository: BatTrackRepository,
    onBack: () -> Unit,
    onOpenPlayer: (String) -> Unit
) {
    val team by repository.observeTeam(teamId).collectAsStateWithLifecycle(null)
    val squad by repository.observeTeamPlayers(teamId).collectAsStateWithLifecycle(emptyList())
    var showAddPlayer by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val ext = LocalBatTrackColors.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(team?.name ?: "Team") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    team?.let { t ->
                        IconButton(onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, "Join ${t.name} on BatTrack! Invite code: ${t.inviteCode} (battrack://team/${t.id}/join?code=${t.inviteCode})")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Team Invite"))
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share team invite")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddPlayer = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Add player")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            team?.let { t ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(t.shortCode, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                Text("Squad Size: ${squad.size}", style = MaterialTheme.typography.bodySmall)
                            }
                            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "Invite: ${t.inviteCode}",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            items(squad, key = { it.id }) { player ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenPlayer(player.id) },
                    colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = player.jerseyNo?.toString() ?: player.fullName.take(1),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(player.fullName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text("${player.primaryRole} • ${player.battingHand} hand", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = ext.mutedText)
                    }
                }
            }
        }
    }

    if (showAddPlayer) {
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("BAT") }
        var hand by remember { mutableStateOf("RIGHT") }
        var jersey by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPlayer = false },
            title = { Text("Add Player") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                    OutlinedTextField(value = jersey, onValueChange = { jersey = it.filter { c -> c.isDigit() } }, label = { Text("Jersey # (Optional)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("BAT", "BOWL", "ALL", "WK").forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = hand == "RIGHT", onClick = { hand = "RIGHT" }, label = { Text("Right Hand") })
                        FilterChip(selected = hand == "LEFT", onClick = { hand = "LEFT" }, label = { Text("Left Hand") })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            repository.addPlayerToTeam(teamId, name, role, hand, jersey.toIntOrNull())
                            showAddPlayer = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddPlayer = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerProfileScreen(
    playerId: String,
    repository: BatTrackRepository,
    onBack: () -> Unit,
    onOpenMatch: (String) -> Unit
) {
    val stats by repository.observePlayerStats(playerId).collectAsStateWithLifecycle(null)
    val entries by repository.observePlayerBattingEntries(playerId).collectAsStateWithLifecycle(emptyList())
    val deliveries by repository.observePlayerDeliveries(playerId).collectAsStateWithLifecycle(emptyList())
    val context = LocalContext.current
    val ext = LocalBatTrackColors.current

    val s = stats
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s?.player?.fullName ?: "Player Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (s != null) {
                        IconButton(onClick = {
                            val summary = "${s.player.fullName} — BatTrack Career Batting\nRuns: ${s.runs} | Avg: ${s.average?.let { "%.1f".format(it) } ?: "–"} | SR: ${"%.1f".format(s.strikeRate)} | HS: ${s.highestScore}${if (s.highestNotOut) "*" else ""} | 4s/6s: ${s.fours}/${s.sixes}"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, summary)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Player Card"))
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share player card")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (s == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val dismissalCounts = remember(entries) {
            entries.mapNotNull { it.dismissalType }.groupingBy { it }.eachCount()
        }
        val wagonDeliveries = remember(deliveries) {
            deliveries.map {
                DeliveryRecord(
                    id = it.id, seq = 0L, inningsNo = 1, overNo = it.overNo, ballInOver = it.ballInOver,
                    deliverySeq = it.deliverySeq, bowlerId = it.bowlerId, strikerId = it.strikerId,
                    nonStrikerId = it.nonStrikerId, batRuns = it.batRuns, extraType = null, extraRuns = it.extraRuns,
                    isLegal = it.isLegal, isBoundaryFour = it.isBoundaryFour, isBoundarySix = it.isBoundarySix,
                    isFreeHit = it.isFreeHit, wicketType = null, outPlayerId = null, fielderId = null,
                    shotZone = it.shotZone, comment = it.comment, scoreAfterRuns = it.scoreAfterRuns,
                    scoreAfterWickets = it.scoreAfterWickets, label = it.label
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Player Header
            item {
                Surface(
                    color = ext.scoreboardBackground,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = s.player.jerseyNo?.let { "#$it" } ?: s.player.fullName.take(2).uppercase(),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = s.player.fullName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = "${s.player.primaryRole} • ${s.player.battingHand}-hand bat",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF9BE7CE)
                            )
                        }
                    }
                }
            }

            // Stat Tiles Grid (2x2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("Runs", "${s.runs}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        StatTile("Average", s.average?.let { "%.1f".format(it) } ?: "–", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("Strike Rate", "%.1f".format(s.strikeRate), ext.boundaryAccent, Modifier.weight(1f))
                        StatTile("High Score", "${s.highestScore}${if (s.highestNotOut) "*" else ""}", ext.boundaryAccent, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("Innings / NO", "${s.inningsCount} / ${s.notOuts}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        StatTile("4s / 6s", "${s.fours} / ${s.sixes}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    }
                }
            }

            // Last 10 Innings Bar Chart
            if (entries.isNotEmpty()) {
                item {
                    val last10 = entries.filter { it.status != "DID_NOT_BAT" }.takeLast(10)
                    val maxRun = (last10.maxOfOrNull { it.runs } ?: 10).coerceAtLeast(10)
                    val barColor = MaterialTheme.colorScheme.primary
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Recent Innings Scores", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Spacer(Modifier.height(10.dp))
                            Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                                val slot = size.width / last10.size.coerceAtLeast(1)
                                val bw = (slot * 0.55f).coerceAtMost(36f)
                                last10.forEachIndexed { idx, e ->
                                    val h = (e.runs.toFloat() / maxRun) * (size.height - 16f)
                                    val x = idx * slot + (slot - bw) / 2f
                                    drawRoundRect(
                                        color = if (e.runs >= 30) ext.boundaryAccent else barColor,
                                        topLeft = Offset(x, size.height - h),
                                        size = Size(bw, h.coerceAtLeast(4f)),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Scoring Zones Heatmap
            if (wagonDeliveries.any { it.shotZone != null }) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Scoring Zones", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Spacer(Modifier.height(8.dp))
                            WagonWheelChart(deliveries = wagonDeliveries)
                        }
                    }
                }
            }

            // Dismissal breakdown
            if (dismissalCounts.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Dismissal Analysis", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            dismissalCounts.forEach { (type, count) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(type.replace('_', ' '), style = MaterialTheme.typography.bodyMedium)
                                    Text("$count", style = TabularStatStyle.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                        }
                    }
                }
            }

            // Innings History
            item {
                Text("Innings History", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            items(entries.filter { it.status != "DID_NOT_BAT" }, key = { "${it.inningsId}_${it.playerId}" }) { e ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenMatch(e.matchId) },
                    colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${e.runs}${if (e.status != "OUT") "*" else ""} (${e.ballsFaced} balls)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("4s: ${e.fours} • 6s: ${e.sixes} • SR ${"%.1f".format(e.strikeRate)}", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = ext.mutedText)
                    }
                }
            }
        }
    }
}
