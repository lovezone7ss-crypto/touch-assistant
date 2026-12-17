package com.example.ui.screens

import android.Manifest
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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudSync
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
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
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
import com.example.data.local.ConversationEntity
import com.example.data.local.FavoriteEntity
import com.example.data.prefs.AssistantSettings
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
import com.google.firebase.auth.FirebaseUser

@Composable
fun HistoryScreen(
    strings: LocalizedStrings,
    conversations: List<ConversationEntity>,
    onOpenConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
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
                    onBack = onBack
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
                    .padding(horizontal = 16.dp)
            ) {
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

@Composable
fun SettingsHubScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    currentUser: FirebaseUser?,
    onNavigate: (String) -> Unit,
    onRelaunchOnboarding: (() -> Unit)? = null
) {
    val categories = listOf(
        SettingsCategoryEntry(
            title = strings.accountTitle,
            subtitle = if (currentUser != null) currentUser.email ?: "Google Signed In" else strings.localModeActive,
            icon = Icons.Default.AccountCircle,
            route = Routes.ACCOUNT,
            testTag = "settings_${Routes.ACCOUNT}"
        ),
        SettingsCategoryEntry(
            title = strings.aiProvidersTitle,
            subtitle = settings.providerMode.label,
            icon = Icons.Default.SmartToy,
            route = Routes.PROVIDERS,
            testTag = "settings_${Routes.PROVIDERS}"
        ),
        SettingsCategoryEntry(
            title = strings.voiceStudioTitle,
            subtitle = "${settings.appLanguage.nativeName} • ${settings.conversationLanguage.label} • ${String.format("%.1fx", settings.voiceSpeed)}",
            icon = Icons.Default.Language,
            route = Routes.LANGUAGE,
            testTag = "settings_${Routes.LANGUAGE}"
        ),
        SettingsCategoryEntry(
            title = strings.backgroundAssistantTitle,
            subtitle = "Wake \"${settings.wakeWordPhrase}\" • ${if (settings.backgroundAssistantEnabled) "Background On" else "Background Off"}",
            icon = Icons.Default.GraphicEq,
            route = Routes.BACKGROUND_ASSISTANT,
            testTag = "settings_background_assistant"
        ),
        SettingsCategoryEntry(
            title = strings.deviceControlTitle,
            subtitle = "Flashlight, Volume, Calls & Apps",
            icon = Icons.Default.PhoneAndroid,
            route = Routes.DEVICE_CONTROL,
            testTag = "settings_${Routes.DEVICE_CONTROL}"
        ),
        SettingsCategoryEntry(
            title = strings.automationSettingsTitle,
            subtitle = "Accessibility, touch-to-cancel & ${settings.idleTimeoutSeconds}s timeout",
            icon = Icons.Default.AccessibilityNew,
            route = Routes.AUTOMATION,
            testTag = "settings_${Routes.AUTOMATION}"
        ),
        SettingsCategoryEntry(
            title = strings.memoryAndBooksTitle,
            subtitle = "Memory Center, Saved Books & History",
            icon = Icons.Default.Memory,
            route = Routes.MEMORY,
            testTag = "settings_${Routes.MEMORY}"
        ),
        SettingsCategoryEntry(
            title = strings.permissionCenterTitle,
            subtitle = "Microphone, Notifications, Accessibility & Background",
            icon = Icons.Default.VerifiedUser,
            route = Routes.PERMISSIONS,
            testTag = "settings_${Routes.PERMISSIONS}"
        ),
        SettingsCategoryEntry(
            title = strings.notificationsSettingsTitle,
            subtitle = if (settings.notificationsEnabled) "Status & reminder notifications enabled" else "Disabled",
            icon = Icons.Default.Notifications,
            route = Routes.NOTIFICATIONS,
            testTag = "settings_${Routes.NOTIFICATIONS}"
        ),
        SettingsCategoryEntry(
            title = strings.privacySettingsTitle,
            subtitle = "Non-destructive protection, Biometric & AI filter",
            icon = Icons.Default.PrivacyTip,
            route = Routes.PRIVACY,
            testTag = "settings_${Routes.PRIVACY}"
        ),
        SettingsCategoryEntry(
            title = strings.appearanceSettingsTitle,
            subtitle = "Motion, Dashboard density & Quick shortcut",
            icon = Icons.Default.Palette,
            route = Routes.APPEARANCE,
            testTag = "settings_${Routes.APPEARANCE}"
        ),
        SettingsCategoryEntry(
            title = strings.aboutTitle,
            subtitle = "Touch AI Assistant v1.0",
            icon = Icons.Default.Info,
            route = Routes.ABOUT,
            testTag = "settings_${Routes.ABOUT}"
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
                items(categories) { item ->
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
                if (onRelaunchOnboarding != null) {
                    item {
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
                        Text(
                            text = "Touch AI ID: ${settings.touchAiId}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricBlue
                        )
                        if (currentUser != null) {
                            Text(
                                text = "Firebase UID: ${currentUser.uid}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCardBottom,
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = CyanGlow, modifier = Modifier.padding(12.dp))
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
    onBack: () -> Unit,
    onUpdatePrivacy: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onOpenSecurityCenter: (() -> Unit)? = null
) {
    var privacyFilter by remember(settings.privacyFilterEnabled) { mutableStateOf(settings.privacyFilterEnabled) }
    var cloudSync by remember(settings.cloudSyncEnabled) { mutableStateOf(settings.cloudSyncEnabled) }
    var biometricGate by remember(settings.biometricSensitiveGate) { mutableStateOf(settings.biometricSensitiveGate) }
    var automationConsent by remember(settings.automationScreenContextConsent) { mutableStateOf(settings.automationScreenContextConsent) }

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
                PrivacyToggleRow(
                    title = "AI Privacy Filter for External Providers",
                    subtitle = "Strips personal Memory Center entries before calling custom BYOK APIs.",
                    checked = privacyFilter,
                    onCheckedChange = {
                        privacyFilter = it
                        onUpdatePrivacy(privacyFilter, cloudSync, biometricGate, automationConsent)
                    }
                )
                PrivacyToggleRow(
                    title = "Cloud Synchronization (When Signed In)",
                    subtitle = "Syncs user-approved Memory, Preferences, and History to your isolated Touch AI account.",
                    checked = cloudSync,
                    onCheckedChange = {
                        cloudSync = it
                        onUpdatePrivacy(privacyFilter, cloudSync, biometricGate, automationConsent)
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
private fun PrivacyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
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
            Switch(checked = checked, onCheckedChange = onCheckedChange)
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
                Text("Version 1.0 • Native Kotlin & Jetpack Compose", style = MaterialTheme.typography.labelLarge, color = CyanGlow)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Built with Transparency & Safety", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        Text(
                            text = "• Primary AI: Firebase AI Logic (Gemini 4 Hydrogen + Gemini 3.5 Flash Lite failover) with optional BYOK OpenAI-compatible support.\n" +
                                "• Local-First Persistence: Room + DataStore + Android Keystore encryption, with optional Google Sign-In & Firestore Cloud Sync.\n" +
                                "• Non-Destructive Data Protection: Permanently blocks file, photo, video, message, and app-data deletion.\n" +
                                "• Camera Privacy Lock: Camera is off by default and opens only inside visible CameraX tasks.\n" +
                                "• Android Boundaries: Respects lock screen, background microphone limits, Accessibility touch-to-cancel, and cellular call independence.",
                            style = MaterialTheme.typography.bodyMedium,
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
    var useFrontCamera by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf("Camera is inactive until you grant permission for this explicit task.") }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    val camLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        statusText = if (granted) "Visible CameraX session active. Tap Capture to analyze pose/framing."
        else "Camera permission denied. Camera remains disabled."
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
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
                onBack = onBack,
                actions = {
                    if (hasPermission) {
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
                        text = "Camera Privacy Lock: Camera opens only for this explicit task and stops immediately when you close this screen.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlow,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (!hasPermission) {
                    Spacer(Modifier.height(24.dp))
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = NeonPink, modifier = Modifier.size(64.dp))
                    Text(statusText, style = MaterialTheme.typography.bodyLarge, color = TextWhite)
                    Button(
                        onClick = { camLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("Allow Camera for This Photo Task")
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
                                        try {
                                            ProcessCameraProvider.getInstance(context).get().unbindAll()
                                        } catch (_: Exception) {
                                        }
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
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Capture & Analyze Pose / Composition")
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
