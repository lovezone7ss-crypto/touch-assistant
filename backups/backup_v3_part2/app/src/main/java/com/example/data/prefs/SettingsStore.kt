package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.i18n.ConversationLanguageMode
import com.example.security.KeystoreCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.UUID

private val Context.touchAiDataStore: DataStore<Preferences> by preferencesDataStore(name = "touch_ai_settings")

enum class VoiceEngineType(val label: String) {
    DEVICE_TTS("Android Device Speech Engine"),
    ELEVENLABS("ElevenLabs Cloud Voices")
}

enum class PersonalityMode(val label: String, val systemHint: String) {
    FRIENDLY("Friendly", "Warm, encouraging, helpful, and approachable."),
    PROFESSIONAL("Professional", "Clear, structured, concise, and business-appropriate."),
    CASUAL("Casual", "Relaxed, conversational, and natural."),
    FUNNY("Funny", "Lighthearted and witty while still staying accurate and helpful."),
    CARING("Caring", "Empathetic, patient, and thoughtful."),
    FORMAL("Formal", "Polite, respectful, and eloquent."),
    CUSTOM("Custom", "Follow the user's custom instructions closely.")
}

enum class RegionalSpeechStyle(val label: String, val promptHint: String) {
    STANDARD("Standard", "Use standard, natural phrasing for the active language."),
    STANDARD_BENGALI("Standard Bengali", "Use natural standard Shuddho/Choltirito Bengali."),
    CUMILLA_BENGALI("Cumilla Bengali", "When speaking Bengali, use authentic, respectful Cumilla (কুমিল্লা) regional phrasing and warmth naturally."),
    BARISHAL_BENGALI("Barishal Bengali", "When speaking Bengali, use authentic, friendly Barishal (বরিশাল) regional dialect flavor naturally."),
    CHATTOGRAM_BENGALI("Chattogram Bengali", "When speaking Bengali, incorporate recognizable Chattogram (চট্টগ্রাম) regional warmth and expressions while keeping meaning clear."),
    CUSTOM("Custom Regional Style", "Follow the user's custom regional preference.")
}

enum class ProviderSelectionMode(val label: String) {
    SMART_AUTO("Smart Auto (Cloud + Fallback)"),
    GEMINI_PRIMARY("Firebase Gemini Primary"),
    CUSTOM_BYOK_FIRST("Custom API Provider First"),
    OFFLINE_LOCAL_ONLY("Offline Local Engine Only")
}

