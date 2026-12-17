package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.core.content.ContextCompat
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.VoiceEngineType
import com.example.i18n.AppLanguage
import com.example.i18n.ConversationLanguageMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.sqrt

enum class VoiceGender { FEMININE, MASCULINE }

data class VoiceStudioProfile(
    val id: String,
    val displayName: String,
    val gender: VoiceGender,
    val styleTag: String,
    val defaultPitch: Float,
    val defaultSpeed: Float,
    val preferredKeywords: List<String>,
    val systemVoiceName: String? = null,
    val availableOnDevice: Boolean = false
)

data class VoiceLanguageSupport(
    val code: String,
    val label: String,
    val supported: Boolean,
    val detail: String
)

data class VoiceEngineState(
    val ttsReady: Boolean = false,
    val ttsEngineLabel: String = "Initializing...",
    val speechRecognitionAvailable: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeSpeechProvider: String = "Android Device TTS",
    val rmsLevel: Float = 0f,
    val partialTranscript: String = "",
    val lastError: String? = null,
    val lastLanguageNotice: String? = null,
    val profiles: List<VoiceStudioProfile> = defaultVoiceProfiles(),
    val referenceVoices: List<ReferenceVoiceSlot> = referenceVoiceNames(),
    val elevenLabsAccountVoices: List<ElevenLabsAccountVoice> = emptyList(),
    val isValidatingElevenLabs: Boolean = false,
    val elevenLabsValidationValid: Boolean? = null,
    val elevenLabsValidationMessage: String? = null,
    val languageSupportMap: Map<String, VoiceLanguageSupport> = emptyMap(),
    val supportsSpeedControl: Boolean = true,
    val supportsPitchControl: Boolean = true,
    val isEnrollingOwnerVoice: Boolean = false,
    val enrollmentSecondsElapsed: Int = 0
)

fun defaultVoiceProfiles(): List<VoiceStudioProfile> = listOf(
    VoiceStudioProfile("aria_f1", "Aria", VoiceGender.FEMININE, "Warm & Balanced", 1.04f, 1.0f, listOf("female", "f00", "sfg", "tpf", "aria", "en-us-x-sfg")),
    VoiceStudioProfile("nadia_f2", "Nadia", VoiceGender.FEMININE, "Clear & Studio", 1.10f, 0.96f, listOf("female", "iol", "tpd", "bn", "hi", "ar", "nadia")),
    VoiceStudioProfile("zara_f3", "Zara", VoiceGender.FEMININE, "Crisp & Expressive", 1.14f, 1.04f, listOf("female", "iob", "es", "zara", "neural")),
    VoiceStudioProfile("liam_m1", "Liam", VoiceGender.MASCULINE, "Calm & Natural", 0.90f, 1.0f, listOf("male", "iom", "tpc", "gba", "liam")),
    VoiceStudioProfile("arjun_m2", "Arjun", VoiceGender.MASCULINE, "Deep & Authoritative", 0.84f, 0.95f, listOf("male", "ind", "iom", "arjun", "iol")),
    VoiceStudioProfile("tariq_m3", "Tariq", VoiceGender.MASCULINE, "Energetic & Clear", 0.95f, 1.04f, listOf("male", "ar", "tpe", "tariq", "gbb"))
)

