package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.prefs.AssistantSettings
import com.example.i18n.AppLanguage
import com.example.i18n.ConversationLanguageMode
import com.example.i18n.LocalizedStrings
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import com.example.voice.VoiceEngineState
import com.example.voice.VoiceGender

@Composable
fun VoiceStudioScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    voiceState: VoiceEngineState,
    onBack: () -> Unit,
    onUpdateVoice: (String, Float, Float) -> Unit,
    onPreviewVoice: (String, Float, Float) -> Unit,
    onStartEnrollment: () -> Unit,
    onStopEnrollment: () -> Unit,
    onClearEnrollment: () -> Unit
) {
    val context = LocalContext.current
    var selectedId by remember(settings.selectedVoiceProfileId) { mutableStateOf(settings.selectedVoiceProfileId) }
    var speed by remember(settings.voiceSpeed) { mutableFloatStateOf(settings.voiceSpeed) }
    var pitch by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }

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
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Device Speech Engine: ${voiceState.ttsEngineLabel}", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Text(
                                text = if (voiceState.ttsReady) "Voices are matched dynamically to actual installed Text-to-Speech voices on your device."
                                else "Device TTS engine unavailable or still initializing.",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (voiceState.ttsReady) CyanGlow else WarningAmber
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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
                                valueRange = 0.6f..1.8f
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("Voice Pitch: ${String.format("%.2fx", pitch)}", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                            Slider(
                                value = pitch,
                                onValueChange = {
                                    pitch = it
                                    onUpdateVoice(selectedId, speed, pitch)
                                },
                                valueRange = 0.6f..1.6f
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Selectable Voice Profiles (3 Feminine • 3 Masculine)",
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
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) NeonPink else BorderSubtle
                        ),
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
                                    text = "${profile.displayName} (${if (profile.gender == VoiceGender.FEMININE) "Feminine" else "Masculine"})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextWhite
                                )
                                Text(
                                    text = "${profile.styleTag} • ${if (profile.availableOnDevice) "Installed: ${profile.systemVoiceName}" else "Mapped to system fallback"}",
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

                // Owner Voice Profile Section (Section 8)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonPurple.copy(alpha = 0.4f)),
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
}

@Composable
fun LanguageSettingsScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    onBack: () -> Unit,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSelectConversationLanguage: (ConversationLanguageMode) -> Unit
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
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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
