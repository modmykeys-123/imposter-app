package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.PrivateRole
import com.example.model.RoomState
import com.example.ui.components.PlayerVoiceAvatar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonImposter
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanVoice
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RoleRevealScreen(
    room: RoomState,
    privateRole: PrivateRole?,
    countdownSec: Int
) {
    var isHolding by remember { mutableStateOf(false) }

    val cardColor by animateColorAsState(
        targetValue = when {
            !isHolding -> ObsidianSurface
            privateRole?.isImposter == true -> CrimsonContainer
            else -> CyanContainer
        },
        label = "role_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !isHolding -> BorderSubtle
            privateRole?.isImposter == true -> CrimsonImposter
            else -> CyanVoice
        },
        label = "role_card_border"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Round ${room.currentRound} of ${room.totalRounds}",
            style = MaterialTheme.typography.titleLarge,
            color = CyanVoice
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Keep your screen private! Speaking starts in ${countdownSec}s",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = cardColor),
            border = BorderStroke(2.dp, borderColor),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isHolding = true
                            tryAwaitRelease()
                            isHolding = false
                        }
                    )
                }
                .testTag("hold_to_reveal_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!isHolding) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Hidden card",
                            tint = CyanVoice,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = "TAP & HOLD TO REVEAL",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Release your finger to hide it again",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else if (privateRole == null) {
                    Text(
                        text = "Receiving secret assignment...",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary
                    )
                } else if (privateRole.isImposter) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Imposter",
                            tint = CrimsonImposter,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "YOU ARE THE IMPOSTER",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrimsonImposter,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = privateRole.imposterClue ?: "Category: ${privateRole.category} (No hint)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Listen carefully and blend in!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = "Secret word",
                            tint = CyanVoice,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "CATEGORY: ${privateRole.category.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanVoice
                        )
                        Text(
                            text = privateRole.secretWord.orEmpty(),
                            style = MaterialTheme.typography.displayLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Give a subtle clue without giving it away!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ClueTurnsScreen(
    room: RoomState,
    myPlayerId: String,
    privateRole: PrivateRole?,
    countdownSec: Int,
    speakingPlayerIds: Set<String>,
    localMutedIds: Set<String>,
    onDoneTurn: () -> Unit,
    onSendTypedClue: (String) -> Unit,
    onToggleMutePlayer: (String) -> Unit
) {
    val activeSpeaker = room.players.firstOrNull { it.id == room.currentSpeakerId }
    val isMyTurn = room.currentSpeakerId == myPlayerId
    var clueText by remember(room.currentSpeakerId) { mutableStateOf("") }
    var showSecretPeek by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isMyTurn) CyanContainer else ObsidianSurface
                ),
                border = BorderStroke(1.5.dp, if (isMyTurn) CyanVoice else BorderSubtle),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isMyTurn) "YOUR TURN TO SPEAK" else "CURRENT SPEAKER",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isMyTurn) CyanVoice else TextSecondary
                    )
                    if (activeSpeaker != null) {
                        PlayerVoiceAvatar(
                            player = activeSpeaker,
                            isSpeaking = speakingPlayerIds.contains(activeSpeaker.id),
                            isLocallyMuted = localMutedIds.contains(activeSpeaker.id),
                            isMe = activeSpeaker.id == myPlayerId,
                            onToggleMute = { onToggleMutePlayer(activeSpeaker.id) }
                        )
                    }
                    Text(
                        text = "${countdownSec}s remaining",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (countdownSec <= 5) CrimsonImposter else TextPrimary
                    )
                    Text(
                        text = "Turn ${room.currentTurnIndex + 1} of ${room.turnOrder.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    if (isMyTurn) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = clueText,
                                onValueChange = { clueText = it.take(24) },
                                label = { Text("Optional text clue") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("typed_clue_input")
                            )
                            IconButton(
                                onClick = {
                                    if (clueText.isNotBlank()) {
                                        onSendTypedClue(clueText)
                                        clueText = ""
                                    }
                                },
                                enabled = clueText.isNotBlank(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("send_typed_clue_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send clue",
                                    tint = CyanVoice
                                )
                            }
                        }

                        Button(
                            onClick = onDoneTurn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldReady,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("done_turn_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Done Speaking", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }

        // Quick hold-to-peek card reminder in case a player forgot their word/clue
        if (privateRole != null) {
            item {
                Surface(
                    color = ObsidianSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    showSecretPeek = true
                                    tryAwaitRelease()
                                    showSecretPeek = false
                                }
                            )
                        }
                        .testTag("peek_role_reminder")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = "Hold to peek",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (!showSecretPeek) {
                                "Hold here to peek at your word/role"
                            } else if (privateRole.isImposter) {
                                "IMPOSTER • ${privateRole.imposterClue ?: privateRole.category}"
                            } else {
                                "WORD: ${privateRole.secretWord} (${privateRole.category})"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (showSecretPeek && privateRole.isImposter) CrimsonImposter else TextPrimary
                        )
                    }
                }
            }
        }

        item {
            Text("Speaking Order", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                room.turnOrder.forEachIndexed { idx, pid ->
                    val p = room.players.firstOrNull { it.id == pid }
                    if (p != null) {
                        val isCurrent = idx == room.currentTurnIndex
                        val done = idx < room.currentTurnIndex
                        Surface(
                            color = when {
                                isCurrent -> CyanContainer
                                done -> ObsidianSurfaceVariant
                                else -> ObsidianSurface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) CyanVoice else BorderSubtle
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${idx + 1}. ${p.nickname}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCurrent) CyanVoice else if (done) TextMuted else TextPrimary
                                )
                                if (p.typedClue != null) {
                                    Text(
                                        text = "\"${p.typedClue}\"",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CyanVoice
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
