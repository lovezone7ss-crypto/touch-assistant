package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiOrchestrator
import com.example.ai.AiStreamEvent
import com.example.automation.AutomationState
import com.example.automation.TouchAiAccessibilityService
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.launchInteractiveGoogleSignIn
import com.example.data.cloud.performFirebaseSignOut
import com.example.data.local.AuditLogEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.local.SavedBookEntity
import com.example.data.local.TouchAiDatabase
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.PersonalityMode
import com.example.data.prefs.ProviderSelectionMode
import com.example.data.prefs.RegionalSpeechStyle
import com.example.data.prefs.SettingsStore
import com.example.data.prefs.VoiceEngineType
import com.example.device.DeviceControlManager
import com.example.device.DeviceTelemetry
import com.example.device.InstalledAppSummary
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.i18n.ConversationLanguageMode
import com.example.i18n.LocalizedStrings
import com.example.search.OnlineSearchRepository
import com.example.search.OnlineSearchResponse
import com.example.search.SearchResultItem
import com.example.security.CommandPolicyResult
import com.example.security.SecurityPolicyEngine
import com.example.ui.components.OrbState
import com.example.voice.BackgroundAssistantService
import com.example.voice.BackgroundServiceState
import com.example.voice.VoiceEngine
import com.example.voice.VoiceEngineState
import com.example.voice.WakeWordMatcher
import com.example.voice.referenceVoiceNames
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ChatUiState(
    val activeConversationId: String? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val streamingDraft: String = "",
    val activeProviderLabel: String = "",
    val isGenerating: Boolean = false,
    val isSearchingWeb: Boolean = false,
    val errorMessage: String? = null,
    val statusBanner: String? = null
)

data class SearchUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val isSummarizing: Boolean = false,
    val results: List<SearchResultItem> = emptyList(),
    val aiSummary: String = "",
    val errorMessage: String? = null
)

data class OnboardingKeyValidationState(
    val isValidating: Boolean = false,
    val isValid: Boolean? = null,
    val message: String? = null
)

class TouchAiViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val db = TouchAiDatabase.getInstance(appContext)
    private val dao = db.touchAiDao()
    val settingsStore = SettingsStore(appContext)
    val voiceEngine = VoiceEngine(appContext)
    val deviceManager = DeviceControlManager(appContext)
    val searchRepo = OnlineSearchRepository(appContext)
    val aiOrchestrator = AiOrchestrator()
    private val cloudSyncRepo by lazy { CloudSyncRepository(appContext) }

    val settings: StateFlow<AssistantSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AssistantSettings())

    val voiceState: StateFlow<VoiceEngineState> = voiceEngine.state
    val backgroundServiceState: StateFlow<BackgroundServiceState> = BackgroundAssistantService.serviceState
    val automationState: StateFlow<AutomationState> = TouchAiAccessibilityService.automationState

    val memories: StateFlow<List<MemoryEntity>> = dao.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = dao.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<FavoriteEntity>> = dao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = dao.observeAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedBooks: StateFlow<List<SavedBookEntity>> = dao.observeSavedBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSettingsLoaded = MutableStateFlow(false)
    val isSettingsLoaded: StateFlow<Boolean> = _isSettingsLoaded.asStateFlow()

    private val _currentUser = MutableStateFlow(Firebase.auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _authStatusMessage = MutableStateFlow<String?>(null)
    val authStatusMessage: StateFlow<String?> = _authStatusMessage.asStateFlow()

    private val _isAuthBusy = MutableStateFlow(false)
    val isAuthBusy: StateFlow<Boolean> = _isAuthBusy.asStateFlow()

    private val _chatState = MutableStateFlow(ChatUiState())
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _onboardingKeyState = MutableStateFlow(OnboardingKeyValidationState())
    val onboardingKeyState: StateFlow<OnboardingKeyValidationState> = _onboardingKeyState.asStateFlow()

    private val _telemetry = MutableStateFlow(deviceManager.readTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppSummary>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppSummary>> = _installedApps.asStateFlow()

    private val _isDeviceLocked = MutableStateFlow(SecurityPolicyEngine.isDeviceLocked(appContext))
    val isDeviceLocked: StateFlow<Boolean> = _isDeviceLocked.asStateFlow()

    private val _voiceIdleRemainingSec = MutableStateFlow<Int?>(null)
    val voiceIdleRemainingSec: StateFlow<Int?> = _voiceIdleRemainingSec.asStateFlow()

    private val _providerTestStatus = MutableStateFlow<String?>(null)
    val providerTestStatus: StateFlow<String?> = _providerTestStatus.asStateFlow()

    private var activeAiJob: Job? = null
    private var activeMessagesJob: Job? = null
    private var idleTimerJob: Job? = null
    private var activeVoiceSessionLoop: Boolean = false

    val strings: StateFlow<LocalizedStrings> = settings
        .combine(_telemetry) { s, _ -> AppStrings.forLanguage(s.appLanguage) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppStrings.forLanguage(AppLanguage.ENGLISH))

    val orbState: StateFlow<OrbState> = combine(
        voiceState,
        _chatState,
        _telemetry,
        settings
    ) { voice, chat, tel, s ->
        when {
            voice.isListening -> OrbState.LISTENING
            chat.isGenerating || chat.isSearchingWeb -> OrbState.PROCESSING
            voice.isSpeaking -> OrbState.SPEAKING
            !tel.isOnline || chat.errorMessage != null -> OrbState.ERROR_OR_OFFLINE
            s.wakeWordEnabled -> OrbState.BACKGROUND_LISTENING
            else -> OrbState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OrbState.IDLE)

    init {
        viewModelScope.launch {
            settingsStore.ensureTouchAiId()
            val firstSettings = settingsStore.settingsFlow.first()
            voiceEngine.syncWithSettings(firstSettings)
            _isSettingsLoaded.value = true
            refreshDeviceState()
            settingsStore.settingsFlow.collectLatest { latest ->
                voiceEngine.syncWithSettings(latest)
            }
        }
        viewModelScope.launch {
            Firebase.auth.authStateFlow().collectLatest { user ->
                _currentUser.value = user
                if (user != null && settings.value.cloudSyncEnabled) {
                    syncFromCloudOnSignIn(user)
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(5000)
                _telemetry.value = deviceManager.readTelemetry()
                _isDeviceLocked.value = SecurityPolicyEngine.isDeviceLocked(appContext)
            }
        }
    }

    fun refreshDeviceState() {
        _telemetry.value = deviceManager.readTelemetry()
        _isDeviceLocked.value = SecurityPolicyEngine.isDeviceLocked(appContext)
        _installedApps.value = deviceManager.getInstalledLaunchableApps()
        val s = settings.value
        voiceEngine.refreshAvailableVoices(voiceEngine.resolveLocale(s.conversationLanguage, s.appLanguage))
    }

    fun openConversation(conversationId: String?) {
        activeMessagesJob?.cancel()
        if (conversationId == null) {
            _chatState.value = ChatUiState(activeConversationId = null, messages = emptyList())
            return
        }
        _chatState.value = _chatState.value.copy(activeConversationId = conversationId, errorMessage = null)
        activeMessagesJob = viewModelScope.launch {
            dao.observeMessages(conversationId).collectLatest { list ->
                _chatState.value = _chatState.value.copy(messages = list)
            }
        }
    }

    fun startNewConversation() {
        activeMessagesJob?.cancel()
        _chatState.value = ChatUiState(activeConversationId = null, messages = emptyList())
    }

    fun sendPrompt(
        rawPrompt: String,
        useWebSearch: Boolean = false,
        speakReply: Boolean = false,
        attachedImage: Bitmap? = null
    ) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isBlank() && attachedImage == null) return

        val prompt = trimmed.ifBlank { "Analyze this photo and help me with pose, framing, or details." }
        cancelIdleCountdown()
        activeAiJob?.cancel()

        activeAiJob = viewModelScope.launch {
            val currentSettings = settings.value
            val lockedNow = SecurityPolicyEngine.isDeviceLocked(appContext)
            _isDeviceLocked.value = lockedNow

            // 1. Security Policy Gate (Non-Destructive Data Protection + Lock Screen)
            val policy = SecurityPolicyEngine.evaluateCommand(prompt, lockedNow)
            when (policy) {
                is CommandPolicyResult.BlockedDestructive -> {
                    recordAuditLog("BLOCKED_DESTRUCTIVE", "${policy.protectedCategory}: $prompt", true)
                    appendSystemExchange(prompt, policy.reason, "Security Policy Engine", speakReply)
                    return@launch
                }
                is CommandPolicyResult.BlockedLockScreen -> {
                    recordAuditLog("LOCK_SCREEN_RESTRICTED", prompt, true)
                    appendSystemExchange(prompt, policy.reason, "Lock-Screen Security", speakReply)
                    return@launch
                }
                is CommandPolicyResult.RequiresConfirmation, CommandPolicyResult.Allowed -> Unit
            }

            // 2. Ensure conversation exists
            val convId = ensureActiveConversation(
                titleSeed = prompt.take(54),
                langCode = currentSettings.appLanguage.code
            )

            val userMsg = ChatMessageEntity(
                conversationId = convId,
                role = "user",
                content = prompt,
                provider = "User"
            )
            dao.upsertMessage(userMsg)

            // 3. Check "Remember this..." Memory command
            val rememberPair = aiOrchestrator.extractRememberIntent(prompt)
            if (rememberPair != null) {
                val mem = MemoryEntity(
                    category = MemoryCategory.PERSONAL_FACT.name,
                    title = rememberPair.first,
                    content = rememberPair.second,
                    pinned = true,
                    source = "assistant"
                )
                saveMemoryItem(mem)
                val confirm = "Saved to your Memory Center: \"${mem.content}\"."
                val replyMsg = ChatMessageEntity(
                    conversationId = convId,
                    role = "assistant",
                    content = confirm,
                    provider = "Memory Center"
                )
                dao.upsertMessage(replyMsg)
                updateConversationSummary(convId, confirm, "Memory Center")
                if (speakReply) speakText(confirm) else startVoiceIdleCountdownIfNeeded()
                return@launch
            }

            // 4. Try legitimate Local Android Device Command (works offline & online!)
            val localCmd = deviceManager.tryHandleLocalDeviceCommand(prompt) { action ->
                TouchAiAccessibilityService.runSafeAction(action)
            }
            if (localCmd.handled) {
                refreshDeviceState()
                val replyMsg = ChatMessageEntity(
                    conversationId = convId,
                    role = "assistant",
                    content = localCmd.replyText,
                    provider = "Android Device Control"
                )
                dao.upsertMessage(replyMsg)
                updateConversationSummary(convId, localCmd.replyText, "Android Device Control")
                if (speakReply) speakText(localCmd.replyText) else startVoiceIdleCountdownIfNeeded()
                return@launch
            }

            // 5. Optional Online Search before AI reasoning
            val onlineNow = deviceManager.isNetworkOnline()
            _telemetry.value = deviceManager.readTelemetry()
            var citations: List<SearchResultItem> = emptyList()
            if (useWebSearch) {
                _chatState.value = _chatState.value.copy(isSearchingWeb = true, errorMessage = null)
                val searchRes = searchRepo.search(prompt, currentSettings.appLanguage.code)
                citations = searchRes.results
                _chatState.value = _chatState.value.copy(isSearchingWeb = false)
            }

            // 6. Stream through Central AI Orchestrator
            _chatState.value = _chatState.value.copy(
                isGenerating = true,
                streamingDraft = "",
                errorMessage = null,
                statusBanner = null
            )

            val historySnapshot = dao.getMessagesOnce(convId)
            val memoriesSnapshot = dao.getMemoriesOnce()

            var finalContent = ""
            var finalProvider = "Firebase Gemini"
            var failedError: String? = null

            aiOrchestrator.streamChatReply(
                userPrompt = prompt,
                historyMessages = historySnapshot,
                settings = currentSettings,
                memories = memoriesSnapshot,
                isOnline = onlineNow,
                attachedImage = attachedImage,
                searchResults = citations
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.Partial -> {
                        _chatState.value = _chatState.value.copy(
                            streamingDraft = event.accumulatedText,
                            activeProviderLabel = event.providerLabel
                        )
                    }
                    is AiStreamEvent.Completed -> {
                        finalContent = event.fullText
                        finalProvider = event.providerLabel
                    }
                    is AiStreamEvent.Error -> {
                        failedError = event.message
                        finalProvider = event.providerLabel
                    }
                }
            }

            _chatState.value = _chatState.value.copy(
                isGenerating = false,
                streamingDraft = "",
                activeProviderLabel = finalProvider,
                errorMessage = failedError
            )

            if (finalContent.isNotBlank()) {
                val citationText = if (citations.isNotEmpty()) {
                    citations.joinToString("\n") { "${it.title} — ${it.url}" }
                } else null

                val assistantMsg = ChatMessageEntity(
                    conversationId = convId,
                    role = "assistant",
                    content = finalContent,
                    provider = finalProvider,
                    searchCitations = citationText
                )
                dao.upsertMessage(assistantMsg)
                updateConversationSummary(convId, finalContent, finalProvider)

                if (speakReply) {
                    speakText(finalContent)
                } else {
                    startVoiceIdleCountdownIfNeeded()
                }
            } else {
                startVoiceIdleCountdownIfNeeded()
            }
        }
    }

    private suspend fun ensureActiveConversation(titleSeed: String, langCode: String): String {
        val currentId = _chatState.value.activeConversationId
        if (currentId != null) return currentId
        val newId = UUID.randomUUID().toString()
        val conv = ConversationEntity(
            id = newId,
            title = titleSeed.ifBlank { "New Conversation" },
            languageCode = langCode
        )
        dao.upsertConversation(conv)
        openConversation(newId)
        return newId
    }

    private suspend fun updateConversationSummary(convId: String, preview: String, provider: String) {
        val conv = dao.getConversationById(convId) ?: return
        val count = dao.getMessagesOnce(convId).size
        val updated = conv.copy(
            providerUsed = provider,
            messageCount = count,
            lastMessagePreview = preview.take(180),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertConversation(updated)
        if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
            val msgs = dao.getMessagesOnce(convId)
            cloudSyncRepo.syncConversation(updated, msgs)
        }
    }

    private suspend fun appendSystemExchange(prompt: String, reply: String, provider: String, speakReply: Boolean) {
        val convId = ensureActiveConversation(prompt.take(54), settings.value.appLanguage.code)
        dao.upsertMessage(ChatMessageEntity(conversationId = convId, role = "user", content = prompt, provider = "User"))
        dao.upsertMessage(ChatMessageEntity(conversationId = convId, role = "assistant", content = reply, provider = provider))
        updateConversationSummary(convId, reply, provider)
        if (speakReply) speakText(reply) else startVoiceIdleCountdownIfNeeded()
    }

    fun cancelActiveAiTask() {
        activeAiJob?.cancel()
        activeAiJob = null
        voiceEngine.stopSpeaking()
        voiceEngine.stopListening()
        cancelIdleCountdown()
        activeVoiceSessionLoop = false
        _chatState.value = _chatState.value.copy(
            isGenerating = false,
            isSearchingWeb = false,
            streamingDraft = "",
            statusBanner = "Task cancelled."
        )
    }

    fun startVoiceTurn(autoLoop: Boolean = false) {
        activeVoiceSessionLoop = autoLoop
        cancelIdleCountdown()
        val s = settings.value
        val locale = voiceEngine.resolveLocale(s.conversationLanguage, s.appLanguage)
        voiceEngine.startListening(
            locale = locale,
            onPartial = { },
            onFinal = { transcript ->
                val cleanedPrompt = stripWakePrefixIfPresent(transcript, s.wakeWordPhrase)
                if (cleanedPrompt.isNotBlank()) {
                    sendPrompt(cleanedPrompt, useWebSearch = false, speakReply = true)
                } else {
                    startVoiceIdleCountdownIfNeeded()
                }
            },
            onError = {
                startVoiceIdleCountdownIfNeeded()
            }
        )
    }

    fun interruptAndStartVoiceTurn() {
        activeVoiceSessionLoop = true
        cancelIdleCountdown()
        val s = settings.value
        val locale = voiceEngine.resolveLocale(s.conversationLanguage, s.appLanguage)
        voiceEngine.interruptAndStartListening(
            locale = locale,
            onPartial = { },
            onFinal = { transcript ->
                val cleanedPrompt = stripWakePrefixIfPresent(transcript, s.wakeWordPhrase)
                if (cleanedPrompt.isNotBlank()) {
                    sendPrompt(cleanedPrompt, useWebSearch = false, speakReply = true)
                } else {
                    startVoiceIdleCountdownIfNeeded()
                }
            },
            onError = {
                startVoiceIdleCountdownIfNeeded()
            }
        )
    }

    private fun stripWakePrefixIfPresent(transcript: String, wakePhrase: String): String {
        val match = WakeWordMatcher.matchWakePhrase(transcript, wakePhrase)
        return if (match.matched) match.trailingCommand else transcript
    }

    fun stopVoiceTurn() {
        activeVoiceSessionLoop = false
        cancelIdleCountdown()
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
    }

    fun speakText(text: String) {
        val s = settings.value
        val locale = voiceEngine.resolveLocale(s.conversationLanguage, s.appLanguage)
        voiceEngine.speakWithSettings(
            text = text,
            settings = s,
            locale = locale,
            onDone = {
                // Idle timeout ONLY begins after the active task/speech completes!
                startVoiceIdleCountdownIfNeeded()
            }
        )
    }

    private fun startVoiceIdleCountdownIfNeeded() {
        if (!activeVoiceSessionLoop) {
            _voiceIdleRemainingSec.value = null
            return
        }
        // CRITICAL RULE: Never run idle countdown while AI or TTS or Automation is active
        if (_chatState.value.isGenerating || voiceState.value.isSpeaking || automationState.value.isAutomationRunning) {
            return
        }
        idleTimerJob?.cancel()
        idleTimerJob = viewModelScope.launch {
            val total = settings.value.idleTimeoutSeconds
            for (sec in total downTo 1) {
                if (_chatState.value.isGenerating || voiceState.value.isSpeaking || automationState.value.isAutomationRunning) {
                    _voiceIdleRemainingSec.value = null
                    return@launch
                }
                _voiceIdleRemainingSec.value = sec
                delay(1000)
            }
            _voiceIdleRemainingSec.value = null
            activeVoiceSessionLoop = false
            voiceEngine.stopListening()
        }
    }

    private fun cancelIdleCountdown() {
        idleTimerJob?.cancel()
        idleTimerJob = null
        _voiceIdleRemainingSec.value = null
    }

    // Online Search Screen
    fun runOnlineSearch(query: String, alsoSummarize: Boolean = true) {
        viewModelScope.launch {
            _searchState.value = SearchUiState(query = query, isLoading = true)
            val resp: OnlineSearchResponse = searchRepo.search(query, settings.value.appLanguage.code)
            if (resp.results.isEmpty()) {
                _searchState.value = SearchUiState(
                    query = query,
                    isLoading = false,
                    errorMessage = resp.errorMessage ?: "No results found."
                )
                return@launch
            }
            _searchState.value = SearchUiState(
                query = query,
                isLoading = false,
                isSummarizing = alsoSummarize,
                results = resp.results
            )
            if (alsoSummarize && settings.value.providerMode != ProviderSelectionMode.OFFLINE_LOCAL_ONLY) {
                val summaryPrompt = "Summarize ONLY the retrieved sources below accurately in 3-4 concise bullet points. Clearly state these are summarized from the retrieved sources:\n" +
                    resp.results.joinToString("\n") { "- ${it.title}: ${it.snippet}" }
                val buffer = StringBuilder()
                aiOrchestrator.streamChatReply(
                    userPrompt = summaryPrompt,
                    historyMessages = emptyList(),
                    settings = settings.value,
                    memories = emptyList(),
                    isOnline = deviceManager.isNetworkOnline()
                ).collect { ev ->
                    when (ev) {
                        is AiStreamEvent.Partial -> {
                            _searchState.value = _searchState.value.copy(aiSummary = ev.accumulatedText)
                        }
                        is AiStreamEvent.Completed -> {
                            buffer.append(ev.fullText)
                            _searchState.value = _searchState.value.copy(
                                isSummarizing = false,
                                aiSummary = buffer.toString()
                            )
                        }
                        is AiStreamEvent.Error -> {
                            _searchState.value = _searchState.value.copy(
                                isSummarizing = false,
                                aiSummary = "Summary unavailable (${ev.message}). Retrieved sources are listed below."
                            )
                        }
                    }
                }
            }
        }
    }

    // Memory Center CRUD
    fun saveMemoryItem(memory: MemoryEntity) {
        viewModelScope.launch {
            val updated = memory.copy(updatedAt = System.currentTimeMillis())
            dao.upsertMemory(updated)
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                cloudSyncRepo.syncMemory(updated)
            }
        }
    }

    fun deleteMemoryItem(id: String) {
        viewModelScope.launch {
            dao.deleteMemoryById(id)
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                cloudSyncRepo.deleteCloudMemory(id)
            }
        }
    }

    fun exportMemoryJson(): String {
        val array = JSONArray()
        memories.value.forEach { m ->
            array.put(
                JSONObject()
                    .put("id", m.id)
                    .put("category", m.category)
                    .put("title", m.title)
                    .put("content", m.content)
                    .put("pinned", m.pinned)
                    .put("source", m.source)
                    .put("updatedAt", m.updatedAt)
            )
        }
        return JSONObject()
            .put("app", "Touch AI Assistant")
            .put("touchAiId", settings.value.touchAiId)
            .put("exportedAt", System.currentTimeMillis())
            .put("memories", array)
            .toString(2)
    }

    // Favorites & History
    fun toggleMessageFavorite(msg: ChatMessageEntity) {
        viewModelScope.launch {
            val newVal = !msg.favorite
            dao.updateMessage(msg.copy(favorite = newVal))
            if (newVal) {
                val fav = FavoriteEntity(
                    id = "msg_${msg.id}",
                    kind = "RESPONSE",
                    title = msg.content.take(48),
                    content = msg.content
                )
                dao.upsertFavorite(fav)
                if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                    cloudSyncRepo.syncFavorite(fav)
                }
            } else {
                dao.deleteFavoriteById("msg_${msg.id}")
            }
        }
    }

    fun saveFavoriteCommand(title: String, promptCommand: String) {
        viewModelScope.launch {
            val fav = FavoriteEntity(
                kind = "COMMAND",
                title = title.trim().ifBlank { promptCommand.take(40) },
                content = promptCommand.trim(),
                commandAction = promptCommand.trim()
            )
            dao.upsertFavorite(fav)
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                cloudSyncRepo.syncFavorite(fav)
            }
        }
    }

    fun deleteFavorite(id: String) {
        viewModelScope.launch { dao.deleteFavoriteById(id) }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            dao.deleteConversationById(id)
            if (_chatState.value.activeConversationId == id) {
                startNewConversation()
            }
        }
    }

    // Settings updates
    fun setAppLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            settingsStore.updateAppLanguage(lang)
            val convLang = settings.value.conversationLanguage
            voiceEngine.refreshAvailableVoices(voiceEngine.resolveLocale(convLang, lang))
            saveSystemMemory(MemoryCategory.LANGUAGE_PREF, "App Language", lang.displayName)
        }
    }

    fun setConversationLanguage(mode: ConversationLanguageMode) {
        viewModelScope.launch {
            settingsStore.updateConversationLanguage(mode)
            voiceEngine.refreshAvailableVoices(voiceEngine.resolveLocale(mode, settings.value.appLanguage))
            saveSystemMemory(MemoryCategory.LANGUAGE_PREF, "Conversation Language", mode.label)
        }
    }

    fun updateVoiceSettings(profileId: String, speed: Float, pitch: Float) {
        viewModelScope.launch {
            settingsStore.updateVoiceSettings(profileId, speed, pitch)
        }
    }

    fun selectVoiceEngineType(type: VoiceEngineType) {
        viewModelScope.launch {
            settingsStore.updateVoiceEngineType(type)
        }
    }

    fun validateAndSaveElevenLabsKey(apiKey: String) {
        val cleanKey = apiKey.trim()
        voiceEngine.validateElevenLabsKey(cleanKey, settings.value.elevenLabsVoiceIds) { res ->
            res.onSuccess { (_, mergedMap) ->
                viewModelScope.launch {
                    settingsStore.updateElevenLabsCredentials(cleanKey, mergedMap)
                }
            }
        }
    }

    fun saveReferenceVoiceId(profileId: String, voiceId: String) {
        viewModelScope.launch {
            settingsStore.updateReferenceVoiceId(profileId, voiceId)
        }
    }

    fun toggleVoiceLanguageFallback(allow: Boolean) {
        viewModelScope.launch {
            settingsStore.updateAllowVoiceLanguageFallback(allow)
        }
    }

    fun testLanguagePronunciation(lang: AppLanguage) {
        val sampleText = when (lang) {
            AppLanguage.ENGLISH -> "Hello, Touch AI Assistant is speaking in English."
            AppLanguage.BENGALI -> "নমস্কার, আমি টাচ এআই অ্যাসিস্ট্যান্ট বাংলায় কথা বলছি।"
            AppLanguage.HINDI -> "नमस्ते, टच एआई असिस्टेंट हिंदी में बोल रहा है।"
            AppLanguage.ARABIC -> "مرحباً، مساعد تاتش إيه آي يتحدث الآن باللغة العربية."
            AppLanguage.SPANISH -> "Hola, Touch AI Assistant está hablando en español."
        }
        val locale = java.util.Locale.forLanguageTag(lang.bcp47)
        voiceEngine.speakWithSettings(sampleText, settings.value, locale)
    }

    fun resolveSelectedVoiceDisplayName(): String {
        val s = settings.value
        val refName = referenceVoiceNames().firstOrNull { it.id == s.selectedVoiceProfileId }?.displayName
        if (refName != null) return refName
        return voiceState.value.profiles.firstOrNull { it.id == s.selectedVoiceProfileId }?.displayName ?: "Aria"
    }

    fun updateBackgroundAssistantSettings(
        backgroundEnabled: Boolean,
        wakeEnabled: Boolean,
        wakePhrase: String,
        screenOffListening: Boolean,
        lockScreenAssistance: Boolean,
        resumeAfterBoot: Boolean,
        idleTimeoutSec: Int
    ) {
        viewModelScope.launch {
            settingsStore.updateBackgroundAssistantSettings(
                backgroundEnabled,
                wakeEnabled,
                wakePhrase,
                screenOffListening,
                lockScreenAssistance,
                resumeAfterBoot,
                idleTimeoutSec
            )
        }
    }

    fun startOrRestartBackgroundAssistant() {
        BackgroundAssistantService.startService(appContext)
    }

    fun togglePauseBackgroundAssistant() {
        if (backgroundServiceState.value.isPaused) {
            BackgroundAssistantService.resumeService(appContext)
        } else {
            BackgroundAssistantService.pauseService(appContext)
        }
    }

    fun stopBackgroundAssistant() {
        BackgroundAssistantService.stopService(appContext)
    }

    fun updatePersonalization(
        preferredName: String,
        nickname: String,
        mode: PersonalityMode,
        regionalStyle: RegionalSpeechStyle,
        customInstructions: String,
        roleplay: Boolean
    ) {
        viewModelScope.launch {
            settingsStore.updatePreferredName(preferredName)
            settingsStore.updateAssistantNickname(nickname)
            settingsStore.updatePersonalization(mode, regionalStyle, customInstructions, roleplay)
            saveSystemMemory(MemoryCategory.PREFERRED_NAME, "Preferred Name", preferredName)
            saveSystemMemory(MemoryCategory.ASSISTANT_NICKNAME, "Assistant Nickname", nickname)
            saveSystemMemory(MemoryCategory.PERSONALITY_PREF, "Personality", "${mode.label} (${regionalStyle.label})")
        }
    }

    fun updateWakeAndTimeout(enabled: Boolean, phrase: String, timeoutSec: Int) {
        viewModelScope.launch {
            settingsStore.updateWakeAndTimeout(enabled, phrase, timeoutSec)
        }
    }

    fun updateProviderConfig(
        mode: ProviderSelectionMode,
        name: String,
        baseUrl: String,
        model: String,
        apiKey: String
    ) {
        viewModelScope.launch {
            settingsStore.updateProviderConfig(mode, name, baseUrl, model, apiKey)
        }
    }

    fun testCustomProvider(baseUrl: String, apiKey: String, model: String) {
        viewModelScope.launch {
            _providerTestStatus.value = "Testing connection..."
            val res = aiOrchestrator.testCustomProviderConnection(baseUrl, apiKey, model)
            _providerTestStatus.value = res.fold(
                onSuccess = { "Connected! Reply: $it" },
                onFailure = { "Connection failed: ${it.localizedMessage}" }
            )
        }
    }

    fun updatePrivacyAndSecurity(
        privacyFilter: Boolean,
        cloudSync: Boolean,
        biometricGate: Boolean,
        automationConsent: Boolean
    ) {
        viewModelScope.launch {
            settingsStore.updatePrivacyAndSecurity(privacyFilter, cloudSync, biometricGate, automationConsent)
        }
    }

    // Saved Books (Part 1 Foundation: user-named books created manually, never auto-populated)
    fun createSavedBook(name: String, description: String = "") {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            dao.upsertSavedBook(
                SavedBookEntity(
                    name = cleanName,
                    description = description.trim()
                )
            )
        }
    }

    fun deleteSavedBook(id: String) {
        viewModelScope.launch {
            dao.deleteSavedBookById(id)
        }
    }

    // Onboarding & Part 1 Settings Actions
    fun completeOnboarding() {
        viewModelScope.launch {
            settingsStore.setOnboardingCompleted(true)
        }
    }

    fun relaunchOnboarding() {
        viewModelScope.launch {
            settingsStore.setOnboardingCompleted(false)
        }
    }

    fun updateNotificationSettings(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateNotificationSettings(enabled)
        }
    }

    fun updateAppearanceSettings(reduceMotion: Boolean, compactDashboard: Boolean) {
        viewModelScope.launch {
            settingsStore.updateAppearanceSettings(reduceMotion, compactDashboard)
        }
    }

    fun updateCustomShortcut(shortcutType: String) {
        viewModelScope.launch {
            settingsStore.updateCustomShortcut(shortcutType)
        }
    }

    fun validateOnboardingApiKey(apiKey: String, baseUrl: String = "") {
        viewModelScope.launch {
            _onboardingKeyState.value = OnboardingKeyValidationState(
                isValidating = true,
                isValid = null,
                message = "Validating key..."
            )
            val result = aiOrchestrator.validateExternalApiKey(apiKey, baseUrl)
            _onboardingKeyState.value = result.fold(
                onSuccess = { msg ->
                    OnboardingKeyValidationState(isValidating = false, isValid = true, message = msg)
                },
                onFailure = { err ->
                    OnboardingKeyValidationState(
                        isValidating = false,
                        isValid = false,
                        message = err.localizedMessage ?: "Validation failed."
                    )
                }
            )
        }
    }

    fun resetOnboardingApiKeyStatus() {
        _onboardingKeyState.value = OnboardingKeyValidationState()
    }

    fun startOwnerVoiceEnrollment() {
        voiceEngine.startOwnerVoiceEnrollment(
            scope = viewModelScope,
            targetSeconds = 30,
            onCompleted = { sec ->
                viewModelScope.launch { settingsStore.saveOwnerVoiceEnrollment(sec) }
            },
            onError = { err ->
                viewModelScope.launch { recordAuditLog("VOICE_ENROLL_ERROR", err, false) }
            }
        )
    }

    fun clearOwnerVoiceEnrollment() {
        voiceEngine.stopOwnerVoiceEnrollment()
        viewModelScope.launch { settingsStore.clearOwnerVoiceEnrollment() }
    }

    // Account & Sync
    fun signInWithGoogle(context: android.content.Context) {
        _isAuthBusy.value = true
        _authStatusMessage.value = null
        val cm = CredentialManager.create(context)
        launchInteractiveGoogleSignIn(
            context = context,
            credentialManager = cm,
            scope = viewModelScope,
            onSuccess = { user ->
                _isAuthBusy.value = false
                _authStatusMessage.value = "Signed in as ${user.email ?: user.displayName ?: "Google User"}"
            },
            onCancelled = {
                _isAuthBusy.value = false
                _authStatusMessage.value = "Sign-in cancelled."
            },
            onError = { err ->
                _isAuthBusy.value = false
                _authStatusMessage.value = err
            }
        )
    }

    fun signOutAndStopAssistant(context: android.content.Context) {
        // Section 20 & Part 2: Stop active assistant session, background FGS, mic listening, automation, active tasks, clear tokens
        cancelActiveAiTask()
        TouchAiAccessibilityService.cancelAutomation("Stopped on user Sign Out.")
        voiceEngine.stopOwnerVoiceEnrollment()
        BackgroundAssistantService.stopService(appContext)

        val cm = CredentialManager.create(context)
        viewModelScope.launch {
            settingsStore.updateBackgroundAssistantSettings(
                backgroundEnabled = false,
                wakeEnabled = settings.value.wakeWordEnabled,
                wakePhrase = settings.value.wakeWordPhrase,
                screenOffListening = settings.value.screenOffListeningEnabled,
                lockScreenAssistance = settings.value.lockScreenAssistanceEnabled,
                resumeAfterBoot = settings.value.resumeAfterBootEnabled,
                idleTimeoutSeconds = settings.value.idleTimeoutSeconds
            )
            _isAuthBusy.value = true
            performFirebaseSignOut(cm)
            _isAuthBusy.value = false
            _authStatusMessage.value = "Signed out & assistant session stopped. Local data preserved."
            recordAuditLog("SIGN_OUT_STOP", "Session & background service stopped, mic & automation halted, auth tokens cleared.", false)
        }
    }

    fun syncNowToCloud() {
        val user = _currentUser.value ?: run {
            _authStatusMessage.value = "Sign in with Google to enable cloud sync."
            return
        }
        viewModelScope.launch {
            _authStatusMessage.value = "Syncing with Touch AI Cloud..."
            val s = settings.value
            val profileRes = cloudSyncRepo.upsertUserProfile(s, user.email)
            val localMemories = dao.getMemoriesOnce()
            localMemories.forEach { cloudSyncRepo.syncMemory(it) }
            val localConvs = dao.getConversationsOnce().take(20)
            localConvs.forEach { conv ->
                cloudSyncRepo.syncConversation(conv, dao.getMessagesOnce(conv.id))
            }
            val localFavs = dao.getFavoritesOnce()
            localFavs.forEach { cloudSyncRepo.syncFavorite(it) }

            _authStatusMessage.value = profileRes.fold(
                onSuccess = { "Cloud sync complete (${localMemories.size} memories synced)." },
                onFailure = { "Sync warning: ${it.localizedMessage}" }
            )
        }
    }

    private suspend fun syncFromCloudOnSignIn(user: FirebaseUser) {
        val currentSettings = settings.value
        val remoteProfile = cloudSyncRepo.fetchUserProfile().getOrNull()
        if (remoteProfile != null) {
            settingsStore.applyCloudProfile(
                touchAiId = remoteProfile.touchAiId,
                displayName = remoteProfile.displayName,
                appLang = remoteProfile.appLanguage,
                convLang = remoteProfile.conversationLanguage,
                voiceId = remoteProfile.selectedVoiceId,
                voiceSpeed = remoteProfile.voiceSpeed.toFloat(),
                voicePitch = remoteProfile.voicePitch.toFloat(),
                personality = remoteProfile.personalityMode,
                regionalStyle = remoteProfile.regionalStyle,
                customInstructions = remoteProfile.customInstructions.orEmpty(),
                wakeWord = remoteProfile.wakeWord,
                nickname = remoteProfile.assistantNickname,
                idleTimeout = remoteProfile.idleTimeoutSeconds.toInt(),
                syncEnabled = remoteProfile.syncEnabled
            )
        } else {
            val googleName = user.displayName?.takeIf { it.isNotBlank() } ?: currentSettings.preferredName
            if (currentSettings.preferredName == "Friend" && googleName.isNotBlank()) {
                settingsStore.updatePreferredName(googleName)
            }
            cloudSyncRepo.upsertUserProfile(settings.value, user.email)
        }

        val cloudMemories = cloudSyncRepo.fetchCloudMemories().getOrNull().orEmpty()
        cloudMemories.forEach { cm ->
            dao.upsertMemory(
                MemoryEntity(
                    id = cm.id,
                    category = cm.category,
                    title = cm.title,
                    content = cm.content,
                    pinned = cm.pinned,
                    source = cm.source,
                    syncedToCloud = true
                )
            )
        }
    }

    fun recordAuditLog(type: String, detail: String, blocked: Boolean) {
        viewModelScope.launch {
            dao.insertAuditLog(AuditLogEntity(eventType = type, detail = detail, blocked = blocked))
        }
    }

    fun clearAuditLogs() {
        viewModelScope.launch { dao.clearAuditLogs() }
    }

    private suspend fun saveSystemMemory(cat: MemoryCategory, title: String, content: String) {
        val existing = memories.value.firstOrNull { it.category == cat.name && it.title == title }
        val item = existing?.copy(content = content, updatedAt = System.currentTimeMillis())
            ?: MemoryEntity(
                category = cat.name,
                title = title,
                content = content,
                pinned = true,
                source = "system"
            )
        dao.upsertMemory(item)
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.shutdown()
    }
}
