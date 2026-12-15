package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.CallDirection
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.ChatThread
import com.example.data.model.MessageType
import com.example.data.remote.AudioOutputOption
import com.example.data.remote.AudioRouteKind
import com.example.service.CallAndNotificationHelper
import io.getstream.video.android.core.Call
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.VideoTrack

enum class CallUiPhase {
    IDLE,
    OUTGOING_RINGING,
    INCOMING_RINGING,
    ACTIVE,
    RECONNECTING,
    DROPPED,
    ENDED_SUMMARY
}

data class ActiveCallUiState(
    val phase: CallUiPhase = CallUiPhase.IDLE,
    val callId: String = "",
    val chatId: String = "",
    val callType: CallType = CallType.AUDIO,
    val isGroupCall: Boolean = false,
    val title: String = "",
    val avatarUrl: String? = null,
    val peerUid: String? = null,
    val memberUids: List<String> = emptyList(),
    val elapsedSec: Long = 0L,
    val isMuted: Boolean = false,
    val isCameraOn: Boolean = false,
    val isFrontCamera: Boolean = true,
    val isMinimizedPiP: Boolean = false,
    val isSwappedPiP: Boolean = false,
    val selectedAudioRoute: AudioRouteKind = AudioRouteKind.EARPIECE,
    val availableAudioOutputs: List<AudioOutputOption> = emptyList(),
    val networkQuality: String = "Good",
    val pinnedParticipantId: String? = null,
    val incomingVideoUpgradePrompt: Boolean = false,
    val streamCall: Call? = null,
    val streamConfigured: Boolean = false,
    val eglBaseContext: EglBase.Context? = null,
    val localWebRtcTrack: VideoTrack? = null,
    val remoteWebRtcTracks: Map<String, VideoTrack> = emptyMap(),
    val remoteCameraStates: Map<String, Boolean> = emptyMap(),
    val webRtcActive: Boolean = false,
    val isIncomingCall: Boolean = false,
    val errorBanner: String? = null
)

