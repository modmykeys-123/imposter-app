package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ConnectionStatus
import com.example.model.GamePhase
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GameTopHud
import com.example.ui.components.VoiceControlBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonImposter
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.viewmodel.ImposterUiState
import com.example.viewmodel.ImposterViewModel

@Composable
fun GameRoomHost(
    uiState: ImposterUiState,
    viewModel: ImposterViewModel,
    onExitToHome: () -> Unit,
    onLocalFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var showLeaveDialog by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
    }

    // Request microphone permission once when entering a room
    LaunchedEffect(Unit) {
        if (!uiState.hasMicPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Keep screen awake during active game room
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler {
        showLeaveDialog = true
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            containerColor = ObsidianSurface,
            title = { Text(stringResource(R.string.leave_game_confirm_title)) },
            text = { Text(stringResource(R.string.leave_game_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveDialog = false
                        viewModel.leaveRoom(onExitToHome)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonImposter)
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("Stay")
                }
            }
        )
    }

    val room = uiState.roomState
    val myId = uiState.myPlayerId

    if (uiState.roomClosedError != null || room == null || myId == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .statusBarsPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            FriendlyErrorCard(
                title = "Room Closed",
                message = uiState.roomClosedError ?: stringResource(R.string.error_room_closed),
                isOffline = !uiState.hasInternet,
                actionLabel = "Back to Home",
                onAction = {
                    viewModel.clearRoomClosedError()
                    onExitToHome()
                }
            )
        }
        return
    }

    val me = room.players.firstOrNull { it.id == myId }
    val micAllowed = room.allowedSpeakerIds.contains(myId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
    ) {
        GameTopHud(
            roomCode = room.roomCode,
            currentRound = room.currentRound,
            totalRounds = room.totalRounds,
            phase = room.phase,
            countdownSec = uiState.countdownSec,
            onLeaveClick = { showLeaveDialog = true }
        )

        if (uiState.connectionStatus == ConnectionStatus.RECONNECTING ||
            uiState.connectionStatus == ConnectionStatus.OFFLINE
        ) {
            Surface(
                color = ObsidianSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (uiState.hasInternet) "Connection lost — reconnecting..." else "No internet connection",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberWarning,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        if (!uiState.hasMicPermission) {
            Surface(
                color = ObsidianSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.mic_permission_denied),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberWarning,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = room.phase,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "phase_transition"
            ) { phase ->
                when (phase) {
                    GamePhase.LOBBY -> LobbyScreen(
                        room = room,
                        myPlayerId = myId,
                        isBusy = uiState.isBusy,
                        onToggleReady = viewModel::toggleReady,
                        onStartGame = viewModel::startGame,
                        onUpdateSettings = viewModel::updateSettings,
                        onShareFeedback = onLocalFeedback
                    )
                    GamePhase.ROLE_REVEAL -> RoleRevealScreen(
                        room = room,
                        privateRole = uiState.privateRole,
                        countdownSec = uiState.countdownSec
                    )
                    GamePhase.CLUE_TURNS -> ClueTurnsScreen(
                        room = room,
                        myPlayerId = myId,
                        privateRole = uiState.privateRole,
                        countdownSec = uiState.countdownSec,
                        speakingPlayerIds = uiState.speakingPlayerIds,
                        localMutedIds = uiState.localMutedPlayerIds,
                        onDoneTurn = viewModel::doneTurn,
                        onSendTypedClue = viewModel::sendTypedClue,
                        onToggleMutePlayer = viewModel::toggleMutePlayer
                    )
                    GamePhase.DISCUSSION -> DiscussionScreen(
                        room = room,
                        myPlayerId = myId,
                        countdownSec = uiState.countdownSec,
                        speakingPlayerIds = uiState.speakingPlayerIds,
                        localMutedIds = uiState.localMutedPlayerIds,
                        onToggleReadyToVote = viewModel::toggleReadyToVote,
                        onSkipToVoting = viewModel::skipToVoting,
                        onToggleMutePlayer = viewModel::toggleMutePlayer
                    )
                    GamePhase.VOTING -> VotingScreen(
                        room = room,
                        myPlayerId = myId,
                        countdownSec = uiState.countdownSec,
                        selectedTargetId = uiState.selectedVoteTargetId,
                        hasConfirmedVote = uiState.hasConfirmedVote,
                        isBusy = uiState.isBusy,
                        speakingPlayerIds = uiState.speakingPlayerIds,
                        onSelectCandidate = viewModel::selectVoteCandidate,
                        onConfirmVote = viewModel::confirmVote
                    )
                    GamePhase.IMPOSTER_GUESS -> ImposterGuessScreen(
                        room = room,
                        myPlayerId = myId,
                        countdownSec = uiState.countdownSec,
                        isBusy = uiState.isBusy,
                        onSubmitGuess = viewModel::submitImposterGuess
                    )
                    GamePhase.ROUND_RESULT -> RoundResultScreen(
                        room = room,
                        myPlayerId = myId,
                        countdownSec = uiState.countdownSec,
                        onNextRound = viewModel::nextRound
                    )
                    GamePhase.MATCH_END -> LeaderboardScreen(
                        room = room,
                        myPlayerId = myId,
                        onPlayAgain = viewModel::playAgain,
                        onLeaveRoom = { viewModel.leaveRoom(onExitToHome) }
                    )
                }
            }
        }

        VoiceControlBar(
            micOn = me?.micOn == true,
            micAllowed = micAllowed,
            hasMicPermission = uiState.hasMicPermission,
            muteAllOthers = uiState.muteAllOthers,
            audioRoute = uiState.audioRoute,
            onToggleMic = viewModel::toggleMic,
            onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onToggleMuteAll = viewModel::toggleMuteAllOthers,
            onToggleAudioRoute = viewModel::toggleAudioRoute
        )
    }
}
