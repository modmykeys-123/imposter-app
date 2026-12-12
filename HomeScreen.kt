package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ConnectionStatus
import com.example.model.PublicRoomItem
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.JoinByCodeDialog
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CrimsonImposter
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanVoice
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ImposterUiState

@Composable
fun HomeScreen(
    uiState: ImposterUiState,
    onNicknameChange: (String) -> Unit,
    onOpenCreateRoom: (String) -> Unit,
    onJoinRoom: (String, String) -> Unit,
    onRefreshRooms: () -> Unit,
    onRetryConnect: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var nicknameInput by remember(uiState.preferences.nickname) {
        mutableStateOf(uiState.preferences.nickname)
    }
    var showJoinDialog by remember { mutableStateOf(false) }

    val trimmedNick = nicknameInput.trim()
    val nickValid = trimmedNick.codePointCount(0, trimmedNick.length) in 2..12

    if (showJoinDialog) {
        JoinByCodeDialog(
            isBusy = uiState.isBusy,
            onDismiss = { showJoinDialog = false },
            onJoin = { code ->
                showJoinDialog = false
                onJoinRoom(code, trimmedNick)
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "IMPOSTER",
                            style = MaterialTheme.typography.headlineLarge,
                            color = CrimsonImposter
                        )
                        Text(
                            text = "Social Word Deduction",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ConnectionStatusPill(status = uiState.connectionStatus)
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Settings",
                                tint = TextPrimary
                            )
                        }
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_imposter_banner_1797067260741),
                        contentDescription = "Imposter party table illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.88f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Bluff with your voice. Catch the liar.",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "3-6 players • Real-time audio • Live scoring",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CyanVoice
                        )
                    }
                }
            }

            if (uiState.connectionStatus == ConnectionStatus.OFFLINE ||
                uiState.connectionStatus == ConnectionStatus.UNREACHABLE
            ) {
                item {
                    val offline = !uiState.hasInternet || uiState.connectionStatus == ConnectionStatus.OFFLINE
                    FriendlyErrorCard(
                        title = if (offline) "No Internet Connection" else "Server Unreachable",
                        message = if (offline) {
                            "Connect to Wi-Fi or cellular data to create or join an online room."
                        } else {
                            "Could not reach ${uiState.preferences.serverUrl}. Tap Retry or update the Server URL in Settings."
                        },
                        isOffline = offline,
                        actionLabel = "Retry Connection",
                        onAction = onRetryConnect
                    )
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = nicknameInput,
                            onValueChange = { raw ->
                                if (raw.codePointCount(0, raw.length) <= 12) {
                                    nicknameInput = raw
                                    onNicknameChange(raw)
                                }
                            },
                            label = { Text("Nickname (2-12 chars)") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Filled.Person, contentDescription = null)
                            },
                            singleLine = true,
                            isError = nicknameInput.isNotEmpty() && !nickValid,
                            supportingText = {
                                if (nicknameInput.isNotEmpty() && !nickValid) {
                                    Text("Enter 2 to 12 characters")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nickname_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { onOpenCreateRoom(trimmedNick) },
                                enabled = nickValid && uiState.connectionStatus == ConnectionStatus.CONNECTED && !uiState.isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonImposter),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("create_room_button")
                            ) {
                                Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create", style = MaterialTheme.typography.labelLarge)
                            }

                            OutlinedButton(
                                onClick = { showJoinDialog = true },
                                enabled = nickValid && uiState.connectionStatus == ConnectionStatus.CONNECTED && !uiState.isBusy,
                                border = BorderStroke(1.5.dp, CyanVoice),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanVoice),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("join_with_code_button")
                            ) {
                                Icon(imageVector = Icons.Filled.Key, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Join Code", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Public Rooms",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    IconButton(
                        onClick = onRefreshRooms,
                        enabled = !uiState.isRefreshingRooms,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("refresh_rooms_button")
                    ) {
                        if (uiState.isRefreshingRooms) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh public rooms",
                                tint = CyanVoice
                            )
                        }
                    }
                }
            }

            if (uiState.publicRooms.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                        border = BorderStroke(1.dp, BorderSubtle),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Group,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "No public rooms open yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Tap Create to start a room and invite friends!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(uiState.publicRooms, key = { it.roomCode }) { room ->
                    PublicRoomRow(
                        room = room,
                        canJoin = nickValid && room.joinable && !uiState.isBusy && uiState.connectionStatus == ConnectionStatus.CONNECTED,
                        onJoinClick = { onJoinRoom(room.roomCode, trimmedNick) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PublicRoomRow(
    room: PublicRoomItem,
    canJoin: Boolean,
    onJoinClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(1.dp, BorderSubtle),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("public_room_card_${room.roomCode}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = room.roomName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Host: ${room.hostName} • ${room.playerCount}/${room.maxPlayers} players",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Surface(
                    color = if (room.joinable) CyanContainer else ObsidianSurfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (room.joinable) "Open in Lobby" else room.phase.displayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (room.joinable) EmeraldReady else TextMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
                onClick = onJoinClick,
                enabled = canJoin,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanVoice,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("join_public_${room.roomCode}")
            ) {
                Text("Join", fontWeight = FontWeight.Bold)
            }
        }
    }
}
