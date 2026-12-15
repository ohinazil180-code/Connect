package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.UserPreferences
import com.example.data.model.CallType
import com.example.data.model.UserDirectoryEntry
import com.example.data.remote.AudioOutputOption
import com.example.data.remote.AudioRouteKind
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalSaFFAtColors
import com.example.ui.viewmodel.ActiveCallUiState
import com.example.ui.viewmodel.CallUiPhase
import com.example.util.FormatUtils
import io.getstream.video.android.compose.ui.components.video.VideoRenderer
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import kotlin.math.roundToInt

private tailrec fun Context?.findCallActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findCallActivity()
    else -> null
}

@Composable
fun WebRtcVideoSurface(
    track: VideoTrack,
    eglContext: EglBase.Context,
    mirror: Boolean,
    isOverlay: Boolean = false,
    modifier: Modifier = Modifier
) {
    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(rendererRef, track) {
        val renderer = rendererRef
        if (renderer != null) {
            try {
                track.addSink(renderer)
            } catch (_: Exception) {}
        }
        onDispose {
            if (renderer != null) {
                try {
                    track.removeSink(renderer)
                } catch (_: Exception) {}
            }
        }
    }

    DisposableEffect(rendererRef) {
        onDispose {
            try {
                rendererRef?.clearImage()
                rendererRef?.release()
            } catch (_: Exception) {}
            rendererRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(eglContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setZOrderMediaOverlay(isOverlay)
                setMirror(mirror)
                rendererRef = this
            }
        },
        update = { view ->
            view.setMirror(mirror)
        }
    )
}

@Composable
fun CallPermissionRationaleDialog(
    isVideoCall: Boolean,
    permanentlyDenied: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.call_perm_title)) },
        text = {
            Text(
                if (permanentlyDenied) {
                    "Microphone${if (isVideoCall) " and camera permissions are" else " permission is"} required to place calls. Please enable them in Android App Settings."
                } else {
                    stringResource(R.string.call_perm_body)
                }
            )
        },
        confirmButton = {
            Button(
                onClick = if (permanentlyDenied) onOpenSettings else onAllow,
                modifier = Modifier.testTag("call_perm_allow_button")
            ) {
                Text(if (permanentlyDenied) stringResource(R.string.action_open_settings) else stringResource(R.string.action_allow))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("call_perm_dismiss_button")) {
                Text(stringResource(R.string.action_not_now))
            }
        }
    )
}

@Composable
fun OutgoingCallScreen(
    callState: ActiveCallUiState,
    preferences: UserPreferences,
    onToggleMute: () -> Unit,
    onOpenAudioPicker: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit = {},
    onMarkConnectedForPreview: () -> Unit = {},
    onEndCall: () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (preferences.reducedMotion) 1f else 1.12f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseScale"
    )
    val hasLivePreview = callState.isCameraOn &&
        callState.localWebRtcTrack != null &&
        callState.eglBaseContext != null

    BackHandler { onEndCall() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.callBg)
    ) {
        if (hasLivePreview) {
            WebRtcVideoSurface(
                track = callState.localWebRtcTrack!!,
                eglContext = callState.eglBaseContext!!,
                mirror = callState.isFrontCamera,
                isOverlay = false,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ext.onCallMuted, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (callState.callType == CallType.VIDEO) stringResource(R.string.call_type_video)
                        else stringResource(R.string.call_type_audio),
                        color = ext.onCallMuted,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .scale(pulse)
                            .clip(CircleShape)
                            .background(ext.accent.copy(alpha = 0.16f))
                    )
                    UserAvatar(name = callState.title, photoUrl = callState.avatarUrl, size = 112.dp)
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = callState.title,
                    color = ext.onCall,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.call_status_ringing),
                    color = ext.onCallMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                CallRoundControl(
                    icon = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = if (callState.isMuted) stringResource(R.string.call_unmute) else stringResource(R.string.call_mute),
                    active = callState.isMuted,
                    onClick = onToggleMute,
                    tag = "outgoing_mute_button"
                )
                CallRoundControl(
                    icon = audioRouteIcon(callState.selectedAudioRoute),
                    label = stringResource(R.string.call_speaker),
                    active = callState.selectedAudioRoute == AudioRouteKind.SPEAKER,
                    onClick = onOpenAudioPicker,
                    tag = "outgoing_audio_button"
                )
                CallRoundControl(
                    icon = if (callState.isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                    label = stringResource(R.string.call_video),
                    active = callState.isCameraOn,
                    onClick = onToggleCamera,
                    tag = "outgoing_camera_button"
                )
                if (callState.isCameraOn) {
                    CallRoundControl(
                        icon = Icons.Filled.Cameraswitch,
                        label = stringResource(R.string.call_flip),
                        onClick = onFlipCamera,
                        tag = "outgoing_flip_button"
                    )
                }
                CallRoundControl(
                    icon = Icons.Filled.CallEnd,
                    label = stringResource(R.string.call_end),
                    background = ext.callEnd,
                    onClick = onEndCall,
                    tag = "outgoing_end_button"
                )
            }
        }
    }
}

