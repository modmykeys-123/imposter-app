package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.CreateRoomScreen
import com.example.ui.screens.GameRoomHost
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ImposterTheme
import com.example.viewmodel.ImposterViewModel
import kotlinx.coroutines.launch

object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val CREATE_ROOM = "create_room"
    const val SETTINGS = "settings"
    const val GAME_ROOM = "game_room"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ImposterTheme {
                val viewModel: ImposterViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val lifecycleOwner = LocalLifecycleOwner.current

                LaunchedEffect(Unit) {
                    viewModel.snackbarMessages.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.onAppForegrounded()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.navigationBarsPadding()
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.SPLASH
                        ) {
                            composable(Routes.SPLASH) {
                                SplashScreen(
                                    onFinished = {
                                        viewModel.attemptSessionRestore(
                                            onRestored = {
                                                navController.navigate(Routes.GAME_ROOM) {
                                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                                }
                                            }
                                        )
                                        navController.navigate(Routes.HOME) {
                                            popUpTo(Routes.SPLASH) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable(Routes.HOME) {
                                HomeScreen(
                                    uiState = uiState,
                                    onNicknameChange = viewModel::updateNicknameLocal,
                                    onOpenCreateRoom = {
                                        navController.navigate(Routes.CREATE_ROOM)
                                    },
                                    onJoinRoom = { code, nick ->
                                        viewModel.joinRoom(code, nick) {
                                            navController.navigate(Routes.GAME_ROOM)
                                        }
                                    },
                                    onRefreshRooms = viewModel::refreshPublicRooms,
                                    onRetryConnect = { viewModel.connectToServer() },
                                    onOpenSettings = {
                                        navController.navigate(Routes.SETTINGS)
                                    }
                                )
                            }

                            composable(Routes.CREATE_ROOM) {
                                CreateRoomScreen(
                                    nickname = uiState.preferences.nickname,
                                    isBusy = uiState.isBusy,
                                    onBack = { navController.popBackStack() },
                                    onCreateRoom = { roomName, isPublic ->
                                        viewModel.createRoom(
                                            nickname = uiState.preferences.nickname,
                                            roomName = roomName,
                                            isPublic = isPublic,
                                            onSuccess = {
                                                navController.navigate(Routes.GAME_ROOM) {
                                                    popUpTo(Routes.HOME)
                                                }
                                            }
                                        )
                                    }
                                )
                            }

                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    uiState = uiState,
                                    onBack = { navController.popBackStack() },
                                    onToggleSound = viewModel::setSoundEnabled,
                                    onToggleVibration = viewModel::setVibrationEnabled,
                                    onSaveServerUrl = viewModel::updateServerUrl,
                                    onTestHealth = viewModel::testServerHealth
                                )
                            }

                            composable(Routes.GAME_ROOM) {
                                GameRoomHost(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onExitToHome = {
                                        navController.navigate(Routes.HOME) {
                                            popUpTo(Routes.HOME) { inclusive = true }
                                        }
                                    },
                                    onLocalFeedback = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
