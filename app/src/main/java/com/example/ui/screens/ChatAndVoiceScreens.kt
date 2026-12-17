package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.ChatMessageEntity
import com.example.data.prefs.AssistantSettings
import com.example.i18n.LocalizedStrings
import com.example.ui.ChatUiState
import com.example.ui.ConfirmedActionKind
import com.example.ui.PendingBookSaveConfirmation
import com.example.ui.PendingConfirmedAction
import com.example.ui.components.CosmicBackground
import com.example.ui.components.NeonPromptInputBar
import com.example.ui.components.OrbState
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TouchAiOrb
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ProGold
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import com.example.voice.VoiceEngineState

@Composable
fun AiChatScreen(
    strings: LocalizedStrings,
    chatState: ChatUiState,
    voiceState: VoiceEngineState,
    settings: AssistantSettings,
    isOnline: Boolean,
    onBack: () -> Unit,
    onNewChat: () -> Unit,
    onSend: (String, Boolean, Bitmap?) -> Unit,
    onCancelTask: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onStopVoiceInput: () -> Unit,
    onSpeakReply: (String) -> Unit,
    onToggleFavorite: (ChatMessageEntity) -> Unit,
    onSaveToMemory: (String) -> Unit,
    onOpenCameraTask: () -> Unit,
    pendingBookSave: PendingBookSaveConfirmation? = null,
    onConfirmPendingBookSave: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDismissPendingBookSave: () -> Unit = {},
    pendingConfirmedAction: PendingConfirmedAction? = null,
    onConfirmSensitiveAction: (String?, String?) -> Unit = { _, _ -> },
    onDismissSensitiveAction: () -> Unit = {}
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var useWebSearch by remember { mutableStateOf(false) }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val listState = rememberLazyListState()

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartVoiceInput()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                attachedBitmap = bmp
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(voiceState.partialTranscript) {
        if (voiceState.isListening && voiceState.partialTranscript.isNotBlank()) {
            inputText = voiceState.partialTranscript
        }
    }

    LaunchedEffect(chatState.messages.size, chatState.streamingDraft) {
        if (chatState.messages.isNotEmpty()) {
            listState.animateScrollToItem(chatState.messages.size - 1)
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = strings.aiChatTitle,
                backDescription = strings.backLabel,
                onBack = onBack,
                actions = {
                    IconButton(onClick = onNewChat, modifier = Modifier.testTag("new_chat_button")) {
                        Icon(Icons.Default.Add, contentDescription = "New chat", tint = TextWhite)
                    }
                }
            )

            if (!isOnline) {
                Surface(
                    color = WarningAmber.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.statusOffline} — Local commands & Memory work offline; Cloud AI requires internet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                if (chatState.messages.isEmpty() && !chatState.isGenerating) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TouchAiOrb(state = OrbState.IDLE, size = 110.dp)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = strings.helloGreeting(settings.preferredName),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextWhite
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Ask anything, attach a photo, search online, or run a device command.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                items(chatState.messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        message = msg,
                        onSpeak = { onSpeakReply(msg.content) },
                        onToggleFavorite = { onToggleFavorite(msg) },
                        onSaveMemory = { onSaveToMemory(msg.content) }
                    )
                }

                if (chatState.isSearchingWeb || chatState.isGenerating) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = SurfaceCardTop.copy(alpha = 0.85f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (chatState.isSearchingWeb) "Searching live sources..." else "${chatState.activeProviderLabel.ifBlank { "Touch AI" }} • ${strings.statusProcessing}...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanGlow
                                    )
                                    Surface(
                                        onClick = onCancelTask,
                                        color = ErrorCrimson.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("cancel_ai_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.Stop, contentDescription = strings.stopAction, tint = ErrorCrimson, modifier = Modifier.size(14.dp))
                                            Text(strings.stopAction, style = MaterialTheme.typography.labelSmall, color = ErrorCrimson)
                                        }
                                    }
                                }
                                if (chatState.streamingDraft.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = chatState.streamingDraft,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextWhite
                                    )
                                }
                            }
                        }
                    }
                }

                if (chatState.errorMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ErrorCrimson.copy(alpha = 0.16f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ErrorCrimson),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = chatState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ErrorCrimson,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (!chatState.statusBanner.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SurfaceCardBottom,
                            border = androidx.compose.foundation.BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().testTag("chat_status_banner")
                        ) {
                            Text(
                                text = chatState.statusBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanGlow,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (pendingBookSave != null) {
                    item {
                        PendingBookSaveConfirmationCard(
                            pending = pendingBookSave,
                            confirmLabel = strings.saveLabel,
                            cancelLabel = strings.cancelAction,
                            onConfirm = onConfirmPendingBookSave,
                            onDismiss = onDismissPendingBookSave
                        )
                    }
                }

                if (pendingConfirmedAction != null) {
                    item {
                        PendingConfirmedActionCard(
                            pending = pendingConfirmedAction,
                            cancelLabel = strings.cancelAction,
                            onConfirm = onConfirmSensitiveAction,
                            onDismiss = onDismissSensitiveAction
                        )
                    }
                }
            }

            // Attachment preview + tool chips
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                attachedBitmap?.let { bmp ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceCardTop)
                            .padding(8.dp)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Photo attached for AI vision", style = MaterialTheme.typography.labelLarge, color = TextWhite, modifier = Modifier.weight(1f))
                        IconButton(onClick = { attachedBitmap = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove image", tint = TextMuted)
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    FilterChip(
                        selected = useWebSearch,
                        onClick = { useWebSearch = !useWebSearch },
                        label = { Text("Web Search") },
                        leadingIcon = {
                            Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        label = { Text("Photo") },
                        leadingIcon = {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenCameraTask,
                        label = { Text("Camera") },
                        leadingIcon = {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }

                NeonPromptInputBar(
                    value = inputText,
                    onValueChange = { inputText = it },
                    hint = if (voiceState.isListening) strings.listeningHint else strings.typeOrSpeakHint,
                    isListening = voiceState.isListening,
                    onSendClick = {
                        val txt = inputText
                        val bmp = attachedBitmap
                        inputText = ""
                        attachedBitmap = null
                        onSend(txt, useWebSearch, bmp)
                    },
                    onMicClick = {
                        if (voiceState.isListening) {
                            onStopVoiceInput()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onStartVoiceInput()
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    sendDescription = strings.sendLabel,
                    micDescription = strings.voiceChat
                )
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    onSpeak: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSaveMemory: () -> Unit
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            color = if (isUser) ElectricIndigo.copy(alpha = 0.36f) else SurfaceCardTop.copy(alpha = 0.92f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (isUser) NeonPurple.copy(alpha = 0.45f) else BorderSubtle
            ),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Text(
                        text = message.provider,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlow
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextWhite
                )
                if (!message.searchCitations.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceCardBottom)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Sources:\n${message.searchCitations}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                if (!isUser) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onSpeak) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak reply", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (message.favorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Favorite reply",
                                tint = if (message.favorite) ProGold else TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onSaveMemory) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save to memory", tint = NeonPurple, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceChatScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    orbState: OrbState,
    voiceState: VoiceEngineState,
    chatState: ChatUiState,
    idleRemainingSec: Int?,
    onBack: () -> Unit,
    onStartListening: () -> Unit,
    onInterruptAndListen: () -> Unit,
    onStopAll: () -> Unit,
    onOpenVoiceStudio: () -> Unit,
    pendingBookSave: PendingBookSaveConfirmation? = null,
    onConfirmPendingBookSave: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDismissPendingBookSave: () -> Unit = {},
    pendingConfirmedAction: PendingConfirmedAction? = null,
    onConfirmSensitiveAction: (String?, String?) -> Unit = { _, _ -> },
    onDismissSensitiveAction: () -> Unit = {}
) {
    val context = LocalContext.current
    var permissionDeniedNote by remember { mutableStateOf<String?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = null
            if (voiceState.isSpeaking) onInterruptAndListen() else onStartListening()
        } else {
            permissionDeniedNote = "Microphone permission is required for Voice Chat. Open Permission Center or Android Settings to enable it."
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.voiceChat,
                backDescription = strings.backLabel,
                onBack = onBack,
                actions = {
                    IconButton(onClick = onOpenVoiceStudio) {
                        Icon(Icons.Default.GraphicEq, contentDescription = strings.voiceStudioTitle, tint = CyanGlow)
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Voice Profile, Active Speech Engine & Wake Word Banner
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceDark.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${voiceState.activeSpeechProvider} • Idle: ${settings.idleTimeoutSeconds}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextWhite
                            )
                            Text(
                                text = if (settings.wakeWordEnabled) "Wake Phrase: \"${settings.wakeWordPhrase}\""
                                else "Tap Orb or Mic to speak; tap while speaking to interrupt",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        if (idleRemainingSec != null) {
                            Text(
                                text = "${idleRemainingSec}s",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanGlow
                            )
                        }
                    }
                }

                // Giant Interactive AI Orb
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TouchAiOrb(
                        state = orbState,
                        audioRmsLevel = voiceState.rmsLevel,
                        size = 228.dp,
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            when {
                                voiceState.isSpeaking -> {
                                    if (granted) onInterruptAndListen()
                                    else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                voiceState.isListening || chatState.isGenerating -> onStopAll()
                                granted -> onStartListening()
                                else -> micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                    val statusText = when {
                        voiceState.isListening -> strings.listeningHint
                        chatState.isGenerating -> "${strings.statusProcessing} (idle timer paused until done)"
                        voiceState.isSpeaking -> "${strings.statusSpeaking} — tap Interrupt to talk over"
                        else -> strings.statusIdle
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricBlue,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("voice_chat_status_text")
                    )
                }

                // Live Transcript & Reply Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val lastAssistant = chatState.messages.lastOrNull { it.role == "assistant" }?.content
                        if (voiceState.partialTranscript.isNotBlank()) {
                            Text("You: ${voiceState.partialTranscript}", style = MaterialTheme.typography.bodyLarge, color = CyanGlow)
                        }
                        if (chatState.streamingDraft.isNotBlank()) {
                            Text(chatState.streamingDraft, style = MaterialTheme.typography.bodyMedium, color = TextWhite)
                        } else if (!lastAssistant.isNullOrBlank()) {
                            Text(lastAssistant, style = MaterialTheme.typography.bodyMedium, color = TextWhite, maxLines = 5)
                        } else {
                            Text(
                                text = "Tap Speak Now to talk naturally in ${settings.conversationLanguage.label}. Active tasks will never be interrupted by the idle timeout.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                        val err = permissionDeniedNote ?: voiceState.lastLanguageNotice ?: voiceState.lastError ?: chatState.errorMessage
                        if (!err.isNullOrBlank()) {
                            Text(err, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                        }
                    }
                }

                if (pendingBookSave != null) {
                    PendingBookSaveConfirmationCard(
                        pending = pendingBookSave,
                        confirmLabel = strings.saveLabel,
                        cancelLabel = strings.cancelAction,
                        onConfirm = onConfirmPendingBookSave,
                        onDismiss = onDismissPendingBookSave
                    )
                }

                if (pendingConfirmedAction != null) {
                    PendingConfirmedActionCard(
                        pending = pendingConfirmedAction,
                        cancelLabel = strings.cancelAction,
                        onConfirm = onConfirmSensitiveAction,
                        onDismiss = onDismissSensitiveAction
                    )
                }

                // Controls Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onStopAll,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.height(50.dp).testTag("voice_stop_button")
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = strings.stopAction, tint = ErrorCrimson)
                        Spacer(Modifier.width(6.dp))
                        Text(if (voiceState.isSpeaking) "Stop Speaking" else strings.cancelAction, color = TextWhite)
                    }

                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                permissionDeniedNote = null
                                if (voiceState.isSpeaking) onInterruptAndListen() else onStartListening()
                            } else {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(Brush.horizontalGradient(listOf(NeonPink, ElectricIndigo, ElectricBlue)))
                            .testTag("voice_listen_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = TextWhite)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    voiceState.isSpeaking -> "Interrupt & Speak"
                                    voiceState.isListening -> strings.listeningHint
                                    else -> "Speak Now"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = TextWhite
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingBookSaveConfirmationCard(
    pending: PendingBookSaveConfirmation,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var bookNameDraft by remember(pending) { mutableStateOf(pending.bookName) }
    var contentDraft by remember(pending) { mutableStateOf(pending.content) }
    var isCommand by remember(pending) { mutableStateOf(pending.isCommandEntry) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.96f),
        border = androidx.compose.foundation.BorderStroke(1.dp, CyanGlow.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_book_save_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Confirm Save to Saved Book",
                style = MaterialTheme.typography.titleMedium,
                color = CyanGlow
            )
            Text(
                text = pending.reason,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            OutlinedTextField(
                value = bookNameDraft,
                onValueChange = { bookNameDraft = it },
                label = { Text("Saved Book Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pending_book_name_input")
            )
            OutlinedTextField(
                value = contentDraft,
                onValueChange = { contentDraft = it },
                label = { Text(if (isCommand) "Command to Save" else "Note to Save") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("pending_book_content_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isCommand,
                    onClick = { isCommand = false },
                    label = { Text("Note") }
                )
                FilterChip(
                    selected = isCommand,
                    onClick = { isCommand = true },
                    label = { Text("Command") }
                )
            }
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_pending_book_save_button")
                ) {
                    Text(cancelLabel)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(bookNameDraft, contentDraft, isCommand) },
                    enabled = bookNameDraft.isNotBlank() && contentDraft.isNotBlank(),
                    modifier = Modifier.testTag("confirm_pending_book_save_button")
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }
}

@Composable
internal fun PendingConfirmedActionCard(
    pending: PendingConfirmedAction,
    cancelLabel: String,
    onConfirm: (String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var recipientDraft by remember(pending.id) { mutableStateOf(pending.targetRecipient) }
    var payloadDraft by remember(pending.id) { mutableStateOf(pending.payloadText) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCardTop.copy(alpha = 0.96f),
        border = androidx.compose.foundation.BorderStroke(1.dp, WarningAmber.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_sensitive_action_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(pending.title, style = MaterialTheme.typography.titleMedium, color = WarningAmber)
            Text(pending.reason, style = MaterialTheme.typography.bodySmall, color = TextMuted)

            if (pending.kind == ConfirmedActionKind.CALL || pending.kind == ConfirmedActionKind.SMS) {
                OutlinedTextField(
                    value = recipientDraft,
                    onValueChange = { recipientDraft = it },
                    label = { Text("Recipient / Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sensitive_action_recipient_input")
                )
            }

            if (pending.kind == ConfirmedActionKind.SMS || pending.kind == ConfirmedActionKind.SHARE) {
                OutlinedTextField(
                    value = payloadDraft,
                    onValueChange = { payloadDraft = it },
                    label = { Text(if (pending.kind == ConfirmedActionKind.SMS) "Message Draft" else "Share Text") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("sensitive_action_payload_input")
                )
            }

            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_sensitive_action_button")
                ) {
                    Text(cancelLabel)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(recipientDraft, payloadDraft) },
                    modifier = Modifier.testTag("confirm_sensitive_action_button")
                ) {
                    Text(
                        when (pending.kind) {
                            ConfirmedActionKind.CALL -> "Open Dialer / Call"
                            ConfirmedActionKind.SMS -> "Open SMS Draft"
                            ConfirmedActionKind.SHARE -> "Share"
                            ConfirmedActionKind.AI_NOTIFICATION_BRIEFING,
                            ConfirmedActionKind.AI_SCREEN_SUMMARY -> "Approve & Summarize"
                        }
                    )
                }
            }
        }
    }
}

