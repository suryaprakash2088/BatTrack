package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import com.example.data.repository.BatTrackRepository
import com.example.ui.components.EmptyState
import com.example.ui.components.MatchSummaryCard
import com.example.ui.theme.LocalBatTrackColors
import com.example.ui.theme.TabularStatStyle
import kotlinx.coroutines.launch

private enum class CompletedFilter(val label: String) {
    ALL("All"),
    WINS("Decided"),
    TIES("Tied / Other")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompletedMatchesScreen(
    repository: BatTrackRepository,
    onBack: () -> Unit,
    onOpenMatchDetail: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CompletedFilter.ALL) }
    var showExportDialog by remember { mutableStateOf(false) }

    val allCompletedMatches by repository.observeCompletedMatchSummaries()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val searchedMatches by remember(query) { repository.searchCompletedMatchSummaries(query) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = LocalBatTrackColors.current

    val filtered = remember(searchedMatches, filter) {
        when (filter) {
            CompletedFilter.ALL -> searchedMatches
            CompletedFilter.WINS -> searchedMatches.filter { it.result?.resultType == "WIN" }
            CompletedFilter.TIES -> searchedMatches.filter { it.result?.resultType != "WIN" }
        }
    }

    val highestScore = remember(allCompletedMatches) {
        allCompletedMatches.flatMap { it.innings }.maxOfOrNull { it.runs } ?: 0
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Completed Matches",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${allCompletedMatches.size} historical matches from Room",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.mutedText
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("completed_matches_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (allCompletedMatches.isNotEmpty()) {
                        IconButton(
                            onClick = { showExportDialog = true },
                            modifier = Modifier.testTag("completed_matches_export_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.IosShare,
                                contentDescription = stringResource(R.string.export_completed_matches)
                            )
                        }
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
            if (allCompletedMatches.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HistoricalStatChip(
                        label = "Matches",
                        value = "${allCompletedMatches.size}",
                        modifier = Modifier.weight(1f)
                    )
                    HistoricalStatChip(
                        label = "High Score",
                        value = "$highestScore",
                        modifier = Modifier.weight(1f)
                    )
                    HistoricalStatChip(
                        label = "Venues",
                        value = "${allCompletedMatches.map { it.match.venue }.distinct().size}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_matches_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("completed_matches_search_clear")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear_search)
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("completed_matches_search")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompletedFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("completed_filter_${option.name.lowercase()}")
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = "No completed matches found",
                    subtitle = if (allCompletedMatches.isEmpty()) {
                        "Completed matches saved locally in Room will appear here with full scorecards."
                    } else {
                        "Try searching another team name, date (e.g. 20 Nov 2026), or clearing filters."
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("completed_matches_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.match.id }) { summary ->
                        MatchSummaryCard(
                            summary = summary,
                            onClick = { onOpenMatchDetail(summary.match.id) },
                            testTag = "completed_match_card_${summary.match.id}"
                        )
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(stringResource(R.string.export_completed_matches)) },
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
                                val csv = repository.buildAllMatchesExportCsv(onlyCompleted = true)
                                val exported = MatchFileExporter.exportAndShare(
                                    context = context,
                                    baseFileName = "battrack_completed_matches",
                                    format = ExportFormat.CSV,
                                    content = csv,
                                    subject = "BatTrack Completed Matches Summary (CSV)",
                                    chooserTitle = "Share Completed Matches CSV"
                                )
                                snackbarHostState.showSnackbar("Ready to share ${exported.fileName}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("completed_export_csv_button")
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.export_csv_action))
                    }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            scope.launch {
                                val json = repository.buildAllMatchesExportJson(onlyCompleted = true)
                                val exported = MatchFileExporter.exportAndShare(
                                    context = context,
                                    baseFileName = "battrack_completed_matches_backup",
                                    format = ExportFormat.JSON,
                                    content = json,
                                    subject = "BatTrack Completed Matches Backup (JSON)",
                                    chooserTitle = "Share Completed Matches JSON"
                                )
                                snackbarHostState.showSnackbar("Ready to share ${exported.fileName}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("completed_export_json_button")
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
            modifier = Modifier.testTag("completed_export_dialog")
        )
    }
}

@Composable
private fun HistoricalStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalBatTrackColors.current
    Surface(
        color = ext.cardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = TabularStatStyle.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText
            )
        }
    }
}
