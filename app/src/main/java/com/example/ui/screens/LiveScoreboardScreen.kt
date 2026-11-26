package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BallEvent
import com.example.data.local.Over
import com.example.data.repository.MatchLiveBundle
import com.example.engine.*
import com.example.ui.components.BallChip
import com.example.ui.components.BatterRow
import com.example.ui.components.PulsingLiveBadge
import com.example.ui.components.ScoreHeader
import com.example.ui.theme.LocalBatTrackColors
import com.example.ui.theme.TabularStatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScoreboardScreen(
    viewModel: LiveScoringViewModel,
    isGuest: Boolean,
    onBack: () -> Unit,
    onOpenScoring: (String) -> Unit,
    onOpenScorecard: (String) -> Unit,
    onOpenPlayer: (String) -> Unit
) {
    val bundle by viewModel.bundle.collectAsStateWithLifecycle()
    val eventMatch by viewModel.eventMatch.collectAsStateWithLifecycle()
    val overs by viewModel.overs.collectAsStateWithLifecycle()
    val ballEvents by viewModel.ballEvents.collectAsStateWithLifecycle()
    val pendingSync by viewModel.pendingSyncCount.collectAsStateWithLifecycle()

    val b = bundle
    if (b == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Live Scoreboard") },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("scoreboard_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.testTag("scoreboard_loading"))
            }
        }
        return
    }

    val ext = LocalBatTrackColors.current
    val state = b.state
    val currentInn = state.currentInnings ?: state.inningsList.lastOrNull()
    val rules = b.rules
    val isLive = state.status == MatchStatus.LIVE || state.status == MatchStatus.INNINGS_BREAK
    val currentInningsId = currentInn?.let { "${b.match.id}_inn_${it.inningsNo}" }
    val inningsOvers = overs.filter { currentInningsId == null || it.inningsId == currentInningsId }
    val inningsBalls = ballEvents.filter { (currentInningsId == null || it.inningsId == currentInningsId) && !it.isVoided }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${b.teamA?.shortCode ?: "A"} vs ${b.teamB?.shortCode ?: "B"}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isLive) {
                                PulsingLiveBadge()
                            }
                        }
                        Text(
                            text = "${eventMatch?.venue ?: b.match.venue.ifBlank { "Match Ground" }} • ${rules.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("scoreboard_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onOpenScorecard(b.match.id) },
                        modifier = Modifier.testTag("scoreboard_action_scorecard")
                    ) {
                        Icon(Icons.Rounded.Assessment, contentDescription = "Full scorecard")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenScorecard(b.match.id) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("scoreboard_full_scorecard_button")
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scorecard")
                    }
                    if (!isGuest && state.status != MatchStatus.COMPLETED && state.status != MatchStatus.ABANDONED) {
                        Button(
                            onClick = { onOpenScoring(b.match.id) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("scoreboard_open_scorer_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Score Match")
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (currentInn == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Waiting for first innings to start",
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.mutedText
                )
            }
            return@Scaffold
        }

        val batTeam = if (currentInn.battingTeamId == b.teamA?.id) b.teamA else b.teamB
        val bowlTeam = if (currentInn.bowlingTeamId == b.teamA?.id) b.teamA else b.teamB

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val isWide = maxWidth >= 600.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeroScoreboardBanner(bundle = b, inn = currentInn, batTeamCode = batTeam?.shortCode ?: "BAT", batTeamName = batTeam?.name ?: "Batting")
                        CurrentOverCard(
                            bundle = b,
                            inn = currentInn,
                            overs = inningsOvers,
                            ballEvents = inningsBalls
                        )
                        LastFiveBallsCard(
                            bundle = b,
                            inn = currentInn,
                            ballEvents = inningsBalls
                        )
                        InningsExtrasCard(inn = currentInn, totalDeliveries = inningsBalls.size, pendingSync = pendingSync)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CreaseStatusCard(bundle = b, inn = currentInn, onOpenPlayer = onOpenPlayer)
                        OverHistoryStripCard(overs = inningsOvers, ballsPerOver = rules.ballsPerOver)
                        MatchContextSummaryCard(bundle = b, bowlTeamName = bowlTeam?.name ?: "Bowling")
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeroScoreboardBanner(
                        bundle = b,
                        inn = currentInn,
                        batTeamCode = batTeam?.shortCode ?: "BAT",
                        batTeamName = batTeam?.name ?: "Batting"
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CurrentOverCard(
                            bundle = b,
                            inn = currentInn,
                            overs = inningsOvers,
                            ballEvents = inningsBalls
                        )
                        LastFiveBallsCard(
                            bundle = b,
                            inn = currentInn,
                            ballEvents = inningsBalls
                        )
                        CreaseStatusCard(bundle = b, inn = currentInn, onOpenPlayer = onOpenPlayer)
                        OverHistoryStripCard(overs = inningsOvers, ballsPerOver = rules.ballsPerOver)
                        InningsExtrasCard(inn = currentInn, totalDeliveries = inningsBalls.size, pendingSync = pendingSync)
                        MatchContextSummaryCard(bundle = b, bowlTeamName = bowlTeam?.name ?: "Bowling")
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroScoreboardBanner(
    bundle: MatchLiveBundle,
    inn: InningsState,
    batTeamCode: String,
    batTeamName: String
) {
    val rules = bundle.rules
    val maxOvers = inn.revisedOvers ?: rules.oversPerInnings
    Column {
        ScoreHeader(
            teamCode = batTeamCode,
            teamName = batTeamName,
            runs = inn.runs,
            wickets = inn.wickets,
            oversText = "${inn.oversText(rules.ballsPerOver)}/$maxOvers",
            crr = inn.currentRunRate(rules.ballsPerOver),
            targetRuns = inn.targetRuns,
            ballsRemaining = inn.ballsRemaining(rules),
            rrr = inn.requiredRunRate(rules),
            freeHitPending = inn.freeHitPending,
            inningsNo = inn.inningsNo,
            modifier = Modifier.testTag("scoreboard_hero_header")
        )
        bundle.state.resultDraft?.takeIf {
            bundle.state.status == MatchStatus.COMPLETED || bundle.state.status == MatchStatus.ABANDONED
        }?.let { res ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = LocalBatTrackColors.current.boundaryAccent
                    )
                    Text(
                        text = res.summaryText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrentOverCard(
    bundle: MatchLiveBundle,
    inn: InningsState,
    overs: List<Over>,
    ballEvents: List<BallEvent>
) {
    val ext = LocalBatTrackColors.current
    val rules = bundle.rules
    val activeOverNumber = (inn.legalBalls / rules.ballsPerOver) + 1
    val roomCurrentOver = overs.lastOrNull { !it.isCompleted } ?: overs.lastOrNull()
    val displayOverNumber = when {
        inn.overComplete && roomCurrentOver != null -> roomCurrentOver.overNumber
        roomCurrentOver != null && !roomCurrentOver.isCompleted -> roomCurrentOver.overNumber
        else -> activeOverNumber
    }

    val currentOverBalls = inn.overBalls
    val overRuns = if (currentOverBalls.isNotEmpty()) {
        currentOverBalls.sumOf { it.batRuns + it.extraRuns }
    } else {
        ballEvents.filter { it.overNumber == displayOverNumber }.sumOf { it.runsOffBat + it.extraRuns }
    }
    val legalInOver = currentOverBalls.count { it.isLegal }
    val remainingSlots = (rules.ballsPerOver - legalInOver).coerceAtLeast(0)

    val bowler = inn.bowlerId?.let { inn.bowlers[it] }
    val bowlerName = inn.bowlerId?.let { bundle.playersById[it]?.fullName }
        ?: roomCurrentOver?.bowlerId?.let { bundle.playersById[it]?.fullName }
        ?: "Bowler pending"

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scoreboard_current_over_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (inn.overComplete) "OVER $displayOverNumber DONE" else "CURRENT OVER $displayOverNumber",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("scoreboard_current_over_label")
                        )
                    }
                    Text(
                        text = "$overRuns runs • $legalInOver/${rules.ballsPerOver} balls",
                        style = TabularStatStyle.copy(fontSize = 13.sp),
                        color = ext.mutedText,
                        modifier = Modifier.testTag("scoreboard_current_over_stats")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsBaseball,
                        contentDescription = "Bowler",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = bowlerName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                if (bowler != null) {
                    Text(
                        text = "${bowler.oversText(rules.ballsPerOver)}-${bowler.maidens}-${bowler.runsConceded}-${bowler.wickets} (Econ ${"%.1f".format(bowler.economy(rules.ballsPerOver))})",
                        style = TabularStatStyle.copy(fontSize = 12.sp),
                        color = ext.mutedText
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentOverBalls.isNotEmpty()) {
                    items(currentOverBalls, key = { it.deliveryId }) { ball ->
                        BallChip(ball = ball)
                    }
                } else {
                    val roomOverBalls = ballEvents.filter { it.overNumber == displayOverNumber }
                    items(roomOverBalls, key = { it.eventId }) { be ->
                        val label = when {
                            be.isWicket -> "W"
                            be.extraType == ExtraType.WIDE.name -> if (be.extraRuns > 1) "Wd+${be.extraRuns - 1}" else "Wd"
                            be.extraType == ExtraType.NOBALL.name -> if (be.runsOffBat > 0) "Nb+${be.runsOffBat}" else "Nb"
                            be.extraType == ExtraType.BYE.name -> "B${be.extraRuns}"
                            be.extraType == ExtraType.LEGBYE.name -> "Lb${be.extraRuns}"
                            else -> be.runsOffBat.toString()
                        }
                        BallChip(
                            ball = BallInOver(
                                deliveryId = be.eventId,
                                label = label,
                                batRuns = be.runsOffBat,
                                extra = be.extraType?.let { runCatching { ExtraType.valueOf(it) }.getOrNull() },
                                extraRuns = be.extraRuns,
                                isLegal = be.isLegalBall,
                                isBoundary = be.isBoundary,
                                isWicket = be.isWicket
                            )
                        )
                    }
                }
                items(remainingSlots) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                    )
                }
            }
        }
    }
}

