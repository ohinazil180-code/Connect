package com.example.ui.viewmodel

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.AppLanguage
import com.example.data.local.CachedCallHistoryEntity
import com.example.data.local.CachedChatEntity
import com.example.data.local.UserPreferences
import com.example.data.local.WallpaperMode
import com.example.data.model.CallHistoryEntry
import com.example.data.model.CallRecord
import com.example.data.model.ChatThread
import com.example.data.model.GroupInvitePreview
import com.example.data.model.PrivacyAudience
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.model.UserDirectoryEntry
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.FontSizePreset
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date

class SessionViewModel(
    val uid: String,
    private val container: AppContainer
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = container.preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val isOffline: StateFlow<Boolean> = observeNetworkOffline(container.appContext)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val currentUserState: StateFlow<UiState<UserAccount?>> =
        container.userRepository.observeCurrentUserAccount()
            .map<UserAccount?, UiState<UserAccount?>> { account ->
                if (account != null) {
                    viewModelScope.launch {
                        container.callRepository.ensureStreamInitialized(uid, account.name, account.photoUrl)
                    }
                }
                UiState.Success(account)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error((fsErr ?: error).message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val firestoreDirectoryFlow: Flow<List<UserDirectoryEntry>> =
        container.userRepository.observeDirectoryUsers()
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }

    private val rtdbPresenceFlow =
        container.realtimePresenceRepository.observeAllPresence()
            .catch { emit(emptyMap()) }

    val directoryUsers: StateFlow<List<UserDirectoryEntry>> =
        combine(firestoreDirectoryFlow, rtdbPresenceFlow) { users, presenceMap ->
            if (presenceMap.isEmpty()) users
            else users.map { user ->
                val live = presenceMap[user.uid]
                if (live != null) {
                    val liveTs = if (live.lastSeenMillis > 0L) Timestamp(Date(live.lastSeenMillis)) else user.lastSeen
                    user.copy(online = live.online, lastSeen = liveTs)
                } else user
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        container.chatRepository.observeChats()
            .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error((fsErr ?: error).message ?: "Failed to load chats"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cachedChats: StateFlow<List<CachedChatEntity>> =
        container.chatRepository.observeCachedChats()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val drafts: StateFlow<Map<String, String>> =
        container.chatRepository.observeAllDrafts()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val callHistoryState: StateFlow<UiState<List<CallHistoryEntry>>> =
        container.callRepository.observeCallHistory()
            .map<List<CallHistoryEntry>, UiState<List<CallHistoryEntry>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error((fsErr ?: error).message ?: "Failed to load calls"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cachedCallHistory: StateFlow<List<CachedCallHistoryEntity>> =
        container.callRepository.observeCachedCallHistory()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeCalls: StateFlow<List<CallRecord>> =
        container.callRepository.observeActiveCallsForUser()
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        container.realtimePresenceRepository.startPresenceTracking(uid)
        viewModelScope.launch {
            try {
                val fcmToken = FirebaseMessaging.getInstance().token.await()
                if (!fcmToken.isNullOrBlank()) {
                    container.realtimePresenceRepository.saveFcmToken(uid, fcmToken)
                }
            } catch (_: Exception) {
            }
        }
        viewModelScope.launch {
            isOffline.collect { offline ->
                if (!offline) {
                    container.chatRepository.flushOutboxQueue()
                }
            }
        }
    }

    override fun onCleared() {
        container.realtimePresenceRepository.stopPresenceTracking()
        super.onCleared()
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun saveProfile(name: String, username: String?, bio: String?, photoUrl: String?, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val syncedPhotoUrl = if (!photoUrl.isNullOrBlank() && (photoUrl.startsWith("file://") || photoUrl.startsWith("content://"))) {
                val localFile = container.mediaTransferRepository.resolveToLocalFile(photoUrl, "avatar.jpg").getOrNull()
                if (localFile != null && localFile.exists()) {
                    container.mediaTransferRepository.uploadUserAvatar(uid, localFile).getOrNull() ?: photoUrl
                } else photoUrl
            } else {
                photoUrl
            }
            val res = container.userRepository.saveProfileSetup(name, username, bio, syncedPhotoUrl)
            onDone(res)
        }
    }

    fun updatePresence(online: Boolean) {
        viewModelScope.launch {
            container.realtimePresenceRepository.setOnlineState(uid, online)
            container.userRepository.updatePresence(online)
        }
    }

    fun startDirectChat(peerUid: String, onReady: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onReady(container.chatRepository.getOrCreateDirectChat(peerUid))
        }
    }

    fun createGroup(
        name: String,
        description: String?,
        photoUrl: String?,
        memberUids: List<String>,
        creatorName: String,
        onReady: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            val isLocalPhoto = !photoUrl.isNullOrBlank() && (photoUrl.startsWith("file://") || photoUrl.startsWith("content://"))
            val res = container.chatRepository.createGroupChat(
                name = name,
                description = description,
                photoUrl = if (isLocalPhoto) null else photoUrl,
                memberUids = memberUids,
                creatorName = creatorName
            )
            if (res.isSuccess && isLocalPhoto) {
                val newChatId = res.getOrNull()
                val localFile = container.mediaTransferRepository.resolveToLocalFile(photoUrl!!, "group_avatar.jpg").getOrNull()
                if (newChatId != null && localFile != null && localFile.exists()) {
                    val uploaded = container.mediaTransferRepository.uploadChatMedia(
                        chatId = newChatId,
                        localFile = localFile,
                        displayName = "group_avatar.jpg",
                        mimeType = "image/jpeg"
                    ).getOrNull()
                    if (!uploaded.isNullOrBlank()) {
                        container.chatRepository.updateGroupInfo(newChatId, name, description, uploaded)
                    }
                }
            }
            onReady(res)
        }
    }

    fun toggleChatPin(chat: ChatThread) {
        viewModelScope.launch {
            val pinnedCount = (chatsState.value as? UiState.Success)?.data?.count { it.isPinnedFor(uid) } ?: 0
            val alreadyPinned = chat.isPinnedFor(uid)
            if (!alreadyPinned && pinnedCount >= 3) {
                _snackbarMessage.value = "Maximum 3 pinned chats allowed"
                return@launch
            }
            val res = container.chatRepository.toggleChatFlag(chat.id, "pinnedBy", !alreadyPinned)
            if (res.isFailure) _snackbarMessage.value = "Unable to update pin"
        }
    }

    fun toggleChatMute(chat: ChatThread) {
        viewModelScope.launch {
            val res = container.chatRepository.toggleChatFlag(chat.id, "mutedBy", !chat.isMutedFor(uid))
            if (res.isFailure) _snackbarMessage.value = "Unable to update mute"
        }
    }

    fun toggleChatArchive(chat: ChatThread, archive: Boolean) {
        viewModelScope.launch {
            val res = container.chatRepository.toggleChatFlag(chat.id, "archivedBy", archive)
            if (res.isFailure) _snackbarMessage.value = "Unable to update archive"
        }
    }

    fun acceptMessageRequest(chat: ChatThread) {
        viewModelScope.launch {
            container.chatRepository.toggleChatFlag(chat.id, "acceptedBy", true)
        }
    }

    fun hideCallHistoryEntry(entryId: String) {
        viewModelScope.launch {
            container.callRepository.hideCallHistoryEntry(entryId)
        }
    }

    fun toggleBlockUser(targetUid: String, block: Boolean) {
        viewModelScope.launch {
            val res = container.userRepository.toggleBlockUser(targetUid, block)
            _snackbarMessage.value = if (res.isSuccess) {
                if (block) "User blocked" else "User unblocked"
            } else "Failed to update block status"
        }
    }

    fun submitReport(reportedUid: String, chatId: String, reason: String, details: String?, snippets: List<String>, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(container.userRepository.submitReport(reportedUid, chatId, reason, details, snippets))
        }
    }

    fun submitFeedback(category: String, message: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(container.userRepository.submitFeedback(category, message))
        }
    }

    fun updatePrivacy(
        lastSeen: PrivacyAudience? = null,
        photo: PrivacyAudience? = null,
        about: PrivacyAudience? = null,
        addToGroups: PrivacyAudience? = null,
        whoCanCall: PrivacyAudience? = null,
        readReceipts: Boolean? = null,
        onlineStatus: Boolean? = null
    ) {
        viewModelScope.launch {
            container.userRepository.updatePrivacy(lastSeen, photo, about, addToGroups, whoCanCall, readReceipts, onlineStatus)
        }
    }

    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { container.preferencesRepository.setThemeMode(mode) } }
    fun setAccentPreset(preset: AccentPreset) { viewModelScope.launch { container.preferencesRepository.setAccentPreset(preset) } }
    fun setLanguage(language: AppLanguage) { viewModelScope.launch { container.preferencesRepository.setLanguage(language) } }
    fun setBanglaDigits(enabled: Boolean) { viewModelScope.launch { container.preferencesRepository.setBanglaDigits(enabled) } }
    fun setFontSizePreset(preset: FontSizePreset) { viewModelScope.launch { container.preferencesRepository.setFontSizePreset(preset) } }
    fun setWallpaper(mode: WallpaperMode, customUri: String? = null) { viewModelScope.launch { container.preferencesRepository.setWallpaper(mode, customUri) } }
    fun setReducedMotion(enabled: Boolean) { viewModelScope.launch { container.preferencesRepository.setReducedMotion(enabled) } }
    fun setHapticFeedback(enabled: Boolean) { viewModelScope.launch { container.preferencesRepository.setHapticFeedback(enabled) } }
    fun setScreenshotBlock(enabled: Boolean) { viewModelScope.launch { container.preferencesRepository.setScreenshotBlock(enabled) } }
    fun setAppLock(enabled: Boolean, pin: String? = null, timeoutMin: Int? = null) {
        viewModelScope.launch { container.preferencesRepository.setAppLock(enabled, pin, timeoutMin) }
    }
    fun updateNotifications(
        messages: Boolean? = null,
        groups: Boolean? = null,
        calls: Boolean? = null,
        lockPreview: Boolean? = null,
        sound: Boolean? = null,
        vibrate: Boolean? = null,
        quietHours: Boolean? = null,
        quietStart: Int? = null,
        quietEnd: Int? = null
    ) {
        viewModelScope.launch {
            container.preferencesRepository.updateNotifications(messages, groups, calls, lockPreview, sound, vibrate, quietHours, quietStart, quietEnd)
        }
    }
    fun setDataSettings(dataSaver: Boolean, wifiOnly: Boolean) {
        viewModelScope.launch { container.preferencesRepository.setDataSettings(dataSaver, wifiOnly) }
    }

    fun loadInvitePreview(code: String, onResult: (Result<GroupInvitePreview?>) -> Unit) {
        viewModelScope.launch { onResult(container.chatRepository.fetchGroupInvitePreview(code)) }
    }

    fun joinGroupViaInvite(chatId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch { onResult(container.chatRepository.joinGroupViaInvite(chatId)) }
    }

    fun signOut(context: Context) {
        val cm = CredentialManager.create(context)
        viewModelScope.launch { container.authRepository.signOut(cm) }
    }

    fun deleteAccount(context: Context, onResult: (Result<Unit>) -> Unit) {
        val cm = CredentialManager.create(context)
        viewModelScope.launch { onResult(container.authRepository.deleteAccount(cm)) }
    }

    private fun observeNetworkOffline(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        fun isConnected(): Boolean {
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        trySend(!isConnected())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(false) }
            override fun onLost(network: Network) { trySend(!isConnected()) }
        }
        val req = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        try {
            cm.registerNetworkCallback(req, callback)
        } catch (_: Exception) {
            trySend(false)
        }
        awaitClose {
            try { cm.unregisterNetworkCallback(callback) } catch (_: Exception) {}
        }
    }
}
