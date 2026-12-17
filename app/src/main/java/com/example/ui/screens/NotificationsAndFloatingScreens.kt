package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AssistantSettings
import com.example.device.CapturedNotificationItem
import com.example.device.DeviceControlManager
import com.example.device.FloatingAssistantState
import com.example.device.TouchAiNotificationListenerService
import com.example.i18n.LocalizedStrings
import com.example.ui.PendingConfirmedAction
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber

@Composable
fun NotificationBriefingScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    isDeviceLocked: Boolean,
    listenerConnected: Boolean,
    capturedNotifications: List<CapturedNotificationItem>,
    briefingSummaryText: String?,
    deviceManager: DeviceControlManager,
    onBack: () -> Unit,
    onUpdateBriefingSettings: (enabled: Boolean, paused: Boolean, excludedPackages: Set<String>) -> Unit,
    onRunLocalBriefing: () -> Unit,
    onRunAiBriefing: () -> Unit,
    onClearCache: () -> Unit,
    pendingConfirmedAction: PendingConfirmedAction? = null,
    onConfirmSensitiveAction: (String?, String?) -> Unit = { _, _ -> },
    onDismissSensitiveAction: () -> Unit = {}
) {
    val context = LocalContext.current
    val hasListenerAccess = remember(listenerConnected) {
        TouchAiNotificationListenerService.hasListenerPermission(context)
    }
    var excludedInput by remember { mutableStateOf("") }
    val seenPackages = remember(capturedNotifications, settings.excludedNotificationPackages) {
        (capturedNotifications.map { it.packageName to it.appName } +
            settings.excludedNotificationPackages.map { it to it }).distinctBy { it.first }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = "Notification Briefing",
                backDescription = strings.backLabel,
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, if (hasListenerAccess) SuccessGreen.copy(alpha = 0.5f) else BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = if (hasListenerAccess) Icons.Default.CheckCircle else Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (hasListenerAccess) SuccessGreen else WarningAmber
                                )
                                Text(
                                    text = if (hasListenerAccess) "Notification Access: ENABLED" else "Notification Access: NOT GRANTED",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (hasListenerAccess) SuccessGreen else WarningAmber,
                                    modifier = Modifier.testTag("notification_listener_status")
                                )
                            }
                            Text(
                                text = "Privacy Promise: Captured notifications stay strictly in temporary device RAM (never uploaded or archived to database) and are redacted while the screen is locked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                            OutlinedButton(
                                onClick = { deviceManager.openNotificationListenerSettings() },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_notification_listener_button")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Android Notification Access Settings")
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.PauseCircle, contentDescription = null, tint = WarningAmber)
                                    Column {
                                        Text("Pause Briefing (Busy / Focus Mode)", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                        Text("Temporarily pauses notification summaries when you are busy.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    }
                                }
                                Switch(
                                    checked = settings.notificationBriefingPaused,
                                    onCheckedChange = {
                                        onUpdateBriefingSettings(
                                            settings.notificationBriefingEnabled,
                                            it,
                                            settings.excludedNotificationPackages
                                        )
                                    },
                                    modifier = Modifier.testTag("briefing_pause_toggle")
                                )
                            }

                            if (isDeviceLocked) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Device is LOCKED — private notification content is blocked.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarningAmber
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onRunLocalBriefing,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("run_local_briefing_button")
                                ) {
                                    Text("What Did I Miss?")
                                }
                                OutlinedButton(
                                    onClick = onRunAiBriefing,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("run_ai_briefing_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI Summary")
                                }
                            }
                            if (capturedNotifications.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onClearCache,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Default.ClearAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Clear In-Memory Notifications (${capturedNotifications.size})")
                                }
                            }
                        }
                    }
                }

                if (!briefingSummaryText.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SurfaceCardBottom,
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().testTag("briefing_summary_card")
                        ) {
                            Text(
                                text = briefingSummaryText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextWhite,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                pendingConfirmedAction?.let { pending ->
                    item {
                        PendingConfirmedActionCard(
                            pending = pending,
                            cancelLabel = strings.cancelAction,
                            onConfirm = onConfirmSensitiveAction,
                            onDismiss = onDismissSensitiveAction
                        )
                    }
                }

                // Excluded Apps Control
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Excluded Apps (${settings.excludedNotificationPackages.size})", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Text("Excluded packages are skipped from both local briefings and AI summaries.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = excludedInput,
                                    onValueChange = { excludedInput = it },
                                    label = { Text("Package (e.g. com.bank.app)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val pkg = excludedInput.trim()
                                        if (pkg.isNotBlank()) {
                                            onUpdateBriefingSettings(
                                                settings.notificationBriefingEnabled,
                                                settings.notificationBriefingPaused,
                                                settings.excludedNotificationPackages + pkg
                                            )
                                            excludedInput = ""
                                        }
                                    },
                                    enabled = excludedInput.isNotBlank(),
                                    modifier = Modifier.height(48.dp)
                                ) { Text("Block") }
                            }
                            if (seenPackages.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    seenPackages.forEach { (pkg, label) ->
                                        val isExcluded = pkg in settings.excludedNotificationPackages
                                        FilterChip(
                                            selected = isExcluded,
                                            onClick = {
                                                val next = if (isExcluded) {
                                                    settings.excludedNotificationPackages - pkg
                                                } else {
                                                    settings.excludedNotificationPackages + pkg
                                                }
                                                onUpdateBriefingSettings(
                                                    settings.notificationBriefingEnabled,
                                                    settings.notificationBriefingPaused,
                                                    next
                                                )
                                            },
                                            label = { Text(if (isExcluded) "Blocked: $label" else "Exclude: $label") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(capturedNotifications, key = { it.key }) { item ->
                    val isExcluded = item.packageName in settings.excludedNotificationPackages
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCardBottom,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${item.appName} ${if (isExcluded) "(Excluded)" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isExcluded) WarningAmber else CyanGlow
                            )
                            Text(
                                text = if (isDeviceLocked) "Hidden while device is locked" else item.title.ifBlank { item.packageName },
                                style = MaterialTheme.typography.titleSmall,
                                color = TextWhite
                            )
                            if (!isDeviceLocked && item.textPreview.isNotBlank()) {
                                Text(item.textPreview, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingBubbleControlCard(
    floatingEnabled: Boolean,
    floatingState: FloatingAssistantState,
    deviceManager: DeviceControlManager,
    onToggleFloating: (Boolean) -> Unit,
    onFallbackOpenVoice: () -> Unit,
    onFallbackOpenQuickActions: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceCardTop.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("floating_assistant_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.BubbleChart, contentDescription = null, tint = CyanGlow)
                    Column {
                        Text("Floating Assistant Bubble", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        Text(
                            text = if (floatingState.hasOverlayPermission) "Display over other apps: GRANTED" else "Overlay permission: NOT GRANTED (Optional)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (floatingState.hasOverlayPermission) SuccessGreen else WarningAmber
                        )
                    }
                }
                Switch(
                    checked = floatingEnabled && floatingState.isRunning,
                    onCheckedChange = onToggleFloating,
                    modifier = Modifier.testTag("floating_bubble_switch")
                )
            }
            Text(
                text = floatingState.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            if (!floatingState.hasOverlayPermission) {
                OutlinedButton(
                    onClick = { deviceManager.openOverlayPermissionSettings() },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("grant_overlay_permission_button")
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Android 'Display Over Other Apps' Settings")
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceCardBottom,
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("floating_fallback_panel")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("In-App Quick Trigger Fallback", style = MaterialTheme.typography.titleSmall, color = CyanGlow)
                        Text("You can launch Voice Chat or Quick Actions directly without granting overlay permission.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onFallbackOpenVoice, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("Voice Trigger")
                            }
                            OutlinedButton(onClick = onFallbackOpenQuickActions, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("Quick Panel")
                            }
                        }
                    }
                }
            }
        }
    }
}
