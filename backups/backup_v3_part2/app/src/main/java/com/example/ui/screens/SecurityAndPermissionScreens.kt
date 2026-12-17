package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.automation.AutomationState
import com.example.automation.TouchAiAccessibilityService
import com.example.data.local.AuditLogEntity
import com.example.data.prefs.AssistantSettings
import com.example.device.DeviceControlManager
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppSummary
import com.example.i18n.LocalizedStrings
import com.example.security.SecurityPolicyEngine
import com.example.ui.components.ActiveAutomationBanner
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.ProGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber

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
                        border = androidx.compose.foundation.BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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
                            border = androidx.compose.foundation.BorderStroke(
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
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTrigger++ }

    val micGranted = remember(refreshTrigger) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val notifGranted = remember(refreshTrigger) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val phoneGranted = remember(refreshTrigger) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    }
    val cameraGranted = remember(refreshTrigger) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val accessibilityEnabled = remember(refreshTrigger) {
        TouchAiAccessibilityService.isServiceEnabled(context)
    }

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
                    granted = micGranted,
                    why = "Required for Voice Chat, voice dictation, and optional Owner Voice enrollment.",
                    actionLabel = if (micGranted) "Granted" else "Grant Microphone",
                    onAction = {
                        if (!micGranted) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        else deviceManager.openAppDetailsSettings()
                    }
                )
                PermissionCard(
                    name = "Notifications (POST_NOTIFICATIONS)",
                    granted = notifGranted,
                    why = "Displays active voice/task status when listening or running reminders.",
                    actionLabel = if (notifGranted) "Granted" else "Grant Notifications",
                    onAction = {
                        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else deviceManager.openAppDetailsSettings()
                    }
                )
                PermissionCard(
                    name = "Accessibility Service (Optional)",
                    granted = accessibilityEnabled,
                    why = "Enables user-approved screen navigation (Back, Home, Scroll, safe taps). Stops immediately on screen touch.",
                    actionLabel = if (accessibilityEnabled) "Enabled (Open Settings)" else "Enable in Android Settings",
                    onAction = { deviceManager.openAccessibilitySettings() }
                )
                PermissionCard(
                    name = "Phone / Direct Call (CALL_PHONE)",
                    granted = phoneGranted,
                    why = "Optional for one-tap cellular calls. Without it, Touch AI safely opens the Android Dialer instead.",
                    actionLabel = if (phoneGranted) "Granted" else "Grant Phone",
                    onAction = {
                        if (!phoneGranted) phoneLauncher.launch(Manifest.permission.CALL_PHONE)
                        else deviceManager.openAppDetailsSettings()
                    }
                )
                PermissionCard(
                    name = "Background Assistant Operation",
                    granted = accessibilityEnabled || notifGranted,
                    why = "Allows background status readiness and user-approved wake/automation standby while respecting Android battery & microphone policies.",
                    actionLabel = "Battery & Background Settings",
                    onAction = { deviceManager.openBatteryOptimizationSettings() }
                )
                PermissionCard(
                    name = "Camera (CAMERA — Disabled by Default)",
                    granted = cameraGranted,
                    why = "Used ONLY when you explicitly open the Camera Photo & Pose Assistant. Never used in the background.",
                    actionLabel = if (cameraGranted) "Granted (Manage in OS)" else "Request Only When Needed",
                    onAction = {
                        if (!cameraGranted) camLauncher.launch(Manifest.permission.CAMERA)
                        else deviceManager.openAppDetailsSettings()
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    name: String,
    granted: Boolean,
    why: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.88f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (granted) SuccessGreen.copy(alpha = 0.45f) else BorderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = TextWhite, modifier = Modifier.weight(1f))
                Icon(
                    imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (granted) SuccessGreen else WarningAmber
                )
            }
            Text(why, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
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
    telemetry: DeviceTelemetry,
    installedApps: List<InstalledAppSummary>,
    deviceManager: DeviceControlManager,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    var volumeSlider by remember(telemetry.mediaVolume) { mutableFloatStateOf(telemetry.mediaVolume.toFloat()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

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
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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
                                    onClick = { deviceManager.openDisplayBrightnessSettings() },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Brightness Settings")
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { deviceManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Play/Pause") }
                                OutlinedButton(
                                    onClick = { deviceManager.openCalculator() },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Calculator") }
                                OutlinedButton(
                                    onClick = { deviceManager.openDialer() },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Dialer") }
                            }
                            if (!statusMessage.isNullOrBlank()) {
                                Text(statusMessage!!, style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                            }
                        }
                    }
                }

                item {
                    Text("Installed Launchable Apps (${installedApps.size})", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                }

                items(installedApps.take(20), key = { it.packageName }) { app ->
                    Surface(
                        onClick = { deviceManager.openAppByPackage(app.packageName) },
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceCardBottom,
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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

@Composable
fun AutomationSettingsScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    automationState: AutomationState,
    deviceManager: DeviceControlManager,
    onBack: (() -> Unit)? = null,
    onSaveWakeAndTimeout: (Boolean, String, Int) -> Unit,
    onSaveContextConsent: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val isServiceEnabled = remember(automationState.serviceConnected) {
        TouchAiAccessibilityService.isServiceEnabled(context)
    }
    var wakeEnabled by remember(settings.wakeWordEnabled) { mutableStateOf(settings.wakeWordEnabled) }
    var wakePhrase by remember(settings.wakeWordPhrase) { mutableStateOf(settings.wakeWordPhrase) }
    var timeoutSec by remember(settings.idleTimeoutSeconds) { mutableIntStateOf(settings.idleTimeoutSeconds) }
    var contextConsent by remember(settings.automationScreenContextConsent) { mutableStateOf(settings.automationScreenContextConsent) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .let { if (onBack != null) it.navigationBarsPadding() else it }
        ) {
            if (onBack != null) {
                SubScreenTopBar(
                    title = strings.automationSettingsTitle,
                    backDescription = strings.backLabel,
                    onBack = onBack
                )
            } else {
                Text(
                    text = strings.automationSettingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextWhite,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
                )
            }

            if (automationState.isAutomationRunning) {
                ActiveAutomationBanner(
                    text = strings.automationBannerText,
                    stopLabel = strings.stopAction,
                    onStop = { TouchAiAccessibilityService.cancelAutomation("Stopped from Automation Settings") }
                )
            }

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
                // Accessibility Service card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = CyanGlow)
                            Text(
                                text = if (isServiceEnabled) "Accessibility Service: ENABLED" else "Accessibility Service: DISABLED",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isServiceEnabled) SuccessGreen else WarningAmber
                            )
                        }
                        Text(
                            text = "Optional screen navigation (Back, Home, Scroll, safe taps). Touching the screen during any automated step immediately cancels automation. Permission dialogs and destructive buttons are never auto-tapped.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { deviceManager.openAccessibilitySettings() },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Android Accessibility Settings")
                            }
                            OutlinedButton(
                                onClick = {
                                    TouchAiAccessibilityService.startGuidedAutomationPreview(
                                        "Guided Automation Test — tap anywhere or press Stop to cancel"
                                    )
                                },
                                modifier = Modifier.height(48.dp).testTag("test_automation_banner_button")
                            ) {
                                Icon(Icons.Default.TouchApp, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Test Cancel")
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Allow screen context for explicit workflows", style = MaterialTheme.typography.bodyMedium, color = TextWhite, modifier = Modifier.weight(1f))
                            Switch(
                                checked = contextConsent,
                                onCheckedChange = {
                                    contextConsent = it
                                    onSaveContextConsent(it)
                                }
                            )
                        }
                    }
                }

                // Wake Word & Idle Timeout card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Wake Phrase & Listening Idle Timeout", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        Text(
                            text = "Android restricts third-party apps from keeping an unrestricted always-on background microphone. In-app wake phrase works while Voice Chat is active; active tasks always complete before the idle timer starts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Enable In-App Wake Phrase", style = MaterialTheme.typography.bodyLarge, color = TextWhite)
                            Switch(checked = wakeEnabled, onCheckedChange = { wakeEnabled = it })
                        }
                        OutlinedTextField(
                            value = wakePhrase,
                            onValueChange = { wakePhrase = it },
                            label = { Text("Wake Phrase") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Listening Idle Timeout (starts AFTER task finishes)", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 20, 30).forEach { sec ->
                                FilterChip(
                                    selected = timeoutSec == sec,
                                    onClick = { timeoutSec = sec },
                                    label = { Text("${sec}s") }
                                )
                            }
                        }
                        Button(
                            onClick = { onSaveWakeAndTimeout(wakeEnabled, wakePhrase, timeoutSec) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(strings.saveLabel)
                        }
                    }
                }
            }
        }
    }
}
