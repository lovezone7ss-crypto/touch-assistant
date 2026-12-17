package com.example.voice

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.AiOrchestrator
import com.example.ai.AiStreamEvent
import com.example.automation.TouchAiAccessibilityService
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.local.SavedBookEntryEntity
import com.example.data.local.TouchAiDatabase
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.SettingsStore
import com.example.device.DeviceControlManager
import com.example.search.OnlineSearchRepository
import com.example.security.CommandPolicyResult
import com.example.security.SecurityPolicyEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class BackgroundAssistantStatus {
    STOPPED,
    STANDBY,
    AWAITING_COMMAND,
    PROCESSING,
    SPEAKING,
    PAUSED,
    ERROR
}

data class BackgroundServiceState(
    val serviceRunning: Boolean = false,
    val status: BackgroundAssistantStatus = BackgroundAssistantStatus.STOPPED,
    val isPaused: Boolean = false,
    val activeWakePhrase: String = WakeWordMatcher.DEFAULT_WAKE_PHRASE,
    val lastHeardTranscript: String = "",
    val lastReply: String = "",
    val lastError: String? = null,
    val updatedAtMs: Long = 0L
)

class BackgroundAssistantService : Service() {

    companion object {
        const val CHANNEL_ID = "touch_ai_bg_assistant"
        const val BOOT_CHANNEL_ID = "touch_ai_bg_boot_notice"
        const val NOTIFICATION_ID = 4102
        const val BOOT_NOTIFICATION_ID = 4103

        const val ACTION_START = "com.example.voice.ACTION_START_BG_ASSISTANT"
        const val ACTION_PAUSE = "com.example.voice.ACTION_PAUSE_BG_ASSISTANT"
        const val ACTION_RESUME = "com.example.voice.ACTION_RESUME_BG_ASSISTANT"
        const val ACTION_STOP = "com.example.voice.ACTION_STOP_BG_ASSISTANT"
        const val EXTRA_TEST_TRANSCRIPT = "extra_test_transcript"

        private val _serviceState = MutableStateFlow(BackgroundServiceState())
        val serviceState: StateFlow<BackgroundServiceState> = _serviceState.asStateFlow()

        fun startService(context: Context): Result<Unit> {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) {
                _serviceState.value = _serviceState.value.copy(
                    serviceRunning = false,
                    status = BackgroundAssistantStatus.ERROR,
                    lastError = "Microphone permission is required before starting Background Assistant."
                )
                return Result.failure(SecurityException("Missing RECORD_AUDIO permission"))
            }
            return try {
                val intent = Intent(context, BackgroundAssistantService::class.java).apply {
                    action = ACTION_START
                }
                ContextCompat.startForegroundService(context, intent)
                Result.success(Unit)
            } catch (e: Exception) {
                _serviceState.value = _serviceState.value.copy(
                    serviceRunning = false,
                    status = BackgroundAssistantStatus.ERROR,
                    lastError = e.localizedMessage ?: "Failed to start Background Assistant service."
                )
                Result.failure(e)
            }
        }

        fun pauseService(context: Context) {
            try {
                context.startService(
                    Intent(context, BackgroundAssistantService::class.java).apply { action = ACTION_PAUSE }
                )
            } catch (_: Exception) {
                _serviceState.value = _serviceState.value.copy(
                    isPaused = true,
                    status = BackgroundAssistantStatus.PAUSED
                )
            }
        }

        fun resumeService(context: Context) {
            try {
                context.startService(
                    Intent(context, BackgroundAssistantService::class.java).apply { action = ACTION_RESUME }
                )
            } catch (_: Exception) {
                startService(context)
            }
        }

