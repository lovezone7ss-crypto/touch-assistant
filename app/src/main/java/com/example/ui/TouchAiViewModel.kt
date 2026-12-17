package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiOrchestrator
import com.example.ai.AiProviderKind
import com.example.ai.AiProviderProfile
import com.example.ai.AiStreamEvent
import com.example.ai.LocalModelAvailability
import com.example.ai.LocalModelManager
import com.example.ai.ProviderHealthRecord
import com.example.ai.ProviderValidationState
import com.example.automation.AutomationState
import com.example.automation.TouchAiAccessibilityService
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.launchInteractiveGoogleSignIn
import com.example.data.cloud.performFirebaseSignOut
import com.example.data.local.AuditLogEntity
import com.example.data.local.AutomationRoutineEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.local.PlannerTaskEntity
import com.example.data.local.SavedBookEntity
import com.example.data.local.SavedBookEntryEntity
import com.example.data.local.TouchAiDatabase
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.PersonalityMode
import com.example.data.prefs.ProviderSelectionMode
import com.example.data.prefs.RegionalSpeechStyle
import com.example.data.prefs.SettingsStore
import com.example.data.prefs.VoiceEngineType
import com.example.device.CameraPrivacyMonitor
import com.example.device.CameraPrivacyStatus
import com.example.device.CapturedNotificationItem
import com.example.device.DeviceControlManager
import com.example.device.DeviceTelemetry
import com.example.device.FloatingAssistantService
import com.example.device.FloatingAssistantState
import com.example.device.InstalledAppSummary
import com.example.device.PendingDeviceActionType
import com.example.device.ReminderScheduler
import com.example.device.TouchAiNotificationListenerService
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
import com.example.voice.VoiceBookSaveParser
import com.example.voice.VoiceBookSaveResult
import com.example.voice.VoiceEngine
import com.example.voice.VoiceEngineState
import com.example.voice.WakeWordMatcher
import com.example.voice.referenceVoiceNames
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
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

