package com.example.data.remote

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class WebRtcCallManager(
    private val appContext: Context,
    private val db: FirebaseFirestore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val eglBase: EglBase by lazy { EglBase.create() }
    val eglBaseContext: EglBase.Context
        get() = eglBase.eglBaseContext

    @Volatile
    private var factoryInitialized = false
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null

    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTracks = MutableStateFlow<Map<String, VideoTrack>>(emptyMap())
    val remoteVideoTracks: StateFlow<Map<String, VideoTrack>> = _remoteVideoTracks.asStateFlow()

    private val _remoteCameraEnabled = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val remoteCameraEnabled: StateFlow<Map<String, Boolean>> = _remoteCameraEnabled.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _connectionQualityLabel = MutableStateFlow("Connecting…")
    val connectionQualityLabel: StateFlow<String> = _connectionQualityLabel.asStateFlow()

    private val _isWebRtcActive = MutableStateFlow(false)
    val isWebRtcActive: StateFlow<Boolean> = _isWebRtcActive.asStateFlow()

    private var currentCallId: String? = null
    private var currentLocalUid: String? = null
    private var signalListener: ListenerRegistration? = null
    private val processedSignalIds = ConcurrentHashMap.newKeySet<String>()
    private val peerSessions = ConcurrentHashMap<String, PeerSession>()

    private data class PeerSession(
        val remoteUid: String,
        val peerConnection: PeerConnection,
        val polite: Boolean,
        val pendingCandidates: MutableList<IceCandidate> = mutableListOf(),
        @Volatile var hasRemoteDescription: Boolean = false,
        @Volatile var makingOffer: Boolean = false,
        @Volatile var ignoreOffer: Boolean = false
    )

    private val iceServers: List<PeerConnection.IceServer> by lazy {
        listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer()
        )
    }

    private fun ensureFactory() {
        if (peerConnectionFactory != null) return
        if (!factoryInitialized) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            factoryInitialized = true
        }
        val adm = JavaAudioDeviceModule.builder(appContext)
            .setUseHardwareAcousticEchoCanceler(JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported())
            .setUseHardwareNoiseSuppressor(JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported())
            .createAudioDeviceModule()
        audioDeviceModule = adm

        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)

        peerConnectionFactory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
    }

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureLocalAudioTrack() {
        val factory = peerConnectionFactory ?: return
        if (localAudioTrack != null || !hasAudioPermission()) return
        try {
            val constraints = MediaConstraints()
            val src = factory.createAudioSource(constraints)
            val track = factory.createAudioTrack("saffat_audio_${UUID.randomUUID().toString().take(6)}", src)
            track.setEnabled(true)
            audioSource = src
            localAudioTrack = track
        } catch (e: SecurityException) {
            Log.w("WebRtcCall", "Audio track creation blocked by permission: ${e.message}")
        } catch (e: Exception) {
            Log.w("WebRtcCall", "Audio track creation failed: ${e.message}")
        }
    }

    private fun ensureLocalVideoTrack(startCapturing: Boolean) {
        val factory = peerConnectionFactory ?: return
        if (!hasCameraPermission()) return
        if (_localVideoTrack.value != null) {
            _localVideoTrack.value?.setEnabled(startCapturing)
            return
        }
        try {
            val enumerator = Camera2Enumerator(appContext)
            val devices = enumerator.deviceNames
            val chosenDevice = devices.firstOrNull { enumerator.isFrontFacing(it) }
                ?: devices.firstOrNull { enumerator.isBackFacing(it) }
                ?: devices.firstOrNull()
                ?: return
            _isFrontCamera.value = enumerator.isFrontFacing(chosenDevice)

            val capturer = enumerator.createCapturer(chosenDevice, object : CameraVideoCapturer.CameraEventsHandler {
                override fun onCameraError(errorDescription: String?) {
                    Log.w("WebRtcCall", "Camera error: $errorDescription")
                }
                override fun onCameraDisconnected() {}
                override fun onCameraFreezed(errorDescription: String?) {}
                override fun onCameraOpening(cameraName: String?) {}
                override fun onFirstFrameAvailable() {}
                override fun onCameraClosed() {}
            }) ?: return

            val texHelper = SurfaceTextureHelper.create("SaFFAtCaptureThread", eglBase.eglBaseContext)
            val vSource = factory.createVideoSource(capturer.isScreencast)
            capturer.initialize(texHelper, appContext, vSource.capturerObserver)
            try {
                capturer.startCapture(640, 480, 24)
            } catch (e: Exception) {
                Log.w("WebRtcCall", "640x480 capture failed, trying fallback resolution: ${e.message}")
                capturer.startCapture(480, 360, 20)
            }

            val vTrack = factory.createVideoTrack("saffat_video_${UUID.randomUUID().toString().take(6)}", vSource)
            vTrack.setEnabled(startCapturing)

            surfaceTextureHelper = texHelper
            videoCapturer = capturer
            videoSource = vSource
            _localVideoTrack.value = vTrack
        } catch (e: SecurityException) {
            Log.w("WebRtcCall", "Camera permission denied: ${e.message}")
        } catch (e: Exception) {
            Log.w("WebRtcCall", "Camera start failed: ${e.message}")
        }
    }

    suspend fun startLocalPreview(isVideo: Boolean) = mutex.withLock {
        try {
            ensureFactory()
            ensureLocalAudioTrack()
            if (isVideo) {
                ensureLocalVideoTrack(startCapturing = true)
            }
            _isWebRtcActive.value = true
        } catch (e: Exception) {
            Log.w("WebRtcCall", "startLocalPreview error: ${e.message}")
        }
    }

    suspend fun startSession(
        callId: String,
        localUid: String,
        participantIds: List<String>,
        isInitiator: Boolean,
        isVideo: Boolean
    ) = mutex.withLock {
        try {
            if (currentCallId != null && currentCallId != callId) {
                endSessionInternal()
            }
            currentCallId = callId
            currentLocalUid = localUid
            _isWebRtcActive.value = true
            _connectionQualityLabel.value = "Connecting…"

            ensureFactory()
            ensureLocalAudioTrack()
            if (isVideo) {
                ensureLocalVideoTrack(startCapturing = true)
            }

            listenForSignalsLocked(callId, localUid)

            val remotePeers = participantIds.filter { it != localUid }.distinct()
            remotePeers.forEach { remoteUid ->
                val session = getOrCreatePeerSessionLocked(callId, localUid, remoteUid)
                if (isInitiator || localUid > remoteUid) {
                    sendOfferAsync(callId, localUid, session)
                }
            }

            broadcastCameraStateAsync(callId, localUid, remotePeers, isVideo)
        } catch (e: Exception) {
            Log.w("WebRtcCall", "startSession error: ${e.message}")
        }
    }

    fun updateParticipants(participantIds: List<String>) {
        val callId = currentCallId ?: return
        val localUid = currentLocalUid ?: return
        scope.launch {
            mutex.withLock {
                val remotes = participantIds.filter { it != localUid }.distinct()
                remotes.forEach { remoteUid ->
                    if (!peerSessions.containsKey(remoteUid)) {
                        val session = getOrCreatePeerSessionLocked(callId, localUid, remoteUid)
                        if (localUid > remoteUid) {
                            sendOfferAsync(callId, localUid, session)
                        }
                        broadcastCameraStateAsync(callId, localUid, listOf(remoteUid), _localVideoTrack.value?.enabled() == true)
                    }
                }
            }
        }
    }

    fun setMuted(muted: Boolean) {
        try {
            localAudioTrack?.setEnabled(!muted)
            audioDeviceModule?.setMicrophoneMute(muted)
        } catch (_: Exception) {}
    }

    fun setCameraEnabled(enabled: Boolean) {
        scope.launch {
            mutex.withLock {
                val track = _localVideoTrack.value
                if (track != null) {
                    track.setEnabled(enabled)
                    if (enabled) {
                        try {
                            videoCapturer?.startCapture(640, 480, 24)
                        } catch (_: Exception) {}
                    }
                } else if (enabled) {
                    ensureFactory()
                    ensureLocalVideoTrack(startCapturing = true)
                    val newTrack = _localVideoTrack.value
                    val callId = currentCallId
                    val localUid = currentLocalUid
                    if (newTrack != null && callId != null && localUid != null) {
                        peerSessions.values.forEach { session ->
                            try {
                                session.peerConnection.addTrack(newTrack, listOf("saffat_stream"))
                                sendOfferAsync(callId, localUid, session)
                            } catch (e: Exception) {
                                Log.w("WebRtcCall", "Failed attaching upgraded video track: ${e.message}")
                            }
                        }
                    }
                }
                val callId = currentCallId
                val localUid = currentLocalUid
                if (callId != null && localUid != null) {
                    broadcastCameraStateAsync(callId, localUid, peerSessions.keys.toList(), enabled)
                }
            }
        }
    }

    fun flipCamera() {
        val capturer = videoCapturer ?: return
        try {
            capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFrontCameraNow: Boolean) {
                    _isFrontCamera.value = isFrontCameraNow
                }

                override fun onCameraSwitchError(errorDescription: String?) {
                    Log.w("WebRtcCall", "switchCamera error: $errorDescription")
                }
            })
        } catch (e: Exception) {
            Log.w("WebRtcCall", "flipCamera failed: ${e.message}")
        }
    }

    fun endSession() {
        scope.launch {
            mutex.withLock {
                endSessionInternal()
            }
        }
    }

    private fun endSessionInternal() {
        signalListener?.remove()
        signalListener = null
        processedSignalIds.clear()
        currentCallId = null
        currentLocalUid = null

        peerSessions.values.forEach { session ->
            try { session.peerConnection.close() } catch (_: Exception) {}
            try { session.peerConnection.dispose() } catch (_: Exception) {}
        }
        peerSessions.clear()

        try { videoCapturer?.stopCapture() } catch (_: Exception) {}
        try { videoCapturer?.dispose() } catch (_: Exception) {}
        videoCapturer = null

        try { surfaceTextureHelper?.dispose() } catch (_: Exception) {}
        surfaceTextureHelper = null

        try { _localVideoTrack.value?.setEnabled(false) } catch (_: Exception) {}
        try { _localVideoTrack.value?.dispose() } catch (_: Exception) {}
        _localVideoTrack.value = null

        try { videoSource?.dispose() } catch (_: Exception) {}
        videoSource = null

        try { localAudioTrack?.setEnabled(false) } catch (_: Exception) {}
        try { localAudioTrack?.dispose() } catch (_: Exception) {}
        localAudioTrack = null

        try { audioSource?.dispose() } catch (_: Exception) {}
        audioSource = null

        _remoteVideoTracks.value = emptyMap()
        _remoteCameraEnabled.value = emptyMap()
        _isWebRtcActive.value = false
        _connectionQualityLabel.value = "Good"
    }

    private fun listenForSignalsLocked(callId: String, localUid: String) {
        signalListener?.remove()
        signalListener = db.collection("calls").document(callId).collection("signals")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val orderedDocs = snapshot.documents.sortedBy {
                    it.getTimestamp("createdAt")?.toDate()?.time ?: Long.MAX_VALUE
                }
                for (doc in orderedDocs) {
                    if (!processedSignalIds.add(doc.id)) continue
                    val senderId = doc.getString("senderId") ?: continue
                    val targetId = doc.getString("targetId") ?: continue
                    if (senderId == localUid || targetId != localUid) continue
                    val kind = doc.getString("kind") ?: continue

                    scope.launch {
                        handleIncomingSignal(
                            callId = callId,
                            localUid = localUid,
                            senderId = senderId,
                            kind = kind,
                            sdp = doc.getString("sdp"),
                            sdpType = doc.getString("sdpType"),
                            candidateStr = doc.getString("candidate"),
                            sdpMid = doc.getString("sdpMid"),
                            sdpMLineIndex = doc.getLong("sdpMLineIndex")?.toInt(),
                            cameraOn = doc.getBoolean("cameraOn")
                        )
                    }
                }
            }
    }

    private suspend fun handleIncomingSignal(
        callId: String,
        localUid: String,
        senderId: String,
        kind: String,
        sdp: String?,
        sdpType: String?,
        candidateStr: String?,
        sdpMid: String?,
        sdpMLineIndex: Int?,
        cameraOn: Boolean?
    ) = mutex.withLock {
        if (currentCallId != callId) return
        val session = getOrCreatePeerSessionLocked(callId, localUid, senderId)
        val pc = session.peerConnection

        when (kind) {
            "camera" -> {
                if (cameraOn != null) {
                    _remoteCameraEnabled.value = _remoteCameraEnabled.value + (senderId to cameraOn)
                }
            }
            "offer" -> {
                if (sdp.isNullOrBlank()) return
                val collision = session.makingOffer || pc.signalingState() != PeerConnection.SignalingState.STABLE
                session.ignoreOffer = !session.polite && collision
                if (session.ignoreOffer) {
                    Log.d("WebRtcCall", "Ignoring colliding offer as impolite peer")
                    return
                }
                val ok = setRemoteDescriptionAsync(pc, SessionDescription(SessionDescription.Type.OFFER, sdp))
                if (ok) {
                    session.hasRemoteDescription = true
                    drainPendingCandidatesLocked(session)
                    sendAnswerAsync(callId, localUid, session)
                }
            }
            "answer" -> {
                if (sdp.isNullOrBlank()) return
                if (pc.signalingState() == PeerConnection.SignalingState.HAVE_LOCAL_OFFER) {
                    val ok = setRemoteDescriptionAsync(pc, SessionDescription(SessionDescription.Type.ANSWER, sdp))
                    if (ok) {
                        session.hasRemoteDescription = true
                        drainPendingCandidatesLocked(session)
                    }
                }
            }
            "candidate" -> {
                if (candidateStr.isNullOrBlank() || sdpMid == null || sdpMLineIndex == null) return
                val ice = IceCandidate(sdpMid, sdpMLineIndex, candidateStr)
                if (!session.hasRemoteDescription) {
                    session.pendingCandidates.add(ice)
                } else if (!session.ignoreOffer) {
                    try {
                        pc.addIceCandidate(ice)
                    } catch (e: Exception) {
                        Log.w("WebRtcCall", "addIceCandidate failed: ${e.message}")
                    }
                }
            }
        }
    }

    private fun getOrCreatePeerSessionLocked(
        callId: String,
        localUid: String,
        remoteUid: String
    ): PeerSession {
        peerSessions[remoteUid]?.let { return it }

        val factory = peerConnectionFactory ?: throw IllegalStateException("PeerConnectionFactory unavailable")
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val observer = object : PeerConnection.Observer {
            override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                when (newState) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> _connectionQualityLabel.value = "HD · Connected"
                    PeerConnection.IceConnectionState.CHECKING -> _connectionQualityLabel.value = "Connecting…"
                    PeerConnection.IceConnectionState.DISCONNECTED -> _connectionQualityLabel.value = "Reconnecting…"
                    PeerConnection.IceConnectionState.FAILED -> _connectionQualityLabel.value = "Weak network"
                    else -> Unit
                }
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                if (newState == PeerConnection.PeerConnectionState.CONNECTED) {
                    _connectionQualityLabel.value = "HD · Connected"
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null) return
                scope.launch {
                    writeSignal(
                        callId = callId,
                        senderId = localUid,
                        targetId = remoteUid,
                        kind = "candidate",
                        extra = mapOf(
                            "candidate" to candidate.sdp.take(2000),
                            "sdpMid" to (candidate.sdpMid ?: "0").take(64),
                            "sdpMLineIndex" to candidate.sdpMLineIndex.coerceIn(0, 16)
                        )
                    )
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

            override fun onAddStream(stream: MediaStream?) {
                val track = stream?.videoTracks?.firstOrNull()
                if (track != null) {
                    _remoteVideoTracks.value = _remoteVideoTracks.value + (remoteUid to track)
                    if (!_remoteCameraEnabled.value.containsKey(remoteUid)) {
                        _remoteCameraEnabled.value = _remoteCameraEnabled.value + (remoteUid to true)
                    }
                }
            }

            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(dataChannel: DataChannel?) {}

            override fun onRenegotiationNeeded() {
                scope.launch {
                    mutex.withLock {
                        val session = peerSessions[remoteUid] ?: return@withLock
                        if (session.peerConnection.signalingState() == PeerConnection.SignalingState.STABLE &&
                            !session.makingOffer &&
                            session.hasRemoteDescription
                        ) {
                            sendOfferAsync(callId, localUid, session)
                        }
                    }
                }
            }

            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    _remoteVideoTracks.value = _remoteVideoTracks.value + (remoteUid to track)
                    if (!_remoteCameraEnabled.value.containsKey(remoteUid)) {
                        _remoteCameraEnabled.value = _remoteCameraEnabled.value + (remoteUid to true)
                    }
                }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    _remoteVideoTracks.value = _remoteVideoTracks.value + (remoteUid to track)
                    if (!_remoteCameraEnabled.value.containsKey(remoteUid)) {
                        _remoteCameraEnabled.value = _remoteCameraEnabled.value + (remoteUid to true)
                    }
                }
            }
        }

        val pc = factory.createPeerConnection(rtcConfig, observer)
            ?: throw IllegalStateException("Failed to create WebRTC PeerConnection")

        localAudioTrack?.let { pc.addTrack(it, listOf("saffat_stream")) }
        _localVideoTrack.value?.let { pc.addTrack(it, listOf("saffat_stream")) }

        val session = PeerSession(
            remoteUid = remoteUid,
            peerConnection = pc,
            polite = localUid < remoteUid
        )
        peerSessions[remoteUid] = session
        return session
    }

    private fun drainPendingCandidatesLocked(session: PeerSession) {
        val iterator = session.pendingCandidates.iterator()
        while (iterator.hasNext()) {
            val cand = iterator.next()
            try {
                session.peerConnection.addIceCandidate(cand)
            } catch (_: Exception) {}
            iterator.remove()
        }
    }

    private fun sendOfferAsync(callId: String, localUid: String, session: PeerSession) {
        scope.launch {
            mutex.withLock {
                if (currentCallId != callId || session.makingOffer) return@withLock
                session.makingOffer = true
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                }
                val offer = createOfferAsync(session.peerConnection, constraints)
                if (offer != null && setLocalDescriptionAsync(session.peerConnection, offer)) {
                    writeSignal(
                        callId = callId,
                        senderId = localUid,
                        targetId = session.remoteUid,
                        kind = "offer",
                        extra = mapOf(
                            "sdp" to offer.description.take(25000),
                            "sdpType" to "offer"
                        )
                    )
                }
                session.makingOffer = false
            }
        }
    }

    private suspend fun sendAnswerAsync(callId: String, localUid: String, session: PeerSession) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        val answer = createAnswerAsync(session.peerConnection, constraints)
        if (answer != null && setLocalDescriptionAsync(session.peerConnection, answer)) {
            writeSignal(
                callId = callId,
                senderId = localUid,
                targetId = session.remoteUid,
                kind = "answer",
                extra = mapOf(
                    "sdp" to answer.description.take(25000),
                    "sdpType" to "answer"
                )
            )
        }
    }

    private fun broadcastCameraStateAsync(
        callId: String,
        localUid: String,
        remoteUids: List<String>,
        cameraOn: Boolean
    ) {
        scope.launch {
            remoteUids.forEach { target ->
                writeSignal(
                    callId = callId,
                    senderId = localUid,
                    targetId = target,
                    kind = "camera",
                    extra = mapOf("cameraOn" to cameraOn)
                )
            }
        }
    }

    private suspend fun writeSignal(
        callId: String,
        senderId: String,
        targetId: String,
        kind: String,
        extra: Map<String, Any>
    ) {
        try {
            val signalId = "sig_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val payload = mutableMapOf<String, Any>(
                "senderId" to senderId,
                "targetId" to targetId,
                "kind" to kind,
                "createdAt" to FieldValue.serverTimestamp()
            )
            payload.putAll(extra)
            db.collection("calls").document(callId).collection("signals").document(signalId)
                .set(payload).await()
        } catch (e: Exception) {
            Log.w("WebRtcCall", "Failed writing signal $kind: ${e.message}")
        }
    }

    private suspend fun createOfferAsync(pc: PeerConnection, constraints: MediaConstraints): SessionDescription? =
        suspendCancellableCoroutine { cont ->
            pc.createOffer(object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (cont.isActive) cont.resume(sdp)
                }
                override fun onCreateFailure(error: String?) {
                    Log.w("WebRtcCall", "createOffer failed: $error")
                    if (cont.isActive) cont.resume(null)
                }
                override fun onSetSuccess() {}
                override fun onSetFailure(error: String?) {}
            }, constraints)
        }

    private suspend fun createAnswerAsync(pc: PeerConnection, constraints: MediaConstraints): SessionDescription? =
        suspendCancellableCoroutine { cont ->
            pc.createAnswer(object : SdpObserver {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (cont.isActive) cont.resume(sdp)
                }
                override fun onCreateFailure(error: String?) {
                    Log.w("WebRtcCall", "createAnswer failed: $error")
                    if (cont.isActive) cont.resume(null)
                }
                override fun onSetSuccess() {}
                override fun onSetFailure(error: String?) {}
            }, constraints)
        }

    private suspend fun setLocalDescriptionAsync(pc: PeerConnection, sdp: SessionDescription): Boolean =
        suspendCancellableCoroutine { cont ->
            pc.setLocalDescription(object : SdpObserver {
                override fun onSetSuccess() {
                    if (cont.isActive) cont.resume(true)
                }
                override fun onSetFailure(error: String?) {
                    Log.w("WebRtcCall", "setLocalDescription failed: $error")
                    if (cont.isActive) cont.resume(false)
                }
                override fun onCreateSuccess(sdp: SessionDescription?) {}
                override fun onCreateFailure(error: String?) {}
            }, sdp)
        }

    private suspend fun setRemoteDescriptionAsync(pc: PeerConnection, sdp: SessionDescription): Boolean =
        suspendCancellableCoroutine { cont ->
            pc.setRemoteDescription(object : SdpObserver {
                override fun onSetSuccess() {
                    if (cont.isActive) cont.resume(true)
                }
                override fun onSetFailure(error: String?) {
                    Log.w("WebRtcCall", "setRemoteDescription failed: $error")
                    if (cont.isActive) cont.resume(false)
                }
                override fun onCreateSuccess(sdp: SessionDescription?) {}
                override fun onCreateFailure(error: String?) {}
            }, sdp)
        }
}