        fun stopService(context: Context) {
            try {
                context.stopService(Intent(context, BackgroundAssistantService::class.java))
            } catch (_: Exception) {
            }
            _serviceState.value = BackgroundServiceState(
                serviceRunning = false,
                status = BackgroundAssistantStatus.STOPPED,
                isPaused = false,
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var settingsStore: SettingsStore
    private lateinit var deviceManager: DeviceControlManager
    private lateinit var aiOrchestrator: AiOrchestrator
    private lateinit var voiceEngine: VoiceEngine

    private var wakeLock: PowerManager.WakeLock? = null
    private var currentSettings: AssistantSettings = AssistantSettings()
    private var settingsJob: Job? = null
    private var standbyLoopJob: Job? = null
    private var commandTimeoutJob: Job? = null
    private var awaitingCommandAfterWake = false

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(applicationContext)
        deviceManager = DeviceControlManager(applicationContext)
        aiOrchestrator = AiOrchestrator()
        voiceEngine = VoiceEngine(applicationContext)
        ensureNotificationChannel()

        settingsJob = serviceScope.launch {
            settingsStore.settingsFlow.collectLatest { loaded ->
                currentSettings = loaded
                voiceEngine.syncWithSettings(loaded)
                _serviceState.value = _serviceState.value.copy(
                    activeWakePhrase = loaded.wakeWordPhrase.ifBlank { WakeWordMatcher.DEFAULT_WAKE_PHRASE }
                )
                refreshWakeLock(loaded)
                if (_serviceState.value.serviceRunning && !loaded.backgroundAssistantEnabled) {
                    handleStop()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                handleStop()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                handlePause()
                return START_STICKY
            }
            ACTION_RESUME -> {
                handleResume()
                return START_STICKY
            }
        }

        val hasMic = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _serviceState.value = _serviceState.value.copy(
                serviceRunning = false,
                status = BackgroundAssistantStatus.ERROR,
                lastError = "Microphone permission revoked. Background Assistant stopped."
            )
            stopSelf()
            return START_NOT_STICKY
        }

        promoteToForeground(
            buildNotification(
                title = "Touch AI Background Assistant",
                body = "Standby for \"${currentSettings.wakeWordPhrase.ifBlank { WakeWordMatcher.DEFAULT_WAKE_PHRASE }}\"",
                paused = false
            )
        )

        _serviceState.value = _serviceState.value.copy(
            serviceRunning = true,
            status = BackgroundAssistantStatus.STANDBY,
            isPaused = false,
            lastError = null,
            updatedAtMs = System.currentTimeMillis()
        )

        val simulatedTranscript = intent?.getStringExtra(EXTRA_TEST_TRANSCRIPT)
        if (!simulatedTranscript.isNullOrBlank()) {
            serviceScope.launch {
                val loaded = settingsStore.settingsFlow.first()
                currentSettings = loaded
                handleRecognizedUtterance(simulatedTranscript)
            }
        } else {
            serviceScope.launch {
                currentSettings = settingsStore.settingsFlow.first()
                refreshWakeLock(currentSettings)
                scheduleWakeStandbyCycle()
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            startForeground(NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun handlePause() {
        awaitingCommandAfterWake = false
        commandTimeoutJob?.cancel()
        standbyLoopJob?.cancel()
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        releaseWakeLock()
        _serviceState.value = _serviceState.value.copy(
            serviceRunning = true,
            isPaused = true,
            status = BackgroundAssistantStatus.PAUSED,
            updatedAtMs = System.currentTimeMillis()
        )
        updateNotification(
            title = "Touch AI Background Assistant (Paused)",
            body = "Microphone standby paused. Tap Resume when ready.",
            paused = true
        )
    }

    private fun handleResume() {
        val hasMic = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _serviceState.value = _serviceState.value.copy(
                status = BackgroundAssistantStatus.ERROR,
                lastError = "Cannot resume: Microphone permission not granted."
            )
            handleStop()
            return
        }
        _serviceState.value = _serviceState.value.copy(
            serviceRunning = true,
            isPaused = false,
            status = BackgroundAssistantStatus.STANDBY,
            lastError = null,
            updatedAtMs = System.currentTimeMillis()
        )
        refreshWakeLock(currentSettings)
        updateNotification(
            title = "Touch AI Background Assistant",
            body = "Standby for \"${currentSettings.wakeWordPhrase.ifBlank { WakeWordMatcher.DEFAULT_WAKE_PHRASE }}\"",
            paused = false
        )
        scheduleWakeStandbyCycle()
    }

    private fun handleStop() {
        awaitingCommandAfterWake = false
        commandTimeoutJob?.cancel()
        standbyLoopJob?.cancel()
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        releaseWakeLock()
        _serviceState.value = BackgroundServiceState(
            serviceRunning = false,
            status = BackgroundAssistantStatus.STOPPED,
            isPaused = false,
            activeWakePhrase = currentSettings.wakeWordPhrase,
            updatedAtMs = System.currentTimeMillis()
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun scheduleWakeStandbyCycle() {
        standbyLoopJob?.cancel()
        if (_serviceState.value.isPaused || !currentSettings.wakeWordEnabled) {
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _serviceState.value = _serviceState.value.copy(
                status = BackgroundAssistantStatus.ERROR,
                lastError = "Microphone permission revoked."
            )
            handleStop()
            return
        }

        // Respect OS screen-off setting: if screen-off listening is disabled and screen is not interactive, pause standby cleanly
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (!currentSettings.screenOffListeningEnabled && pm != null && !pm.isInteractive) {
            standbyLoopJob = serviceScope.launch {
                delay(2500)
                scheduleWakeStandbyCycle()
            }
            return
        }

        val locale = voiceEngine.resolveLocale(
            currentSettings.conversationLanguage,
            currentSettings.appLanguage
        )

        standbyLoopJob = serviceScope.launch {
            delay(350)
            if (_serviceState.value.isPaused || voiceEngine.state.value.isSpeaking) return@launch
            voiceEngine.startListening(
                locale = locale,
                preferOffline = !awaitingCommandAfterWake,
                onPartial = { },
                onFinal = { transcript ->
                    serviceScope.launch {
                        handleRecognizedUtterance(transcript)
                    }
                },
                onError = { err ->
                    val hasStill = ContextCompat.checkSelfPermission(
                        applicationContext,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasStill) {
                        _serviceState.value = _serviceState.value.copy(
                            status = BackgroundAssistantStatus.ERROR,
                            lastError = "Microphone permission revoked."
                        )
                        handleStop()
                    } else if (!_serviceState.value.isPaused) {
                        serviceScope.launch {
                            delay(1500)
                            scheduleWakeStandbyCycle()
                        }
                    }
                }
            )
        }
    }

    suspend fun handleRecognizedUtterance(rawTranscript: String) {
        val transcript = rawTranscript.trim()
        if (transcript.isBlank()) {
            scheduleWakeStandbyCycle()
            return
        }

        _serviceState.value = _serviceState.value.copy(
            lastHeardTranscript = transcript,
            updatedAtMs = System.currentTimeMillis()
        )

        if (!awaitingCommandAfterWake && currentSettings.wakeWordEnabled) {
            val match = WakeWordMatcher.matchWakePhrase(transcript, currentSettings.wakeWordPhrase)
            if (!match.matched) {
                // Local ambient audio did NOT match wake word — discard locally and NEVER send to cloud AI
                scheduleWakeStandbyCycle()
                return
            }
            if (match.trailingCommand.isBlank()) {
                // Matched standalone wake phrase -> await command with idleTimeoutSeconds
                awaitingCommandAfterWake = true
                _serviceState.value = _serviceState.value.copy(
                    status = BackgroundAssistantStatus.AWAITING_COMMAND,
                    updatedAtMs = System.currentTimeMillis()
                )
                updateNotification(
                    title = "Touch AI Listening...",
                    body = "Speak your command now",
                    paused = false
                )
                startIdleCommandWaitTimer()
                scheduleWakeStandbyCycle()
                return
            } else {
                // Wake phrase + inline command, e.g. "Hey Touch, what is 25 multiplied by 4?"
                executeHandsFreeCommand(match.trailingCommand)
                return
            }
        }

        awaitingCommandAfterWake = false
        commandTimeoutJob?.cancel()
        executeHandsFreeCommand(transcript)
    }

    private fun startIdleCommandWaitTimer() {
        commandTimeoutJob?.cancel()
        commandTimeoutJob = serviceScope.launch {
            val sec = currentSettings.idleTimeoutSeconds.coerceIn(10, 30)
            delay(sec * 1000L)
            if (awaitingCommandAfterWake && _serviceState.value.status == BackgroundAssistantStatus.AWAITING_COMMAND) {
                awaitingCommandAfterWake = false
                _serviceState.value = _serviceState.value.copy(
                    status = BackgroundAssistantStatus.STANDBY,
                    updatedAtMs = System.currentTimeMillis()
                )
                updateNotification(
                    title = "Touch AI Background Assistant",
                    body = "Standby for \"${currentSettings.wakeWordPhrase}\"",
                    paused = false
                )
            }
        }
    }

    private suspend fun executeHandsFreeCommand(command: String) {
        // Active task started -> ensure idle wait timer never interrupts execution
        commandTimeoutJob?.cancel()
        awaitingCommandAfterWake = false

        _serviceState.value = _serviceState.value.copy(
            status = BackgroundAssistantStatus.PROCESSING,
            updatedAtMs = System.currentTimeMillis()
        )
        updateNotification(
            title = "Touch AI Processing...",
            body = command.take(64),
            paused = false
        )

        val locked = SecurityPolicyEngine.isDeviceLocked(applicationContext)
        if (locked && !currentSettings.lockScreenAssistanceEnabled) {
            speakReplyAndResumeStandby("Lock-screen voice assistance is turned off in Background Assistant settings.")
            return
        }

        val policy = SecurityPolicyEngine.evaluateCommand(command, isDeviceCurrentlyLocked = locked)
        when (policy) {
            is CommandPolicyResult.BlockedDestructive -> {
                speakReplyAndResumeStandby(policy.reason)
                return
            }
            is CommandPolicyResult.BlockedLockScreen -> {
                speakReplyAndResumeStandby(policy.reason)
                return
            }
            is CommandPolicyResult.RequiresConfirmation, CommandPolicyResult.Allowed -> Unit
        }

        val db = TouchAiDatabase.getInstance(applicationContext)
        val dao = db.touchAiDao()

        // 1. Voice-based Saved Book intent
        when (val bookParse = VoiceBookSaveParser.parse(command)) {
            is VoiceBookSaveResult.Parsed -> {
                val matchingBook = dao.getSavedBooksOnce().firstOrNull {
                    it.name.equals(bookParse.bookName, ignoreCase = true)
                }
                if (matchingBook != null) {
                    val now = System.currentTimeMillis()
                    dao.upsertSavedBookEntry(
                        SavedBookEntryEntity(
                            bookId = matchingBook.id,
                            title = bookParse.contentToSave.split(" ").take(5).joinToString(" ").take(64),
                            content = bookParse.contentToSave,
                            entryType = if (bookParse.isCommandEntry) "COMMAND" else "NOTE",
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                    val newCount = dao.countEntriesForBook(matchingBook.id)
                    dao.upsertSavedBook(matchingBook.copy(entryCount = newCount, updatedAt = now))
                    speakReplyAndResumeStandby(
                        "Saved ${if (bookParse.isCommandEntry) "command" else "note"} to ${matchingBook.name}."
                    )
                } else {
                    speakReplyAndResumeStandby(
                        "No Saved Book named ${bookParse.bookName} exists yet. Open Touch AI to confirm creating it."
                    )
                }
                return
            }
            is VoiceBookSaveResult.Ambiguous -> {
                speakReplyAndResumeStandby(bookParse.reason)
                return
            }
            VoiceBookSaveResult.NotABookSaveCommand -> Unit
        }

        // 2. Offline Remember intent
        val rememberPair = aiOrchestrator.extractRememberIntent(command)
        if (rememberPair != null) {
            dao.upsertMemory(
                MemoryEntity(
                    category = MemoryCategory.PERSONAL_FACT.name,
                    title = rememberPair.first,
                    content = rememberPair.second,
                    pinned = true,
                    source = "assistant"
                )
            )
            speakReplyAndResumeStandby("Saved to Memory Center: ${rememberPair.second}.")
            return
        }

        // 3. Offline Device Control command
        val localCmd = deviceManager.tryHandleLocalDeviceCommand(command) { action ->
            TouchAiAccessibilityService.runSafeAction(action)
        }
        if (localCmd.handled) {
            speakReplyAndResumeStandby(localCmd.replyText)
            return
        }

        // 4. Offline Natural Math (e.g. "what is 25 multiplied by 4?")
        val offlineMath = aiOrchestrator.evaluateOfflineMath(command)
        if (offlineMath != null) {
            speakReplyAndResumeStandby(offlineMath)
            return
        }

        // 5. Online / Offline AI Orchestrator (with optional live search for weather/current queries)
        val isOnline = deviceManager.isNetworkOnline()
        val citations = if (isOnline && aiOrchestrator.shouldAutoSearchOnline(command)) {
            OnlineSearchRepository(applicationContext).search(command, currentSettings.appLanguage.code).results
        } else emptyList()
        val memories = dao.getMemoriesOnce()
        var finalText = ""
        var errorText: String? = null

        aiOrchestrator.streamChatReply(
            userPrompt = command,
            historyMessages = emptyList(),
            settings = currentSettings,
            memories = memories,
            isOnline = isOnline,
            searchResults = citations
        ).collect { event ->
            when (event) {
                is AiStreamEvent.Completed -> finalText = event.fullText
                is AiStreamEvent.Error -> errorText = event.message
                is AiStreamEvent.Partial -> Unit
            }
        }

        val reply = finalText.ifBlank { errorText ?: "I could not process that request right now." }
        speakReplyAndResumeStandby(reply)
    }

    private fun speakReplyAndResumeStandby(replyText: String) {
        _serviceState.value = _serviceState.value.copy(
            status = BackgroundAssistantStatus.SPEAKING,
            lastReply = replyText,
            updatedAtMs = System.currentTimeMillis()
        )
        updateNotification(
            title = "Touch AI Speaking...",
            body = replyText.take(64),
            paused = false
        )

        val locale = voiceEngine.resolveLocale(
            currentSettings.conversationLanguage,
            currentSettings.appLanguage
        )
        voiceEngine.speakWithSettings(
            text = replyText,
            settings = currentSettings,
            locale = locale,
            onDone = {
                if (!_serviceState.value.isPaused && _serviceState.value.serviceRunning) {
                    _serviceState.value = _serviceState.value.copy(
                        status = BackgroundAssistantStatus.STANDBY,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    updateNotification(
                        title = "Touch AI Background Assistant",
                        body = "Standby for \"${currentSettings.wakeWordPhrase}\"",
                        paused = false
                    )
                    scheduleWakeStandbyCycle()
                }
            }
        )
    }

    @SuppressLint("WakelockTimeout")
    private fun refreshWakeLock(settings: AssistantSettings) {
        val shouldHold = _serviceState.value.serviceRunning &&
            !_serviceState.value.isPaused &&
            settings.screenOffListeningEnabled
        if (shouldHold) {
            if (wakeLock?.isHeld != true) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TouchAi::BgWakeLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Touch AI Background Assistant",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Visible status & controls while background hands-free assistant is running."
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    BOOT_CHANNEL_ID,
                    "Touch AI Boot Reminder",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifies you after device restart to resume background voice standby."
                }
            )
        }
    }

    private fun updateNotification(title: String, body: String, paused: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(title, body, paused))
    }

    private fun buildNotification(title: String, body: String, paused: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleActionIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, BackgroundAssistantService::class.java).apply {
                action = if (paused) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, BackgroundAssistantService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, if (paused) "Resume" else "Pause", toggleActionIntent)
            .addAction(0, "Stop Assistant", stopIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        settingsJob?.cancel()
        standbyLoopJob?.cancel()
        commandTimeoutJob?.cancel()
        releaseWakeLock()
        voiceEngine.shutdown()
        serviceScope.cancel()
        _serviceState.value = BackgroundServiceState(
            serviceRunning = false,
            status = BackgroundAssistantStatus.STOPPED,
            updatedAtMs = System.currentTimeMillis()
        )
        super.onDestroy()
    }
}