class CallViewModel(
    val uid: String,
    private val container: AppContainer
) : ViewModel() {

    private val _state = MutableStateFlow(ActiveCallUiState())
    val state: StateFlow<ActiveCallUiState> = _state.asStateFlow()

    private val webRtcManager get() = container.callRepository.webRtcManager

    private var timerJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var callDocObserverJob: Job? = null
    private var callStartupJob: Job? = null
    private val endedOrLoggedCallIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            webRtcManager.localVideoTrack.collect { track ->
                _state.update {
                    it.copy(
                        localWebRtcTrack = track,
                        eglBaseContext = webRtcManager.eglBaseContext
                    )
                }
            }
        }
        viewModelScope.launch {
            webRtcManager.remoteVideoTracks.collect { tracks ->
                _state.update {
                    it.copy(
                        remoteWebRtcTracks = tracks,
                        eglBaseContext = webRtcManager.eglBaseContext
                    )
                }
            }
        }
        viewModelScope.launch {
            webRtcManager.remoteCameraEnabled.collect { states ->
                _state.update { it.copy(remoteCameraStates = states) }
            }
        }
        viewModelScope.launch {
            webRtcManager.isFrontCamera.collect { front ->
                _state.update { it.copy(isFrontCamera = front) }
            }
        }
        viewModelScope.launch {
            webRtcManager.isWebRtcActive.collect { active ->
                _state.update { it.copy(webRtcActive = active) }
            }
        }
        viewModelScope.launch {
            webRtcManager.connectionQualityLabel.collect { quality ->
                if (_state.value.webRtcActive) {
                    _state.update { it.copy(networkQuality = quality) }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        webRtcManager.endSession()
    }

    fun clearErrorBanner() {
        _state.update { it.copy(errorBanner = null) }
    }

    fun swapLocalRemotePiP() {
        _state.update { it.copy(isSwappedPiP = !it.isSwappedPiP) }
    }

    fun refreshAudioOutputs() {
        val outputs = container.callRepository.getAvailableAudioOutputs()
        _state.update { it.copy(availableAudioOutputs = outputs) }
    }

    fun startOutgoingCall(
        chat: ChatThread,
        title: String,
        avatarUrl: String?,
        peerUid: String?,
        callType: CallType,
        selectedParticipants: List<String> = chat.participants
    ) {
        if (_state.value.phase != CallUiPhase.IDLE && _state.value.phase != CallUiPhase.ENDED_SUMMARY) {
            _state.update { it.copy(errorBanner = "End your current call before starting another.") }
            return
        }
        val cappedParticipants = (listOf(uid) + selectedParticipants).distinct().take(8)
        val initialRoute = if (callType == CallType.VIDEO) AudioRouteKind.SPEAKER else AudioRouteKind.EARPIECE
        container.callRepository.applyAudioOutput(initialRoute)

        val tempCallId = "pending_${System.currentTimeMillis()}"
        _state.value = ActiveCallUiState(
            phase = CallUiPhase.OUTGOING_RINGING,
            callId = tempCallId,
            chatId = chat.id,
            callType = callType,
            isGroupCall = chat.isGroupChat(),
            title = title,
            avatarUrl = avatarUrl,
            peerUid = peerUid,
            memberUids = cappedParticipants,
            elapsedSec = 0L,
            isMuted = false,
            isCameraOn = callType == CallType.VIDEO,
            isFrontCamera = true,
            selectedAudioRoute = initialRoute,
            availableAudioOutputs = container.callRepository.getAvailableAudioOutputs(),
            streamCall = null,
            streamConfigured = container.callRepository.isStreamConfigured(),
            eglBaseContext = webRtcManager.eglBaseContext,
            isIncomingCall = false
        )

        callStartupJob?.cancel()
        callStartupJob = viewModelScope.launch {
            if (!container.callRepository.isStreamConfigured()) {
                webRtcManager.startLocalPreview(isVideo = callType == CallType.VIDEO)
            }

            val recordResult = container.callRepository.createCallRecord(
                chatId = chat.id,
                callType = callType,
                groupCall = chat.isGroupChat(),
                participants = cappedParticipants
            )
            val callId = recordResult.getOrElse { err ->
                webRtcManager.endSession()
                _state.value = ActiveCallUiState(
                    phase = CallUiPhase.IDLE,
                    errorBanner = err.localizedMessage ?: "Could not connect call. Please try again."
                )
                return@launch
            }
            if (_state.value.phase == CallUiPhase.IDLE) {
                webRtcManager.endSession()
                container.callRepository.updateCallStatus(callId, CallStatus.MISSED, 0L)
                return@launch
            }

            _state.update { it.copy(callId = callId) }
            startCallDocumentObserver(callId)

            // 45-second unanswered timeout rule (FR-CALL-03)
            ringTimeoutJob?.cancel()
            ringTimeoutJob = viewModelScope.launch {
                delay(45_000L)
                if (_state.value.phase == CallUiPhase.OUTGOING_RINGING && _state.value.callId == callId) {
                    handleUnansweredTimeout()
                }
            }

            // Try Stream Video when configured, otherwise immediately start built-in WebRTC P2P session
            val streamCall = if (container.callRepository.isStreamConfigured()) {
                container.callRepository.startStreamCall(
                    callId = callId,
                    participantIds = cappedParticipants,
                    isVideo = _state.value.isCameraOn
                )
            } else {
                null
            }

            if (streamCall != null && _state.value.callId == callId && _state.value.phase != CallUiPhase.IDLE) {
                webRtcManager.endSession()
                try {
                    streamCall.microphone.setEnabled(!_state.value.isMuted)
                    streamCall.camera.setEnabled(_state.value.isCameraOn)
                } catch (_: Exception) {}
                _state.update {
                    it.copy(
                        streamCall = streamCall,
                        streamConfigured = container.callRepository.isStreamConfigured()
                    )
                }
            } else if (_state.value.callId == callId && _state.value.phase != CallUiPhase.IDLE) {
                webRtcManager.startSession(
                    callId = callId,
                    localUid = uid,
                    participantIds = cappedParticipants,
                    isInitiator = true,
                    isVideo = _state.value.isCameraOn
                )
                webRtcManager.setMuted(_state.value.isMuted)
            }
        }
    }

    fun showIncomingCall(
        record: CallRecord,
        callerName: String,
        callerAvatar: String?
    ) {
        if (_state.value.phase != CallUiPhase.IDLE) return
        val callType = CallType.fromKey(record.callType)
        _state.value = ActiveCallUiState(
            phase = CallUiPhase.INCOMING_RINGING,
            callId = record.id,
            chatId = record.chatId,
            callType = callType,
            isGroupCall = record.groupCall,
            title = callerName,
            avatarUrl = callerAvatar,
            peerUid = record.initiatorId,
            memberUids = record.participants,
            isCameraOn = callType == CallType.VIDEO,
            availableAudioOutputs = container.callRepository.getAvailableAudioOutputs(),
            streamConfigured = container.callRepository.isStreamConfigured(),
            isIncomingCall = true
        )
        startCallDocumentObserver(record.id)
    }

    private fun startCallDocumentObserver(callId: String) {
        callDocObserverJob?.cancel()
        callDocObserverJob = viewModelScope.launch {
            container.callRepository.observeCallDocument(callId).collect { record ->
                if (record == null) return@collect
                val current = _state.value
                if (current.callId != callId) return@collect

                if (record.participants.isNotEmpty() && record.participants != current.memberUids) {
                    _state.update {
                        it.copy(
                            memberUids = record.participants,
                            isGroupCall = it.isGroupCall || record.groupCall || record.participants.size > 2
                        )
                    }
                }

                when (record.status) {
                    CallStatus.ACTIVE.key -> {
                        if (current.phase == CallUiPhase.OUTGOING_RINGING) {
                            markCallConnected()
                        }
                    }
                    CallStatus.DECLINED.key -> {
                        if (current.phase == CallUiPhase.OUTGOING_RINGING) {
                            handleRemoteTermination(direction = CallDirection.MISSED, showSummary = true)
                        }
                    }
                    CallStatus.ENDED.key,
                    CallStatus.MISSED.key -> {
                        when (current.phase) {
                            CallUiPhase.INCOMING_RINGING -> {
                                handleRemoteTermination(direction = CallDirection.MISSED, showSummary = false)
                            }
                            CallUiPhase.OUTGOING_RINGING -> {
                                handleRemoteTermination(direction = CallDirection.MISSED, showSummary = true)
                            }
                            CallUiPhase.ACTIVE,
                            CallUiPhase.RECONNECTING,
                            CallUiPhase.DROPPED -> {
                                val dir = if (current.isIncomingCall) CallDirection.INCOMING else CallDirection.OUTGOING
                                handleRemoteTermination(direction = dir, showSummary = true)
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private suspend fun handleRemoteTermination(direction: CallDirection, showSummary: Boolean) {
        CallAndNotificationHelper.stopIncomingRingtone(container.appContext)
        CallAndNotificationHelper.cancelIncomingCallNotification(container.appContext)
        val current = _state.value
        ringTimeoutJob?.cancel()
        timerJob?.cancel()
        callDocObserverJob?.cancel()
        webRtcManager.endSession()
        if (current.callId.isNotBlank() && !current.callId.startsWith("pending_") && endedOrLoggedCallIds.add(current.callId)) {
            container.callRepository.leaveStreamCall(current.callId)
            container.callRepository.logCallHistoryAndChatEvent(
                callId = current.callId,
                chatId = current.chatId,
                memberUids = current.memberUids,
                peerUid = current.peerUid,
                peerName = current.title,
                peerPhotoUrl = current.avatarUrl,
                direction = direction,
                callType = current.callType,
                groupCall = current.isGroupCall,
                durationSec = current.elapsedSec,
                emitChatEvent = false
            )
        }
        if (showSummary) {
            _state.update { it.copy(phase = CallUiPhase.ENDED_SUMMARY, isMinimizedPiP = false, streamCall = null) }
        } else {
            _state.value = ActiveCallUiState()
        }
    }

    fun observeRemoteCallUpdates(activeCalls: List<CallRecord>) {
        val current = _state.value
        if (current.callId.isBlank()) return
        val matching = activeCalls.firstOrNull { it.id == current.callId }
        if (current.phase == CallUiPhase.OUTGOING_RINGING && matching?.status == CallStatus.ACTIVE.key) {
            markCallConnected()
        }
    }

    fun simulateOrMarkConnected() {
        if (_state.value.phase == CallUiPhase.OUTGOING_RINGING) {
            val callId = _state.value.callId
            if (callId.isNotBlank() && !callId.startsWith("pending_")) {
                viewModelScope.launch {
                    container.callRepository.updateCallStatus(callId, CallStatus.ACTIVE)
                }
            }
            markCallConnected()
        }
    }

    private fun markCallConnected() {
        CallAndNotificationHelper.stopIncomingRingtone(container.appContext)
        CallAndNotificationHelper.cancelIncomingCallNotification(container.appContext)
        ringTimeoutJob?.cancel()
        _state.update { it.copy(phase = CallUiPhase.ACTIVE) }
        startDurationTimer()
    }

    fun acceptIncomingCall() {
        CallAndNotificationHelper.stopIncomingRingtone(container.appContext)
        CallAndNotificationHelper.cancelIncomingCallNotification(container.appContext)
        val current = _state.value
        if (current.phase != CallUiPhase.INCOMING_RINGING) return
        val route = if (current.callType == CallType.VIDEO) AudioRouteKind.SPEAKER else AudioRouteKind.EARPIECE
        container.callRepository.applyAudioOutput(route)

        // Immediately transition UI to active call
        _state.update {
            it.copy(
                phase = CallUiPhase.ACTIVE,
                selectedAudioRoute = route,
                eglBaseContext = webRtcManager.eglBaseContext
            )
        }
        startDurationTimer()

        viewModelScope.launch {
            container.callRepository.updateCallStatus(current.callId, CallStatus.ACTIVE)
            val streamCall = if (container.callRepository.isStreamConfigured()) {
                container.callRepository.joinStreamCall(
                    current.callId,
                    _state.value.isCameraOn
                )
            } else {
                null
            }
            if (streamCall != null && _state.value.callId == current.callId && _state.value.phase != CallUiPhase.IDLE) {
                webRtcManager.endSession()
                try {
                    streamCall.microphone.setEnabled(!_state.value.isMuted)
                    streamCall.camera.setEnabled(_state.value.isCameraOn)
                } catch (_: Exception) {}
                _state.update {
                    it.copy(
                        streamCall = streamCall,
                        streamConfigured = container.callRepository.isStreamConfigured()
                    )
                }
            } else if (_state.value.callId == current.callId && _state.value.phase != CallUiPhase.IDLE) {
                webRtcManager.startSession(
                    callId = current.callId,
                    localUid = uid,
                    participantIds = current.memberUids,
                    isInitiator = false,
                    isVideo = _state.value.isCameraOn
                )
                webRtcManager.setMuted(_state.value.isMuted)
            }
        }
    }

    fun declineIncomingCall(quickReplyText: String? = null) {
        CallAndNotificationHelper.stopIncomingRingtone(container.appContext)
        CallAndNotificationHelper.cancelIncomingCallNotification(container.appContext)
        val current = _state.value
        if (current.phase != CallUiPhase.INCOMING_RINGING) return
        ringTimeoutJob?.cancel()
        callDocObserverJob?.cancel()
        webRtcManager.endSession()
        viewModelScope.launch {
            container.callRepository.updateCallStatus(current.callId, CallStatus.DECLINED, 0L)
            if (!quickReplyText.isNullOrBlank()) {
                container.chatRepository.sendMessage(
                    chatId = current.chatId,
                    memberUids = current.memberUids,
                    text = quickReplyText,
                    type = MessageType.TEXT
                )
            }
            container.callRepository.logCallHistoryAndChatEvent(
                callId = current.callId,
                chatId = current.chatId,
                memberUids = current.memberUids,
                peerUid = current.peerUid,
                peerName = current.title,
                peerPhotoUrl = current.avatarUrl,
                direction = CallDirection.MISSED,
                callType = current.callType,
                groupCall = current.isGroupCall,
                durationSec = 0L,
                emitChatEvent = false
            )
            _state.value = ActiveCallUiState()
        }
    }

    private suspend fun handleUnansweredTimeout() {
        CallAndNotificationHelper.stopIncomingRingtone(container.appContext)
        CallAndNotificationHelper.cancelIncomingCallNotification(container.appContext)
        val current = _state.value
        timerJob?.cancel()
        callDocObserverJob?.cancel()
        webRtcManager.endSession()
        container.callRepository.leaveStreamCall(current.callId)
        container.callRepository.updateCallStatus(current.callId, CallStatus.MISSED, 0L)
        container.callRepository.logCallHistoryAndChatEvent(
            callId = current.callId,
            chatId = current.chatId,
            memberUids = current.memberUids,
            peerUid = current.peerUid,
            peerName = current.title,
            peerPhotoUrl = current.avatarUrl,
            direction = CallDirection.MISSED,
            callType = current.callType,
            groupCall = current.isGroupCall,
            durationSec = 0L,
            emitChatEvent = true
        )
        _state.update { it.copy(phase = CallUiPhase.ENDED_SUMMARY, isMinimizedPiP = false, streamCall = null) }
    }

    fun endCall() {
        CallAndNotificationHelper.stopIncomingRingtone(container.appContext)
        CallAndNotificationHelper.cancelIncomingCallNotification(container.appContext)
        val current = _state.value
        if (current.phase == CallUiPhase.IDLE) return
        ringTimeoutJob?.cancel()
        timerJob?.cancel()
        callDocObserverJob?.cancel()
        webRtcManager.endSession()

        if (current.callId.startsWith("pending_")) {
            _state.value = ActiveCallUiState()
            return
        }

        _state.update { it.copy(phase = CallUiPhase.ENDED_SUMMARY, isMinimizedPiP = false, streamCall = null) }
        viewModelScope.launch {
            val wasConnected = current.elapsedSec > 0 || current.phase == CallUiPhase.ACTIVE
            val finalStatus = if (wasConnected) CallStatus.ENDED else CallStatus.MISSED
            val direction = when {
                !wasConnected -> CallDirection.MISSED
                current.isIncomingCall -> CallDirection.INCOMING
                else -> CallDirection.OUTGOING
            }
            container.callRepository.leaveStreamCall(current.callId)
            container.callRepository.updateCallStatus(current.callId, finalStatus, current.elapsedSec)
            if (endedOrLoggedCallIds.add(current.callId)) {
                container.callRepository.logCallHistoryAndChatEvent(
                    callId = current.callId,
                    chatId = current.chatId,
                    memberUids = current.memberUids,
                    peerUid = current.peerUid,
                    peerName = current.title,
                    peerPhotoUrl = current.avatarUrl,
                    direction = direction,
                    callType = current.callType,
                    groupCall = current.isGroupCall,
                    durationSec = current.elapsedSec,
                    emitChatEvent = true
                )
            }
            val kbps = if (current.callType == CallType.VIDEO) 900L else 64L
            container.preferencesRepository.addCallUsageBytes((current.elapsedSec * kbps * 1024L) / 8L)
        }
    }

    fun dismissSummary() {
        callDocObserverJob?.cancel()
        webRtcManager.endSession()
        _state.value = ActiveCallUiState()
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        _state.update { it.copy(isMuted = next) }
        webRtcManager.setMuted(next)
        viewModelScope.launch {
            try { _state.value.streamCall?.microphone?.setEnabled(!next) } catch (_: Exception) {}
        }
    }

    fun toggleCamera() {
        val next = !_state.value.isCameraOn
        val nextType = if (next) CallType.VIDEO else _state.value.callType
        _state.update { it.copy(isCameraOn = next, callType = nextType) }
        webRtcManager.setCameraEnabled(next)
        viewModelScope.launch {
            try { _state.value.streamCall?.camera?.setEnabled(next) } catch (_: Exception) {}
        }
    }

    fun flipCamera() {
        _state.update { it.copy(isFrontCamera = !it.isFrontCamera) }
        webRtcManager.flipCamera()
        viewModelScope.launch {
            try { _state.value.streamCall?.camera?.flip() } catch (_: Exception) {}
        }
    }

    fun selectAudioOutput(kind: AudioRouteKind) {
        container.callRepository.applyAudioOutput(kind)
        _state.update { it.copy(selectedAudioRoute = kind) }
    }

    fun addParticipants(addedUids: List<String>) {
        val current = _state.value
        val merged = (current.memberUids + addedUids).distinct().take(8)
        _state.update { it.copy(memberUids = merged, isGroupCall = merged.size > 2 || it.isGroupCall) }
        webRtcManager.updateParticipants(merged)
        viewModelScope.launch {
            container.callRepository.updateCallStatus(
                callId = current.callId,
                status = CallStatus.ACTIVE,
                durationSec = current.elapsedSec,
                participants = merged
            )
        }
    }

    fun pinParticipant(participantId: String?) {
        _state.update {
            it.copy(pinnedParticipantId = if (it.pinnedParticipantId == participantId) null else participantId)
        }
    }

    fun setMinimizedPiP(minimized: Boolean) {
        _state.update { it.copy(isMinimizedPiP = minimized) }
    }

    fun retryConnection() {
        _state.update { it.copy(phase = CallUiPhase.ACTIVE) }
        startDurationTimer()
    }

    private fun startDurationTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _state.update { it.copy(elapsedSec = it.elapsedSec + 1L) }
            }
        }
    }
}
