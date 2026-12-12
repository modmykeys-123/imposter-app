package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.RoomState
import com.example.ui.components.PlayerVoiceAvatar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonImposter
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanVoice
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldTrophy
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscussionScreen(
    room: RoomState,
    myPlayerId: String,
    countdownSec: Int,
    speakingPlayerIds: Set<String>,
    localMutedIds: Set<String>,
    onToggleReadyToVote: () -> Unit,
    onSkipToVoting: () -> Unit,
    onToggleMutePlayer: (String) -> Unit
) {
    val me = room.players.firstOrNull { it.id == myPlayerId }
    val isHost = room.hostId == myPlayerId
    val connectedCount = room.players.count { it.connected }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, BorderSubtle),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "OPEN DISCUSSION • ${countdownSec}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyanVoice
                    )
                    Text(
                        text = "Everyone can talk freely. Tap any player avatar to locally mute/unmute them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                maxItemsInEachRow = 3
            ) {
                room.players.forEach { player ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PlayerVoiceAvatar(
                            player = player,
                            isSpeaking = speakingPlayerIds.contains(player.id),
                            isLocallyMuted = localMutedIds.contains(player.id),
                            isMe = player.id == myPlayerId,
                            onToggleMute = { onToggleMutePlayer(player.id) }
                        )
                        if (player.readyToVote) {
                            Surface(
                                color = EmeraldContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Ready to vote",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldReady,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onToggleReadyToVote,
                    border = BorderStroke(1.5.dp, if (me?.readyToVote == true) EmeraldReady else CyanVoice),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (me?.readyToVote == true) EmeraldReady else CyanVoice
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("ready_to_vote_button")
                ) {
                    Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (me?.readyToVote == true) {
                            "Ready (${room.readyToVoteCount}/$connectedCount) — Tap to Cancel"
                        } else {
                            "Ready to Vote (${room.readyToVoteCount}/$connectedCount)"
                        }
                    )
                }

                if (isHost) {
                    Button(
                        onClick = onSkipToVoting,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonImposter),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("skip_to_voting_button")
                    ) {
                        Icon(imageVector = Icons.Filled.FastForward, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Skip to Voting", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun VotingScreen(
    room: RoomState,
    myPlayerId: String,
    countdownSec: Int,
    selectedTargetId: String?,
    hasConfirmedVote: Boolean,
    isBusy: Boolean,
    speakingPlayerIds: Set<String>,
    onSelectCandidate: (String) -> Unit,
    onConfirmVote: () -> Unit
) {
    val candidates = room.players.filter { it.id != myPlayerId && it.connected }
    val connectedCount = room.players.count { it.connected }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, CrimsonImposter.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "VOTE FOR THE IMPOSTER • ${countdownSec}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrimsonImposter
                    )
                    Text(
                        text = "Votes are secret until revealed (${room.votesSubmittedCount}/$connectedCount locked). Open mic stays active.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        items(candidates, key = { it.id }) { player ->
            val selected = selectedTargetId == player.id
            val isSpeaking = speakingPlayerIds.contains(player.id)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) CrimsonContainer else ObsidianSurface
                ),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) CrimsonImposter else if (isSpeaking) CyanVoice else BorderSubtle
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !hasConfirmedVote) { onSelectCandidate(player.id) }
                    .testTag("vote_candidate_${player.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = player.nickname,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (player.typedClue != null) {
                            Text(
                                text = "Clue: \"${player.typedClue}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyanVoice
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (player.hasVoted) {
                            Surface(
                                color = ObsidianSurfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Voted",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldReady,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (selected) {
                            Icon(
                                imageVector = if (hasConfirmedVote) Icons.Filled.Lock else Icons.Filled.HowToVote,
                                contentDescription = "Selected suspect",
                                tint = CrimsonImposter
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onConfirmVote,
                enabled = selectedTargetId != null && !hasConfirmedVote && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonImposter),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("confirm_vote_button")
            ) {
                Icon(imageVector = Icons.Filled.Lock, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasConfirmedVote) "VOTE LOCKED" else "CONFIRM VOTE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ImposterGuessScreen(
    room: RoomState,
    myPlayerId: String,
    countdownSec: Int,
    isBusy: Boolean,
    onSubmitGuess: (String) -> Unit
) {
    val caughtId = room.caughtImposterId
    val caughtPlayer = room.players.firstOrNull { it.id == caughtId }
    val iAmCaught = caughtId == myPlayerId
    var guessInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CrimsonContainer),
            border = BorderStroke(2.dp, CrimsonImposter),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "IMPOSTER CAUGHT! • ${countdownSec}s",
                    style = MaterialTheme.typography.titleLarge,
                    color = GoldTrophy,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${caughtPlayer?.nickname ?: "An imposter"} was voted out!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (iAmCaught) {
                        "Last chance! Type the secret word correctly within ${countdownSec}s to steal the round win!"
                    } else {
                        "Waiting for ${caughtPlayer?.nickname ?: "the imposter"} to make ONE final guess of the secret word..."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                if (iAmCaught) {
                    OutlinedTextField(
                        value = guessInput,
                        onValueChange = { guessInput = it.take(30) },
                        label = { Text("Guess the secret word") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("imposter_guess_input")
                    )
                    Button(
                        onClick = { onSubmitGuess(guessInput) },
                        enabled = guessInput.trim().isNotEmpty() && !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldTrophy,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("submit_imposter_guess_button")
                    ) {
                        Text("Submit Final Guess", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
