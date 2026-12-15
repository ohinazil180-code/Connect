package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserPreferences
import com.example.data.model.CallDirection
import com.example.data.model.CallHistoryEntry
import com.example.data.model.CallType
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ShimmerListPlaceholder
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalSaFFAtColors
import com.example.util.FormatUtils
import kotlinx.coroutines.launch

enum class ChatFilterChip { ALL, UNREAD, GROUPS, CALLS }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeShellScreen(
    uid: String,
    currentUser: UserAccount,
    directoryUsers: List<UserDirectoryEntry>,
    chatsState: UiState<List<ChatThread>>,
    drafts: Map<String, String>,
    callHistoryState: UiState<List<CallHistoryEntry>>,
    preferences: UserPreferences,
    isDarkTheme: Boolean,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    isOffline: Boolean,
    isWideScreen: Boolean,
    snackbarMessage: String?,
    onClearSnackbar: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenNewChat: () -> Unit,
    onOpenNewGroup: () -> Unit,
    onStartDirectChat: (String) -> Unit,
    onStartCallFromHistory: (CallHistoryEntry) -> Unit,
    onHideCallEntry: (String) -> Unit,
    onTogglePin: (ChatThread) -> Unit,
    onToggleMute: (ChatThread) -> Unit,
    onToggleArchive: (ChatThread, Boolean) -> Unit,
    onAcceptRequest: (ChatThread) -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogOut: () -> Unit,
    aiTabContent: @Composable () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedFilter by remember { mutableStateOf(ChatFilterChip.ALL) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showArchivedSection by remember { mutableStateOf(false) }
    var showRequestsSection by remember { mutableStateOf(false) }
    var contextMenuChat by remember { mutableStateOf<ChatThread?>(null) }
    var deleteCallEntryConfirm by remember { mutableStateOf<CallHistoryEntry?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }

    val directoryByUid = remember(directoryUsers) { directoryUsers.associateBy { it.uid } }

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage)
            onClearSnackbar()
        }
    }

    fun resolveChatDisplay(chat: ChatThread): Triple<String, String?, Boolean> {
        if (chat.isGroupChat()) {
            return Triple(chat.name ?: "Group", chat.photoUrl, false)
        }
        val peerUid = chat.participants.firstOrNull { it != uid }
        val peer = peerUid?.let { directoryByUid[it] }
        return Triple(peer?.name ?: "Friend", peer?.photoUrl, peer?.online ?: false)
    }

    val allChats = (chatsState as? UiState.Success)?.data ?: emptyList()
    val blockedSet = currentUser.blocked.toSet()
    val visibleChats = remember(allChats, blockedSet, searchQuery, selectedFilter, uid) {
        allChats.filter { chat ->
            val peerUid = chat.participants.firstOrNull { it != uid }
            if (!chat.isGroupChat() && peerUid in blockedSet) return@filter false
            val (title, _, _) = resolveChatDisplay(chat)
            val matchesSearch = searchQuery.isBlank() ||
                title.contains(searchQuery, ignoreCase = true) ||
                (chat.lastMessageText?.contains(searchQuery, ignoreCase = true) == true)
            if (!matchesSearch) return@filter false
            when (selectedFilter) {
                ChatFilterChip.ALL -> true
                ChatFilterChip.UNREAD -> !chat.lastMessageSenderId.isNullOrBlank() && chat.lastMessageSenderId != uid
                ChatFilterChip.GROUPS -> chat.isGroupChat()
                ChatFilterChip.CALLS -> false
            }
        }
    }
    val activeInboxChats = visibleChats.filter { !it.isArchivedFor(uid) && it.isAcceptedFor(uid) }
    val archivedChats = visibleChats.filter { it.isArchivedFor(uid) }
    val requestChats = visibleChats.filter { !it.isArchivedFor(uid) && !it.isAcceptedFor(uid) }
    val groupChats = allChats.filter { it.isGroupChat() && !it.isArchivedFor(uid) }

    val matchingDirectory = remember(directoryUsers, searchQuery, blockedSet, uid) {
        if (searchQuery.isBlank()) emptyList()
        else directoryUsers.filter {
            it.uid != uid && it.uid !in blockedSet &&
                (it.name.contains(searchQuery, ignoreCase = true) ||
                    (it.username?.contains(searchQuery, ignoreCase = true) == true))
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (isWideScreen) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxHeight()
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                NavigationRailItem(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_chats)) },
                    modifier = Modifier.testTag("nav_tab_chats")
                )
                NavigationRailItem(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    icon = { Icon(Icons.Filled.Groups, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_groups)) },
                    modifier = Modifier.testTag("nav_tab_groups")
                )
                NavigationRailItem(
                    selected = selectedTab == 2,
                    onClick = { onSelectTab(2) },
                    icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_ai)) },
                    modifier = Modifier.testTag("nav_tab_ai")
                )
                NavigationRailItem(
                    selected = selectedTab == 3,
                    onClick = { onSelectTab(3) },
                    icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_profile)) },
                    modifier = Modifier.testTag("nav_tab_profile")
                )
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (selectedTab != 3) {
                    TopAppBar(
                        title = {
                            if (searchExpanded && (selectedTab == 0 || selectedTab == 1)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text(stringResource(R.string.search_chats_hint)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_search_input")
                                )
                            } else {
                                Text(
                                    text = when (selectedTab) {
                                        1 -> stringResource(R.string.tab_groups)
                                        2 -> stringResource(R.string.ai_chat_title)
                                        else -> stringResource(R.string.app_name)
                                    },
                                    color = ext.onTopBar,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { onToggleDarkMode(!isDarkTheme) },
                                modifier = Modifier.testTag("home_dark_mode_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = stringResource(R.string.toggle_theme_desc),
                                    tint = ext.onTopBar
                                )
                            }
                            if (selectedTab == 0 || selectedTab == 1) {
                                IconButton(
                                    onClick = {
                                        searchExpanded = !searchExpanded
                                        if (!searchExpanded) searchQuery = ""
                                    },
                                    modifier = Modifier.testTag("home_search_button")
                                ) {
                                    Icon(
                                        imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                                        contentDescription = "Search",
                                        tint = ext.onTopBar
                                    )
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.testTag("home_overflow_menu_button")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = ext.onTopBar)
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.new_group_title)) },
                                        leadingIcon = { Icon(Icons.Filled.GroupAdd, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onOpenNewGroup()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.label_archived)) },
                                        leadingIcon = { Icon(Icons.Filled.Archive, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onSelectTab(0)
                                            selectedFilter = ChatFilterChip.ALL
                                            showArchivedSection = !showArchivedSection
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.settings_title)) },
                                        leadingIcon = { Icon(Icons.Filled.Settings, null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onOpenSettings()
                                        }
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { onSelectTab(0) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (requestChats.isNotEmpty()) {
                                            Badge(containerColor = ext.unreadBadge) {
                                                Text("${requestChats.size}")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                                }
                            },
                            label = { Text(stringResource(R.string.tab_chats)) },
                            modifier = Modifier.testTag("bottom_tab_chats")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { onSelectTab(1) },
                            icon = { Icon(Icons.Filled.Groups, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_groups)) },
                            modifier = Modifier.testTag("bottom_tab_groups")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { onSelectTab(2) },
                            icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_ai)) },
                            modifier = Modifier.testTag("bottom_tab_ai")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { onSelectTab(3) },
                            icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_profile)) },
                            modifier = Modifier.testTag("bottom_tab_profile")
                        )
                    }
                }
            },
            floatingActionButton = {
                if (selectedTab == 0 || selectedTab == 1) {
                    FloatingActionButton(
                        onClick = { if (selectedTab == 1) onOpenNewGroup() else onOpenNewChat() },
                        containerColor = ext.accent,
                        contentColor = ext.onAccent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("home_fab_new_chat")
                    ) {
                        Icon(
                            imageVector = if (selectedTab == 1) Icons.Filled.GroupAdd else Icons.AutoMirrored.Filled.Chat,
                            contentDescription = if (selectedTab == 1) stringResource(R.string.new_group_title)
                            else stringResource(R.string.new_chat_title)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    3 -> ProfileScreen(
                        currentUser = currentUser,
                        isDarkTheme = isDarkTheme,
                        onToggleDarkMode = onToggleDarkMode,
                        onOpenEditProfile = onOpenEditProfile,
                        onOpenSettings = onOpenSettings,
                        onLogOut = onLogOut
                    )

                    2 -> aiTabContent()

                    1 -> {
                        // Groups Tab
                        PullToRefreshBox(
                            isRefreshing = isRefreshing,
                            onRefresh = {
                                isRefreshing = true
                                scope.launch {
                                    kotlinx.coroutines.delay(500)
                                    isRefreshing = false
                                }
                            }
                        ) {
                            when (chatsState) {
                                is UiState.Loading -> ShimmerListPlaceholder()
                                is UiState.Error -> EmptyStateCard(
                                    title = "Unable to load groups",
                                    body = chatsState.message,
                                    actionLabel = stringResource(R.string.action_create_group),
                                    onAction = onOpenNewGroup
                                )
                                is UiState.Success -> {
                                    if (groupChats.isEmpty()) {
                                        EmptyStateCard(
                                            title = stringResource(R.string.empty_groups_title),
                                            body = stringResource(R.string.empty_groups_body),
                                            actionLabel = stringResource(R.string.action_create_group),
                                            onAction = onOpenNewGroup
                                        )
                                    } else {
                                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                                            items(groupChats, key = { it.id }) { chat ->
                                                val (title, photo, _) = resolveChatDisplay(chat)
                                                ChatRowItem(
                                                    uid = uid,
                                                    chat = chat,
                                                    title = title,
                                                    photoUrl = photo,
                                                    online = false,
                                                    draftText = drafts[chat.id],
                                                    useBanglaDigits = preferences.banglaDigits,
                                                    onClick = { onOpenChat(chat.id) },
                                                    onLongClick = { contextMenuChat = chat }
                                                )
                                                HorizontalDivider(color = ext.divider.copy(alpha = 0.45f), thickness = 0.5.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // Chats Tab (with All / Unread / Groups / Calls Filter Chips)
                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(visible = isOffline) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.offline_banner),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val chips = listOf(
                                    ChatFilterChip.ALL to R.string.filter_all,
                                    ChatFilterChip.UNREAD to R.string.filter_unread,
                                    ChatFilterChip.GROUPS to R.string.filter_groups,
                                    ChatFilterChip.CALLS to R.string.filter_calls
                                )
                                items(chips) { (chip, labelRes) ->
                                    FilterChip(
                                        selected = selectedFilter == chip,
                                        onClick = { selectedFilter = chip },
                                        label = { Text(stringResource(labelRes)) },
                                        shape = CircleShape,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("filter_chip_${chip.name.lowercase()}")
                                    )
                                }
                            }

                            if (selectedFilter == ChatFilterChip.CALLS) {
                                CallsHistorySection(
                                    callHistoryState = callHistoryState,
                                    useBanglaDigits = preferences.banglaDigits,
                                    onCallBack = onStartCallFromHistory,
                                    onRequestDelete = { deleteCallEntryConfirm = it }
                                )
                            } else {
                                PullToRefreshBox(
                                    isRefreshing = isRefreshing,
                                    onRefresh = {
                                        isRefreshing = true
                                        scope.launch {
                                            kotlinx.coroutines.delay(500)
                                            isRefreshing = false
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    when (chatsState) {
                                        is UiState.Loading -> ShimmerListPlaceholder()
                                        is UiState.Error -> EmptyStateCard(
                                            title = "Could not load chats",
                                            body = chatsState.message,
                                            actionLabel = stringResource(R.string.action_start_chat),
                                            onAction = onOpenNewChat
                                        )
                                        is UiState.Success -> {
                                            if (activeInboxChats.isEmpty() && archivedChats.isEmpty() && requestChats.isEmpty() && matchingDirectory.isEmpty()) {
                                                EmptyStateCard(
                                                    title = stringResource(R.string.empty_chats_title),
                                                    body = stringResource(R.string.empty_chats_body),
                                                    actionLabel = stringResource(R.string.action_start_chat),
                                                    onAction = onOpenNewChat
                                                )
                                            } else {
                                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                                    if (requestChats.isNotEmpty()) {
                                                        item {
                                                            ListItem(
                                                                headlineContent = {
                                                                    Text(
                                                                        "${stringResource(R.string.label_message_requests)} (${requestChats.size})",
                                                                        fontWeight = FontWeight.SemiBold
                                                                    )
                                                                },
                                                                leadingContent = {
                                                                    Icon(Icons.AutoMirrored.Filled.Chat, null, tint = MaterialTheme.colorScheme.primary)
                                                                },
                                                                modifier = Modifier.clickable { showRequestsSection = !showRequestsSection }
                                                            )
                                                        }
                                                        if (showRequestsSection) {
                                                            items(requestChats, key = { "req_${it.id}" }) { chat ->
                                                                val (title, photo, online) = resolveChatDisplay(chat)
                                                                ChatRowItem(
                                                                    uid = uid,
                                                                    chat = chat,
                                                                    title = title,
                                                                    photoUrl = photo,
                                                                    online = online,
                                                                    draftText = drafts[chat.id],
                                                                    useBanglaDigits = preferences.banglaDigits,
                                                                    onClick = { onOpenChat(chat.id) },
                                                                    onLongClick = { contextMenuChat = chat }
                                                                )
                                                            }
                                                        }
                                                    }

                                                    if (archivedChats.isNotEmpty()) {
                                                        item {
                                                            ListItem(
                                                                headlineContent = {
                                                                    Text(
                                                                        "${stringResource(R.string.label_archived)} (${archivedChats.size})",
                                                                        fontWeight = FontWeight.SemiBold
                                                                    )
                                                                },
                                                                leadingContent = {
                                                                    Icon(Icons.Filled.Archive, null, tint = ext.secondaryText)
                                                                },
                                                                modifier = Modifier
                                                                    .clickable { showArchivedSection = !showArchivedSection }
                                                                    .testTag("archived_chats_toggle")
                                                            )
                                                        }
                                                        if (showArchivedSection) {
                                                            items(archivedChats, key = { "arch_${it.id}" }) { chat ->
                                                                val (title, photo, online) = resolveChatDisplay(chat)
                                                                SwipeableChatRow(
                                                                    uid = uid,
                                                                    chat = chat,
                                                                    title = title,
                                                                    photoUrl = photo,
                                                                    online = online,
                                                                    draftText = drafts[chat.id],
                                                                    useBanglaDigits = preferences.banglaDigits,
                                                                    isArchived = true,
                                                                    onClick = { onOpenChat(chat.id) },
                                                                    onLongClick = { contextMenuChat = chat },
                                                                    onSwipeArchive = {
                                                                        onToggleArchive(chat, false)
                                                                    },
                                                                    onSwipeMute = { onToggleMute(chat) }
                                                                )
                                                            }
                                                        }
                                                    }

                                                    if (searchQuery.isNotBlank() && activeInboxChats.isNotEmpty()) {
                                                        item {
                                                            Text(
                                                                text = stringResource(R.string.tab_chats),
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                                            )
                                                        }
                                                    }

                                                    items(activeInboxChats, key = { it.id }) { chat ->
                                                        val (title, photo, online) = resolveChatDisplay(chat)
                                                        SwipeableChatRow(
                                                            uid = uid,
                                                            chat = chat,
                                                            title = title,
                                                            photoUrl = photo,
                                                            online = online,
                                                            draftText = drafts[chat.id],
                                                            useBanglaDigits = preferences.banglaDigits,
                                                            isArchived = false,
                                                            onClick = { onOpenChat(chat.id) },
                                                            onLongClick = { contextMenuChat = chat },
                                                            onSwipeArchive = {
                                                                onToggleArchive(chat, true)
                                                                scope.launch {
                                                                    val res = snackbarHostState.showSnackbar(
                                                                        message = "Chat archived",
                                                                        actionLabel = "Undo",
                                                                        duration = SnackbarDuration.Long
                                                                    )
                                                                    if (res == SnackbarResult.ActionPerformed) {
                                                                        onToggleArchive(chat, false)
                                                                    }
                                                                }
                                                            },
                                                            onSwipeMute = { onToggleMute(chat) }
                                                        )
                                                        HorizontalDivider(color = ext.divider.copy(alpha = 0.45f), thickness = 0.5.dp)
                                                    }

                                                    if (matchingDirectory.isNotEmpty()) {
                                                        item {
                                                            Text(
                                                                text = "Contacts",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                                            )
                                                        }
                                                        items(matchingDirectory, key = { "dir_${it.uid}" }) { user ->
                                                            ListItem(
                                                                headlineContent = { Text(user.name) },
                                                                supportingContent = {
                                                                    Text(user.username?.let { "@$it" } ?: (user.bio ?: ""))
                                                                },
                                                                leadingContent = {
                                                                    UserAvatar(name = user.name, photoUrl = user.photoUrl, size = 44.dp)
                                                                },
                                                                modifier = Modifier.clickable { onStartDirectChat(user.uid) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    contextMenuChat?.let { target ->
        AlertDialog(
            onDismissRequest = { contextMenuChat = null },
            title = { Text(resolveChatDisplay(target).first) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            onTogglePin(target)
                            contextMenuChat = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (target.isPinnedFor(uid)) "Unpin chat" else "Pin chat")
                    }
                    TextButton(
                        onClick = {
                            onToggleMute(target)
                            contextMenuChat = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (target.isMutedFor(uid)) "Unmute notifications" else "Mute notifications")
                    }
                    TextButton(
                        onClick = {
                            onToggleArchive(target, !target.isArchivedFor(uid))
                            contextMenuChat = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (target.isArchivedFor(uid)) "Unarchive chat" else "Archive chat")
                    }
                    if (!target.isAcceptedFor(uid)) {
                        TextButton(
                            onClick = {
                                onAcceptRequest(target)
                                contextMenuChat = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Accept message request")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { contextMenuChat = null }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    deleteCallEntryConfirm?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteCallEntryConfirm = null },
            title = { Text("Remove call log?") },
            text = { Text("Remove this call with ${entry.peerName} from your call history?") },
            confirmButton = {
                TextButton(onClick = {
                    onHideCallEntry(entry.id)
                    deleteCallEntryConfirm = null
                }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCallEntryConfirm = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableChatRow(
    uid: String,
    chat: ChatThread,
    title: String,
    photoUrl: String?,
    online: Boolean,
    draftText: String?,
    useBanglaDigits: Boolean,
    isArchived: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeArchive: () -> Unit,
    onSwipeMute: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onSwipeArchive()
                    true
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onSwipeMute()
                    false
                }
                else -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val bgColor = when (dismissState.targetValue) {
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.primaryContainer
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.secondaryContainer
                else -> Color.Transparent
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart)
                    Alignment.CenterEnd else Alignment.CenterStart
            ) {
                if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    Icon(
                        imageVector = if (isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                        contentDescription = "Archive"
                    )
                } else if (dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = "Toggle mute")
                }
            }
        }
    ) {
        ChatRowItem(
            uid = uid,
            chat = chat,
            title = title,
            photoUrl = photoUrl,
            online = online,
            draftText = draftText,
            useBanglaDigits = useBanglaDigits,
            onClick = onClick,
            onLongClick = onLongClick
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRowItem(
    uid: String,
    chat: ChatThread,
    title: String,
    photoUrl: String?,
    online: Boolean,
    draftText: String?,
    useBanglaDigits: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val timeMillis = chat.lastMessageAt?.toDate()?.time ?: chat.updatedAt?.toDate()?.time
    val timeLabel = timeMillis?.let { FormatUtils.formatTime12h(it, useBanglaDigits) } ?: ""

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("chat_row_${chat.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = title,
                photoUrl = photoUrl,
                size = 50.dp,
                showOnlineDot = !chat.isGroupChat(),
                online = online
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.secondaryText
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (!draftText.isNullOrBlank()) {
                        Row(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stringResource(R.string.label_draft)} ",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.accent,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = draftText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = chat.lastMessageText?.ifBlank { "No messages yet" } ?: "Tap to start chatting",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (chat.isMutedFor(uid)) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = "Muted",
                                tint = ext.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (chat.isPinnedFor(uid)) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = ext.secondaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallsHistorySection(
    callHistoryState: UiState<List<CallHistoryEntry>>,
    useBanglaDigits: Boolean,
    onCallBack: (CallHistoryEntry) -> Unit,
    onRequestDelete: (CallHistoryEntry) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    when (callHistoryState) {
        is UiState.Loading -> ShimmerListPlaceholder()
        is UiState.Error -> EmptyStateCard(
            title = "Unable to load calls",
            body = callHistoryState.message,
            showIllustration = false
        )
        is UiState.Success -> {
            val entries = callHistoryState.data
            if (entries.isEmpty()) {
                EmptyStateCard(
                    title = stringResource(R.string.empty_calls_title),
                    body = stringResource(R.string.empty_calls_body)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(entries, key = { it.id }) { entry ->
                        val isMissed = entry.direction == CallDirection.MISSED.key
                        val dirIcon = when (entry.direction) {
                            CallDirection.INCOMING.key -> Icons.AutoMirrored.Filled.CallReceived
                            CallDirection.MISSED.key -> Icons.AutoMirrored.Filled.CallMissed
                            else -> Icons.AutoMirrored.Filled.CallMade
                        }
                        val dirTint = if (isMissed) MaterialTheme.colorScheme.error else ext.accent
                        val isVideo = entry.callType == CallType.VIDEO.key
                        val timeText = entry.createdAt?.toDate()?.time?.let {
                            FormatUtils.formatTime12h(it, useBanglaDigits)
                        } ?: ""
                        val durText = if (entry.durationSec > 0) {
                            " · ${FormatUtils.formatDurationMmSs(entry.durationSec, useBanglaDigits)}"
                        } else ""

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onCallBack(entry) },
                                    onLongClick = { onRequestDelete(entry) }
                                )
                                .testTag("call_history_row_${entry.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = entry.peerName,
                                    photoUrl = entry.peerPhotoUrl,
                                    size = 48.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.peerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isMissed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = dirIcon,
                                            contentDescription = entry.direction,
                                            tint = dirTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${entry.direction.replaceFirstChar { it.uppercase() }} $timeText$durText",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isMissed) MaterialTheme.colorScheme.error else ext.secondaryText
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onCallBack(entry) },
                                    modifier = Modifier.testTag("call_back_button_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                        contentDescription = "Call back ${entry.peerName}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = ext.divider.copy(alpha = 0.45f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}
