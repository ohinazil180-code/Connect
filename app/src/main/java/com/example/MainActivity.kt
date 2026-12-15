package com.example

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.AppLanguage
import com.example.data.local.UserPreferences
import com.example.data.model.CallDirection
import com.example.data.model.CallType
import com.example.data.model.ChatThread
import com.example.data.model.GroupInvitePreview
import com.example.data.model.UiState
import com.example.service.CallAndNotificationHelper
import com.example.ui.components.AppLockOverlay
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlockedUsersScreen
import com.example.ui.screens.CallEndedSummaryScreen
import com.example.ui.screens.CallPermissionRationaleDialog
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DeleteAccountScreen
import com.example.ui.screens.FloatingPiPMiniWindow
import com.example.ui.screens.GroupInfoScreen
import com.example.ui.screens.HelpAndFeedbackScreen
import com.example.ui.screens.HomeShellScreen
import com.example.ui.screens.IncomingCallScreen
import com.example.ui.screens.JoinInvitePreviewDialog
import com.example.ui.screens.MediaGalleryScreen
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.NewGroupScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OutgoingCallScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StorageAndDataScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.SaFFAtChAtTheme
import com.example.ui.viewmodel.AiChatViewModel
import com.example.ui.viewmodel.CallUiPhase
import com.example.ui.viewmodel.CallViewModel
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable object HomeRoute
@Serializable data class ProfileSetupRoute(val isEditing: Boolean = false)
@Serializable data class ChatRoute(val chatId: String)
@Serializable data class MediaGalleryRoute(val chatId: String)
@Serializable data class GroupInfoRoute(val chatId: String)
@Serializable object NewChatRoute
@Serializable object NewGroupRoute
@Serializable object SettingsRoute
@Serializable object PrivacyRoute
@Serializable object NotificationsRoute
@Serializable object StorageRoute
@Serializable object AppearanceRoute
@Serializable object BlockedUsersRoute
@Serializable object HelpFeedbackRoute
@Serializable object DeleteAccountRoute

class MainActivity : FragmentActivity() {

    private var pendingInviteCode by mutableStateOf<String?>(null)
    private var pendingOpenChatId by mutableStateOf<String?>(null)
    private var pendingCallAcceptId by mutableStateOf<String?>(null)
    private var isAppInForeground by mutableStateOf(true)
    private var appBackgroundedAtMs by mutableLongStateOf(0L)
    private var appLockRequired by mutableStateOf(false)
    private var currentPrefs by mutableStateOf(UserPreferences())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check MUST initialize before setContent, ViewModels, or Firebase AI calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        extractIntentExtras(intent)

        val container = (application as SaFFAtChAtApplication).container

