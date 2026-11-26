package com.example.ui.screens

import android.app.Activity
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.UserPreferences
import com.example.data.repository.MatchLiveBundle
import com.example.engine.*
import com.example.ui.components.*
import com.example.ui.theme.LocalBatTrackColors
import com.example.ui.theme.TabularStatStyle
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScoringScreen(
    viewModel: LiveScoringViewModel,
    prefs: UserPreferences,
    isWideScreen: Boolean,
    onBackToHome: () -> Unit,
    onOpenScoreboard: (String) -> Unit = {},
    onOpenScorecard: (String) -> Unit,
    onOpenSync: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val bundle by viewModel.bundle.collectAsStateWithLifecycle()
    val pendingSync by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val keypadMode by viewModel.keypadMode.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val endReasonBanner by viewModel.inningsEndBannerReason.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var showLeaveDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var wicketFlash by remember { mutableStateOf(false) }

    // Keep screen on during live scoring (PRD Section 10.6)
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ScoringEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.text)
                is ScoringEffect.ShowUndoSnackbar -> {
                    val res = snackbarHostState.showSnackbar(
                        message = "Undone: ${effect.label}",
                        actionLabel = "Redo",
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.redo(effect.voidedEvent)
                    }
                }
                ScoringEffect.WicketFlashHaptic -> {
                    if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    wicketFlash = true
                    delay(220)
                    wicketFlash = false
                }
                ScoringEffect.LightTapHaptic -> {
                    if (prefs.hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (prefs.soundEnabled) {
                        runCatching {
                            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 40)
                            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 40)
                            tg.release()
                        }
                    }
                }
            }
        }
    }

    BackHandler {
        showLeaveDialog = true
    }

    val b = bundle
    if (b == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val state = b.state
    val inn = state.currentInnings
    val ext = LocalBatTrackColors.current

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "${b.teamA?.shortCode ?: "A"} vs ${b.teamB?.shortCode ?: "B"}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { showLeaveDialog = true }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Leave scoring")
                    }
                },
                actions = {
                    SyncPill(pendingCount = pendingSync, onClick = onOpenSync)
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Match options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Live Scoreboard") },
                                leadingIcon = { Icon(Icons.Rounded.Scoreboard, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenScoreboard(b.match.id)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Scorecard & Charts") },
                                leadingIcon = { Icon(Icons.Rounded.Assessment, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenScorecard(b.match.id)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Change Bowler") },
                                leadingIcon = { Icon(Icons.Rounded.SportsBaseball, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.openSheet(ScoringSheet.BowlerPicker)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Ball History / Edit") },
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.openSheet(ScoringSheet.BallHistorySheet)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Penalty Runs") },
                                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.openSheet(ScoringSheet.PenaltySheet)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Revise Target") },
                                leadingIcon = { Icon(Icons.Rounded.EditCalendar, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.openSheet(ScoringSheet.TargetRevisionSheet)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("End Innings") },
                                leadingIcon = { Icon(Icons.Rounded.StopCircle, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.confirmEndInnings(EndReason.DECLARED)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSettings()
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(if (wicketFlash) ext.wicketDanger.copy(alpha = 0.25f) else MaterialTheme.colorScheme.background)
        ) {
            if (state.status == MatchStatus.COMPLETED || state.status == MatchStatus.ABANDONED) {
                MatchResultBannerView(
                    bundle = b,
                    onViewScorecard = { onOpenScorecard(b.match.id) },
                    onDone = onBackToHome
                )
            } else if (state.status == MatchStatus.INNINGS_BREAK || (inn != null && inn.status == InningsStatus.COMPLETED)) {
                InningsBreakBannerView(
                    bundle = b,
                    onStartSecondInnings = {
                        val target = (b.state.inningsList.firstOrNull()?.runs ?: 0) + 1
                        viewModel.openSheet(ScoringSheet.SecondInningsSetup(target))
                    },
                    onFinishMatch = { viewModel.openSheet(ScoringSheet.MatchResultConfirm) }
                )
            } else if (inn != null) {
                if (isWideScreen) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            ScoringStatusPane(
                                bundle = b,
                                inn = inn,
                                endReasonBanner = endReasonBanner,
                                onConfirmEndInnings = { viewModel.confirmEndInnings(it) },
                                onSwapStriker = { viewModel.swapStrike(it) },
                                onRetireBatter = { viewModel.openSheet(ScoringSheet.RetireConfirm(it)) },
                                onOpenBowlerSheet = { viewModel.openSheet(ScoringSheet.BowlerPicker) },
                                onOpenBatterSheet = { viewModel.openSheet(ScoringSheet.BatterArrival) }
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            ScoringKeypadPane(
                                keypadMode = keypadMode,
                                freeHitPending = inn.freeHitPending,
                                overComplete = inn.overComplete,
                                awaitingBatter = inn.awaitingBatterAtStrikerEnd != null,
                                largeKey = prefs.largeKeyMode,
                                oneHanded = prefs.oneHandedMode,
                                pendingSyncCount = pendingSync,
                                onRunTap = { r, forceAllRun -> viewModel.recordRunTap(r, forceAllRun) },
                                onArmExtra = { viewModel.armExtra(it) },
                                onCancelExtra = { viewModel.cancelExtra() },
                                onWicketTap = { viewModel.openSheet(ScoringSheet.Wicket) },
                                onSwapTap = {
                                    inn.nonStrikerId?.let { viewModel.swapStrike(it) }
                                },
                                onUndoTap = { viewModel.undoLast() },
                                onUndoLongPress = { viewModel.openSheet(ScoringSheet.BallHistorySheet) },
                                onMoreTap = { viewModel.openSheet(ScoringSheet.MoreActions) },
                                onBowlerPromptTap = { viewModel.openSheet(ScoringSheet.BowlerPicker) }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            ScoringStatusPane(
                                bundle = b,
                                inn = inn,
                                endReasonBanner = endReasonBanner,
                                onConfirmEndInnings = { viewModel.confirmEndInnings(it) },
                                onSwapStriker = { viewModel.swapStrike(it) },
                                onRetireBatter = { viewModel.openSheet(ScoringSheet.RetireConfirm(it)) },
                                onOpenBowlerSheet = { viewModel.openSheet(ScoringSheet.BowlerPicker) },
                                onOpenBatterSheet = { viewModel.openSheet(ScoringSheet.BatterArrival) }
                            )
                        }
                        ScoringKeypadPane(
                            keypadMode = keypadMode,
                            freeHitPending = inn.freeHitPending,
                            overComplete = inn.overComplete,
                            awaitingBatter = inn.awaitingBatterAtStrikerEnd != null,
                            largeKey = prefs.largeKeyMode,
                            oneHanded = prefs.oneHandedMode,
                            pendingSyncCount = pendingSync,
                            onRunTap = { r, forceAllRun -> viewModel.recordRunTap(r, forceAllRun) },
                            onArmExtra = { viewModel.armExtra(it) },
                            onCancelExtra = { viewModel.cancelExtra() },
                            onWicketTap = { viewModel.openSheet(ScoringSheet.Wicket) },
                            onSwapTap = {
                                inn.nonStrikerId?.let { viewModel.swapStrike(it) }
                            },
                            onUndoTap = { viewModel.undoLast() },
                            onUndoLongPress = { viewModel.openSheet(ScoringSheet.BallHistorySheet) },
                            onMoreTap = { viewModel.openSheet(ScoringSheet.MoreActions) },
                            onBowlerPromptTap = { viewModel.openSheet(ScoringSheet.BowlerPicker) }
                        )
                    }
                }
            }
        }
    }

    // Bottom Sheets & Dialogs (S09, S10, S11)
    ScoringSheetsHost(
        activeSheet = activeSheet,
        bundle = b,
        viewModel = viewModel
    )

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Leave scoring?") },
            text = { Text("Match stays live and saved locally in Room. You can resume anytime from Home.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveDialog = false
                        onBackToHome()
                    },
                    modifier = Modifier.testTag("leave_scoring_confirm")
                ) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) { Text("Stay") }
            }
        )
    }
}

@Composable
private fun ScoringStatusPane(
    bundle: MatchLiveBundle,
    inn: InningsState,
    endReasonBanner: EndReason?,
    onConfirmEndInnings: (EndReason) -> Unit,
    onSwapStriker: (String) -> Unit,
    onRetireBatter: (String) -> Unit,
    onOpenBowlerSheet: () -> Unit,
    onOpenBatterSheet: () -> Unit
) {
    val ext = LocalBatTrackColors.current
    val rules = bundle.rules
    val batTeam = if (inn.battingTeamId == bundle.teamA?.id) bundle.teamA else bundle.teamB

    ScoreHeader(
        teamCode = batTeam?.shortCode ?: "BAT",
        teamName = batTeam?.name ?: "Batting",
        runs = inn.runs,
        wickets = inn.wickets,
        oversText = inn.oversText(rules.ballsPerOver),
        crr = inn.currentRunRate(rules.ballsPerOver),
        targetRuns = inn.targetRuns,
        ballsRemaining = inn.ballsRemaining(rules),
        rrr = inn.requiredRunRate(rules),
        freeHitPending = inn.freeHitPending,
        inningsNo = inn.inningsNo
    )

    AnimatedVisibility(visible = endReasonBanner != null) {
        if (endReasonBanner != null) {
            Surface(
                color = ext.boundaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ext.boundaryAccent)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Innings End: ${endReasonBanner.name.replace('_', ' ')}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Confirm to close innings or undo last ball.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Button(
                        onClick = { onConfirmEndInnings(endReasonBanner) },
                        modifier = Modifier.testTag("confirm_innings_end_button")
                    ) {
                        Text("Confirm")
                    }
                }
            }
        }
    }

    // Batters Card
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("BATTER", style = MaterialTheme.typography.labelSmall, color = ext.mutedText, modifier = Modifier.weight(1f))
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
            val striker = inn.strikerId?.let { inn.batters[it] }
            val nonStriker = inn.nonStrikerId?.let { inn.batters[it] }
            if (striker != null) {
                BatterRow(
                    name = bundle.playersById[striker.playerId]?.fullName ?: "Striker",
                    batter = striker,
                    isStriker = true,
                    onTap = { /* already striker */ },
                    onLongPress = { onRetireBatter(striker.playerId) }
                )
            } else {
                OutlinedButton(
                    onClick = onOpenBatterSheet,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Select Next Striker") }
            }
            if (nonStriker != null) {
                BatterRow(
                    name = bundle.playersById[nonStriker.playerId]?.fullName ?: "Non-Striker",
                    batter = nonStriker,
                    isStriker = false,
                    onTap = { onSwapStriker(nonStriker.playerId) },
                    onLongPress = { onRetireBatter(nonStriker.playerId) }
                )
            } else if (inn.awaitingBatterAtStrikerEnd == false) {
                OutlinedButton(
                    onClick = onOpenBatterSheet,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Select Next Non-Striker") }
            }
        }
    }

    // Bowler Strip
    val bowler = inn.bowlerId?.let { inn.bowlers[it] }
    val bowlerName = inn.bowlerId?.let { bundle.playersById[it]?.fullName } ?: "Select Bowler"
    Surface(
        onClick = onOpenBowlerSheet,
        shape = RoundedCornerShape(10.dp),
        color = if (inn.bowlerId == null) ext.boundaryContainer else ext.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("bowler_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.SportsBaseball,
                    contentDescription = "Current bowler",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = bowlerName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            if (bowler != null) {
                Text(
                    text = "${bowler.oversText(rules.ballsPerOver)}-${bowler.maidens}-${bowler.runsConceded}-${bowler.wickets}  (Econ ${"%.1f".format(bowler.economy(rules.ballsPerOver))})",
                    style = TabularStatStyle.copy(fontSize = 13.sp),
                    color = ext.mutedText
                )
            } else {
                Text("Tap to choose", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    // This Over row
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "This over",
            style = MaterialTheme.typography.labelMedium,
            color = ext.mutedText,
            modifier = Modifier.padding(end = 8.dp)
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(inn.overBalls, key = { it.deliveryId }) { ball ->
                BallChip(ball = ball)
            }
            val legalSoFar = inn.overBalls.count { it.isLegal }
            val remainingSlots = (rules.ballsPerOver - legalSoFar).coerceAtLeast(0)
            items(remainingSlots) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                )
            }
        }
    }
}

