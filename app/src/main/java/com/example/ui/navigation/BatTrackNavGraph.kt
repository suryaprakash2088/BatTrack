package com.example.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserPreferences
import com.example.data.repository.BatTrackRepository
import com.example.ui.screens.*
import kotlinx.coroutines.launch

object BatTrackRoutes {
    const val ONBOARDING = "auth/onboarding"
    const val SIGN_IN = "auth/signin"
    const val HOME = "home"
    const val MATCHES = "matches"
    const val TEAMS = "teams"
    const val STATS = "stats"
    const val PROFILE = "profile"
    const val TEAM_DETAIL = "team/{teamId}"
    const val PLAYER_PROFILE = "player/{playerId}"
    const val TOURNAMENTS = "tournaments"
    const val RULES = "rules"
    const val SYNC = "sync"
    const val SETUP = "setup?draftId={draftId}"
    const val SCORE = "score/{matchId}"
    const val SCOREBOARD = "scoreboard/{matchId}"
    const val COMPLETED_MATCHES = "matches/completed"
    const val MATCH_DETAIL = "match/{matchId}"
    const val LIVE_VIEWER = "live/{matchId}"

    fun teamDetail(id: String) = "team/$id"
    fun playerProfile(id: String) = "player/$id"
    fun setup(draftId: String? = null) = if (draftId != null) "setup?draftId=$draftId" else "setup"
    fun score(matchId: String) = "score/$matchId"
    fun scoreboard(matchId: String) = "scoreboard/$matchId"
    fun matchDetail(matchId: String) = "match/$matchId"
    fun liveViewer(matchId: String) = "live/$matchId"
}

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopLevelTabs = listOf(
    TopLevelTab(BatTrackRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    TopLevelTab(BatTrackRoutes.MATCHES, "Matches", Icons.Rounded.SportsCricket, Icons.Outlined.SportsCricket),
    TopLevelTab(BatTrackRoutes.TEAMS, "Teams", Icons.Rounded.Groups, Icons.Outlined.Groups),
    TopLevelTab(BatTrackRoutes.STATS, "Stats", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    TopLevelTab(BatTrackRoutes.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
)

@Composable
fun BatTrackRootNav(
    repository: BatTrackRepository,
    appPreferences: AppPreferences,
    prefs: UserPreferences,
    navController: NavHostController = rememberNavController()
) {
    val scope = rememberCoroutineScope()
    val matches by repository.observeMatchSummaries().collectAsStateWithLifecycle(emptyList())
    val pendingSync by repository.observePendingEventCount().collectAsStateWithLifecycle(0)
    val latestDraft by repository.observeLatestDraft().collectAsStateWithLifecycle(null)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in TopLevelTabs.map { it.route }

    val startDestination = remember(prefs.onboardingDone, prefs.signedIn) {
        when {
            !prefs.onboardingDone -> BatTrackRoutes.ONBOARDING
            !prefs.signedIn -> BatTrackRoutes.SIGN_IN
            else -> BatTrackRoutes.HOME
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showTopLevelNav && isWideScreen) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                ) {
                    TopLevelTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTab(navController, tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }

            Scaffold(
                bottomBar = {
                    if (showTopLevelNav && !isWideScreen) {
                        NavigationBar {
                            TopLevelTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(navController, tab.route) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(BatTrackRoutes.ONBOARDING) {
                        OnboardingScreen(
                            onFinish = {
                                scope.launch {
                                    appPreferences.completeOnboarding()
                                    navController.navigate(BatTrackRoutes.SIGN_IN) {
                                        popUpTo(BatTrackRoutes.ONBOARDING) { inclusive = true }
                                    }
                                }
                            },
                            onSkip = {
                                scope.launch {
                                    appPreferences.completeOnboarding()
                                    navController.navigate(BatTrackRoutes.SIGN_IN) {
                                        popUpTo(BatTrackRoutes.ONBOARDING) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable(BatTrackRoutes.SIGN_IN) {
                        SignInScreen(
                            onSignIn = { name, contact, isGuest ->
                                scope.launch {
                                    appPreferences.signIn(name, contact, isGuest)
                                    navController.navigate(BatTrackRoutes.HOME) {
                                        popUpTo(BatTrackRoutes.SIGN_IN) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable(BatTrackRoutes.HOME) {
                        HomeScreen(
                            displayName = prefs.displayName,
                            isGuest = prefs.isGuest,
                            pendingSyncCount = pendingSync,
                            matches = matches,
                            hasSetupDraft = latestDraft != null,
                            onStartNewMatch = { navController.navigate(BatTrackRoutes.setup()) },
                            onResumeDraft = {
                                latestDraft?.let { navController.navigate(BatTrackRoutes.setup(it.draftId)) }
                            },
                            onOpenScoring = { id -> navController.navigate(BatTrackRoutes.score(id)) },
                            onOpenLiveViewer = { id -> navController.navigate(BatTrackRoutes.liveViewer(id)) },
                            onOpenMatchDetail = { id -> navController.navigate(BatTrackRoutes.matchDetail(id)) },
                            onOpenTeams = { navigateTab(navController, BatTrackRoutes.TEAMS) },
                            onOpenPlayers = { navigateTab(navController, BatTrackRoutes.STATS) },
                            onOpenTournaments = { navController.navigate(BatTrackRoutes.TOURNAMENTS) },
                            onOpenRules = { navController.navigate(BatTrackRoutes.RULES) },
                            onOpenSync = { navController.navigate(BatTrackRoutes.SYNC) },
                            onOpenCompletedMatches = { navController.navigate(BatTrackRoutes.COMPLETED_MATCHES) }
                        )
                    }

                    composable(BatTrackRoutes.MATCHES) {
                        MatchesScreen(
                            matches = matches,
                            onOpenScoring = { id ->
                                if (prefs.isGuest) navController.navigate(BatTrackRoutes.liveViewer(id))
                                else navController.navigate(BatTrackRoutes.score(id))
                            },
                            onOpenMatchDetail = { id -> navController.navigate(BatTrackRoutes.matchDetail(id)) },
                            onStartNewMatch = { navController.navigate(BatTrackRoutes.setup()) },
                            onOpenCompletedMatches = { navController.navigate(BatTrackRoutes.COMPLETED_MATCHES) }
                        )
                    }

                    composable(BatTrackRoutes.COMPLETED_MATCHES) {
                        CompletedMatchesScreen(
                            repository = repository,
                            onBack = { navController.popBackStack() },
                            onOpenMatchDetail = { mid -> navController.navigate(BatTrackRoutes.matchDetail(mid)) }
                        )
                    }

                    composable(BatTrackRoutes.TEAMS) {
                        TeamsListScreen(
                            repository = repository,
                            onOpenTeam = { tid -> navController.navigate(BatTrackRoutes.teamDetail(tid)) }
                        )
                    }

                    composable(
                        route = BatTrackRoutes.TEAM_DETAIL,
                        arguments = listOf(navArgument("teamId") { type = NavType.StringType }),
                        deepLinks = listOf(navDeepLink { uriPattern = "battrack://team/{teamId}/join?code={code}" })
                    ) { entry ->
                        val teamId = entry.arguments?.getString("teamId") ?: return@composable
                        TeamDetailScreen(
                            teamId = teamId,
                            repository = repository,
                            onBack = { navController.popBackStack() },
                            onOpenPlayer = { pid -> navController.navigate(BatTrackRoutes.playerProfile(pid)) }
                        )
                    }

                    composable(
                        route = BatTrackRoutes.PLAYER_PROFILE,
                        arguments = listOf(navArgument("playerId") { type = NavType.StringType })
                    ) { entry ->
                        val playerId = entry.arguments?.getString("playerId") ?: return@composable
                        PlayerProfileScreen(
                            playerId = playerId,
                            repository = repository,
                            onBack = { navController.popBackStack() },
                            onOpenMatch = { mid -> navController.navigate(BatTrackRoutes.matchDetail(mid)) }
                        )
                    }

                    composable(BatTrackRoutes.STATS) {
                        StatsAndLeaderboardsScreen(
                            repository = repository,
                            onOpenPlayer = { pid -> navController.navigate(BatTrackRoutes.playerProfile(pid)) },
                            onOpenTournaments = { navController.navigate(BatTrackRoutes.TOURNAMENTS) }
                        )
                    }

                    composable(BatTrackRoutes.TOURNAMENTS) {
                        TournamentsScreen(
                            repository = repository,
                            onBack = { navController.popBackStack() },
                            onOpenMatch = { mid -> navController.navigate(BatTrackRoutes.matchDetail(mid)) }
                        )
                    }

                    composable(BatTrackRoutes.PROFILE) {
                        ProfileAndSettingsScreen(
                            prefs = prefs,
                            appPreferences = appPreferences,
                            pendingSyncCount = pendingSync,
                            onOpenRules = { navController.navigate(BatTrackRoutes.RULES) },
                            onOpenSync = { navController.navigate(BatTrackRoutes.SYNC) },
                            onSwitchAccount = { navController.navigate(BatTrackRoutes.SIGN_IN) }
                        )
                    }

                    composable(BatTrackRoutes.RULES) {
                        RuleSetsEditorScreen(
                            repository = repository,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(BatTrackRoutes.SYNC) {
                        SyncAndBackupScreen(
                            repository = repository,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = BatTrackRoutes.SETUP,
                        arguments = listOf(navArgument("draftId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        })
                    ) { entry ->
                        val draftId = entry.arguments?.getString("draftId")
                        MatchSetupWizardScreen(
                            repository = repository,
                            draftId = draftId,
                            onBack = { navController.popBackStack() },
                            onMatchStarted = { matchId ->
                                navController.navigate(BatTrackRoutes.score(matchId)) {
                                    popUpTo(BatTrackRoutes.SETUP) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(
                        route = BatTrackRoutes.SCORE,
                        arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                    ) { entry ->
                        val matchId = entry.arguments?.getString("matchId") ?: return@composable
                        val vm: LiveScoringViewModel = viewModel(
                            factory = LiveScoringViewModel.Factory(matchId, repository)
                        )
                        LiveScoringScreen(
                            viewModel = vm,
                            prefs = prefs,
                            isWideScreen = isWideScreen,
                            onBackToHome = {
                                navController.popBackStack(BatTrackRoutes.HOME, inclusive = false)
                            },
                            onOpenScoreboard = { mid -> navController.navigate(BatTrackRoutes.scoreboard(mid)) },
                            onOpenScorecard = { mid -> navController.navigate(BatTrackRoutes.matchDetail(mid)) },
                            onOpenSync = { navController.navigate(BatTrackRoutes.SYNC) },
                            onOpenSettings = { navigateTab(navController, BatTrackRoutes.PROFILE) }
                        )
                    }

                    composable(
                        route = BatTrackRoutes.SCOREBOARD,
                        arguments = listOf(navArgument("matchId") { type = NavType.StringType })
                    ) { entry ->
                        val matchId = entry.arguments?.getString("matchId") ?: return@composable
                        val vm: LiveScoringViewModel = viewModel(
                            factory = LiveScoringViewModel.Factory(matchId, repository)
                        )
                        LiveScoreboardScreen(
                            viewModel = vm,
                            isGuest = prefs.isGuest,
                            onBack = { navController.popBackStack() },
                            onOpenScoring = { mid -> navController.navigate(BatTrackRoutes.score(mid)) },
                            onOpenScorecard = { mid -> navController.navigate(BatTrackRoutes.matchDetail(mid)) },
                            onOpenPlayer = { pid -> navController.navigate(BatTrackRoutes.playerProfile(pid)) }
                        )
                    }

                    composable(
                        route = BatTrackRoutes.MATCH_DETAIL,
                        arguments = listOf(navArgument("matchId") { type = NavType.StringType }),
                        deepLinks = listOf(navDeepLink { uriPattern = "battrack://match/{matchId}" })
                    ) { entry ->
                        val matchId = entry.arguments?.getString("matchId") ?: return@composable
                        MatchDetailAndLiveScreen(
                            matchId = matchId,
                            initialLiveMode = false,
                            repository = repository,
                            isGuest = prefs.isGuest,
                            onBack = { navController.popBackStack() },
                            onOpenScoring = { mid -> navController.navigate(BatTrackRoutes.score(mid)) },
                            onOpenPlayer = { pid -> navController.navigate(BatTrackRoutes.playerProfile(pid)) }
                        )
                    }

                    composable(
                        route = BatTrackRoutes.LIVE_VIEWER,
                        arguments = listOf(navArgument("matchId") { type = NavType.StringType }),
                        deepLinks = listOf(navDeepLink { uriPattern = "battrack://live/{matchId}" })
                    ) { entry ->
                        val matchId = entry.arguments?.getString("matchId") ?: return@composable
                        val vm: LiveScoringViewModel = viewModel(
                            factory = LiveScoringViewModel.Factory(matchId, repository)
                        )
                        LiveScoreboardScreen(
                            viewModel = vm,
                            isGuest = prefs.isGuest,
                            onBack = { navController.popBackStack() },
                            onOpenScoring = { mid -> navController.navigate(BatTrackRoutes.score(mid)) },
                            onOpenScorecard = { mid -> navController.navigate(BatTrackRoutes.matchDetail(mid)) },
                            onOpenPlayer = { pid -> navController.navigate(BatTrackRoutes.playerProfile(pid)) }
                        )
                    }
                }
            }
        }
    }
}

private fun navigateTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
