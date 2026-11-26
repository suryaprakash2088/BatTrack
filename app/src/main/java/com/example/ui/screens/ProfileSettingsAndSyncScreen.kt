package com.example.ui.screens

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.export.ExportFormat
import com.example.data.export.MatchFileExporter
import com.example.data.local.RuleSetEntity
import com.example.data.local.toDomain
import com.example.data.preferences.AppColorPalette
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.repository.BatTrackRepository
import com.example.data.sync.MatchSyncWorker
import com.example.data.sync.SyncScheduler
import com.example.engine.RuleSet
import com.example.ui.theme.LocalBatTrackColors
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileAndSettingsScreen(
    prefs: UserPreferences,
    appPreferences: AppPreferences,
    pendingSyncCount: Int,
    onOpenRules: () -> Unit,
    onOpenSync: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ext = LocalBatTrackColors.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile & Settings", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // User Identity Card
            Surface(
                color = ext.scoreboardBackground,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = prefs.displayName.take(2).uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prefs.displayName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        Text(
                            text = if (prefs.isGuest) "Guest Viewer (Read-only)" else "Active Scorer • ${prefs.phoneOrEmail.ifBlank { "Local Profile" }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF9BE7CE)
                        )
                    }
                    OutlinedButton(
                        onClick = onSwitchAccount,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text(if (prefs.isGuest) "Sign In" else "Switch")
                    }
                }
            }

            // Quick Links
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column {
                    ListItem(
                        headlineContent = { Text("Sync & Offline Backup") },
                        supportingContent = { Text("$pendingSyncCount pending events • Export JSON / Integrity check") },
                        leadingContent = { Icon(Icons.Rounded.CloudSync, contentDescription = null) },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                        modifier = Modifier
                            .clickable(onClick = onOpenSync)
                            .testTag("settings_open_sync"),
                        tonalElevation = 0.dp
                    )
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        OutlinedButton(onClick = onOpenSync, modifier = Modifier.weight(1f)) { Text("Open Sync & Backup") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = onOpenRules, modifier = Modifier.weight(1f)) { Text("Rule Sets") }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }

            // Scoring Accessibility & Keypad Preferences
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Scoring Keypad & Feedback", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    SettingSwitchRow(
                        title = "Large-Key Mode",
                        subtitle = "Increases keypad height to 74 dp for easier tapping",
                        checked = prefs.largeKeyMode,
                        onCheckedChange = { scope.launch { appPreferences.setLargeKeyMode(it) } }
                    )
                    SettingSwitchRow(
                        title = "One-Handed Layout",
                        subtitle = "Shifts keypad padding right for thumb reach",
                        checked = prefs.oneHandedMode,
                        onCheckedChange = { scope.launch { appPreferences.setOneHandedMode(it) } }
                    )
                    SettingSwitchRow(
                        title = "Haptic Feedback",
                        subtitle = "Vibrate on deliveries and strong pulse on wickets",
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = { scope.launch { appPreferences.setHaptics(it) } }
                    )
                    SettingSwitchRow(
                        title = "Audio Tap Cue",
                        subtitle = "Subtle confirmation tone per ball",
                        checked = prefs.soundEnabled,
                        onCheckedChange = { scope.launch { appPreferences.setSound(it) } }
                    )
                    SettingSwitchRow(
                        title = "Live Viewer Data Saver",
                        subtitle = "Coalesce updates for low-bandwidth grounds",
                        checked = prefs.dataSaver,
                        onCheckedChange = { scope.launch { appPreferences.setDataSaver(it) } }
                    )
                }
            }

            // Appearance, Dynamic Colors & Language
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Theme & Dynamic Colors", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { scope.launch { appPreferences.updateTheme(mode) } },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingSwitchRow(
                            title = "Material You Dynamic Colors",
                            subtitle = "Use device wallpaper palette (Android 12+)",
                            checked = prefs.dynamicColorEnabled,
                            onCheckedChange = { scope.launch { appPreferences.setDynamicColor(it) } }
                        )
                    }

                    Text(
                        text = if (prefs.dynamicColorEnabled) "Custom Accent Palettes (tap to switch from system colors)"
                        else "Accent Color Theme",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.mutedText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppColorPalette.entries.forEach { palette ->
                            val selected = !prefs.dynamicColorEnabled && prefs.colorPalette == palette
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { scope.launch { appPreferences.updateColorPalette(palette) } }
                                    .padding(vertical = 6.dp)
                                    .testTag("palette_${palette.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(palette.previewHex))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.6f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "${palette.label} selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = palette.label.substringBefore(' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    Text("Language", style = MaterialTheme.typography.labelMedium, color = ext.mutedText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.languageCode == "en",
                            onClick = { scope.launch { appPreferences.setLanguage("en") } },
                            label = { Text("English") }
                        )
                        FilterChip(
                            selected = prefs.languageCode == "hi",
                            onClick = { scope.launch { appPreferences.setLanguage("hi") } },
                            label = { Text("हिन्दी (Hindi)") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = LocalBatTrackColors.current.mutedText)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleSetsEditorScreen(
    repository: BatTrackRepository,
    onBack: () -> Unit
) {
    val ruleSets by repository.observeRuleSets().collectAsStateWithLifecycle(emptyList())
    var showCreate by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ext = LocalBatTrackColors.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Rule Sets") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New rule set")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(ruleSets, key = { it.id }) { rs ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(rs.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            if (rs.isSystemPreset) {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                                    Text("PRESET", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                        Text(
                            text = "${rs.oversPerInnings} overs • ${rs.ballsPerOver} balls/over • ${rs.playersPerSide} players",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Max ${rs.maxOversPerBowler ?: "∞"} ov/bowler • Free hit: ${if (rs.freeHitOnNoball) "On" else "Off"} • Last man: ${if (rs.lastManBatting) "On" else "Off"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("Club 12") }
        var overs by remember { mutableStateOf("12") }
        var bpo by remember { mutableStateOf("6") }
        var players by remember { mutableStateOf("11") }
        var maxBowler by remember { mutableStateOf("3") }
        var freeHit by remember { mutableStateOf(true) }
        var lastMan by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Custom Rule Set") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Format Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = overs, onValueChange = { overs = it.filter { c -> c.isDigit() } }, label = { Text("Overs") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = bpo, onValueChange = { bpo = it.filter { c -> c.isDigit() } }, label = { Text("Balls/Ov") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = players, onValueChange = { players = it.filter { c -> c.isDigit() } }, label = { Text("Players") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxBowler, onValueChange = { maxBowler = it.filter { c -> c.isDigit() } }, label = { Text("Max Ov/Bwl") }, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Free hit on No-ball")
                        Switch(checked = freeHit, onCheckedChange = { freeHit = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Last man batting")
                        Switch(checked = lastMan, onCheckedChange = { lastMan = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            repository.saveRuleSet(
                                RuleSet(
                                    id = "rule_${UUID.randomUUID().toString().take(8)}",
                                    name = name.trim(),
                                    oversPerInnings = (overs.toIntOrNull() ?: 12).coerceIn(1, 50),
                                    ballsPerOver = (bpo.toIntOrNull() ?: 6).coerceIn(1, 10),
                                    playersPerSide = (players.toIntOrNull() ?: 11).coerceIn(2, 15),
                                    maxOversPerBowler = maxBowler.toIntOrNull(),
                                    freeHitOnNoball = freeHit,
                                    lastManBatting = lastMan
                                )
                            )
                            showCreate = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncAndBackupScreen(
    repository: BatTrackRepository,
    onBack: () -> Unit,
    syncScheduler: SyncScheduler? = null
) {
    val pendingCount by repository.observePendingEventCount().collectAsStateWithLifecycle(0)
    val syncState by repository.observeSyncState().collectAsStateWithLifecycle(emptyList())
    val matches by repository.observeMatchSummaries().collectAsStateWithLifecycle(emptyList())
    var integrityStatus by remember { mutableStateOf<String?>(null) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val ext = LocalBatTrackColors.current

    val scheduler = remember(context, syncScheduler) {
        syncScheduler ?: SyncScheduler(context.applicationContext)
    }
    val workManager = remember(context) {
        runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull()
    }
    val workInfos by remember(workManager, scheduler) {
        workManager?.let { scheduler.observeImmediateSyncWorkInfo(it) } ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())

    val lastSyncMs = syncState.firstOrNull { it.key == MatchSyncWorker.KEY_LAST_SYNC_AT }?.value?.toLongOrNull()
    val lastSyncFormatted = lastSyncMs?.let {
        SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault()).format(Date(it))
    } ?: "Local Room active (offline-first)"
    val workerStatus = syncState.firstOrNull { it.key == MatchSyncWorker.KEY_SYNC_WORKER_STATUS }?.value
    val latestWorkState = workInfos.firstOrNull()?.state

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sync & Offline Backup") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Room Event Ledger Status", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text("Pending events in queue: $pendingCount", style = MaterialTheme.typography.bodyLarge)
                    Text("Last checkpoint: $lastSyncFormatted", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                val count = repository.confirmSyncLocalCheckpoint()
                                feedbackMsg = "Checkpoint confirmed ($count events marked synced)."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("sync_now_button")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sync Checkpoint Now")
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("workmanager_sync_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("WorkManager Background Sync", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = latestWorkState?.name ?: workerStatus ?: "QUEUED_OFFLINE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "Network constraint: Connected • Periodic 15m + immediate on match event",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.mutedText
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Cloud Firestore sync requires Firebase setup (declined). Pending Room events remain safely stored locally until Firebase is configured.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (workManager != null) {
                                scheduler.enqueueImmediateSync(workManager)
                                feedbackMsg = "WorkManager background sync scheduled (runs when connected)."
                            } else {
                                feedbackMsg = "WorkManager is unavailable in this test environment."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("schedule_worker_sync_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Run WorkManager Cloud Sync")
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = ext.cardSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("offline_backup_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Database Integrity & Offline File Export", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                integrityStatus = repository.checkDatabaseIntegrity()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Run SQLite PRAGMA integrity_check")
                    }
                    integrityStatus?.let {
                        Text("Integrity result: $it", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }

                    HorizontalDivider()
                    Text(
                        text = "Back up or move match records offline without cloud services",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.mutedText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val json = repository.buildAllMatchesExportJson(onlyCompleted = false)
                                    val exported = MatchFileExporter.exportAndShare(
                                        context = context,
                                        baseFileName = "battrack_all_matches_backup",
                                        format = ExportFormat.JSON,
                                        content = json,
                                        subject = "BatTrack Full Offline Backup (JSON)",
                                        chooserTitle = "Share Full JSON Backup"
                                    )
                                    feedbackMsg = "Exported ${exported.fileName} for sharing."
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_all_json_button")
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("All JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val csv = repository.buildAllMatchesExportCsv(onlyCompleted = false)
                                    val exported = MatchFileExporter.exportAndShare(
                                        context = context,
                                        baseFileName = "battrack_all_matches_summary",
                                        format = ExportFormat.CSV,
                                        content = csv,
                                        subject = "BatTrack All Matches Summary (CSV)",
                                        chooserTitle = "Share Matches CSV"
                                    )
                                    feedbackMsg = "Exported ${exported.fileName} for sharing."
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_all_csv_button")
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("All CSV")
                        }
                    }

                    HorizontalDivider()
                    Text("Export Individual Match File (CSV / JSON)", style = MaterialTheme.typography.titleSmall)
                    matches.take(5).forEach { summary ->
                        val title = "${summary.teamA?.shortCode ?: "A"} vs ${summary.teamB?.shortCode ?: "B"}"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                Text(summary.match.status, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val bundle = repository.observeMatchBundle(summary.match.id).firstOrNull()
                                        val csv = if (bundle != null) {
                                            repository.buildScorecardCsv(bundle)
                                        } else {
                                            repository.buildAllMatchesExportCsv(onlyCompleted = false)
                                        }
                                        val exported = MatchFileExporter.exportAndShare(
                                            context = context,
                                            baseFileName = "scorecard_${title}_${summary.match.id}",
                                            format = ExportFormat.CSV,
                                            content = csv,
                                            subject = "BatTrack Match CSV: $title",
                                            chooserTitle = "Share Match CSV"
                                        )
                                        feedbackMsg = "Exported ${exported.fileName} for sharing."
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("export_match_csv_${summary.match.id}")
                            ) {
                                Text("CSV")
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val json = repository.buildMatchExportJson(summary.match.id)
                                        val exported = MatchFileExporter.exportAndShare(
                                            context = context,
                                            baseFileName = "match_${title}_${summary.match.id}",
                                            format = ExportFormat.JSON,
                                            content = json,
                                            subject = "BatTrack Match JSON: $title",
                                            chooserTitle = "Share Match JSON"
                                        )
                                        feedbackMsg = "Exported ${exported.fileName} for sharing."
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("export_match_json_${summary.match.id}")
                            ) {
                                Text("JSON")
                            }
                        }
                    }
                }
            }

            feedbackMsg?.let {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(it, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