@Composable
private fun ScoringKeypadPane(
    keypadMode: KeypadMode,
    freeHitPending: Boolean,
    overComplete: Boolean,
    awaitingBatter: Boolean,
    largeKey: Boolean,
    oneHanded: Boolean,
    pendingSyncCount: Int,
    onRunTap: (runs: Int, forceAllRun: Boolean) -> Unit,
    onArmExtra: (ExtraType) -> Unit,
    onCancelExtra: () -> Unit,
    onWicketTap: () -> Unit,
    onSwapTap: () -> Unit,
    onUndoTap: () -> Unit,
    onUndoLongPress: () -> Unit,
    onMoreTap: () -> Unit,
    onBowlerPromptTap: () -> Unit
) {
    val ext = LocalBatTrackColors.current
    val keyHeight = if (largeKey) 74.dp else 62.dp
    val armedType = (keypadMode as? KeypadMode.ExtraArmed)?.type

    Surface(
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (oneHanded) 36.dp else 10.dp,
                    end = 10.dp,
                    top = 10.dp,
                    bottom = 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (overComplete) {
                Button(
                    onClick = onBowlerPromptTap,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.boundaryAccent,
                        contentColor = Color(0xFF1F1600)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("over_complete_select_bowler"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.SportsBaseball, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Over Complete — Select Next Bowler", fontWeight = FontWeight.Bold)
                }
            }

            if (armedType != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${armedType.name} armed — tap runs (0–6) or WICKET",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.wicketDanger,
                            modifier = Modifier.clickable(onClick = onCancelExtra)
                        )
                    }
                }
            }

            // Row 1: 0, 1, 2, 3
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..3).forEach { r ->
                    ScoreKey(
                        label = "$r",
                        contentDesc = "$r runs, button",
                        testTag = "key_run_$r",
                        onClick = { onRunTap(r, false) },
                        height = keyHeight,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Row 2: 4, 6, Wd, Nb
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoreKey(
                    label = "4",
                    contentDesc = "Four runs, button",
                    testTag = "key_run_4",
                    onClick = { onRunTap(4, false) },
                    onLongClick = { onRunTap(4, true) },
                    containerColor = ext.boundaryContainer,
                    contentColor = Color(0xFF6B4200),
                    borderColor = ext.boundaryAccent,
                    height = keyHeight,
                    modifier = Modifier.weight(1f)
                )
                ScoreKey(
                    label = "6",
                    contentDesc = "Six runs, button",
                    testTag = "key_run_6",
                    onClick = { onRunTap(6, false) },
                    onLongClick = { onRunTap(6, true) },
                    containerColor = ext.boundaryContainer,
                    contentColor = Color(0xFF6B4200),
                    borderColor = ext.boundaryAccent,
                    height = keyHeight,
                    modifier = Modifier.weight(1f)
                )
                ScoreKey(
                    label = "Wd",
                    contentDesc = "Wide extra, button",
                    testTag = "key_extra_wd",
                    onClick = { onArmExtra(ExtraType.WIDE) },
                    containerColor = if (armedType == ExtraType.WIDE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (armedType == ExtraType.WIDE) Color.White else MaterialTheme.colorScheme.primary,
                    height = keyHeight,
                    isAccentText = true,
                    modifier = Modifier.weight(1f)
                )
                ScoreKey(
                    label = "Nb",
                    contentDesc = "No ball extra, button",
                    testTag = "key_extra_nb",
                    onClick = { onArmExtra(ExtraType.NOBALL) },
                    containerColor = if (armedType == ExtraType.NOBALL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (armedType == ExtraType.NOBALL) Color.White else MaterialTheme.colorScheme.primary,
                    height = keyHeight,
                    isAccentText = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Row 3: Bye, LB, 5/Pen, More
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoreKey(
                    label = "Bye",
                    contentDesc = "Bye extra, button",
                    testTag = "key_extra_bye",
                    onClick = { onArmExtra(ExtraType.BYE) },
                    containerColor = if (armedType == ExtraType.BYE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (armedType == ExtraType.BYE) Color.White else MaterialTheme.colorScheme.primary,
                    height = keyHeight,
                    isAccentText = true,
                    modifier = Modifier.weight(1f)
                )
                ScoreKey(
                    label = "LB",
                    contentDesc = "Leg bye extra, button",
                    testTag = "key_extra_lb",
                    onClick = { onArmExtra(ExtraType.LEGBYE) },
                    containerColor = if (armedType == ExtraType.LEGBYE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (armedType == ExtraType.LEGBYE) Color.White else MaterialTheme.colorScheme.primary,
                    height = keyHeight,
                    isAccentText = true,
                    modifier = Modifier.weight(1f)
                )
                ScoreKey(
                    label = "5/Pen",
                    contentDesc = "5 runs or penalty, button",
                    testTag = "key_extra_pen",
                    onClick = { onRunTap(5, true) },
                    onLongClick = { onArmExtra(ExtraType.PENALTY) },
                    height = keyHeight,
                    isAccentText = true,
                    modifier = Modifier.weight(1f)
                )
                ScoreKey(
                    label = "More",
                    contentDesc = "More scoring options, button",
                    testTag = "key_more",
                    onClick = onMoreTap,
                    height = keyHeight,
                    isAccentText = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Action Row: WICKET (2x), Swap, Undo
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoreKey(
                    label = if (freeHitPending) "RUN OUT" else "WICKET",
                    contentDesc = "Record wicket, button",
                    testTag = "key_wicket",
                    onClick = onWicketTap,
                    containerColor = ext.wicketDanger,
                    contentColor = Color.White,
                    borderColor = ext.wicketDanger,
                    height = 56.dp,
                    isAccentText = true,
                    modifier = Modifier.weight(2f)
                )
                ScoreKey(
                    label = "Swap",
                    contentDesc = "Swap striker and non-striker",
                    testTag = "key_swap",
                    onClick = onSwapTap,
                    height = 56.dp,
                    isAccentText = true,
                    modifier = Modifier.weight(1f)
                )
                ScoreKey(
                    label = "Undo",
                    contentDesc = "Undo last ball, long press for history",
                    testTag = "key_undo",
                    onClick = onUndoTap,
                    onLongClick = onUndoLongPress,
                    height = 56.dp,
                    isAccentText = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = if (pendingSyncCount > 0) "Offline-first Room • $pendingSyncCount events saved locally"
                else "All events committed to Room",
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun InningsBreakBannerView(
    bundle: MatchLiveBundle,
    onStartSecondInnings: () -> Unit,
    onFinishMatch: () -> Unit
) {
    val firstInn = bundle.state.inningsList.firstOrNull()
    val target = (firstInn?.runs ?: 0) + 1
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Rounded.SportsCricket,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text("Innings Break", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(8.dp))
        if (firstInn != null) {
            Text(
                text = "1st Innings: ${firstInn.runs}/${firstInn.wickets} (${firstInn.oversText(bundle.rules.ballsPerOver)} ov)",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Target to win: $target runs",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = LocalBatTrackColors.current.boundaryAccent
            )
        }
        Spacer(Modifier.height(24.dp))
        if (bundle.state.inningsList.size < 2) {
            Button(
                onClick = onStartSecondInnings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_second_innings_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Start 2nd Innings")
            }
        } else {
            Button(
                onClick = onFinishMatch,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("finish_match_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Confirm Match Result")
            }
        }
    }
}

@Composable
private fun MatchResultBannerView(
    bundle: MatchLiveBundle,
    onViewScorecard: () -> Unit,
    onDone: () -> Unit
) {
    val res = bundle.state.resultDraft
    val winner = listOfNotNull(bundle.teamA, bundle.teamB).firstOrNull { it.id == res?.winnerTeamId }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Rounded.EmojiEvents,
            contentDescription = null,
            tint = LocalBatTrackColors.current.boundaryAccent,
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text("Match Completed", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (winner != null) "${winner.name} — ${res?.summaryText ?: ""}" else res?.summaryText ?: "Completed",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onViewScorecard,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("View Full Scorecard & Charts")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Back to Home")
        }
    }
}
