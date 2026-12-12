package com.example.network

import com.example.model.ConnectionStatus
import com.example.model.JsonParsers
import com.example.model.PrivateRole
import com.example.model.PublicRoomItem
import com.example.model.RoomState
import com.example.model.WebRtcSignal
import io.socket.client.Ack
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URISyntaxException
import java.util.concurrent.TimeUnit

sealed class AckResult<out T> {
    data class Success<T>(val data: T) : AckResult<T>()
    data class Failure(val error: String) : AckResult<Nothing>()
}

data class SessionJoinResult(
    val roomCode: String,
    val playerId: String,
    val playerToken: String,
    val roomState: RoomState
)

data class ReconnectResult(
    val roomCode: String,
    val playerId: String,
    val roomState: RoomState,
    val privateRole: PrivateRole?
)

class ImposterSocketClient {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private var socket: Socket? = null
    private var currentServerUrl: String = ""

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _roomState = MutableStateFlow<RoomState?>(null)
    val roomState: StateFlow<RoomState?> = _roomState.asStateFlow()

    private val _privateRole = MutableStateFlow<PrivateRole?>(null)
    val privateRole: StateFlow<PrivateRole?> = _privateRole.asStateFlow()

    private val _publicRooms = MutableStateFlow<List<PublicRoomItem>>(emptyList())
    val publicRooms: StateFlow<List<PublicRoomItem>> = _publicRooms.asStateFlow()

    private val _serverTimeOffsetMs = MutableStateFlow(0L)
    val serverTimeOffsetMs: StateFlow<Long> = _serverTimeOffsetMs.asStateFlow()

    private val _notices = MutableSharedFlow<String>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val notices: SharedFlow<String> = _notices.asSharedFlow()

    private val _webrtcSignals = MutableSharedFlow<WebRtcSignal>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val webrtcSignals: SharedFlow<WebRtcSignal> = _webrtcSignals.asSharedFlow()

    private val _reconnectedTick = MutableSharedFlow<Unit>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val reconnectedTick: SharedFlow<Unit> = _reconnectedTick.asSharedFlow()

