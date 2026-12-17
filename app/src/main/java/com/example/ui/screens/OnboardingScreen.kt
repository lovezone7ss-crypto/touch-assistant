package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.automation.TouchAiAccessibilityService
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.ProviderSelectionMode
import com.example.device.DeviceControlManager
import com.example.i18n.AppLanguage
import com.example.i18n.LocalizedStrings
import com.example.ui.OnboardingKeyValidationState
import com.example.ui.components.CosmicBackground
import com.example.ui.components.OrbState
import com.example.ui.components.TouchAiOrb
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
import com.example.voice.VoiceEngineState
import com.google.firebase.auth.FirebaseUser

@Composable
fun OnboardingWizardScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    currentUser: FirebaseUser?,
    isAuthBusy: Boolean,
    authStatusMessage: String?,
    voiceState: VoiceEngineState,
    keyValidationState: OnboardingKeyValidationState,
    deviceManager: DeviceControlManager,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onSignInClick: () -> Unit,
    onValidateApiKey: (String, String) -> Unit,
    onSaveCustomProvider: (ProviderSelectionMode, String, String, String, String) -> Unit,
    onSelectVoice: (String, Float, Float) -> Unit,
    onPreviewVoice: (String, Float, Float) -> Unit,
    onSaveWakeWord: (Boolean, String, Int) -> Unit,
    onCompleteOnboarding: () -> Unit
) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    val totalSteps = 7

    BackHandler(enabled = stepIndex > 0) {
        stepIndex = (stepIndex - 1).coerceAtLeast(0)
    }

    val stepTitle = when (stepIndex) {
        0 -> strings.onboardingWelcomeTitle
        1 -> strings.onboardingSignInTitle
        2 -> strings.onboardingPermissionsTitle
        3 -> strings.onboardingAiSetupTitle
        4 -> strings.onboardingVoiceTitle
        5 -> strings.onboardingWakeTitle
        else -> strings.onboardingReadyTitle
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with Back, Step Progress, and Skip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (stepIndex > 0) {
                    IconButton(
                        onClick = { stepIndex-- },
                        modifier = Modifier.testTag("onboarding_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.onboardingBack,
                            tint = TextWhite
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "${stepIndex + 1} / $totalSteps • $stepTitle",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanGlow,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (stepIndex + 1f) / totalSteps.toFloat() },
                        color = ElectricBlue,
                        trackColor = SurfaceCardBottom,
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                TextButton(
                    onClick = {
                        if (stepIndex < totalSteps - 1) {
                            stepIndex++
                        } else {
                            onCompleteOnboarding()
                        }
                    },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(strings.onboardingSkip, color = TextMuted)
                }
            }

            // Main scrollable body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (stepIndex) {
                    0 -> WelcomeStep(
                        strings = strings,
                        settings = settings,
                        onSelectAppLanguage = onSelectAppLanguage,
                        onContinue = { stepIndex = 1 },
                        onUseLocalMode = {
                            onSaveCustomProvider(
                                ProviderSelectionMode.OFFLINE_LOCAL_ONLY,
                                settings.customProviderName,
                                settings.customProviderBaseUrl,
                                settings.customProviderModel,
                                settings.customProviderApiKey
                            )
                            onCompleteOnboarding()
                        }
                    )
                    1 -> GoogleSignInStep(
                        strings = strings,
                        currentUser = currentUser,
                        isBusy = isAuthBusy,
                        statusMessage = authStatusMessage,
                        onSignInClick = onSignInClick,
                        onContinue = { stepIndex = 2 }
                    )
                    2 -> PermissionsStep(
                        strings = strings,
                        deviceManager = deviceManager,
                        onContinue = { stepIndex = 3 }
                    )
                    3 -> AiProviderStep(
                        strings = strings,
                        settings = settings,
                        keyValidationState = keyValidationState,
                        onValidateApiKey = onValidateApiKey,
                        onSaveCustomProvider = onSaveCustomProvider,
                        onContinue = { stepIndex = 4 }
                    )
                    4 -> VoiceSelectionStep(
                        strings = strings,
                        settings = settings,
                        voiceState = voiceState,
                        onSelectVoice = onSelectVoice,
                        onPreviewVoice = onPreviewVoice,
                        onContinue = { stepIndex = 5 }
                    )
                    5 -> WakeWordStep(
                        strings = strings,
                        settings = settings,
                        onSaveWakeWord = onSaveWakeWord,
                        onContinue = { stepIndex = 6 }
                    )
                    else -> ReadyStep(
                        strings = strings,
                        settings = settings,
                        currentUser = currentUser,
                        onFinish = onCompleteOnboarding
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    onSelectAppLanguage: (AppLanguage) -> Unit,
    onContinue: () -> Unit,
    onUseLocalMode: () -> Unit
) {
    Spacer(Modifier.height(6.dp))
    TouchAiOrb(state = OrbState.IDLE, size = 156.dp, modifier = Modifier.testTag("onboarding_orb"))
    Text(
        text = "${strings.appTitlePrefix} ${strings.appTitleSuffix}",
        style = MaterialTheme.typography.headlineMedium,
        color = TextWhite,
        textAlign = TextAlign.Center
    )
    Text(
        text = "A calm, voice-first Android assistant built around speed, clear permissions, and offline-ready device control.",
        style = MaterialTheme.typography.bodyLarge,
        color = TextMuted,
        textAlign = TextAlign.Center
    )

    // Language quick selector
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.appLanguageLabel, style = MaterialTheme.typography.labelLarge, color = CyanGlow)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(AppLanguage.ENGLISH, AppLanguage.BENGALI, AppLanguage.ARABIC).forEach { lang ->
                    FilterChip(
                        selected = settings.appLanguage == lang,
                        onClick = { onSelectAppLanguage(lang) },
                        label = { Text(lang.nativeName) },
                        modifier = Modifier.testTag("onboarding_lang_${lang.code}")
                    )
                }
            }
        }
    }

    Button(
        onClick = onContinue,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("onboarding_continue_button")
    ) {
        Text(strings.onboardingNext, fontWeight = FontWeight.SemiBold)
    }

    OutlinedButton(
        onClick = onUseLocalMode,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("onboarding_local_mode_button")
    ) {
        Icon(Icons.Default.Security, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(strings.onboardingUseLocalMode, color = TextWhite)
    }
}