private data class RecentBallDisplay(
    val id: String,
    val overBallText: String,
    val bowlerName: String,
    val strikerName: String,
    val batRuns: Int,
    val extraType: ExtraType?,
    val extraRuns: Int,
    val isLegal: Boolean,
    val isBoundary: Boolean,
    val isWicket: Boolean,
    val dismissalType: String?,
    val chipLabel: String
)

@Composable
private fun LastFiveBallsCard(
    bundle: MatchLiveBundle,
    inn: InningsState,
    ballEvents: List<BallEvent>
) {
    val ext = LocalBatTrackColors.current
    val recentBalls: List<RecentBallDisplay> = if (ballEvents.isNotEmpty()) {
        ballEvents.takeLast(5).reversed().map { be ->
            val extraEnum = be.extraType?.let { runCatching { ExtraType.valueOf(it) }.getOrNull() }
            val label = when {
                be.isWicket -> "W"
                extraEnum == ExtraType.WIDE -> if (be.extraRuns > 1) "Wd+${be.extraRuns - 1}" else "Wd"
                extraEnum == ExtraType.NOBALL -> if (be.runsOffBat > 0) "Nb+${be.runsOffBat}" else "Nb"
                extraEnum == ExtraType.BYE -> "B${be.extraRuns}"
                extraEnum == ExtraType.LEGBYE -> "Lb${be.extraRuns}"
                extraEnum == ExtraType.PENALTY -> "P${be.extraRuns}"
                else -> be.runsOffBat.toString()
            }
            RecentBallDisplay(
                id = be.eventId,
                overBallText = "${be.overNumber}.${be.ballInOver}",
                bowlerName = bundle.playersById[be.bowlerId]?.fullName ?: "Bowler",
                strikerName = bundle.playersById[be.strikerId]?.fullName ?: "Batter",
                batRuns = be.runsOffBat,
                extraType = extraEnum,
                extraRuns = be.extraRuns,
                isLegal = be.isLegalBall,
                isBoundary = be.isBoundary,
                isWicket = be.isWicket,
                dismissalType = be.dismissalType,
                chipLabel = label
            )
        }
    } else {
        inn.deliveries.takeLast(5).reversed().map { d ->
            RecentBallDisplay(
                id = d.id,
                overBallText = "${d.overNo + 1}.${d.ballInOver}",
                bowlerName = bundle.playersById[d.bowlerId]?.fullName ?: "Bowler",
                strikerName = bundle.playersById[d.strikerId]?.fullName ?: "Batter",
                batRuns = d.batRuns,
                extraType = d.extraType,
                extraRuns = d.extraRuns,
                isLegal = d.isLegal,
                isBoundary = d.isBoundaryFour || d.isBoundarySix,
                isWicket = d.wicketType != null,
                dismissalType = d.wicketType?.name,
                chipLabel = d.label
            )
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scoreboard_last_five_balls_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Last 5 Balls Bowled",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = if (recentBalls.isEmpty()) "Waiting" else "Latest first",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText
                )
            }

            if (recentBalls.isEmpty()) {
                Text(
                    text = "No deliveries bowled yet in this innings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            } else {
                recentBalls.forEachIndexed { index, ball ->
                    val totalRuns = ball.batRuns + ball.extraRuns
                    val extraLabel = when (ball.extraType) {
                        ExtraType.WIDE -> "Wide (+${ball.extraRuns})"
                        ExtraType.NOBALL -> "No-Ball (+${ball.extraRuns})"
                        ExtraType.BYE -> "Bye (+${ball.extraRuns})"
                        ExtraType.LEGBYE -> "Leg Bye (+${ball.extraRuns})"
                        ExtraType.PENALTY -> "Penalty (+${ball.extraRuns})"
                        null -> "No extras"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("last_ball_item_$index"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BallChip(
                            ball = BallInOver(
                                deliveryId = ball.id,
                                label = ball.chipLabel,
                                batRuns = ball.batRuns,
                                extra = ball.extraType,
                                extraRuns = ball.extraRuns,
                                isLegal = ball.isLegal,
                                isBoundary = ball.isBoundary,
                                isWicket = ball.isWicket
                            )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Ov ${ball.overBallText}",
                                    style = TabularStatStyle.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "• ${ball.bowlerName} to ${ball.strikerName}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Runs: ${ball.batRuns} off bat • Extras: $extraLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = when {
                                ball.isWicket -> ext.wicketContainer
                                ball.isBoundary -> ext.boundaryContainer
                                ball.extraType != null -> ext.extraChipBg
                                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = when {
                                    ball.isWicket -> "OUT${ball.dismissalType?.let { " ($it)" } ?: ""}"
                                    totalRuns == 0 -> "0 runs"
                                    totalRuns == 1 -> "+1 run"
                                    else -> "+$totalRuns runs"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    ball.isWicket -> ext.wicketDanger
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreaseStatusCard(
    bundle: MatchLiveBundle,
    inn: InningsState,
    onOpenPlayer: (String) -> Unit
) {
    val ext = LocalBatTrackColors.current
    val striker = inn.strikerId?.let { inn.batters[it] }
    val nonStriker = inn.nonStrikerId?.let { inn.batters[it] }
    val partnership = inn.currentPartnership

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scoreboard_batters_card")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ON CREASE", style = MaterialTheme.typography.labelSmall, color = ext.mutedText, modifier = Modifier.weight(1f))
                listOf("R" to 34.dp, "B" to 30.dp, "4s" to 26.dp, "6s" to 26.dp, "SR" to 42.dp).forEach { (h, w) ->
                    Text(
                        text = h,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.mutedText,
                        modifier = Modifier.width(w),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    )
                }
            }
            if (striker != null) {
                BatterRow(
                    name = bundle.playersById[striker.playerId]?.fullName ?: "Striker",
                    batter = striker,
                    isStriker = true,
                    onTap = { onOpenPlayer(striker.playerId) },
                    onLongPress = { onOpenPlayer(striker.playerId) }
                )
            }
            if (nonStriker != null) {
                BatterRow(
                    name = bundle.playersById[nonStriker.playerId]?.fullName ?: "Non-Striker",
                    batter = nonStriker,
                    isStriker = false,
                    onTap = { onOpenPlayer(nonStriker.playerId) },
                    onLongPress = { onOpenPlayer(nonStriker.playerId) }
                )
            }
            if (partnership != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Current Partnership", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    Text(
                        text = "${partnership.runs} runs (${partnership.balls} balls)",
                        style = TabularStatStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun OverHistoryStripCard(
    overs: List<Over>,
    ballsPerOver: Int
) {
    val ext = LocalBatTrackColors.current
    if (overs.isEmpty()) return

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scoreboard_overs_strip_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Over-by-Over Ledger (${overs.size} overs)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(overs.reversed(), key = { it.overId }) { ov ->
                    Surface(
                        color = if (!ov.isCompleted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (!ov.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Ov ${ov.overNumber}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ext.mutedText
                            )
                            Text(
                                text = "${ov.runsScored}/${ov.wicketsTaken}",
                                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            )
                            Text(
                                text = when {
                                    ov.isMaiden -> "Maiden"
                                    ov.isCompleted -> "$ballsPerOver/$ballsPerOver"
                                    else -> "${ov.legalBallsCount}/$ballsPerOver"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ov.isMaiden) MaterialTheme.colorScheme.primary else ext.mutedText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InningsExtrasCard(
    inn: InningsState,
    totalDeliveries: Int,
    pendingSync: Int
) {
    val ext = LocalBatTrackColors.current
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Extras", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "${inn.totalExtras} (Wd ${inn.extrasWide}, Nb ${inn.extrasNoball}, B ${inn.extrasBye}, Lb ${inn.extrasLegbye}, Pen ${inn.extrasPenalty})",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.mutedText
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Ball Events Recorded", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                Text(
                    text = "$totalDeliveries deliveries • ${if (pendingSync > 0) "$pendingSync queued" else "Synced locally"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun MatchContextSummaryCard(
    bundle: MatchLiveBundle,
    bowlTeamName: String
) {
    val ext = LocalBatTrackColors.current
    val state = bundle.state
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Match Info", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Text(
                text = "Bowling side: $bowlTeamName",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText
            )
            state.tossWinnerTeamId?.let { tw ->
                val tossTeam = if (tw == bundle.teamA?.id) bundle.teamA.name else bundle.teamB?.name ?: "Team"
                Text(
                    text = "Toss: $tossTeam elected to ${state.tossDecision?.name?.lowercase() ?: "bat"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText
                )
            }
        }
    }
}
