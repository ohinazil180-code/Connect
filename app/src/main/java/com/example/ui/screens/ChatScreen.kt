package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.WindowManager
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.SaFFAtChAtApplication
import com.example.data.local.AppLanguage
import com.example.data.local.UserPreferences
import com.example.data.local.WallpaperMode
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.GroupRoleMode
import com.example.data.model.MessageType
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ReadTickIcon
import com.example.ui.components.ShimmerListPlaceholder
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalSaFFAtColors
import com.example.ui.viewmodel.AiStreamUiState
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.util.FormatUtils
import com.example.util.MediaUtils
import kotlinx.coroutines.launch

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    uid: String,
    chat: ChatThread,
    allChats: List<ChatThread>,
    currentUser: UserAccount,
    directoryUsers: List<UserDirectoryEntry>,
    preferences: UserPreferences,
    isOffline: Boolean,
    initialDraft: String,
    viewModel: ChatDetailViewModel,
    aiSummaryState: AiStreamUiState,
    onRequestAiSummary: (chatTitle: String, transcriptLines: List<String>) -> Unit,
    onDismissAiSummary: () -> Unit,
    onContinueSummaryInAiChat: (chatTitle: String, summaryText: String) -> Unit,
    onBack: () -> Unit,
    onOpenGroupInfo: () -> Unit,
    onOpenMediaGallery: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onAcceptRequest: () -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
    onReportUser: (String, String, String?, List<String>, (Result<Unit>) -> Unit) -> Unit,
    onExportTranscript: (String) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val outboxPending by viewModel.cachedOutbox.collectAsStateWithLifecycle()
    val typingUsers by viewModel.typingUsers.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val mediaUploadProgress by viewModel.mediaUploadProgress.collectAsStateWithLifecycle()

    val directoryByUid = remember(directoryUsers) { directoryUsers.associateBy { it.uid } }
    val peerUid = remember(chat, uid) { if (chat.isGroupChat()) null else chat.participants.firstOrNull { it != uid } }
    val peer = peerUid?.let { directoryByUid[it] }
    val chatTitle = if (chat.isGroupChat()) (chat.name ?: "Group") else (peer?.name ?: "Friend")
    val chatPhoto = if (chat.isGroupChat()) chat.photoUrl else peer?.photoUrl
    val isPeerBlocked = peerUid != null && peerUid in currentUser.blocked

    var composerText by remember(chat.id) { mutableStateOf(initialDraft) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var infoMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var zoomMediaMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var activeVideoMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showAiSummarySheet by remember { mutableStateOf(false) }
    var hasUnreadDividerBelow by remember { mutableStateOf(false) }

    var isRecordingAudio by remember { mutableStateOf(false) }
    var mediaRecorder by remember { mutableStateOf<android.media.MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<java.io.File?>(null) }
    var recordingStartMillis by remember { mutableStateOf(0L) }

    val canSendInGroup = !chat.isGroupChat() ||
        chat.sendMessagesMode == GroupRoleMode.EVERYONE.key ||
        uid in chat.admins

    // Screenshot block FLAG_SECURE on sensitive chat screen
    DisposableEffect(preferences.screenshotBlock) {
        val activity = context.findActivity()
        if (preferences.screenshotBlock) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (preferences.screenshotBlock) {
                activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    LaunchedEffect(editingMessage) {
        editingMessage?.let { composerText = it.text }
    }

    LaunchedEffect(actionError) {
        actionError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionError()
        }
    }

    val allMessages = (messagesState as? UiState.Success)?.data ?: emptyList()
    val visibleMessages = remember(allMessages, searchQuery, uid) {
        allMessages.filter { msg ->
            uid !in msg.deletedFor && (searchQuery.isBlank() || msg.text.contains(searchQuery, ignoreCase = true))
        }
    }

    // Mark delivered & read on open / new incoming messages
    LaunchedEffect(allMessages.size, currentUser.readReceiptsEnabled()) {
        if (allMessages.isNotEmpty()) {
            viewModel.markRead(allMessages, currentUser.readReceiptsEnabled())
        }
    }

    // Auto-scroll to bottom when new message arrives if near bottom
    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            val lastIdx = visibleMessages.lastIndex
            val nearBottom = listState.firstVisibleItemIndex >= (lastIdx - 4).coerceAtLeast(0)
            if (nearBottom || lastIdx < 15) {
                listState.animateScrollToItem(lastIdx)
                hasUnreadDividerBelow = false
            } else {
                hasUnreadDividerBelow = true
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (!chat.isAcceptedFor(uid)) onAcceptRequest()
            viewModel.sendPickedImage(memberUids = chat.participants, uri = uri)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (!chat.isAcceptedFor(uid)) onAcceptRequest()
            viewModel.sendPickedVideo(memberUids = chat.participants, uri = uri)
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            if (!chat.isAcceptedFor(uid)) onAcceptRequest()
            viewModel.sendPickedDocument(memberUids = chat.participants, uri = uri)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            scope.launch { snackbarHostState.showSnackbar("Microphone permission needed to record voice note") }
        }
    }

    val subtitleText = when {
        typingUsers.isNotEmpty() -> {
            if (chat.isGroupChat()) "${typingUsers.first().senderName ?: "Someone"} ${stringResource(R.string.status_typing)}"
            else stringResource(R.string.status_typing)
        }
        chat.isGroupChat() -> "${chat.participants.size} members"
        peer?.online == true -> stringResource(R.string.status_online)
        peer?.lastSeen != null -> "last seen ${FormatUtils.formatTime12h(peer.lastSeen.toDate().time, preferences.banglaDigits)}"
        else -> ""
    }

    val pinnedMsg = chat.pinnedMessageId?.takeIf { it.isNotBlank() }?.let { pid ->
        allMessages.firstOrNull { it.id == pid }
    }

    if (zoomMediaMessage != null) {
        val currentZoom = zoomMediaMessage!!
        BackHandler { zoomMediaMessage = null }
        ZoomableMediaViewer(
            mediaUrl = currentZoom.mediaUrl ?: "",
            mediaName = currentZoom.mediaName,
            onShare = {
                val url = currentZoom.mediaUrl ?: return@ZoomableMediaViewer
                viewModel.resolveMediaFile(url, currentZoom.mediaName) { res ->
                    res.onSuccess { file ->
                        val shared = MediaUtils.shareFileWithFileProvider(
                            context,
                            file,
                            MediaUtils.guessMimeTypeFromName(currentZoom.mediaName ?: file.name)
                        )
                        if (!shared) scope.launch { snackbarHostState.showSnackbar("Unable to share image") }
                    }.onFailure {
                        scope.launch { snackbarHostState.showSnackbar("Failed to prepare image for sharing") }
                    }
                }
            },
            onDismiss = { zoomMediaMessage = null }
        )
        return
    }

    if (activeVideoMessage != null) {
        val currentVid = activeVideoMessage!!
        BackHandler { activeVideoMessage = null }
        InAppVideoPlayerDialog(
            mediaUrl = currentVid.mediaUrl ?: "",
            mediaName = currentVid.mediaName ?: "Video",
            resolveMediaFile = { url, name, cb -> viewModel.resolveMediaFile(url, name, cb) },
            onDismiss = { activeVideoMessage = null }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ext.onTopBar
                        )
                    }
                },
                title = {
                    if (searchExpanded) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search messages…") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_search_input")
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (chat.isGroupChat()) onOpenGroupInfo() else onOpenMediaGallery()
                                }
                        ) {
                            UserAvatar(name = chatTitle, photoUrl = chatPhoto, size = 38.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chatTitle,
                                    color = ext.onTopBar,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (subtitleText.isNotBlank()) {
                                    Text(
                                        text = subtitleText,
                                        color = ext.onTopBar.copy(alpha = 0.85f),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (!searchExpanded) {
                        IconButton(
                            onClick = onStartVideoCall,
                            enabled = !isPeerBlocked,
                            modifier = Modifier.testTag("chat_video_call_button")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = ext.onTopBar)
                        }
                        IconButton(
                            onClick = onStartAudioCall,
                            enabled = !isPeerBlocked,
                            modifier = Modifier.testTag("chat_audio_call_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Audio call", tint = ext.onTopBar)
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("chat_overflow_button")
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.MoreVert,
                                contentDescription = "Chat options",
                                tint = ext.onTopBar
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ai_summarize_chat)) },
                                leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = {
                                    showOverflowMenu = false
                                    val lines = allMessages
                                        .filter { !it.deletedForAll && it.text.isNotBlank() }
                                        .takeLast(40)
                                        .map { m ->
                                            val sender = if (m.senderId == uid) currentUser.name
                                            else (directoryByUid[m.senderId]?.name ?: "Friend")
                                            "$sender: ${m.text}"
                                        }
                                    showAiSummarySheet = true
                                    onRequestAiSummary(chatTitle, lines)
                                },
                                modifier = Modifier.testTag("chat_ai_summarize_item")
                            )
                            DropdownMenuItem(
                                text = { Text(if (searchExpanded) "Close search" else "Search messages") },
                                leadingIcon = { Icon(Icons.Filled.Search, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) searchQuery = ""
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.media_gallery_title)) },
                                leadingIcon = { Icon(Icons.Filled.PhotoLibrary, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenMediaGallery()
                                }
                            )
                            if (chat.isGroupChat()) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.group_info_title)) },
                                    leadingIcon = { Icon(Icons.Filled.Info, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenGroupInfo()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Export chat (.txt)") },
                                leadingIcon = { Icon(Icons.Filled.Share, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val transcript = buildString {
                                        appendLine("SaFFAtChAt Export — $chatTitle")
                                        allMessages.forEach { m ->
                                            val sender = if (m.senderId == uid) currentUser.name else (directoryByUid[m.senderId]?.name ?: "Friend")
                                            val time = m.createdAt?.toDate()?.time?.let { FormatUtils.formatTime12h(it) } ?: ""
                                            appendLine("[$time] $sender: ${m.text}")
                                        }
                                    }
                                    onExportTranscript(transcript)
                                }
                            )
                            if (peerUid != null) {
                                DropdownMenuItem(
                                    text = { Text(if (isPeerBlocked) "Unblock user" else stringResource(R.string.action_block)) },
                                    leadingIcon = { Icon(Icons.Filled.Block, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleBlock(peerUid, !isPeerBlocked)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Report user") },
                                    leadingIcon = { Icon(Icons.Filled.Report, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showReportDialog = true
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            ChatWallpaperLayer(preferences = preferences)

            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = isOffline) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.offline_banner),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }

                // Message request banner (non-contact first DM)
                if (!chat.isAcceptedFor(uid) && peerUid != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.label_request_banner),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onAcceptRequest,
                                    shape = CircleShape,
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text(stringResource(R.string.action_accept))
                                }
                                OutlinedButton(
                                    onClick = { onToggleBlock(peerUid, true) },
                                    shape = CircleShape,
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text(stringResource(R.string.action_block), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // Pinned message banner
                if (pinnedMsg != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f),
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val idx = visibleMessages.indexOfFirst { it.id == pinnedMsg.id }
                                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pinnedMsg.text.ifBlank { "Pinned media" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.togglePin(pinnedMsg.id, true) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Unpin", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Messages List
                Box(modifier = Modifier.weight(1f)) {
                    when (messagesState) {
                        is UiState.Loading -> ShimmerListPlaceholder(count = 5)
                        is UiState.Error -> EmptyStateCard(
                            title = "Could not load conversation",
                            body = (messagesState as UiState.Error).message
                        )
                        is UiState.Success -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (allMessages.size >= 30) {
                                    item {
                                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            TextButton(onClick = { viewModel.loadMoreMessages() }) {
                                                Text("Load earlier messages")
                                            }
                                        }
                                    }
                                }

                                visibleMessages.forEachIndexed { index, msg ->
                                    val msgMillis = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                                    val prevMillis = visibleMessages.getOrNull(index - 1)?.createdAt?.toDate()?.time
                                    val msgDayLabel = FormatUtils.formatDateDivider(
                                        millis = msgMillis,
                                        useBangla = preferences.language == AppLanguage.BANGLA,
                                        useBanglaDigits = preferences.banglaDigits
                                    )
                                    val prevDayLabel = prevMillis?.let {
                                        FormatUtils.formatDateDivider(
                                            millis = it,
                                            useBangla = preferences.language == AppLanguage.BANGLA,
                                            useBanglaDigits = preferences.banglaDigits
                                        )
                                    }
                                    if (msgDayLabel != prevDayLabel) {
                                        item(key = "date_${msg.id}") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f)
                                                ) {
                                                    Text(
                                                        text = msgDayLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    item(key = msg.id) {
                                        val isMine = msg.senderId == uid
                                        val senderName = if (isMine) currentUser.name
                                        else (directoryByUid[msg.senderId]?.name ?: "Friend")
                                        MessageBubbleRow(
                                            uid = uid,
                                            message = msg,
                                            isMine = isMine,
                                            isGroupChat = chat.isGroupChat(),
                                            senderName = senderName,
                                            participantCount = chat.participants.size,
                                            useBanglaDigits = preferences.banglaDigits,
                                            onLongPress = {
                                                if (preferences.hapticFeedback) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                                selectedMessage = msg
                                            },
                                            onMediaClick = { _ ->
                                                if (msg.messageTypeEnum() == MessageType.VIDEO) {
                                                    activeVideoMessage = msg
                                                } else {
                                                    zoomMediaMessage = msg
                                                }
                                            },
                                            onDocClick = { url ->
                                                scope.launch { snackbarHostState.showSnackbar("Preparing ${msg.mediaName ?: "file"}…") }
                                                viewModel.resolveMediaFile(url, msg.mediaName) { res ->
                                                    res.onSuccess { file ->
                                                        val mime = MediaUtils.guessMimeTypeFromName(msg.mediaName ?: file.name)
                                                        val opened = MediaUtils.openFileWithFileProvider(context, file, mime)
                                                        if (!opened) {
                                                            scope.launch { snackbarHostState.showSnackbar("No app found to open this file") }
                                                        }
                                                    }.onFailure { err ->
                                                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "Unable to open file") }
                                                    }
                                                }
                                            },
                                            onQuickReact = { emoji -> viewModel.react(msg, emoji) }
                                        )
                                    }
                                }

                                // Offline queued messages indicator
                                items(outboxPending, key = { "out_${it.messageId}" }) { pending ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = ext.outgoingBubble.copy(alpha = 0.78f),
                                            modifier = Modifier
                                                .widthIn(max = 280.dp)
                                                .clickable { viewModel.retryOutbox() }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = pending.text.ifBlank { pending.mediaName ?: "Attachment" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                ReadTickIcon(
                                                    isDelivered = false,
                                                    isRead = false,
                                                    isPending = pending.pendingSend,
                                                    isFailed = pending.sendFailed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hasUnreadDividerBelow) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(14.dp)
                                .clickable {
                                    scope.launch {
                                        if (visibleMessages.isNotEmpty()) {
                                            listState.animateScrollToItem(visibleMessages.lastIndex)
                                        }
                                        hasUnreadDividerBelow = false
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.label_new_messages),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (mediaUploadProgress != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            val pct = ((mediaUploadProgress ?: 0f) * 100).toInt().coerceIn(1, 100)
                            Text(
                                text = "Sending attachment… $pct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { mediaUploadProgress ?: 0f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Reply or Edit bar
                val bannerTitle = when {
                    editingMessage != null -> "Editing message"
                    replyingTo != null -> {
                        val name = if (replyingTo?.senderId == uid) "You"
                        else (directoryByUid[replyingTo?.senderId]?.name ?: "Friend")
                        "Replying to $name"
                    }
                    else -> null
                }
                if (bannerTitle != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bannerTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = (editingMessage ?: replyingTo)?.text?.ifBlank { "Media attachment" } ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    viewModel.setReplyingTo(null)
                                    viewModel.setEditingMessage(null)
                                }
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel")
                            }
                        }
                    }
                }

                // Bottom Composer
                if (isPeerBlocked) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "You blocked this contact. Unblock to send messages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else if (!canSendInGroup) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Only group admins can send messages in this group.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                IconButton(
                                    onClick = { showAttachSheet = true },
                                    modifier = Modifier.testTag("chat_attach_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AttachFile,
                                        contentDescription = "Attach media or file",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (isRecordingAudio) {
                                            try {
                                                mediaRecorder?.stop()
                                                mediaRecorder?.release()
                                            } catch (_: Exception) {}
                                            mediaRecorder = null
                                            isRecordingAudio = false
                                            val file = recordingFile
                                            if (file != null && file.exists() && file.length() > 500) {
                                                val dur = System.currentTimeMillis() - recordingStartMillis
                                                viewModel.sendAudioNote(chat.participants, file, dur)
                                            } else {
                                                scope.launch { snackbarHostState.showSnackbar("Voice note too short") }
                                            }
                                        } else {
                                            if (androidx.core.content.ContextCompat.checkSelfPermission(
                                                    context,
                                                    android.Manifest.permission.RECORD_AUDIO
                                                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                            ) {
                                                audioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                                return@IconButton
                                            }
                                            try {
                                                val file = java.io.File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
                                                recordingFile = file
                                                val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                    android.media.MediaRecorder(context)
                                                } else {
                                                    @Suppress("DEPRECATION")
                                                    android.media.MediaRecorder()
                                                }.apply {
                                                    setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
                                                    setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
                                                    setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
                                                    setOutputFile(file.absolutePath)
                                                    prepare()
                                                    start()
                                                }
                                                mediaRecorder = recorder
                                                recordingStartMillis = System.currentTimeMillis()
                                                isRecordingAudio = true
                                            } catch (e: Exception) {
                                                scope.launch { snackbarHostState.showSnackbar("Could not start recording: ${e.message}") }
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("chat_mic_button")
                                ) {
                                    Icon(
                                        imageVector = if (isRecordingAudio) Icons.Filled.Stop else Icons.Filled.Mic,
                                        contentDescription = if (isRecordingAudio) "Stop and send voice note" else "Record voice note",
                                        tint = if (isRecordingAudio) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isRecordingAudio) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.error)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Recording voice… tap red button to send",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else {
                                    TextField(
                                        value = composerText,
                                        onValueChange = { raw ->
                                            val clamped = raw.take(4000)
                                            composerText = clamped
                                            viewModel.onComposerChanged(clamped, currentUser.name, chat.participants)
                                        },
                                        placeholder = { Text(stringResource(R.string.composer_hint)) },
                                        maxLines = 5,
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            disabledContainerColor = Color.Transparent,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            disabledIndicatorColor = Color.Transparent
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("chat_composer_input")
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val canSendText = composerText.isNotBlank()
                        Surface(
                            shape = CircleShape,
                            color = if (canSendText) ext.accent else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_send_button")
                                .clickable(enabled = canSendText) {
                                    if (!chat.isAcceptedFor(uid)) {
                                        onAcceptRequest()
                                    }
                                    val replySender = replyingTo?.let { r ->
                                        if (r.senderId == uid) currentUser.name
                                        else directoryByUid[r.senderId]?.name
                                    }
                                    val outgoing = composerText
                                    composerText = ""
                                    viewModel.sendText(
                                        memberUids = chat.participants,
                                        text = outgoing,
                                        senderName = currentUser.name,
                                        replyToSenderName = replySender
                                    )
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.action_send),
                                    tint = if (canSendText) ext.onAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Attachment picker bottom sheet
    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = "Share attachment",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.attach_image)) },
                    supportingContent = { Text("Compressed up to 1600px") },
                    leadingContent = { Icon(Icons.Filled.PhotoLibrary, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable {
                        showAttachSheet = false
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.attach_video)) },
                    supportingContent = { Text("MP4 / clips up to 24 MB") },
                    leadingContent = { Icon(Icons.Filled.Videocam, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable {
                        showAttachSheet = false
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.attach_document)) },
                    supportingContent = { Text("PDF, docs & files up to 24 MB") },
                    leadingContent = { Icon(Icons.Filled.Description, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable {
                        showAttachSheet = false
                        docPicker.launch(arrayOf("*/*"))
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Long-press Message Context Sheet + Quick Reactions
    selectedMessage?.let { msg ->
        val isMine = msg.senderId == uid
        val createdMillis = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val ageMin = (System.currentTimeMillis() - createdMillis) / 60_000L
        val canEdit = isMine && !msg.deletedForAll && msg.messageTypeEnum() == MessageType.TEXT && ageMin < 15
        val canDeleteAll = isMine && !msg.deletedForAll && ageMin < 60
        val isStarred = uid in msg.starredBy
        val isPinned = chat.pinnedMessageId == msg.id

        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (!msg.deletedForAll) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                            Surface(
                                shape = CircleShape,
                                color = if (msg.reactions[uid] == emoji) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clickable {
                                        viewModel.react(msg, emoji)
                                        selectedMessage = null
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(emoji, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.action_reply)) },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, null) },
                        modifier = Modifier.clickable {
                            viewModel.setReplyingTo(msg)
                            selectedMessage = null
                        }
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.action_forward)) },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.Forward, null) },
                        modifier = Modifier.clickable {
                            forwardMessage = msg
                            selectedMessage = null
                        }
                    )
                    if (msg.text.isNotBlank()) {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.action_copy)) },
                            leadingContent = { Icon(Icons.Filled.ContentCopy, null) },
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(msg.text))
                                selectedMessage = null
                                scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                            }
                        )
                    }
                    ListItem(
                        headlineContent = {
                            Text(if (isStarred) stringResource(R.string.action_unstar) else stringResource(R.string.action_star))
                        },
                        leadingContent = { Icon(if (isStarred) Icons.Filled.Star else Icons.Filled.StarBorder, null) },
                        modifier = Modifier.clickable {
                            viewModel.toggleStar(msg)
                            selectedMessage = null
                        }
                    )
                    ListItem(
                        headlineContent = {
                            Text(if (isPinned) stringResource(R.string.action_unpin) else stringResource(R.string.action_pin))
                        },
                        leadingContent = { Icon(Icons.Filled.PushPin, null) },
                        modifier = Modifier.clickable {
                            viewModel.togglePin(msg.id, isPinned)
                            selectedMessage = null
                        }
                    )
                    if (canEdit) {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.action_edit)) },
                            leadingContent = { Icon(Icons.Filled.Edit, null) },
                            modifier = Modifier.clickable {
                                viewModel.setEditingMessage(msg)
                                selectedMessage = null
                            }
                        )
                    }
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.action_info)) },
                        leadingContent = { Icon(Icons.Filled.Info, null) },
                        modifier = Modifier.clickable {
                            infoMessage = msg
                            selectedMessage = null
                        }
                    )
                }
                ListItem(
                    headlineContent = { Text(stringResource(R.string.action_delete_for_me)) },
                    leadingContent = { Icon(Icons.Filled.Delete, null) },
                    modifier = Modifier.clickable {
                        viewModel.deleteForMe(msg.id)
                        selectedMessage = null
                    }
                )
                if (canDeleteAll) {
                    ListItem(
                        headlineContent = {
                            Text(stringResource(R.string.action_delete_for_everyone), color = MaterialTheme.colorScheme.error)
                        },
                        leadingContent = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        modifier = Modifier.clickable {
                            viewModel.deleteForEveryone(msg.id)
                            selectedMessage = null
                        }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Message Info Sheet
    infoMessage?.let { msg ->
        ModalBottomSheet(onDismissRequest = { infoMessage = null }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Message info", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Read by (${msg.readBy.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                msg.readBy.filter { it != msg.senderId }.forEach { rUid ->
                    Text(directoryByUid[rUid]?.name ?: rUid, modifier = Modifier.padding(vertical = 4.dp))
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Delivered to (${msg.deliveredTo.size})", style = MaterialTheme.typography.labelLarge)
                msg.deliveredTo.filter { it != msg.senderId }.forEach { dUid ->
                    Text(directoryByUid[dUid]?.name ?: dUid, modifier = Modifier.padding(vertical = 4.dp))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Forward Message Picker Dialog
    forwardMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardMessage = null },
            title = { Text("Forward message to") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(allChats.filter { it.id != chat.id }, key = { it.id }) { target ->
                        val title = if (target.isGroupChat()) (target.name ?: "Group")
                        else {
                            val p = target.participants.firstOrNull { it != uid }
                            directoryByUid[p]?.name ?: "Friend"
                        }
                        ListItem(
                            headlineContent = { Text(title) },
                            modifier = Modifier.clickable {
                                viewModel.forwardMessage(target, msg)
                                forwardMessage = null
                                scope.launch { snackbarHostState.showSnackbar("Forwarded to $title") }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardMessage = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Report User Dialog
    if (showReportDialog && peerUid != null) {
        var selectedReason by remember { mutableStateOf("Spam") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report ${peer?.name ?: "user"}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Spam", "Harassment", "Impersonation", "Other").forEach { reason ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedReason = reason }
                        ) {
                            RadioButton(selected = selectedReason == reason, onClick = { selectedReason = reason })
                            Text(reason)
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it.take(300) },
                        label = { Text("Additional details (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val snippets = allMessages.takeLast(5).map { it.text }.filter { it.isNotBlank() }
                        onReportUser(peerUid, chat.id, selectedReason, snippets) { res ->
                            showReportDialog = false
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (res.isSuccess) "Report submitted. Thank you." else "Failed to submit report."
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Submit report")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // AI Chat Summary Modal Sheet
    if (showAiSummarySheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showAiSummarySheet = false
                onDismissAiSummary()
            }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ai_summary_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                when (val st = aiSummaryState) {
                    is AiStreamUiState.Idle,
                    is AiStreamUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 16.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("Summarizing recent messages…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is AiStreamUiState.Streaming -> {
                        Text(text = st.text, style = MaterialTheme.typography.bodyMedium)
                    }
                    is AiStreamUiState.Success -> {
                        Text(text = st.text, style = MaterialTheme.typography.bodyMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(st.text))
                                    scope.launch { snackbarHostState.showSnackbar("Copied summary") }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_copy))
                            }
                            Button(
                                onClick = {
                                    showAiSummarySheet = false
                                    onDismissAiSummary()
                                    onContinueSummaryInAiChat(chatTitle, st.text)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.ai_continue_in_chat))
                            }
                        }
                    }
                    is AiStreamUiState.Error -> {
                        Text(
                            text = st.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = {
                                val lines = allMessages
                                    .filter { !it.deletedForAll && it.text.isNotBlank() }
                                    .takeLast(40)
                                    .map { m ->
                                        val sender = if (m.senderId == uid) currentUser.name
                                        else (directoryByUid[m.senderId]?.name ?: "Friend")
                                        "$sender: ${m.text}"
                                    }
                                onRequestAiSummary(chatTitle, lines)
                            }
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun ChatWallpaperLayer(preferences: UserPreferences) {
    val ext = LocalSaFFAtColors.current
    when (preferences.wallpaperMode) {
        WallpaperMode.PATTERN -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.chatBg)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_chat_wallpaper),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (ext.isDark) 0.14f else 0.28f)
                )
            }
        }
        WallpaperMode.SOLID_TEAL -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
        )
        WallpaperMode.SOLID_SLATE -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        WallpaperMode.CUSTOM_URI -> {
            if (!preferences.customWallpaperUri.isNullOrBlank()) {
                AsyncImage(
                    model = preferences.customWallpaperUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.65f)
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(ext.chatBg))
            }
        }
        WallpaperMode.SOLID_SAND -> Box(modifier = Modifier.fillMaxSize().background(ext.chatBg))
    }
}

@Composable
private fun VoiceNoteBubble(
    message: ChatMessage
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LocalSaFFAtColors.current
    var isPlaying by remember(message.id) { mutableStateOf(false) }
    var player by remember(message.id) { mutableStateOf<android.media.MediaPlayer?>(null) }

    DisposableEffect(message.id) {
        onDispose {
            try {
                player?.stop()
                player?.release()
            } catch (_: Exception) {}
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                val mediaTransfer = (context.applicationContext as? SaFFAtChAtApplication)?.container?.mediaTransferRepository
                if (isPlaying) {
                    player?.pause()
                    isPlaying = false
                } else {
                    if (player != null) {
                        player?.start()
                        isPlaying = true
                    } else if (!message.mediaUrl.isNullOrBlank()) {
                        scope.launch {
                            val resolved = mediaTransfer?.resolveToLocalFile(message.mediaUrl, message.mediaName)?.getOrNull()
                            if (resolved != null && resolved.exists()) {
                                try {
                                    val mp = android.media.MediaPlayer().apply {
                                        setDataSource(resolved.absolutePath)
                                        prepare()
                                        start()
                                        setOnCompletionListener { isPlaying = false }
                                    }
                                    player = mp
                                    isPlaying = true
                                } catch (e: Exception) {
                                    Log.w("AudioPlayer", "Playback error: ${e.message}")
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause voice note" else "Play voice note",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPlaying) "Playing voice note…" else (message.text.ifBlank { "Voice note" }),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Tap to ${if (isPlaying) "pause" else "play"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.secondaryText
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    uid: String,
    message: ChatMessage,
    isMine: Boolean,
    isGroupChat: Boolean,
    senderName: String,
    participantCount: Int,
    useBanglaDigits: Boolean,
    onLongPress: () -> Unit,
    onMediaClick: (String) -> Unit,
    onDocClick: (String) -> Unit,
    onQuickReact: (String) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val msgType = message.messageTypeEnum()

    if (msgType == MessageType.SYSTEM) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
        return
    }

    val bubbleShape = RoundedCornerShape(
        topStart = if (isMine) 16.dp else 4.dp,
        topEnd = if (isMine) 4.dp else 16.dp,
        bottomStart = 16.dp,
        bottomEnd = 16.dp
    )
    val bubbleColor = if (isMine) ext.outgoingBubble else ext.incomingBubble
    val timeLabel = message.createdAt?.toDate()?.time?.let { FormatUtils.formatTime12h(it, useBanglaDigits) } ?: ""

    Column(
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = bubbleShape,
            color = bubbleColor,
            tonalElevation = 1.dp,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .combinedClickable(
                    onClick = {
                        if (!message.deletedForAll && message.mediaUrl != null) {
                            if (msgType == MessageType.DOCUMENT) onDocClick(message.mediaUrl)
                            else onMediaClick(message.mediaUrl)
                        }
                    },
                    onLongClick = onLongPress
                )
                .testTag("message_bubble_${message.id}")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isMine && isGroupChat && !message.deletedForAll) {
                    Text(
                        text = senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                if (message.forwarded && !message.deletedForAll) {
                    Text(
                        text = stringResource(R.string.label_forwarded),
                        style = MaterialTheme.typography.labelSmall,
                        fontStyle = FontStyle.Italic,
                        color = ext.secondaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                if (!message.replyToId.isNullOrBlank() && !message.deletedForAll) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(
                                text = message.replyToSender ?: "Reply",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = message.replyToText ?: "Media",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (message.deletedForAll) {
                    Text(
                        text = stringResource(R.string.label_deleted_message),
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = ext.secondaryText
                    )
                } else {
                    when (msgType) {
                        MessageType.CALL -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        MessageType.IMAGE -> {
                            if (!message.mediaUrl.isNullOrBlank()) {
                                SubcomposeAsyncImage(
                                    model = message.mediaUrl,
                                    contentDescription = message.mediaName ?: "Photo",
                                    contentScale = ContentScale.Crop,
                                    loading = {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                                        }
                                    },
                                    error = {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                                .padding(12.dp)
                                        ) {
                                            Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = message.mediaName ?: "Photo unavailable",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                if (message.text.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (message.text.isNotBlank()) {
                                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        MessageType.VIDEO -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = message.mediaName ?: "Video",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        message.mediaSize?.let {
                                            Text(
                                                text = "${FormatUtils.formatBytes(it, useBanglaDigits)} · Tap to play",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.secondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        MessageType.AUDIO -> {
                            VoiceNoteBubble(message)
                        }
                        MessageType.DOCUMENT -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Icon(Icons.Filled.Description, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = message.mediaName ?: "Document",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        message.mediaSize?.let {
                                            Text(
                                                text = "${FormatUtils.formatBytes(it, useBanglaDigits)} · Tap to open",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.secondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    if (uid in message.starredBy) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Starred",
                            tint = ext.secondaryText,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (message.edited && !message.deletedForAll) {
                        Text(
                            text = "${stringResource(R.string.label_edited)} · ",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.secondaryText
                        )
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.secondaryText
                    )
                    if (isMine && !message.deletedForAll) {
                        Spacer(modifier = Modifier.width(4.dp))
                        val delivered = message.deliveredTo.any { it != uid }
                        val read = if (participantCount <= 2) {
                            message.readBy.any { it != uid }
                        } else {
                            message.readBy.size >= participantCount
                        }
                        ReadTickIcon(isDelivered = delivered, isRead = read)
                    }
                }
            }
        }

        if (message.reactions.isNotEmpty() && !message.deletedForAll) {
            val grouped = message.reactions.values.groupingBy { it }.eachCount()
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                grouped.forEach { (emoji, count) ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 1.dp,
                        modifier = Modifier.clickable { onQuickReact(emoji) }
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableMediaViewer(
    mediaUrl: String,
    mediaName: String? = null,
    onShare: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SubcomposeAsyncImage(
            model = mediaUrl,
            contentDescription = mediaName ?: "Zoomable image",
            contentScale = ContentScale.Fit,
            loading = {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator(color = Color.White)
                }
            },
            error = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize().padding(24.dp)
                ) {
                    Icon(Icons.Filled.BrokenImage, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Unable to load image", color = Color.White)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
                .pointerInputZoom(
                    onTransform = { zoom, pan ->
                        scale = (scale * zoom).coerceIn(1f, 4f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                )
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(8.dp)
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close viewer", tint = Color.White)
            }
            if (onShare != null) {
                IconButton(onClick = onShare) {
                    Icon(Icons.Filled.Share, contentDescription = "Share or save image", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun InAppVideoPlayerDialog(
    mediaUrl: String,
    mediaName: String,
    resolveMediaFile: (String, String?, (Result<java.io.File>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var localFile by remember(mediaUrl) { mutableStateOf<java.io.File?>(null) }
    var loadError by remember(mediaUrl) { mutableStateOf<String?>(null) }

    LaunchedEffect(mediaUrl) {
        resolveMediaFile(mediaUrl, mediaName) { res ->
            res.onSuccess { localFile = it }
                .onFailure { loadError = it.message ?: "Unable to load video" }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = mediaName, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
            ) {
                when {
                    localFile != null -> {
                        val f = localFile!!
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    setVideoURI(Uri.fromFile(f))
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = false
                                        start()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        loadError = "Video format unsupported by built-in player"
                                        true
                                    }
                                }
                            }
                        )
                    }
                    loadError != null -> {
                        Text(loadError!!, color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
                    }
                    else -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Color.White)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Loading video…", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (localFile != null) {
                TextButton(
                    onClick = {
                        MediaUtils.openFileWithFileProvider(
                            context,
                            localFile!!,
                            MediaUtils.guessMimeTypeFromName(mediaName)
                        )
                    }
                ) {
                    Icon(Icons.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open external")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

private fun Modifier.pointerInputZoom(onTransform: (Float, Offset) -> Unit): Modifier =
    this.pointerInput(Unit) {
        detectTransformGestures { _, pan, zoom, _ ->
            onTransform(zoom, pan)
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaGalleryScreen(
    chatTitle: String,
    messagesState: UiState<List<ChatMessage>>,
    onBack: () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val mediaTransfer = remember(context) {
        (context.applicationContext as? SaFFAtChAtApplication)?.container?.mediaTransferRepository
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var previewImageMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var previewVideoMsg by remember { mutableStateOf<ChatMessage?>(null) }

    if (previewImageMsg != null) {
        val currentImg = previewImageMsg!!
        BackHandler { previewImageMsg = null }
        ZoomableMediaViewer(
            mediaUrl = currentImg.mediaUrl ?: "",
            mediaName = currentImg.mediaName,
            onShare = {
                scope.launch {
                    val file = mediaTransfer?.resolveToLocalFile(currentImg.mediaUrl ?: "", currentImg.mediaName)?.getOrNull()
                    if (file != null) {
                        MediaUtils.shareFileWithFileProvider(context, file, MediaUtils.guessMimeTypeFromName(currentImg.mediaName ?: file.name))
                    } else {
                        snackbarHostState.showSnackbar("Unable to share image")
                    }
                }
            },
            onDismiss = { previewImageMsg = null }
        )
        return
    }

    if (previewVideoMsg != null) {
        val vid = previewVideoMsg!!
        BackHandler { previewVideoMsg = null }
        InAppVideoPlayerDialog(
            mediaUrl = vid.mediaUrl ?: "",
            mediaName = vid.mediaName ?: "Video",
            resolveMediaFile = { url, name, cb ->
                scope.launch {
                    val res = mediaTransfer?.resolveToLocalFile(url, name)
                        ?: Result.failure(IllegalStateException("Media resolver unavailable"))
                    cb(res)
                }
            },
            onDismiss = { previewVideoMsg = null }
        )
    }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()
    val mediaItems = messages.filter {
        !it.deletedForAll && (it.messageTypeEnum() == MessageType.IMAGE || it.messageTypeEnum() == MessageType.VIDEO) && !it.mediaUrl.isNullOrBlank()
    }
    val docItems = messages.filter { !it.deletedForAll && it.messageTypeEnum() == MessageType.DOCUMENT }
    val linkItems = messages.filter {
        !it.deletedForAll && (it.text.contains("http://") || it.text.contains("https://"))
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("gallery_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text("$chatTitle · ${stringResource(R.string.media_gallery_title)}", color = ext.onTopBar) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringResource(R.string.tab_media)) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(stringResource(R.string.tab_links)) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(stringResource(R.string.tab_docs)) })
            }

            when (selectedTab) {
                0 -> {
                    if (mediaItems.isEmpty()) {
                        EmptyStateCard(title = "No media shared yet", body = "Photos and videos shared here will appear in a grid.", showIllustration = false)
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(110.dp),
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(mediaItems, key = { it.id }) { msg ->
                                if (msg.messageTypeEnum() == MessageType.VIDEO) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .height(110.dp)
                                            .clickable { previewVideoMsg = msg }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = msg.mediaName ?: "Video",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    SubcomposeAsyncImage(
                                        model = msg.mediaUrl,
                                        contentDescription = msg.mediaName ?: "Shared photo",
                                        contentScale = ContentScale.Crop,
                                        loading = {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                            }
                                        },
                                        error = {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
                                                Icon(Icons.Filled.BrokenImage, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                        modifier = Modifier
                                            .height(110.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { previewImageMsg = msg }
                                    )
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (linkItems.isEmpty()) {
                        EmptyStateCard(title = "No links shared yet", body = "Shared URLs will be collected here.", showIllustration = false)
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(linkItems, key = { it.id }) { msg ->
                                ListItem(
                                    headlineContent = { Text(msg.text, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                    leadingContent = { Icon(Icons.Filled.Link, null, tint = MaterialTheme.colorScheme.primary) },
                                    modifier = Modifier.clickable {
                                        val match = Regex("https?://\\S+").find(msg.text)?.value
                                        if (match != null) {
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(match)))
                                            } catch (_: Exception) {
                                            }
                                        }
                                    }
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                }
                else -> {
                    if (docItems.isEmpty()) {
                        EmptyStateCard(title = "No documents shared yet", body = "Shared PDFs and documents appear here.", showIllustration = false)
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(docItems, key = { it.id }) { msg ->
                                ListItem(
                                    headlineContent = { Text(msg.mediaName ?: "Document") },
                                    supportingContent = { Text(FormatUtils.formatBytes(msg.mediaSize ?: 0L)) },
                                    leadingContent = { Icon(Icons.Filled.Description, null, tint = MaterialTheme.colorScheme.primary) },
                                    modifier = Modifier.clickable {
                                        val url = msg.mediaUrl ?: return@clickable
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Preparing ${msg.mediaName ?: "file"}…")
                                            val file = mediaTransfer?.resolveToLocalFile(url, msg.mediaName)?.getOrNull()
                                            if (file != null) {
                                                val mime = MediaUtils.guessMimeTypeFromName(msg.mediaName ?: file.name)
                                                if (!MediaUtils.openFileWithFileProvider(context, file, mime)) {
                                                    snackbarHostState.showSnackbar("No app found to open this file")
                                                }
                                            } else {
                                                snackbarHostState.showSnackbar("Unable to open file")
                                            }
                                        }
                                    }
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}
