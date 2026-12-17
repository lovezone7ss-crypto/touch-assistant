package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.automation.TouchAiAccessibilityService
import com.example.data.local.AuditLogEntity
import com.example.data.prefs.AssistantSettings
import com.example.device.DeviceControlManager
import com.example.device.DeviceTelemetry
import com.example.device.FloatingAssistantState
import com.example.device.InstalledAppSummary
import com.example.device.TouchAiNotificationListenerService
import com.example.i18n.LocalizedStrings
import com.example.security.SecurityPolicyEngine
import com.example.ui.ConfirmedActionKind
import com.example.ui.PendingConfirmedAction
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ProGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import java.util.UUID

@Composable
fun SecurityCenterScreen(
    strings: LocalizedStrings,
    isDeviceLocked: Boolean,
    auditLogs: List<AuditLogEntity>,
    onBack: () -> Unit,
    onClearAuditLogs: () -> Unit,
    onAuditEvent: (String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var biometricStatus by remember { mutableStateOf<String?>(null) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.securityCenterTitle,
                backDescription = strings.backLabel,
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = SuccessGreen)
                                Text("Non-Destructive Data Protection: ACTIVE", style = MaterialTheme.typography.titleMedium, color = SuccessGreen)
                            }
                            Text(
                                text = "Enforced at command-execution and accessibility layers. Gallery photos, videos, recordings, PDFs, documents, WhatsApp/IMO messages, downloads, app data, and backups can NEVER be deleted or wiped by Touch AI.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = ProGold)
                                Text("Lock-Screen & Biometric Protection", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            }
                            Text(
                                text = "Device Lock State: ${if (isDeviceLocked) "LOCKED (Restricted safe mode)" else "UNLOCKED"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isDeviceLocked) WarningAmber else CyanGlow
                            )
                            Text(
                                text = "Camera Privacy Lock: Disabled by default; only opens inside a visible CameraX task when explicitly requested.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Button(
                                onClick = {
                                    SecurityPolicyEngine.authenticateUser(
                                        context = context,
                                        title = "Verify Touch AI Identity",
                                        subtitle = "Authenticate using biometrics or device PIN/pattern",
                                        onSuccess = {
                                            biometricStatus = "Verified via Android Biometric / Device Credentials."
                                            onAuditEvent("BIOMETRIC_VERIFIED", "User authenticated successfully", false)
                                        },
                                        onError = { err -> biometricStatus = err }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.Fingerprint, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Test Biometric / Device Lock Verification")
                            }
                            if (!biometricStatus.isNullOrBlank()) {
                                Text(biometricStatus!!, style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Security Audit Log", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        if (auditLogs.isNotEmpty()) {
                            OutlinedButton(onClick = onClearAuditLogs) { Text("Clear") }
                        }
                    }
                }

                if (auditLogs.isEmpty()) {
                    item {
                        Text("No security policy events logged yet.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    }
                } else {
                    items(auditLogs, key = { it.id }) { log ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SurfaceCardBottom,
                            border = BorderStroke(
                                1.dp,
                                if (log.blocked) ErrorCrimson.copy(alpha = 0.45f) else BorderSubtle
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = log.eventType,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (log.blocked) ErrorCrimson else CyanGlow
                                )
                                Text(log.detail, style = MaterialTheme.typography.bodyMedium, color = TextWhite)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionCenterScreen(
    strings: LocalizedStrings,
    deviceManager: DeviceControlManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTrigger++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTrigger++ }
    val phoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTrigger++ }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTrigger++ }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTrigger++ }

    val micGranted = remember(refreshTrigger) { deviceManager.hasMicrophonePermission() }
    val notifGranted = remember(refreshTrigger) { deviceManager.hasPostNotificationsPermission() }
    val notifListenerGranted = remember(refreshTrigger) { TouchAiNotificationListenerService.hasListenerPermission(context) }
    val accessibilityEnabled = remember(refreshTrigger) { TouchAiAccessibilityService.isServiceEnabled(context) }
    val overlayGranted = remember(refreshTrigger) { deviceManager.hasOverlayPermission() }
    val phoneGranted = remember(refreshTrigger) { deviceManager.hasCallPhonePermission() }
    val contactsGranted = remember(refreshTrigger) { deviceManager.hasContactsPermission() }
    val cameraGranted = remember(refreshTrigger) { deviceManager.hasCameraPermission() }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.permissionCenterTitle,
                backDescription = strings.backLabel,
                onBack = onBack,
                actions = {
                    OutlinedButton(onClick = { deviceManager.openAppDetailsSettings() }) {
                        Icon(Icons.Default.Settings, contentDescription = "Android App Settings", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("OS Settings")
                    }
                }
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
                PermissionCard(
                    name = "Microphone (RECORD_AUDIO)",
                    requirementLabel = "Required for Voice",
                    granted = micGranted,
                    why = "Used for Voice Chat, voice dictation, wake phrase detection, and Owner Voice enrollment.",
                    unavailableNote = "Without it: Voice Chat and background speech listening are unavailable; typed chat and text tools still work.",
                    actionLabel = if (micGranted) "Granted (Manage in OS)" else "Grant Microphone",
                    testTag = "perm_card_mic",
                    onAction = {
                        if (!micGranted) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        else deviceManager.openAppDetailsSettings()
                    }
                )
                PermissionCard(
                    name = "Notifications (POST_NOTIFICATIONS)",
                    requirementLabel = "Optional",
                    granted = notifGranted,
                    why = "Shows foreground assistant status and scheduled Smart Daily Planner task reminders.",
                    unavailableNote = "Without it: Planned tasks save locally, but reminder alerts will not appear in the notification shade.",
                    actionLabel = if (notifGranted) "Granted" else "Grant Notifications",
                    testTag = "perm_card_notif",
                    onAction = {
                        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else deviceManager.openNotificationSettings()
                    }
                )
                PermissionCard(
                    name = "Notification Access (NotificationListenerService)",
                    requirementLabel = "Optional",
                    granted = notifListenerGranted,
                    why = "Enables on-demand 'What did I miss?' briefings in temporary memory with app exclusions.",
                    unavailableNote = "Without it: Touch AI cannot read notifications from other apps.",
                    actionLabel = if (notifListenerGranted) "Enabled (Open OS Access)" else "Open Notification Access",
                    testTag = "perm_card_notif_listener",
                    onAction = { deviceManager.openNotificationListenerSettings() }
                )
                PermissionCard(
                    name = "Accessibility Service",
                    requirementLabel = "Optional",
                    granted = accessibilityEnabled,
                    why = "Enables user-approved Back, Home, scrolling, safe taps, and consent-gated screen summaries. Stops immediately on touch.",
                    unavailableNote = "Without it: Touch AI cannot scroll, tap UI items, or inspect active screen labels.",
                    actionLabel = if (accessibilityEnabled) "Enabled (Open Settings)" else "Enable in Accessibility Settings",
                    testTag = "perm_card_accessibility",
                    onAction = { deviceManager.openAccessibilitySettings() }
                )
                PermissionCard(
                    name = "Display Over Other Apps (SYSTEM_ALERT_WINDOW)",
                    requirementLabel = "Optional",
                    granted = overlayGranted,
                    why = "Allows an opt-in compact floating Touch AI bubble on top of other apps.",
                    unavailableNote = "Without it: Floating overlay is unavailable; Touch AI uses in-app quick trigger fallback.",
                    actionLabel = if (overlayGranted) "Granted (Open Settings)" else "Grant Overlay Permission",
                    testTag = "perm_card_overlay",
                    onAction = { deviceManager.openOverlayPermissionSettings() }
                )
                PermissionCard(
                    name = "Phone / Direct Call (CALL_PHONE)",
                    requirementLabel = "Optional",
                    granted = phoneGranted,
                    why = "Allows one-tap confirmed calling. Touch AI always opens the dialer and confirms before placing any call.",
                    unavailableNote = "Without it: Touch AI safely pre-fills the Android Dialer instead of placing direct calls.",
                    actionLabel = if (phoneGranted) "Granted" else "Grant Phone",
                    testTag = "perm_card_phone",
                    onAction = {
                        if (!phoneGranted) phoneLauncher.launch(Manifest.permission.CALL_PHONE)
                        else deviceManager.openAppDetailsSettings()
                    }
                )
                PermissionCard(
                    name = "Contacts (READ_CONTACTS — On-Demand)",
                    requirementLabel = "Optional",
                    granted = contactsGranted,
                    why = "Used only when you ask to look up a contact by name for a call or SMS draft.",
                    unavailableNote = "Without it: You can still call or message by typing a phone number directly in the Dialer or SMS confirmation card.",
                    actionLabel = if (contactsGranted) "Granted (Manage in OS)" else "Grant Contacts When Needed",
                    testTag = "perm_card_contacts",
                    onAction = {
                        if (!contactsGranted) contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
                        else deviceManager.openAppDetailsSettings()
                    }
                )
                PermissionCard(
                    name = "Camera (CAMERA — Disabled by Default)",
                    requirementLabel = "Optional",
                    granted = cameraGranted,
                    why = "Used strictly inside the visible Camera Photo & Pose Assistant task when explicitly opened.",
                    unavailableNote = "Without it: Camera preview is unavailable; Photo Picker upload from Chat still works with zero permission.",
                    actionLabel = if (cameraGranted) "Granted (Manage in OS)" else "Grant Only When Needed",
                    testTag = "perm_card_camera",
                    onAction = {
                        if (!cameraGranted) camLauncher.launch(Manifest.permission.CAMERA)
                        else deviceManager.openAppDetailsSettings()
                    }
                )
                PermissionCard(
                    name = "Background Operation & Battery Settings",
                    requirementLabel = "Optional",
                    granted = accessibilityEnabled || notifGranted,
                    why = "Helps keep foreground status and voice wake standby reliable on OEM devices.",
                    unavailableNote = "Without unrestricted battery access: Aggressive OEM battery savers may pause background services.",
                    actionLabel = "Battery & Background Settings",
                    testTag = "perm_card_battery",
                    onAction = { deviceManager.openBatteryOptimizationSettings() }
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    name: String,
    requirementLabel: String,
    granted: Boolean,
    why: String,
    unavailableNote: String,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.88f),
        border = BorderStroke(
            1.dp,
            if (granted) SuccessGreen.copy(alpha = 0.45f) else BorderSubtle
        ),
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                    Text(
                        text = "$requirementLabel • ${if (granted) "GRANTED" else "NOT GRANTED"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (granted) SuccessGreen else WarningAmber
                    )
                }
                Icon(
                    imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (granted) SuccessGreen else WarningAmber
                )
            }
            Text(why, style = MaterialTheme.typography.bodySmall, color = TextWhite)
            Text(unavailableNote, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun DeviceControlScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    telemetry: DeviceTelemetry,
    floatingState: FloatingAssistantState,
    installedApps: List<InstalledAppSummary>,
    deviceManager: DeviceControlManager,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onRequestConfirmedAction: (PendingConfirmedAction) -> Unit,
    onOpenVoice: () -> Unit,
    onOpenQuickActions: () -> Unit
) {
    var volumeSlider by remember(telemetry.mediaVolume) { mutableFloatStateOf(telemetry.mediaVolume.toFloat()) }
    var brightnessSlider by remember { mutableFloatStateOf((deviceManager.readScreenBrightnessPercent() ?: 50).toFloat()) }
    var contactQuery by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        statusMessage = if (granted) "Contacts access granted for lookup." else "Contacts permission denied. Enter a number manually instead."
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.deviceControlTitle,
                backDescription = strings.backLabel,
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(telemetry.deviceModel, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Text("${telemetry.androidVersion} • Battery ${telemetry.batteryPercent}% (${if (telemetry.isCharging) "Charging" else "On Battery"})", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            Text(deviceManager.currentDateTimeSummary(), style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                            Text(
                                text = "Cellular Call Mode: ${if (telemetry.isCellularCallActive) "ACTIVE (Independent of mobile data)" else "Idle — Dialer works without mobile data"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (telemetry.isCellularCallActive) SuccessGreen else TextMuted
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Hardware & System Controls", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        val res = deviceManager.setFlashlight(!telemetry.flashlightOn)
                                        statusMessage = res.fold(
                                            onSuccess = { if (it) "Flashlight ON" else "Flashlight OFF" },
                                            onFailure = { it.localizedMessage ?: "Flashlight unavailable" }
                                        )
                                        onRefresh()
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(if (telemetry.flashlightOn) "Torch OFF" else "Torch ON")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val ok = deviceManager.openWriteSettingsPermission()
                                        if (!ok) statusMessage = "Could not open Write Settings."
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(if (deviceManager.hasWriteSettingsPermission()) "Brightness Granted" else "Allow Brightness")
                                }
                            }
                            Text("Media Volume: ${volumeSlider.toInt()} / ${telemetry.mediaVolumeMax}", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                            Slider(
                                value = volumeSlider,
                                onValueChange = {
                                    volumeSlider = it
                                    deviceManager.setMediaVolume(it.toInt())
                                },
                                valueRange = 0f..telemetry.mediaVolumeMax.toFloat().coerceAtLeast(1f)
                            )
                            Text("Screen Brightness: ${brightnessSlider.toInt()}%", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                            Slider(
                                value = brightnessSlider,
                                onValueChange = { brightnessSlider = it },
                                onValueChangeFinished = {
                                    val res = deviceManager.adjustScreenBrightness(brightnessSlider.toInt(), isAbsolutePercent = true)
                                    statusMessage = res.message
                                },
                                valueRange = 5f..100f
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { deviceManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Prev") }
                                OutlinedButton(
                                    onClick = { deviceManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Play/Pause") }
                                OutlinedButton(
                                    onClick = { deviceManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Next") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val ok = deviceManager.openCalculator()
                                        statusMessage = if (ok) "Opened Calculator." else "Calculator app not found."
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Calculator") }
                                OutlinedButton(
                                    onClick = {
                                        onRequestConfirmedAction(
                                            PendingConfirmedAction(
                                                id = UUID.randomUUID().toString(),
                                                kind = ConfirmedActionKind.CALL,
                                                title = "Confirm Call Assistance",
                                                reason = "Confirm before Touch AI opens the Android Dialer.",
                                                targetRecipient = "",
                                                payloadText = ""
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Dialer") }
                            }
                            if (!statusMessage.isNullOrBlank()) {
                                Text(statusMessage!!, style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                            }
                        }
                    }
                }

                // Contacts & Message Draft Helper (Confirmation-gated!)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Contacts, contentDescription = null, tint = CyanGlow)
                                Text("Call & Message Preparation (Confirmed)", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            }
                            OutlinedTextField(
                                value = contactQuery,
                                onValueChange = { contactQuery = it },
                                label = { Text("Phone number or Contact name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val match = deviceManager.lookupContactPhone(contactQuery).firstOrNull()
                                        val target = match?.phoneNumber ?: contactQuery.trim()
                                        onRequestConfirmedAction(
                                            PendingConfirmedAction(
                                                id = UUID.randomUUID().toString(),
                                                kind = ConfirmedActionKind.CALL,
                                                title = "Confirm Call Assistance",
                                                reason = match?.let { "Matched ${it.displayName} (${it.phoneNumber}). Confirm to dial." }
                                                    ?: "Confirm to open Android Dialer with \"$target\".",
                                                targetRecipient = target,
                                                payloadText = ""
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Prepare Call") }
                                OutlinedButton(
                                    onClick = {
                                        val match = deviceManager.lookupContactPhone(contactQuery).firstOrNull()
                                        val target = match?.phoneNumber ?: contactQuery.trim()
                                        onRequestConfirmedAction(
                                            PendingConfirmedAction(
                                                id = UUID.randomUUID().toString(),
                                                kind = ConfirmedActionKind.SMS,
                                                title = "Confirm Message Draft",
                                                reason = "Touch AI never sends messages silently. Review recipient & draft before opening SMS.",
                                                targetRecipient = target,
                                                payloadText = ""
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Prepare SMS") }
                            }
                            if (!deviceManager.hasContactsPermission()) {
                                OutlinedButton(
                                    onClick = { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Optional: Grant Contacts Access for Name Lookup")
                                }
                            }
                        }
                    }
                }

                item {
                    FloatingBubbleControlCard(
                        floatingEnabled = settings.floatingAssistantEnabled,
                        floatingState = floatingState,
                        deviceManager = deviceManager,
                        onToggleFloating = onToggleFloatingBubble,
                        onFallbackOpenVoice = onOpenVoice,
                        onFallbackOpenQuickActions = onOpenQuickActions
                    )
                }

                item {
                    Text("Installed Launchable Apps (${installedApps.size})", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                }

                items(installedApps.take(20), key = { it.packageName }) { app ->
                    Surface(
                        onClick = { deviceManager.openAppByPackage(app.packageName) },
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCardBottom,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open ${app.label}", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
