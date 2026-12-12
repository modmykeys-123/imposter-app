package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioRoute
import com.example.model.ConnectionStatus
import com.example.model.GamePhase
import com.example.model.PlayerInfo
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonImposter
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanVoice
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldTrophy
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ConnectionStatusPill(
    status: ConnectionStatus,
    modifier: Modifier = Modifier
) {
    val (label, dotColor, containerColor) = when (status) {
        ConnectionStatus.CONNECTED -> Triple("Online", EmeraldReady, EmeraldContainer)
        ConnectionStatus.CONNECTING -> Triple("Connecting", AmberWarning, ObsidianSurfaceVariant)
        ConnectionStatus.RECONNECTING -> Triple("Reconnecting", AmberWarning, ObsidianSurfaceVariant)
        ConnectionStatus.OFFLINE -> Triple("No Internet", CrimsonImposter, CrimsonContainer)
        ConnectionStatus.UNREACHABLE -> Triple("Server Offline", CrimsonImposter, CrimsonContainer)
        ConnectionStatus.DISCONNECTED -> Triple("Offline", TextMuted, ObsidianSurfaceVariant)
    }

    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun PlayerVoiceAvatar(
    player: PlayerInfo,
    isSpeaking: Boolean,
    isLocallyMuted: Boolean,
    isMe: Boolean,
    onToggleMute: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isSpeaking) 1.14f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val ringColor by animateColorAsState(
        targetValue = when {
            !player.connected -> TextMuted
            isSpeaking -> CyanVoice
            player.micOn -> EmeraldReady.copy(alpha = 0.7f)
            else -> BorderSubtle
        },
        label = "ring_color"
    )

    Column(
        modifier = modifier
            .alpha(if (player.connected) 1f else 0.5f)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isSpeaking && player.connected) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .border(2.5.dp, CyanVoice.copy(alpha = 0.65f), CircleShape)
                )
            }

            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(if (isMe) CyanContainer else ObsidianElevated)
                    .border(2.dp, ringColor, CircleShape)
                    .let { base ->
                        if (onToggleMute != null && !isMe) {
                            base.clickable(onClick = onToggleMute)
                        } else {
                            base
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = player.nickname.take(2).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            if (player.isHost) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "Host",
                    tint = GoldTrophy,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(ObsidianSurface)
                        .padding(2.dp)
                )
            }

            if (isLocallyMuted && !isMe) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = "Locally muted",
                    tint = CrimsonImposter,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(ObsidianSurface)
                        .padding(2.dp)
                )
            } else if (!player.micOn && player.connected) {
                Icon(
                    imageVector = Icons.Filled.MicOff,
                    contentDescription = "Mic muted",
                    tint = TextMuted,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(ObsidianSurface)
                        .padding(2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isMe) "${player.nickname} (You)" else player.nickname,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isSpeaking) CyanVoice else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!player.connected) {
            Text(
                text = "Reconnecting...",
                style = MaterialTheme.typography.labelMedium,
                color = AmberWarning
            )
        } else if (player.typedClue != null) {
            Surface(
                color = ObsidianSurfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text(
                    text = "\"${player.typedClue}\"",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanVoice,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun GameTopHud(
    roomCode: String,
    currentRound: Int,
    totalRounds: Int,
    phase: GamePhase,
    countdownSec: Int,
    onLeaveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ObsidianSurface,
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = ObsidianSurfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (currentRound > 0) "ROUND $currentRound/$totalRounds" else "CODE $roomCode",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanVoice,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = phase.displayLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (countdownSec > 0) {
                val urgent = countdownSec <= 5
                Surface(
                    color = if (urgent) CrimsonContainer else ObsidianSurfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (urgent) CrimsonImposter else BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Countdown",
                            tint = if (urgent) CrimsonImposter else CyanVoice,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${countdownSec}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (urgent) CrimsonImposter else TextPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            IconButton(
                onClick = onLeaveClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("leave_room_hud_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Leave room",
                    tint = TextSecondary
                )
            }
        }
    }
}

@Composable
fun VoiceControlBar(
    micOn: Boolean,
    micAllowed: Boolean,
    hasMicPermission: Boolean,
    muteAllOthers: Boolean,
    audioRoute: AudioRoute,
    onToggleMic: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onToggleMuteAll: () -> Unit,
    onToggleAudioRoute: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = ObsidianSurface,
        tonalElevation = 8.dp,
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FilledTonalIconButton(
                onClick = onToggleAudioRoute,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("audio_route_button"),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = ObsidianSurfaceVariant,
                    contentColor = CyanVoice
                )
            ) {
                val icon = when (audioRoute) {
                    AudioRoute.BLUETOOTH -> Icons.Filled.BluetoothAudio
                    AudioRoute.SPEAKER -> Icons.AutoMirrored.Filled.VolumeUp
                    AudioRoute.EARPIECE -> Icons.Filled.PhoneInTalk
                }
                Icon(imageVector = icon, contentDescription = "Audio output: ${audioRoute.name}")
            }

            val buttonColor = when {
                !hasMicPermission -> AmberWarning
                !micAllowed -> ObsidianSurfaceVariant
                micOn -> EmeraldReady
                else -> CrimsonImposter
            }
            val label = when {
                !hasMicPermission -> "Enable Mic"
                !micAllowed -> "Mic Locked"
                micOn -> "Mic ON"
                else -> "Mic OFF"
            }

            Button(
                onClick = {
                    if (!hasMicPermission) onRequestMicPermission() else onToggleMic()
                },
                enabled = !hasMicPermission || micAllowed,
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = if (micOn && micAllowed && hasMicPermission) Color.Black else TextPrimary,
                    disabledContainerColor = ObsidianSurfaceVariant,
                    disabledContentColor = TextMuted
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .height(50.dp)
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .testTag("mic_toggle_button")
            ) {
                Icon(
                    imageVector = if (micOn && micAllowed && hasMicPermission) Icons.Filled.Mic else Icons.Filled.MicOff,
                    contentDescription = label
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = label, style = MaterialTheme.typography.labelLarge)
            }

            FilledTonalIconButton(
                onClick = onToggleMuteAll,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mute_all_button"),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (muteAllOthers) CrimsonContainer else ObsidianSurfaceVariant,
                    contentColor = if (muteAllOthers) CrimsonImposter else TextSecondary
                )
            ) {
                Icon(
                    imageVector = if (muteAllOthers) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (muteAllOthers) "Unmute everyone" else "Mute everyone else"
                )
            }
        }
    }
}

@Composable
fun JoinByCodeDialog(
    initialCode: String = "",
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit
) {
    var code by remember { mutableStateOf(initialCode) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("Join Private Room", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter the 6-character room code shared by the host.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { input ->
                        code = input.uppercase().filter { it.isLetterOrDigit() }.take(6)
                    },
                    label = { Text("Room Code") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = code.length == 6 && !isBusy,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_join_code_button")
            ) {
                Text("Join Room")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun FriendlyErrorCard(
    title: String,
    message: String,
    isOffline: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(1.dp, CrimsonImposter.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isOffline) Icons.Filled.WifiOff else Icons.Filled.CloudOff,
                contentDescription = title,
                tint = CrimsonImposter,
                modifier = Modifier.size(40.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(actionLabel)
            }
        }
    }
}
