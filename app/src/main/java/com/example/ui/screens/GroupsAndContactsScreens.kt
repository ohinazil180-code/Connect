package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChatThread
import com.example.data.model.GroupInvitePreview
import com.example.data.model.GroupRoleMode
import com.example.data.model.UserAccount
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalSaFFAtColors
import com.example.util.MediaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(
    uid: String,
    currentUser: UserAccount,
    directoryUsers: List<UserDirectoryEntry>,
    snackbarMessage: String? = null,
    onClearSnackbar: () -> Unit = {},
    onBack: () -> Unit,
    onOpenNewGroup: () -> Unit,
    onSelectContact: (String, () -> Unit) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var query by remember { mutableStateOf("") }
    var openingUid by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(snackbarMessage) {
        if (!snackbarMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMessage)
            onClearSnackbar()
        }
    }

    val blockedSet = currentUser.blocked.toSet()
    val filtered = remember(directoryUsers, query, blockedSet, uid) {
        directoryUsers.filter { user ->
            user.uid != uid && user.uid !in blockedSet && (
                query.isBlank() ||
                    user.name.contains(query, ignoreCase = true) ||
                    (user.username?.contains(query, ignoreCase = true) == true)
                )
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("new_chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.new_chat_title), color = ext.onTopBar) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (openingUid != null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Search name or @username") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("new_chat_search_input")
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.new_group_title), fontWeight = FontWeight.SemiBold) },
                leadingContent = {
                    Icon(Icons.Filled.GroupAdd, null, tint = MaterialTheme.colorScheme.primary)
                },
                modifier = Modifier
                    .clickable(onClick = onOpenNewGroup)
                    .testTag("new_chat_create_group_row")
            )
            HorizontalDivider()

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    title = "No matching friends found",
                    body = "Invite your friends to sign in to SaFFAtChAt with their Google account.",
                    showIllustration = false
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.uid }) { user ->
                        val isOpening = openingUid == user.uid
                        ListItem(
                            headlineContent = { Text(user.name) },
                            supportingContent = {
                                Text(user.username?.let { "@$it" } ?: (user.bio ?: "Available"))
                            },
                            leadingContent = {
                                UserAvatar(
                                    name = user.name,
                                    photoUrl = user.photoUrl,
                                    size = 44.dp,
                                    showOnlineDot = true,
                                    online = user.online
                                )
                            },
                            trailingContent = {
                                if (isOpening) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                            },
                            modifier = Modifier
                                .clickable(enabled = openingUid == null) {
                                    openingUid = user.uid
                                    onSelectContact(user.uid) {
                                        openingUid = null
                                    }
                                }
                                .testTag("contact_row_${user.uid}")
                        )
                        HorizontalDivider(thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(
    uid: String,
    currentUser: UserAccount,
    directoryUsers: List<UserDirectoryEntry>,
    onBack: () -> Unit,
    onCreateGroup: (name: String, description: String?, photoUrl: String?, members: List<String>, (Result<String>) -> Unit) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var groupName by remember { mutableStateOf("") }
    var groupDescription by remember { mutableStateOf("") }
    var groupPhotoUri by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var isCreating by remember { mutableStateOf(false) }
    val selectedUids = remember { mutableStateListOf<String>() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    MediaUtils.inspectAndCompressImage(context, uri, MediaUtils.PROFILE_IMAGE_DIM)
                }
                if (compressed != null) {
                    groupPhotoUri = compressed.uriString
                } else {
                    snackbarHostState.showSnackbar("Could not load selected image")
                }
            }
        }
    }

    val eligibleContacts = remember(directoryUsers, search, currentUser.blocked, uid) {
        directoryUsers.filter { user ->
            user.uid != uid && user.uid !in currentUser.blocked &&
                (search.isBlank() || user.name.contains(search, ignoreCase = true))
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("new_group_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = {
                    Column {
                        Text(stringResource(R.string.new_group_title), color = ext.onTopBar)
                        Text(
                            text = "${selectedUids.size} / 49 selected",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.onTopBar.copy(alpha = 0.8f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (isCreating) return@FloatingActionButton
                    if (groupName.trim().isEmpty()) {
                        scope.launch { snackbarHostState.showSnackbar("Enter a group name (1–50 characters)") }
                        return@FloatingActionButton
                    }
                    if (selectedUids.isEmpty()) {
                        scope.launch { snackbarHostState.showSnackbar("Select at least 1 friend") }
                        return@FloatingActionButton
                    }
                    isCreating = true
                    onCreateGroup(groupName.trim(), groupDescription.trim().takeIf { it.isNotEmpty() }, groupPhotoUri, selectedUids.toList()) { res ->
                        isCreating = false
                        if (res.isFailure) {
                            scope.launch { snackbarHostState.showSnackbar(res.exceptionOrNull()?.message ?: "Could not create group") }
                        }
                    }
                },
                containerColor = ext.accent,
                contentColor = ext.onAccent,
                modifier = Modifier.testTag("create_group_confirm_fab")
            ) {
                Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.action_create_group))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(16.dp)
            ) {
                UserAvatar(
                    name = groupName.ifBlank { "G" },
                    photoUrl = groupPhotoUri,
                    size = 56.dp,
                    modifier = Modifier.clickable {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it.take(50) },
                        label = { Text("Group name (required)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_group_name_input")
                    )
                    OutlinedTextField(
                        value = groupDescription,
                        onValueChange = { groupDescription = it.take(300) },
                        label = { Text("Description (optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (selectedUids.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(selectedUids, key = { it }) { selUid ->
                        val name = directoryUsers.firstOrNull { it.uid == selUid }?.name ?: "Friend"
                        AssistChip(
                            onClick = { selectedUids.remove(selUid) },
                            label = { Text(name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Select members…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(eligibleContacts, key = { it.uid }) { user ->
                    val checked = user.uid in selectedUids
                    ListItem(
                        headlineContent = { Text(user.name) },
                        supportingContent = { Text(user.username?.let { "@$it" } ?: "") },
                        leadingContent = { UserAvatar(name = user.name, photoUrl = user.photoUrl, size = 40.dp) },
                        trailingContent = {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { now ->
                                    if (now && selectedUids.size < 49) selectedUids.add(user.uid)
                                    else selectedUids.remove(user.uid)
                                }
                            )
                        },
                        modifier = Modifier.clickable {
                            if (checked) selectedUids.remove(user.uid)
                            else if (selectedUids.size < 49) selectedUids.add(user.uid)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    uid: String,
    chat: ChatThread,
    directoryUsers: List<UserDirectoryEntry>,
    onBack: () -> Unit,
    onOpenMediaGallery: () -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onUpdateInfo: (name: String, description: String?, photoUrl: String?) -> Unit,
    onUpdatePermissions: (GroupRoleMode, GroupRoleMode, Boolean, String?) -> Unit,
    onPromoteOrRemoveMember: (targetUid: String, makeAdmin: Boolean?, remove: Boolean) -> Unit,
    onAddMembers: (List<String>) -> Unit,
    onExitGroup: () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isAdmin = uid in chat.admins
    val canEditInfo = isAdmin || chat.editInfoMode == GroupRoleMode.EVERYONE.key
    val directoryByUid = remember(directoryUsers) { directoryUsers.associateBy { it.uid } }

    var showEditDialog by remember { mutableStateOf(false) }
    var showPermissionsSheet by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var memberMenuUid by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && canEditInfo) {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    MediaUtils.inspectAndCompressImage(context, uri, MediaUtils.PROFILE_IMAGE_DIM)
                }
                if (picked != null) {
                    onUpdateInfo(chat.name ?: "Group", chat.description, picked.uriString)
                } else {
                    snackbarHostState.showSnackbar("Could not load selected image")
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("group_info_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.group_info_title), color = ext.onTopBar) },
                actions = {
                    if (canEditInfo) {
                        IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("group_edit_button")) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit group", tint = ext.onTopBar)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    UserAvatar(
                        name = chat.name ?: "Group",
                        photoUrl = chat.photoUrl,
                        size = 88.dp,
                        modifier = Modifier.clickable(enabled = canEditInfo) {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(chat.name ?: "Group", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${chat.participants.size} members",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!chat.description.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(chat.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = onStartAudioCall, shape = CircleShape) {
                            Icon(Icons.Filled.Call, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Audio")
                        }
                        OutlinedButton(onClick = onStartVideoCall, shape = CircleShape) {
                            Icon(Icons.Filled.Videocam, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Video")
                        }
                        OutlinedButton(onClick = onOpenMediaGallery, shape = CircleShape) {
                            Icon(Icons.Filled.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Media")
                        }
                    }
                }
                HorizontalDivider()
            }

            if (isAdmin) {
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.group_permissions_title)) },
                        supportingContent = { Text("Manage who can edit info, send messages, and invite links") },
                        leadingContent = { Icon(Icons.Filled.AdminPanelSettings, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier
                            .clickable { showPermissionsSheet = true }
                            .testTag("group_permissions_row")
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text("Add participants") },
                        leadingContent = { Icon(Icons.Filled.PersonAdd, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable { showAddMemberDialog = true }
                    )
                }
            }

            if (chat.inviteEnabled && !chat.inviteCode.isNullOrBlank()) {
                val inviteUrl = "saffatchat://join/${chat.inviteCode}"
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.group_invite_link)) },
                        supportingContent = { Text(inviteUrl) },
                        leadingContent = { Icon(Icons.Filled.Link, null, tint = MaterialTheme.colorScheme.primary) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(inviteUrl))
                                    scope.launch { snackbarHostState.showSnackbar("Invite link copied") }
                                }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy link")
                                }
                                IconButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Join ${chat.name ?: "our group"} on SaFFAtChAt: $inviteUrl")
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share invite link"))
                                }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share link")
                                }
                            }
                        }
                    )
                    HorizontalDivider()
                }
            }

            item {
                Text(
                    text = "Members (${chat.participants.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            items(chat.participants, key = { it }) { memberUid ->
                val member = directoryByUid[memberUid]
                val memberIsAdmin = memberUid in chat.admins
                ListItem(
                    headlineContent = {
                        Text(if (memberUid == uid) "You (${member?.name ?: ""})" else (member?.name ?: "Member"))
                    },
                    supportingContent = { Text(member?.bio ?: member?.username?.let { "@$it" } ?: "") },
                    leadingContent = {
                        UserAvatar(name = member?.name ?: "M", photoUrl = member?.photoUrl, size = 40.dp)
                    },
                    trailingContent = {
                        if (memberIsAdmin) {
                            Text(
                                text = "Admin",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    modifier = Modifier.clickable(enabled = isAdmin && memberUid != uid) {
                        memberMenuUid = memberUid
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showExitConfirm = true },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(48.dp)
                        .testTag("exit_group_button")
                ) {
                    Text(stringResource(R.string.action_exit_group), color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(chat.name ?: "") }
        var desc by remember { mutableStateOf(chat.description ?: "") }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit group info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(50) },
                        label = { Text("Group name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it.take(300) },
                        label = { Text("Description") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onUpdateInfo(name.trim(), desc.trim().takeIf { it.isNotEmpty() }, chat.photoUrl)
                        showEditDialog = false
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showPermissionsSheet) {
        var editMode by remember { mutableStateOf(GroupRoleMode.fromKey(chat.editInfoMode)) }
        var sendMode by remember { mutableStateOf(GroupRoleMode.fromKey(chat.sendMessagesMode)) }
        var inviteEnabled by remember { mutableStateOf(chat.inviteEnabled) }

        ModalBottomSheet(onDismissRequest = { showPermissionsSheet = false }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(stringResource(R.string.group_permissions_title), style = MaterialTheme.typography.titleMedium)

                Text("Who can edit group info", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = editMode == GroupRoleMode.ADMINS,
                        onClick = { editMode = GroupRoleMode.ADMINS },
                        label = { Text("Admins only") }
                    )
                    FilterChip(
                        selected = editMode == GroupRoleMode.EVERYONE,
                        onClick = { editMode = GroupRoleMode.EVERYONE },
                        label = { Text("Everyone") }
                    )
                }

                Text("Who can send messages", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sendMode == GroupRoleMode.EVERYONE,
                        onClick = { sendMode = GroupRoleMode.EVERYONE },
                        label = { Text("Everyone") }
                    )
                    FilterChip(
                        selected = sendMode == GroupRoleMode.ADMINS,
                        onClick = { sendMode = GroupRoleMode.ADMINS },
                        label = { Text("Admins only") }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enable invite link", modifier = Modifier.weight(1f))
                    Switch(checked = inviteEnabled, onCheckedChange = { inviteEnabled = it })
                }

                Button(
                    onClick = {
                        onUpdatePermissions(editMode, sendMode, inviteEnabled, chat.inviteCode)
                        showPermissionsSheet = false
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.action_save))
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showAddMemberDialog) {
        val candidates = directoryUsers.filter { it.uid != uid && it.uid !in chat.participants }
        val toAdd = remember { mutableStateListOf<String>() }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add participants") },
            text = {
                if (candidates.isEmpty()) {
                    Text("Everyone in your directory is already in this group.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(candidates, key = { it.uid }) { user ->
                            val checked = user.uid in toAdd
                            ListItem(
                                headlineContent = { Text(user.name) },
                                trailingContent = {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { now ->
                                            if (now) toAdd.add(user.uid) else toAdd.remove(user.uid)
                                        }
                                    )
                                },
                                modifier = Modifier.clickable {
                                    if (checked) toAdd.remove(user.uid) else toAdd.add(user.uid)
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = toAdd.isNotEmpty(),
                    onClick = {
                        onAddMembers(toAdd.toList())
                        showAddMemberDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    memberMenuUid?.let { targetUid ->
        val targetName = directoryByUid[targetUid]?.name ?: "Member"
        val targetIsAdmin = targetUid in chat.admins
        AlertDialog(
            onDismissRequest = { memberMenuUid = null },
            title = { Text(targetName) },
            text = {
                Column {
                    TextButton(
                        onClick = {
                            onPromoteOrRemoveMember(targetUid, !targetIsAdmin, false)
                            memberMenuUid = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (targetIsAdmin) "Dismiss as admin" else "Make group admin")
                    }
                    TextButton(
                        onClick = {
                            onPromoteOrRemoveMember(targetUid, null, true)
                            memberMenuUid = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Remove from group", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { memberMenuUid = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Exit ${chat.name ?: "group"}?") },
            text = { Text("You will stop receiving new messages from this group.") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onExitGroup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.action_exit_group)) }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
fun JoinInvitePreviewDialog(
    preview: GroupInvitePreview,
    onDismiss: () -> Unit,
    onJoin: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(preview.name.ifBlank { "Group invite" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${preview.memberCount} members")
                if (!preview.description.isNullOrBlank()) {
                    Text(preview.description, style = MaterialTheme.typography.bodySmall)
                }
                if (!preview.enabled) {
                    Text("This invite link is currently disabled.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(enabled = preview.enabled, onClick = onJoin) {
                Text("Join group")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
