package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.automation.AutomationState
import com.example.data.local.ConversationEntity
import com.example.data.prefs.AssistantSettings
import com.example.device.DeviceTelemetry
import com.example.i18n.LocalizedStrings
import com.example.ui.components.ActiveAutomationBanner
import com.example.ui.components.CosmicBackground
import com.example.ui.components.NeonPromptInputBar
import com.example.ui.components.OrbState
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TouchAiOrb
import com.example.ui.components.TouchAiPillActionButton
import com.example.ui.components.TouchAiTopBar
import com.example.ui.navigation.Routes
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPinkBright
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.ProGold
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber

@Composable
fun SplashScreenOverlay(
    strings: LocalizedStrings,
    modifier: Modifier = Modifier
) {
    CosmicBackground(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TouchAiOrb(state = OrbState.PROCESSING, size = 196.dp)
            Spacer(Modifier.height(24.dp))
            Text(
                text = "${strings.appTitlePrefix} ${strings.appTitleSuffix}",
                style = MaterialTheme.typography.headlineMedium,
                color = TextWhite
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Voice-First Intelligent Android Assistant",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
    }
}

@Composable
fun HomeDashboardScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    orbState: OrbState,
    audioRms: Float,
    telemetry: DeviceTelemetry,
    automationState: AutomationState,
    isDeviceLocked: Boolean,
    isSignedIn: Boolean,
    isOperationActive: Boolean,
    recentConversation: ConversationEntity?,
    quickActionFeedback: String?,
    promptDraft: String,
    onPromptChange: (String) -> Unit,
    onSendPrompt: () -> Unit,
    onMicClick: () -> Unit,
    onStopOperation: () -> Unit,
    onMenuClick: () -> Unit,
    onAccountClick: () -> Unit,
    onProClick: () -> Unit,
    onNavigate: (String) -> Unit,
    onStopAutomation: () -> Unit,
    onQuickTorch: () -> Unit,
    onQuickBattery: () -> Unit,
    onQuickTime: () -> Unit,
    onQuickCalculator: () -> Unit,
    onQuickPauseStop: () -> Unit,
    onCustomShortcutClick: () -> Unit
) {
    val orbSize = if (settings.compactDashboard) 144.dp else 164.dp

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TouchAiTopBar(
                strings = strings,
                isOnline = telemetry.isOnline,
                isMicActive = orbState == OrbState.LISTENING,
                isWakeStandby = orbState == OrbState.BACKGROUND_LISTENING,
                isSignedIn = isSignedIn,
                onMenuClick = onMenuClick,
                onAccountClick = onAccountClick,
                onProClick = onProClick
            )

            if (automationState.isAutomationRunning) {
                ActiveAutomationBanner(
                    text = strings.automationBannerText,
                    stopLabel = strings.stopAction,
                    onStop = onStopAutomation
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Status Pills (Service + Cellular + Lock Safe Mode)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusChip(
                        label = "${telemetry.batteryPercent}%",
                        dotColor = if (telemetry.batteryPercent > 20) SuccessGreen else WarningAmber
                    )
                    if (telemetry.isCellularCallActive) {
                        StatusChip(label = "Cellular Call", dotColor = ElectricBlue)
                    }
                    if (isDeviceLocked) {
                        StatusChip(label = "Lock Safe Mode", dotColor = ProGold)
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Central Animated 6-State AI Orb
                TouchAiOrb(
                    state = orbState,
                    audioRmsLevel = audioRms,
                    size = orbSize,
                    onClick = { onNavigate(Routes.VOICE) },
                    modifier = Modifier.testTag("home_ai_orb")
                )

                val stateLabel = when (orbState) {
                    OrbState.IDLE -> strings.statusIdle
                    OrbState.LISTENING -> strings.statusListening
                    OrbState.PROCESSING -> strings.statusProcessing
                    OrbState.SPEAKING -> strings.statusSpeaking
                    OrbState.BACKGROUND_LISTENING -> strings.statusBackgroundListening
                    OrbState.ERROR_OR_OFFLINE -> strings.statusOffline
                }
                Text(
                    text = "${settings.assistantNickname} • $stateLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = when (orbState) {
                        OrbState.ERROR_OR_OFFLINE -> WarningAmber
                        OrbState.BACKGROUND_LISTENING -> SuccessGreen
                        else -> CyanGlow
                    },
                    modifier = Modifier.testTag("home_orb_status_label")
                )

                Spacer(Modifier.height(8.dp))

                // Personalized Greeting
                Text(
                    text = strings.helloGreeting(settings.preferredName),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextWhite,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("home_greeting")
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = strings.howCanIHelp,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(12.dp))

                // Core 2x2 Navigation Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TouchAiPillActionButton(
                        label = strings.voiceChat,
                        icon = Icons.Default.Mic,
                        iconTint = ElectricBlue,
                        onClick = { onNavigate(Routes.VOICE) },
                        modifier = Modifier.weight(1f),
                        testTag = "action_voice_chat"
                    )
                    TouchAiPillActionButton(
                        label = strings.quickActions,
                        icon = Icons.Default.Bolt,
                        iconTint = CyanGlow,
                        onClick = { onNavigate(Routes.QUICK_ACTIONS) },
                        modifier = Modifier.weight(1f),
                        testTag = "action_quick_actions"
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TouchAiPillActionButton(
                        label = strings.searchOnline,
                        icon = Icons.Default.Search,
                        iconTint = SkyBlue,
                        onClick = { onNavigate(Routes.SEARCH) },
                        modifier = Modifier.weight(1f),
                        testTag = "action_search_online"
                    )
                    TouchAiPillActionButton(
                        label = strings.moreTools,
                        icon = Icons.Default.GridView,
                        iconTint = NeonPurpleSoft,
                        onClick = { onNavigate(Routes.TOOLS) },
                        modifier = Modifier.weight(1f),
                        testTag = "action_more_tools"
                    )
                }

                Spacer(Modifier.height(14.dp))

                // On-Device Quick Action Strip (Torch, Battery, Time, Calculator, Pause/Stop, Configurable Shortcut)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomeShortcutChip(
                        label = if (telemetry.flashlightOn) "Torch On" else "Torch",
                        icon = if (telemetry.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        tint = if (telemetry.flashlightOn) ProGold else CyanGlow,
                        onClick = onQuickTorch,
                        testTag = "quick_chip_torch"
                    )
                    HomeShortcutChip(
                        label = "Battery",
                        icon = Icons.Default.BatteryChargingFull,
                        tint = SuccessGreen,
                        onClick = onQuickBattery,
                        testTag = "quick_chip_battery"
                    )
                    HomeShortcutChip(
                        label = "Time",
                        icon = Icons.Default.AccessTime,
                        tint = SkyBlue,
                        onClick = onQuickTime,
                        testTag = "quick_chip_time"
                    )
                    HomeShortcutChip(
                        label = "Calc",
                        icon = Icons.Default.Calculate,
                        tint = ElectricBlue,
                        onClick = onQuickCalculator,
                        testTag = "quick_chip_calculator"
                    )
                    HomeShortcutChip(
                        label = "Pause/Stop",
                        icon = Icons.Default.PauseCircle,
                        tint = if (isOperationActive) ErrorCrimson else WarningAmber,
                        onClick = onQuickPauseStop,
                        testTag = "quick_chip_pause_stop"
                    )
                    val customLabel = when (settings.customShortcutType) {
                        "CAMERA" -> "Camera"
                        "SEARCH" -> "Web"
                        "VOICE" -> "Voice"
                        else -> "Dialer"
                    }
                    val customIcon = when (settings.customShortcutType) {
                        "CAMERA" -> Icons.Default.CameraAlt
                        "SEARCH" -> Icons.Default.Search
                        "VOICE" -> Icons.Default.Mic
                        else -> Icons.Default.Call
                    }
                    HomeShortcutChip(
                        label = customLabel,
                        icon = customIcon,
                        tint = NeonPurpleSoft,
                        onClick = onCustomShortcutClick,
                        testTag = "quick_chip_custom"
                    )
                }

                if (!quickActionFeedback.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCardTop.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_action_feedback")
                    ) {
                        Text(
                            text = quickActionFeedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanGlow,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Activity Preview Card (links to Chat / History Archive)
                Surface(
                    onClick = { onNavigate(if (recentConversation != null) Routes.HISTORY else Routes.CHAT) },
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCardTop.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_activity_preview")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = strings.activityPreviewTitle,
                            tint = ElectricBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.activityPreviewTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextWhite
                            )
                            Text(
                                text = recentConversation?.lastMessagePreview?.ifBlank { recentConversation.title }
                                    ?: "No recent activity yet. Tap to start a chat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = strings.navHistory,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
            }

            // Keyboard-aware Bottom Neon Prompt Input Bar
            Box(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                NeonPromptInputBar(
                    value = promptDraft,
                    onValueChange = onPromptChange,
                    hint = if (orbState == OrbState.LISTENING) strings.listeningHint else strings.typeOrSpeakHint,
                    isListening = orbState == OrbState.LISTENING,
                    isOperationActive = isOperationActive,
                    onSendClick = onSendPrompt,
                    onMicClick = onMicClick,
                    onStopClick = onStopOperation,
                    sendDescription = strings.sendLabel,
                    micDescription = strings.voiceChat,
                    stopDescription = strings.stopAction
                )
            }
        }
    }
}

