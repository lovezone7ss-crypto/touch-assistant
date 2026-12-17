package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.core.content.ContextCompat
import com.example.i18n.AppLanguage
import com.example.i18n.ConversationLanguageMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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

data class VoiceEngineState(
    val ttsReady: Boolean = false,
    val ttsEngineLabel: String = "Initializing...",
    val speechRecognitionAvailable: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val rmsLevel: Float = 0f,
    val partialTranscript: String = "",
    val lastError: String? = null,
    val profiles: List<VoiceStudioProfile> = defaultVoiceProfiles(),
    val isEnrollingOwnerVoice: Boolean = false,
    val enrollmentSecondsElapsed: Int = 0
)

fun defaultVoiceProfiles(): List<VoiceStudioProfile> = listOf(
    VoiceStudioProfile("aria_f1", "Aria", VoiceGender.FEMININE, "Warm & Balanced", 1.06f, 1.0f, listOf("female", "f00", "sfg", "tpf", "aria", "en-us-x-sfg")),
    VoiceStudioProfile("nadia_f2", "Nadia", VoiceGender.FEMININE, "Clear & Studio", 1.12f, 0.96f, listOf("female", "iol", "tpd", "bn", "hi", "ar", "nadia")),
    VoiceStudioProfile("zara_f3", "Zara", VoiceGender.FEMININE, "Crisp & Expressive", 1.18f, 1.05f, listOf("female", "iob", "es", "zara", "neural")),
    VoiceStudioProfile("liam_m1", "Liam", VoiceGender.MASCULINE, "Calm & Natural", 0.88f, 1.0f, listOf("male", "iom", "tpc", "gba", "liam")),
    VoiceStudioProfile("arjun_m2", "Arjun", VoiceGender.MASCULINE, "Deep & Authoritative", 0.80f, 0.94f, listOf("male", "ind", "iom", "arjun", "iol")),
    VoiceStudioProfile("tariq_m3", "Tariq", VoiceGender.MASCULINE, "Energetic & Clear", 0.94f, 1.05f, listOf("male", "ar", "tpe", "tariq", "gbb"))
)

class VoiceEngine(private val context: Context) {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(
        VoiceEngineState(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var enrollmentJob: Job? = null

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
                            _state.value = _state.value.copy(isSpeaking = true, lastError = null)
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = false)
                            onSpeechFinishedCallback?.invoke()
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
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

        val updated = defaultVoiceProfiles().mapIndexed { idx, profile ->
            val matched = candidatePool.firstOrNull { voice ->
                val vName = voice.name.lowercase()
                profile.preferredKeywords.any { kw -> vName.contains(kw) }
            } ?: candidatePool.getOrNull(idx % maxOf(1, candidatePool.size))
            profile.copy(
                systemVoiceName = matched?.name,
                availableOnDevice = matched != null && langVoices.isNotEmpty()
            )
        }
        _state.value = _state.value.copy(profiles = updated)
    }

    fun speak(
        text: String,
        profileId: String,
        speed: Float,
        pitch: Float,
        locale: Locale,
        onDone: (() -> Unit)? = null
    ) {
        val engine = tts ?: run {
            onDone?.invoke()
            return
        }
        if (!_state.value.ttsReady || text.isBlank()) {
            onDone?.invoke()
            return
        }
        onSpeechFinishedCallback = onDone

        val profile = _state.value.profiles.firstOrNull { it.id == profileId }
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }

        if (profile?.systemVoiceName != null) {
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

        val cleanText = text
            .replace(Regex("[*_`#]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(3500)

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, UUID.randomUUID().toString())
        }
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun startListening(
        locale: Locale,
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
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission denied."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network error during speech recognition."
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
