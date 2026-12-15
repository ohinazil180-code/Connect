package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppLanguage
import com.example.data.local.UserPreferences
import com.example.data.local.WallpaperMode
import com.example.data.model.PrivacyAudience
import com.example.data.model.UserAccount
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.FontSizePreset
import com.example.ui.theme.LocalSaFFAtColors
import com.example.util.FormatUtils
import com.example.util.MediaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    currentUser: UserAccount,
    isDarkTheme: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogOut: () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    var showQrDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_profile), color = ext.onTopBar) },
                actions = {
                    IconButton(onClick = { showQrDialog = true }, modifier = Modifier.testTag("profile_qr_button")) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "My QR code", tint = ext.onTopBar)
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("profile_settings_button")) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title), tint = ext.onTopBar)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                UserAvatar(
                    name = currentUser.name,
                    photoUrl = currentUser.photoUrl,
                    size = 92.dp,
                    showOnlineDot = true,
                    online = currentUser.online
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(currentUser.name, style = MaterialTheme.typography.headlineMedium)
                if (!currentUser.username.isNullOrBlank()) {
                    Text(
                        text = "@${currentUser.username}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (!currentUser.bio.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = currentUser.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onOpenEditProfile,
                    shape = CircleShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_profile_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Edit profile")
                }
            }

            HorizontalDivider()

            ListItem(
                headlineContent = { Text(stringResource(R.string.dark_mode_label)) },
                supportingContent = { Text(stringResource(R.string.dark_mode_subtitle)) },
                leadingContent = {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingContent = {
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("profile_dark_mode_switch")
                    )
                },
                modifier = Modifier.clickable { onToggleDarkMode(!isDarkTheme) }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_title)) },
                supportingContent = { Text("Privacy, notifications, theme, language & storage") },
                leadingContent = { Icon(Icons.Filled.Settings, null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier
                    .clickable(onClick = onOpenSettings)
                    .testTag("profile_row_settings")
            )
            ListItem(
                headlineContent = { Text("My QR code") },
                supportingContent = { Text("Share your SaFFAtChAt handle with friends") },
                leadingContent = { Icon(Icons.Filled.QrCode2, null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.clickable { showQrDialog = true }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.action_log_out), color = MaterialTheme.colorScheme.error) },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = MaterialTheme.colorScheme.error) },
                modifier = Modifier
                    .clickable { showLogoutConfirm = true }
                    .testTag("profile_row_logout")
            )
        }
    }

    if (showQrDialog) {
        val qrPayload = "saffatchat://user/${currentUser.username ?: currentUser.uid}"
        val bitmap = remember(qrPayload) { MediaUtils.generateQrBitmap(qrPayload, 512) }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("${currentUser.name} QR Code") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Profile QR Code",
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = currentUser.username?.let { "@$it" } ?: currentUser.uid.take(12),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrDialog = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Log out of SaFFAtChAt?") },
            text = { Text("Your chats and call history stay synced to your Google account.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onLogOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.action_log_out)) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenDeleteAccount: () -> Unit
) {
    val ext = LocalSaFFAtColors.current
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.settings_title), color = ext.onTopBar) },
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
                ListItem(
                    headlineContent = { Text(stringResource(R.string.privacy_title)) },
                    supportingContent = { Text("Last seen, read receipts, app lock & screenshot block") },
                    leadingContent = { Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable(onClick = onOpenPrivacy).testTag("settings_privacy_row")
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.notifications_title)) },
                    supportingContent = { Text("Messages, groups, calls, sound & quiet hours") },
                    leadingContent = { Icon(Icons.Filled.Notifications, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable(onClick = onOpenNotifications).testTag("settings_notifications_row")
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.appearance_title)) },
                    supportingContent = { Text("Theme, accent color, font size, language & wallpaper") },
                    leadingContent = { Icon(Icons.Filled.Palette, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable(onClick = onOpenAppearance).testTag("settings_appearance_row")
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.storage_title)) },
                    supportingContent = { Text("Network usage, data saver & cache") },
                    leadingContent = { Icon(Icons.Filled.DataUsage, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable(onClick = onOpenStorage).testTag("settings_storage_row")
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.blocked_users_title)) },
                    leadingContent = { Icon(Icons.Filled.Block, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable(onClick = onOpenBlocked).testTag("settings_blocked_row")
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.help_feedback_title)) },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.HelpOutline, null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable(onClick = onOpenHelp).testTag("settings_help_row")
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.delete_account_title), color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Filled.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable(onClick = onOpenDeleteAccount).testTag("settings_delete_account_row")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    currentUser: UserAccount,
    preferences: UserPreferences,
    onBack: () -> Unit,
    onUpdatePrivacy: (
        lastSeen: PrivacyAudience?,
        photo: PrivacyAudience?,
        about: PrivacyAudience?,
        addToGroups: PrivacyAudience?,
        whoCanCall: PrivacyAudience?,
        readReceipts: Boolean?,
        onlineStatus: Boolean?
    ) -> Unit,
    onSetAppLock: (enabled: Boolean, pin: String?, timeoutMin: Int?) -> Unit,
    onSetScreenshotBlock: (Boolean) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    var audienceDialogTitle by remember { mutableStateOf<String?>(null) }
    var audienceCurrent by remember { mutableStateOf(PrivacyAudience.EVERYONE) }
    var audienceOnPick by remember { mutableStateOf<(PrivacyAudience) -> Unit>({}) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var pinDraft by remember { mutableStateOf(preferences.appLockPin) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("privacy_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.privacy_title), color = ext.onTopBar) },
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
                PrivacyAudienceRow("Last seen", currentUser.lastSeenAudience()) {
                    audienceDialogTitle = "Who can see my last seen"
                    audienceCurrent = currentUser.lastSeenAudience()
                    audienceOnPick = { onUpdatePrivacy(it, null, null, null, null, null, null) }
                }
                PrivacyAudienceRow("Profile photo", currentUser.photoAudience()) {
                    audienceDialogTitle = "Who can see my profile photo"
                    audienceCurrent = currentUser.photoAudience()
                    audienceOnPick = { onUpdatePrivacy(null, it, null, null, null, null, null) }
                }
                PrivacyAudienceRow("About / bio", currentUser.aboutAudience()) {
                    audienceDialogTitle = "Who can see my bio"
                    audienceCurrent = currentUser.aboutAudience()
                    audienceOnPick = { onUpdatePrivacy(null, null, it, null, null, null, null) }
                }
                PrivacyAudienceRow("Groups", currentUser.addToGroupsAudience()) {
                    audienceDialogTitle = "Who can add me to groups"
                    audienceCurrent = currentUser.addToGroupsAudience()
                    audienceOnPick = { onUpdatePrivacy(null, null, null, it, null, null, null) }
                }
                PrivacyAudienceRow("Calls", currentUser.whoCanCallAudience()) {
                    audienceDialogTitle = "Who can call me"
                    audienceCurrent = currentUser.whoCanCallAudience()
                    audienceOnPick = { onUpdatePrivacy(null, null, null, null, it, null, null) }
                }

                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("Read receipts") },
                    supportingContent = { Text("If turned off, you won't send or see blue read ticks") },
                    trailingContent = {
                        Switch(
                            checked = currentUser.readReceiptsEnabled(),
                            onCheckedChange = { onUpdatePrivacy(null, null, null, null, null, it, null) }
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Show online status") },
                    trailingContent = {
                        Switch(
                            checked = currentUser.onlineStatusEnabled(),
                            onCheckedChange = { onUpdatePrivacy(null, null, null, null, null, null, it) }
                        )
                    }
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.app_lock_label)) },
                    supportingContent = {
                        Text(if (preferences.appLockEnabled) "Locks after ${preferences.appLockTimeoutMin} min" else "Off")
                    },
                    trailingContent = {
                        Switch(
                            checked = preferences.appLockEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && preferences.appLockPin.length != 4) {
                                    showPinSetupDialog = true
                                } else {
                                    onSetAppLock(enabled, null, null)
                                }
                            },
                            modifier = Modifier.testTag("privacy_app_lock_switch")
                        )
                    }
                )
                if (preferences.appLockEnabled) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        listOf(1, 5, 15).forEach { mins ->
                            FilterChip(
                                selected = preferences.appLockTimeoutMin == mins,
                                onClick = { onSetAppLock(true, null, mins) },
                                label = { Text("$mins min") }
                            )
                        }
                        TextButton(onClick = { showPinSetupDialog = true }) { Text("Change PIN") }
                    }
                }
                ListItem(
                    headlineContent = { Text(stringResource(R.string.screenshot_block_label)) },
                    supportingContent = { Text("Prevent screenshots inside chat & call screens") },
                    trailingContent = {
                        Switch(
                            checked = preferences.screenshotBlock,
                            onCheckedChange = onSetScreenshotBlock,
                            modifier = Modifier.testTag("privacy_screenshot_switch")
                        )
                    }
                )
            }
        }
    }

    audienceDialogTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { audienceDialogTitle = null },
            title = { Text(title) },
            text = {
                Column {
                    PrivacyAudience.entries.forEach { option ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    audienceOnPick(option)
                                    audienceDialogTitle = null
                                }
                        ) {
                            RadioButton(selected = audienceCurrent == option, onClick = {
                                audienceOnPick(option)
                                audienceDialogTitle = null
                            })
                            Text(option.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { audienceDialogTitle = null }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }

    if (showPinSetupDialog) {
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text("Set 4-digit App Lock PIN") },
            text = {
                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = { pinDraft = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("4-digit PIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = pinDraft.length == 4,
                    onClick = {
                        onSetAppLock(true, pinDraft, preferences.appLockTimeoutMin)
                        showPinSetupDialog = false
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun PrivacyAudienceRow(label: String, audience: PrivacyAudience, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = { Text(audience.name.lowercase().replaceFirstChar { it.uppercase() }) },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onUpdateNotifications: (
        messages: Boolean?,
        groups: Boolean?,
        calls: Boolean?,
        lockPreview: Boolean?,
        sound: Boolean?,
        vibrate: Boolean?,
        quietHours: Boolean?
    ) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.notifications_title), color = ext.onTopBar) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            ListItem(
                headlineContent = { Text("Direct messages") },
                trailingContent = {
                    Switch(checked = preferences.notifMessages, onCheckedChange = { onUpdateNotifications(it, null, null, null, null, null, null) })
                }
            )
            ListItem(
                headlineContent = { Text("Group messages") },
                trailingContent = {
                    Switch(checked = preferences.notifGroups, onCheckedChange = { onUpdateNotifications(null, it, null, null, null, null, null) })
                }
            )
            ListItem(
                headlineContent = { Text("Incoming calls") },
                trailingContent = {
                    Switch(checked = preferences.notifCalls, onCheckedChange = { onUpdateNotifications(null, null, it, null, null, null, null) })
                }
            )
            ListItem(
                headlineContent = { Text("Lock-screen message previews") },
                trailingContent = {
                    Switch(checked = preferences.notifLockPreview, onCheckedChange = { onUpdateNotifications(null, null, null, it, null, null, null) })
                }
            )
            ListItem(
                headlineContent = { Text("Sound") },
                trailingContent = {
                    Switch(checked = preferences.notifSound, onCheckedChange = { onUpdateNotifications(null, null, null, null, it, null, null) })
                }
            )
            ListItem(
                headlineContent = { Text("Vibration") },
                trailingContent = {
                    Switch(checked = preferences.notifVibrate, onCheckedChange = { onUpdateNotifications(null, null, null, null, null, it, null) })
                }
            )
            ListItem(
                headlineContent = { Text("Quiet hours (11:00 PM – 7:00 AM)") },
                trailingContent = {
                    Switch(checked = preferences.quietHoursEnabled, onCheckedChange = { onUpdateNotifications(null, null, null, null, null, null, it) })
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageAndDataScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onSetDataSettings: (dataSaver: Boolean, wifiOnly: Boolean) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var cacheSize by remember { mutableLongStateOf(MediaUtils.cacheSizeBytes(context)) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("storage_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.storage_title), color = ext.onTopBar) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            ListItem(
                headlineContent = { Text("Use less data for calls") },
                supportingContent = { Text("Caps video quality and lowers audio bitrate on cellular") },
                trailingContent = {
                    Switch(
                        checked = preferences.dataSaver,
                        onCheckedChange = { onSetDataSettings(it, preferences.autoDownloadWifiOnly) }
                    )
                }
            )
            ListItem(
                headlineContent = { Text("Auto-download media on Wi-Fi only") },
                trailingContent = {
                    Switch(
                        checked = preferences.autoDownloadWifiOnly,
                        onCheckedChange = { onSetDataSettings(preferences.dataSaver, it) }
                    )
                }
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Estimated monthly call data") },
                trailingContent = { Text(FormatUtils.formatBytes(preferences.estimatedMonthlyCallBytes, preferences.banglaDigits)) }
            )
            ListItem(
                headlineContent = { Text("Estimated monthly media shared") },
                trailingContent = { Text(FormatUtils.formatBytes(preferences.estimatedMonthlyMediaBytes, preferences.banglaDigits)) }
            )
            ListItem(
                headlineContent = { Text("App media cache") },
                supportingContent = { Text(FormatUtils.formatBytes(cacheSize, preferences.banglaDigits)) },
                trailingContent = {
                    OutlinedButton(onClick = {
                        MediaUtils.clearAppCache(context)
                        cacheSize = MediaUtils.cacheSizeBytes(context)
                        scope.launch { snackbarHostState.showSnackbar("Cache cleared") }
                    }) {
                        Icon(Icons.Filled.CleaningServices, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear")
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAccent: (AccentPreset) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetBanglaDigits: (Boolean) -> Unit,
    onSetFontSize: (FontSizePreset) -> Unit,
    onSetWallpaper: (WallpaperMode, String?) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetHaptic: (Boolean) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val picked = withContext(Dispatchers.IO) {
                    MediaUtils.inspectAndCompressImage(context, uri)
                }
                if (picked != null) onSetWallpaper(WallpaperMode.CUSTOM_URI, picked.uriString)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("appearance_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.appearance_title), color = ext.onTopBar) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(stringResource(R.string.language_label), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = preferences.language == AppLanguage.ENGLISH,
                    onClick = { onSetLanguage(AppLanguage.ENGLISH) },
                    label = { Text(stringResource(R.string.language_english)) },
                    modifier = Modifier.testTag("lang_chip_en")
                )
                FilterChip(
                    selected = preferences.language == AppLanguage.BANGLA,
                    onClick = { onSetLanguage(AppLanguage.BANGLA) },
                    label = { Text(stringResource(R.string.language_bangla)) },
                    modifier = Modifier.testTag("lang_chip_bn")
                )
            }
            if (preferences.language == AppLanguage.BANGLA) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Use Bangla numerals (০১২৩)", modifier = Modifier.weight(1f))
                    Switch(checked = preferences.banglaDigits, onCheckedChange = onSetBanglaDigits)
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.theme_label), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = preferences.themeMode == AppThemeMode.SYSTEM,
                    onClick = { onSetThemeMode(AppThemeMode.SYSTEM) },
                    label = { Text(stringResource(R.string.theme_system)) }
                )
                FilterChip(
                    selected = preferences.themeMode == AppThemeMode.LIGHT,
                    onClick = { onSetThemeMode(AppThemeMode.LIGHT) },
                    label = { Text(stringResource(R.string.theme_light)) }
                )
                FilterChip(
                    selected = preferences.themeMode == AppThemeMode.DARK,
                    onClick = { onSetThemeMode(AppThemeMode.DARK) },
                    label = { Text(stringResource(R.string.theme_dark)) }
                )
            }

            Text(stringResource(R.string.theme_color_label), style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(AccentPreset.entries) { preset ->
                    val selected = preferences.accentPreset == preset
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(preset.primaryColor)
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else preset.primaryColor,
                                shape = CircleShape
                            )
                            .clickable { onSetAccent(preset) }
                    ) {
                        if (selected) Icon(Icons.Filled.Check, contentDescription = preset.key, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }

            Text(stringResource(R.string.font_size_label), style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FontSizePreset.entries) { preset ->
                    FilterChip(
                        selected = preferences.fontSizePreset == preset,
                        onClick = { onSetFontSize(preset) },
                        label = { Text(preset.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Text(stringResource(R.string.wallpaper_label), style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = preferences.wallpaperMode == WallpaperMode.PATTERN,
                        onClick = { onSetWallpaper(WallpaperMode.PATTERN, null) },
                        label = { Text("Doodle pattern") }
                    )
                }
                item {
                    FilterChip(
                        selected = preferences.wallpaperMode == WallpaperMode.SOLID_SAND,
                        onClick = { onSetWallpaper(WallpaperMode.SOLID_SAND, null) },
                        label = { Text("Warm sand") }
                    )
                }
                item {
                    FilterChip(
                        selected = preferences.wallpaperMode == WallpaperMode.SOLID_TEAL,
                        onClick = { onSetWallpaper(WallpaperMode.SOLID_TEAL, null) },
                        label = { Text("Soft teal") }
                    )
                }
                item {
                    FilterChip(
                        selected = preferences.wallpaperMode == WallpaperMode.CUSTOM_URI,
                        onClick = { wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        label = { Text("Custom photo") }
                    )
                }
            }

            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Reduced motion", modifier = Modifier.weight(1f))
                Switch(checked = preferences.reducedMotion, onCheckedChange = onSetReducedMotion)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Haptic feedback", modifier = Modifier.weight(1f))
                Switch(checked = preferences.hapticFeedback, onCheckedChange = onSetHaptic)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedUsersScreen(
    currentUser: UserAccount,
    directoryUsers: List<UserDirectoryEntry>,
    onBack: () -> Unit,
    onUnblock: (String) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val directoryByUid = remember(directoryUsers) { directoryUsers.associateBy { it.uid } }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("blocked_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.blocked_users_title), color = ext.onTopBar) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        if (currentUser.blocked.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                EmptyStateCard(title = "No blocked users", body = "Blocked contacts cannot send you messages or start calls.", showIllustration = false)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                items(currentUser.blocked, key = { it }) { blockedUid ->
                    val peer = directoryByUid[blockedUid]
                    ListItem(
                        headlineContent = { Text(peer?.name ?: blockedUid.take(14)) },
                        leadingContent = { UserAvatar(name = peer?.name ?: "U", photoUrl = peer?.photoUrl, size = 40.dp) },
                        trailingContent = {
                            OutlinedButton(onClick = { onUnblock(blockedUid) }) {
                                Text("Unblock")
                            }
                        }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpAndFeedbackScreen(
    onBack: () -> Unit,
    onSubmitFeedback: (category: String, message: String, (Result<Unit>) -> Unit) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var category by remember { mutableStateOf("Bug report") }
    var message by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("help_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.help_feedback_title), color = ext.onTopBar) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SaFFAtChAt Help", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "• Data is encrypted in transit (HTTPS/TLS) and stored securely in Firestore.\n" +
                            "• Use Settings -> Privacy to manage App Lock, read receipts, and screenshot blocking.\n" +
                            "• Calls support up to 8 participants with quick audio output switching.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Text("Send feedback", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Bug report", "Feature request", "Other").forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                }
            }
            OutlinedTextField(
                value = message,
                onValueChange = { message = it.take(1000) },
                label = { Text("Describe your feedback") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("help_feedback_input")
            )
            Button(
                enabled = !isSending && message.trim().length >= 5,
                onClick = {
                    isSending = true
                    onSubmitFeedback(category, message.trim()) { res ->
                        isSending = false
                        if (res.isSuccess) {
                            message = ""
                            scope.launch { snackbarHostState.showSnackbar("Feedback sent. Thank you!") }
                        } else {
                            scope.launch { snackbarHostState.showSnackbar("Unable to send feedback") }
                        }
                    }
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("help_feedback_submit")
            ) {
                Text("Submit feedback")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteAccountScreen(
    onBack: () -> Unit,
    onConfirmDelete: ((Result<Unit>) -> Unit) -> Unit
) {
    val ext = LocalSaFFAtColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmText by remember { mutableStateOf("") }
    var isDeleting by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("delete_account_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ext.onTopBar)
                    }
                },
                title = { Text(stringResource(R.string.delete_account_title), color = ext.onTopBar) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ext.topBarContainer)
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp)
        ) {
            Text(
                text = "Deleting your account permanently removes your profile, public directory entry, and personal call logs, and signs you out.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = confirmText,
                onValueChange = { confirmText = it },
                label = { Text(stringResource(R.string.delete_account_confirm_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("delete_account_confirm_input")
            )
            Button(
                enabled = confirmText.trim() == "DELETE" && !isDeleting,
                onClick = {
                    isDeleting = true
                    onConfirmDelete { res ->
                        isDeleting = false
                        if (res.isFailure) {
                            scope.launch {
                                snackbarHostState.showSnackbar(res.exceptionOrNull()?.message ?: "Please re-authenticate and try again")
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_account_confirm_button")
            ) {
                Text(stringResource(R.string.delete_account_title))
            }
        }
    }
}