        setContent {
            val prefs by container.preferencesRepository.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
            LaunchedEffect(prefs) { currentPrefs = prefs }

            val localizedContext = remember(prefs.language, this) {
                val locale = Locale(prefs.language.code)
                Locale.setDefault(locale)
                val config = Configuration(resources.configuration).apply { setLocale(locale) }
                val resContext = createConfigurationContext(config)
                object : ContextWrapper(this@MainActivity) {
                    override fun getResources(): Resources = resContext.resources
                }
            }

            var authUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    authUser = firebaseAuth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            CompositionLocalProvider(LocalContext provides localizedContext) {
                SaFFAtChAtTheme(
                    themeMode = prefs.themeMode,
                    accentPreset = prefs.accentPreset,
                    fontSizePreset = prefs.fontSizePreset,
                    useBengali = prefs.language == AppLanguage.BANGLA
                ) {
                    val user = authUser
                    if (user == null) {
                        AuthScreen(
                            authRepository = container.authRepository,
                            onAuthSuccess = { authUser = Firebase.auth.currentUser }
                        )
                    } else {
                        key(user.uid) {
                            AuthenticatedAppRoot(
                                uid = user.uid,
                                fallbackEmailName = user.displayName ?: user.email?.substringBefore("@") ?: "",
                                fallbackPhotoUrl = user.photoUrl?.toString(),
                                container = container,
                                preferences = prefs,
                                isAppInForeground = isAppInForeground,
                                pendingInviteCode = pendingInviteCode,
                                onConsumeInviteCode = { pendingInviteCode = null },
                                pendingOpenChatId = pendingOpenChatId,
                                onConsumeOpenChatId = { pendingOpenChatId = null },
                                pendingCallAcceptId = pendingCallAcceptId,
                                onConsumeCallAcceptId = { pendingCallAcceptId = null },
                                appLockRequired = appLockRequired && prefs.appLockEnabled,
                                onUnlockApp = { appLockRequired = false }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIntentExtras(intent)
    }

    override fun onStop() {
        super.onStop()
        isAppInForeground = false
        appBackgroundedAtMs = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        isAppInForeground = true
        if (currentPrefs.appLockEnabled && appBackgroundedAtMs > 0L) {
            val elapsedMs = System.currentTimeMillis() - appBackgroundedAtMs
            val timeoutMs = currentPrefs.appLockTimeoutMin * 60_000L
            if (elapsedMs >= timeoutMs) {
                appLockRequired = true
            }
        }
    }

    private fun extractIntentExtras(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (data != null && data.scheme == "saffatchat" && data.host == "join") {
            val code = data.lastPathSegment?.trim()
            if (!code.isNullOrBlank()) {
                pendingInviteCode = code
            }
        }
        val openChatId = intent.getStringExtra(CallAndNotificationHelper.EXTRA_OPEN_CHAT_ID)
        if (!openChatId.isNullOrBlank()) {
            pendingOpenChatId = openChatId
        }
        val callAction = intent.getStringExtra(CallAndNotificationHelper.EXTRA_CALL_ACTION)
        val callId = intent.getStringExtra(CallAndNotificationHelper.EXTRA_CALL_ID)
        if (callAction == CallAndNotificationHelper.ACTION_ACCEPT && !callId.isNullOrBlank()) {
            pendingCallAcceptId = callId
        }
    }
}

private data class PendingCallRequest(
    val chat: ChatThread,
    val title: String,
    val avatarUrl: String?,
    val peerUid: String?,
    val callType: CallType,
    val isAcceptIncoming: Boolean = false
)

@Composable
private fun AuthenticatedAppRoot(
    uid: String,
    fallbackEmailName: String,
    fallbackPhotoUrl: String?,
    container: AppContainer,
    preferences: UserPreferences,
    isAppInForeground: Boolean,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit,
    pendingOpenChatId: String?,
    onConsumeOpenChatId: () -> Unit,
    pendingCallAcceptId: String?,
    onConsumeCallAcceptId: () -> Unit,
    appLockRequired: Boolean,
    onUnlockApp: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()

    val sessionVm: SessionViewModel = viewModel(
        key = "session_$uid",
        factory = viewModelFactory { initializer { SessionViewModel(uid, container) } }
    )
    val callVm: CallViewModel = viewModel(
        key = "call_$uid",
        factory = viewModelFactory { initializer { CallViewModel(uid, container) } }
    )
    val aiVm: AiChatViewModel = viewModel(
        key = "ai_$uid",
        factory = viewModelFactory { initializer { AiChatViewModel(uid, container) } }
    )

    val currentUserState by sessionVm.currentUserState.collectAsStateWithLifecycle()
    val directoryUsers by sessionVm.directoryUsers.collectAsStateWithLifecycle()
    val chatsState by sessionVm.chatsState.collectAsStateWithLifecycle()
    val drafts by sessionVm.drafts.collectAsStateWithLifecycle()
    val callHistoryState by sessionVm.callHistoryState.collectAsStateWithLifecycle()
    val activeCalls by sessionVm.activeCalls.collectAsStateWithLifecycle()
    val isOffline by sessionVm.isOffline.collectAsStateWithLifecycle()
    val snackbarMessage by sessionVm.snackbarMessage.collectAsStateWithLifecycle()
    val callState by callVm.state.collectAsStateWithLifecycle()
    val aiSummaryState by aiVm.summaryState.collectAsStateWithLifecycle()

    LaunchedEffect(callState.errorBanner) {
        callState.errorBanner?.let { msg ->
            sessionVm.showMessage(msg)
            callVm.clearErrorBanner()
        }
    }

    var homeSelectedTab by remember { mutableIntStateOf(0) }
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (preferences.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val onToggleDarkMode: (Boolean) -> Unit = { makeDark ->
        sessionVm.setThemeMode(if (makeDark) AppThemeMode.DARK else AppThemeMode.LIGHT)
    }

    var invitePreview by remember { mutableStateOf<GroupInvitePreview?>(null) }
    var pendingCallRequest by remember { mutableStateOf<PendingCallRequest?>(null) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var permissionPermanentlyDenied by remember { mutableStateOf(false) }

    val directoryByUid = remember(directoryUsers) { directoryUsers.associateBy { it.uid } }
    val allChats = (chatsState as? UiState.Success)?.data ?: emptyList()

    // Request Android 13+ notification permission once so message/call alerts appear in phone shade
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(uid) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Presence online on mount / offline on dispose
    DisposableEffect(uid) {
        sessionVm.updatePresence(true)
        onDispose {
            sessionVm.updatePresence(false)
            CallAndNotificationHelper.stopIncomingRingtone(context)
        }
    }

    // Open chat directly when user taps a message notification
    LaunchedEffect(pendingOpenChatId, currentUserState) {
        if (!pendingOpenChatId.isNullOrBlank() && (currentUserState as? UiState.Success)?.data != null) {
            navController.navigate(ChatRoute(pendingOpenChatId)) {
                launchSingleTop = true
            }
            onConsumeOpenChatId()
        }
    }

    // Local notification shade alerts when new incoming messages arrive while backgrounded or in another screen
    val lastNotifiedMessageTimestamps = remember { mutableStateMapOf<String, Long>() }
    var initialChatSnapshotProcessed by remember { mutableStateOf(false) }
    LaunchedEffect(allChats, directoryByUid, isAppInForeground, navBackStackEntry) {
        if (!initialChatSnapshotProcessed) {
            if (chatsState is UiState.Success) {
                allChats.forEach { chat ->
                    val ts = chat.lastMessageAt?.toDate()?.time ?: chat.updatedAt?.toDate()?.time ?: 0L
                    lastNotifiedMessageTimestamps[chat.id] = ts
                }
                initialChatSnapshotProcessed = true
            }
            return@LaunchedEffect
        }
        val activeChatId = try {
            if (navBackStackEntry?.destination?.route?.contains("ChatRoute") == true) {
                navBackStackEntry?.arguments?.getString("chatId")
            } else null
        } catch (_: Exception) {
            null
        }
        allChats.forEach { chat ->
            val msgTs = chat.lastMessageAt?.toDate()?.time ?: 0L
            val prevTs = lastNotifiedMessageTimestamps[chat.id] ?: 0L
            if (msgTs > prevTs &&
                !chat.lastMessageSenderId.isNullOrBlank() &&
                chat.lastMessageSenderId != uid &&
                !chat.isMutedFor(uid) &&
                (!isAppInForeground || activeChatId != chat.id)
            ) {
                val senderName = directoryByUid[chat.lastMessageSenderId]?.name ?: "Friend"
                val title = if (chat.isGroupChat()) "${chat.name ?: "Group"} • $senderName" else senderName
                val body = chat.lastMessageText?.ifBlank { "Sent a message" } ?: "New message"
                CallAndNotificationHelper.showIncomingMessageNotification(
                    context = context,
                    chatId = chat.id,
                    senderOrChatTitle = title,
                    messageText = body,
                    isGroup = chat.isGroupChat(),
                    prefs = preferences
                )
            }
            if (msgTs > prevTs) {
                lastNotifiedMessageTimestamps[chat.id] = msgTs
            }
        }
    }

    // Observe RTDB ringingCalls for instantaneous background/foreground push notification & ringtone
    LaunchedEffect(uid, directoryByUid) {
        try {
            val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance()
            val ringRef = rtdb.reference.child("ringingCalls").child(uid)
            val listener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    for (child in snapshot.children) {
                        val callId = child.child("callId").getValue(String::class.java) ?: continue
                        val chatId = child.child("chatId").getValue(String::class.java) ?: ""
                        val callType = child.child("callType").getValue(String::class.java) ?: "audio"
                        val initiatorId = child.child("initiatorId").getValue(String::class.java) ?: ""
                        if (callState.phase == CallUiPhase.IDLE && initiatorId != uid) {
                            val caller = directoryByUid[initiatorId]
                            val callerName = caller?.name ?: "Friend"
                            CallAndNotificationHelper.startIncomingRingtone(
                                context = context,
                                playSound = preferences.notifSound && preferences.notifCalls,
                                vibrate = preferences.notifVibrate && preferences.notifCalls
                            )
                            CallAndNotificationHelper.showIncomingCallNotification(
                                context = context,
                                callId = callId,
                                chatId = chatId,
                                callerName = callerName,
                                callType = callType,
                                prefs = preferences
                            )
                        }
                    }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {}
            }
            ringRef.addValueEventListener(listener)
        } catch (_: Exception) {}
    }

    // Observe incoming/remote call updates & trigger ringtone + full-screen notification
    LaunchedEffect(activeCalls, directoryByUid, uid, isAppInForeground) {
        callVm.observeRemoteCallUpdates(activeCalls)
        if (callState.phase == CallUiPhase.IDLE) {
            val ringing = activeCalls.firstOrNull {
                it.initiatorId != uid && it.status == "ringing"
            }
            if (ringing != null) {
                val caller = directoryByUid[ringing.initiatorId]
                val callerName = caller?.name ?: "Friend"
                callVm.showIncomingCall(
                    record = ringing,
                    callerName = callerName,
                    callerAvatar = caller?.photoUrl
                )
                CallAndNotificationHelper.startIncomingRingtone(
                    context = context,
                    playSound = preferences.notifSound && preferences.notifCalls,
                    vibrate = preferences.notifVibrate && preferences.notifCalls
                )
                if (!isAppInForeground) {
                    CallAndNotificationHelper.showIncomingCallNotification(
                        context = context,
                        callId = ringing.id,
                        chatId = ringing.chatId,
                        callerName = callerName,
                        callType = ringing.callType,
                        prefs = preferences
                    )
                }
            }
        }
    }

    // Stop ringtone when leaving incoming ringing phase
    LaunchedEffect(callState.phase) {
        if (callState.phase != CallUiPhase.INCOMING_RINGING) {
            CallAndNotificationHelper.stopIncomingRingtone(context)
            CallAndNotificationHelper.cancelIncomingCallNotification(context)
        }
    }

    // Deep-link invite preview
    LaunchedEffect(pendingInviteCode) {
        if (!pendingInviteCode.isNullOrBlank()) {
            sessionVm.loadInvitePreview(pendingInviteCode) { res ->
                res.getOrNull()?.let { invitePreview = it }
                onConsumeInviteCode()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val req = pendingCallRequest
        val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val videoOk = req?.callType != CallType.VIDEO ||
            grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (audioOk && videoOk && req != null) {
            showPermissionDialog = false
            pendingCallRequest = null
            if (req.isAcceptIncoming) {
                callVm.acceptIncomingCall()
            } else {
                callVm.startOutgoingCall(
                    chat = req.chat,
                    title = req.title,
                    avatarUrl = req.avatarUrl,
                    peerUid = req.peerUid,
                    callType = req.callType
                )
            }
        } else {
            val activity = findActivityFromContext(context)
            val audioRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
            } ?: true
            permissionPermanentlyDenied = !audioRationale
            showPermissionDialog = true
        }
    }

    fun launchWithPermissions(req: PendingCallRequest) {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (req.callType == CallType.VIDEO &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (needed.isEmpty()) {
            if (req.isAcceptIncoming) {
                callVm.acceptIncomingCall()
            } else {
                callVm.startOutgoingCall(
                    chat = req.chat,
                    title = req.title,
                    avatarUrl = req.avatarUrl,
                    peerUid = req.peerUid,
                    callType = req.callType
                )
            }
        } else {
            pendingCallRequest = req
            permissionPermanentlyDenied = false
            showPermissionDialog = true
        }
    }

    LaunchedEffect(pendingCallAcceptId, callState.phase, callState.callId) {
        if (!pendingCallAcceptId.isNullOrBlank() &&
            callState.phase == CallUiPhase.INCOMING_RINGING &&
            callState.callId == pendingCallAcceptId
        ) {
            val dummyChat = allChats.firstOrNull { it.id == callState.chatId }
                ?: ChatThread(id = callState.chatId, participants = callState.memberUids)
            onConsumeCallAcceptId()
            launchWithPermissions(
                PendingCallRequest(
                    chat = dummyChat,
                    title = callState.title,
                    avatarUrl = callState.avatarUrl,
                    peerUid = callState.peerUid,
                    callType = callState.callType,
                    isAcceptIncoming = true
                )
            )
        }
    }

    when (val userState = currentUserState) {
        is UiState.Loading -> SplashScreen()
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    title = "Could not load your account",
                    body = userState.message,
                    actionLabel = "Log out",
                    onAction = { sessionVm.signOut(context) }
                )
            }
        }
        is UiState.Success -> {
            val currentUser = userState.data
            if (currentUser == null) {
                ProfileSetupScreen(
                    initialName = fallbackEmailName,
                    initialUsername = "",
                    initialBio = "",
                    initialPhotoUrl = fallbackPhotoUrl,
                    isEditing = false,
                    onSave = { name, username, bio, photoUrl, onDone ->
                        sessionVm.saveProfile(name, username, bio, photoUrl, onDone)
                    }
                )
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideScreen = maxWidth >= 600.dp

                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute
                    ) {
                        composable<HomeRoute> {
                            HomeShellScreen(
                                uid = uid,
                                currentUser = currentUser,
                                directoryUsers = directoryUsers,
                                chatsState = chatsState,
                                drafts = drafts,
                                callHistoryState = callHistoryState,
                                preferences = preferences,
                                isDarkTheme = isDarkTheme,
                                selectedTab = homeSelectedTab,
                                onSelectTab = { homeSelectedTab = it },
                                onToggleDarkMode = onToggleDarkMode,
                                isOffline = isOffline,
                                isWideScreen = isWideScreen,
                                snackbarMessage = snackbarMessage,
                                onClearSnackbar = { sessionVm.clearSnackbar() },
                                onOpenChat = { chatId ->
                                    navController.navigate(ChatRoute(chatId)) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenNewChat = { navController.navigate(NewChatRoute) },
                                onOpenNewGroup = { navController.navigate(NewGroupRoute) },
                                onStartDirectChat = { peerUid ->
                                    sessionVm.startDirectChat(peerUid) { res ->
                                        res.onSuccess { chatId ->
                                            navController.navigate(ChatRoute(chatId)) {
                                                launchSingleTop = true
                                            }
                                        }.onFailure { err ->
                                            sessionVm.showMessage(err.localizedMessage ?: "Could not open chat")
                                        }
                                    }
                                },
                                onStartCallFromHistory = { entry ->
                                    val chat = allChats.firstOrNull { it.id == entry.chatId }
                                    if (chat != null) {
                                        launchWithPermissions(
                                            PendingCallRequest(
                                                chat = chat,
                                                title = entry.peerName,
                                                avatarUrl = entry.peerPhotoUrl,
                                                peerUid = entry.peerUid,
                                                callType = CallType.fromKey(entry.callType)
                                            )
                                        )
                                    } else if (!entry.peerUid.isNullOrBlank()) {
                                        sessionVm.startDirectChat(entry.peerUid) { res ->
                                            res.onSuccess { chatId ->
                                                val fallbackChat = allChats.firstOrNull { it.id == chatId }
                                                    ?: ChatThread(id = chatId, participants = listOf(uid, entry.peerUid).distinct())
                                                launchWithPermissions(
                                                    PendingCallRequest(
                                                        chat = fallbackChat,
                                                        title = entry.peerName,
                                                        avatarUrl = entry.peerPhotoUrl,
                                                        peerUid = entry.peerUid,
                                                        callType = CallType.fromKey(entry.callType)
                                                    )
                                                )
                                            }.onFailure { err ->
                                                sessionVm.showMessage(err.localizedMessage ?: "Could not start call")
                                            }
                                        }
                                    } else {
                                        sessionVm.showMessage("Open a chat with ${entry.peerName} to start a call.")
                                    }
                                },
                                onHideCallEntry = { sessionVm.hideCallHistoryEntry(it) },
                                onTogglePin = { sessionVm.toggleChatPin(it) },
                                onToggleMute = { sessionVm.toggleChatMute(it) },
                                onToggleArchive = { chat, arch -> sessionVm.toggleChatArchive(chat, arch) },
                                onAcceptRequest = { sessionVm.acceptMessageRequest(it) },
                                onOpenEditProfile = { navController.navigate(ProfileSetupRoute(isEditing = true)) },
                                onOpenSettings = { navController.navigate(SettingsRoute) },
                                onLogOut = { sessionVm.signOut(context) },
                                aiTabContent = {
                                    AiChatScreen(
                                        viewModel = aiVm,
                                        useBanglaDigits = preferences.banglaDigits
                                    )
                                }
                            )
                        }

                        composable<ProfileSetupRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<ProfileSetupRoute>()
                            ProfileSetupScreen(
                                initialName = currentUser.name,
                                initialUsername = currentUser.username ?: "",
                                initialBio = currentUser.bio ?: "",
                                initialPhotoUrl = currentUser.photoUrl,
                                isEditing = route.isEditing,
                                onSave = { name, username, bio, photoUrl, onDone ->
                                    sessionVm.saveProfile(name, username, bio, photoUrl, onDone)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<NewChatRoute> {
                            NewChatScreen(
                                uid = uid,
                                currentUser = currentUser,
                                directoryUsers = directoryUsers,
                                snackbarMessage = snackbarMessage,
                                onClearSnackbar = { sessionVm.clearSnackbar() },
                                onBack = { navController.popBackStack() },
                                onOpenNewGroup = { navController.navigate(NewGroupRoute) },
                                onSelectContact = { peerUid, onDone ->
                                    sessionVm.startDirectChat(peerUid) { res ->
                                        onDone()
                                        res.onSuccess { chatId ->
                                            navController.navigate(ChatRoute(chatId)) {
                                                popUpTo<NewChatRoute> { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }.onFailure { err ->
                                            sessionVm.showMessage(err.localizedMessage ?: "Could not start chat")
                                        }
                                    }
                                }
                            )
                        }

                        composable<NewGroupRoute> {
                            NewGroupScreen(
                                uid = uid,
                                currentUser = currentUser,
                                directoryUsers = directoryUsers,
                                onBack = { navController.popBackStack() },
                                onCreateGroup = { name, desc, photo, members, onDone ->
                                    sessionVm.createGroup(name, desc, photo, members, currentUser.name) { res ->
                                        onDone(res)
                                        res.getOrNull()?.let { chatId ->
                                            navController.navigate(ChatRoute(chatId)) {
                                                popUpTo<NewGroupRoute> { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        composable<ChatRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<ChatRoute>()
                            val detailVm: ChatDetailViewModel = viewModel(
                                key = "chat_${uid}_${route.chatId}",
                                factory = viewModelFactory {
                                    initializer { ChatDetailViewModel(uid, route.chatId, container) }
                                }
                            )
                            val liveChatState by detailVm.chatThreadState.collectAsStateWithLifecycle()
                            val chat = allChats.firstOrNull { it.id == route.chatId }
                                ?: (liveChatState as? UiState.Success)?.data
                            if (chat == null && (liveChatState is UiState.Loading || chatsState is UiState.Loading)) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else if (chat == null) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateCard(
                                        title = "Chat unavailable",
                                        body = (liveChatState as? UiState.Error)?.message ?: "This conversation could not be found.",
                                        actionLabel = "Back",
                                        onAction = { navController.popBackStack() }
                                    )
                                }
                            } else {
                                val peerUid = if (chat.isGroupChat()) null else chat.participants.firstOrNull { it != uid }
                                val peer = peerUid?.let { directoryByUid[it] }
                                val callTitle = if (chat.isGroupChat()) (chat.name ?: "Group") else (peer?.name ?: "Friend")
                                val callAvatar = if (chat.isGroupChat()) chat.photoUrl else peer?.photoUrl

                                ChatScreen(
                                    uid = uid,
                                    chat = chat,
                                    allChats = allChats,
                                    currentUser = currentUser,
                                    directoryUsers = directoryUsers,
                                    preferences = preferences,
                                    isOffline = isOffline,
                                    initialDraft = drafts[chat.id] ?: "",
                                    viewModel = detailVm,
                                    aiSummaryState = aiSummaryState,
                                    onRequestAiSummary = { title, lines -> aiVm.summarizeConversation(title, lines) },
                                    onDismissAiSummary = { aiVm.resetSummaryState() },
                                    onContinueSummaryInAiChat = { title, summary ->
                                        aiVm.continueSummaryInAiChat(title, summary)
                                        homeSelectedTab = 2
                                        navController.popBackStack<HomeRoute>(inclusive = false)
                                    },
                                    onBack = { navController.popBackStack() },
                                    onOpenGroupInfo = { navController.navigate(GroupInfoRoute(chat.id)) },
                                    onOpenMediaGallery = { navController.navigate(MediaGalleryRoute(chat.id)) },
                                    onStartAudioCall = {
                                        launchWithPermissions(
                                            PendingCallRequest(chat, callTitle, callAvatar, peerUid, CallType.AUDIO)
                                        )
                                    },
                                    onStartVideoCall = {
                                        launchWithPermissions(
                                            PendingCallRequest(chat, callTitle, callAvatar, peerUid, CallType.VIDEO)
                                        )
                                    },
                                    onAcceptRequest = { sessionVm.acceptMessageRequest(chat) },
                                    onToggleBlock = { targetUid, block -> sessionVm.toggleBlockUser(targetUid, block) },
                                    onReportUser = { reportedUid, chatId, reason, snippets, onDone ->
                                        sessionVm.submitReport(reportedUid, chatId, reason ?: "Other", null, snippets, onDone)
                                    },
                                    onExportTranscript = { text ->
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export chat"))
                                    }
                                )
                            }
                        }

                        composable<MediaGalleryRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<MediaGalleryRoute>()
                            val chat = allChats.firstOrNull { it.id == route.chatId }
                            val detailVm: ChatDetailViewModel = viewModel(
                                key = "chat_${uid}_${route.chatId}",
                                factory = viewModelFactory {
                                    initializer { ChatDetailViewModel(uid, route.chatId, container) }
                                }
                            )
                            val messagesState by detailVm.messagesState.collectAsStateWithLifecycle()
                            val peerUid = chat?.participants?.firstOrNull { it != uid }
                            val title = if (chat?.isGroupChat() == true) (chat.name ?: "Group")
                            else (directoryByUid[peerUid]?.name ?: "Chat")

                            MediaGalleryScreen(
                                chatTitle = title,
                                messagesState = messagesState,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<GroupInfoRoute> { backStackEntry ->
                            val route = backStackEntry.toRoute<GroupInfoRoute>()
                            val chat = allChats.firstOrNull { it.id == route.chatId }
                            if (chat != null) {
                                val detailVm: ChatDetailViewModel = viewModel(
                                    key = "chat_${uid}_${route.chatId}",
                                    factory = viewModelFactory {
                                        initializer { ChatDetailViewModel(uid, route.chatId, container) }
                                    }
                                )
                                GroupInfoScreen(
                                    uid = uid,
                                    chat = chat,
                                    directoryUsers = directoryUsers,
                                    onBack = { navController.popBackStack() },
                                    onOpenMediaGallery = { navController.navigate(MediaGalleryRoute(chat.id)) },
                                    onStartAudioCall = {
                                        launchWithPermissions(
                                            PendingCallRequest(chat, chat.name ?: "Group", chat.photoUrl, null, CallType.AUDIO)
                                        )
                                    },
                                    onStartVideoCall = {
                                        launchWithPermissions(
                                            PendingCallRequest(chat, chat.name ?: "Group", chat.photoUrl, null, CallType.VIDEO)
                                        )
                                    },
                                    onUpdateInfo = { name, desc, photo -> detailVm.updateGroupInfo(name, desc, photo) },
                                    onUpdatePermissions = { editM, sendM, invEn, code ->
                                        detailVm.updateGroupPermissions(editM, sendM, invEn, code)
                                    },
                                    onPromoteOrRemoveMember = { target, makeAdmin, remove ->
                                        detailVm.promoteOrRemoveMember(chat, target, makeAdmin, remove)
                                    },
                                    onAddMembers = { detailVm.addMembers(chat, it) },
                                    onExitGroup = {
                                        detailVm.exitGroup(chat) {
                                            navController.popBackStack<HomeRoute>(inclusive = false)
                                        }
                                    }
                                )
                            }
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                onBack = { navController.popBackStack() },
                                onOpenPrivacy = { navController.navigate(PrivacyRoute) },
                                onOpenNotifications = { navController.navigate(NotificationsRoute) },
                                onOpenStorage = { navController.navigate(StorageRoute) },
                                onOpenAppearance = { navController.navigate(AppearanceRoute) },
                                onOpenBlocked = { navController.navigate(BlockedUsersRoute) },
                                onOpenHelp = { navController.navigate(HelpFeedbackRoute) },
                                onOpenDeleteAccount = { navController.navigate(DeleteAccountRoute) }
                            )
                        }

                        composable<PrivacyRoute> {
                            PrivacyScreen(
                                currentUser = currentUser,
                                preferences = preferences,
                                onBack = { navController.popBackStack() },
                                onUpdatePrivacy = { ls, ph, ab, ag, wc, rr, os ->
                                    sessionVm.updatePrivacy(ls, ph, ab, ag, wc, rr, os)
                                },
                                onSetAppLock = { en, pin, mins -> sessionVm.setAppLock(en, pin, mins) },
                                onSetScreenshotBlock = { sessionVm.setScreenshotBlock(it) }
                            )
                        }

                        composable<NotificationsRoute> {
                            NotificationsScreen(
                                preferences = preferences,
                                onBack = { navController.popBackStack() },
                                onUpdateNotifications = { m, g, c, lp, s, v, q ->
                                    sessionVm.updateNotifications(m, g, c, lp, s, v, q)
                                }
                            )
                        }

                        composable<StorageRoute> {
                            StorageAndDataScreen(
                                preferences = preferences,
                                onBack = { navController.popBackStack() },
                                onSetDataSettings = { ds, wifi -> sessionVm.setDataSettings(ds, wifi) }
                            )
                        }

                        composable<AppearanceRoute> {
                            AppearanceScreen(
                                preferences = preferences,
                                onBack = { navController.popBackStack() },
                                onSetThemeMode = { sessionVm.setThemeMode(it) },
                                onSetAccent = { sessionVm.setAccentPreset(it) },
                                onSetLanguage = { sessionVm.setLanguage(it) },
                                onSetBanglaDigits = { sessionVm.setBanglaDigits(it) },
                                onSetFontSize = { sessionVm.setFontSizePreset(it) },
                                onSetWallpaper = { mode, uri -> sessionVm.setWallpaper(mode, uri) },
                                onSetReducedMotion = { sessionVm.setReducedMotion(it) },
                                onSetHaptic = { sessionVm.setHapticFeedback(it) }
                            )
                        }

                        composable<BlockedUsersRoute> {
                            BlockedUsersScreen(
                                currentUser = currentUser,
                                directoryUsers = directoryUsers,
                                onBack = { navController.popBackStack() },
                                onUnblock = { target -> sessionVm.toggleBlockUser(target, false) }
                            )
                        }

                        composable<HelpFeedbackRoute> {
                            HelpAndFeedbackScreen(
                                onBack = { navController.popBackStack() },
                                onSubmitFeedback = { cat, msg, onDone -> sessionVm.submitFeedback(cat, msg, onDone) }
                            )
                        }

                        composable<DeleteAccountRoute> {
                            DeleteAccountScreen(
                                onBack = { navController.popBackStack() },
                                onConfirmDelete = { onDone -> sessionVm.deleteAccount(context, onDone) }
                            )
                        }
                    }

                    // Active Full-Screen Call Overlay or Floating PiP Window
                    if (callState.phase != CallUiPhase.IDLE) {
                        if (callState.isMinimizedPiP && (callState.phase == CallUiPhase.ACTIVE || callState.phase == CallUiPhase.OUTGOING_RINGING)) {
                            FloatingPiPMiniWindow(
                                callState = callState,
                                onExpand = { callVm.setMinimizedPiP(false) },
                                onEndCall = { callVm.endCall() },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 56.dp, end = 12.dp)
                            )
                        } else {
                            var showOutgoingAudioSheet by remember { mutableStateOf(false) }
                            when (callState.phase) {
                                CallUiPhase.OUTGOING_RINGING -> {
                                    OutgoingCallScreen(
                                        callState = callState,
                                        preferences = preferences,
                                        onToggleMute = { callVm.toggleMute() },
                                        onOpenAudioPicker = {
                                            callVm.refreshAudioOutputs()
                                            showOutgoingAudioSheet = true
                                        },
                                        onToggleCamera = { callVm.toggleCamera() },
                                        onFlipCamera = { callVm.flipCamera() },
                                        onMarkConnectedForPreview = { callVm.simulateOrMarkConnected() },
                                        onEndCall = { callVm.endCall() }
                                    )
                                    if (showOutgoingAudioSheet) {
                                        com.example.ui.screens.AudioOutputPickerSheet(
                                            options = callState.availableAudioOutputs,
                                            selected = callState.selectedAudioRoute,
                                            onSelect = {
                                                callVm.selectAudioOutput(it)
                                                showOutgoingAudioSheet = false
                                            },
                                            onDismiss = { showOutgoingAudioSheet = false }
                                        )
                                    }
                                }

                                CallUiPhase.INCOMING_RINGING -> {
                                    IncomingCallScreen(
                                        callState = callState,
                                        onAccept = {
                                            val dummyChat = allChats.firstOrNull { it.id == callState.chatId }
                                                ?: ChatThread(id = callState.chatId, participants = callState.memberUids)
                                            launchWithPermissions(
                                                PendingCallRequest(
                                                    chat = dummyChat,
                                                    title = callState.title,
                                                    avatarUrl = callState.avatarUrl,
                                                    peerUid = callState.peerUid,
                                                    callType = callState.callType,
                                                    isAcceptIncoming = true
                                                )
                                            )
                                        },
                                        onDecline = { quick -> callVm.declineIncomingCall(quick) }
                                    )
                                }

                                CallUiPhase.ACTIVE,
                                CallUiPhase.RECONNECTING,
                                CallUiPhase.DROPPED -> {
                                    ActiveCallScreen(
                                        uid = uid,
                                        callState = callState,
                                        directoryUsers = directoryUsers,
                                        preferences = preferences,
                                        onToggleMute = { callVm.toggleMute() },
                                        onToggleCamera = { callVm.toggleCamera() },
                                        onFlipCamera = { callVm.flipCamera() },
                                        onSelectAudioOutput = { callVm.selectAudioOutput(it) },
                                        onAddParticipants = { callVm.addParticipants(it) },
                                        onPinParticipant = { callVm.pinParticipant(it) },
                                        onSwapPiP = { callVm.swapLocalRemotePiP() },
                                        onMinimizePiP = { callVm.setMinimizedPiP(true) },
                                        onRetryConnection = { callVm.retryConnection() },
                                        onEndCall = { callVm.endCall() }
                                    )
                                }

                                CallUiPhase.ENDED_SUMMARY -> {
                                    CallEndedSummaryScreen(
                                        callState = callState,
                                        preferences = preferences,
                                        onCallAgain = {
                                            val chat = allChats.firstOrNull { it.id == callState.chatId }
                                                ?: ChatThread(id = callState.chatId, participants = callState.memberUids)
                                            callVm.dismissSummary()
                                            launchWithPermissions(
                                                PendingCallRequest(
                                                    chat = chat,
                                                    title = callState.title,
                                                    avatarUrl = callState.avatarUrl,
                                                    peerUid = callState.peerUid,
                                                    callType = callState.callType
                                                )
                                            )
                                        },
                                        onDismiss = { callVm.dismissSummary() }
                                    )
                                }

                                CallUiPhase.IDLE -> Unit
                            }
                        }
                    }

                    // Deep-link Group Invite Join Preview Dialog
                    invitePreview?.let { preview ->
                        JoinInvitePreviewDialog(
                            preview = preview,
                            onDismiss = { invitePreview = null },
                            onJoin = {
                                sessionVm.joinGroupViaInvite(preview.chatId) { res ->
                                    invitePreview = null
                                    if (res.isSuccess) {
                                        navController.navigate(ChatRoute(preview.chatId))
                                    } else {
                                        sessionVm.showMessage("Could not join group")
                                    }
                                }
                            }
                        )
                    }

                    // Call Microphone / Camera Permission Rationale Dialog
                    if (showPermissionDialog && pendingCallRequest != null) {
                        CallPermissionRationaleDialog(
                            isVideoCall = pendingCallRequest!!.callType == CallType.VIDEO,
                            permanentlyDenied = permissionPermanentlyDenied,
                            onAllow = {
                                val req = pendingCallRequest!!
                                val perms = if (req.callType == CallType.VIDEO) {
                                    arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                                } else {
                                    arrayOf(Manifest.permission.RECORD_AUDIO)
                                }
                                permissionLauncher.launch(perms)
                            },
                            onOpenSettings = {
                                showPermissionDialog = false
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            },
                            onDismiss = {
                                showPermissionDialog = false
                                pendingCallRequest = null
                            }
                        )
                    }

                    // App Lock Overlay (PIN / Biometric)
                    if (appLockRequired) {
                        AppLockOverlay(
                            expectedPin = preferences.appLockPin,
                            onUnlocked = onUnlockApp
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun findActivityFromContext(context: Context): android.app.Activity? = when (context) {
    is android.app.Activity -> context
    is ContextWrapper -> findActivityFromContext(context.baseContext)
    else -> null
}
