package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.automation.AutomationState
import com.example.automation.TouchAiAccessibilityService
import com.example.data.local.AuditLogEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.FavoriteEntity
import com.example.data.prefs.AssistantSettings
import com.example.device.CameraPrivacyMonitor
import com.example.device.CameraPrivacyStatus
import com.example.device.TouchAiNotificationListenerService
import com.example.i18n.LocalizedStrings
import com.example.ui.components.CosmicBackground
import com.example.ui.components.OrbState
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TouchAiOrb
import com.example.ui.navigation.Routes
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ProGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import com.example.voice.BackgroundServiceState
import com.google.firebase.auth.FirebaseUser

@Composable
fun HistoryScreen(
    strings: LocalizedStrings,
    conversations: List<ConversationEntity>,
    onOpenConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    saveConversationArchive: Boolean = true,
    onToggleSaveArchive: (Boolean) -> Unit = {},
    onClearAllConversations: () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val filtered = remember(conversations, searchQuery) {
        conversations.filter {
            searchQuery.isBlank() ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.lastMessagePreview.contains(searchQuery, ignoreCase = true)
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (onBack != null) {
                SubScreenTopBar(
                    title = strings.navHistory,
                    backDescription = strings.backLabel,
                    onBack = onBack,
                    actions = {
                        if (conversations.isNotEmpty()) {
                            IconButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.testTag("clear_all_history_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Clear all history", tint = ErrorCrimson)
                            }
                        }
                    }
                )
            } else {
                Text(
                    text = strings.navHistory,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextWhite,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 46.dp, bottom = 10.dp)
                )
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceCardTop.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Save Conversation History", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                            Text(
                                text = if (saveConversationArchive) "Conversations are saved locally (and synced if signed in)." else "Ephemeral mode: new chats are not archived.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Switch(
                            checked = saveConversationArchive,
                            onCheckedChange = onToggleSaveArchive,
                            modifier = Modifier.testTag("history_archive_toggle")
                        )
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search conversation history") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            text = strings.emptyHistory,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                }
                items(filtered, key = { it.id }) { conv ->
                    Surface(
                        onClick = { onOpenConversation(conv.id) },
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(conv.title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = conv.lastMessagePreview.ifBlank { "${conv.messageCount} messages • ${conv.providerUsed}" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                    maxLines = 2
                                )
                                Text(
                                    text = "${conv.providerUsed} • ${conv.languageCode.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow
                                )
                            }
                            IconButton(onClick = { onDeleteConversation(conv.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.deleteLabel, tint = ErrorCrimson)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Conversation History?") },
            text = { Text("This deletes all archived conversations on this device (and from cloud sync if enabled). Saved Books and Memory Center stay intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllConversations()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(strings.deleteLabel, color = TextWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(strings.cancelAction) }
            }
        )
    }
}

@Composable
fun FavoritesScreen(
    strings: LocalizedStrings,
    favorites: List<FavoriteEntity>,
    onRunCommand: (String) -> Unit,
    onAddCommand: (String, String) -> Unit,
    onDeleteFavorite: (String) -> Unit
) {
    var titleDraft by remember { mutableStateOf("") }
    var commandDraft by remember { mutableStateOf("") }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = strings.navFavorites,
                style = MaterialTheme.typography.headlineMedium,
                color = TextWhite,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 46.dp, bottom = 10.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Save Quick Command", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            OutlinedTextField(
                                value = titleDraft,
                                onValueChange = { titleDraft = it },
                                label = { Text("Label (e.g. Morning Briefing)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = commandDraft,
                                onValueChange = { commandDraft = it },
                                label = { Text("Command or Prompt") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onAddCommand(titleDraft, commandDraft)
                                    titleDraft = ""
                                    commandDraft = ""
                                },
                                enabled = commandDraft.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save Command")
                            }
                        }
                    }
                }

                if (favorites.isEmpty()) {
                    item {
                        Text(strings.emptyFavorites, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    }
                }

                items(favorites, key = { it.id }) { fav ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardBottom,
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = ProGold)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${fav.kind} • ${fav.title}", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Text(fav.content, style = MaterialTheme.typography.bodyMedium, color = TextMuted, maxLines = 3)
                            }
                            if (fav.kind == "COMMAND") {
                                IconButton(onClick = { onRunCommand(fav.commandAction ?: fav.content) }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Run command", tint = ElectricBlue)
                                }
                            }
                            IconButton(onClick = { onDeleteFavorite(fav.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.deleteLabel, tint = ErrorCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class SettingsCategoryEntry(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val route: String,
    val testTag: String
)

private data class SettingsSectionGroup(
    val header: String,
    val items: List<SettingsCategoryEntry>
)

@Composable
fun SettingsHubScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    currentUser: FirebaseUser?,
    onNavigate: (String) -> Unit,
    onRelaunchOnboarding: (() -> Unit)? = null
) {
    val sectionGroups = listOf(
        SettingsSectionGroup(
            header = "A. Account",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.accountTitle,
                    subtitle = if (currentUser != null) "${currentUser.email ?: "Google Signed In"} • ${settings.touchAiId}" else "${strings.localModeActive} • ${settings.touchAiId}",
                    icon = Icons.Default.AccountCircle,
                    route = Routes.ACCOUNT,
                    testTag = "settings_${Routes.ACCOUNT}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "B. AI & Providers",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.aiProvidersTitle,
                    subtitle = "${settings.providerMode.label} • Gemini, BYOK, Fallback & Online Search",
                    icon = Icons.Default.SmartToy,
                    route = Routes.PROVIDERS,
                    testTag = "settings_${Routes.PROVIDERS}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "C. Language & Voice",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.languageSettingsTitle,
                    subtitle = "App: ${settings.appLanguage.nativeName} • Conversation: ${settings.conversationLanguage.label}",
                    icon = Icons.Default.Language,
                    route = Routes.LANGUAGE,
                    testTag = "settings_${Routes.LANGUAGE}"
                ),
                SettingsCategoryEntry(
                    title = strings.voiceStudioTitle,
                    subtitle = "${settings.voiceEngineType.label} • Speed ${String.format("%.1fx", settings.voiceSpeed)} • Pitch ${String.format("%.1fx", settings.voicePitch)}",
                    icon = Icons.Default.RecordVoiceOver,
                    route = Routes.VOICE_STUDIO,
                    testTag = "settings_${Routes.VOICE_STUDIO}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "D. Background Assistant",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.backgroundAssistantTitle,
                    subtitle = "Wake \"${settings.wakeWordPhrase}\" • ${if (settings.backgroundAssistantEnabled) "Background On" else "Background Off"} • ${settings.idleTimeoutSeconds}s timeout",
                    icon = Icons.Default.GraphicEq,
                    route = Routes.BACKGROUND_ASSISTANT,
                    testTag = "settings_background_assistant"
                )
            )
        ),
        SettingsSectionGroup(
            header = "E. System, Lock Screen & Overlay",
            items = listOf(
                SettingsCategoryEntry(
                    title = "System, Lock Screen & Overlay",
                    subtitle = "Default Assistant, Lock-screen mode, Floating bubble & Battery",
                    icon = Icons.Default.Assistant,
                    route = Routes.SYSTEM_OVERLAY,
                    testTag = "settings_${Routes.SYSTEM_OVERLAY}"
                ),
                SettingsCategoryEntry(
                    title = strings.appearanceSettingsTitle,
                    subtitle = "Motion, Compact Dashboard & Quick shortcut",
                    icon = Icons.Default.Palette,
                    route = Routes.APPEARANCE,
                    testTag = "settings_${Routes.APPEARANCE}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "F. Notifications",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.notificationsSettingsTitle,
                    subtitle = if (settings.notificationsEnabled) "Alerts, Notification Briefing & Excluded apps" else "Disabled",
                    icon = Icons.Default.Notifications,
                    route = Routes.NOTIFICATIONS,
                    testTag = "settings_${Routes.NOTIFICATIONS}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "G. Device Control & Automation",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.deviceControlTitle,
                    subtitle = "Flashlight, Volume, Brightness, Dialer & Apps",
                    icon = Icons.Default.PhoneAndroid,
                    route = Routes.DEVICE_CONTROL,
                    testTag = "settings_${Routes.DEVICE_CONTROL}"
                ),
                SettingsCategoryEntry(
                    title = strings.automationSettingsTitle,
                    subtitle = "Accessibility, Routines, Planner & touch-to-cancel",
                    icon = Icons.Default.AccessibilityNew,
                    route = Routes.AUTOMATION,
                    testTag = "settings_${Routes.AUTOMATION}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "H. Memory & Saved Books",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.memoryCenterTitle,
                    subtitle = "Memory Center, JSON Export & ${if (currentUser != null && settings.cloudSyncEnabled) "Cloud Synced" else "Local Room"}",
                    icon = Icons.Default.Memory,
                    route = Routes.MEMORY,
                    testTag = "settings_${Routes.MEMORY}"
                ),
                SettingsCategoryEntry(
                    title = strings.navSavedBooks,
                    subtitle = "Custom notebooks & quick voice-saved commands",
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    route = Routes.SAVED_BOOKS,
                    testTag = "settings_${Routes.SAVED_BOOKS}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "I. Privacy & Security",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.privacySettingsTitle,
                    subtitle = "Live Privacy Dashboard, AI Filter, Biometric & Camera lock",
                    icon = Icons.Default.PrivacyTip,
                    route = Routes.PRIVACY,
                    testTag = "settings_${Routes.PRIVACY}"
                ),
                SettingsCategoryEntry(
                    title = strings.permissionCenterTitle,
                    subtitle = "Microphone, Notifications, Accessibility & Overlay",
                    icon = Icons.Default.VerifiedUser,
                    route = Routes.PERMISSIONS,
                    testTag = "settings_${Routes.PERMISSIONS}"
                ),
                SettingsCategoryEntry(
                    title = strings.securityCenterTitle,
                    subtitle = "Non-destructive protection & Security Audit Logs",
                    icon = Icons.Default.Security,
                    route = Routes.SECURITY,
                    testTag = "settings_${Routes.SECURITY}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "J. Usage & Ads",
            items = listOf(
                SettingsCategoryEntry(
                    title = "Usage & Ads",
                    subtitle = "Local counts • Analytics ${if (settings.anonymousUsageStatsEnabled) "On" else "Off (Default)"} • Ads Disabled",
                    icon = Icons.Default.Analytics,
                    route = Routes.USAGE_AND_ADS,
                    testTag = "settings_${Routes.USAGE_AND_ADS}"
                )
            )
        ),
        SettingsSectionGroup(
            header = "K. About Touch AI",
            items = listOf(
                SettingsCategoryEntry(
                    title = strings.aboutTitle,
                    subtitle = "Version ${com.example.BuildConfig.VERSION_NAME} • Privacy Policy, Terms & Transparency",
                    icon = Icons.Default.Info,
                    route = Routes.ABOUT,
                    testTag = "settings_${Routes.ABOUT}"
                )
            )
        )
    )

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = strings.navSettings,
                style = MaterialTheme.typography.headlineMedium,
                color = TextWhite,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .testTag("settings_lazy_list")
            ) {
                sectionGroups.forEach { group ->
                    item(key = "header_${group.header}") {
                        Text(
                            text = group.header,
                            style = MaterialTheme.typography.labelLarge,
                            color = CyanGlow,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }
                    items(group.items, key = { it.testTag }) { item ->
                        Surface(
                            onClick = { onNavigate(item.route) },
                            shape = RoundedCornerShape(18.dp),
                            color = SurfaceCardTop.copy(alpha = 0.88f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth().testTag(item.testTag)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(item.icon, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(22.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                    Spacer(Modifier.height(2.dp))
                                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                if (onRelaunchOnboarding != null) {
                    item(key = "relaunch_onboarding") {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onRelaunchOnboarding,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("relaunch_onboarding_button")
                        ) {
                            Text("Re-run Setup Wizard (Onboarding)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountAndTouchIdScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    currentUser: FirebaseUser?,
    isBusy: Boolean,
    statusMessage: String?,
    onBack: () -> Unit,
    onSignInClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onSignOutAndStopClick: () -> Unit,
    onOpenOsSettings: () -> Unit
) {
    val context = LocalContext.current
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.accountTitle,
                backDescription = strings.backLabel,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceCardTop.copy(alpha = 0.9f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(34.dp))
                            Column {
                                Text(
                                    text = currentUser?.displayName ?: settings.preferredName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextWhite
                                )
                                Text(
                                    text = currentUser?.email ?: strings.localModeActive,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Touch AI UID: ${settings.touchAiId}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricBlue,
                                    modifier = Modifier.testTag("touch_ai_uid_text")
                                )
                                Text(
                                    text = "Unique identity tag (never contains secret tokens or passwords).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Touch AI UID", settings.touchAiId))
                                    copiedNotice = "Copied Touch AI UID (${settings.touchAiId}) to clipboard."
                                },
                                modifier = Modifier.height(48.dp).testTag("copy_uid_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy UID", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy UID")
                            }
                        }
                        if (currentUser != null) {
                            Text(
                                text = "Firebase UID: ${currentUser.uid}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }

                val bannerText = copiedNotice ?: statusMessage
                if (!bannerText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCardBottom,
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().testTag("account_status_banner")
                    ) {
                        Text(bannerText, style = MaterialTheme.typography.bodyMedium, color = CyanGlow, modifier = Modifier.padding(12.dp))
                    }
                }

                if (currentUser == null) {
                    Button(
                        onClick = onSignInClick,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("google_signin_button")
                    ) {
                        if (isBusy) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        else Text(strings.signInWithGoogle)
                    }
                    Text(
                        text = "Optional: You can use Touch AI Assistant fully in Local-Only Mode without signing in. Signing in with Google backs up your user-approved Memory, Preferences, and Conversation History.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                } else {
                    Button(
                        onClick = onSyncNowClick,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sync_now_button")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sync Memory & Preferences Now")
                    }

                    Button(
                        onClick = onSignOutAndStopClick,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_stop_button")
                    ) {
                        Text(strings.signOutAndStop, color = TextWhite)
                    }

                    Text(
                        text = "Signing out stops active mic listening, stops screen automation, cancels active tasks, and clears auth tokens while preserving your local data. System permissions can be reviewed in Android Settings:",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    OutlinedButton(
                        onClick = onOpenOsSettings,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Review Android System Permissions")
                    }
                }
            }
        }
    }
}

@Composable
fun PrivacySettingsScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    isMicActive: Boolean = false,
    isOnline: Boolean = false,
    isSignedIn: Boolean = false,
    bgServiceState: BackgroundServiceState = BackgroundServiceState(),
    automationState: AutomationState = AutomationState(),
    cameraPrivacyState: CameraPrivacyStatus = CameraPrivacyStatus(),
    capturedNotificationCount: Int = 0,
    auditLogs: List<AuditLogEntity> = emptyList(),
    onBack: () -> Unit,
    onUpdatePrivacy: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onOpenSecurityCenter: (() -> Unit)? = null,
    onUpdateSaveConversationArchive: (Boolean) -> Unit = {},
    onUpdateAnonymousUsageStats: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    var privacyFilter by remember(settings.privacyFilterEnabled) { mutableStateOf(settings.privacyFilterEnabled) }
    var cloudSync by remember(settings.cloudSyncEnabled) { mutableStateOf(settings.cloudSyncEnabled) }
    var biometricGate by remember(settings.biometricSensitiveGate) { mutableStateOf(settings.biometricSensitiveGate) }
    var automationConsent by remember(settings.automationScreenContextConsent) { mutableStateOf(settings.automationScreenContextConsent) }
    var saveArchive by remember(settings.saveConversationArchive) { mutableStateOf(settings.saveConversationArchive) }
    var anonymousStats by remember(settings.anonymousUsageStatsEnabled) { mutableStateOf(settings.anonymousUsageStatsEnabled) }

    val accessibilityEnabled = remember(automationState.serviceConnected) {
        TouchAiAccessibilityService.isServiceEnabled(context)
    }
    val listenerEnabled = remember(capturedNotificationCount) {
        TouchAiNotificationListenerService.hasListenerPermission(context)
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.privacySettingsTitle,
                backDescription = strings.backLabel,
                onBack = onBack
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Privacy Activity Dashboard
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCardTop.copy(alpha = 0.92f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("privacy_live_dashboard_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Live Privacy Dashboard", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                        PrivacyStatusLine("Microphone", if (isMicActive) "ACTIVE (Listening)" else "Idle / Off", isMicActive)
                        PrivacyStatusLine("Background Service", if (bgServiceState.serviceRunning) "${bgServiceState.status.name}" else "Stopped", bgServiceState.serviceRunning)
                        PrivacyStatusLine("Camera", if (cameraPrivacyState.isCameraActive) "ACTIVE (${cameraPrivacyState.activeReason})" else "Off (Privacy Lock)", cameraPrivacyState.isCameraActive)
                        PrivacyStatusLine("Accessibility", if (automationState.isAutomationRunning) "Automation Active" else if (accessibilityEnabled) "Enabled (Idle)" else "Disabled", accessibilityEnabled)
                        PrivacyStatusLine("Notification Access", if (listenerEnabled) "Enabled ($capturedNotificationCount in RAM only)" else "Disabled ($capturedNotificationCount in RAM)", listenerEnabled)
                        PrivacyStatusLine("AI Mode & Network", "${settings.providerMode.label} • ${if (isOnline) "Online" else "Offline"}", isOnline)
                        PrivacyStatusLine("Cloud Sync", if (isSignedIn && cloudSync) "Active (User-scoped Firestore)" else "Local-Only Mode", isSignedIn && cloudSync)
                        PrivacyStatusLine("Local Storage", "Room DB + Android Keystore (AES-256-GCM)", false)
                        if (auditLogs.isNotEmpty()) {
                            Text(
                                text = "Recent Audit Event: ${auditLogs.first().eventType} — ${auditLogs.first().detail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber,
                                maxLines = 2
                            )
                        }
                    }
                }

                PrivacyToggleRow(
                    title = "AI Privacy Filter for External Providers",
                    subtitle = "Strips personal Memory Center entries & detected secrets before calling custom BYOK APIs.",
                    checked = privacyFilter,
                    onCheckedChange = {
                        privacyFilter = it
                        onUpdatePrivacy(privacyFilter, cloudSync, biometricGate, automationConsent)
                    }
                )
                PrivacyToggleRow(
                    title = "Cloud Synchronization (When Signed In)",
                    subtitle = "Syncs user-approved Memory, Saved Books, Preferences, and History to your isolated Touch AI account.",
                    checked = cloudSync,
                    onCheckedChange = {
                        cloudSync = it
                        onUpdatePrivacy(privacyFilter, cloudSync, biometricGate, automationConsent)
                    }
                )
                PrivacyToggleRow(
                    title = "Save Conversation History Archive",
                    subtitle = "When off, conversations run ephemerally without saving chat logs to History or Cloud.",
                    checked = saveArchive,
                    onCheckedChange = {
                        saveArchive = it
                        onUpdateSaveConversationArchive(it)
                    }
                )
                PrivacyToggleRow(
                    title = "Biometric Gate for Sensitive Actions",
                    subtitle = "Requires Android biometric or device credential confirmation for sensitive actions.",
                    checked = biometricGate,
                    onCheckedChange = {
                        biometricGate = it
                        onUpdatePrivacy(privacyFilter, cloudSync, biometricGate, automationConsent)
                    }
                )
                PrivacyToggleRow(
                    title = "Screen Context Consent for Automation",
                    subtitle = "Allows reading visible screen text strictly during user-requested accessibility workflows.",
                    checked = automationConsent,
                    onCheckedChange = {
                        automationConsent = it
                        onUpdatePrivacy(privacyFilter, cloudSync, biometricGate, automationConsent)
                    }
                )
                PrivacyToggleRow(
                    title = "Anonymous Usage Statistics (Default OFF)",
                    subtitle = "Optional aggregate feature reliability counters only. Disabled by default; never collects prompts, notifications, or personal files.",
                    checked = anonymousStats,
                    testTag = "anonymous_stats_toggle",
                    onCheckedChange = {
                        anonymousStats = it
                        onUpdateAnonymousUsageStats(it)
                    }
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCardTop.copy(alpha = 0.9f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("ads_transparency_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Ads & Ad-Free Pass Transparency", style = MaterialTheme.typography.titleMedium, color = SuccessGreen)
                        Text(
                            text = "No advertising SDKs or third-party ad networks are included in Touch AI. Ads are completely disabled, and Touch AI does not offer or charge for any fake 'Ad-Free Pass' subscription.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCardTop.copy(alpha = 0.9f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CyanGlow.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("privacy_transparency_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Data & Provider Transparency", style = MaterialTheme.typography.titleMedium, color = CyanGlow)
                        Text(
                            text = "• Local-Only Features: Offline calculator, time/date, device controls (flashlight, volume, battery, app launch), Routines, Daily Planner, Saved Books, and local Memory Center work without cloud calls.\n" +
                                "• Cloud AI Features: Open-ended reasoning, photo analysis, and live web summarization use your selected enabled provider (Firebase Gemini or configured BYOK provider).\n" +
                                "• Sent to Providers: Your current prompt, recent chat context, and (when Privacy Filter allows) Memory Center items. Notifications & screen labels are NEVER sent externally unless you confirm.\n" +
                                "• Stored Locally: Preferences, Android Keystore-encrypted API keys, Routines, Planner Tasks, Saved Books, Memories, and optional History in Room & DataStore.\n" +
                                "• Synchronized (Optional): Only when signed into Google and Cloud Sync is enabled. Secret API keys and notifications never upload to Firestore.\n" +
                                "• Disable Sync Anytime: Switch off Cloud Synchronization above or tap Sign Out & Stop in Account Settings while keeping all local data intact.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }

                if (onOpenSecurityCenter != null) {
                    OutlinedButton(
                        onClick = onOpenSecurityCenter,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = CyanGlow)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.securityCenterTitle)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyStatusLine(label: String, value: String, activeHighlight: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = TextWhite)
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = if (activeHighlight) CyanGlow else TextMuted
        )
    }
}

@Composable
private fun PrivacyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.88f),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
            )
        }
    }
}

@Composable
fun AboutTouchAiScreen(
    strings: LocalizedStrings,
    onBack: () -> Unit
) {
    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.aboutTitle,
                backDescription = strings.backLabel,
                onBack = onBack
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TouchAiOrb(state = OrbState.IDLE, size = 140.dp)
                Text("${strings.appTitlePrefix} ${strings.appTitleSuffix}", style = MaterialTheme.typography.headlineMedium, color = TextWhite)
                Text(
                    text = "Version ${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE}) • Native Kotlin & Jetpack Compose",
                    style = MaterialTheme.typography.labelLarge,
                    color = CyanGlow,
                    modifier = Modifier.testTag("about_version_text")
                )
                Text(
                    text = "Package: ${com.example.BuildConfig.APPLICATION_ID}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Built with Transparency & Safety", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        Text(
                            text = "• Primary AI: Firebase AI Logic (Gemini 4 Hydrogen + Gemini 3.5 Flash Lite failover) with optional BYOK OpenAI/Anthropic-compatible support.\n" +
                                "• Local-First Persistence: Room + DataStore + Android Keystore encryption, with optional Google Sign-In & Firestore Cloud Sync.\n" +
                                "• Non-Destructive Data Protection: Permanently blocks file, photo, video, message, and app-data deletion.\n" +
                                "• Camera Privacy Lock: Camera is off by default and opens only inside visible CameraX tasks.\n" +
                                "• Android Boundaries: Respects lock screen, background microphone limits, Accessibility touch-to-cancel, and cellular call independence.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("about_privacy_terms_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Privacy Policy, Terms & Support", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                        Text(
                            text = "• Privacy Policy: Personal data stays on-device in Room/DataStore unless you sign in and enable Cloud Sync. API keys are AES-256-GCM encrypted in Android Keystore and never uploaded to Firestore or logged.\n" +
                                "• Terms of Use: Voice, Accessibility, Notification Briefing, and Floating Overlay require explicit permission. Touch AI never impersonates system dialogs, sends SMS silently, or sells ads/subscriptions.\n" +
                                "• Developer & Support: Touch AI Assistant Project (lovezone7ss-crypto/touch-assistant-).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CameraTaskAssistantScreen(
    strings: LocalizedStrings,
    onBack: () -> Unit,
    onAnalyzeCapturedPhoto: (Bitmap, String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var sessionRequested by remember { mutableStateOf(true) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var statusText by remember {
        mutableStateOf(
            if (hasPermission) "Visible CameraX session active. Tap Stop Camera anytime."
            else "Camera is inactive until you grant permission for this explicit task."
        )
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    fun stopCameraSession(reason: String) {
        sessionRequested = false
        imageCapture = null
        try {
            ProcessCameraProvider.getInstance(context).get().unbindAll()
        } catch (_: Exception) {
        }
        CameraPrivacyMonitor.markCameraStopped(reason)
        statusText = reason
    }

    val camLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            sessionRequested = true
            CameraPrivacyMonitor.markCameraStarted("Visible CameraX photo task")
            statusText = "Visible CameraX session active. Tap Capture or Stop Camera anytime."
        } else {
            CameraPrivacyMonitor.markCameraStopped("Camera permission denied")
            statusText = "Camera permission denied. Camera remains disabled."
        }
    }

    DisposableEffect(Unit) {
        if (hasPermission && sessionRequested) {
            CameraPrivacyMonitor.markCameraStarted("Visible CameraX photo task")
        }
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
            CameraPrivacyMonitor.markCameraStopped("Camera screen closed")
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.cameraTaskPrompt,
                backDescription = strings.backLabel,
                onBack = {
                    stopCameraSession("Camera stopped on back navigation")
                    onBack()
                },
                actions = {
                    if (hasPermission && sessionRequested) {
                        IconButton(onClick = { useFrontCamera = !useFrontCamera }) {
                            Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Switch camera", tint = TextWhite)
                        }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeonPink.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (hasPermission && sessionRequested) {
                            "LIVE CAMERA SESSION ACTIVE — Stops immediately on Stop Camera or leaving this screen."
                        } else {
                            "Camera Privacy Lock: Camera is currently OFF."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasPermission && sessionRequested) WarningAmber else CyanGlow,
                        modifier = Modifier.padding(12.dp).testTag("camera_privacy_banner")
                    )
                }

                if (!hasPermission) {
                    Spacer(Modifier.height(24.dp))
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = NeonPink, modifier = Modifier.size(64.dp))
                    Text(statusText, style = MaterialTheme.typography.bodyLarge, color = TextWhite)
                    Button(
                        onClick = { camLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("grant_camera_task_button")
                    ) {
                        Text("Allow Camera for This Photo Task")
                    }
                } else if (!sessionRequested) {
                    Spacer(Modifier.height(24.dp))
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = TextMuted, modifier = Modifier.size(64.dp))
                    Text(statusText, style = MaterialTheme.typography.bodyLarge, color = TextWhite, modifier = Modifier.testTag("camera_stopped_text"))
                    Button(
                        onClick = {
                            sessionRequested = true
                            CameraPrivacyMonitor.markCameraStarted("Visible CameraX photo task")
                            statusText = "Visible CameraX session active. Tap Capture or Stop Camera anytime."
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("restart_camera_button")
                    ) {
                        Text("Re-open Camera Session")
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                    ) {
                        AndroidView(
                            factory = { ctx -> PreviewView(ctx) },
                            update = { previewView ->
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                cameraProviderFuture.addListener({
                                    try {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val capture = ImageCapture.Builder().build()
                                        imageCapture = capture
                                        val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                                        provider.unbindAll()
                                        provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                                    } catch (e: Exception) {
                                        statusText = "Camera preview unavailable: ${e.localizedMessage}"
                                    }
                                }, ContextCompat.getMainExecutor(context))
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Text(statusText, style = MaterialTheme.typography.labelSmall, color = TextMuted)

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { stopCameraSession("Camera stopped by user.") },
                            modifier = Modifier.height(52.dp).testTag("stop_camera_button")
                        ) {
                            Text("Stop Camera", color = ErrorCrimson)
                        }
                        Button(
                            onClick = {
                                val cap = imageCapture ?: return@Button
                                statusText = "Capturing frame..."
                                cap.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val bmp = imageProxyToBitmap(image)
                                            image.close()
                                            stopCameraSession("Captured & stopped camera.")
                                            if (bmp != null) {
                                                onAnalyzeCapturedPhoto(
                                                    bmp,
                                                    "Review this photo's camera angle, lighting, framing, and pose, and suggest quick improvements."
                                                )
                                            } else {
                                                statusText = "Could not decode captured image."
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            statusText = "Capture failed: ${exception.localizedMessage}"
                                        }
                                    }
                                )
                            },
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Capture & Analyze")
                        }
                    }
                }
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    return try {
        val bitmap = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees
        if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else bitmap
    } catch (_: Exception) {
        null
    }
}
