package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerEntity
import com.example.engine.BatterState
import com.example.engine.DismissalType
import com.example.engine.FallOfWicket
import com.example.ui.theme.LocalBatTrackColors
import com.example.ui.theme.TabularStatStyle

/**
 * Reusable component displaying Fall of Wickets details for an innings,
 * including the wicket number, dismissed player's name, dismissal details,
 * total team score at the fall of wicket, and over number.
 */
@Composable
fun WicketSummary(
    fallOfWickets: List<FallOfWicket>,
    playersById: Map<String, PlayerEntity>,
    battersById: Map<String, BatterState> = emptyMap(),
    teamName: String? = null,
    inningsNo: Int? = null,
    onPlayerClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    val sortedWickets = fallOfWickets.sortedBy { it.wicketNo }
    val cardTag = if (inningsNo != null) "wicket_summary_card_inn_$inningsNo" else "wicket_summary_card"

    Card(
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsCricket,
                        contentDescription = "Fall of wickets",
                        tint = ext.wicketDanger,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (!teamName.isNullOrBlank()) "Fall of Wickets • $teamName" else "Fall of Wickets",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = ext.wicketContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${sortedWickets.size} wkt${if (sortedWickets.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.wicketDanger,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (sortedWickets.isEmpty()) {
                Text(
                    text = "No wickets fell in this innings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                    modifier = Modifier.testTag("wicket_summary_empty")
                )
            } else {
                sortedWickets.forEachIndexed { index, fow ->
                    val playerName = playersById[fow.playerId]?.fullName ?: fow.playerId
                    val batterState = battersById[fow.playerId]
                    val dismissalDetail = formatWicketDetail(batterState, playersById)
                    val rowTag = "wicket_summary_row_${inningsNo ?: 0}_${fow.wicketNo}"

                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .then(
                                if (onPlayerClick != null) {
                                    Modifier.clickable { onPlayerClick(fow.playerId) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 8.dp)
                            .testTag(rowTag),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = ext.wicketContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${fow.wicketNo}",
                                    style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                                    color = ext.wicketDanger
                                )
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playerName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("wicket_summary_player_${inningsNo ?: 0}_${fow.wicketNo}")
                            )
                            if (dismissalDetail != null) {
                                Text(
                                    text = dismissalDetail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${fow.score}-${fow.wicketNo}",
                                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold),
                                color = ext.wicketDanger,
                                modifier = Modifier.testTag("wicket_summary_score_${inningsNo ?: 0}_${fow.wicketNo}")
                            )
                            Text(
                                text = "${fow.overText} ov",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.mutedText
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatWicketDetail(
    batter: BatterState?,
    playersById: Map<String, PlayerEntity>
): String? {
    if (batter == null) return null
    val bowler = batter.dismissedByBowlerId?.let { playersById[it]?.fullName?.substringBefore(' ') }
    val fielder = batter.fielderId?.let { playersById[it]?.fullName?.substringBefore(' ') }
    val howOut = when (batter.dismissalType) {
        DismissalType.CAUGHT -> "c ${fielder ?: "sub"} b ${bowler ?: "bowler"}"
        DismissalType.BOWLED -> "b ${bowler ?: "bowler"}"
        DismissalType.LBW -> "lbw b ${bowler ?: "bowler"}"
        DismissalType.STUMPED -> "st ${fielder ?: "wk"} b ${bowler ?: "bowler"}"
        DismissalType.RUN_OUT -> "run out (${fielder ?: "sub"})"
        null -> null
        else -> batter.dismissalType.label
    }
    val scorePart = "${batter.runs} (${batter.balls}b)"
    return if (howOut != null) "$howOut • $scorePart" else scorePart
}
