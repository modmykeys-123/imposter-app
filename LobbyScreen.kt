package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.config.ServerConfig
import com.example.model.RoomState
import com.example.ui.theme.AmberWarning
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
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LobbyScreen(
    room: RoomState,
    myPlayerId: String,
    isBusy: Boolean,
    onToggleReady: () -> Unit,
    onStartGame: () -> Unit,
    onUpdateSettings: (
        imposterCount: Int?,
        totalRounds: Int?,
        category: String?,
        imposterClue: Boolean?,
        clueTimeSec: Int?,
        discussionTimeSec: Int?,
        votingTimeSec: Int?
    ) -> Unit,
    onShareFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isHost = room.hostId == myPlayerId
    val me = room.players.firstOrNull { it.id == myPlayerId }
    val connectedCount = room.players.count { it.connected }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, BorderSubtle),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = room.settings.roomName,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = if (room.settings.isPublic) "Public Room" else "Private Room",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            color = CyanContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "CODE: ${room.roomCode}",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanVoice,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(room.roomCode))
                                onShareFeedback("Copied code ${room.roomCode}")
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("copy_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy room code",
                                tint = CyanVoice
                            )
                        }
                        IconButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my IMPOSTER game! Room code: ${room.roomCode}"
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Room Code"))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("share_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share room code",
                                tint = TextPrimary
                            )
                        }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Players (${room.players.size}/6)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (connectedCount < 3) {
                            Text(
                                text = "Need ${3 - connectedCount} more to start",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberWarning
                            )
                        }
                    }

                    room.players.forEach { player ->
                        Surface(
                            color = ObsidianSurfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (player.id == myPlayerId) CyanVoice.copy(alpha = 0.5f) else Color.Transparent
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (player.isHost) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = "Host",
                                            tint = GoldTrophy,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = if (player.id == myPlayerId) "${player.nickname} (You)" else player.nickname,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (player.connected) TextPrimary else TextMuted
                                    )
                                }

                                Surface(
                                    color = when {
                                        !player.connected -> CrimsonContainer
                                        player.isHost -> ObsidianSurface
                                        player.isReady -> EmeraldContainer
                                        else -> ObsidianSurface
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (player.isReady && player.connected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = EmeraldReady,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = when {
                                                !player.connected -> "Reconnecting"
                                                player.isHost -> "Host"
                                                player.isReady -> "Ready"
                                                else -> "Waiting"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = when {
                                                !player.connected -> CrimsonImposter
                                                player.isHost -> GoldTrophy
                                                player.isReady -> EmeraldReady
                                                else -> TextMuted
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!isHost && me != null) {
                        OutlinedButton(
                            onClick = onToggleReady,
                            border = BorderStroke(1.5.dp, if (me.isReady) EmeraldReady else CyanVoice),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (me.isReady) EmeraldReady else CyanVoice
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ready_toggle_button")
                        ) {
                            Text(if (me.isReady) "Ready (Tap to Unready)" else "Mark Ready")
                        }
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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (isHost) "Host Settings" else "Match Settings (Host Only)",
                        style = MaterialTheme.typography.titleMedium
                    )

                    // Imposters 1..4 (capped by min(4, players - 2))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Imposters: ${room.settings.imposterCount} (Max ${room.maxImposters} for ${room.players.size} players)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (count in 1..4) {
                                val allowed = count <= room.maxImposters
                                FilterChip(
                                    selected = room.settings.imposterCount == count,
                                    enabled = isHost && allowed,
                                    onClick = {
                                        onUpdateSettings(count, null, null, null, null, null, null)
                                    },
                                    label = { Text("$count") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrimsonContainer,
                                        selectedLabelColor = CrimsonImposter
                                    ),
                                    modifier = Modifier.testTag("imposter_count_$count")
                                )
                            }
                        }
                    }

                    // Rounds 3..10
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Rounds: ${room.settings.totalRounds}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (r in 3..10) {
                                FilterChip(
                                    selected = room.settings.totalRounds == r,
                                    enabled = isHost,
                                    onClick = {
                                        onUpdateSettings(null, r, null, null, null, null, null)
                                    },
                                    label = { Text("$r") },
                                    modifier = Modifier.testTag("rounds_chip_$r")
                                )
                            }
                        }
                    }

                    // Category
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Category: ${room.settings.category}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ServerConfig.CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = room.settings.category == cat,
                                    enabled = isHost,
                                    onClick = {
                                        onUpdateSettings(null, null, cat, null, null, null, null)
                                    },
                                    label = { Text(cat) },
                                    modifier = Modifier.testTag("category_chip_$cat")
                                )
                            }
                        }
                    }

                    // Imposter clue toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Imposter Clue", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Give imposters a shared vague hint",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = room.settings.imposterClue,
                            enabled = isHost,
                            onCheckedChange = { enabled ->
                                onUpdateSettings(null, null, null, enabled, null, null, null)
                            },
                            modifier = Modifier.testTag("imposter_clue_switch")
                        )
                    }

                    // Timers
                    SettingSliderRow(
                        label = "Clue Time",
                        valueText = "${room.settings.clueTimeSec}s",
                        value = room.settings.clueTimeSec.toFloat(),
                        range = 10f..60f,
                        steps = 9,
                        enabled = isHost,
                        onValueChangeFinished = { sec ->
                            onUpdateSettings(null, null, null, null, sec, null, null)
                        }
                    )

                    SettingSliderRow(
                        label = "Discussion Time",
                        valueText = "${room.settings.discussionTimeSec}s",
                        value = room.settings.discussionTimeSec.toFloat(),
                        range = 30f..180f,
                        steps = 9,
                        enabled = isHost,
                        onValueChangeFinished = { sec ->
                            onUpdateSettings(null, null, null, null, null, sec, null)
                        }
                    )

                    SettingSliderRow(
                        label = "Voting Time",
                        valueText = "${room.settings.votingTimeSec}s",
                        value = room.settings.votingTimeSec.toFloat(),
                        range = 15f..60f,
                        steps = 8,
                        enabled = isHost,
                        onValueChangeFinished = { sec ->
                            onUpdateSettings(null, null, null, null, null, null, sec)
                        }
                    )
                }
            }
        }

        if (isHost) {
            item {
                Button(
                    onClick = onStartGame,
                    enabled = room.canStart && !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonImposter),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("start_game_button")
                ) {
                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (room.canStart) "START MATCH" else "NEED 3+ PLAYERS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    onValueChangeFinished: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = CyanVoice)
        }
        Slider(
            value = value,
            onValueChange = { if (enabled) onValueChangeFinished((it / 5f).roundToInt() * 5) },
            valueRange = range,
            steps = steps,
            enabled = enabled
        )
    }
}
