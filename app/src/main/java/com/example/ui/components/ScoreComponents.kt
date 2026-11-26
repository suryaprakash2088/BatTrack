package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.MatchCardSummary
import com.example.engine.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScoreHeader(
    teamCode: String,
    teamName: String,
    runs: Int,
    wickets: Int,
    oversText: String,
    crr: Double?,
    targetRuns: Int?,
    ballsRemaining: Int,
    rrr: Double?,
    freeHitPending: Boolean,
    inningsNo: Int,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(ext.scoreboardBackground, ext.scoreboardBackgroundDeep)
                )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "INN $inningsNo • $teamCode",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF9BE7CE),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = teamName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "$runs/$wickets",
                            style = ScoreHeroTextStyle,
                            color = Color.White,
                            modifier = Modifier.testTag("score_hero_text")
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "($oversText ov)",
                            style = TabularStatStyle.copy(fontSize = 16.sp),
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "CRR ${crr?.let { "%.2f".format(it) } ?: "–"}",
                        style = TabularStatStyle,
                        color = Color(0xFF9BE7CE)
                    )
                    if (targetRuns != null) {
                        val needed = (targetRuns - runs).coerceAtLeast(0)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Target $targetRuns",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.boundaryAccent
                        )
                        Text(
                            text = "Need $needed off $ballsRemaining b",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        if (rrr != null) {
                            Text(
                                text = "RRR ${"%.2f".format(rrr)}",
                                style = TabularStatStyle.copy(fontSize = 12.sp),
                                color = ext.boundaryAccent
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = freeHitPending) {
                Surface(
                    color = ext.boundaryAccent,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Free hit active",
                            tint = Color(0xFF1F1600),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "FREE HIT — Only Run Out / Obstruction allowed",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF1F1600)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BatterRow(
    name: String,
    batter: BatterState,
    isStriker: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isStriker) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(if (isStriker) "striker_row" else "non_striker_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isStriker) {
                Icon(
                    imageVector = Icons.Rounded.SportsCricket,
                    contentDescription = "On strike",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = if (isStriker) "$name *" else name,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isStriker) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        StatCell("${batter.runs}", width = 34.dp, bold = true)
        StatCell("${batter.balls}", width = 30.dp)
        StatCell("${batter.fours}", width = 26.dp)
        StatCell("${batter.sixes}", width = 26.dp)
        StatCell("%.0f".format(batter.strikeRate), width = 42.dp)
    }
}

@Composable
private fun StatCell(text: String, width: Dp, bold: Boolean = false) {
    Text(
        text = text,
        style = TabularStatStyle.copy(
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = 13.sp
        ),
        modifier = Modifier.width(width),
        textAlign = androidx.compose.ui.text.style.TextAlign.End
    )
}

@Composable
fun BallChip(
    ball: BallInOver,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    val (bg, fg, border) = when {
        ball.isWicket -> Triple(ext.wicketDanger, Color.White, ext.wicketDanger)
        ball.isBoundary -> Triple(ext.boundaryAccent, Color(0xFF1F1600), ext.boundaryAccent)
        ball.extra != null -> Triple(ext.extraChipBg, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        ball.batRuns == 0 -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.outline)
        else -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 34.dp, minHeight = 34.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = ball.label,
            style = TabularStatStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScoreKey(
    label: String,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    height: Dp = 66.dp,
    isAccentText: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { contentDescription = contentDesc }
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = if (isAccentText) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                else KeypadTextStyle,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SyncPill(
    pendingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPending = pendingCount > 0
    val bg = if (isPending) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
    val fg = if (isPending) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.testTag("sync_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isPending) Icons.Rounded.CloudQueue else Icons.Rounded.CloudDone,
                contentDescription = "Sync status",
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (isPending) "$pendingCount queued" else "Saved",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg
            )
        }
    }
}

@Composable
fun MatchCard(
    summary: MatchCardSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    val isLive = summary.match.status == "LIVE" || summary.match.status == "INNINGS_BREAK"
    val bpo = summary.ruleSet?.ballsPerOver ?: 6
    val dateStr = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(summary.match.scheduledAt))

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("match_card_${summary.match.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLive) {
                        PulsingLiveBadge()
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = summary.match.status.replace('_', ' '),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = summary.ruleSet?.name ?: "${summary.ruleSet?.oversPerInnings ?: 20} ov",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.mutedText
                    )
                }
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText
                )
            }

            Spacer(Modifier.height(10.dp))

            val inn1 = summary.innings.firstOrNull { it.inningsNo == 1 }
            val inn2 = summary.innings.firstOrNull { it.inningsNo == 2 }
            val teamA = summary.teamA
            val teamB = summary.teamB

            TeamScoreLine(
                teamName = teamA?.name ?: "Team A",
                shortCode = teamA?.shortCode ?: "TMA",
                innings = listOfNotNull(inn1, inn2).firstOrNull { it.battingTeamId == teamA?.id },
                bpo = bpo
            )
            Spacer(Modifier.height(6.dp))
            TeamScoreLine(
                teamName = teamB?.name ?: "Team B",
                shortCode = teamB?.shortCode ?: "TMB",
                innings = listOfNotNull(inn1, inn2).firstOrNull { it.battingTeamId == teamB?.id },
                bpo = bpo
            )

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Spacer(Modifier.height(8.dp))

            val footerText = when {
                summary.result != null -> {
                    val winner = listOfNotNull(teamA, teamB).firstOrNull { it.id == summary.result.winnerTeamId }
                    if (winner != null) "${winner.name} • ${summary.result.summaryText}" else summary.result.summaryText
                }
                isLive && inn2 != null && inn2.targetRuns != null -> {
                    val need = (inn2.targetRuns - inn2.runs).coerceAtLeast(0)
                    val batTeam = if (inn2.battingTeamId == teamA?.id) teamA.shortCode else teamB?.shortCode
                    "$batTeam need $need runs to win"
                }
                summary.match.venue.isNotBlank() -> summary.match.venue
                else -> "Tap to view details"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isLive) MaterialTheme.colorScheme.primary else ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = ext.mutedText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Reusable high-level match summary card displaying format, date, venue,
 * both teams with final scores, and the match result / action cue.
 */