@Composable
private fun HomeShortcutChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCardBottom.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextWhite, maxLines = 1)
        }
    }
}

@Composable
private fun StatusChip(label: String, dotColor: Color) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceDark.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, BorderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

data class ToolHubEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val route: String
)

@Composable
fun MoreToolsHubScreen(
    strings: LocalizedStrings,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val entries = listOf(
        ToolHubEntry(strings.aiChatTitle, "Multi-turn AI & multimodal", Icons.Default.AutoAwesome, NeonPink, Routes.CHAT),
        ToolHubEntry(strings.voiceChat, "Live voice turn-taking", Icons.Default.Mic, CyanGlow, Routes.VOICE),
        ToolHubEntry(strings.searchOnline, "Live web sources + AI", Icons.Default.Search, SkyBlue, Routes.SEARCH),
        ToolHubEntry(strings.navSavedBooks, "User-named knowledge books", Icons.AutoMirrored.Filled.MenuBook, ElectricBlue, Routes.SAVED_BOOKS),
        ToolHubEntry(strings.aiProvidersTitle, "Gemini, Custom API & Offline", Icons.Default.SmartToy, NeonPurpleSoft, Routes.PROVIDERS),
        ToolHubEntry(strings.memoryCenterTitle, "Facts, rules & JSON export", Icons.Default.Memory, ElectricBlue, Routes.MEMORY),
        ToolHubEntry(strings.personalizationTitle, "Tone & Bengali dialects", Icons.Default.Palette, NeonPinkBright, Routes.PERSONALIZATION),
        ToolHubEntry(strings.voiceStudioTitle, "6 voices, speed & enrollment", Icons.Default.RecordVoiceOver, CyanGlow, Routes.VOICE_STUDIO),
        ToolHubEntry(strings.languageSettingsTitle, "App & Conversation + RTL", Icons.Default.Language, SkyBlue, Routes.LANGUAGE),
        ToolHubEntry(strings.deviceControlTitle, "Torch, volume, apps & calls", Icons.Default.PhoneAndroid, SuccessGreen, Routes.DEVICE_CONTROL),
        ToolHubEntry(strings.automationSettingsTitle, "Routines, accessibility & wake", Icons.Default.AccessibilityNew, WarningAmber, Routes.AUTOMATION),
        ToolHubEntry("Daily Planner", "Voice & manual tasks + reminders", Icons.Default.AccessTime, ProGold, Routes.PLANNER),
        ToolHubEntry("Notification Briefing", "\"What did I miss?\" & exclusions", Icons.Default.Notifications, CyanGlow, Routes.NOTIFICATION_BRIEFING),
        ToolHubEntry(strings.securityCenterTitle, "Non-destructive protection", Icons.Default.Security, ProGold, Routes.SECURITY),
        ToolHubEntry(strings.permissionCenterTitle, "Live permission audit", Icons.Default.VerifiedUser, ElectricBlue, Routes.PERMISSIONS),
        ToolHubEntry(strings.notificationsSettingsTitle, "Alerts & OS notification rules", Icons.Default.Notifications, CyanGlow, Routes.NOTIFICATIONS),
        ToolHubEntry(strings.appearanceSettingsTitle, "Motion, density & shortcuts", Icons.Default.Palette, SkyBlue, Routes.APPEARANCE),
        ToolHubEntry(strings.cameraTaskPrompt, "Explicit CameraX task", Icons.Default.CameraAlt, NeonPink, Routes.CAMERA_TASK),
        ToolHubEntry(strings.navHistory, "Conversation archive", Icons.Default.History, CyanGlow, Routes.HISTORY),
        ToolHubEntry(strings.accountTitle, "Google Sign-In & Cloud Sync", Icons.Default.AccountCircle, NeonPurpleSoft, Routes.ACCOUNT),
        ToolHubEntry(strings.privacySettingsTitle, "Privacy & local controls", Icons.Default.PrivacyTip, CyanGlow, Routes.PRIVACY),
        ToolHubEntry(strings.aboutTitle, "Architecture & capabilities", Icons.Default.Info, TextMuted, Routes.ABOUT)
    )

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = strings.moreTools,
                backDescription = strings.backLabel,
                onBack = onBack
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 158.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(entries) { entry ->
                    Surface(
                        onClick = { onNavigate(entry.route) },
                        shape = RoundedCornerShape(22.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.testTag("tool_${entry.route}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = entry.title,
                                tint = entry.tint,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionsScreen(
    strings: LocalizedStrings,
    telemetry: DeviceTelemetry,
    onBack: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenDialer: () -> Unit,
    onToggleMedia: () -> Unit,
    onOpenCameraTask: () -> Unit,
    onRunPrompt: (String) -> Unit
) {
    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = strings.quickActions,
                backDescription = strings.backLabel,
                onBack = onBack
            )
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                item {
                    QuickActionTile(
                        title = if (telemetry.flashlightOn) "Flashlight: ON (Tap to turn OFF)" else "Flashlight: OFF (Tap to turn ON)",
                        subtitle = if (telemetry.flashlightAvailable) "Hardware camera torch control (works offline)" else "Flashlight hardware not detected",
                        icon = if (telemetry.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        tint = if (telemetry.flashlightOn) ProGold else CyanGlow,
                        onClick = onToggleFlashlight
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuickActionTile(
                            title = "Volume +",
                            subtitle = "Media: ${telemetry.mediaVolume}/${telemetry.mediaVolumeMax}",
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            tint = ElectricBlue,
                            onClick = onVolumeUp,
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            title = "Volume -",
                            subtitle = "Lower media volume",
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            tint = NeonPurpleSoft,
                            onClick = onVolumeDown,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    QuickActionTile(
                        title = "Battery & Device Telemetry",
                        subtitle = "${telemetry.batteryPercent}% • ${if (telemetry.isCharging) "Charging" else "Discharging"} • ${telemetry.deviceModel}",
                        icon = Icons.Default.BatteryChargingFull,
                        tint = SuccessGreen,
                        onClick = { onRunPrompt("Battery status and device info") }
                    )
                }
                item {
                    QuickActionTile(
                        title = "Open Calculator",
                        subtitle = "Launches device calculator (works offline)",
                        icon = Icons.Default.Calculate,
                        tint = SkyBlue,
                        onClick = onOpenCalculator
                    )
                }
                item {
                    QuickActionTile(
                        title = "Phone Dialer (Cellular)",
                        subtitle = "Standard cellular calls work independently of mobile data",
                        icon = Icons.Default.Call,
                        tint = SuccessGreen,
                        onClick = onOpenDialer
                    )
                }
                item {
                    QuickActionTile(
                        title = "Media Play / Pause",
                        subtitle = "Controls active Android media playback",
                        icon = Icons.Default.MusicNote,
                        tint = NeonPinkBright,
                        onClick = onToggleMedia
                    )
                }
                item {
                    QuickActionTile(
                        title = strings.cameraTaskPrompt,
                        subtitle = "Disabled by default. Opens visible CameraX session only when tapped.",
                        icon = Icons.Default.CameraAlt,
                        tint = NeonPink,
                        onClick = onOpenCameraTask
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = SurfaceCardTop.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f))
            ) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
        }
    }
}