class VoiceEngine(
    private val context: Context,
    val elevenLabsClient: ElevenLabsClient = ElevenLabsClient()
) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(
        VoiceEngineState(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaPlayer: MediaPlayer? = null
    private var activeElevenLabsJob: Job? = null
    private var enrollmentJob: Job? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var currentCacheFile: File? = null

    private var onFinalTranscriptCallback: ((String) -> Unit)? = null
    private var onSpeechFinishedCallback: (() -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(
                                isSpeaking = true,
                                activeSpeechProvider = "Android Device TTS",
                                lastError = null
                            )
                        }

                        override fun onDone(utteranceId: String?) {
                            abandonSpeechAudioFocus()
                            _state.value = _state.value.copy(isSpeaking = false)
                            onSpeechFinishedCallback?.invoke()
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            abandonSpeechAudioFocus()
                            _state.value = _state.value.copy(
                                isSpeaking = false,
                                lastError = "Text-to-Speech playback failed."
                            )
                            onSpeechFinishedCallback?.invoke()
                        }
                    })
                    val engine = tts?.defaultEngine ?: "System TTS"
                    _state.value = _state.value.copy(
                        ttsReady = true,
                        ttsEngineLabel = engine
                    )
                    refreshAvailableVoices(Locale.getDefault())
                } else {
                    _state.value = _state.value.copy(
                        ttsReady = false,
                        ttsEngineLabel = "Unavailable on device"
                    )
                }
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                ttsReady = false,
                ttsEngineLabel = "TTS init error: ${e.localizedMessage}"
            )
        }
    }

    fun resolveLocale(convMode: ConversationLanguageMode, appLanguage: AppLanguage): Locale {
        val tag = convMode.bcp47 ?: appLanguage.bcp47
        return Locale.forLanguageTag(tag)
    }

    fun syncWithSettings(settings: AssistantSettings) {
        val isElevenLabs = settings.voiceEngineType == VoiceEngineType.ELEVENLABS
        val verifiedNames = _state.value.elevenLabsAccountVoices.map { it.voiceId }.toSet()
        val updatedRef = referenceVoiceNames().map { slot ->
            val mappedId = settings.elevenLabsVoiceIds[slot.id].orEmpty()
            slot.copy(
                configuredVoiceId = mappedId,
                verifiedInAccount = mappedId.isNotBlank() && (verifiedNames.isEmpty() || mappedId in verifiedNames)
            )
        }
        val locale = resolveLocale(settings.conversationLanguage, settings.appLanguage)
        refreshAvailableVoices(locale)
        val langSupport = computeAllLanguageSupport(settings)
        _state.value = _state.value.copy(
            referenceVoices = updatedRef,
            languageSupportMap = langSupport,
            supportsSpeedControl = true,
            supportsPitchControl = !isElevenLabs
        )
    }

    fun computeAllLanguageSupport(settings: AssistantSettings): Map<String, VoiceLanguageSupport> {
        val isElevenLabs = settings.voiceEngineType == VoiceEngineType.ELEVENLABS &&
            settings.elevenLabsApiKey.isNotBlank() &&
            hasActiveElevenLabsVoice(settings)

        return AppLanguage.entries.associate { lang ->
            val loc = Locale.forLanguageTag(lang.bcp47)
            lang.code to inspectLanguageSupport(loc, isElevenLabs)
        }
    }

    private fun hasActiveElevenLabsVoice(settings: AssistantSettings): Boolean =
        settings.elevenLabsVoiceIds[settings.selectedVoiceProfileId]?.isNotBlank() == true

    fun inspectLanguageSupport(locale: Locale, useElevenLabs: Boolean): VoiceLanguageSupport {
        val langCode = locale.language.lowercase()
        val display = locale.displayLanguage.ifBlank { langCode.uppercase() }
        if (useElevenLabs) {
            // eleven_multilingual_v2 supports English, Hindi, Arabic, Spanish reliably; Bengali is not natively supported by v2
            return when (langCode) {
                "en", "hi", "ar", "es" -> VoiceLanguageSupport(
                    code = langCode,
                    label = display,
                    supported = true,
                    detail = "Supported by ElevenLabs (eleven_multilingual_v2)"
                )
                else -> VoiceLanguageSupport(
                    code = langCode,
                    label = display,
                    supported = false,
                    detail = "Bengali (bn) is not guaranteed by ElevenLabs v2; install device Bengali TTS or allow fallback."
                )
            }
        }

        val engine = tts
        if (engine == null || !_state.value.ttsReady) {
            return VoiceLanguageSupport(
                code = langCode,
                label = display,
                supported = false,
                detail = "Android TTS engine not ready"
            )
        }
        val avail = try {
            engine.isLanguageAvailable(locale)
        } catch (_: Exception) {
            TextToSpeech.LANG_NOT_SUPPORTED
        }
        val isOk = avail >= TextToSpeech.LANG_AVAILABLE
        val voiceCount = try {
            engine.voices?.count { it.locale.language.equals(langCode, ignoreCase = true) } ?: 0
        } catch (_: Exception) {
            0
        }
        return if (isOk) {
            VoiceLanguageSupport(
                code = langCode,
                label = display,
                supported = true,
                detail = if (voiceCount > 0) "$voiceCount installed TTS voice(s)" else "Language data installed"
            )
        } else {
            VoiceLanguageSupport(
                code = langCode,
                label = display,
                supported = false,
                detail = "Voice pack for $display not installed in Android TTS"
            )
        }
    }

    fun refreshAvailableVoices(locale: Locale) {
        val engine = tts ?: return
        val allVoices: Set<Voice> = try {
            engine.voices ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }
        val langVoices = allVoices.filter {
            it.locale.language.equals(locale.language, ignoreCase = true)
        }
        val candidatePool = if (langVoices.isNotEmpty()) langVoices else allVoices.toList()
        val assigned = mutableSetOf<String>()

        val updated = defaultVoiceProfiles().map { profile ->
            val matched = candidatePool.firstOrNull { voice ->
                val vName = voice.name.lowercase()
                vName !in assigned && profile.preferredKeywords.any { kw -> vName.contains(kw) }
            } ?: candidatePool.firstOrNull { it.name.lowercase() !in assigned }

            if (matched != null) assigned.add(matched.name.lowercase())
            profile.copy(
                systemVoiceName = matched?.name,
                availableOnDevice = matched != null && langVoices.isNotEmpty()
            )
        }
        _state.value = _state.value.copy(profiles = updated)
    }

    fun validateElevenLabsKey(
        apiKey: String,
        existingMappings: Map<String, String>,
        onResult: (Result<Pair<List<ElevenLabsAccountVoice>, Map<String, String>>>) -> Unit
    ) {
        _state.value = _state.value.copy(
            isValidatingElevenLabs = true,
            elevenLabsValidationValid = null,
            elevenLabsValidationMessage = "Connecting to ElevenLabs..."
        )
        engineScope.launch {
            val res = elevenLabsClient.fetchAvailableVoices(apiKey)
            res.fold(
                onSuccess = { voices ->
                    val merged = elevenLabsClient.autoMatchReferenceVoices(voices, existingMappings)
                    val matchedCount = referenceVoiceNames().count { merged[it.id]?.isNotBlank() == true }
                    val msg = "Verified! ${voices.size} voice(s) accessible in account ($matchedCount reference name matches)."
                    _state.value = _state.value.copy(
                        isValidatingElevenLabs = false,
                        elevenLabsAccountVoices = voices,
                        elevenLabsValidationValid = true,
                        elevenLabsValidationMessage = msg,
                        referenceVoices = referenceVoiceNames().map { slot ->
                            val vid = merged[slot.id].orEmpty()
                            slot.copy(
                                configuredVoiceId = vid,
                                verifiedInAccount = vid.isNotBlank() && voices.any { it.voiceId == vid }
                            )
                        }
                    )
                    onResult(Result.success(voices to merged))
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "ElevenLabs validation failed."
                    _state.value = _state.value.copy(
                        isValidatingElevenLabs = false,
                        elevenLabsValidationValid = false,
                        elevenLabsValidationMessage = msg
                    )
                    onResult(Result.failure(err))
                }
            )
        }
    }

    fun speakWithSettings(
        text: String,
        settings: AssistantSettings,
        locale: Locale,
        onDone: (() -> Unit)? = null
    ) {
        if (text.isBlank()) {
            onDone?.invoke()
            return
        }
        val cleanText = cleanSpeechText(text)
        val useElevenLabs = settings.voiceEngineType == VoiceEngineType.ELEVENLABS &&
            settings.elevenLabsApiKey.isNotBlank()
        val elevenVoiceId = settings.elevenLabsVoiceIds[settings.selectedVoiceProfileId].orEmpty()

        if (useElevenLabs) {
            if (elevenVoiceId.isBlank()) {
                val msg = "Selected voice has no verified ElevenLabs Voice ID configured. Select an Android device voice or set a valid ElevenLabs Voice ID."
                _state.value = _state.value.copy(isSpeaking = false, lastError = msg)
                onDone?.invoke()
                return
            }
            val langSupport = inspectLanguageSupport(locale, useElevenLabs = true)
            if (!langSupport.supported && !settings.allowVoiceLanguageFallback) {
                _state.value = _state.value.copy(
                    isSpeaking = false,
                    lastLanguageNotice = langSupport.detail,
                    lastError = langSupport.detail
                )
                onDone?.invoke()
                return
            }
            speakViaElevenLabs(
                apiKey = settings.elevenLabsApiKey,
                voiceId = elevenVoiceId,
                text = cleanText,
                speed = settings.voiceSpeed,
                languageCode = if (langSupport.supported) locale.language else null,
                onDone = onDone
            )
            return
        }

        // Device TTS path
        val isRefVoice = settings.selectedVoiceProfileId.startsWith("ref_")
        if (isRefVoice) {
            _state.value = _state.value.copy(
                lastLanguageNotice = "Reference voice \"${referenceVoiceNames().firstOrNull { it.id == settings.selectedVoiceProfileId }?.displayName}\" requires ElevenLabs credentials + Voice ID; configure ElevenLabs or pick an Android Device Voice."
            )
        }
        speakDeviceTts(
            text = cleanText,
            profileId = settings.selectedVoiceProfileId,
            speed = settings.voiceSpeed,
            pitch = settings.voicePitch,
            locale = locale,
            allowLanguageFallback = settings.allowVoiceLanguageFallback,
            onDone = onDone
        )
    }

    fun speak(
        text: String,
        profileId: String,
        speed: Float,
        pitch: Float,
        locale: Locale,
        onDone: (() -> Unit)? = null
    ) {
        speakDeviceTts(
            text = cleanSpeechText(text),
            profileId = profileId,
            speed = speed,
            pitch = pitch,
            locale = locale,
            allowLanguageFallback = true,
            onDone = onDone
        )
    }

    private fun speakDeviceTts(
        text: String,
        profileId: String,
        speed: Float,
        pitch: Float,
        locale: Locale,
        allowLanguageFallback: Boolean,
        onDone: (() -> Unit)?
    ) {
        val engine = tts ?: run {
            onDone?.invoke()
            return
        }
        if (!_state.value.ttsReady || text.isBlank()) {
            onDone?.invoke()
            return
        }
        stopSpeaking()
        onSpeechFinishedCallback = onDone

        val support = inspectLanguageSupport(locale, useElevenLabs = false)
        if (!support.supported && !allowLanguageFallback) {
            val warning = "Voice output for ${locale.displayLanguage} (${locale.toLanguageTag()}) is not installed on this device TTS engine."
            _state.value = _state.value.copy(
                isSpeaking = false,
                lastLanguageNotice = warning,
                lastError = warning
            )
            onDone?.invoke()
            return
        }

        val langToUse = if (support.supported) {
            _state.value = _state.value.copy(lastLanguageNotice = null)
            locale
        } else {
            _state.value = _state.value.copy(
                lastLanguageNotice = "Speaking with fallback voice (${Locale.US.displayLanguage}) because ${locale.displayLanguage} voice data is missing."
            )
            Locale.US
        }

        val langResult = engine.setLanguage(langToUse)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }

        val profile = _state.value.profiles.firstOrNull { it.id == profileId }
        if (profile?.systemVoiceName != null && support.supported) {
            val matchedVoice = try {
                engine.voices?.firstOrNull { it.name == profile.systemVoiceName }
            } catch (_: Exception) {
                null
            }
            if (matchedVoice != null) {
                engine.voice = matchedVoice
            }
        }

        val effectivePitch = (pitch * (profile?.defaultPitch ?: 1.0f)).coerceIn(0.5f, 2.0f)
        val effectiveSpeed = (speed * (profile?.defaultSpeed ?: 1.0f)).coerceIn(0.5f, 2.0f)
        engine.setPitch(effectivePitch)
        engine.setSpeechRate(effectiveSpeed)

        requestSpeechAudioFocus()
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, UUID.randomUUID().toString())
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }

    private fun speakViaElevenLabs(
        apiKey: String,
        voiceId: String,
        text: String,
        speed: Float,
        languageCode: String?,
        onDone: (() -> Unit)?
    ) {
        stopSpeaking()
        onSpeechFinishedCallback = onDone
        _state.value = _state.value.copy(
            isSpeaking = true,
            activeSpeechProvider = "ElevenLabs Cloud",
            lastError = null
        )

        activeElevenLabsJob = engineScope.launch {
            val res = elevenLabsClient.synthesizeSpeechAudio(
                apiKey = apiKey,
                voiceId = voiceId,
                text = text,
                speed = speed,
                languageCode = languageCode
            )
            res.fold(
                onSuccess = { bytes ->
                    playAudioBytes(bytes, onDone)
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        lastError = err.localizedMessage ?: "ElevenLabs playback failed."
                    )
                    onDone?.invoke()
                }
            )
        }
    }

    private suspend fun playAudioBytes(bytes: ByteArray, onDone: (() -> Unit)?) {
        val tempFile = withContext(Dispatchers.IO) {
            File.createTempFile("touch_tts_", ".mp3", appContext.cacheDir).apply {
                writeBytes(bytes)
            }
        }
        currentCacheFile = tempFile
        requestSpeechAudioFocus()

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(tempFile.absolutePath)
                setOnCompletionListener {
                    releaseElevenLabsMedia()
                    _state.value = _state.value.copy(isSpeaking = false)
                    onDone?.invoke()
                }
                setOnErrorListener { _, _, _ ->
                    releaseElevenLabsMedia()
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        lastError = "Audio playback error during ElevenLabs output."
                    )
                    onDone?.invoke()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
        } catch (e: Exception) {
            releaseElevenLabsMedia()
            _state.value = _state.value.copy(
                isSpeaking = false,
                lastError = "Could not play synthesized audio: ${e.localizedMessage}"
            )
            onDone?.invoke()
        }
    }

    private fun releaseElevenLabsMedia() {
        abandonSpeechAudioFocus()
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        try {
            currentCacheFile?.delete()
        } catch (_: Exception) {
        }
        currentCacheFile = null
    }

    fun stopSpeaking() {
        activeElevenLabsJob?.cancel()
        activeElevenLabsJob = null
        releaseElevenLabsMedia()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        abandonSpeechAudioFocus()
        _state.value = _state.value.copy(isSpeaking = false)
    }

    /**
     * Talk-over / natural interruption: immediately halts TTS/ElevenLabs speech playback,
     * releases speech focus, and starts active microphone recognition for the new utterance.
     */
    fun interruptAndStartListening(
        locale: Locale,
        preferOffline: Boolean = false,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        stopSpeaking()
        startListening(
            locale = locale,
            preferOffline = preferOffline,
            onPartial = onPartial,
            onFinal = onFinal,
            onError = onError
        )
    }

    fun startListening(
        locale: Locale,
        preferOffline: Boolean = false,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            val msg = "Microphone permission is required for voice input."
            _state.value = _state.value.copy(isListening = false, lastError = msg)
            onError(msg)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            val msg = "Speech recognition service is unavailable on this device."
            _state.value = _state.value.copy(isListening = false, lastError = msg)
            onError(msg)
            return
        }

        stopSpeaking()
        stopListening()
        onFinalTranscriptCallback = onFinal

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = _state.value.copy(
                        isListening = true,
                        partialTranscript = "",
                        lastError = null
                    )
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.value = _state.value.copy(rmsLevel = normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
                }

                override fun onError(error: Int) {
                    val readable = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                        SpeechRecognizer.ERROR_CLIENT -> "Speech client cancelled."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission revoked or denied."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network unavailable for speech recognition."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Please try speaking again."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        else -> "Speech recognition error ($error)."
                    }
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsLevel = 0f,
                        lastError = readable
                    )
                    if (error != SpeechRecognizer.ERROR_CLIENT) {
                        onError(readable)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsLevel = 0f,
                        partialTranscript = best
                    )
                    if (best.isNotBlank()) {
                        onFinalTranscriptCallback?.invoke(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _state.value = _state.value.copy(partialTranscript = partial)
                        onPartial(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Failed to start microphone listening."
            _state.value = _state.value.copy(isListening = false, lastError = msg)
            onError(msg)
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
    }

    fun startOwnerVoiceEnrollment(
        scope: CoroutineScope,
        targetSeconds: Int = 30,
        onCompleted: (Int) -> Unit,
        onError: (String) -> Unit
    ) {
        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            onError("Microphone permission is required for voice enrollment.")
            return
        }
        enrollmentJob?.cancel()
        enrollmentJob = scope.launch(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            try {
                val sampleRate = 16000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    launch(Dispatchers.Main) {
                        onError("AudioRecord initialization failed on this device.")
                    }
                    return@launch
                }
                recorder.startRecording()
                _state.value = _state.value.copy(isEnrollingOwnerVoice = true, enrollmentSecondsElapsed = 0)
                val buffer = ShortArray(minBuf / 2)
                val startMs = System.currentTimeMillis()
                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) sum += buffer[i] * buffer[i]
                        val rms = (sqrt(sum / read) / 4000.0).toFloat().coerceIn(0f, 1f)
                        val elapsed = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
                        _state.value = _state.value.copy(
                            rmsLevel = rms,
                            enrollmentSecondsElapsed = elapsed
                        )
                        if (elapsed >= targetSeconds) {
                            launch(Dispatchers.Main) {
                                _state.value = _state.value.copy(
                                    isEnrollingOwnerVoice = false,
                                    rmsLevel = 0f
                                )
                                onCompleted(elapsed)
                            }
                            break
                        }
                    }
                    delay(120)
                }
            } catch (e: SecurityException) {
                launch(Dispatchers.Main) {
                    _state.value = _state.value.copy(isEnrollingOwnerVoice = false, rmsLevel = 0f)
                    onError("Microphone access denied: ${e.localizedMessage}")
                }
            } catch (e: Exception) {
                launch(Dispatchers.Main) {
                    _state.value = _state.value.copy(isEnrollingOwnerVoice = false, rmsLevel = 0f)
                    onError(e.localizedMessage ?: "Voice enrollment error.")
                }
            } finally {
                try {
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopOwnerVoiceEnrollment() {
        enrollmentJob?.cancel()
        enrollmentJob = null
        _state.value = _state.value.copy(
            isEnrollingOwnerVoice = false,
            rmsLevel = 0f,
            enrollmentSecondsElapsed = 0
        )
    }

    private fun requestSpeechAudioFocus() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener { focusChange ->
                        if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
                            focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                        ) {
                            stopSpeaking()
                        }
                    }
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun abandonSpeechAudioFocus() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        } catch (_: Exception) {
        }
    }

    private fun cleanSpeechText(raw: String): String = raw
        .replace(Regex("[*_`#]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(3500)

    fun shutdown() {
        stopListening()
        stopSpeaking()
        stopOwnerVoiceEnrollment()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
