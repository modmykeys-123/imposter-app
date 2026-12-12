package com.example.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.config.ServerConfig
import com.example.model.AudioRoute
import com.example.model.PlayerInfo
import com.example.model.WebRtcSignal
import com.example.network.ImposterSocketClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ConcurrentHashMap

class WebRtcVoiceManager(
    context: Context,
    private val socketClient: ImposterSocketClient,
    private val onVoiceError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private val peerConnections = ConcurrentHashMap<String, PeerConnection>()
    private val remoteAudioTracks = ConcurrentHashMap<String, AudioTrack>()
    private val pendingIceCandidates = ConcurrentHashMap<String, MutableList<IceCandidate>>()

    private var localPlayerId: String? = null
    private var desiredMicOn: Boolean = false
    private var allowedSpeakerIds: Set<String> = emptySet()
    private var statsJob: Job? = null
    private var activeRoomPlayers: List<PlayerInfo> = emptyList()

    private val _hasMicPermission = MutableStateFlow(queryMicPermission())
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private val _speakingPlayerIds = MutableStateFlow<Set<String>>(emptySet())
    val speakingPlayerIds: StateFlow<Set<String>> = _speakingPlayerIds.asStateFlow()

    private val _localMutedPlayerIds = MutableStateFlow<Set<String>>(emptySet())
    val localMutedPlayerIds: StateFlow<Set<String>> = _localMutedPlayerIds.asStateFlow()

    private val _muteAllOthers = MutableStateFlow(false)
    val muteAllOthers: StateFlow<Boolean> = _muteAllOthers.asStateFlow()

    private val _audioRoute = MutableStateFlow(AudioRoute.SPEAKER)
    val audioRoute: StateFlow<AudioRoute> = _audioRoute.asStateFlow()

    private val _bluetoothAvailable = MutableStateFlow(false)
    val bluetoothAvailable: StateFlow<Boolean> = _bluetoothAvailable.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshBluetoothAvailability()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshBluetoothAvailability()
            if (!_bluetoothAvailable.value && _audioRoute.value == AudioRoute.BLUETOOTH) {
                setAudioRoute(AudioRoute.SPEAKER)
            }
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        refreshBluetoothAvailability()
    }

    private fun queryMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun checkMicPermission(): Boolean {
        val granted = queryMicPermission()
        _hasMicPermission.value = granted
        return granted
    }

    fun onPermissionUpdated(granted: Boolean) {
        _hasMicPermission.value = granted
        if (granted && factory == null && localPlayerId != null) {
            ensureInitialized()
            rebuildMeshForCurrentPlayers()
        } else if (!granted) {
            desiredMicOn = false
            localAudioTrack?.setEnabled(false)
        }
    }

    private fun refreshBluetoothAvailability() {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasBt = devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
        }
        _bluetoothAvailable.value = hasBt
    }

    fun setAudioRoute(route: AudioRoute) {
        _audioRoute.value = route
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = audioManager.availableCommunicationDevices
                val target = when (route) {
                    AudioRoute.BLUETOOTH -> devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                    AudioRoute.SPEAKER -> devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    AudioRoute.EARPIECE -> devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                }
                if (target != null) {
                    audioManager.setCommunicationDevice(target)
                } else {
                    audioManager.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                when (route) {
                    AudioRoute.BLUETOOTH -> {
                        audioManager.isSpeakerphoneOn = false
                        audioManager.startBluetoothSco()
                        audioManager.isBluetoothScoOn = true
                    }
                    AudioRoute.SPEAKER -> {
                        audioManager.stopBluetoothSco()
                        audioManager.isBluetoothScoOn = false
                        audioManager.isSpeakerphoneOn = true
                    }
                    AudioRoute.EARPIECE -> {
                        audioManager.stopBluetoothSco()
                        audioManager.isBluetoothScoOn = false
                        audioManager.isSpeakerphoneOn = false
                    }
                }
            }
        } catch (_: Throwable) {
            // Audio routing varies across OEMs; avoid crashing
        }
    }

    fun toggleAudioRoute() {
        val next = when (_audioRoute.value) {
            AudioRoute.SPEAKER -> if (_bluetoothAvailable.value) AudioRoute.BLUETOOTH else AudioRoute.EARPIECE
            AudioRoute.BLUETOOTH -> AudioRoute.EARPIECE
            AudioRoute.EARPIECE -> AudioRoute.SPEAKER
        }
        setAudioRoute(next)
    }

    private fun ensureInitialized() {
        if (factory != null) return
        try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val adm = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                    override fun onWebRtcAudioRecordInitError(errorMessage: String?) {
                        onVoiceError("Microphone unavailable (possibly used by another app).")
                    }

                    override fun onWebRtcAudioRecordStartError(
                        errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode?,
                        errorMessage: String?
                    ) {
                        onVoiceError("Could not start microphone capture: ${errorMessage ?: errorCode}")
                    }

                    override fun onWebRtcAudioRecordError(errorMessage: String?) {
                        onVoiceError("Microphone error: ${errorMessage ?: "unknown"}")
                    }
                })
                .createAudioDeviceModule()
            audioDeviceModule = adm

            val pcf = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .createPeerConnectionFactory()
            factory = pcf

            if (checkMicPermission()) {
                val source = pcf.createAudioSource(MediaConstraints())
                val track = pcf.createAudioTrack("IMPOSTER_AUDIO_0", source)
                track.setEnabled(false)
                localAudioSource = source
                localAudioTrack = track
            }

            setAudioRoute(_audioRoute.value)
            startStatsPolling()
        } catch (t: Throwable) {
            onVoiceError("Voice engine could not initialize: ${t.message}")
        }
    }

    private fun rebuildMeshForCurrentPlayers() {
        val me = localPlayerId ?: return
        syncPeers(me, activeRoomPlayers, allowedSpeakerIds.toList(), desiredMicOn)
    }

    fun syncPeers(
        myPlayerId: String,
        players: List<PlayerInfo>,
        allowedIds: List<String>,
        micEnabledForMe: Boolean
    ) {
        localPlayerId = myPlayerId
        activeRoomPlayers = players
        allowedSpeakerIds = allowedIds.toSet()
        desiredMicOn = micEnabledForMe

        ensureInitialized()
        applyLocalMicState()

        val activeRemoteIds = players
            .filter { it.id != myPlayerId && it.connected }
            .map { it.id }
            .toSet()

        // Close stale peer connections
        val existingKeys = peerConnections.keys.toList()
        for (peerId in existingKeys) {
            if (peerId !in activeRemoteIds) {
                closePeer(peerId)
            }
        }

        // Create missing peer connections
        for (remoteId in activeRemoteIds) {
            if (!peerConnections.containsKey(remoteId)) {
                val pc = createPeerConnection(remoteId)
                if (pc != null && myPlayerId < remoteId) {
                    createAndSendOffer(remoteId, pc)
                }
            }
        }

        applyRemoteAudioGating()
    }

    fun onReconnectedToRoom() {
        // Recreate peer connections cleanly on socket reconnect
        val me = localPlayerId ?: return
        val keys = peerConnections.keys.toList()
        keys.forEach { closePeer(it) }
        syncPeers(me, activeRoomPlayers, allowedSpeakerIds.toList(), desiredMicOn)
    }

    fun toggleLocalMutePeer(playerId: String) {
        val current = _localMutedPlayerIds.value.toMutableSet()
        if (!current.add(playerId)) {
            current.remove(playerId)
        }
        _localMutedPlayerIds.value = current
        applyRemoteAudioGating()
    }

    fun toggleMuteAllOthers() {
        _muteAllOthers.value = !_muteAllOthers.value
        applyRemoteAudioGating()
    }

    private fun applyLocalMicState() {
        val me = localPlayerId
        val permitted = me != null && allowedSpeakerIds.contains(me)
        val shouldTransmit = checkMicPermission() && desiredMicOn && permitted
        localAudioTrack?.setEnabled(shouldTransmit)
    }

    private fun applyRemoteAudioGating() {
        val muteAll = _muteAllOthers.value
        val mutedSet = _localMutedPlayerIds.value
        for ((peerId, track) in remoteAudioTracks) {
            val serverAllowed = allowedSpeakerIds.isEmpty() || allowedSpeakerIds.contains(peerId)
            val locallyMuted = muteAll || mutedSet.contains(peerId)
            track.setEnabled(serverAllowed && !locallyMuted)
        }
    }

    private fun buildIceServers(): List<PeerConnection.IceServer> {
        val list = mutableListOf<PeerConnection.IceServer>()
        for (stun in ServerConfig.STUN_SERVERS) {
            list.add(PeerConnection.IceServer.builder(stun).createIceServer())
        }
        if (ServerConfig.TURN_URL.isNotBlank()) {
            list.add(
                PeerConnection.IceServer.builder(ServerConfig.TURN_URL)
                    .setUsername(ServerConfig.TURN_USERNAME)
                    .setPassword(ServerConfig.TURN_CREDENTIAL)
                    .createIceServer()
            )
        }
        return list
    }

    private fun createPeerConnection(remoteId: String): PeerConnection? {
        val pcf = factory ?: return null
        val rtcConfig = PeerConnection.RTCConfiguration(buildIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(dc: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {}

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null) return
                socketClient.sendWebRtcIce(
                    toPlayerId = remoteId,
                    sdpMid = candidate.sdpMid ?: "0",
                    sdpMLineIndex = candidate.sdpMLineIndex,
                    candidate = candidate.sdp
                )
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track() as? AudioTrack ?: return
                remoteAudioTracks[remoteId] = track
                applyRemoteAudioGating()
            }
        }) ?: return null

        localAudioTrack?.let { track ->
            pc.addTrack(track, listOf("IMPOSTER_STREAM"))
        }
        peerConnections[remoteId] = pc
        return pc
    }

    private fun createAndSendOffer(remoteId: String, pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc == null) return
                pc.setLocalDescription(SimpleSdpObserver(), desc)
                socketClient.sendWebRtcOffer(remoteId, desc.type.canonicalForm(), desc.description)
            }
        }, constraints)
    }

    fun handleSignal(signal: WebRtcSignal) {
        val remoteId = signal.fromPlayerId
        if (remoteId.isBlank()) return
        ensureInitialized()

        when (signal.type) {
            "offer" -> {
                val pc = peerConnections[remoteId] ?: createPeerConnection(remoteId) ?: return
                val sdpText = signal.sdp ?: return
                val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, sdpText)
                pc.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        drainPendingIce(remoteId, pc)
                        val constraints = MediaConstraints().apply {
                            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                        }
                        pc.createAnswer(object : SimpleSdpObserver() {
                            override fun onCreateSuccess(answerDesc: SessionDescription?) {
                                if (answerDesc == null) return
                                pc.setLocalDescription(SimpleSdpObserver(), answerDesc)
                                socketClient.sendWebRtcAnswer(
                                    remoteId,
                                    answerDesc.type.canonicalForm(),
                                    answerDesc.description
                                )
                            }
                        }, constraints)
                    }
                }, remoteDesc)
            }
            "answer" -> {
                val pc = peerConnections[remoteId] ?: return
                val sdpText = signal.sdp ?: return
                val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, sdpText)
                pc.setRemoteDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        drainPendingIce(remoteId, pc)
                    }
                }, remoteDesc)
            }
            "ice" -> {
                val mid = signal.candidateMid ?: "0"
                val idx = signal.candidateMLineIndex ?: 0
                val sdp = signal.candidateSdp ?: return
                val candidate = IceCandidate(mid, idx, sdp)
                val pc = peerConnections[remoteId]
                if (pc == null || pc.remoteDescription == null) {
                    pendingIceCandidates.getOrPut(remoteId) { mutableListOf() }.add(candidate)
                } else {
                    pc.addIceCandidate(candidate)
                }
            }
        }
    }

    private fun drainPendingIce(remoteId: String, pc: PeerConnection) {
        val list = pendingIceCandidates.remove(remoteId) ?: return
        for (c in list) {
            pc.addIceCandidate(c)
        }
    }

    private fun startStatsPolling() {
        statsJob?.cancel()
        statsJob = scope.launch {
            while (isActive) {
                val activeTalkers = mutableSetOf<String>()
                val me = localPlayerId
                val localAllowed = me != null && allowedSpeakerIds.contains(me)
                if (me != null && desiredMicOn && localAllowed && checkMicPermission()) {
                    // Check local media-source audioLevel from any active peer connection
                    val anyPc = peerConnections.values.firstOrNull()
                    if (anyPc != null) {
                        anyPc.getStats { report ->
                            var localSpeaking = false
                            for (stats in report.statsMap.values) {
                                if (stats.type == "media-source") {
                                    val level = (stats.members["audioLevel"] as? Number)?.toDouble() ?: 0.0
                                    if (level > 0.015) localSpeaking = true
                                }
                            }
                            if (localSpeaking) {
                                _speakingPlayerIds.value = _speakingPlayerIds.value + me
                            } else {
                                _speakingPlayerIds.value = _speakingPlayerIds.value - me
                            }
                        }
                    } else {
                        activeTalkers.add(me)
                    }
                } else if (me != null) {
                    _speakingPlayerIds.value = _speakingPlayerIds.value - me
                }

                for ((peerId, pc) in peerConnections) {
                    if (_muteAllOthers.value || _localMutedPlayerIds.value.contains(peerId)) {
                        _speakingPlayerIds.value = _speakingPlayerIds.value - peerId
                        continue
                    }
                    pc.getStats { report ->
                        var speaking = false
                        for (stats in report.statsMap.values) {
                            if (stats.type == "inbound-rtp") {
                                val level = (stats.members["audioLevel"] as? Number)?.toDouble() ?: 0.0
                                if (level > 0.015) speaking = true
                            }
                        }
                        if (speaking && allowedSpeakerIds.contains(peerId)) {
                            _speakingPlayerIds.value = _speakingPlayerIds.value + peerId
                        } else {
                            _speakingPlayerIds.value = _speakingPlayerIds.value - peerId
                        }
                    }
                }
                delay(280L)
            }
        }
    }

    private fun closePeer(peerId: String) {
        remoteAudioTracks.remove(peerId)
        pendingIceCandidates.remove(peerId)
        peerConnections.remove(peerId)?.let { pc ->
            try {
                pc.close()
                pc.dispose()
            } catch (_: Throwable) {
            }
        }
        _speakingPlayerIds.value = _speakingPlayerIds.value - peerId
    }

    fun leaveVoiceRoom() {
        statsJob?.cancel()
        statsJob = null
        localPlayerId = null
        activeRoomPlayers = emptyList()
        desiredMicOn = false
        localAudioTrack?.setEnabled(false)
        peerConnections.keys.toList().forEach { closePeer(it) }
        _speakingPlayerIds.value = emptySet()
        _localMutedPlayerIds.value = emptySet()
        _muteAllOthers.value = false
    }

    fun release() {
        leaveVoiceRoom()
        try {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.stopBluetoothSco()
            }
            audioManager.mode = AudioManager.MODE_NORMAL
        } catch (_: Throwable) {
        }
        localAudioTrack?.dispose()
        localAudioTrack = null
        localAudioSource?.dispose()
        localAudioSource = null
        audioDeviceModule?.release()
        audioDeviceModule = null
        factory?.dispose()
        factory = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