@Composable
fun IncomingCallScreen(
    callState: ActiveCallUiState,
    onAccept: () -> Unit,
    onDecline: (quickReply: String?) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    var showQuickReply by remember { mutableStateOf(false) }

    BackHandler { /* keep explicit accept/decline */ }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.callBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        ) {
            Text(
                text = if (callState.callType == CallType.VIDEO) stringResource(R.string.call_type_video)
                else stringResource(R.string.call_type_audio),
                color = ext.onCallMuted,
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(modifier = Modifier.height(32.dp))
            UserAvatar(name = callState.title, photoUrl = callState.avatarUrl, size = 120.dp)
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = callState.title,
                color = ext.onCall,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (callState.isGroupCall) "Group call · ${callState.memberUids.size} participants" else "Incoming call…",
                color = ext.onCallMuted,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            TextButton(
                onClick = { showQuickReply = true },
                modifier = Modifier.testTag("incoming_quick_reply_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = ext.onCall)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.call_quick_reply), color = ext.onCall)
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                CallRoundControl(
                    icon = Icons.Filled.CallEnd,
                    label = stringResource(R.string.action_decline),
                    background = ext.callEnd,
                    sizeDp = 64,
                    onClick = { onDecline(null) },
                    tag = "incoming_decline_button"
                )
                CallRoundControl(
                    icon = if (callState.callType == CallType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                    label = stringResource(R.string.action_accept),
                    background = ext.callAccept,
                    sizeDp = 64,
                    onClick = onAccept,
                    tag = "incoming_accept_button"
                )
            }
        }
    }

    if (showQuickReply) {
        val replies = listOf(
            stringResource(R.string.quick_reply_later),
            stringResource(R.string.quick_reply_busy),
            stringResource(R.string.quick_reply_meeting)
        )
        AlertDialog(
            onDismissRequest = { showQuickReply = false },
            title = { Text("Decline with message") },
            text = {
                Column {
                    replies.forEach { msg ->
                        ListItem(
                            headlineContent = { Text(msg) },
                            modifier = Modifier.clickable {
                                showQuickReply = false
                                onDecline(msg)
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickReply = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ActiveCallScreen(
    uid: String,
    callState: ActiveCallUiState,
    directoryUsers: List<UserDirectoryEntry>,
    preferences: UserPreferences,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onSelectAudioOutput: (AudioRouteKind) -> Unit,
    onAddParticipants: (List<String>) -> Unit,
    onPinParticipant: (String?) -> Unit,
    onSwapPiP: () -> Unit = {},
    onMinimizePiP: () -> Unit,
    onRetryConnection: () -> Unit,
    onEndCall: () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val context = LocalContext.current
    val directoryByUid = remember(directoryUsers) { directoryUsers.associateBy { it.uid } }

    var controlsVisible by remember { mutableStateOf(true) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showParticipantsGridSheet by remember { mutableStateOf(false) }
    var showEndUndoToast by remember { mutableStateOf(false) }
    var pipOffsetX by remember { mutableFloatStateOf(0f) }
    var pipOffsetY by remember { mutableFloatStateOf(0f) }

    // Screenshot block FLAG_SECURE on active call if enabled
    DisposableEffect(preferences.screenshotBlock) {
        val activity = context.findCallActivity()
        if (preferences.screenshotBlock) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (preferences.screenshotBlock) {
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    val streamCall = callState.streamCall
    val remoteParticipants = streamCall?.state?.remoteParticipants?.collectAsStateWithLifecycle()?.value ?: emptyList()
    val localParticipant = streamCall?.state?.localParticipant?.collectAsStateWithLifecycle()?.value
    val eglContext = callState.eglBaseContext
    val localWebRtcTrack = callState.localWebRtcTrack
    val remoteWebRtcTracks = callState.remoteWebRtcTracks
    val hasActiveRemoteVideo = remoteParticipants.any { it.video.value?.enabled == true } ||
        remoteWebRtcTracks.entries.any { (rUid, _) -> callState.remoteCameraStates[rUid] ?: true }

    // Auto-hide video controls after 5 seconds only when remote video is live
    LaunchedEffect(controlsVisible, hasActiveRemoteVideo) {
        if (controlsVisible && hasActiveRemoteVideo) {
            delay(5000L)
            controlsVisible = false
        }
    }

    // 3-second accidental hangup undo grace
    LaunchedEffect(showEndUndoToast) {
        if (showEndUndoToast) {
            delay(3000L)
            if (showEndUndoToast) {
                showEndUndoToast = false
                onEndCall()
            }
        }
    }

    BackHandler { onMinimizePiP() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.callBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable { controlsVisible = !controlsVisible }
    ) {
        val showVideoStage = callState.isCameraOn || callState.callType == CallType.VIDEO || hasActiveRemoteVideo

        // Main stage (Video or Group Grid or Audio Stage)
        if (showVideoStage) {
            if (callState.isGroupCall && streamCall != null && remoteParticipants.size > 1) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(remoteParticipants.take(6), key = { it.sessionId }) { participant ->
                        val videoState by participant.video.collectAsStateWithLifecycle()
                        val pUserId by participant.userId.collectAsStateWithLifecycle()
                        val pRawName by participant.name.collectAsStateWithLifecycle()
                        Box(
                            modifier = Modifier
                                .height(210.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(ext.callSurface)
                                .clickable { onPinParticipant(pUserId) }
                        ) {
                            if (videoState != null && videoState!!.enabled) {
                                VideoRenderer(
                                    modifier = Modifier.fillMaxSize(),
                                    call = streamCall,
                                    video = videoState
                                )
                            } else {
                                val pName = directoryByUid[pUserId]?.name ?: pRawName.ifBlank { "Friend" }
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    UserAvatar(name = pName, photoUrl = directoryByUid[pUserId]?.photoUrl, size = 64.dp)
                                }
                            }
                            Text(
                                text = directoryByUid[pUserId]?.name ?: pRawName.ifBlank { "Friend" },
                                color = ext.onCall,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            } else if (callState.isGroupCall && streamCall == null && callState.memberUids.count { it != uid } > 1) {
                val remoteUids = callState.memberUids.filter { it != uid }.take(6)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(remoteUids, key = { it }) { rUid ->
                        val track = remoteWebRtcTracks[rUid]
                        val camOn = callState.remoteCameraStates[rUid] ?: (track != null)
                        val rUser = directoryByUid[rUid]
                        val rName = rUser?.name ?: "Friend"
                        Box(
                            modifier = Modifier
                                .height(210.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(ext.callSurface)
                                .clickable { onPinParticipant(rUid) }
                        ) {
                            if (track != null && camOn && eglContext != null) {
                                WebRtcVideoSurface(
                                    track = track,
                                    eglContext = eglContext,
                                    mirror = false,
                                    isOverlay = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    UserAvatar(name = rName, photoUrl = rUser?.photoUrl, size = 64.dp)
                                }
                            }
                            Text(
                                text = rName,
                                color = ext.onCall,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            } else if (streamCall != null) {
                val primaryRemote = remoteParticipants.firstOrNull {
                    callState.pinnedParticipantId == null || it.userId.value == callState.pinnedParticipantId
                } ?: remoteParticipants.firstOrNull()
                val remoteVideo = primaryRemote?.video?.collectAsStateWithLifecycle()?.value
                if (remoteVideo != null && remoteVideo.enabled) {
                    VideoRenderer(
                        modifier = Modifier.fillMaxSize(),
                        call = streamCall,
                        video = remoteVideo
                    )
                } else {
                    RemoteVideoPlaceholder(
                        title = callState.title,
                        avatarUrl = callState.avatarUrl,
                        statusLabel = FormatUtils.formatDurationMmSs(callState.elapsedSec, preferences.banglaDigits)
                    )
                }
            } else {
                // Built-in WebRTC 1:1 / Pinned stage (supports tapping PiP to swap local & remote)
                val primaryRemoteUid = remoteWebRtcTracks.keys.firstOrNull {
                    callState.pinnedParticipantId == null || it == callState.pinnedParticipantId
                } ?: remoteWebRtcTracks.keys.firstOrNull()
                val primaryRemoteTrack = primaryRemoteUid?.let { remoteWebRtcTracks[it] }
                val remoteCamEnabled = primaryRemoteUid?.let { callState.remoteCameraStates[it] ?: true } ?: false

                val mainIsLocal = callState.isSwappedPiP && callState.isCameraOn && localWebRtcTrack != null && eglContext != null
                if (mainIsLocal && localWebRtcTrack != null && eglContext != null) {
                    WebRtcVideoSurface(
                        track = localWebRtcTrack,
                        eglContext = eglContext,
                        mirror = callState.isFrontCamera,
                        isOverlay = false,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (primaryRemoteTrack != null && remoteCamEnabled && eglContext != null) {
                    WebRtcVideoSurface(
                        track = primaryRemoteTrack,
                        eglContext = eglContext,
                        mirror = false,
                        isOverlay = false,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val statusHint = when {
                        primaryRemoteUid != null && !remoteCamEnabled -> "Camera off · ${FormatUtils.formatDurationMmSs(callState.elapsedSec, preferences.banglaDigits)}"
                        else -> "Connecting video… · ${FormatUtils.formatDurationMmSs(callState.elapsedSec, preferences.banglaDigits)}"
                    }
                    RemoteVideoPlaceholder(
                        title = callState.title,
                        avatarUrl = callState.avatarUrl,
                        statusLabel = statusHint
                    )
                }
            }

            // Draggable Self-View / Swapped PiP
            val primaryRemoteUid = remoteWebRtcTracks.keys.firstOrNull {
                callState.pinnedParticipantId == null || it == callState.pinnedParticipantId
            } ?: remoteWebRtcTracks.keys.firstOrNull()
            val primaryRemoteTrack = primaryRemoteUid?.let { remoteWebRtcTracks[it] }
            val remoteCamEnabled = primaryRemoteUid?.let { callState.remoteCameraStates[it] ?: true } ?: false
            val showWebRtcPiP = (callState.isCameraOn && localWebRtcTrack != null) ||
                (callState.isSwappedPiP && primaryRemoteTrack != null && remoteCamEnabled)

            if (callState.isCameraOn || showWebRtcPiP) {
                val localVideo = localParticipant?.video?.collectAsStateWithLifecycle()?.value
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 72.dp, end = 16.dp)
                        .offset { IntOffset(pipOffsetX.roundToInt(), pipOffsetY.roundToInt()) }
                        .size(width = 112.dp, height = 156.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ext.callSurface)
                        .border(1.dp, ext.onCallMuted.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .clickable { if (streamCall == null) onSwapPiP() }
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                pipOffsetX += dragAmount.x
                                pipOffsetY += dragAmount.y
                            }
                        }
                ) {
                    if (streamCall != null && localVideo != null && localVideo.enabled) {
                        VideoRenderer(modifier = Modifier.fillMaxSize(), call = streamCall, video = localVideo)
                    } else if (streamCall == null && eglContext != null) {
                        val pipTrack = if (callState.isSwappedPiP) primaryRemoteTrack else localWebRtcTrack
                        val pipVisible = if (callState.isSwappedPiP) (pipTrack != null && remoteCamEnabled) else (callState.isCameraOn && pipTrack != null)
                        val pipMirror = if (callState.isSwappedPiP) false else callState.isFrontCamera
                        if (pipVisible && pipTrack != null) {
                            WebRtcVideoSurface(
                                track = pipTrack,
                                eglContext = eglContext,
                                mirror = pipMirror,
                                isOverlay = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = if (callState.isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                    contentDescription = "Your camera",
                                    tint = ext.onCall
                                )
                            }
                        }
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = if (callState.isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = "Your camera",
                                tint = ext.onCall
                            )
                        }
                    }
                }
            }
        } else {
            // Audio Call Stage
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                if (callState.isGroupCall) {
                    Text(callState.title, color = ext.onCall, style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = FormatUtils.formatDurationMmSs(callState.elapsedSec, preferences.banglaDigits),
                        color = ext.onCallMuted,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        items(callState.memberUids.take(6), key = { it }) { mUid ->
                            val member = directoryByUid[mUid]
                            val label = if (mUid == uid) "You" else (member?.name ?: "Friend")
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ext.callSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPinParticipant(mUid) }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    UserAvatar(name = label, photoUrl = member?.photoUrl, size = 56.dp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(label, color = ext.onCall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    if (callState.memberUids.size > 6) {
                        TextButton(onClick = { showParticipantsGridSheet = true }) {
                            Text("View all ${callState.memberUids.size} participants", color = ext.accent)
                        }
                    }
                } else {
                    UserAvatar(name = callState.title, photoUrl = callState.avatarUrl, size = 124.dp)
                    Spacer(modifier = Modifier.height(22.dp))
                    Text(callState.title, color = ext.onCall, style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = FormatUtils.formatDurationMmSs(callState.elapsedSec, preferences.banglaDigits),
                        color = ext.onCallMuted,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (callState.isMuted) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(shape = CircleShape, color = ext.callSurface) {
                            Text(
                                text = stringResource(R.string.call_muted_label),
                                color = ext.onCall,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Top Bar Controls
        AnimatedVisibility(
            visible = controlsVisible || callState.phase != CallUiPhase.ACTIVE,
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    IconButton(onClick = onMinimizePiP, modifier = Modifier.testTag("call_minimize_pip_button")) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Minimize to PiP", tint = ext.onCall)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(callState.title, color = ext.onCall, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            text = "${FormatUtils.formatDurationMmSs(callState.elapsedSec, preferences.banglaDigits)} · ${callState.networkQuality}",
                            color = ext.onCallMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (callState.isGroupCall) {
                        IconButton(onClick = { showParticipantsGridSheet = true }) {
                            Icon(Icons.Filled.GridView, contentDescription = "Participants grid", tint = ext.onCall)
                        }
                    }
                    IconButton(onClick = { showAddSheet = true }, modifier = Modifier.testTag("call_add_participant_button")) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Add participants", tint = ext.onCall)
                    }
                    IconButton(onClick = { showInfoSheet = true }, modifier = Modifier.testTag("call_info_button")) {
                        Icon(Icons.Filled.Info, contentDescription = "Call info", tint = ext.onCall)
                    }
                }

                if (callState.phase == CallUiPhase.RECONNECTING || callState.phase == CallUiPhase.DROPPED) {
                    Surface(
                        color = if (callState.phase == CallUiPhase.DROPPED) ext.callEnd else ext.callReconnect,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (callState.phase == CallUiPhase.DROPPED) stringResource(R.string.call_status_dropped)
                                else stringResource(R.string.call_status_reconnecting),
                                color = ext.onCall,
                                style = MaterialTheme.typography.labelLarge
                            )
                            if (callState.phase == CallUiPhase.DROPPED) {
                                TextButton(onClick = onRetryConnection) {
                                    Icon(Icons.Filled.Refresh, null, tint = ext.onCall)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.action_retry), color = ext.onCall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Dock Controls
        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 18.dp)
            ) {
                if (showEndUndoToast) {
                    Surface(
                        shape = CircleShape,
                        color = ext.callSurface,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text("Ending call…", color = ext.onCall)
                            Spacer(modifier = Modifier.width(10.dp))
                            TextButton(onClick = { showEndUndoToast = false }) {
                                Text("Undo", color = ext.accent)
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = ext.callSurface.copy(alpha = 0.92f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        CallRoundControl(
                            icon = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            label = if (callState.isMuted) stringResource(R.string.call_unmute) else stringResource(R.string.call_mute),
                            active = callState.isMuted,
                            onClick = onToggleMute,
                            tag = "active_call_mute_button"
                        )
                        CallRoundControl(
                            icon = audioRouteIcon(callState.selectedAudioRoute),
                            label = stringResource(R.string.call_speaker),
                            active = callState.selectedAudioRoute == AudioRouteKind.SPEAKER,
                            onClick = { showAudioSheet = true },
                            tag = "active_call_audio_button"
                        )
                        CallRoundControl(
                            icon = if (callState.isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            label = stringResource(R.string.call_camera),
                            active = callState.isCameraOn,
                            onClick = onToggleCamera,
                            tag = "active_call_camera_button"
                        )
                        if (callState.isCameraOn) {
                            CallRoundControl(
                                icon = Icons.Filled.Cameraswitch,
                                label = stringResource(R.string.call_flip),
                                onClick = onFlipCamera,
                                tag = "active_call_flip_button"
                            )
                        }

                        // End call: 1s long-press for group calls; 3s Undo grace for 1:1
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = ext.callEnd,
                                modifier = Modifier
                                    .size(56.dp)
                                    .combinedClickable(
                                        onClick = {
                                            showEndUndoToast = true
                                        },
                                        onLongClick = { onEndCall() }
                                    )
                                    .testTag("active_call_end_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = stringResource(R.string.call_end), tint = Color.White)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(stringResource(R.string.call_end), color = ext.onCallMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showAudioSheet) {
        AudioOutputPickerSheet(
            options = callState.availableAudioOutputs,
            selected = callState.selectedAudioRoute,
            onSelect = {
                onSelectAudioOutput(it)
                showAudioSheet = false
            },
            onDismiss = { showAudioSheet = false }
        )
    }

    if (showInfoSheet) {
        ModalBottomSheet(onDismissRequest = { showInfoSheet = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                Text(stringResource(R.string.call_info_title), style = MaterialTheme.typography.titleMedium)
                Text("Media encrypted in transit (SRTP / DTLS)")
                Text("Network quality: ${callState.networkQuality}")
                Text(
                    "Media session: " + when {
                        callState.streamCall != null -> "Connected (HD SFU)"
                        callState.webRtcActive -> "Connected (P2P WebRTC)"
                        else -> "Connecting…"
                    }
                )
                Text("Participants (${callState.memberUids.size}/8)")
                callState.memberUids.forEach { mUid ->
                    Text("• ${if (mUid == uid) "You" else (directoryByUid[mUid]?.name ?: mUid)}")
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showAddSheet) {
        val candidates = directoryUsers.filter { it.uid != uid && it.uid !in callState.memberUids }
        val toAdd = remember { mutableStateListOf<String>() }
        val remainingSlots = (8 - callState.memberUids.size).coerceAtLeast(0)
        ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("${stringResource(R.string.add_participants_title)} (max 8)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(candidates, key = { it.uid }) { user ->
                        val checked = user.uid in toAdd
                        ListItem(
                            headlineContent = { Text(user.name) },
                            leadingContent = { UserAvatar(name = user.name, photoUrl = user.photoUrl, size = 38.dp) },
                            trailingContent = {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { now ->
                                        if (now && toAdd.size < remainingSlots) toAdd.add(user.uid)
                                        else toAdd.remove(user.uid)
                                    }
                                )
                            },
                            modifier = Modifier.clickable {
                                if (checked) toAdd.remove(user.uid)
                                else if (toAdd.size < remainingSlots) toAdd.add(user.uid)
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    enabled = toAdd.isNotEmpty(),
                    onClick = {
                        onAddParticipants(toAdd.toList())
                        showAddSheet = false
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Invite to call")
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showParticipantsGridSheet) {
        ModalBottomSheet(onDismissRequest = { showParticipantsGridSheet = false }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Participants (${callState.memberUids.size}/8)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                callState.memberUids.forEach { mUid ->
                    val name = if (mUid == uid) "You" else (directoryByUid[mUid]?.name ?: "Friend")
                    val isPinned = callState.pinnedParticipantId == mUid
                    ListItem(
                        headlineContent = { Text(name) },
                        leadingContent = { UserAvatar(name = name, photoUrl = directoryByUid[mUid]?.photoUrl, size = 38.dp) },
                        trailingContent = {
                            IconButton(onClick = { onPinParticipant(mUid) }) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = "Pin speaker",
                                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioOutputPickerSheet(
    options: List<AudioOutputOption>,
    selected: AudioRouteKind,
    onSelect: (AudioRouteKind) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.audio_output_title), style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            options.forEach { opt ->
                ListItem(
                    headlineContent = { Text(opt.label) },
                    leadingContent = { Icon(audioRouteIcon(opt.kind), contentDescription = null) },
                    trailingContent = {
                        RadioButton(selected = selected == opt.kind, onClick = { onSelect(opt.kind) })
                    },
                    modifier = Modifier.clickable { onSelect(opt.kind) }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun FloatingPiPMiniWindow(
    callState: ActiveCallUiState,
    onExpand: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalSaFFAtColors.current
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ext.callSurface,
        shadowElevation = 8.dp,
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            }
            .clickable(onClick = onExpand)
            .testTag("floating_pip_window")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            UserAvatar(name = callState.title, photoUrl = callState.avatarUrl, size = 36.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(callState.title, color = ext.onCall, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Text(
                    text = FormatUtils.formatDurationMmSs(callState.elapsedSec),
                    color = ext.accent,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            IconButton(onClick = onEndCall, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = ext.callEnd)
            }
        }
    }
}

@Composable
fun CallEndedSummaryScreen(
    callState: ActiveCallUiState,
    preferences: UserPreferences,
    onCallAgain: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    BackHandler { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.callBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            UserAvatar(name = callState.title, photoUrl = callState.avatarUrl, size = 96.dp)
            Spacer(modifier = Modifier.height(20.dp))
            Text(stringResource(R.string.call_ended_title), color = ext.onCall, style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(callState.title, color = ext.onCallMuted, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (callState.elapsedSec > 0) FormatUtils.formatDurationMmSs(callState.elapsedSec, preferences.banglaDigits)
                else "No answer",
                color = ext.onCallMuted,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(36.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp).testTag("call_summary_close_button")
                ) {
                    Text(stringResource(R.string.action_close), color = ext.onCall)
                }
                Button(
                    onClick = onCallAgain,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.callAccept, contentColor = ext.onAccent),
                    modifier = Modifier.height(48.dp).testTag("call_summary_again_button")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.call_again))
                }
            }
        }
    }
}

@Composable
private fun CallRoundControl(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    background: Color? = null,
    sizeDp: Int = 56,
    onClick: () -> Unit,
    tag: String
) {
    val ext = LocalSaFFAtColors.current
    val bgColor = background ?: if (active) ext.onCall else ext.callSurface
    val iconTint = if (background != null) Color.White else if (active) ext.callBg else ext.onCall

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = bgColor,
            modifier = Modifier
                .size(sizeDp.dp)
                .clickable(onClick = onClick)
                .testTag(tag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = label, tint = iconTint)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, color = ext.onCallMuted, style = MaterialTheme.typography.labelSmall)
    }
}

private fun audioRouteIcon(kind: AudioRouteKind): ImageVector = when (kind) {
    AudioRouteKind.SPEAKER -> Icons.Filled.VolumeUp
    AudioRouteKind.BLUETOOTH -> Icons.Filled.Bluetooth
    AudioRouteKind.WIRED -> Icons.Filled.Headset
    AudioRouteKind.EARPIECE -> Icons.Filled.PhoneInTalk
}

@Composable
private fun RemoteVideoPlaceholder(
    title: String,
    avatarUrl: String?,
    statusLabel: String
) {
    val ext = LocalSaFFAtColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        UserAvatar(name = title, photoUrl = avatarUrl, size = 112.dp)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            color = ext.onCall,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = statusLabel,
            color = ext.onCallMuted,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
    }
}