@Composable
fun MatchSummaryCard(
    summary: MatchCardSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String = "Scorecard",
    testTag: String = "match_summary_card_${summary.match.id}"
) {
    val ext = LocalBatTrackColors.current
    val bpo = summary.ruleSet?.ballsPerOver ?: 6
    val isLive = summary.match.status == "LIVE" || summary.match.status == "INNINGS_BREAK"
    val isCompleted = summary.match.status == "COMPLETED" || summary.match.status == "ABANDONED"
    val dateLabel = remember(summary.match.endedAt, summary.match.scheduledAt, summary.match.updatedAt) {
        val ts = summary.match.endedAt ?: summary.match.scheduledAt.takeIf { it > 0L } ?: summary.match.updatedAt
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(ts))
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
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
                    if (isLive) {
                        PulsingLiveBadge()
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = summary.ruleSet?.name ?: summary.match.status.replace('_', ' '),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (isLive && summary.ruleSet != null) {
                        Text(
                            text = summary.ruleSet.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                }
                Text(
                    text = if (summary.match.venue.isNotBlank()) "$dateLabel • ${summary.match.venue}" else dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp)
                        .testTag("match_summary_date_${summary.match.id}")
                )
            }

            listOfNotNull(summary.teamA, summary.teamB).forEach { team ->
                val inn = summary.innings.firstOrNull { it.battingTeamId == team.id }
                val isWinner = summary.result?.winnerTeamId == team.id
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = if (isWinner) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = team.shortCode,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isWinner) MaterialTheme.colorScheme.primary else ext.mutedText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = team.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isWinner) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Winner",
                                tint = ext.boundaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            inn != null -> "${inn.runs}/${inn.wickets} (${OversFormatter.format(inn.legalBalls, bpo)} ov)"
                            isCompleted -> "Did not bat"
                            else -> "Yet to bat"
                        },
                        style = TabularStatStyle.copy(
                            fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 14.sp
                        )
                    )
                }
            }

            val footerText = summary.result?.summaryText
                ?: if (summary.match.venue.isNotBlank()) summary.match.venue else "Match details"
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (summary.result != null || isLive) MaterialTheme.colorScheme.primary else ext.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("match_summary_result_${summary.match.id}")
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.mutedText
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = ext.mutedText,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamScoreLine(
    teamName: String,
    shortCode: String,
    innings: com.example.data.local.InningsEntity?,
    bpo: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = shortCode,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = teamName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (innings != null) {
            Text(
                text = "${innings.runs}/${innings.wickets} (${OversFormatter.format(innings.legalBalls, bpo)})",
                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp)
            )
        } else {
            Text(
                text = "Yet to bat",
                style = MaterialTheme.typography.bodySmall,
                color = LocalBatTrackColors.current.mutedText
            )
        }
    }
}

@Composable
fun PulsingLiveBadge() {
    val ext = LocalBatTrackColors.current
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Surface(
        color = ext.wicketContainer,
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(ext.wicketDanger.copy(alpha = alpha))
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "LIVE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ext.wicketDanger
            )
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = value,
                style = TabularStatStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                color = accent
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = ext.mutedText
            )
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalBatTrackColors.current.mutedText,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
