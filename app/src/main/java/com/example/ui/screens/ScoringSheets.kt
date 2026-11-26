package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.EventSerializer
import com.example.data.repository.MatchLiveBundle
import com.example.engine.*
import com.example.ui.theme.LocalBatTrackColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScoringSheetsHost(
    activeSheet: ScoringSheet?,
    bundle: MatchLiveBundle,
    viewModel: LiveScoringViewModel
) {
    if (activeSheet == null) return
    val inn = bundle.state.currentInnings

    ModalBottomSheet(
        onDismissRequest = { viewModel.dismissSheet() }
    ) {
        when (activeSheet) {
            ScoringSheet.Wicket -> if (inn != null) {
                WicketBottomSheetContent(
                    bundle = bundle,
                    inn = inn,
                    availableBatters = viewModel.availableNextBatters(bundle),
                    fielders = viewModel.bowlingTeamSquad(bundle),
                    onConfirm = { type, outId, fielderId, runs, extra, nextId, nextOnStrike ->
                        viewModel.confirmWicket(type, outId, fielderId, runs, extra, nextId, nextOnStrike)
                    },
                    onCancel = { viewModel.dismissSheet() }
                )
            }

            ScoringSheet.BowlerPicker -> if (inn != null) {
                BowlerPickerSheetContent(
                    bundle = bundle,
                    inn = inn,
                    squad = viewModel.bowlingTeamSquad(bundle),
                    onSelect = { viewModel.selectBowler(it) },
                    onDecideLater = { viewModel.dismissSheet() }
                )
            }

            ScoringSheet.BatterArrival -> if (inn != null) {
                BatterArrivalSheetContent(
                    available = viewModel.availableNextBatters(bundle),
                    atStrikerEnd = inn.awaitingBatterAtStrikerEnd ?: true,
                    onSelect = { pid ->
                        viewModel.selectArrivingBatter(pid, inn.awaitingBatterAtStrikerEnd ?: true)
                    }
                )
            }

            ScoringSheet.MoreActions -> {
                MoreActionsSheetContent(
                    onTagShotZone = {
                        val lastId = inn?.deliveries?.lastOrNull()?.id
                        if (lastId != null) viewModel.openSheet(ScoringSheet.ShotZonePrompt(lastId))
                    },
                    onEndOverEarly = { viewModel.endOverEarly("Bowler injured / early end") },
                    onPenalty = { viewModel.openSheet(ScoringSheet.PenaltySheet) },
                    onTargetRevision = { viewModel.openSheet(ScoringSheet.TargetRevisionSheet) },
                    onBallHistory = { viewModel.openSheet(ScoringSheet.BallHistorySheet) },
                    onEndInnings = { viewModel.confirmEndInnings(EndReason.DECLARED) }
                )
            }

            ScoringSheet.PenaltySheet -> {
                var runsText by remember { mutableStateOf("5") }
                var toBatting by remember { mutableStateOf(true) }
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Award Penalty Runs", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = runsText,
                        onValueChange = { runsText = it.filter { c -> c.isDigit() } },
                        label = { Text("Runs") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = toBatting, onClick = { toBatting = true }, label = { Text("Batting Side") })
                        FilterChip(selected = !toBatting, onClick = { toBatting = false }, label = { Text("Fielding Side") })
                    }
                    Button(
                        onClick = { viewModel.addPenaltyRuns(runsText.toIntOrNull() ?: 5, toBatting) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Apply Penalty") }
                }
            }

            ScoringSheet.TargetRevisionSheet -> {
                var targetText by remember { mutableStateOf((inn?.targetRuns ?: 100).toString()) }
                var oversText by remember { mutableStateOf((inn?.revisedOvers ?: bundle.rules.oversPerInnings).toString()) }
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Revise Target / Overs", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter { c -> c.isDigit() } },
                        label = { Text("Revised Target") }
                    )
                    OutlinedTextField(
                        value = oversText,
                        onValueChange = { oversText = it.filter { c -> c.isDigit() } },
                        label = { Text("Revised Overs") }
                    )
                    Button(
                        onClick = {
                            viewModel.reviseTarget(
                                newTarget = targetText.toIntOrNull() ?: 100,
                                newOvers = oversText.toIntOrNull(),
                                reason = "Manual revision"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Revision") }
                }
            }

            ScoringSheet.BallHistorySheet -> {
                BallHistoryEditorSheet(
                    bundle = bundle,
                    onEditDelivery = { eventId, runs, extra, extraRuns, isBnd ->
                        viewModel.editHistoricalDelivery(eventId, runs, extra, extraRuns, isBnd)
                    }
                )
            }

            is ScoringSheet.RetireConfirm -> {
                val nextBatters = viewModel.availableNextBatters(bundle)
                var nextId by remember { mutableStateOf(nextBatters.firstOrNull()?.id) }
                var kind by remember { mutableStateOf(RetiredKind.HURT) }
                val pName = bundle.playersById[activeSheet.playerId]?.fullName ?: "Batter"
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Retire $pName", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = kind == RetiredKind.HURT, onClick = { kind = RetiredKind.HURT }, label = { Text("Retired Hurt") })
                        FilterChip(selected = kind == RetiredKind.OUT, onClick = { kind = RetiredKind.OUT }, label = { Text("Retired Out") })
                    }
                    if (nextBatters.isNotEmpty()) {
                        Text("Next Batter", style = MaterialTheme.typography.titleSmall)
                        nextBatters.take(4).forEach { p ->
                            FilterChip(
                                selected = nextId == p.id,
                                onClick = { nextId = p.id },
                                label = { Text(p.fullName) }
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.retireBatter(activeSheet.playerId, kind, nextId) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Confirm Retire") }
                }
            }

            is ScoringSheet.SecondInningsSetup -> {
                val firstInn = bundle.state.inningsList.firstOrNull() ?: return@ModalBottomSheet
                val batSquadIds = if (firstInn.bowlingTeamId == bundle.teamA?.id) bundle.teamAPlayerIds else bundle.teamBPlayerIds
                val bowlSquadIds = if (firstInn.battingTeamId == bundle.teamA?.id) bundle.teamAPlayerIds else bundle.teamBPlayerIds
                val batPlayers = batSquadIds.mapNotNull { bundle.playersById[it] }
                val bowlPlayers = bowlSquadIds.mapNotNull { bundle.playersById[it] }

                var sId by remember { mutableStateOf(batPlayers.getOrNull(0)?.id) }
                var nsId by remember { mutableStateOf(batPlayers.getOrNull(1)?.id) }
                var bwId by remember { mutableStateOf(bowlPlayers.lastOrNull()?.id) }

                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Start 2nd Innings (Target ${activeSheet.suggestedTarget})", style = MaterialTheme.typography.titleLarge)
                    Text("Striker", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        batPlayers.forEach { p ->
                            FilterChip(selected = sId == p.id, onClick = { if (p.id != nsId) sId = p.id }, label = { Text(p.fullName) })
                        }
                    }
                    Text("Non-Striker", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        batPlayers.forEach { p ->
                            FilterChip(selected = nsId == p.id, onClick = { if (p.id != sId) nsId = p.id }, label = { Text(p.fullName) })
                        }
                    }
                    Text("Opening Bowler", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        bowlPlayers.forEach { p ->
                            FilterChip(selected = bwId == p.id, onClick = { bwId = p.id }, label = { Text(p.fullName) })
                        }
                    }
                    Button(
                        enabled = sId != null && nsId != null && sId != nsId && bwId != null,
                        onClick = { viewModel.startSecondInnings(sId!!, nsId!!, bwId!!) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_start_2nd_innings")
                    ) { Text("Start 2nd Innings") }
                }
            }

            ScoringSheet.MatchResultConfirm -> {
                val allPlayers = (bundle.teamAPlayerIds + bundle.teamBPlayerIds).mapNotNull { bundle.playersById[it] }
                var potmId by remember { mutableStateOf(allPlayers.firstOrNull()?.id) }
                val draft = bundle.state.resultDraft
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Confirm Match Result", style = MaterialTheme.typography.titleLarge)
                    Text(draft?.summaryText ?: "Confirm result", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text("Player of the Match", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        allPlayers.take(8).forEach { p ->
                            FilterChip(selected = potmId == p.id, onClick = { potmId = p.id }, label = { Text(p.fullName) })
                        }
                    }
                    Button(
                        onClick = { viewModel.confirmMatchResult(potmId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_match_result_button")
                    ) { Text("Save Final Result") }
                }
            }

            is ScoringSheet.ShotZonePrompt -> {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Tag Shot Direction (Optional)", style = MaterialTheme.typography.titleLarge)
                    com.example.ui.components.ScoringZoneSelector(
                        selectedZone = inn?.deliveries?.lastOrNull()?.shotZone,
                        onSelect = { zone -> viewModel.setLastDeliveryShotZone(zone) }
                    )
                    TextButton(onClick = { viewModel.dismissSheet() }, modifier = Modifier.align(Alignment.End)) {
                        Text("Skip")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WicketBottomSheetContent(
    bundle: MatchLiveBundle,
    inn: InningsState,
    availableBatters: List<com.example.data.local.PlayerEntity>,
    fielders: List<com.example.data.local.PlayerEntity>,
    onConfirm: (DismissalType, String?, String?, Int, ExtraType?, String?, Boolean?) -> Unit,
    onCancel: () -> Unit
) {
    val allowedTypes = remember(inn.freeHitPending) {
        if (inn.freeHitPending) {
            listOf(DismissalType.RUN_OUT, DismissalType.OBSTRUCTING, DismissalType.HIT_BALL_TWICE)
        } else {
            listOf(
                DismissalType.BOWLED,
                DismissalType.CAUGHT,
                DismissalType.LBW,
                DismissalType.RUN_OUT,
                DismissalType.STUMPED,
                DismissalType.HIT_WICKET,
                DismissalType.OBSTRUCTING
            )
        }
    }

    var selectedType by remember { mutableStateOf(allowedTypes.first()) }
    var outPlayerId by remember { mutableStateOf(inn.strikerId) }
    var fielderId by remember { mutableStateOf<String?>(null) }
    var runsCompleted by remember { mutableIntStateOf(0) }
    var nextBatterId by remember { mutableStateOf(availableBatters.firstOrNull()?.id) }
    var nextAtStrikerEnd by remember { mutableStateOf(true) }

    val needsAllOut = inn.wickets + 1 >= bundle.rules.maxWickets

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (inn.freeHitPending) "Wicket on Free Hit" else "Record Wicket",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = LocalBatTrackColors.current.wicketDanger
        )

        Text("Dismissal Type", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            allowedTypes.forEach { t ->
                FilterChip(
                    selected = selectedType == t,
                    onClick = { selectedType = t },
                    label = { Text(t.label) },
                    modifier = Modifier.testTag("wicket_type_${t.name.lowercase()}")
                )
            }
        }

        if (selectedType == DismissalType.RUN_OUT) {
            Text("Which Batter is Out?", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                inn.strikerId?.let { sid ->
                    FilterChip(
                        selected = outPlayerId == sid,
                        onClick = { outPlayerId = sid },
                        label = { Text(bundle.playersById[sid]?.fullName ?: "Striker") }
                    )
                }
                inn.nonStrikerId?.let { nsid ->
                    FilterChip(
                        selected = outPlayerId == nsid,
                        onClick = { outPlayerId = nsid },
                        label = { Text(bundle.playersById[nsid]?.fullName ?: "Non-Striker") }
                    )
                }
            }
            Text("Runs Completed Before Out", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..3).forEach { r ->
                    FilterChip(selected = runsCompleted == r, onClick = { runsCompleted = r }, label = { Text("$r") })
                }
            }
        }

        if (selectedType == DismissalType.CAUGHT || selectedType == DismissalType.RUN_OUT || selectedType == DismissalType.STUMPED) {
            Text("Fielder / Keeper (Optional)", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = fielderId == null, onClick = { fielderId = null }, label = { Text("Unknown / Sub") })
                fielders.take(6).forEach { f ->
                    FilterChip(selected = fielderId == f.id, onClick = { fielderId = f.id }, label = { Text(f.fullName.substringBefore(' ')) })
                }
            }
        }

        if (!needsAllOut && availableBatters.isNotEmpty()) {
            Text("Next Batter", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                availableBatters.forEach { b ->
                    FilterChip(
                        selected = nextBatterId == b.id,
                        onClick = { nextBatterId = b.id },
                        label = { Text(b.fullName) }
                    )
                }
            }

            if (selectedType == DismissalType.CAUGHT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("New batter faces next ball?", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = nextAtStrikerEnd, onCheckedChange = { nextAtStrikerEnd = it })
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    onConfirm(
                        selectedType,
                        if (selectedType == DismissalType.RUN_OUT) outPlayerId else inn.strikerId,
                        fielderId,
                        runsCompleted,
                        null,
                        if (needsAllOut) null else nextBatterId,
                        if (selectedType == DismissalType.CAUGHT) nextAtStrikerEnd else null
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalBatTrackColors.current.wicketDanger,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(2f)
                    .testTag("confirm_wicket_button")
            ) {
                Text("Confirm Wicket")
            }
        }
    }
}

@Composable
private fun BowlerPickerSheetContent(
    bundle: MatchLiveBundle,
    inn: InningsState,
    squad: List<com.example.data.local.PlayerEntity>,
    onSelect: (String) -> Unit,
    onDecideLater: () -> Unit
) {
    val maxOvers = bundle.rules.maxOversPerBowler
    val bpo = bundle.rules.ballsPerOver
    Column(modifier = Modifier.padding(20.dp)) {
        Text("Select Next Bowler", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(squad, key = { it.id }) { player ->
                val bowlerState = inn.bowlers[player.id]
                val legalBalls = bowlerState?.legalBalls ?: 0
                val overQuotaHit = maxOvers != null && legalBalls >= maxOvers * bpo
                val isConsecutive = inn.lastBowlerId == player.id && inn.overComplete
                val enabled = !overQuotaHit && !isConsecutive

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (enabled) LocalBatTrackColors.current.cardSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = enabled) { onSelect(player.id) }
                        .testTag("bowler_option_${player.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = player.fullName,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (enabled) MaterialTheme.colorScheme.onSurface else LocalBatTrackColors.current.mutedText
                            )
                            val reason = when {
                                isConsecutive -> "Bowled previous over"
                                overQuotaHit -> "Max quota ($maxOvers ov) reached"
                                else -> player.primaryRole
                            }
                            Text(reason, style = MaterialTheme.typography.labelSmall, color = LocalBatTrackColors.current.mutedText)
                        }
                        Text(
                            text = "${OversFormatter.format(legalBalls, bpo)}-${bowlerState?.runsConceded ?: 0}-${bowlerState?.wickets ?: 0}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onDecideLater, modifier = Modifier.align(Alignment.End)) {
            Text("Decide later")
        }
    }
}

@Composable
private fun BatterArrivalSheetContent(
    available: List<com.example.data.local.PlayerEntity>,
    atStrikerEnd: Boolean,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.padding(20.dp)) {
        Text(
            text = if (atStrikerEnd) "Select Next Striker" else "Select Next Non-Striker",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(available, key = { it.id }) { p ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(p.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(p.fullName, style = MaterialTheme.typography.titleSmall)
                        Text(p.primaryRole, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreActionsSheetContent(
    onTagShotZone: () -> Unit,
    onEndOverEarly: () -> Unit,
    onPenalty: () -> Unit,
    onTargetRevision: () -> Unit,
    onBallHistory: () -> Unit,
    onEndInnings: () -> Unit
) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Match Actions", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        OutlinedButton(onClick = onTagShotZone, modifier = Modifier.fillMaxWidth()) { Text("Tag Last Shot Zone (Wagon Wheel)") }
        OutlinedButton(onClick = onBallHistory, modifier = Modifier.fillMaxWidth()) { Text("Edit Past Ball / History") }
        OutlinedButton(onClick = onPenalty, modifier = Modifier.fillMaxWidth()) { Text("Award Penalty Runs") }
        OutlinedButton(onClick = onTargetRevision, modifier = Modifier.fillMaxWidth()) { Text("Revise Target / Overs") }
        OutlinedButton(onClick = onEndOverEarly, modifier = Modifier.fillMaxWidth()) { Text("End Over Early (Injury)") }
        Button(
            onClick = onEndInnings,
            colors = ButtonDefaults.buttonColors(containerColor = LocalBatTrackColors.current.wicketDanger),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Declare / End Current Innings") }
    }
}

@Composable
private fun BallHistoryEditorSheet(
    bundle: MatchLiveBundle,
    onEditDelivery: (eventId: String, runs: Int, extra: ExtraType?, extraRuns: Int, isBoundary: Boolean) -> Unit
) {
    val activeDeliveries = remember(bundle.events) {
        val voidedIds = bundle.events.mapNotNull {
            (EventSerializer.fromJson(it.payload) as? EventVoided)?.targetEventId
        }.toSet()
        bundle.events
            .filter { it.type == "DELIVERY" && it.id !in voidedIds }
            .map { it to (EventSerializer.fromJson(it.payload) as Delivery) }
            .reversed()
    }
    var editingPair by remember { mutableStateOf<Pair<String, Delivery>?>(null) }

    Column(modifier = Modifier.padding(20.dp)) {
        Text("Ball History (Tap to Edit)", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(10.dp))
        if (editingPair == null) {
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(activeDeliveries, key = { it.first.id }) { (entity, d) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingPair = entity.id to d }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Seq #${entity.seq} • ${d.batRuns} bat${if (d.extra != null) " + ${d.extra.name}(${d.extraRuns})" else ""}${if (d.wicket != null) " • W" else ""}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ball", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        } else {
            val (evId, d) = editingPair!!
            var runs by remember { mutableIntStateOf(d.batRuns) }
            var isBoundary by remember { mutableStateOf(d.isBoundary) }
            Text("Edit Seq #${d.seq}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 1, 2, 3, 4, 6).forEach { r ->
                    FilterChip(
                        selected = runs == r,
                        onClick = {
                            runs = r
                            isBoundary = (r == 4 || r == 6)
                        },
                        label = { Text("$r") }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editingPair = null }, modifier = Modifier.weight(1f)) { Text("Back") }
                Button(
                    onClick = {
                        onEditDelivery(evId, runs, d.extra, d.extraRuns, isBoundary)
                        editingPair = null
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Save & Replay") }
            }
        }
    }
}
