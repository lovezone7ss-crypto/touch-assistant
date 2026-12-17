package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.VoiceEngineType
import com.example.i18n.AppLanguage
import com.example.i18n.ConversationLanguageMode
import com.example.i18n.LocalizedStrings
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import com.example.voice.ReferenceVoiceSlot
import com.example.voice.VoiceEngineState
import com.example.voice.VoiceGender

@Composable
fun VoiceStudioScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    voiceState: VoiceEngineState,
    onBack: () -> Unit,
    onSelectEngineType: (VoiceEngineType) -> Unit,
    onUpdateVoice: (String, Float, Float) -> Unit,
    onPreviewVoice: (String, Float, Float) -> Unit,
    onStopSpeaking: () -> Unit,
    onValidateElevenLabsKey: (String) -> Unit,
    onSaveReferenceVoiceId: (String, String) -> Unit,
    onToggleLanguageFallback: (Boolean) -> Unit,
    onTestLanguagePronunciation: (AppLanguage) -> Unit,
    onStartEnrollment: () -> Unit,
    onStopEnrollment: () -> Unit,
    onClearEnrollment: () -> Unit
) {
    val context = LocalContext.current
    var selectedId by remember(settings.selectedVoiceProfileId) { mutableStateOf(settings.selectedVoiceProfileId) }
    var speed by remember(settings.voiceSpeed) { mutableFloatStateOf(settings.voiceSpeed) }
    var pitch by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }
    var elevenLabsKeyDraft by remember(settings.elevenLabsApiKey) { mutableStateOf(settings.elevenLabsApiKey) }
    var editingSlot by remember { mutableStateOf<ReferenceVoiceSlot?>(null) }
    var voiceIdInput by remember { mutableStateOf("") }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartEnrollment()
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.voiceStudioTitle,
                backDescription = strings.backLabel,
                onBack = onBack,
                actions = {
                    if (voiceState.isSpeaking) {
                        IconButton(onClick = onStopSpeaking, modifier = Modifier.testTag("voice_studio_stop_speech")) {
                            Icon(Icons.Default.Stop, contentDescription = strings.stopAction, tint = ErrorCrimson)
                        }
                    }
                }
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .testTag("voice_studio_list")
            ) {
                // Active Speech Engine Selector
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Voice Provider", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VoiceEngineType.entries.forEach { engineType ->
                                    FilterChip(
                                        selected = settings.voiceEngineType == engineType,
                                        onClick = { onSelectEngineType(engineType) },
                                        label = {
                                            Text(
                                                if (engineType == VoiceEngineType.DEVICE_TTS) "Android Device TTS"
                                                else "ElevenLabs Cloud"
                                            )
                                        },
                                        modifier = Modifier.testTag("engine_${engineType.name}")
                                    )
                                }
                            }
                            Text(
                                text = "Device Engine: ${voiceState.ttsEngineLabel} • Active Output: ${voiceState.activeSpeechProvider}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (voiceState.ttsReady || settings.elevenLabsApiKey.isNotBlank()) CyanGlow else WarningAmber
                            )
                            val notice = voiceState.lastLanguageNotice ?: voiceState.lastError
                            if (!notice.isNullOrBlank()) {
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarningAmber,
                                    modifier = Modifier.testTag("voice_studio_notice")
                                )
                            }
                        }
                    }
                }

                // Speed & Pitch Controls (Pitch hidden/disabled when unsupported by ElevenLabs)
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Speaking Speed: ${String.format("%.2fx", speed)}", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                            Slider(
                                value = speed,
                                onValueChange = {
                                    speed = it
                                    onUpdateVoice(selectedId, speed, pitch)
                                },
                                valueRange = if (settings.voiceEngineType == VoiceEngineType.ELEVENLABS) 0.7f..1.2f else 0.6f..1.8f,
                                modifier = Modifier.testTag("voice_speed_slider")
                            )
                            if (voiceState.supportsPitchControl) {
                                Spacer(Modifier.height(6.dp))
                                Text("Voice Pitch: ${String.format("%.2fx", pitch)}", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                                Slider(
                                    value = pitch,
                                    onValueChange = {
                                        pitch = it
                                        onUpdateVoice(selectedId, speed, pitch)
                                    },
                                    valueRange = 0.6f..1.6f,
                                    modifier = Modifier.testTag("voice_pitch_slider")
                                )
                            } else {
                                Text(
                                    text = "Pitch slider is hidden while ElevenLabs Cloud is selected (unsupported by standard REST synthesis).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }

                // ElevenLabs Credentials Configuration Card
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Key, contentDescription = null, tint = CyanGlow)
                                Text("ElevenLabs Credentials (BYOK)", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            }
                            OutlinedTextField(
                                value = elevenLabsKeyDraft,
                                onValueChange = { elevenLabsKeyDraft = it },
                                label = { Text("ElevenLabs API Key") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("elevenlabs_apikey_input")
                            )
                            if (!voiceState.elevenLabsValidationMessage.isNullOrBlank()) {
                                val msgColor = when (voiceState.elevenLabsValidationValid) {
                                    true -> SuccessGreen
                                    false -> ErrorCrimson
                                    null -> CyanGlow
                                }
                                Text(
                                    text = voiceState.elevenLabsValidationMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = msgColor,
                                    modifier = Modifier.testTag("elevenlabs_validation_status")
                                )
                            }
                            Button(
                                onClick = { onValidateElevenLabsKey(elevenLabsKeyDraft) },
                                enabled = elevenLabsKeyDraft.isNotBlank() && !voiceState.isValidatingElevenLabs,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("elevenlabs_validate_button")
                            ) {
                                if (voiceState.isValidatingElevenLabs) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Verify Key & Sync Authorized Voices")
                            }
                        }
                    }
                }

                // 11 Reference Voice Cards — STRICT RULE: ONLY Voice Names + Selection Indicator + Preview/Availability
                item {
                    Text(
                        text = "Reference Voices",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextWhite
                    )
                }

                items(voiceState.referenceVoices, key = { it.id }) { slot ->
                    val isSelected = selectedId == slot.id
                    val isPlayable = slot.isAvailable && settings.elevenLabsApiKey.isNotBlank()
                    Surface(
                        onClick = {
                            selectedId = slot.id
                            onUpdateVoice(slot.id, speed, pitch)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceCardTop.copy(alpha = if (isSelected) 0.96f else 0.78f),
                        border = BorderStroke(1.dp, if (isSelected) NeonPink else BorderSubtle),
                        modifier = Modifier.fillMaxWidth().testTag("ref_voice_${slot.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    selectedId = slot.id
                                    onUpdateVoice(slot.id, speed, pitch)
                                }
                            )
                            Text(
                                text = slot.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite,
                                modifier = Modifier.weight(1f)
                            )
                            if (isPlayable) {
                                IconButton(
                                    onClick = {
                                        selectedId = slot.id
                                        onUpdateVoice(slot.id, speed, pitch)
                                        onSelectEngineType(VoiceEngineType.ELEVENLABS)
                                        onPreviewVoice(slot.id, speed, pitch)
                                    },
                                    modifier = Modifier.testTag("preview_ref_${slot.id}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Preview ${slot.displayName}", tint = ElectricBlue)
                                }
                            } else {
                                Text(
                                    text = "Unavailable",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarningAmber,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    voiceIdInput = slot.configuredVoiceId
                                    editingSlot = slot
                                },
                                modifier = Modifier.testTag("edit_ref_${slot.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Configure ${slot.displayName} Voice ID", tint = TextMuted)
                            }
                        }
                    }
                }

                // Device Offline Android TTS Voices
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Android Device Voices (Available Offline)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextWhite
                    )
                }

                items(voiceState.profiles, key = { it.id }) { profile ->
                    val isSelected = selectedId == profile.id
                    Surface(
                        onClick = {
                            selectedId = profile.id
                            onUpdateVoice(profile.id, speed, pitch)
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = if (isSelected) 0.96f else 0.78f),
                        border = BorderStroke(1.dp, if (isSelected) ElectricBlue else BorderSubtle),
                        modifier = Modifier.fillMaxWidth().testTag("voice_profile_${profile.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = if (profile.gender == VoiceGender.FEMININE) NeonPink else ElectricBlue
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextWhite
                                )
                                Text(
                                    text = if (profile.availableOnDevice) "Installed: ${profile.systemVoiceName}" else "System TTS Default",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (profile.availableOnDevice) CyanGlow else TextMuted
                                )
                            }
                            IconButton(
                                onClick = {
                                    selectedId = profile.id
                                    onUpdateVoice(profile.id, speed, pitch)
                                    onPreviewVoice(profile.id, speed, pitch)
                                },
                                modifier = Modifier.testTag("preview_${profile.id}")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Preview ${profile.displayName}", tint = ElectricBlue)
                            }
                        }
                    }
                }

                // Multilingual Support Verification & Pronunciation Test
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Multilingual Speech Verification", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Allow fallback voice if target language is unavailable",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Switch(
                                    checked = settings.allowVoiceLanguageFallback,
                                    onCheckedChange = onToggleLanguageFallback,
                                    modifier = Modifier.testTag("voice_lang_fallback_switch")
                                )
                            }

                            AppLanguage.entries.forEach { lang ->
                                val support = voiceState.languageSupportMap[lang.code]
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SurfaceCardBottom,
                                    border = BorderStroke(1.dp, BorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (support?.supported == true) Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = if (support?.supported == true) SuccessGreen else WarningAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${lang.displayName} (${lang.nativeName})", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                                            Text(
                                                text = support?.detail ?: "Checking engine...",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                        IconButton(
                                            onClick = { onTestLanguagePronunciation(lang) },
                                            modifier = Modifier.testTag("test_lang_tts_${lang.code}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Test ${lang.displayName}", tint = CyanGlow)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Owner Voice Profile Section (Personalization Only)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = CyanGlow)
                                Text("Owner Voice Profile (Optional Personalization)", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            }
                            Text(
                                text = "Record a 30-second voice sample for personalization only. Touch AI never uses voice recognition alone to unlock your device or authorize sensitive actions—Android Biometric/Device Credentials are always required.",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber
                            )
                            if (voiceState.isEnrollingOwnerVoice) {
                                Text(
                                    text = "Recording sample: ${voiceState.enrollmentSecondsElapsed}s / 30s — speak naturally...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyanGlow
                                )
                                LinearProgressIndicator(
                                    progress = { (voiceState.enrollmentSecondsElapsed / 30f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = onStopEnrollment,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cancel Recording")
                                }
                            } else {
                                if (settings.ownerVoiceEnrolled) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                                        Text("Enrolled (${settings.ownerVoiceDurationSec}s local profile)", style = MaterialTheme.typography.bodyMedium, color = SuccessGreen)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) onStartEnrollment()
                                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Default.Mic, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (settings.ownerVoiceEnrolled) "Re-record 30s" else "Record 30s")
                                    }
                                    if (settings.ownerVoiceEnrolled) {
                                        OutlinedButton(
                                            onClick = onClearEnrollment,
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(strings.deleteLabel)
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

    editingSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text("Configure Voice ID — ${slot.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the authorized ElevenLabs Voice ID from your ElevenLabs account, or clear to mark unavailable.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = voiceIdInput,
                        onValueChange = { voiceIdInput = it },
                        label = { Text("ElevenLabs Voice ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("dialog_voice_id_input")
                    )
                    if (voiceState.elevenLabsAccountVoices.isNotEmpty()) {
                        Text("Quick pick from verified account:", style = MaterialTheme.typography.labelSmall)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            voiceState.elevenLabsAccountVoices.take(8).forEach { accVoice ->
                                FilterChip(
                                    selected = voiceIdInput == accVoice.voiceId,
                                    onClick = { voiceIdInput = accVoice.voiceId },
                                    label = { Text(accVoice.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveReferenceVoiceId(slot.id, voiceIdInput.trim())
                    editingSlot = null
                }) {
                    Text(strings.saveLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }
}

@Composable
fun LanguageSettingsScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    onBack: () -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSelectConversationLanguage: (ConversationLanguageMode) -> Unit,
    onOpenVoiceStudio: (() -> Unit)? = null,
    onOpenPersonalization: (() -> Unit)? = null
) {
    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.languageSettingsTitle,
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (onOpenVoiceStudio != null || onOpenPersonalization != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (onOpenVoiceStudio != null) {
                            OutlinedButton(
                                onClick = onOpenVoiceStudio,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("open_voice_studio_button")
                            ) {
                                Text("Voice Studio (${String.format("%.1fx", settings.voiceSpeed)})")
                            }
                        }
                        if (onOpenPersonalization != null) {
                            OutlinedButton(
                                onClick = onOpenPersonalization,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(strings.personalizationTitle)
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(strings.appLanguageLabel, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        Text(
                            text = "Controls menus, buttons, tabs, and interface layout (Arabic enables RTL).",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        AppLanguage.entries.forEach { lang ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectAppLanguage(lang) }
                                    .testTag("app_lang_${lang.code}")
                            ) {
                                RadioButton(
                                    selected = settings.appLanguage == lang,
                                    onClick = { onSelectAppLanguage(lang) }
                                )
                                Text(
                                    text = "${lang.displayName} — ${lang.nativeName}" + if (lang.isRtl) " (RTL)" else "",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextWhite
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(strings.conversationLanguageLabel, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        Text(
                            text = "Controls AI reply language and Speech-to-Text / Text-to-Speech locale independently from App UI language.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        ConversationLanguageMode.entries.forEach { mode ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectConversationLanguage(mode) }
                                    .testTag("conv_lang_${mode.code}")
                            ) {
                                RadioButton(
                                    selected = settings.conversationLanguage == mode,
                                    onClick = { onSelectConversationLanguage(mode) }
                                )
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextWhite
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