@Composable
private fun GoogleSignInStep(
    strings: LocalizedStrings,
    currentUser: FirebaseUser?,
    isBusy: Boolean,
    statusMessage: String?,
    onSignInClick: () -> Unit,
    onContinue: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceCardTop.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.AccountCircle, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(32.dp))
                Column {
                    Text(strings.onboardingSignInTitle, style = MaterialTheme.typography.titleLarge, color = TextWhite)
                    Text(
                        text = if (currentUser != null) currentUser.email ?: "Signed In" else "Optional cloud backup & sync",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (currentUser != null) SuccessGreen else TextMuted
                    )
                }
            }
            Text(
                text = "Sign in with Google to sync your Memory Center, Saved Books, and Preferences across devices. You can also skip and use Touch AI completely offline or in Local Mode.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            if (!statusMessage.isNullOrBlank()) {
                Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = CyanGlow)
            }
            if (currentUser == null) {
                Button(
                    onClick = onSignInClick,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("onboarding_google_signin_button")
                ) {
                    if (isBusy) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text(strings.signInWithGoogle, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    Button(
        onClick = onContinue,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("onboarding_continue_button")
    ) {
        Text(if (currentUser != null) strings.onboardingNext else strings.onboardingUseLocalMode)
    }
}

@Composable
private fun PermissionsStep(
    strings: LocalizedStrings,
    deviceManager: DeviceControlManager,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTick++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshTick++ }

    val micGranted = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val notifGranted = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val accessibilityEnabled = remember(refreshTick) {
        TouchAiAccessibilityService.isServiceEnabled(context)
    }

    Text(
        text = "Permissions are always optional and clearly explained. Camera is NOT requested here and only opens when you start a Camera task.",
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted
    )

    OnboardingPermissionRow(
        icon = Icons.Default.Mic,
        title = "Microphone",
        purpose = "Used only when you tap Mic or enable explicit voice features.",
        granted = micGranted,
        actionLabel = if (micGranted) "Granted" else "Allow Mic",
        onClick = { if (!micGranted) micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
        testTag = "onboarding_perm_mic"
    )
    OnboardingPermissionRow(
        icon = Icons.Default.Notifications,
        title = "Notifications",
        purpose = "Shows active assistant listening or task cancellation notifications.",
        granted = notifGranted,
        actionLabel = if (notifGranted) "Granted" else "Allow Notifications",
        onClick = {
            if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                deviceManager.openNotificationSettings()
            }
        },
        testTag = "onboarding_perm_notif"
    )
    OnboardingPermissionRow(
        icon = Icons.Default.AccessibilityNew,
        title = "Accessibility (Optional)",
        purpose = "Enables user-approved navigation (Back, Home, Scroll) with instant touch-to-cancel.",
        granted = accessibilityEnabled,
        actionLabel = if (accessibilityEnabled) "Enabled" else "Open Settings",
        onClick = { deviceManager.openAccessibilitySettings() },
        testTag = "onboarding_perm_accessibility"
    )
    OnboardingPermissionRow(
        icon = Icons.Default.BatterySaver,
        title = "Background Assistant",
        purpose = "Manage Android battery optimization if you later use background assistant operations.",
        granted = false,
        actionLabel = "Battery Settings",
        onClick = { deviceManager.openBatteryOptimizationSettings() },
        testTag = "onboarding_perm_background",
        showStatusIcon = false
    )

    Button(
        onClick = onContinue,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("onboarding_continue_button")
    ) {
        Text(strings.onboardingNext)
    }
}

@Composable
private fun OnboardingPermissionRow(
    icon: ImageVector,
    title: String,
    purpose: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    testTag: String,
    showStatusIcon: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, if (granted) SuccessGreen.copy(alpha = 0.5f) else BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background((if (granted) SuccessGreen else ElectricBlue).copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = if (granted) SuccessGreen else ElectricBlue, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    if (showStatusIcon && granted) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Granted", tint = SuccessGreen, modifier = Modifier.size(16.dp))
                    }
                }
                Text(purpose, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun AiProviderStep(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    keyValidationState: OnboardingKeyValidationState,
    onValidateApiKey: (String, String) -> Unit,
    onSaveCustomProvider: (ProviderSelectionMode, String, String, String, String) -> Unit,
    onContinue: () -> Unit
) {
    var baseUrlDraft by rememberSaveable { mutableStateOf(settings.customProviderBaseUrl) }
    var apiKeyDraft by rememberSaveable { mutableStateOf(settings.customProviderApiKey) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceCardTop.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.SmartToy, contentDescription = null, tint = SuccessGreen)
                Text("Built-in Firebase Gemini (Active)", style = MaterialTheme.typography.titleMedium, color = TextWhite)
            }
            Text(
                text = "Touch AI already includes Gemini 4 Hydrogen with automatic Gemini 3.5 Flash Lite failover secured via Firebase App Check — no personal API key required.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceCardTop.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Optional: Personal Gemini / BYOK API Key", style = MaterialTheme.typography.titleMedium, color = TextWhite)
            Text(
                text = "Want to connect your own Gemini or OpenAI-compatible key? Paste it below to run live endpoint validation and encrypt it in Android Keystore.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            OutlinedTextField(
                value = baseUrlDraft,
                onValueChange = { baseUrlDraft = it },
                label = { Text("Endpoint URL (blank = Gemini API)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_baseurl_input")
            )
            OutlinedTextField(
                value = apiKeyDraft,
                onValueChange = { apiKeyDraft = it },
                label = { Text("Personal API Key (Optional)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_apikey_input")
            )

            if (!keyValidationState.message.isNullOrBlank()) {
                val color = when (keyValidationState.isValid) {
                    true -> SuccessGreen
                    false -> ErrorCrimson
                    null -> CyanGlow
                }
                Text(
                    text = keyValidationState.message,
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    modifier = Modifier.testTag("onboarding_key_validation_message")
                )
            }

            OutlinedButton(
                onClick = { onValidateApiKey(apiKeyDraft, baseUrlDraft) },
                enabled = apiKeyDraft.isNotBlank() && !keyValidationState.isValidating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("onboarding_validate_key_button")
            ) {
                if (keyValidationState.isValidating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Validate API Key Live")
            }
        }
    }

    Button(
        onClick = {
            if (apiKeyDraft.isNotBlank() && keyValidationState.isValid == true) {
                onSaveCustomProvider(
                    ProviderSelectionMode.CUSTOM_BYOK_FIRST,
                    settings.customProviderName,
                    baseUrlDraft.ifBlank { "https://generativelanguage.googleapis.com/v1beta" },
                    settings.customProviderModel,
                    apiKeyDraft
                )
            }
            onContinue()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("onboarding_continue_button")
    ) {
        Text(strings.onboardingNext)
    }
}

@Composable
private fun VoiceSelectionStep(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    voiceState: VoiceEngineState,
    onSelectVoice: (String, Float, Float) -> Unit,
    onPreviewVoice: (String, Float, Float) -> Unit,
    onContinue: () -> Unit
) {
    var selectedId by remember(settings.selectedVoiceProfileId) { mutableStateOf(settings.selectedVoiceProfileId) }

    Text(
        text = "Choose a clear voice for spoken replies. Tap Preview to hear the Android Text-to-Speech output.",
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted
    )

    voiceState.profiles.forEach { profile ->
        val isSelected = selectedId == profile.id
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfaceCardTop.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, if (isSelected) ElectricBlue else BorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    selectedId = profile.id
                    onSelectVoice(profile.id, settings.voiceSpeed, settings.voicePitch)
                }
                .testTag("onboarding_voice_${profile.id}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = isSelected,
                    onClick = {
                        selectedId = profile.id
                        onSelectVoice(profile.id, settings.voiceSpeed, settings.voicePitch)
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                    Text(profile.styleTag, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                OutlinedButton(
                    onClick = {
                        selectedId = profile.id
                        onSelectVoice(profile.id, settings.voiceSpeed, settings.voicePitch)
                        onPreviewVoice(profile.id, settings.voiceSpeed, settings.voicePitch)
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Preview ${profile.displayName}", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Preview")
                }
            }
        }
    }

    Button(
        onClick = onContinue,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("onboarding_continue_button")
    ) {
        Text(strings.onboardingNext)
    }
}

@Composable
private fun WakeWordStep(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    onSaveWakeWord: (Boolean, String, Int) -> Unit,
    onContinue: () -> Unit
) {
    var wakeEnabled by rememberSaveable { mutableStateOf(settings.wakeWordEnabled) }
    var wakePhrase by rememberSaveable { mutableStateOf(settings.wakeWordPhrase.ifBlank { "Hey Touch" }) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceCardTop.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = CyanGlow)
                Text("Wake Phrase Configuration", style = MaterialTheme.typography.titleMedium, color = TextWhite)
            }
            Text(
                text = "Your default wake phrase is \"Hey Touch\". Microphone monitoring is never activated automatically without your consent.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            val wakeValidation = remember(wakePhrase) {
                com.example.voice.WakeWordMatcher.validateWakePhrase(wakePhrase)
            }
            OutlinedTextField(
                value = wakePhrase,
                onValueChange = { wakePhrase = it },
                label = { Text("Wake Phrase") },
                isError = !wakeValidation.valid,
                supportingText = {
                    Text(
                        text = wakeValidation.errorMessage
                            ?: "Matches spoken SpeechRecognizer transcripts for \"${wakeValidation.normalizedPhrase}\".",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (wakeValidation.valid) TextMuted else ErrorCrimson
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_wake_phrase_input")
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Enable In-App Wake Standby", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                    Text("Works only when you permit microphone use.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                Switch(
                    checked = wakeEnabled,
                    onCheckedChange = { wakeEnabled = it },
                    modifier = Modifier.testTag("onboarding_wake_switch")
                )
            }
        }
    }

    Button(
        onClick = {
            val effectivePhrase = com.example.voice.WakeWordMatcher.resolveEffectivePhrase(wakePhrase)
            onSaveWakeWord(wakeEnabled, effectivePhrase, settings.idleTimeoutSeconds)
            onContinue()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("onboarding_continue_button")
    ) {
        Text(strings.onboardingNext)
    }
}

@Composable
private fun ReadyStep(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    currentUser: FirebaseUser?,
    onFinish: () -> Unit
) {
    TouchAiOrb(state = OrbState.SPEAKING, size = 148.dp)
    Text(
        text = strings.onboardingReadyTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = TextWhite,
        textAlign = TextAlign.Center
    )
    Text(
        text = "Here is what works online and offline in Touch AI Assistant:",
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
        textAlign = TextAlign.Center
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.CloudDone, contentDescription = null, tint = ElectricBlue)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Online Mode", style = MaterialTheme.typography.titleSmall, color = CyanGlow)
                Text(
                    text = "Gemini cloud reasoning, multimodal photo Q&A, live web search, and ${if (currentUser != null) "active Google cloud sync." else "optional Google cloud sync."}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.CloudOff, contentDescription = null, tint = SuccessGreen)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Offline / Local Mode", style = MaterialTheme.typography.titleSmall, color = SuccessGreen)
                Text(
                    text = "Flashlight torch, battery telemetry, device clock, calculator, dialer, Saved Books, and local Memory Center.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCardBottom,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(18.dp))
            Text(
                text = "Wake Phrase: \"${settings.wakeWordPhrase}\" • Non-Destructive Protection Active",
                style = MaterialTheme.typography.labelMedium,
                color = TextWhite
            )
        }
    }

    Button(
        onClick = onFinish,
        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.Black),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("onboarding_finish_button")
    ) {
        Text(strings.onboardingFinish, fontWeight = FontWeight.Bold)
    }
}
