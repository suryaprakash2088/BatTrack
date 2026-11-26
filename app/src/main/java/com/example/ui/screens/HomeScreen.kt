package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.MatchCardSummary
import com.example.engine.OversFormatter
import com.example.ui.components.EmptyState
import com.example.ui.components.MatchCard
import com.example.ui.components.PulsingLiveBadge
import com.example.ui.components.SyncPill
import com.example.ui.theme.LocalBatTrackColors
import com.example.ui.theme.ScoreHeroTextStyle
import com.example.ui.theme.TabularStatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    displayName: String,
    isGuest: Boolean,
    pendingSyncCount: Int,
    matches: List<MatchCardSummary>,
    hasSetupDraft: Boolean,
    onStartNewMatch: () -> Unit,
    onResumeDraft: () -> Unit,
    onOpenScoring: (String) -> Unit,
    onOpenLiveViewer: (String) -> Unit,
    onOpenMatchDetail: (String) -> Unit,
    onOpenTeams: () -> Unit,
    onOpenPlayers: () -> Unit,
    onOpenTournaments: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenCompletedMatches: () -> Unit = {}
) {
    val ext = LocalBatTrackColors.current
    val liveMatch = matches.firstOrNull { it.match.status == "LIVE" || it.match.status == "INNINGS_BREAK" }
    val recentMatches = matches.filterNot { it.match.id == liveMatch?.match?.id }.take(10)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "BatTrack",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Welcome, $displayName",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                },
                actions = {
                    SyncPill(pendingCount = pendingSyncCount, onClick = onOpenSync)
                    Spacer(Modifier.width(12.dp))
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Now Hero Card (S03)
            item {
                if (liveMatch != null) {
                    LiveHeroCard(
                        summary = liveMatch,
                        canScore = !isGuest,
                        onPrimaryAction = {
                            if (isGuest) onOpenLiveViewer(liveMatch.match.id)
                            else onOpenScoring(liveMatch.match.id)
                        },
                        onWatchLive = { onOpenLiveViewer(liveMatch.match.id) }
                    )
                } else {
                    Surface(
                        color = ext.scoreboardBackground,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "No live matches right now",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Start a match to score ball-by-ball offline with full analytics.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }

            // Start New Match Amber CTA (Always visible above the fold)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onStartNewMatch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.boundaryAccent,
                            contentColor = Color(0xFF1F1600)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("start_new_match_button")
                    ) {
                        Icon(Icons.Rounded.AddCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Start New Match",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (hasSetupDraft) {
                        OutlinedButton(
                            onClick = onResumeDraft,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("resume_draft_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Resume Saved Match Draft")
                        }
                    }
                }
            }

            // Quick Actions Row (Teams, Players, Tournaments, Rules)
            item {
                Column {
                    Text(
                        text = "Quick Actions",
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.mutedText
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionChip(
                            icon = Icons.Rounded.Groups,
                            label = "Teams",
                            onClick = onOpenTeams,
                            tag = "quick_teams",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionChip(
                            icon = Icons.Rounded.PersonSearch,
                            label = "Players",
                            onClick = onOpenPlayers,
                            tag = "quick_players",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionChip(
                            icon = Icons.Rounded.EmojiEvents,
                            label = "Leagues",
                            onClick = onOpenTournaments,
                            tag = "quick_tournaments",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionChip(
                            icon = Icons.Rounded.Tune,
                            label = "Rules",
                            onClick = onOpenRules,
                            tag = "quick_rules",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Recent Matches
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent & Upcoming Matches",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    TextButton(
                        onClick = onOpenCompletedMatches,
                        modifier = Modifier.testTag("home_completed_archive_button")
                    ) {
                        Text("Completed")
                    }
                }
            }

            if (recentMatches.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.SportsCricket,
                        title = "No matches yet",
                        subtitle = "Tap Start New Match above to set up teams and begin live scoring."
                    )
                }
            } else {
                items(recentMatches, key = { it.match.id }) { summary ->
                    MatchCard(
                        summary = summary,
                        onClick = {
                            if (summary.match.status == "LIVE" || summary.match.status == "INNINGS_BREAK") {
                                onOpenLiveViewer(summary.match.id)
                            } else {
                                onOpenMatchDetail(summary.match.id)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveHeroCard(
    summary: MatchCardSummary,
    canScore: Boolean,
    onPrimaryAction: () -> Unit,
    onWatchLive: () -> Unit
) {
    val ext = LocalBatTrackColors.current
    val bpo = summary.ruleSet?.ballsPerOver ?: 6
    val currentInn = summary.innings.lastOrNull()
    val batTeam = if (currentInn?.battingTeamId == summary.teamA?.id) summary.teamA else summary.teamB

    Surface(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPrimaryAction)
            .testTag("home_live_now_card")
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(ext.scoreboardBackground, ext.scoreboardBackgroundDeep)
                    )
                )
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulsingLiveBadge()
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${summary.teamA?.shortCode ?: "A"} vs ${summary.teamB?.shortCode ?: "B"}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    Text(
                        text = summary.ruleSet?.name ?: "Match",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (currentInn != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = batTeam?.name ?: "Batting",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF9BE7CE)
                            )
                            Text(
                                text = "${currentInn.runs}/${currentInn.wickets}",
                                style = ScoreHeroTextStyle.copy(fontSize = 36.sp),
                                color = Color.White
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${OversFormatter.format(currentInn.legalBalls, bpo)} overs",
                                style = TabularStatStyle,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            currentInn.targetRuns?.let { target ->
                                val need = (target - currentInn.runs).coerceAtLeast(0)
                                Text(
                                    text = "Need $need • Target $target",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.boundaryAccent
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onPrimaryAction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (canScore) Icons.Rounded.PlayArrow else Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (canScore) "Resume Scoring" else "Watch Live")
                    }
                    if (canScore) {
                        OutlinedButton(
                            onClick = onWatchLive,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Viewer")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
            .defaultMinSize(minHeight = 64.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}
