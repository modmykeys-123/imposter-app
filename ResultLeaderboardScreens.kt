package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.RoomState
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BronzeMedal
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonImposter
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanVoice
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldTrophy
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.SilverMedal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RoundResultScreen(
    room: RoomState,
    myPlayerId: String,
    countdownSec: Int,
    onNextRound: () -> Unit
) {
    val result = room.lastRoundResult
    val voting = room.lastVotingOutcome
    val isHost = room.hostId == myPlayerId

    if (result == null) return

    val crewWon = result.winner == "CREW"
    val bannerColor = when (result.winner) {
        "CREW" -> EmeraldContainer
        "IMPOSTER" -> CrimsonContainer
        else -> ObsidianSurfaceVariant
    }
    val accentColor = when (result.winner) {
        "CREW" -> EmeraldReady
        "IMPOSTER" -> CrimsonImposter
        else -> TextSecondary
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = bannerColor),
                border = BorderStroke(1.5.dp, accentColor),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when (result.winner) {
                            "CREW" -> "CREW WINS ROUND ${result.round}!"
                            "IMPOSTER" -> "IMPOSTERS WIN ROUND ${result.round}!"
                            else -> "ROUND ${result.round} ENDED"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = result.reason,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = ObsidianSurface,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "SECRET WORD (${result.category.uppercase()})",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanVoice
                            )
                            Text(
                                text = result.secretWord,
                                style = MaterialTheme.typography.headlineLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!result.imposterGuess.isNullOrBlank()) {
                        Text(
                            text = "Imposter final guess: \"${result.imposterGuess}\" (${if (result.imposterGuessCorrect) "CORRECT" else "WRONG"})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (result.imposterGuessCorrect) GoldTrophy else TextSecondary
                        )
                    }
                }
            }
        }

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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Roles, Votes & Points", style = MaterialTheme.typography.titleMedium)

                    room.players.forEach { p ->
                        val wasImp = result.imposterIds.contains(p.id)
                        val delta = result.pointsDelta[p.id] ?: 0
                        val votesReceived = voting?.voteCounts?.get(p.id) ?: 0
                        val ejected = result.ejectedPlayerId == p.id

                        Surface(
                            color = if (wasImp) CrimsonContainer.copy(alpha = 0.45f) else ObsidianSurfaceVariant,
                            shape = RoundedCornerShape(14.dp)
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = p.nickname,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Surface(
                                            color = if (wasImp) CrimsonImposter else CyanContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (wasImp) "IMPOSTER" else "CREW",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (wasImp) Color.White else CyanVoice,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (ejected) {
                                            Text(
                                                text = "EJECTED",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = GoldTrophy
                                            )
                                        }
                                    }
                                    Text(
                                        text = "$votesReceived vote(s) • Total: ${p.points} pts",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }

                                Text(
                                    text = if (delta > 0) "+$delta" else "0",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (delta > 0) EmeraldReady else TextMuted,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            if (isHost) {
                Button(
                    onClick = onNextRound,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (crewWon) CyanVoice else CrimsonImposter,
                        contentColor = if (crewWon) Color.Black else Color.White
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("next_round_button")
                ) {
                    Icon(imageVector = Icons.Filled.SkipNext, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (result.round >= result.totalRounds) {
                            "Show Leaderboard (${countdownSec}s)"
                        } else {
                            "Next Round (${countdownSec}s)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Text(
                    text = "Next phase in ${countdownSec}s...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun LeaderboardScreen(
    room: RoomState,
    myPlayerId: String,
    onPlayAgain: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    val board = room.leaderboard.orEmpty()
    val isHost = room.hostId == myPlayerId

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = "Match Trophy",
                    tint = GoldTrophy,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = "FINAL LEADERBOARD",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldTrophy,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${room.totalRounds} Rounds Completed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        items(board, key = { it.playerId }) { entry ->
            val medalColor = when (entry.rank) {
                1 -> GoldTrophy
                2 -> SilverMedal
                3 -> BronzeMedal
                else -> TextMuted
            }
            val isTopThree = entry.rank <= 3

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (entry.rank == 1) GoldTrophy.copy(alpha = 0.14f) else ObsidianSurface
                ),
                border = BorderStroke(
                    width = if (isTopThree) 1.5.dp else 1.dp,
                    color = if (isTopThree) medalColor.copy(alpha = 0.7f) else BorderSubtle
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isTopThree) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "Rank ${entry.rank}",
                                tint = medalColor,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            Text(
                                text = "#${entry.rank}",
                                style = MaterialTheme.typography.titleLarge,
                                color = medalColor
                            )
                        }

                        Column {
                            Text(
                                text = if (entry.playerId == myPlayerId) "${entry.nickname} (You)" else entry.nickname,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Imposter ${entry.roundsAsImposter}x • Imp Wins ${entry.roundsWonAsImposter} • Crew Wins ${entry.roundsWonAsCrew}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    Text(
                        text = "${entry.points} pts",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (entry.rank == 1) GoldTrophy else CyanVoice,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isHost) {
                    Button(
                        onClick = onPlayAgain,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldReady,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("play_again_button")
                    ) {
                        Icon(imageVector = Icons.Filled.Replay, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Play Again", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = "Waiting for host to start another match...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedButton(
                    onClick = onLeaveRoom,
                    border = BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("leaderboard_leave_button")
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Leave Room")
                }
            }
        }
    }
}
