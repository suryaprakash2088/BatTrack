package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.export.ExportFormat
import com.example.data.export.MatchFileExporter
import com.example.data.local.BatTrackDatabase
import com.example.data.local.MatchEntity
import com.example.data.local.MatchResultEntity
import com.example.data.local.MatchTeamEntity
import com.example.data.repository.BatTrackRepository
import com.example.engine.ScoringEngine
import com.example.ui.screens.CompletedMatchesScreen
import com.example.ui.screens.MatchDetailAndLiveScreen
import com.example.ui.theme.BatTrackTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import androidx.core.content.FileProvider
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SearchAndExportTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    @After
    fun resetFileProviderCache() {
        runCatching {
            val field = FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (field.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    @Test
    fun `BatTrackRepository searchCompletedMatchSummaries filters by team name and match date`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BatTrackRepository(db, ScoringEngine())
            repo.ensureSeeded()

            // Insert a second completed match on a distinct historical date (14 Aug 2025)
            val cal = Calendar.getInstance().apply {
                set(2025, Calendar.AUGUST, 14, 15, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val augTs = cal.timeInMillis
            db.dao().upsertMatch(
                MatchEntity(
                    id = "match_completed_aug",
                    tournamentId = "trn_metro_2026",
                    ruleSetId = "rule_std",
                    ruleSetVersion = 1,
                    status = "COMPLETED",
                    scheduledAt = augTs,
                    startedAt = augTs,
                    endedAt = augTs + 3_600_000L,
                    venue = "Apex Turf",
                    currentInningsNo = 2,
                    updatedAt = augTs + 3_600_000L
                )
            )
            db.dao().upsertMatchTeams(
                listOf(
                    MatchTeamEntity("mt_aug_a", "match_completed_aug", "team_mr", "A"),
                    MatchTeamEntity("mt_aug_b", "match_completed_aug", "team_aa", "B")
                )
            )
            db.dao().upsertMatchResult(
                MatchResultEntity(
                    matchId = "match_completed_aug",
                    resultType = "WIN",
                    winnerTeamId = "team_aa",
                    marginType = "WICKETS",
                    marginValue = 4,
                    summaryText = "Apex Athletic won by 4 wickets",
                    confirmedAt = augTs + 3_600_000L
                )
            )

            // Blank query returns both completed matches
            val all = repo.searchCompletedMatchSummaries("").first()
            assertEquals(2, all.size)

            // Filter by team name
            val byHarbor = repo.searchCompletedMatchSummaries("Harbor").first()
            assertEquals(listOf("match_completed_1"), byHarbor.map { it.match.id })

            val byApex = repo.searchCompletedMatchSummaries("Apex Athletic").first()
            assertEquals(listOf("match_completed_aug"), byApex.map { it.match.id })

            // Filter by formatted display date (dd MMM yyyy) and ISO date (yyyy-MM-dd)
            val augDisplayDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(augTs + 3_600_000L))
            val byDisplayDate = repo.searchCompletedMatchSummaries(augDisplayDate).first()
            assertEquals(listOf("match_completed_aug"), byDisplayDate.map { it.match.id })

            val byIsoDate = repo.searchCompletedMatchSummaries("2025-08-14").first()
            assertEquals(listOf("match_completed_aug"), byIsoDate.map { it.match.id })

            // Non-matching query returns empty
            val none = repo.searchCompletedMatchSummaries("NonExistentClub1999").first()
            assertTrue(none.isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `CompletedMatchesScreen search bar filters by team name and match date using repository query`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BatTrackRepository(db, ScoringEngine())
            val seededSummary = runBlocking {
                repo.ensureSeeded()
                repo.observeCompletedMatchSummaries().first().first()
            }
            val seededTs = seededSummary.match.endedAt
                ?: seededSummary.match.scheduledAt.takeIf { it > 0L }
                ?: seededSummary.match.updatedAt
            val seededDateText = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(seededTs))

            composeTestRule.setContent {
                BatTrackTheme {
                    CompletedMatchesScreen(
                        repository = repo,
                        onBack = {},
                        onOpenMatchDetail = {}
                    )
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("completed_match_card_${seededSummary.match.id}").assertExists()
                    true
                }.getOrDefault(false)
            }

            // Search non-matching query -> card disappears
            composeTestRule.onNodeWithTag("completed_matches_search").performTextInput("ZebraClub")
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("completed_match_card_${seededSummary.match.id}").assertDoesNotExist()
                    true
                }.getOrDefault(false)
            }

            // Clear search -> card returns
            composeTestRule.onNodeWithTag("completed_matches_search_clear").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("completed_match_card_${seededSummary.match.id}").assertExists()
                    true
                }.getOrDefault(false)
            }

            // Search by formatted match date -> card stays visible
            composeTestRule.onNodeWithTag("completed_matches_search").performTextInput(seededDateText)
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("completed_match_card_${seededSummary.match.id}").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    fun `MatchFileExporter creates shareable CSV and JSON files via FileProvider`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = BatTrackRepository(db, ScoringEngine())
            repo.ensureSeeded()
            val completedId = repo.observeCompletedMatchSummaries().first().first().match.id
            val bundle = repo.observeMatchBundle(completedId).first()!!

            val csvContent = repo.buildScorecardCsv(bundle)
            assertTrue(csvContent.contains("Northside Strikers"))
            assertTrue(csvContent.contains("Fall of Wickets"))

            val jsonContent = repo.buildMatchExportJson(completedId)
            val parsedMatch = JSONObject(jsonContent)
            assertEquals(completedId, parsedMatch.getString("matchId"))
            assertTrue(parsedMatch.getJSONArray("events").length() > 0)
            assertTrue(parsedMatch.getJSONObject("teams").has("teamA"))

            val backupJson = repo.buildAllMatchesExportJson(onlyCompleted = false)
            val parsedBackup = JSONObject(backupJson)
            assertEquals("battrack_offline_backup_v1", parsedBackup.getString("format"))
            assertTrue(parsedBackup.getInt("matchCount") >= 2)

            val backupCsv = repo.buildAllMatchesExportCsv(onlyCompleted = false)
            assertTrue(backupCsv.contains("Match ID,Date,Status"))
            assertTrue(backupCsv.contains(completedId))

            val csvFile = MatchFileExporter.writeExportFile(
                context = context,
                baseFileName = "test_scorecard",
                format = ExportFormat.CSV,
                content = csvContent
            )
            assertTrue(csvFile.file.exists())
            assertTrue(csvFile.file.length() > 0)
            assertEquals("content", csvFile.uri.scheme)

            val jsonFile = MatchFileExporter.writeExportFile(
                context = context,
                baseFileName = "test_backup",
                format = ExportFormat.JSON,
                content = backupJson
            )
            assertTrue(jsonFile.file.exists())
            assertTrue(jsonFile.file.length() > 0)
            assertEquals("content", jsonFile.uri.scheme)

            val chooserIntent = MatchFileExporter.buildShareIntent(
                exported = jsonFile,
                subject = "BatTrack JSON",
                chooserTitle = "Share JSON"
            )
            assertEquals(Intent.ACTION_CHOOSER, chooserIntent.action)
            @Suppress("DEPRECATION")
            val wrapped = chooserIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            assertNotNull(wrapped)
            assertEquals(Intent.ACTION_SEND, wrapped?.action)
            assertEquals("application/json", wrapped?.type)
            @Suppress("DEPRECATION")
            val streamUri = wrapped?.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            assertEquals(jsonFile.uri, streamUri)
            assertTrue((wrapped?.flags ?: 0) and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        } finally {
            db.close()
        }
    }

    @Test
    fun `MatchDetailAndLiveScreen opens export dialog and generates CSV and JSON files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BatTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val exportsDir = File(context.cacheDir, "exports")
            exportsDir.deleteRecursively()

            val repo = BatTrackRepository(db, ScoringEngine())
            val completedId = runBlocking {
                repo.ensureSeeded()
                repo.observeCompletedMatchSummaries().first().first().match.id
            }

            composeTestRule.setContent {
                BatTrackTheme {
                    MatchDetailAndLiveScreen(
                        matchId = completedId,
                        initialLiveMode = false,
                        repository = repo,
                        isGuest = false,
                        onBack = {},
                        onOpenScoring = {},
                        onOpenPlayer = {}
                    )
                }
            }

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                runCatching {
                    composeTestRule.onNodeWithTag("share_scorecard_button").assertExists()
                    true
                }.getOrDefault(false)
            }

            composeTestRule.onNodeWithTag("share_scorecard_button").performClick()
            composeTestRule.onNodeWithTag("export_match_dialog").assertIsDisplayed()
            composeTestRule.onNodeWithTag("export_match_csv_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("export_match_json_button").assertIsDisplayed()

            composeTestRule.onNodeWithTag("export_match_csv_button").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                exportsDir.listFiles()?.any { it.extension == "csv" && it.length() > 0 } == true
            }

            composeTestRule.onNodeWithTag("share_scorecard_button").performClick()
            composeTestRule.onNodeWithTag("export_match_json_button").performClick()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                exportsDir.listFiles()?.any { it.extension == "json" && it.length() > 0 } == true
            }
        } finally {
            db.close()
        }
    }
}
