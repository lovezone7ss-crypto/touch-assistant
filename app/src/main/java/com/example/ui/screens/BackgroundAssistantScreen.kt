package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.prefs.AssistantSettings
import com.example.device.DeviceControlManager
import com.example.i18n.ConversationLanguageMode
import com.example.i18n.LocalizedStrings
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import com.example.voice.BackgroundAssistantStatus
import com.example.voice.BackgroundServiceState
import com.example.voice.WakeWordMatcher

@Composable
fun BackgroundAssistantScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    bgServiceState: BackgroundServiceState,
    selectedVoiceDisplayName: String,
    deviceManager: DeviceControlManager,
    onBack: () -> Unit,
    onSaveConfig: (
        backgroundEnabled: Boolean,
        wakeEnabled: Boolean,
        wakePhrase: String,
        screenOffListening: Boolean,
        lockScreenAssistance: Boolean,
        resumeAfterBoot: Boolean,
        idleTimeoutSec: Int
    ) -> Unit,
    onSelectConversationLanguage: (ConversationLanguageMode) -> Unit,
    onOpenVoiceStudio: () -> Unit,
    onStartOrRestartService: () -> Unit,
    onTogglePauseService: () -> Unit,
    onStopAssistantService: () -> Unit
) {
    val context = LocalContext.current
    var bgEnabled by remember(settings.backgroundAssistantEnabled) { mutableStateOf(settings.backgroundAssistantEnabled) }
    var wakeEnabled by remember(settings.wakeWordEnabled) { mutableStateOf(settings.wakeWordEnabled) }
    var wakePhrase by remember(settings.wakeWordPhrase) { mutableStateOf(settings.wakeWordPhrase.ifBlank { WakeWordMatcher.DEFAULT_WAKE_PHRASE }) }
    var screenOffListening by remember(settings.screenOffListeningEnabled) { mutableStateOf(settings.screenOffListeningEnabled) }
    var lockScreenAssist by remember(settings.lockScreenAssistanceEnabled) { mutableStateOf(settings.lockScreenAssistanceEnabled) }
    var resumeAfterBoot by remember(settings.resumeAfterBootEnabled) { mutableStateOf(settings.resumeAfterBootEnabled) }
    var timeoutSec by remember(settings.idleTimeoutSeconds) { mutableIntStateOf(settings.idleTimeoutSeconds) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val multiPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micOk = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        if (micOk) {
            permissionMessage = null
            bgEnabled = true
            onSaveConfig(true, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
            onStartOrRestartService()
        } else {
            bgEnabled = false
            permissionMessage = "Microphone permission was denied. Background hands-free assistant cannot run without RECORD_AUDIO."
            onSaveConfig(false, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
        }
    }

    fun requestPermissionsAndStart() {
        val perms = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (perms.isEmpty()) {
            permissionMessage = null
            bgEnabled = true
            onSaveConfig(true, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
            onStartOrRestartService()
        } else {
            multiPermLauncher.launch(perms.toTypedArray())
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.backgroundAssistantTitle,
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
                // Live Service Status & Quick Controls
                val statusColor = when (bgServiceState.status) {
                    BackgroundAssistantStatus.STANDBY,
                    BackgroundAssistantStatus.AWAITING_COMMAND,
                    BackgroundAssistantStatus.SPEAKING -> SuccessGreen
                    BackgroundAssistantStatus.PROCESSING -> CyanGlow
                    BackgroundAssistantStatus.PAUSED -> WarningAmber
                    BackgroundAssistantStatus.ERROR -> ErrorCrimson
                    BackgroundAssistantStatus.STOPPED -> TextMuted
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("bg_service_status_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = if (bgServiceState.serviceRunning) Icons.Default.CheckCircle else Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = statusColor
                                )
                                Column {
                                    Text(
                                        text = "Service Status: ${bgServiceState.status.name.replace('_', ' ')}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = statusColor,
                                        modifier = Modifier.testTag("bg_service_status_label")
                                    )
                                    Text(
                                        text = "Wake Phrase: \"${bgServiceState.activeWakePhrase}\"",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                        }

                        if (bgServiceState.lastHeardTranscript.isNotBlank()) {
                            Text(
                                text = "Last Heard: \"${bgServiceState.lastHeardTranscript}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanGlow
                            )
                        }
                        if (bgServiceState.lastReply.isNotBlank()) {
                            Text(
                                text = "Last Reply: ${bgServiceState.lastReply}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextWhite,
                                maxLines = 3
                            )
                        }
                        val err = permissionMessage ?: bgServiceState.lastError
                        if (!err.isNullOrBlank()) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = ErrorCrimson
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { requestPermissionsAndStart() },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("bg_restart_service_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (bgServiceState.serviceRunning) "Restart" else "Start")
                            }
                            if (bgServiceState.serviceRunning) {
                                OutlinedButton(
                                    onClick = onTogglePauseService,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("bg_pause_resume_button")
                                ) {
                                    Icon(
                                        imageVector = if (bgServiceState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (bgServiceState.isPaused) "Resume" else "Pause")
                                }
                            }
                            Button(
                                onClick = {
                                    bgEnabled = false
                                    onSaveConfig(false, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
                                    onStopAssistantService()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("bg_stop_service_button")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop")
                            }
                        }
                    }
                }

                // Core Toggles Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Hands-Free Controls", style = MaterialTheme.typography.titleMedium, color = TextWhite)

                        BgToggleRow(
                            title = "Background Assistant",
                            subtitle = "Runs visible foreground microphone notification with Pause and Stop buttons.",
                            checked = bgEnabled,
                            testTag = "bg_master_switch",
                            onCheckedChange = { wantEnable ->
                                if (wantEnable) {
                                    requestPermissionsAndStart()
                                } else {
                                    bgEnabled = false
                                    onSaveConfig(false, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
                                    onStopAssistantService()
                                }
                            }
                        )

                        BgToggleRow(
                            title = "Wake Word Activation",
                            subtitle = "Local matcher listens only for your wake phrase before routing any online command.",
                            checked = wakeEnabled,
                            testTag = "bg_wake_switch",
                            onCheckedChange = {
                                wakeEnabled = it
                                onSaveConfig(bgEnabled, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
                            }
                        )

                        val wakeValidation = remember(wakePhrase) {
                            WakeWordMatcher.validateWakePhrase(wakePhrase)
                        }

                        OutlinedTextField(
                            value = wakePhrase,
                            onValueChange = { wakePhrase = it },
                            label = { Text("Custom Wake Phrase (Default: \"Hey Touch\")") },
                            isError = !wakeValidation.valid,
                            supportingText = {
                                Text(
                                    text = wakeValidation.errorMessage
                                        ?: "Strict mode: while active, standby matches \"${wakeValidation.normalizedPhrase}\" via SpeechRecognizer (no custom DSP acoustic model is trained on-device).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (wakeValidation.valid) TextMuted else ErrorCrimson
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("bg_wake_phrase_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    wakePhrase = WakeWordMatcher.DEFAULT_WAKE_PHRASE
                                    onSaveConfig(bgEnabled, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Reset \"Hey Touch\"")
                            }
                            Button(
                                onClick = {
                                    if (wakeValidation.valid) {
                                        wakePhrase = wakeValidation.normalizedPhrase
                                        onSaveConfig(bgEnabled, wakeEnabled, wakeValidation.normalizedPhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
                                    }
                                },
                                enabled = wakeValidation.valid,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("bg_save_phrase_button")
                            ) {
                                Text(strings.saveLabel)
                            }
                        }

                        BgToggleRow(
                            title = "Screen-Off Listening",
                            subtitle = "Holds a partial CPU wake lock only while active & unpaused (increases battery use).",
                            checked = screenOffListening,
                            testTag = "bg_screen_off_switch",
                            onCheckedChange = {
                                screenOffListening = it
                                onSaveConfig(bgEnabled, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
                            }
                        )

                        BgToggleRow(
                            title = "Lock-Screen Safe Utilities",
                            subtitle = "Allows time, battery, calculator math & torch while locked; blocks personal files/apps until unlock.",
                            checked = lockScreenAssist,
                            testTag = "bg_lock_screen_switch",
                            onCheckedChange = {
                                lockScreenAssist = it
                                onSaveConfig(bgEnabled, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
                            }
                        )

                        BgToggleRow(
                            title = "Resume Prompt After Reboot",
                            subtitle = "Posts a tap-to-resume notification after device reboot (Android 14+ blocks silent mic start from background).",
                            checked = resumeAfterBoot,
                            testTag = "bg_boot_resume_switch",
                            onCheckedChange = {
                                resumeAfterBoot = it
                                onSaveConfig(bgEnabled, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, timeoutSec)
                            }
                        )
                    }
                }

                // Voice Profile, Language & Timeout Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Voice, Language & Idle Timeout", style = MaterialTheme.typography.titleMedium, color = TextWhite)

                        Surface(
                            onClick = onOpenVoiceStudio,
                            shape = RoundedCornerShape(14.dp),
                            color = SurfaceCardBottom,
                            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = CyanGlow)
                                    Column {
                                        Text("Selected Voice: $selectedVoiceDisplayName", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                        Text("${settings.voiceEngineType.label} • Tap to change", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
                                }
                            }
                        }

                        Text("Conversation Language", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            ConversationLanguageMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.conversationLanguage == mode,
                                    onClick = { onSelectConversationLanguage(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        Text("Listening Idle Timeout (runs only after speech/task finishes)", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 20, 30).forEach { sec ->
                                FilterChip(
                                    selected = timeoutSec == sec,
                                    onClick = {
                                        timeoutSec = sec
                                        onSaveConfig(bgEnabled, wakeEnabled, wakePhrase, screenOffListening, lockScreenAssist, resumeAfterBoot, sec)
                                    },
                                    label = { Text("${sec}s") },
                                    modifier = Modifier.testTag("bg_timeout_${sec}s")
                                )
                            }
                        }
                    }
                }

                // Battery Optimization & Honest Android/OEM Boundaries
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.BatterySaver, contentDescription = null, tint = WarningAmber)
                            Text("Battery Optimization & OEM Limits", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        }
                        Text(
                            text = "Honest Android Behavior:\n" +
                                "• If you Force Stop the app from Android Settings, Android stops all services until you launch the app again.\n" +
                                "• Some OEMs (Xiaomi MIUI, Samsung OneUI, Oppo/Vivo) aggressively sleep background services—set Battery to Unrestricted for best reliability.\n" +
                                "• Lock-Screen Security blocks sensitive personal data when the device is locked.\n" +
                                "• Ambient audio never uploads to Cloud AI unless the wake phrase triggers a real command.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        OutlinedButton(
                            onClick = { deviceManager.openBatteryOptimizationSettings() },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Android Battery Optimization Settings")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BgToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextWhite)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
