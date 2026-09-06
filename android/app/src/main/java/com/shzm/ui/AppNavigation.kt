package com.shzm.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.shzm.ShzmApplication
import com.shzm.domain.model.Song
import com.shzm.ui.auth.AuthScreen
import com.shzm.ui.auth.AuthViewModel
import com.shzm.ui.history.HistoryScreen
import com.shzm.ui.history.HistoryViewModel
import com.shzm.ui.recognition.RecognitionScreen
import com.shzm.ui.recognition.RecognitionViewModel
import com.shzm.ui.result.ResultScreen
import com.shzm.ui.settings.SettingsScreen
import com.shzm.ui.settings.SettingsViewModel

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Recognize : Screen("recognize", "Identify", Icons.Default.GraphicEq)
    data object History : Screen("history", "History", Icons.Default.History)
    data object Auth : Screen("auth", "Account", Icons.Default.Person)
    data object Settings : Screen("settings", "Settings", Icons.Default.Settings)
    data object Result : Screen("result", "Result", Icons.Default.MusicNote)
}

@Composable
fun AppNavigation(
    app: ShzmApplication,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()

    // ViewModels initialized with dependencies from Application container
    val recognitionViewModel = remember {
        RecognitionViewModel(app.audioRecorder, app.recognizeAudioUseCase)
    }
    val historyViewModel = remember {
        HistoryViewModel(app.getHistoryUseCase, app.deleteHistoryUseCase, app.clearHistoryUseCase)
    }
    val authViewModel = remember {
        AuthViewModel(
            app.loginUseCase,
            app.registerUseCase,
            app.logoutUseCase,
            app.getTokensUseCase,
            app.getUserProfileUseCase,
            app.getUserFlowUseCase,
            app.syncHistoryUseCase
        )
    }
    val settingsViewModel = remember {
        SettingsViewModel(app.secureTokenStorage, app.logoutUseCase)
    }

    var selectedResultSong by remember { mutableStateOf<Song?>(null) }
    var selectedConfidence by remember { mutableFloatStateOf(0f) }
    var selectedOffset by remember { mutableStateOf<Double?>(null) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val historyList by historyViewModel.historyItems.collectAsState()
    val latestHistoryItem = historyList.firstOrNull()

    val bottomBarScreens = listOf(
        Screen.Recognize,
        Screen.History,
        Screen.Auth,
        Screen.Settings
    )

    Scaffold(
        bottomBar = {
            if (currentRoute != Screen.Result.route) {
                NavigationBar {
                    bottomBarScreens.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title) },
                            selected = currentRoute == screen.route,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Recognize.route,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable(Screen.Recognize.route) {
                RecognitionScreen(
                    viewModel = recognitionViewModel,
                    latestItem = latestHistoryItem,
                    onNavigateToResult = { song, confidence, offset ->
                        selectedResultSong = song
                        selectedConfidence = confidence
                        selectedOffset = offset
                        navController.navigate(Screen.Result.route)
                    },
                    onNavigateToHistory = {
                        navController.navigate(Screen.History.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(Screen.History.route) {
                HistoryScreen(
                    viewModel = historyViewModel,
                    onSelectItem = { historyItem ->
                        val song = Song(
                            id = historyItem.songId,
                            publicId = historyItem.songId.toString(),
                            title = historyItem.title,
                            artistNames = listOf(historyItem.artistNames),
                            albumTitle = historyItem.albumTitle,
                            artworkUrl = historyItem.artworkUrl
                        )
                        selectedResultSong = song
                        selectedConfidence = historyItem.confidence
                        selectedOffset = null
                        navController.navigate(Screen.Result.route)
                    }
                )
            }

            composable(Screen.Auth.route) {
                AuthScreen(viewModel = authViewModel)
            }

            composable(Screen.Settings.route) {
                SettingsScreen(viewModel = settingsViewModel)
            }

            composable(Screen.Result.route) {
                val song = selectedResultSong
                if (song != null) {
                    ResultScreen(
                        song = song,
                        confidence = selectedConfidence,
                        offsetSeconds = selectedOffset,
                        onBack = { navController.popBackStack() }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        navController.popBackStack()
                    }
                }
            }
        }
    }
}