data class PendingBookSaveConfirmation(
    val bookName: String,
    val content: String,
    val isCommandEntry: Boolean,
    val createNewBookIfMissing: Boolean,
    val reason: String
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
    val localModelManager = LocalModelManager(appContext)
    private val cloudSyncRepo by lazy { CloudSyncRepository(appContext) }

    val settings: StateFlow<AssistantSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AssistantSettings())

    val voiceState: StateFlow<VoiceEngineState> = voiceEngine.state
    val backgroundServiceState: StateFlow<BackgroundServiceState> = BackgroundAssistantService.serviceState
    val automationState: StateFlow<AutomationState> = TouchAiAccessibilityService.automationState
    val floatingState: StateFlow<FloatingAssistantState> = FloatingAssistantService.floatingState
    val cameraPrivacyState: StateFlow<CameraPrivacyStatus> = CameraPrivacyMonitor.status
    val capturedNotifications: StateFlow<List<CapturedNotificationItem>> = TouchAiNotificationListenerService.capturedNotifications
    val notificationListenerConnected: StateFlow<Boolean> = TouchAiNotificationListenerService.listenerConnected
    val providerHealthMap: StateFlow<Map<String, ProviderHealthRecord>> = aiOrchestrator.providerHealth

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

    val routines: StateFlow<List<AutomationRoutineEntity>> = dao.observeRoutines()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val plannerTasks: StateFlow<List<PlannerTaskEntity>> = dao.observePlannerTasks()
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

    private val _pendingBookSave = MutableStateFlow<PendingBookSaveConfirmation?>(null)
    val pendingBookSave: StateFlow<PendingBookSaveConfirmation?> = _pendingBookSave.asStateFlow()

    private val _pendingConfirmedAction = MutableStateFlow<PendingConfirmedAction?>(null)
    val pendingConfirmedAction: StateFlow<PendingConfirmedAction?> = _pendingConfirmedAction.asStateFlow()

    private val _routineStatusBanner = MutableStateFlow<String?>(null)
    val routineStatusBanner: StateFlow<String?> = _routineStatusBanner.asStateFlow()

    private val _plannerStatusBanner = MutableStateFlow<String?>(null)
    val plannerStatusBanner: StateFlow<String?> = _plannerStatusBanner.asStateFlow()

    private val _briefingSummaryText = MutableStateFlow<String?>(null)
    val briefingSummaryText: StateFlow<String?> = _briefingSummaryText.asStateFlow()

    private val _localModelAvailability = MutableStateFlow(localModelManager.inspectAvailability(false))
    val localModelAvailability: StateFlow<LocalModelAvailability> = _localModelAvailability.asStateFlow()

    private val _validatingProviderId = MutableStateFlow<String?>(null)
    val validatingProviderId: StateFlow<String?> = _validatingProviderId.asStateFlow()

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
    private var cloudSyncJob: Job? = null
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
            _localModelAvailability.value = localModelManager.inspectAvailability(firstSettings.localModelEnabled)
            _isSettingsLoaded.value = true
            refreshDeviceState()
            settingsStore.settingsFlow.collectLatest { latest ->
                voiceEngine.syncWithSettings(latest)
                _localModelAvailability.value = localModelManager.inspectAvailability(latest.localModelEnabled)
            }
        }
        viewModelScope.launch {
            Firebase.auth.authStateFlow().collectLatest { user ->
                _currentUser.value = user
                if (user != null && settings.value.cloudSyncEnabled) {
                    cloudSyncJob?.cancel()
                    cloudSyncJob = viewModelScope.launch {
                        syncFromCloudOnSignIn(user)
                    }
                } else if (user == null) {
                    cloudSyncJob?.cancel()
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
        FloatingAssistantService.refreshPermissionState(appContext)
        val s = settings.value
        _localModelAvailability.value = localModelManager.inspectAvailability(s.localModelEnabled)
        voiceEngine.refreshAvailableVoices(voiceEngine.resolveLocale(s.conversationLanguage, s.appLanguage))
    }

    fun observeBookEntries(bookId: String): Flow<List<SavedBookEntryEntity>> =
        dao.observeEntriesForBook(bookId)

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
            val archiveEnabled = currentSettings.saveConversationArchive
            val lockedNow = SecurityPolicyEngine.isDeviceLocked(appContext)
            _isDeviceLocked.value = lockedNow

            // 1. Security Policy Gate (Non-Destructive Data Protection + Lock Screen)
            val policy = SecurityPolicyEngine.evaluateCommand(
                rawCommand = prompt,
                isDeviceCurrentlyLocked = lockedNow,
                allowLockScreenSafeCommands = currentSettings.lockScreenAssistanceEnabled
            )
            when (policy) {
                is CommandPolicyResult.BlockedDestructive -> {
                    recordAuditLog("BLOCKED_DESTRUCTIVE", "${policy.protectedCategory}: $prompt", true)
                    appendExchange(prompt, policy.reason, "Security Policy Engine", archiveEnabled, speakReply)
                    return@launch
                }
                is CommandPolicyResult.BlockedLockScreen -> {
                    recordAuditLog("LOCK_SCREEN_RESTRICTED", prompt, true)
                    appendExchange(prompt, policy.reason, "Lock-Screen Security", archiveEnabled, speakReply)
                    return@launch
                }
                is CommandPolicyResult.RequiresConfirmation, CommandPolicyResult.Allowed -> Unit
            }

            // 2. Ensure conversation target (persistent only if saveConversationArchive == true)
            val convId = if (archiveEnabled) {
                ensureActiveConversation(
                    titleSeed = prompt.take(54),
                    langCode = currentSettings.appLanguage.code
                )
            } else {
                _chatState.value.activeConversationId ?: "ephemeral_${UUID.randomUUID()}"
            }

            val userMsg = ChatMessageEntity(
                conversationId = convId,
                role = "user",
                content = prompt,
                provider = "User"
            )
            recordMessage(userMsg, archiveEnabled)

            // 3. Explicit Voice/Chat Saved Book Intent (never auto-saves normal chat)
            when (val bookParse = VoiceBookSaveParser.parse(prompt)) {
                is VoiceBookSaveResult.Parsed -> {
                    val existingBook = dao.getSavedBooksOnce().firstOrNull {
                        it.name.equals(bookParse.bookName, ignoreCase = true)
                    }
                    if (existingBook != null) {
                        saveEntryToBook(
                            bookId = existingBook.id,
                            title = bookParse.contentToSave.split(" ").take(5).joinToString(" ").take(64),
                            content = bookParse.contentToSave,
                            entryType = if (bookParse.isCommandEntry) "COMMAND" else "NOTE"
                        )
                        val reply = "Saved ${if (bookParse.isCommandEntry) "command" else "note"} to Saved Book \"${existingBook.name}\"."
                        recordAssistantReply(convId, reply, "Saved Books", null, archiveEnabled, speakReply)
                    } else {
                        _pendingBookSave.value = PendingBookSaveConfirmation(
                            bookName = bookParse.bookName,
                            content = bookParse.contentToSave,
                            isCommandEntry = bookParse.isCommandEntry,
                            createNewBookIfMissing = true,
                            reason = "Saved Book \"${bookParse.bookName}\" does not exist yet. Confirm below to create it and save this ${if (bookParse.isCommandEntry) "command" else "note"}."
                        )
                        val askReply = "I did not find a Saved Book named \"${bookParse.bookName}\". Tap Confirm below to create it and save this entry."
                        recordAssistantReply(convId, askReply, "Saved Books", null, archiveEnabled, speakReply)
                    }
                    return@launch
                }
                is VoiceBookSaveResult.Ambiguous -> {
                    val fallbackContent = bookParse.candidateContent
                        ?: _chatState.value.messages.lastOrNull { it.role == "assistant" }?.content.orEmpty()
                    _pendingBookSave.value = PendingBookSaveConfirmation(
                        bookName = bookParse.candidateBookName ?: "",
                        content = fallbackContent,
                        isCommandEntry = false,
                        createNewBookIfMissing = true,
                        reason = bookParse.reason
                    )
                    recordAssistantReply(convId, bookParse.reason, "Saved Books", null, archiveEnabled, speakReply)
                    return@launch
                }
                VoiceBookSaveResult.NotABookSaveCommand -> Unit
            }

            // 4. Explicit "Remember this..." Memory command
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
                recordAssistantReply(convId, confirm, "Memory Center", null, archiveEnabled, speakReply)
                return@launch
            }

            // 4b. Voice Smart Daily Planner Task Creation
            val newTaskTitle = VoiceTaskParser.parseTaskTitle(prompt)
            if (newTaskTitle != null) {
                val task = PlannerTaskEntity(title = newTaskTitle, source = "voice")
                dao.upsertPlannerTask(task)
                val reply = "Added \"$newTaskTitle\" to your Smart Daily Planner."
                recordAssistantReply(convId, reply, "Smart Daily Planner", null, archiveEnabled, speakReply)
                return@launch
            }

            // 4c. Matched User Routine by Voice Phrase (enforces routine.enabled!)
            val promptLower = prompt.lowercase()
            val matchedRoutine = dao.getRoutinesOnce().firstOrNull { r ->
                r.triggerType == "VOICE_PHRASE" &&
                    r.triggerPhrase.isNotBlank() &&
                    (promptLower == r.triggerPhrase.lowercase().trim() || promptLower.contains(r.triggerPhrase.lowercase().trim()))
            }
            if (matchedRoutine != null) {
                val routineOutcome = executeRoutineInternal(matchedRoutine.id)
                recordAssistantReply(convId, routineOutcome, "Automation Routines", null, archiveEnabled, speakReply)
                return@launch
            }

            // 4d. Notification Briefing ("What did I miss?")
            if (promptLower.contains("what did i miss") ||
                promptLower.contains("notification briefing") ||
                promptLower.contains("read my notifications") ||
                promptLower.contains("notification summary")
            ) {
                val hasPerm = TouchAiNotificationListenerService.hasListenerPermission(appContext)
                val cached = TouchAiNotificationListenerService.capturedNotifications.value
                if (!hasPerm && cached.isEmpty()) {
                    val reply = "Notification Access is not granted yet. Open Permission Center or Notification Briefing to allow Touch AI to read in-memory notifications."
                    recordAssistantReply(convId, reply, "Notification Briefing", null, archiveEnabled, speakReply)
                    return@launch
                }
                val briefing = TouchAiNotificationListenerService.buildLocalBriefing(
                    excludedPackages = currentSettings.excludedNotificationPackages,
                    paused = currentSettings.notificationBriefingPaused,
                    isDeviceLocked = lockedNow
                )
                _briefingSummaryText.value = briefing.summaryText
                if (briefing.includedItems.isNotEmpty() && promptLower.contains("ai")) {
                    _pendingConfirmedAction.value = PendingConfirmedAction(
                        id = UUID.randomUUID().toString(),
                        kind = ConfirmedActionKind.AI_NOTIFICATION_BRIEFING,
                        title = "Confirm AI Notification Summary",
                        reason = "Send ${briefing.includedItems.size} selected in-memory notification preview(s) to ${currentSettings.providerMode.label} for a smart summary?",
                        targetRecipient = currentSettings.providerMode.label,
                        payloadText = briefing.summaryText,
                        sourceItems = briefing.includedItems
                    )
                }
                recordAssistantReply(convId, briefing.summaryText, "Notification Briefing", null, archiveEnabled, speakReply)
                return@launch
            }

            // 4e. Explicit Consent-Gated Screen Read
            if (promptLower == "read screen" || promptLower.contains("what is on my screen") || promptLower.contains("read the screen")) {
                val screenRes = TouchAiAccessibilityService.readScreenSummaryIfConsented(currentSettings.automationScreenContextConsent)
                val reply = screenRes.fold(
                    onSuccess = { text ->
                        "Visible screen summary (kept on-device):\n$text"
                    },
                    onFailure = { err ->
                        err.localizedMessage ?: "Screen reading unavailable."
                    }
                )
                recordAssistantReply(convId, reply, "Accessibility Screen Reader", null, archiveEnabled, speakReply)
                return@launch
            }

            // 5. Try legitimate Local Android Device Command (works offline & online!)
            val localCmd = deviceManager.tryHandleLocalDeviceCommand(prompt) { action ->
                TouchAiAccessibilityService.runSafeAction(action)
            }
            if (localCmd.handled) {
                refreshDeviceState()
                localCmd.pendingConfirmation?.let { pending ->
                    val kind = when (pending.actionType) {
                        PendingDeviceActionType.CALL_NUMBER -> ConfirmedActionKind.CALL
                        PendingDeviceActionType.COMPOSE_MESSAGE -> ConfirmedActionKind.SMS
                        PendingDeviceActionType.SHARE_TEXT -> ConfirmedActionKind.SHARE
                    }
                    _pendingConfirmedAction.value = PendingConfirmedAction(
                        id = UUID.randomUUID().toString(),
                        kind = kind,
                        title = pending.summaryTitle,
                        reason = pending.reason,
                        targetRecipient = pending.targetNameOrRecipient,
                        payloadText = pending.payloadText
                    )
                }
                recordAssistantReply(convId, localCmd.replyText, "Android Device Control", null, archiveEnabled, speakReply)
                return@launch
            }

            // 6. Optional or Auto-Detected Live Online Search before AI reasoning
            val onlineNow = deviceManager.isNetworkOnline()
            _telemetry.value = deviceManager.readTelemetry()
            var citations: List<SearchResultItem> = emptyList()
            val shouldSearch = useWebSearch || (onlineNow && aiOrchestrator.shouldAutoSearchOnline(prompt))
            if (shouldSearch) {
                _chatState.value = _chatState.value.copy(isSearchingWeb = true, errorMessage = null)
                val searchRes = searchRepo.search(prompt, currentSettings.appLanguage.code)
                citations = searchRes.results
                _chatState.value = _chatState.value.copy(isSearchingWeb = false)
            }

            // 7. Stream through Central AI Orchestrator
            _chatState.value = _chatState.value.copy(
                isGenerating = true,
                streamingDraft = "",
                errorMessage = null,
                statusBanner = null
            )

            val historySnapshot = if (archiveEnabled) dao.getMessagesOnce(convId) else _chatState.value.messages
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
                searchResults = citations,
                localModelAvailability = _localModelAvailability.value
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
                recordAssistantReply(convId, finalContent, finalProvider, citationText, archiveEnabled, speakReply)
            } else {
                startVoiceIdleCountdownIfNeeded()
            }
        }
    }

    private suspend fun recordMessage(msg: ChatMessageEntity, persistToArchive: Boolean) {
        if (persistToArchive) {
            dao.upsertMessage(msg)
        } else {
            val updated = _chatState.value.messages + msg
            _chatState.value = _chatState.value.copy(
                activeConversationId = msg.conversationId,
                messages = updated
            )
        }
    }

    private suspend fun recordAssistantReply(
        convId: String,
        content: String,
        provider: String,
        citations: String?,
        persistToArchive: Boolean,
        speakReply: Boolean
    ) {
        val assistantMsg = ChatMessageEntity(
            conversationId = convId,
            role = "assistant",
            content = content,
            provider = provider,
            searchCitations = citations
        )
        recordMessage(assistantMsg, persistToArchive)
        if (persistToArchive) {
            updateConversationSummary(convId, content, provider)
        }
        if (speakReply) {
            speakText(content)
        } else {
            startVoiceIdleCountdownIfNeeded()
        }
    }

    private suspend fun appendExchange(
        prompt: String,
        reply: String,
        provider: String,
        persistToArchive: Boolean,
        speakReply: Boolean
    ) {
        val convId = if (persistToArchive) {
            ensureActiveConversation(prompt.take(54), settings.value.appLanguage.code)
        } else {
            _chatState.value.activeConversationId ?: "ephemeral_${UUID.randomUUID()}"
        }
        recordMessage(ChatMessageEntity(conversationId = convId, role = "user", content = prompt, provider = "User"), persistToArchive)
        recordAssistantReply(convId, reply, provider, null, persistToArchive, speakReply)
    }

    private suspend fun ensureActiveConversation(titleSeed: String, langCode: String): String {
        val currentId = _chatState.value.activeConversationId
        if (currentId != null && !currentId.startsWith("ephemeral_")) return currentId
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

    fun confirmPendingBookSave(bookName: String, content: String, isCommandEntry: Boolean) {
        val cleanBook = bookName.trim()
        val cleanContent = content.trim()
        if (cleanBook.isBlank() || cleanContent.isBlank()) return
        _pendingBookSave.value = null
        viewModelScope.launch {
            val existing = dao.getSavedBooksOnce().firstOrNull { it.name.equals(cleanBook, ignoreCase = true) }
            val targetBook = existing ?: SavedBookEntity(
                name = cleanBook,
                description = "Created via voice/chat save"
            ).also {
                dao.upsertSavedBook(it)
                if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                    cloudSyncRepo.syncSavedBook(it)
                }
            }
            saveEntryToBook(
                bookId = targetBook.id,
                title = cleanContent.split(" ").take(5).joinToString(" ").take(64),
                content = cleanContent,
                entryType = if (isCommandEntry) "COMMAND" else "NOTE"
            )
            _chatState.value = _chatState.value.copy(
                statusBanner = "Saved to book \"${targetBook.name}\"."
            )
        }
    }

    fun dismissPendingBookSave() {
        _pendingBookSave.value = null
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
                startVoiceIdleCountdownIfNeeded()
            }
        )
    }

    private fun startVoiceIdleCountdownIfNeeded() {
        if (!activeVoiceSessionLoop) {
            _voiceIdleRemainingSec.value = null
            return
        }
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

    fun clearAllMemories() {
        viewModelScope.launch {
            val existing = dao.getMemoriesOnce()
            dao.deleteAllMemories()
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                existing.forEach { cloudSyncRepo.deleteCloudMemory(it.id) }
            }
        }
    }

    fun exportMemoryJson(): String {
        val moshi = Moshi.Builder().build()
        val adapter = moshi.adapter<Map<String, Any?>>(
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        ).indent("  ")
        val payload = mapOf(
            "app" to "Touch AI Assistant",
            "touchAiId" to settings.value.touchAiId,
            "exportedAt" to System.currentTimeMillis(),
            "memories" to memories.value.map { m ->
                mapOf(
                    "id" to m.id,
                    "category" to m.category,
                    "title" to m.title,
                    "content" to m.content,
                    "pinned" to m.pinned,
                    "source" to m.source,
                    "updatedAt" to m.updatedAt
                )
            }
        )
        return adapter.toJson(payload)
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
        viewModelScope.launch {
            dao.deleteFavoriteById(id)
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                cloudSyncRepo.deleteCloudFavorite(id)
            }
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            dao.deleteConversationById(id)
            if (_chatState.value.activeConversationId == id) {
                startNewConversation()
            }
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                cloudSyncRepo.deleteCloudConversation(id)
            }
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            val existing = dao.getConversationsOnce()
            dao.deleteAllConversations()
            startNewConversation()
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                existing.forEach { cloudSyncRepo.deleteCloudConversation(it.id) }
            }
        }
    }

    fun setSaveConversationArchive(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSaveConversationArchive(enabled)
        }
    }

    // Multi-Provider Management Actions
    fun updateProviderRoutingFlags(
        mode: ProviderSelectionMode,
        allowFallback: Boolean,
        costAware: Boolean,
        localModelEnabled: Boolean
    ) {
        viewModelScope.launch {
            settingsStore.updateProviderRoutingFlags(mode, allowFallback, costAware, localModelEnabled)
        }
    }

    fun addCustomProvider(
        name: String,
        kind: AiProviderKind,
        baseUrl: String,
        modelId: String,
        apiKey: String
    ) {
        viewModelScope.launch {
            val current = settings.value.aiProviders.toMutableList()
            val cleanKey = apiKey.trim()
            val newProfile = AiProviderProfile(
                id = "custom_${UUID.randomUUID().toString().take(8)}",
                displayName = name.trim().ifBlank { kind.label },
                kind = kind,
                baseUrl = baseUrl.trim().trimEnd('/'),
                modelId = modelId.trim().ifBlank { "gpt-4o-mini" },
                apiKey = cleanKey,
                enabled = cleanKey.isNotBlank(),
                isDefault = false,
                priorityOrder = current.size,
                isLowCostTier = true,
                validationState = ProviderValidationState.NOT_VALIDATED,
                lastValidationMessage = if (cleanKey.isNotBlank()) "Key saved (tap Validate to verify)." else "Add key & validate.",
                requiresApiKey = kind != AiProviderKind.FIREBASE_GEMINI
            )
            current.add(newProfile)
            settingsStore.saveProvidersList(current)
            _providerTestStatus.value = "Added provider '${newProfile.displayName}'."
        }
    }

    fun updateProviderDetails(
        id: String,
        name: String,
        baseUrl: String,
        modelId: String,
        apiKey: String
    ) {
        viewModelScope.launch {
            val updated = settings.value.aiProviders.map { p ->
                if (p.id != id) p
                else {
                    val cleanKey = apiKey.trim()
                    val keyChanged = cleanKey != p.apiKey
                    p.copy(
                        displayName = name.trim().ifBlank { p.displayName },
                        baseUrl = baseUrl.trim().trimEnd('/').ifBlank { p.baseUrl },
                        modelId = modelId.trim().ifBlank { p.modelId },
                        apiKey = cleanKey,
                        enabled = if (p.requiresApiKey && cleanKey.isBlank()) false else p.enabled,
                        validationState = if (keyChanged) ProviderValidationState.NOT_VALIDATED else p.validationState,
                        lastValidationMessage = if (keyChanged) {
                            if (cleanKey.isBlank()) "Key cleared." else "Key updated (tap Validate to verify)."
                        } else p.lastValidationMessage
                    )
                }
            }
            settingsStore.saveProvidersList(updated)
            _providerTestStatus.value = "Saved changes."
        }
    }

    fun validateProvider(id: String) {
        val target = settings.value.aiProviders.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            _validatingProviderId.value = id
            val marking = settings.value.aiProviders.map {
                if (it.id == id) it.copy(validationState = ProviderValidationState.VALIDATING, lastValidationMessage = "Validating...") else it
            }
            settingsStore.saveProvidersList(marking)

            val res = aiOrchestrator.validateProviderCredentials(target)
            val after = settings.value.aiProviders.map { p ->
                if (p.id != id) p
                else res.fold(
                    onSuccess = { msg ->
                        p.copy(
                            enabled = true,
                            validationState = ProviderValidationState.VERIFIED,
                            lastValidationMessage = msg
                        )
                    },
                    onFailure = { err ->
                        p.copy(
                            validationState = ProviderValidationState.INVALID,
                            lastValidationMessage = err.localizedMessage ?: "Validation failed."
                        )
                    }
                )
            }
            settingsStore.saveProvidersList(after)
            _validatingProviderId.value = null
            _providerTestStatus.value = res.fold(
                onSuccess = { "${target.displayName}: $it" },
                onFailure = { "${target.displayName} failed: ${it.localizedMessage}" }
            )
        }
    }

    fun setDefaultProvider(id: String) {
        viewModelScope.launch {
            val target = settings.value.aiProviders.firstOrNull { it.id == id } ?: return@launch
            if (target.requiresApiKey && target.apiKey.isBlank()) {
                _providerTestStatus.value = "Add a valid API key before setting ${target.displayName} as default."
                return@launch
            }
            val updated = settings.value.aiProviders.map { p ->
                if (p.id == id) p.copy(isDefault = true, enabled = true)
                else p.copy(isDefault = false)
            }
            settingsStore.saveProvidersList(updated)
            _providerTestStatus.value = "Default provider set to ${target.displayName}."
        }
    }

    fun toggleProviderEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            val updated = settings.value.aiProviders.map { p ->
                if (p.id != id) p
                else {
                    if (enabled && p.requiresApiKey && p.apiKey.isBlank()) {
                        _providerTestStatus.value = "Enter an API key for ${p.displayName} before enabling it."
                        p
                    } else {
                        p.copy(enabled = enabled)
                    }
                }
            }
            settingsStore.saveProvidersList(updated)
        }
    }

    fun moveProviderPriority(id: String, moveUp: Boolean) {
        viewModelScope.launch {
            val list = settings.value.aiProviders.sortedBy { it.priorityOrder }.toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx < 0) return@launch
            val swapIdx = if (moveUp) idx - 1 else idx + 1
            if (swapIdx !in list.indices) return@launch
            val tmp = list[idx]
            list[idx] = list[swapIdx]
            list[swapIdx] = tmp
            val reindexed = list.mapIndexed { i, item -> item.copy(priorityOrder = i) }
            settingsStore.saveProvidersList(reindexed)
        }
    }

    fun removeProviderCredentials(id: String) {
        viewModelScope.launch {
            val updated = settings.value.aiProviders.map { p ->
                if (p.id == id && p.requiresApiKey) {
                    p.copy(
                        apiKey = "",
                        enabled = false,
                        isDefault = false,
                        validationState = ProviderValidationState.NOT_VALIDATED,
                        lastValidationMessage = "Credentials removed."
                    )
                } else p
            }
            settingsStore.saveProvidersList(updated)
            _providerTestStatus.value = "Credentials removed securely."
        }
    }

    fun deleteCustomProvider(id: String) {
        if (id == "firebase_gemini" || id == "gemini_byok" || id == "openai_api" || id == "anthropic_api") {
            removeProviderCredentials(id)
            return
        }
        viewModelScope.launch {
            val updated = settings.value.aiProviders.filterNot { it.id == id }
            settingsStore.saveProvidersList(updated)
            _providerTestStatus.value = "Custom provider removed."
        }
    }

    fun removeLocalModel() {
        viewModelScope.launch {
            localModelManager.removeInstalledModels()
            val s = settings.value
            settingsStore.updateProviderRoutingFlags(
                mode = s.providerMode,
                allowFallback = s.allowCrossProviderFallback,
                costAware = s.costAwareRoutingEnabled,
                localModelEnabled = false
            )
            _localModelAvailability.value = localModelManager.inspectAvailability(false)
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
        val locale = Locale.forLanguageTag(lang.bcp47)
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
        val effectivePhrase = WakeWordMatcher.resolveEffectivePhrase(wakePhrase)
        viewModelScope.launch {
            settingsStore.updateBackgroundAssistantSettings(
                backgroundEnabled,
                wakeEnabled,
                effectivePhrase,
                screenOffListening,
                lockScreenAssistance,
                resumeAfterBoot,
                idleTimeoutSec
            )
        }
    }

    fun resumeBackgroundAssistantAfterBootIfAllowed() {
        val s = settings.value
        if (s.backgroundAssistantEnabled && deviceManager.hasMicrophonePermission() && !backgroundServiceState.value.serviceRunning) {
            BackgroundAssistantService.startService(appContext)
        }
    }

    fun setLockScreenAssistanceEnabled(enabled: Boolean) {
        val s = settings.value
        updateBackgroundAssistantSettings(
            backgroundEnabled = s.backgroundAssistantEnabled,
            wakeEnabled = s.wakeWordEnabled,
            wakePhrase = s.wakeWordPhrase,
            screenOffListening = s.screenOffListeningEnabled,
            lockScreenAssistance = enabled,
            resumeAfterBoot = s.resumeAfterBootEnabled,
            idleTimeoutSec = s.idleTimeoutSeconds
        )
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
        val effectivePhrase = WakeWordMatcher.resolveEffectivePhrase(phrase)
        viewModelScope.launch {
            settingsStore.updateWakeAndTimeout(enabled, effectivePhrase, timeoutSec)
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

    // Saved Books Full CRUD (user-created or explicit voice-saved, never auto-populated)
    fun createSavedBook(name: String, description: String = "") {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val book = SavedBookEntity(
                name = cleanName,
                description = description.trim()
            )
            dao.upsertSavedBook(book)
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                cloudSyncRepo.syncSavedBook(book)
            }
        }
    }

    fun updateSavedBook(book: SavedBookEntity, newName: String, newDescription: String) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val updated = book.copy(
                name = cleanName,
                description = newDescription.trim(),
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertSavedBook(updated)
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                cloudSyncRepo.syncSavedBook(updated)
            }
        }
    }

    fun deleteSavedBook(id: String) {
        viewModelScope.launch {
            dao.deleteSavedBookById(id)
            if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                cloudSyncRepo.deleteCloudSavedBook(id)
            }
        }
    }

    fun saveEntryToBook(
        bookId: String,
        title: String,
        content: String,
        entryType: String = "NOTE",
        existingId: String? = null
    ) {
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return
        val cleanTitle = title.trim().ifBlank { cleanContent.split(" ").take(5).joinToString(" ").take(64) }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val entry = SavedBookEntryEntity(
                id = existingId ?: UUID.randomUUID().toString(),
                bookId = bookId,
                title = cleanTitle,
                content = cleanContent,
                entryType = if (entryType == "COMMAND") "COMMAND" else "NOTE",
                createdAt = now,
                updatedAt = now
            )
            dao.upsertSavedBookEntry(entry)
            val book = dao.getSavedBookById(bookId)
            if (book != null) {
                val count = dao.countEntriesForBook(bookId)
                val updatedBook = book.copy(entryCount = count, updatedAt = now)
                dao.upsertSavedBook(updatedBook)
                if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                    cloudSyncRepo.syncSavedBook(updatedBook)
                    cloudSyncRepo.syncSavedBookEntry(entry)
                }
            }
        }
    }

    fun deleteBookEntry(bookId: String, entryId: String) {
        viewModelScope.launch {
            dao.deleteSavedBookEntryById(entryId)
            val book = dao.getSavedBookById(bookId)
            val now = System.currentTimeMillis()
            if (book != null) {
                val count = dao.countEntriesForBook(bookId)
                val updatedBook = book.copy(entryCount = count, updatedAt = now)
                dao.upsertSavedBook(updatedBook)
                if (_currentUser.value != null && settings.value.cloudSyncEnabled) {
                    cloudSyncRepo.deleteCloudSavedBookEntry(bookId, entryId)
                    cloudSyncRepo.syncSavedBook(updatedBook)
                }
            }
        }
    }

    // Onboarding & Settings Actions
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
    fun signInWithGoogle(context: Context) {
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

    fun signOutAndStopAssistant(context: Context) {
        cloudSyncJob?.cancel()
        cloudSyncJob = null
        cancelActiveAiTask()
        TouchAiAccessibilityService.cancelAutomation("Stopped on user Sign Out.")
        voiceEngine.stopOwnerVoiceEnrollment()
        BackgroundAssistantService.stopService(appContext)
        FloatingAssistantService.stopService(appContext)
        TouchAiNotificationListenerService.clearInMemoryCache()
        _pendingConfirmedAction.value = null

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
            settingsStore.updateFloatingAssistantEnabled(false)
            _isAuthBusy.value = true
            performFirebaseSignOut(cm)
            _isAuthBusy.value = false
            _authStatusMessage.value = "Signed out, cloud sync disconnected, and assistant & floating bubble stopped. Local Routines, Planner Tasks, Saved Books, Memories, and Settings remain safe on device."
            recordAuditLog("SIGN_OUT_STOP", "Session, cloud sync, floating bubble & background service stopped; mic & automation halted; in-memory notifications & auth tokens cleared.", false)
        }
    }

    fun syncNowToCloud() {
        val user = _currentUser.value ?: run {
            _authStatusMessage.value = "Sign in with Google to enable cloud sync."
            return
        }
        cloudSyncJob?.cancel()
        cloudSyncJob = viewModelScope.launch {
            _authStatusMessage.value = "Syncing with Touch AI Cloud..."
            val s = settings.value
            val profileRes = cloudSyncRepo.upsertUserProfile(s, user.email)
            val localMemories = dao.getMemoriesOnce()
            localMemories.forEach { cloudSyncRepo.syncMemory(it) }
            val localBooks = dao.getSavedBooksOnce()
            localBooks.forEach { book ->
                cloudSyncRepo.syncSavedBook(book)
                dao.getEntriesForBookOnce(book.id).forEach { entry ->
                    cloudSyncRepo.syncSavedBookEntry(entry)
                }
            }
            if (s.saveConversationArchive) {
                val localConvs = dao.getConversationsOnce().take(20)
                localConvs.forEach { conv ->
                    cloudSyncRepo.syncConversation(conv, dao.getMessagesOnce(conv.id))
                }
            }
            val localFavs = dao.getFavoritesOnce()
            localFavs.forEach { cloudSyncRepo.syncFavorite(it) }

            _authStatusMessage.value = profileRes.fold(
                onSuccess = {
                    "Cloud sync complete (${localMemories.size} memories, ${localBooks.size} books synced)."
                },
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

        val cloudBooks = cloudSyncRepo.fetchCloudSavedBooks().getOrNull().orEmpty()
        cloudBooks.forEach { cb ->
            val entries = cloudSyncRepo.fetchCloudSavedBookEntries(cb.id).getOrNull().orEmpty()
            dao.upsertSavedBook(
                SavedBookEntity(
                    id = cb.id,
                    name = cb.name,
                    description = cb.description,
                    entryCount = entries.size.coerceAtLeast(cb.entryCount.toInt())
                )
            )
            entries.forEach { ce ->
                dao.upsertSavedBookEntry(
                    SavedBookEntryEntity(
                        id = ce.id,
                        bookId = cb.id,
                        title = ce.title,
                        content = ce.content,
                        entryType = ce.entryType
                    )
                )
            }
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

    // Confirmation-gated sensitive action execution
    fun requestSensitiveConfirmation(action: PendingConfirmedAction) {
        _pendingConfirmedAction.value = action
    }

    fun dismissPendingAction() {
        _pendingConfirmedAction.value = null
    }

    fun confirmPendingAction(editedRecipient: String? = null, editedPayload: String? = null) {
        val action = _pendingConfirmedAction.value ?: return
        _pendingConfirmedAction.value = null
        val recipient = editedRecipient?.trim() ?: action.targetRecipient
        val payload = editedPayload?.trim() ?: action.payloadText

        viewModelScope.launch {
            when (action.kind) {
                ConfirmedActionKind.CALL -> {
                    val resultMsg = deviceManager.initiatePhoneCall(recipient)
                    recordAuditLog("CONFIRMED_CALL", "Dial/call confirmed for ${recipient.ifBlank { "dialer" }}", false)
                    _chatState.value = _chatState.value.copy(statusBanner = resultMsg)
                }
                ConfirmedActionKind.SMS -> {
                    val opened = deviceManager.composeSmsMessage(recipient, payload)
                    recordAuditLog("CONFIRMED_SMS_DRAFT", "Opened SMS composer for $recipient", false)
                    _chatState.value = _chatState.value.copy(
                        statusBanner = if (opened) "Opened Android SMS composer for your final send confirmation."
                        else "No messaging app found on this device."
                    )
                }
                ConfirmedActionKind.SHARE -> {
                    val shared = deviceManager.shareTextContent(payload)
                    recordAuditLog("CONFIRMED_SHARE", "Opened Android Share sheet", false)
                    _chatState.value = _chatState.value.copy(
                        statusBanner = if (shared) "Opened Android Share sheet." else "Share sheet unavailable."
                    )
                }
                ConfirmedActionKind.AI_NOTIFICATION_BRIEFING -> {
                    if (action.sourceItems.isEmpty()) return@launch
                    val aiPrompt = TouchAiNotificationListenerService.buildAiSummaryPrompt(action.sourceItems)
                    recordAuditLog("CONSENTED_AI_BRIEFING", "User approved AI summarization of ${action.sourceItems.size} notifications", false)
                    _briefingSummaryText.value = "Summarizing selected notifications with AI..."
                    val buf = StringBuilder()
                    aiOrchestrator.streamChatReply(
                        userPrompt = aiPrompt,
                        historyMessages = emptyList(),
                        settings = settings.value,
                        memories = emptyList(),
                        isOnline = deviceManager.isNetworkOnline(),
                        localModelAvailability = _localModelAvailability.value
                    ).collect { ev ->
                        when (ev) {
                            is AiStreamEvent.Partial -> _briefingSummaryText.value = ev.accumulatedText
                            is AiStreamEvent.Completed -> {
                                buf.append(ev.fullText)
                                _briefingSummaryText.value = buf.toString()
                                _chatState.value = _chatState.value.copy(statusBanner = "AI notification briefing ready.")
                            }
                            is AiStreamEvent.Error -> {
                                _briefingSummaryText.value = "${action.payloadText}\n\n(AI summary unavailable: ${ev.message})"
                            }
                        }
                    }
                }
                ConfirmedActionKind.AI_SCREEN_SUMMARY -> {
                    recordAuditLog("CONSENTED_AI_SCREEN_SUMMARY", "User approved AI summary of visible screen labels", false)
                    aiOrchestrator.streamChatReply(
                        userPrompt = "Summarize these visible on-screen items clearly:\n$payload",
                        historyMessages = emptyList(),
                        settings = settings.value,
                        memories = emptyList(),
                        isOnline = deviceManager.isNetworkOnline(),
                        localModelAvailability = _localModelAvailability.value
                    ).collect { ev ->
                        if (ev is AiStreamEvent.Completed) {
                            _chatState.value = _chatState.value.copy(statusBanner = ev.fullText)
                        }
                    }
                }
            }
        }
    }

    // Automation Routines CRUD & Safe Execution
    fun saveRoutine(
        id: String? = null,
        name: String,
        description: String,
        triggerType: String,
        triggerPhrase: String,
        actions: List<String>,
        enabled: Boolean = true
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val existing = id?.let { dao.getRoutineById(it) }
            val now = System.currentTimeMillis()
            val routine = (existing ?: AutomationRoutineEntity(name = cleanName)).copy(
                name = cleanName,
                description = description.trim(),
                triggerType = triggerType,
                triggerPhrase = triggerPhrase.trim(),
                actionsJson = RoutineActionCodec.encode(actions),
                enabled = enabled,
                updatedAt = now
            )
            dao.upsertRoutine(routine)
            _routineStatusBanner.value = "Saved routine \"${routine.name}\"."
        }
    }

    fun toggleRoutineEnabled(routine: AutomationRoutineEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = routine.copy(
                enabled = enabled,
                lastRunStatus = if (enabled) "Enabled" else "Disabled by user",
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertRoutine(updated)
            _routineStatusBanner.value = "Routine \"${updated.name}\" ${if (enabled) "enabled" else "disabled"}."
        }
    }

    fun deleteRoutine(id: String) {
        viewModelScope.launch {
            dao.deleteRoutineById(id)
            _routineStatusBanner.value = "Routine deleted."
        }
    }

    fun runRoutineNow(routineId: String) {
        viewModelScope.launch {
            executeRoutineInternal(routineId)
        }
    }

    suspend fun executeRoutineInternal(routineId: String): String {
        val routine = dao.getRoutineById(routineId) ?: return "Routine not found."
        if (!routine.enabled) {
            val msg = "Skipped \"${routine.name}\": routine is turned OFF."
            dao.upsertRoutine(routine.copy(lastRunStatus = msg, updatedAt = System.currentTimeMillis()))
            _routineStatusBanner.value = msg
            return msg
        }

        val steps = RoutineActionCodec.decode(routine.actionsJson)
        if (steps.isEmpty()) {
            val msg = "Routine \"${routine.name}\" has no steps configured."
            dao.upsertRoutine(routine.copy(lastRunStatus = msg, updatedAt = System.currentTimeMillis()))
            _routineStatusBanner.value = msg
            return msg
        }

        val lockedNow = SecurityPolicyEngine.isDeviceLocked(appContext)
        val allowLockSafe = settings.value.lockScreenAssistanceEnabled
        val outcomes = mutableListOf<String>()
        val hasAccessibilityStep = steps.any {
            val l = it.lowercase()
            l == "scroll down" || l == "scroll up" || l == "go back" || l == "go home" || l.startsWith("tap ")
        }
        if (hasAccessibilityStep) {
            TouchAiAccessibilityService.startGuidedAutomationPreview("Running routine: ${routine.name}")
        }

        for (step in steps) {
            if (hasAccessibilityStep && !TouchAiAccessibilityService.automationState.value.isAutomationRunning) {
                outcomes.add("Stopped by user before step \"$step\".")
                break
            }
            val policy = SecurityPolicyEngine.evaluateCommand(step, lockedNow, allowLockSafe)
            when (policy) {
                is CommandPolicyResult.BlockedDestructive -> {
                    recordAuditLog("ROUTINE_BLOCKED_DESTRUCTIVE", "${routine.name}: $step", true)
                    outcomes.add("Blocked \"$step\": ${policy.reason}")
                }
                is CommandPolicyResult.BlockedLockScreen -> {
                    recordAuditLog("ROUTINE_BLOCKED_LOCK_SCREEN", "${routine.name}: $step", true)
                    outcomes.add("Locked \"$step\": ${policy.reason}")
                }
                is CommandPolicyResult.RequiresConfirmation, CommandPolicyResult.Allowed -> {
                    val localRes = deviceManager.tryHandleLocalDeviceCommand(step) { act ->
                        TouchAiAccessibilityService.runSafeAction(act)
                    }
                    if (localRes.handled) {
                        if (localRes.pendingConfirmation != null) {
                            val pending = localRes.pendingConfirmation
                            val kind = when (pending.actionType) {
                                PendingDeviceActionType.CALL_NUMBER -> ConfirmedActionKind.CALL
                                PendingDeviceActionType.COMPOSE_MESSAGE -> ConfirmedActionKind.SMS
                                PendingDeviceActionType.SHARE_TEXT -> ConfirmedActionKind.SHARE
                            }
                            _pendingConfirmedAction.value = PendingConfirmedAction(
                                id = UUID.randomUUID().toString(),
                                kind = kind,
                                title = pending.summaryTitle,
                                reason = pending.reason,
                                targetRecipient = pending.targetNameOrRecipient,
                                payloadText = pending.payloadText
                            )
                        }
                        outcomes.add(localRes.replyText)
                    } else {
                        outcomes.add("Step queued/noted: $step")
                    }
                }
            }
        }
        if (hasAccessibilityStep) {
            TouchAiAccessibilityService.cancelAutomation("Completed routine: ${routine.name}")
        }

        val summary = outcomes.joinToString(" | ")
        dao.upsertRoutine(
            routine.copy(
                lastRunStatus = summary.take(240),
                lastRunAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        refreshDeviceState()
        _routineStatusBanner.value = "Routine \"${routine.name}\": $summary"
        return summary
    }

    // Smart Daily Planner CRUD & Reminders
    fun savePlannerTask(
        id: String? = null,
        title: String,
        notes: String = "",
        dueAtMillis: Long? = null,
        enableReminder: Boolean = false,
        source: String = "manual"
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        viewModelScope.launch {
            val taskId = id ?: UUID.randomUUID().toString()
            val reminderOutcome = if (enableReminder && dueAtMillis != null) {
                ReminderScheduler.scheduleTaskReminder(
                    context = appContext,
                    taskId = taskId,
                    title = cleanTitle,
                    notes = notes.trim(),
                    triggerAtMillis = dueAtMillis,
                    notificationsEnabledInApp = settings.value.notificationsEnabled
                )
            } else {
                ReminderScheduler.cancelTaskReminder(appContext, taskId)
                null
            }
            val now = System.currentTimeMillis()
            val entity = PlannerTaskEntity(
                id = taskId,
                title = cleanTitle,
                notes = notes.trim(),
                dueAtMillis = dueAtMillis,
                reminderScheduled = reminderOutcome?.scheduled == true,
                completed = false,
                source = source,
                createdAt = now,
                updatedAt = now
            )
            dao.upsertPlannerTask(entity)
            _plannerStatusBanner.value = reminderOutcome?.statusMessage ?: "Task \"$cleanTitle\" saved locally."
        }
    }

    fun togglePlannerTaskCompleted(task: PlannerTaskEntity) {
        viewModelScope.launch {
            val next = !task.completed
            if (next) ReminderScheduler.cancelTaskReminder(appContext, task.id)
            dao.upsertPlannerTask(
                task.copy(
                    completed = next,
                    reminderScheduled = if (next) false else task.reminderScheduled,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deletePlannerTask(taskId: String) {
        viewModelScope.launch {
            ReminderScheduler.cancelTaskReminder(appContext, taskId)
            dao.deletePlannerTaskById(taskId)
        }
    }

    // Floating Overlay & Notification Briefing & Privacy Stats
    fun setFloatingAssistantEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                val started = FloatingAssistantService.startService(appContext)
                settingsStore.updateFloatingAssistantEnabled(started)
            } else {
                FloatingAssistantService.stopService(appContext)
                settingsStore.updateFloatingAssistantEnabled(false)
            }
        }
    }

    fun updateNotificationBriefingSettings(
        enabled: Boolean,
        paused: Boolean,
        excludedPackages: Set<String>
    ) {
        viewModelScope.launch {
            settingsStore.updateNotificationBriefingSettings(enabled, paused, excludedPackages)
        }
    }

    fun runNotificationBriefing(useAiSummary: Boolean) {
        val current = settings.value
        val lockedNow = SecurityPolicyEngine.isDeviceLocked(appContext)
        _isDeviceLocked.value = lockedNow
        val briefing = TouchAiNotificationListenerService.buildLocalBriefing(
            excludedPackages = current.excludedNotificationPackages,
            paused = current.notificationBriefingPaused,
            isDeviceLocked = lockedNow
        )
        _briefingSummaryText.value = briefing.summaryText
        if (useAiSummary && !briefing.blockedByLockScreen && !briefing.paused && briefing.includedItems.isNotEmpty()) {
            _pendingConfirmedAction.value = PendingConfirmedAction(
                id = UUID.randomUUID().toString(),
                kind = ConfirmedActionKind.AI_NOTIFICATION_BRIEFING,
                title = "Confirm AI Notification Briefing",
                reason = "Send ${briefing.includedItems.size} recent notification snippet(s) (excluding blocked apps) to ${current.providerMode.label} for summarization?",
                targetRecipient = current.providerMode.label,
                payloadText = briefing.summaryText,
                sourceItems = briefing.includedItems
            )
        }
    }

    fun clearCapturedNotifications() {
        TouchAiNotificationListenerService.clearInMemoryCache()
        _briefingSummaryText.value = "Cleared in-memory notification cache."
    }

    fun setAnonymousUsageStats(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateAnonymousUsageStats(enabled)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.shutdown()
    }
}
