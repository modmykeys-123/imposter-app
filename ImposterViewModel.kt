package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.FeedbackManager
import com.example.data.PreferencesRepository
import com.example.model.AudioRoute
import com.example.model.ConnectionStatus
import com.example.model.GamePhase
import com.example.model.LocalPreferences
import com.example.model.PrivateRole
import com.example.model.PublicRoomItem
import com.example.model.RoomState
import com.example.network.AckResult
import com.example.network.ImposterSocketClient
import com.example.voice.WebRtcVoiceManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

@Immutable
data class ImposterUiState(
    val preferences: LocalPreferences = LocalPreferences(
        nickname = "",
        serverUrl = com.example.config.ServerConfig.DEFAULT_SERVER_URL,
        soundEnabled = true,
        vibrationEnabled = true,
        lastRoomCode = null,
        lastPlayerId = null,
        lastPlayerToken = null
    ),
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val myPlayerId: String? = null,
    val roomState: RoomState? = null,
    val privateRole: PrivateRole? = null,
    val publicRooms: List<PublicRoomItem> = emptyList(),
    val countdownSec: Int = 0,
    val selectedVoteTargetId: String? = null,
    val hasConfirmedVote: Boolean = false,
    val isBusy: Boolean = false,
    val isRefreshingRooms: Boolean = false,
    val healthTestMessage: String? = null,
    val hasMicPermission: Boolean = false,
    val speakingPlayerIds: Set<String> = emptySet(),
    val localMutedPlayerIds: Set<String> = emptySet(),
    val muteAllOthers: Boolean = false,
    val audioRoute: AudioRoute = AudioRoute.SPEAKER,
    val bluetoothAvailable: Boolean = false,
    val hasInternet: Boolean = true,
    val roomClosedError: String? = null
)

class ImposterViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    private val feedback = FeedbackManager(application)
    private val socketClient = ImposterSocketClient()
    private val voiceManager = WebRtcVoiceManager(
        context = application,
        socketClient = socketClient,
        onVoiceError = { msg -> _snackbarMessages.tryEmit(msg) }
    )

    private val _uiState = MutableStateFlow(ImposterUiState())
    val uiState: StateFlow<ImposterUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var lastPhaseObserved: GamePhase? = null
    private var lastSpeakerObserved: String? = null
    private var lastRoundResultId: Int? = null
    private var lastActionTimestampMs: Long = 0L

    init {
        _uiState.update { it.copy(hasInternet = isNetworkAvailable()) }

        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                feedback.soundEnabled = prefs.soundEnabled
                feedback.vibrationEnabled = prefs.vibrationEnabled
                _uiState.update { it.copy(preferences = prefs) }
                if (_uiState.value.connectionStatus == ConnectionStatus.DISCONNECTED) {
                    connectToServer(prefs.serverUrl)
                }
            }
        }

        viewModelScope.launch {
            socketClient.connectionStatus.collect { status ->
                val netOk = isNetworkAvailable()
                val effectiveStatus = if (!netOk) ConnectionStatus.OFFLINE else status
                _uiState.update { it.copy(connectionStatus = effectiveStatus, hasInternet = netOk) }
                if (status == ConnectionStatus.CONNECTED) {
                    refreshPublicRooms()
                }
            }
        }

        viewModelScope.launch {
            socketClient.publicRooms.collect { rooms ->
                _uiState.update { it.copy(publicRooms = rooms) }
            }
        }

        viewModelScope.launch {
            socketClient.privateRole.collect { role ->
                _uiState.update { it.copy(privateRole = role) }
            }
        }

        viewModelScope.launch {
            socketClient.roomState.collect { room ->
                onRoomStateReceived(room)
            }
        }

        viewModelScope.launch {
            socketClient.notices.collect { notice ->
                _snackbarMessages.tryEmit(notice)
            }
        }

        viewModelScope.launch {
            socketClient.webrtcSignals.collect { sig ->
                voiceManager.handleSignal(sig)
            }
        }

        viewModelScope.launch {
            socketClient.reconnectedTick.collect {
                attemptSessionRestore()
            }
        }

        viewModelScope.launch {
            voiceManager.hasMicPermission.collect { granted ->
                _uiState.update { it.copy(hasMicPermission = granted) }
            }
        }

        viewModelScope.launch {
            voiceManager.speakingPlayerIds.collect { ids ->
                _uiState.update { it.copy(speakingPlayerIds = ids) }
            }
        }

        viewModelScope.launch {
            voiceManager.localMutedPlayerIds.collect { ids ->
                _uiState.update { it.copy(localMutedPlayerIds = ids) }
            }
        }

        viewModelScope.launch {
            voiceManager.muteAllOthers.collect { muted ->
                _uiState.update { it.copy(muteAllOthers = muted) }
            }
        }

        viewModelScope.launch {
            voiceManager.audioRoute.collect { route ->
                _uiState.update { it.copy(audioRoute = route) }
            }
        }

        viewModelScope.launch {
            voiceManager.bluetoothAvailable.collect { bt ->
                _uiState.update { it.copy(bluetoothAvailable = bt) }
            }
        }

        // Countdown ticker synced with server clock offset
        viewModelScope.launch {
            while (true) {
                val room = _uiState.value.roomState
                val endsAt = room?.phaseEndsAt
                if (endsAt != null) {
                    val syncedNow = System.currentTimeMillis() + socketClient.serverTimeOffsetMs.value
                    val remaining = ((endsAt - syncedNow + 999L) / 1000L).toInt().coerceAtLeast(0)
                    _uiState.update { it.copy(countdownSec = remaining) }
                } else if (_uiState.value.countdownSec != 0) {
                    _uiState.update { it.copy(countdownSec = 0) }
                }
                delay(250L)
            }
        }
    }

    private fun onRoomStateReceived(room: RoomState?) {
        if (room == null) {
            lastPhaseObserved = null
            lastSpeakerObserved = null
            lastRoundResultId = null
            _uiState.update {
                it.copy(
                    roomState = null,
                    selectedVoteTargetId = null,
                    hasConfirmedVote = false
                )
            }
            return
        }

        val myId = _uiState.value.myPlayerId
        val me = room.players.firstOrNull { it.id == myId }

        // Feedback cues on phase/speaker transitions
        if (room.phase != lastPhaseObserved) {
            when (room.phase) {
                GamePhase.ROLE_REVEAL -> feedback.onReveal()
                GamePhase.VOTING -> feedback.onVotingStart()
                GamePhase.ROUND_RESULT -> {
                    val rr = room.lastRoundResult
                    if (rr != null && rr.round != lastRoundResultId) {
                        lastRoundResultId = rr.round
                        feedback.onRoundWin(rr.winner == "CREW")
                    }
                }
                else -> {}
            }
            if (room.phase != GamePhase.VOTING) {
                _uiState.update { it.copy(selectedVoteTargetId = null, hasConfirmedVote = false) }
            }
            lastPhaseObserved = room.phase
        }

        if (room.phase == GamePhase.CLUE_TURNS && room.currentSpeakerId != null && room.currentSpeakerId != lastSpeakerObserved) {
            if (room.currentSpeakerId == myId) {
                feedback.onTurnStart()
            }
            lastSpeakerObserved = room.currentSpeakerId
        } else if (room.phase != GamePhase.CLUE_TURNS) {
            lastSpeakerObserved = null
        }

        _uiState.update {
            it.copy(
                roomState = room,
                hasConfirmedVote = me?.hasVoted == true,
                roomClosedError = null
            )
        }

        if (myId != null) {
            voiceManager.syncPeers(
                myPlayerId = myId,
                players = room.players,
                allowedIds = room.allowedSpeakerIds,
                micEnabledForMe = me?.micOn == true
            )
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun connectToServer(serverUrl: String = _uiState.value.preferences.serverUrl) {
        val netOk = isNetworkAvailable()
        _uiState.update { it.copy(hasInternet = netOk) }
        if (!netOk) {
            _uiState.update { it.copy(connectionStatus = ConnectionStatus.OFFLINE) }
            return
        }
        socketClient.connect(serverUrl)
    }

    fun updateNicknameLocal(nick: String) {
        viewModelScope.launch {
            prefsRepo.setNickname(nick)
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSoundEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setVibrationEnabled(enabled) }
    }

    fun updateServerUrl(newUrl: String) {
        viewModelScope.launch {
            val clean = newUrl.trim().removeSuffix("/")
            if (clean.isEmpty()) return@launch
            prefsRepo.setServerUrl(clean)
            socketClient.connect(clean)
            testServerHealth(clean)
        }
    }

    fun testServerHealth(url: String = _uiState.value.preferences.serverUrl) {
        viewModelScope.launch {
            _uiState.update { it.copy(healthTestMessage = "Checking server...") }
            val result = socketClient.checkHealth(url)
            _uiState.update {
                it.copy(
                    healthTestMessage = result.fold(
                        onSuccess = { ms -> "Online (${ms}ms latency)" },
                        onFailure = { err -> "Unreachable: ${err.message}" }
                    )
                )
            }
        }
    }

    fun refreshPublicRooms() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingRooms = true) }
            val res = socketClient.listPublicRooms()
            if (res is AckResult.Failure && _uiState.value.connectionStatus == ConnectionStatus.CONNECTED) {
                _snackbarMessages.tryEmit(res.error)
            }
            _uiState.update { it.copy(isRefreshingRooms = false) }
        }
    }

    private fun canTriggerAction(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastActionTimestampMs < 350L || _uiState.value.isBusy) return false
        lastActionTimestampMs = now
        return true
    }

    fun createRoom(nickname: String, roomName: String, isPublic: Boolean, onSuccess: () -> Unit) {
        if (!canTriggerAction()) return
        val cleanNick = nickname.trim()
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            prefsRepo.setNickname(cleanNick)
            when (val res = socketClient.createRoom(cleanNick, roomName.trim(), isPublic)) {
                is AckResult.Success -> {
                    prefsRepo.saveRoomSession(res.data.roomCode, res.data.playerId, res.data.playerToken)
                    _uiState.update { it.copy(myPlayerId = res.data.playerId, roomClosedError = null) }
                    onRoomStateReceived(res.data.roomState)
                    feedback.onTap()
                    onSuccess()
                }
                is AckResult.Failure -> _snackbarMessages.tryEmit(res.error)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun joinRoom(roomCode: String, nickname: String, onSuccess: () -> Unit) {
        if (!canTriggerAction()) return
        val cleanNick = nickname.trim()
        val cleanCode = roomCode.trim().uppercase()
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            prefsRepo.setNickname(cleanNick)
            when (val res = socketClient.joinRoom(cleanCode, cleanNick)) {
                is AckResult.Success -> {
                    prefsRepo.saveRoomSession(res.data.roomCode, res.data.playerId, res.data.playerToken)
                    _uiState.update { it.copy(myPlayerId = res.data.playerId, roomClosedError = null) }
                    onRoomStateReceived(res.data.roomState)
                    feedback.onTap()
                    onSuccess()
                }
                is AckResult.Failure -> _snackbarMessages.tryEmit(res.error)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun attemptSessionRestore(onRestored: (() -> Unit)? = null) {
        viewModelScope.launch {
            val prefs = prefsRepo.getSnapshot()
            val code = prefs.lastRoomCode ?: return@launch
            val pid = prefs.lastPlayerId ?: return@launch
            val token = prefs.lastPlayerToken ?: return@launch
            when (val res = socketClient.reconnectRoom(code, pid, token)) {
                is AckResult.Success -> {
                    _uiState.update { it.copy(myPlayerId = res.data.playerId, roomClosedError = null) }
                    onRoomStateReceived(res.data.roomState)
                    voiceManager.onReconnectedToRoom()
                    onRestored?.invoke()
                }
                is AckResult.Failure -> {
                    if (_uiState.value.roomState != null) {
                        _uiState.update { it.copy(roomClosedError = res.error) }
                    }
                    prefsRepo.clearRoomSession()
                    voiceManager.leaveVoiceRoom()
                    socketClient.clearLocalRoomState()
                }
            }
        }
    }

    fun leaveRoom(onLeft: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            socketClient.leaveRoom()
            prefsRepo.clearRoomSession()
            voiceManager.leaveVoiceRoom()
            _uiState.update {
                it.copy(
                    myPlayerId = null,
                    roomState = null,
                    privateRole = null,
                    roomClosedError = null,
                    isBusy = false
                )
            }
            onLeft()
        }
    }

    fun clearRoomClosedError() {
        _uiState.update { it.copy(roomClosedError = null) }
    }

    fun toggleReady() {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            val res = socketClient.toggleReady()
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
            else feedback.onTap()
        }
    }

    fun updateSettings(
        imposterCount: Int? = null,
        totalRounds: Int? = null,
        category: String? = null,
        imposterClue: Boolean? = null,
        clueTimeSec: Int? = null,
        discussionTimeSec: Int? = null,
        votingTimeSec: Int? = null
    ) {
        val payload = JSONObject()
        imposterCount?.let { payload.put("imposterCount", it) }
        totalRounds?.let { payload.put("totalRounds", it) }
        category?.let { payload.put("category", it) }
        imposterClue?.let { payload.put("imposterClue", it) }
        clueTimeSec?.let { payload.put("clueTimeSec", it) }
        discussionTimeSec?.let { payload.put("discussionTimeSec", it) }
        votingTimeSec?.let { payload.put("votingTimeSec", it) }

        viewModelScope.launch {
            val res = socketClient.updateSettings(payload)
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
        }
    }

    fun startGame() {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val res = socketClient.startGame()
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
            else feedback.onTap()
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun doneTurn() {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            val res = socketClient.doneTurn()
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
            else feedback.onTap()
        }
    }

    fun sendTypedClue(clue: String) {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            val res = socketClient.sendTypedClue(clue)
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
            else feedback.onTap()
        }
    }

    fun toggleReadyToVote() {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            val res = socketClient.toggleReadyToVote()
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
            else feedback.onTap()
        }
    }

    fun skipToVoting() {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            val res = socketClient.skipToVoting()
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
            else feedback.onTap()
        }
    }

    fun selectVoteCandidate(targetId: String) {
        if (_uiState.value.hasConfirmedVote) return
        _uiState.update { it.copy(selectedVoteTargetId = targetId) }
        feedback.onTap()
        viewModelScope.launch {
            socketClient.submitVote(targetId, confirm = false)
        }
    }

    fun confirmVote() {
        val targetId = _uiState.value.selectedVoteTargetId ?: return
        if (!canTriggerAction()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            when (val res = socketClient.submitVote(targetId, confirm = true)) {
                is AckResult.Success -> {
                    _uiState.update { it.copy(hasConfirmedVote = true) }
                    feedback.onTap()
                }
                is AckResult.Failure -> _snackbarMessages.tryEmit(res.error)
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun submitImposterGuess(guess: String) {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val res = socketClient.submitImposterGuess(guess)
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
            else feedback.onTap()
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun nextRound() {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            val res = socketClient.nextRound()
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
        }
    }

    fun playAgain() {
        if (!canTriggerAction()) return
        viewModelScope.launch {
            val res = socketClient.playAgain()
            if (res is AckResult.Failure) _snackbarMessages.tryEmit(res.error)
            else feedback.onTap()
        }
    }

    fun onMicPermissionResult(granted: Boolean) {
        voiceManager.onPermissionUpdated(granted)
        if (!granted) {
            _snackbarMessages.tryEmit("Microphone denied. You can still play and vote without voice.")
        }
    }

    fun toggleMic() {
        val room = _uiState.value.roomState ?: return
        val myId = _uiState.value.myPlayerId ?: return
        val me = room.players.firstOrNull { it.id == myId } ?: return
        val wantOn = !me.micOn
        if (wantOn && !voiceManager.checkMicPermission()) {
            _snackbarMessages.tryEmit("Grant microphone permission to speak.")
            return
        }
        viewModelScope.launch {
            val res = socketClient.setMicState(wantOn)
            if (res is AckResult.Failure) {
                _snackbarMessages.tryEmit(res.error)
            } else {
                feedback.onTap()
            }
        }
    }

    fun toggleMutePlayer(playerId: String) {
        voiceManager.toggleLocalMutePeer(playerId)
        feedback.onTap()
    }

    fun toggleMuteAllOthers() {
        voiceManager.toggleMuteAllOthers()
        feedback.onTap()
    }

    fun toggleAudioRoute() {
        voiceManager.toggleAudioRoute()
        feedback.onTap()
    }

    fun onAppForegrounded() {
        val netOk = isNetworkAvailable()
        _uiState.update { it.copy(hasInternet = netOk) }
        if (netOk && _uiState.value.connectionStatus != ConnectionStatus.CONNECTED) {
            connectToServer()
        } else if (netOk && _uiState.value.roomState != null) {
            attemptSessionRestore()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
        socketClient.disconnect()
    }
}
