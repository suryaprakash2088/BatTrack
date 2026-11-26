package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.MatchCardSummary
import com.example.ui.components.EmptyState
import com.example.ui.components.MatchCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchesScreen(
    matches: List<MatchCardSummary>,
    initialTab: Int = 0,
    onOpenScoring: (String) -> Unit,
    onOpenMatchDetail: (String) -> Unit,
    onStartNewMatch: () -> Unit,
    onOpenCompletedMatches: () -> Unit = {}
) {
    val tabs = listOf("Live", "Upcoming", "Completed", "Mine")
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, tabs.lastIndex)) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(matches, selectedTab, query) {
        val byTab = when (selectedTab) {
            0 -> matches.filter { it.match.status == "LIVE" || it.match.status == "INNINGS_BREAK" }
            1 -> matches.filter { it.match.status == "SCHEDULED" || it.match.status == "DRAFT" }
            2 -> matches.filter { it.match.status == "COMPLETED" || it.match.status == "ABANDONED" }
            else -> matches.filter { it.match.createdBy == "local_user" }
        }
        if (query.isBlank()) byTab
        else {
            val q = query.trim().lowercase()
            byTab.filter {
                (it.teamA?.name?.lowercase()?.contains(q) == true) ||
                    (it.teamB?.name?.lowercase()?.contains(q) == true) ||
                    it.match.venue.lowercase().contains(q)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Matches",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                actions = {
                    TextButton(
                        onClick = onOpenCompletedMatches,
                        modifier = Modifier.testTag("matches_completed_archive_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Archive")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onStartNewMatch,
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("matches_fab_new")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Start new match")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) },
                        modifier = Modifier.testTag("matches_tab_${title.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search team or venue...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )

            if (filtered.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.SportsCricket,
                    title = "No ${tabs[selectedTab].lowercase()} matches",
                    subtitle = "Create a new match or switch tabs to browse fixtures.",
                    actionLabel = "Start New Match",
                    onAction = onStartNewMatch
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.match.id }) { summary ->
                        MatchCard(
                            summary = summary,
                            onClick = {
                                if (summary.match.status == "LIVE" || summary.match.status == "INNINGS_BREAK") {
                                    onOpenScoring(summary.match.id)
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
}