data class AssistantSettings(
    val touchAiId: String = "",
    val preferredName: String = "Friend",
    val assistantNickname: String = "Touch AI",
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val conversationLanguage: ConversationLanguageMode = ConversationLanguageMode.AUTO,
    val voiceEngineType: VoiceEngineType = VoiceEngineType.DEVICE_TTS,
    val selectedVoiceProfileId: String = "aria_f1",
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val allowVoiceLanguageFallback: Boolean = false,
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceIds: Map<String, String> = emptyMap(),
    val personalityMode: PersonalityMode = PersonalityMode.FRIENDLY,
    val regionalStyle: RegionalSpeechStyle = RegionalSpeechStyle.STANDARD,
    val customInstructions: String = "",
    val roleplayTransparencyMode: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val wakeWordPhrase: String = "Hey Touch",
    val backgroundAssistantEnabled: Boolean = false,
    val screenOffListeningEnabled: Boolean = false,
    val lockScreenAssistanceEnabled: Boolean = true,
    val resumeAfterBootEnabled: Boolean = false,
    val idleTimeoutSeconds: Int = 20,
    val ownerVoiceEnrolled: Boolean = false,
    val ownerVoiceDurationSec: Int = 0,
    val ownerVoiceEnrolledAt: Long = 0L,
    val providerMode: ProviderSelectionMode = ProviderSelectionMode.SMART_AUTO,
    val customProviderName: String = "OpenAI-Compatible Endpoint",
    val customProviderBaseUrl: String = "",
    val customProviderModel: String = "gpt-4o-mini",
    val customProviderApiKey: String = "",
    val privacyFilterEnabled: Boolean = true,
    val cloudSyncEnabled: Boolean = true,
    val biometricSensitiveGate: Boolean = false,
    val automationScreenContextConsent: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val compactDashboard: Boolean = false,
    val customShortcutType: String = "DIALER"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val TOUCH_AI_ID = stringPreferencesKey("touch_ai_id")
        val PREFERRED_NAME = stringPreferencesKey("preferred_name")
        val ASSISTANT_NICKNAME = stringPreferencesKey("assistant_nickname")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val CONVERSATION_LANGUAGE = stringPreferencesKey("conversation_language")
        val VOICE_ENGINE_TYPE = stringPreferencesKey("voice_engine_type")
        val VOICE_PROFILE_ID = stringPreferencesKey("voice_profile_id")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val ALLOW_VOICE_LANG_FALLBACK = booleanPreferencesKey("allow_voice_lang_fallback")
        val ELEVENLABS_API_KEY_ENC = stringPreferencesKey("elevenlabs_api_key_enc")
        val ELEVENLABS_VOICE_IDS_JSON = stringPreferencesKey("elevenlabs_voice_ids_json")
        val PERSONALITY_MODE = stringPreferencesKey("personality_mode")
        val REGIONAL_STYLE = stringPreferencesKey("regional_style")
        val CUSTOM_INSTRUCTIONS = stringPreferencesKey("custom_instructions")
        val ROLEPLAY_MODE = booleanPreferencesKey("roleplay_mode")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_PHRASE = stringPreferencesKey("wake_word_phrase")
        val BG_ASSISTANT_ENABLED = booleanPreferencesKey("bg_assistant_enabled")
        val SCREEN_OFF_LISTENING = booleanPreferencesKey("screen_off_listening")
        val LOCK_SCREEN_ASSIST = booleanPreferencesKey("lock_screen_assist")
        val RESUME_AFTER_BOOT = booleanPreferencesKey("resume_after_boot")
        val IDLE_TIMEOUT_SECONDS = intPreferencesKey("idle_timeout_seconds")
        val OWNER_VOICE_ENROLLED = booleanPreferencesKey("owner_voice_enrolled")
        val OWNER_VOICE_DURATION = intPreferencesKey("owner_voice_duration")
        val OWNER_VOICE_AT = longPreferencesKey("owner_voice_at")
        val PROVIDER_MODE = stringPreferencesKey("provider_mode")
        val CUSTOM_PROVIDER_NAME = stringPreferencesKey("custom_provider_name")
        val CUSTOM_PROVIDER_URL = stringPreferencesKey("custom_provider_url")
        val CUSTOM_PROVIDER_MODEL = stringPreferencesKey("custom_provider_model")
        val CUSTOM_PROVIDER_KEY_ENC = stringPreferencesKey("custom_provider_key_enc")
        val PRIVACY_FILTER = booleanPreferencesKey("privacy_filter")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val BIOMETRIC_GATE = booleanPreferencesKey("biometric_gate")
        val AUTOMATION_CONTEXT_CONSENT = booleanPreferencesKey("automation_context_consent")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val COMPACT_DASHBOARD = booleanPreferencesKey("compact_dashboard")
        val CUSTOM_SHORTCUT_TYPE = stringPreferencesKey("custom_shortcut_type")
    }

    val settingsFlow: Flow<AssistantSettings> = context.touchAiDataStore.data.map { prefs ->
        val existingId = prefs[Keys.TOUCH_AI_ID]
        val resolvedId = if (!existingId.isNullOrBlank()) existingId else generateLocalTouchAiId()
        AssistantSettings(
            touchAiId = resolvedId,
            preferredName = prefs[Keys.PREFERRED_NAME] ?: "Friend",
            assistantNickname = prefs[Keys.ASSISTANT_NICKNAME] ?: "Touch AI",
            appLanguage = AppLanguage.fromCode(prefs[Keys.APP_LANGUAGE]),
            conversationLanguage = ConversationLanguageMode.fromCode(prefs[Keys.CONVERSATION_LANGUAGE]),
            voiceEngineType = enumValues<VoiceEngineType>().firstOrNull { it.name == prefs[Keys.VOICE_ENGINE_TYPE] }
                ?: VoiceEngineType.DEVICE_TTS,
            selectedVoiceProfileId = prefs[Keys.VOICE_PROFILE_ID] ?: "aria_f1",
            voiceSpeed = (prefs[Keys.VOICE_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.5f, 2.0f),
            allowVoiceLanguageFallback = prefs[Keys.ALLOW_VOICE_LANG_FALLBACK] ?: false,
            elevenLabsApiKey = KeystoreCrypto.decrypt(prefs[Keys.ELEVENLABS_API_KEY_ENC].orEmpty()),
            elevenLabsVoiceIds = decodeStringMap(prefs[Keys.ELEVENLABS_VOICE_IDS_JSON]),
            personalityMode = enumValues<PersonalityMode>().firstOrNull { it.name == prefs[Keys.PERSONALITY_MODE] }
                ?: PersonalityMode.FRIENDLY,
            regionalStyle = enumValues<RegionalSpeechStyle>().firstOrNull { it.name == prefs[Keys.REGIONAL_STYLE] }
                ?: RegionalSpeechStyle.STANDARD,
            customInstructions = prefs[Keys.CUSTOM_INSTRUCTIONS] ?: "",
            roleplayTransparencyMode = prefs[Keys.ROLEPLAY_MODE] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakeWordPhrase = prefs[Keys.WAKE_WORD_PHRASE] ?: "Hey Touch",
            backgroundAssistantEnabled = prefs[Keys.BG_ASSISTANT_ENABLED] ?: false,
            screenOffListeningEnabled = prefs[Keys.SCREEN_OFF_LISTENING] ?: false,
            lockScreenAssistanceEnabled = prefs[Keys.LOCK_SCREEN_ASSIST] ?: true,
            resumeAfterBootEnabled = prefs[Keys.RESUME_AFTER_BOOT] ?: false,
            idleTimeoutSeconds = (prefs[Keys.IDLE_TIMEOUT_SECONDS] ?: 20).let {
                if (it in listOf(10, 20, 30)) it else 20
            },
            ownerVoiceEnrolled = prefs[Keys.OWNER_VOICE_ENROLLED] ?: false,
            ownerVoiceDurationSec = prefs[Keys.OWNER_VOICE_DURATION] ?: 0,
            ownerVoiceEnrolledAt = prefs[Keys.OWNER_VOICE_AT] ?: 0L,
            providerMode = enumValues<ProviderSelectionMode>().firstOrNull { it.name == prefs[Keys.PROVIDER_MODE] }
                ?: ProviderSelectionMode.SMART_AUTO,
            customProviderName = prefs[Keys.CUSTOM_PROVIDER_NAME] ?: "OpenAI-Compatible Endpoint",
            customProviderBaseUrl = prefs[Keys.CUSTOM_PROVIDER_URL] ?: "",
            customProviderModel = prefs[Keys.CUSTOM_PROVIDER_MODEL] ?: "gpt-4o-mini",
            customProviderApiKey = KeystoreCrypto.decrypt(prefs[Keys.CUSTOM_PROVIDER_KEY_ENC].orEmpty()),
            privacyFilterEnabled = prefs[Keys.PRIVACY_FILTER] ?: true,
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: true,
            biometricSensitiveGate = prefs[Keys.BIOMETRIC_GATE] ?: false,
            automationScreenContextConsent = prefs[Keys.AUTOMATION_CONTEXT_CONSENT] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            compactDashboard = prefs[Keys.COMPACT_DASHBOARD] ?: false,
            customShortcutType = prefs[Keys.CUSTOM_SHORTCUT_TYPE] ?: "DIALER"
        )
    }

    suspend fun ensureTouchAiId(): String {
        var id = ""
        context.touchAiDataStore.edit { prefs ->
            val current = prefs[Keys.TOUCH_AI_ID]
            if (current.isNullOrBlank()) {
                id = generateLocalTouchAiId()
                prefs[Keys.TOUCH_AI_ID] = id
            } else {
                id = current
            }
        }
        return id
    }

    suspend fun updatePreferredName(name: String) {
        context.touchAiDataStore.edit { it[Keys.PREFERRED_NAME] = name.trim().ifBlank { "Friend" } }
    }

    suspend fun updateAssistantNickname(nickname: String) {
        context.touchAiDataStore.edit { it[Keys.ASSISTANT_NICKNAME] = nickname.trim().ifBlank { "Touch AI" } }
    }

    suspend fun updateAppLanguage(language: AppLanguage) {
        context.touchAiDataStore.edit { it[Keys.APP_LANGUAGE] = language.code }
    }

    suspend fun updateConversationLanguage(mode: ConversationLanguageMode) {
        context.touchAiDataStore.edit { it[Keys.CONVERSATION_LANGUAGE] = mode.code }
    }

    suspend fun updateVoiceSettings(profileId: String, speed: Float, pitch: Float) {
        context.touchAiDataStore.edit {
            it[Keys.VOICE_PROFILE_ID] = profileId
            it[Keys.VOICE_SPEED] = speed.coerceIn(0.5f, 2.0f)
            it[Keys.VOICE_PITCH] = pitch.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun updatePersonalization(
        mode: PersonalityMode,
        regionalStyle: RegionalSpeechStyle,
        customInstructions: String,
        roleplay: Boolean
    ) {
        context.touchAiDataStore.edit {
            it[Keys.PERSONALITY_MODE] = mode.name
            it[Keys.REGIONAL_STYLE] = regionalStyle.name
            it[Keys.CUSTOM_INSTRUCTIONS] = customInstructions.take(2000)
            it[Keys.ROLEPLAY_MODE] = roleplay
        }
    }

    suspend fun updateWakeAndTimeout(enabled: Boolean, phrase: String, timeoutSec: Int) {
        context.touchAiDataStore.edit {
            it[Keys.WAKE_WORD_ENABLED] = enabled
            it[Keys.WAKE_WORD_PHRASE] = phrase.trim().ifBlank { "Hey Touch" }
            it[Keys.IDLE_TIMEOUT_SECONDS] = if (timeoutSec in listOf(10, 20, 30)) timeoutSec else 20
        }
    }

    suspend fun saveOwnerVoiceEnrollment(durationSec: Int) {
        context.touchAiDataStore.edit {
            it[Keys.OWNER_VOICE_ENROLLED] = true
            it[Keys.OWNER_VOICE_DURATION] = durationSec
            it[Keys.OWNER_VOICE_AT] = System.currentTimeMillis()
        }
    }

    suspend fun clearOwnerVoiceEnrollment() {
        context.touchAiDataStore.edit {
            it[Keys.OWNER_VOICE_ENROLLED] = false
            it[Keys.OWNER_VOICE_DURATION] = 0
            it[Keys.OWNER_VOICE_AT] = 0L
        }
    }

    suspend fun updateProviderConfig(
        mode: ProviderSelectionMode,
        name: String,
        baseUrl: String,
        model: String,
        apiKey: String
    ) {
        context.touchAiDataStore.edit {
            it[Keys.PROVIDER_MODE] = mode.name
            it[Keys.CUSTOM_PROVIDER_NAME] = name.trim().ifBlank { "OpenAI-Compatible Endpoint" }
            it[Keys.CUSTOM_PROVIDER_URL] = baseUrl.trim()
            it[Keys.CUSTOM_PROVIDER_MODEL] = model.trim().ifBlank { "gpt-4o-mini" }
            it[Keys.CUSTOM_PROVIDER_KEY_ENC] = if (apiKey.isBlank()) "" else KeystoreCrypto.encrypt(apiKey.trim())
        }
    }

    suspend fun updatePrivacyAndSecurity(
        privacyFilter: Boolean,
        cloudSync: Boolean,
        biometricGate: Boolean,
        automationConsent: Boolean
    ) {
        context.touchAiDataStore.edit {
            it[Keys.PRIVACY_FILTER] = privacyFilter
            it[Keys.CLOUD_SYNC_ENABLED] = cloudSync
            it[Keys.BIOMETRIC_GATE] = biometricGate
            it[Keys.AUTOMATION_CONTEXT_CONSENT] = automationConsent
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.touchAiDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateNotificationSettings(enabled: Boolean) {
        context.touchAiDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun updateAppearanceSettings(reduceMotion: Boolean, compactDashboard: Boolean) {
        context.touchAiDataStore.edit {
            it[Keys.REDUCE_MOTION] = reduceMotion
            it[Keys.COMPACT_DASHBOARD] = compactDashboard
        }
    }

    suspend fun updateCustomShortcut(shortcutType: String) {
        context.touchAiDataStore.edit { it[Keys.CUSTOM_SHORTCUT_TYPE] = shortcutType }
    }

    suspend fun updateVoiceEngineType(type: VoiceEngineType) {
        context.touchAiDataStore.edit { it[Keys.VOICE_ENGINE_TYPE] = type.name }
    }

    suspend fun updateAllowVoiceLanguageFallback(allow: Boolean) {
        context.touchAiDataStore.edit { it[Keys.ALLOW_VOICE_LANG_FALLBACK] = allow }
    }

    suspend fun updateElevenLabsCredentials(apiKey: String, voiceIdMap: Map<String, String>) {
        context.touchAiDataStore.edit {
            val trimmed = apiKey.trim()
            it[Keys.ELEVENLABS_API_KEY_ENC] = if (trimmed.isBlank()) "" else KeystoreCrypto.encrypt(trimmed)
            it[Keys.ELEVENLABS_VOICE_IDS_JSON] = encodeStringMap(voiceIdMap)
        }
    }

    suspend fun updateReferenceVoiceId(profileId: String, elevenLabsVoiceId: String) {
        context.touchAiDataStore.edit { prefs ->
            val current = decodeStringMap(prefs[Keys.ELEVENLABS_VOICE_IDS_JSON]).toMutableMap()
            val clean = elevenLabsVoiceId.trim()
            if (clean.isBlank()) current.remove(profileId) else current[profileId] = clean
            prefs[Keys.ELEVENLABS_VOICE_IDS_JSON] = encodeStringMap(current)
        }
    }

    suspend fun updateBackgroundAssistantSettings(
        backgroundEnabled: Boolean,
        wakeEnabled: Boolean,
        wakePhrase: String,
        screenOffListening: Boolean,
        lockScreenAssistance: Boolean,
        resumeAfterBoot: Boolean,
        idleTimeoutSeconds: Int
    ) {
        context.touchAiDataStore.edit {
            it[Keys.BG_ASSISTANT_ENABLED] = backgroundEnabled
            it[Keys.WAKE_WORD_ENABLED] = wakeEnabled
            it[Keys.WAKE_WORD_PHRASE] = wakePhrase.trim().ifBlank { "Hey Touch" }
            it[Keys.SCREEN_OFF_LISTENING] = screenOffListening
            it[Keys.LOCK_SCREEN_ASSIST] = lockScreenAssistance
            it[Keys.RESUME_AFTER_BOOT] = resumeAfterBoot
            it[Keys.IDLE_TIMEOUT_SECONDS] = if (idleTimeoutSeconds in listOf(10, 20, 30)) idleTimeoutSeconds else 20
        }
    }

    suspend fun applyCloudProfile(
        touchAiId: String,
        displayName: String,
        appLang: String,
        convLang: String,
        voiceId: String,
        voiceSpeed: Float,
        voicePitch: Float,
        personality: String,
        regionalStyle: String,
        customInstructions: String,
        wakeWord: String,
        nickname: String,
        idleTimeout: Int,
        syncEnabled: Boolean
    ) {
        context.touchAiDataStore.edit {
            if (touchAiId.isNotBlank()) it[Keys.TOUCH_AI_ID] = touchAiId
            if (displayName.isNotBlank()) it[Keys.PREFERRED_NAME] = displayName
            it[Keys.APP_LANGUAGE] = AppLanguage.fromCode(appLang).code
            it[Keys.CONVERSATION_LANGUAGE] = ConversationLanguageMode.fromCode(convLang).code
            if (voiceId.isNotBlank()) it[Keys.VOICE_PROFILE_ID] = voiceId
            it[Keys.VOICE_SPEED] = voiceSpeed.coerceIn(0.5f, 2.0f)
            it[Keys.VOICE_PITCH] = voicePitch.coerceIn(0.5f, 2.0f)
            it[Keys.PERSONALITY_MODE] = personality
            it[Keys.REGIONAL_STYLE] = regionalStyle
            it[Keys.CUSTOM_INSTRUCTIONS] = customInstructions
            if (wakeWord.isNotBlank()) it[Keys.WAKE_WORD_PHRASE] = wakeWord
            if (nickname.isNotBlank()) it[Keys.ASSISTANT_NICKNAME] = nickname
            it[Keys.IDLE_TIMEOUT_SECONDS] = if (idleTimeout in listOf(10, 20, 30)) idleTimeout else 20
            it[Keys.CLOUD_SYNC_ENABLED] = syncEnabled
        }
    }

    private fun decodeStringMap(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(rawJson)
            buildMap {
                obj.keys().forEach { key ->
                    val v = obj.optString(key, "").trim()
                    if (v.isNotBlank()) put(key, v)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                obj.put(k.trim(), v.trim())
            }
        }
        return obj.toString()
    }

    private fun generateLocalTouchAiId(): String {
        val raw = UUID.randomUUID().toString().replace("-", "").uppercase()
        return "TAI-${raw.take(4)}-${raw.substring(4, 8)}"
    }
}
