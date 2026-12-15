package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.CachedMessageEntity
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.GroupRoleMode
import com.example.data.model.MessageType
import com.example.data.model.TypingStatus
import com.example.data.model.UiState
import com.example.util.MediaUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ChatDetailViewModel(
    val uid: String,
    val chatId: String,
    private val container: AppContainer
) : ViewModel() {

    private val pageLimit = MutableStateFlow(30L)
    private var typingTimeoutJob: Job? = null

    val chatThreadState: StateFlow<UiState<ChatThread?>> = container.chatRepository
        .observeChat(chatId)
        .map<ChatThread?, UiState<ChatThread?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load chat"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = pageLimit
        .flatMapLatest { limit -> container.chatRepository.observeMessages(chatId, limit) }
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load messages"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cachedOutbox: StateFlow<List<CachedMessageEntity>> = container.chatRepository
        .observeCachedMessages(chatId)
        .map { list -> list.filter { it.pendingSend || it.sendFailed } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val typingUsers: StateFlow<List<TypingStatus>> = combine(
        container.realtimePresenceRepository.observeTyping(chatId, uid).catch { emit(emptyList()) },
        container.chatRepository.observeTyping(chatId).catch { emit(emptyList()) }
    ) { rtdbTyping, fsTyping ->
        (rtdbTyping + fsTyping)
            .filter { it.uid != uid && it.typing }
            .distinctBy { it.uid }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<ChatMessage?>(null)
    val editingMessage: StateFlow<ChatMessage?> = _editingMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _mediaUploadProgress = MutableStateFlow<Float?>(null)
    val mediaUploadProgress: StateFlow<Float?> = _mediaUploadProgress.asStateFlow()

    fun loadMoreMessages() {
        pageLimit.value += 30L
    }

    fun setReplyingTo(message: ChatMessage?) {
        _editingMessage.value = null
        _replyingTo.value = message
    }

    fun setEditingMessage(message: ChatMessage?) {
        _replyingTo.value = null
        _editingMessage.value = message
    }

    fun clearActionError() {
        _actionError.value = null
    }

    fun onComposerChanged(text: String, senderName: String, memberUids: List<String>) {
        val isTyping = text.isNotBlank()
        viewModelScope.launch {
            container.chatRepository.saveDraft(chatId, text)
            container.realtimePresenceRepository.setTyping(chatId, uid, senderName, isTyping)
            container.chatRepository.setTyping(chatId, senderName, memberUids, isTyping)
        }
        typingTimeoutJob?.cancel()
        if (isTyping) {
            typingTimeoutJob = viewModelScope.launch {
                delay(5000L)
                container.realtimePresenceRepository.setTyping(chatId, uid, senderName, false)
                container.chatRepository.setTyping(chatId, senderName, memberUids, false)
            }
        }
    }

    fun sendText(
        memberUids: List<String>,
        text: String,
        senderName: String,
        replyToSenderName: String?
    ) {
        val editing = _editingMessage.value
        val replying = _replyingTo.value
        viewModelScope.launch {
            container.realtimePresenceRepository.setTyping(chatId, uid, senderName, false)
            container.chatRepository.setTyping(chatId, senderName, memberUids, false)
            if (editing != null) {
                val res = container.chatRepository.editMessage(chatId, editing.id, text)
                if (res.isFailure) _actionError.value = "Cannot edit after 15 minutes"
                _editingMessage.value = null
            } else {
                val res = container.chatRepository.sendMessage(
                    chatId = chatId,
                    memberUids = memberUids,
                    text = text,
                    type = MessageType.TEXT,
                    replyTo = replying,
                    replyToSenderName = replyToSenderName
                )
                if (res.isFailure) {
                    _actionError.value = "Queued offline — will send when connected"
                }
                _replyingTo.value = null
            }
        }
    }

    fun sendPickedImage(memberUids: List<String>, uri: Uri, caption: String = "") {
        viewModelScope.launch {
            _mediaUploadProgress.value = 0.08f
            try {
                val picked = withContext(Dispatchers.IO) {
                    MediaUtils.inspectAndCompressImage(container.appContext, uri)
                }
                if (picked == null || picked.localFilePath.isNullOrBlank()) {
                    _actionError.value = "Unable to read selected image"
                    return@launch
                }
                val file = File(picked.localFilePath)
                val uploadRes = container.mediaTransferRepository.uploadChatMedia(
                    chatId = chatId,
                    localFile = file,
                    displayName = picked.displayName,
                    mimeType = picked.mimeType,
                    onProgress = { p -> _mediaUploadProgress.value = p.coerceIn(0.1f, 0.98f) }
                )
                val finalUrl = uploadRes.getOrElse { err ->
                    _actionError.value = err.message ?: "Image upload failed — sending local preview"
                    picked.uriString
                }
                container.preferencesRepository.addMediaUsageBytes(picked.sizeBytes)
                val res = container.chatRepository.sendMessage(
                    chatId = chatId,
                    memberUids = memberUids,
                    text = caption,
                    type = MessageType.IMAGE,
                    mediaUrl = finalUrl,
                    mediaName = picked.displayName,
                    mediaSize = picked.sizeBytes
                )
                if (res.isFailure) {
                    _actionError.value = "Image queued — tap retry if needed"
                }
            } finally {
                _mediaUploadProgress.value = null
            }
        }
    }

    fun sendPickedVideo(memberUids: List<String>, uri: Uri, caption: String = "") {
        viewModelScope.launch {
            _mediaUploadProgress.value = 0.05f
            try {
                val inspected = withContext(Dispatchers.IO) {
                    MediaUtils.inspectPickedFile(container.appContext, uri)
                }
                if (inspected.sizeBytes > MediaUtils.MAX_CLOUD_MEDIA_BYTES) {
                    _actionError.value = "Video exceeds 24 MB cross-device limit"
                    return@launch
                }
                val copied = withContext(Dispatchers.IO) {
                    MediaUtils.copyUriToDurableFile(container.appContext, uri, prefix = "vid", maxBytes = MediaUtils.MAX_CLOUD_MEDIA_BYTES)
                }
                if (copied == null || copied.localFilePath.isNullOrBlank()) {
                    _actionError.value = "Unable to prepare selected video (max 24 MB)"
                    return@launch
                }
                val file = File(copied.localFilePath)
                val uploadRes = container.mediaTransferRepository.uploadChatMedia(
                    chatId = chatId,
                    localFile = file,
                    displayName = copied.displayName,
                    mimeType = copied.mimeType,
                    onProgress = { p -> _mediaUploadProgress.value = p.coerceIn(0.1f, 0.98f) }
                )
                val finalUrl = uploadRes.getOrElse { err ->
                    _actionError.value = err.message ?: "Video upload failed"
                    return@launch
                }
                container.preferencesRepository.addMediaUsageBytes(copied.sizeBytes)
                val res = container.chatRepository.sendMessage(
                    chatId = chatId,
                    memberUids = memberUids,
                    text = caption,
                    type = MessageType.VIDEO,
                    mediaUrl = finalUrl,
                    mediaName = copied.displayName,
                    mediaSize = copied.sizeBytes
                )
                if (res.isFailure) {
                    _actionError.value = "Video queued — tap retry if needed"
                }
            } finally {
                _mediaUploadProgress.value = null
            }
        }
    }

    fun sendAudioNote(memberUids: List<String>, audioFile: File, durationMs: Long) {
        viewModelScope.launch {
            _mediaUploadProgress.value = 0.15f
            try {
                val uploadRes = container.mediaTransferRepository.uploadChatMedia(
                    chatId = chatId,
                    localFile = audioFile,
                    displayName = "VoiceNote_${System.currentTimeMillis()}.m4a",
                    mimeType = "audio/mp4",
                    onProgress = { p -> _mediaUploadProgress.value = p.coerceIn(0.2f, 0.98f) }
                )
                val finalUri = uploadRes.getOrElse { err ->
                    _actionError.value = "Voice note upload failed: ${err.message}"
                    _mediaUploadProgress.value = null
                    return@launch
                }
                container.chatRepository.sendMessage(
                    chatId = chatId,
                    memberUids = memberUids,
                    text = "🎤 Voice note (${durationMs / 1000}s)",
                    type = MessageType.AUDIO,
                    mediaUrl = finalUri,
                    mediaName = "VoiceNote.m4a",
                    mediaSize = audioFile.length()
                )
            } catch (e: Exception) {
                _actionError.value = "Could not send voice note: ${e.message}"
            } finally {
                _mediaUploadProgress.value = null
            }
        }
    }

    fun sendPickedDocument(memberUids: List<String>, uri: Uri, caption: String = "") {
        viewModelScope.launch {
            _mediaUploadProgress.value = 0.05f
            try {
                val inspected = withContext(Dispatchers.IO) {
                    MediaUtils.inspectPickedFile(container.appContext, uri)
                }
                if (inspected.sizeBytes > MediaUtils.MAX_CLOUD_MEDIA_BYTES) {
                    _actionError.value = "Document exceeds 24 MB cross-device limit"
                    return@launch
                }
                val copied = withContext(Dispatchers.IO) {
                    MediaUtils.copyUriToDurableFile(container.appContext, uri, prefix = "doc", maxBytes = MediaUtils.MAX_CLOUD_MEDIA_BYTES)
                }
                if (copied == null || copied.localFilePath.isNullOrBlank()) {
                    _actionError.value = "Unable to read selected document (max 24 MB)"
                    return@launch
                }
                val file = File(copied.localFilePath)
                val uploadRes = container.mediaTransferRepository.uploadChatMedia(
                    chatId = chatId,
                    localFile = file,
                    displayName = copied.displayName,
                    mimeType = copied.mimeType,
                    onProgress = { p -> _mediaUploadProgress.value = p.coerceIn(0.1f, 0.98f) }
                )
                val finalUrl = uploadRes.getOrElse { err ->
                    _actionError.value = err.message ?: "Document upload failed"
                    return@launch
                }
                container.preferencesRepository.addMediaUsageBytes(copied.sizeBytes)
                val res = container.chatRepository.sendMessage(
                    chatId = chatId,
                    memberUids = memberUids,
                    text = caption,
                    type = MessageType.DOCUMENT,
                    mediaUrl = finalUrl,
                    mediaName = copied.displayName,
                    mediaSize = copied.sizeBytes
                )
                if (res.isFailure) {
                    _actionError.value = "Document queued — tap retry if needed"
                }
            } finally {
                _mediaUploadProgress.value = null
            }
        }
    }

    fun sendMedia(
        memberUids: List<String>,
        type: MessageType,
        mediaUri: String,
        mediaName: String,
        mediaSize: Long,
        caption: String
    ) {
        viewModelScope.launch {
            container.preferencesRepository.addMediaUsageBytes(mediaSize)
            val res = container.chatRepository.sendMessage(
                chatId = chatId,
                memberUids = memberUids,
                text = caption,
                type = type,
                mediaUrl = mediaUri,
                mediaName = mediaName,
                mediaSize = mediaSize
            )
            if (res.isFailure) {
                _actionError.value = "Media queued — tap retry if needed"
            }
        }
    }

    fun resolveMediaFile(mediaUrl: String, fallbackName: String?, onResult: (Result<File>) -> Unit) {
        viewModelScope.launch {
            val res = container.mediaTransferRepository.resolveToLocalFile(mediaUrl, fallbackName)
            onResult(res)
        }
    }

    fun forwardMessage(targetChat: ChatThread, msg: ChatMessage) {
        viewModelScope.launch {
            val finalMediaUrl = if (!msg.mediaUrl.isNullOrBlank() && targetChat.id != chatId) {
                val resolved = container.mediaTransferRepository.resolveToLocalFile(msg.mediaUrl, msg.mediaName).getOrNull()
                if (resolved != null && resolved.exists()) {
                    val mime = MediaUtils.guessMimeTypeFromName(msg.mediaName ?: resolved.name)
                    container.mediaTransferRepository.uploadChatMedia(
                        chatId = targetChat.id,
                        localFile = resolved,
                        displayName = msg.mediaName ?: resolved.name,
                        mimeType = mime
                    ).getOrNull() ?: msg.mediaUrl
                } else {
                    msg.mediaUrl
                }
            } else {
                msg.mediaUrl
            }
            container.chatRepository.sendMessage(
                chatId = targetChat.id,
                memberUids = targetChat.participants,
                text = msg.text,
                type = msg.messageTypeEnum(),
                mediaUrl = finalMediaUrl,
                mediaName = msg.mediaName,
                mediaSize = msg.mediaSize,
                forwarded = true
            )
        }
    }

    fun retryOutbox() {
        viewModelScope.launch {
            container.chatRepository.flushOutboxQueue()
        }
    }

    fun markRead(messages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        viewModelScope.launch {
            container.chatRepository.markMessagesDeliveredAndRead(chatId, messages, readReceiptsEnabled)
        }
    }

    fun react(message: ChatMessage, emoji: String) {
        viewModelScope.launch { container.chatRepository.reactToMessage(chatId, message, emoji) }
    }

    fun deleteForMe(messageId: String) {
        viewModelScope.launch { container.chatRepository.deleteMessageForMe(chatId, messageId) }
    }

    fun deleteForEveryone(messageId: String) {
        viewModelScope.launch {
            val res = container.chatRepository.deleteMessageForEveryone(chatId, messageId)
            if (res.isFailure) _actionError.value = "Delete for everyone is only allowed within 60 minutes"
        }
    }

    fun toggleStar(message: ChatMessage) {
        viewModelScope.launch { container.chatRepository.toggleStarMessage(chatId, message) }
    }

    fun togglePin(messageId: String, currentlyPinned: Boolean) {
        viewModelScope.launch {
            container.chatRepository.pinMessage(chatId, if (currentlyPinned) null else messageId)
        }
    }

    fun updateGroupInfo(name: String, description: String?, photoUrl: String?) {
        viewModelScope.launch {
            val syncedPhoto = if (!photoUrl.isNullOrBlank() && (photoUrl.startsWith("file://") || photoUrl.startsWith("content://"))) {
                val local = container.mediaTransferRepository.resolveToLocalFile(photoUrl, "group_avatar.jpg").getOrNull()
                if (local != null) {
                    container.mediaTransferRepository.uploadChatMedia(
                        chatId = chatId,
                        localFile = local,
                        displayName = "group_avatar.jpg",
                        mimeType = "image/jpeg"
                    ).getOrNull() ?: photoUrl
                } else photoUrl
            } else {
                photoUrl
            }
            container.chatRepository.updateGroupInfo(chatId, name, description, syncedPhoto)
        }
    }

    fun updateGroupPermissions(editMode: GroupRoleMode, sendMode: GroupRoleMode, inviteEnabled: Boolean, inviteCode: String?) {
        viewModelScope.launch {
            container.chatRepository.updateGroupPermissions(chatId, editMode, sendMode, inviteEnabled, inviteCode)
        }
    }

    fun promoteOrRemoveMember(chat: ChatThread, targetUid: String, makeAdmin: Boolean?, remove: Boolean) {
        viewModelScope.launch {
            container.chatRepository.promoteOrRemoveGroupMember(chat, targetUid, makeAdmin, remove)
        }
    }

    fun addMembers(chat: ChatThread, uids: List<String>) {
        viewModelScope.launch { container.chatRepository.addGroupMembers(chat, uids) }
    }

    fun exitGroup(chat: ChatThread, onExited: () -> Unit) {
        viewModelScope.launch {
            val res = container.chatRepository.exitGroup(chat)
            if (res.isSuccess) onExited()
        }
    }
}