    suspend fun checkHealth(serverUrl: String): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = serverUrl.trim().removeSuffix("/")
            val req = Request.Builder().url("$clean/health").get().build()
            val t0 = System.currentTimeMillis()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val latency = System.currentTimeMillis() - t0
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val serverNow = json.optLong("serverNow", System.currentTimeMillis())
                _serverTimeOffsetMs.value = serverNow - System.currentTimeMillis()
                latency
            }
        }
    }

    fun connect(serverUrl: String) {
        val normalized = serverUrl.trim().removeSuffix("/")
        if (normalized.isEmpty()) {
            _connectionStatus.value = ConnectionStatus.UNREACHABLE
            return
        }
        if (socket != null && currentServerUrl == normalized && socket?.connected() == true) {
            return
        }
        disconnect()
        currentServerUrl = normalized
        _connectionStatus.value = ConnectionStatus.CONNECTING

        val opts = IO.Options.builder()
            .setTransports(arrayOf("websocket", "polling"))
            .setReconnection(true)
            .setReconnectionAttempts(Int.MAX_VALUE)
            .setReconnectionDelay(1000)
            .setReconnectionDelayMax(5000)
            .setTimeout(8000)
            .build()

        val newSocket = try {
            IO.socket(normalized, opts)
        } catch (e: URISyntaxException) {
            _connectionStatus.value = ConnectionStatus.UNREACHABLE
            _notices.tryEmit("Invalid server URL: ${e.message}")
            return
        }

        registerListeners(newSocket)
        socket = newSocket
        newSocket.connect()
    }

    private fun registerListeners(s: Socket) {
        var hadConnectedOnce = false

        s.on(Socket.EVENT_CONNECT) {
            val wasReconnect = hadConnectedOnce
            hadConnectedOnce = true
            _connectionStatus.value = ConnectionStatus.CONNECTED
            if (wasReconnect) {
                _reconnectedTick.tryEmit(Unit)
            }
        }

        s.on(Socket.EVENT_DISCONNECT) {
            _connectionStatus.value = ConnectionStatus.RECONNECTING
        }

        s.on(Socket.EVENT_CONNECT_ERROR) {
            _connectionStatus.value = ConnectionStatus.UNREACHABLE
        }

        s.on("publicRoomsUpdated") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            _publicRooms.value = JsonParsers.parsePublicRooms(obj.optJSONArray("rooms"))
        }

        s.on("roomState") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val parsed = JsonParsers.parseRoomState(obj)
            _serverTimeOffsetMs.value = parsed.serverNow - System.currentTimeMillis()
            _roomState.value = parsed
        }

        s.on("privateRole") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            _privateRole.value = JsonParsers.parsePrivateRole(obj)
        }

        s.on("phaseChange") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val serverNow = obj.optLong("serverNow", 0L)
            if (serverNow > 0L) {
                _serverTimeOffsetMs.value = serverNow - System.currentTimeMillis()
            }
            val msg = obj.optString("message", "")
            if (msg.isNotEmpty()) _notices.tryEmit(msg)
        }

        s.on("settingsAdjusted") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val reason = obj.optString("reason", "")
            if (reason.isNotEmpty()) _notices.tryEmit(reason)
        }

        s.on("systemNotice") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val msg = obj.optString("message", "")
            if (msg.isNotEmpty()) _notices.tryEmit(msg)
        }

        s.on("error") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val msg = obj.optString("message", obj.optString("error", ""))
            if (msg.isNotEmpty()) _notices.tryEmit(msg)
        }

        s.on("webrtcOffer") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val sdpObj = obj.optJSONObject("sdp") ?: return@on
            _webrtcSignals.tryEmit(
                WebRtcSignal(
                    type = "offer",
                    fromPlayerId = obj.optString("fromPlayerId"),
                    sdpType = sdpObj.optString("type"),
                    sdp = sdpObj.optString("sdp"),
                    candidateMid = null,
                    candidateMLineIndex = null,
                    candidateSdp = null
                )
            )
        }

        s.on("webrtcAnswer") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val sdpObj = obj.optJSONObject("sdp") ?: return@on
            _webrtcSignals.tryEmit(
                WebRtcSignal(
                    type = "answer",
                    fromPlayerId = obj.optString("fromPlayerId"),
                    sdpType = sdpObj.optString("type"),
                    sdp = sdpObj.optString("sdp"),
                    candidateMid = null,
                    candidateMLineIndex = null,
                    candidateSdp = null
                )
            )
        }

        s.on("webrtcIce") { args ->
            val obj = args.firstOrNull() as? JSONObject ?: return@on
            val candObj = obj.optJSONObject("candidate") ?: return@on
            _webrtcSignals.tryEmit(
                WebRtcSignal(
                    type = "ice",
                    fromPlayerId = obj.optString("fromPlayerId"),
                    sdpType = null,
                    sdp = null,
                    candidateMid = candObj.optString("sdpMid"),
                    candidateMLineIndex = candObj.optInt("sdpMLineIndex", 0),
                    candidateSdp = candObj.optString("candidate")
                )
            )
        }
    }

    fun clearLocalRoomState() {
        _roomState.value = null
        _privateRole.value = null
    }

    fun disconnect() {
        socket?.off()
        socket?.disconnect()
        socket = null
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
    }

    private suspend fun emitWithAck(event: String, payload: JSONObject = JSONObject()): AckResult<JSONObject> {
        val activeSocket = socket
        if (activeSocket == null || !activeSocket.connected()) {
            return AckResult.Failure("Not connected to server.")
        }
        val deferred = CompletableDeferred<AckResult<JSONObject>>()
        activeSocket.emit(event, payload, Ack { args ->
            val resp = args.firstOrNull() as? JSONObject
            if (resp == null) {
                deferred.complete(AckResult.Failure("Empty response from server."))
            } else if (resp.optBoolean("ok", false)) {
                deferred.complete(AckResult.Success(resp))
            } else {
                deferred.complete(AckResult.Failure(resp.optString("error", "Request rejected.")))
            }
        })
        return try {
            withTimeout(8000L) { deferred.await() }
        } catch (_: Throwable) {
            AckResult.Failure("Server request timed out.")
        }
    }

    suspend fun listPublicRooms(): AckResult<List<PublicRoomItem>> {
        return when (val res = emitWithAck("listPublicRooms")) {
            is AckResult.Success -> {
                val list = JsonParsers.parsePublicRooms(res.data.optJSONArray("rooms"))
                _publicRooms.value = list
                AckResult.Success(list)
            }
            is AckResult.Failure -> res
        }
    }

    suspend fun createRoom(nickname: String, roomName: String, isPublic: Boolean): AckResult<SessionJoinResult> {
        val payload = JSONObject()
            .put("nickname", nickname)
            .put("roomName", roomName)
            .put("isPublic", isPublic)
        return when (val res = emitWithAck("createRoom", payload)) {
            is AckResult.Success -> {
                val state = JsonParsers.parseRoomState(res.data.getJSONObject("roomState"))
                _roomState.value = state
                _privateRole.value = null
                _serverTimeOffsetMs.value = state.serverNow - System.currentTimeMillis()
                AckResult.Success(
                    SessionJoinResult(
                        roomCode = res.data.optString("roomCode"),
                        playerId = res.data.optString("playerId"),
                        playerToken = res.data.optString("playerToken"),
                        roomState = state
                    )
                )
            }
            is AckResult.Failure -> res
        }
    }

    suspend fun joinRoom(roomCode: String, nickname: String): AckResult<SessionJoinResult> {
        val payload = JSONObject()
            .put("roomCode", roomCode)
            .put("nickname", nickname)
        return when (val res = emitWithAck("joinRoom", payload)) {
            is AckResult.Success -> {
                val state = JsonParsers.parseRoomState(res.data.getJSONObject("roomState"))
                _roomState.value = state
                _privateRole.value = null
                _serverTimeOffsetMs.value = state.serverNow - System.currentTimeMillis()
                AckResult.Success(
                    SessionJoinResult(
                        roomCode = res.data.optString("roomCode"),
                        playerId = res.data.optString("playerId"),
                        playerToken = res.data.optString("playerToken"),
                        roomState = state
                    )
                )
            }
            is AckResult.Failure -> res
        }
    }

    suspend fun reconnectRoom(roomCode: String, playerId: String, playerToken: String): AckResult<ReconnectResult> {
        val payload = JSONObject()
            .put("roomCode", roomCode)
            .put("playerId", playerId)
            .put("playerToken", playerToken)
        return when (val res = emitWithAck("reconnectRoom", payload)) {
            is AckResult.Success -> {
                val state = JsonParsers.parseRoomState(res.data.getJSONObject("roomState"))
                val roleObj = res.data.optJSONObject("privateRole")
                val role = roleObj?.let { JsonParsers.parsePrivateRole(it) }
                _roomState.value = state
                _privateRole.value = role
                _serverTimeOffsetMs.value = state.serverNow - System.currentTimeMillis()
                AckResult.Success(
                    ReconnectResult(
                        roomCode = res.data.optString("roomCode"),
                        playerId = res.data.optString("playerId"),
                        roomState = state,
                        privateRole = role
                    )
                )
            }
            is AckResult.Failure -> res
        }
    }

    suspend fun leaveRoom(): AckResult<Unit> {
        val res = emitWithAck("leaveRoom")
        clearLocalRoomState()
        return when (res) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> res
        }
    }

    suspend fun toggleReady(): AckResult<Unit> =
        when (val r = emitWithAck("toggleReady")) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun updateSettings(payload: JSONObject): AckResult<Unit> =
        when (val r = emitWithAck("updateSettings", payload)) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun startGame(): AckResult<Unit> =
        when (val r = emitWithAck("startGame")) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun doneTurn(): AckResult<Unit> =
        when (val r = emitWithAck("doneTurn")) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun sendTypedClue(clue: String): AckResult<Unit> =
        when (val r = emitWithAck("typedClue", JSONObject().put("clue", clue))) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun toggleReadyToVote(): AckResult<Unit> =
        when (val r = emitWithAck("readyToVote")) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun skipToVoting(): AckResult<Unit> =
        when (val r = emitWithAck("skipToVoting")) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun submitVote(targetPlayerId: String, confirm: Boolean): AckResult<Unit> =
        when (
            val r = emitWithAck(
                "submitVote",
                JSONObject()
                    .put("targetPlayerId", targetPlayerId)
                    .put("confirm", confirm)
            )
        ) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun submitImposterGuess(guess: String): AckResult<Unit> =
        when (val r = emitWithAck("imposterGuess", JSONObject().put("guess", guess))) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun nextRound(): AckResult<Unit> =
        when (val r = emitWithAck("nextRound")) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun playAgain(): AckResult<Unit> =
        when (val r = emitWithAck("playAgain")) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    suspend fun setMicState(micOn: Boolean): AckResult<Unit> =
        when (val r = emitWithAck("setMicState", JSONObject().put("micOn", micOn))) {
            is AckResult.Success -> AckResult.Success(Unit)
            is AckResult.Failure -> r
        }

    fun sendWebRtcOffer(toPlayerId: String, type: String, sdp: String) {
        val payload = JSONObject()
            .put("toPlayerId", toPlayerId)
            .put("sdp", JSONObject().put("type", type).put("sdp", sdp))
        socket?.emit("webrtcOffer", payload)
    }

    fun sendWebRtcAnswer(toPlayerId: String, type: String, sdp: String) {
        val payload = JSONObject()
            .put("toPlayerId", toPlayerId)
            .put("sdp", JSONObject().put("type", type).put("sdp", sdp))
        socket?.emit("webrtcAnswer", payload)
    }

    fun sendWebRtcIce(toPlayerId: String, sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        val payload = JSONObject()
            .put("toPlayerId", toPlayerId)
            .put(
                "candidate",
                JSONObject()
                    .put("sdpMid", sdpMid)
                    .put("sdpMLineIndex", sdpMLineIndex)
                    .put("candidate", candidate)
            )
        socket?.emit("webrtcIce", payload)
    }
}
