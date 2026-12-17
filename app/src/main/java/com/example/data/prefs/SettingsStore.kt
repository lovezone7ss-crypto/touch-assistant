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
import com.example.ai.AiProviderKind
import com.example.ai.AiProviderProfile
import com.example.ai.ProviderValidationState
import com.example.ai.defaultAiProviders
import com.example.i18n.AppLanguage
import com.example.i18n.ConversationLanguageMode
import com.example.security.KeystoreCrypto
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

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
    val aiProviders: List<AiProviderProfile> = defaultAiProviders(),
    val allowCrossProviderFallback: Boolean = true,
    val costAwareRoutingEnabled: Boolean = false,
    val localModelEnabled: Boolean = false,
    val saveConversationArchive: Boolean = true,
    val privacyFilterEnabled: Boolean = true,
    val cloudSyncEnabled: Boolean = true,
    val biometricSensitiveGate: Boolean = false,
    val automationScreenContextConsent: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val compactDashboard: Boolean = false,
    val customShortcutType: String = "DIALER",
    val floatingAssistantEnabled: Boolean = false,
    val notificationBriefingEnabled: Boolean = false,
    val notificationBriefingPaused: Boolean = false,
    val excludedNotificationPackages: Set<String> = emptySet(),
    val anonymousUsageStatsEnabled: Boolean = false
)

class SettingsStore(private val context: Context) {

    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )
    private val listAdapter = moshi.adapter<List<Map<String, Any?>>>(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        )
    )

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
        val AI_PROVIDERS_JSON = stringPreferencesKey("ai_providers_json")
        val ALLOW_CROSS_PROVIDER_FALLBACK = booleanPreferencesKey("allow_cross_provider_fallback")
        val COST_AWARE_ROUTING = booleanPreferencesKey("cost_aware_routing")
        val LOCAL_MODEL_ENABLED = booleanPreferencesKey("local_model_enabled")
        val SAVE_CONVERSATION_ARCHIVE = booleanPreferencesKey("save_conversation_archive")
        val PRIVACY_FILTER = booleanPreferencesKey("privacy_filter")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val BIOMETRIC_GATE = booleanPreferencesKey("biometric_gate")
        val AUTOMATION_CONTEXT_CONSENT = booleanPreferencesKey("automation_context_consent")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val COMPACT_DASHBOARD = booleanPreferencesKey("compact_dashboard")
        val CUSTOM_SHORTCUT_TYPE = stringPreferencesKey("custom_shortcut_type")
        val FLOATING_ASSISTANT_ENABLED = booleanPreferencesKey("floating_assistant_enabled")
        val NOTIF_BRIEFING_ENABLED = booleanPreferencesKey("notif_briefing_enabled")
        val NOTIF_BRIEFING_PAUSED = booleanPreferencesKey("notif_briefing_paused")
        val EXCLUDED_NOTIF_PACKAGES = stringPreferencesKey("excluded_notif_packages")
        val ANONYMOUS_USAGE_STATS = booleanPreferencesKey("anonymous_usage_stats")
    }

    val settingsFlow: Flow<AssistantSettings> = context.touchAiDataStore.data.map { prefs ->
        val existingId = prefs[Keys.TOUCH_AI_ID]
        val resolvedId = if (!existingId.isNullOrBlank()) existingId else generateLocalTouchAiId()
        val legacyName = prefs[Keys.CUSTOM_PROVIDER_NAME] ?: "OpenAI-Compatible Endpoint"
        val legacyUrl = prefs[Keys.CUSTOM_PROVIDER_URL] ?: ""
        val legacyModel = prefs[Keys.CUSTOM_PROVIDER_MODEL] ?: "gpt-4o-mini"
        val legacyKey = KeystoreCrypto.decrypt(prefs[Keys.CUSTOM_PROVIDER_KEY_ENC].orEmpty())
        val decodedProviders = decodeProviders(
            rawJson = prefs[Keys.AI_PROVIDERS_JSON],
            legacyName = legacyName,
            legacyUrl = legacyUrl,
            legacyModel = legacyModel,
            legacyKey = legacyKey
        )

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
            customProviderName = legacyName,
            customProviderBaseUrl = legacyUrl,
            customProviderModel = legacyModel,
            customProviderApiKey = legacyKey,
            aiProviders = decodedProviders,
            allowCrossProviderFallback = prefs[Keys.ALLOW_CROSS_PROVIDER_FALLBACK] ?: true,
            costAwareRoutingEnabled = prefs[Keys.COST_AWARE_ROUTING] ?: false,
            localModelEnabled = prefs[Keys.LOCAL_MODEL_ENABLED] ?: false,
            saveConversationArchive = prefs[Keys.SAVE_CONVERSATION_ARCHIVE] ?: true,
            privacyFilterEnabled = prefs[Keys.PRIVACY_FILTER] ?: true,
            cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: true,
            biometricSensitiveGate = prefs[Keys.BIOMETRIC_GATE] ?: false,
            automationScreenContextConsent = prefs[Keys.AUTOMATION_CONTEXT_CONSENT] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            compactDashboard = prefs[Keys.COMPACT_DASHBOARD] ?: false,
            customShortcutType = prefs[Keys.CUSTOM_SHORTCUT_TYPE] ?: "DIALER",
            floatingAssistantEnabled = prefs[Keys.FLOATING_ASSISTANT_ENABLED] ?: false,
            notificationBriefingEnabled = prefs[Keys.NOTIF_BRIEFING_ENABLED] ?: false,
            notificationBriefingPaused = prefs[Keys.NOTIF_BRIEFING_PAUSED] ?: false,
            excludedNotificationPackages = prefs[Keys.EXCLUDED_NOTIF_PACKAGES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: emptySet(),
            anonymousUsageStatsEnabled = prefs[Keys.ANONYMOUS_USAGE_STATS] ?: false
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
        context.touchAiDataStore.edit { prefs ->
            prefs[Keys.PROVIDER_MODE] = mode.name
            val cleanName = name.trim().ifBlank { "OpenAI-Compatible Endpoint" }
            val cleanUrl = baseUrl.trim()
            val cleanModel = model.trim().ifBlank { "gpt-4o-mini" }
            val cleanKey = apiKey.trim()

            prefs[Keys.CUSTOM_PROVIDER_NAME] = cleanName
            prefs[Keys.CUSTOM_PROVIDER_URL] = cleanUrl
            prefs[Keys.CUSTOM_PROVIDER_MODEL] = cleanModel
            prefs[Keys.CUSTOM_PROVIDER_KEY_ENC] = if (cleanKey.isBlank()) "" else KeystoreCrypto.encrypt(cleanKey)

            val list = decodeProviders(
                prefs[Keys.AI_PROVIDERS_JSON],
                cleanName,
                cleanUrl,
                cleanModel,
                cleanKey
            ).toMutableList()
            if (cleanUrl.isNotBlank() || cleanKey.isNotBlank()) {
                val existingIdx = list.indexOfFirst { it.id == "custom_legacy" }
                val updated = AiProviderProfile(
                    id = "custom_legacy",
                    displayName = cleanName,
                    kind = AiProviderKind.OPENAI_COMPATIBLE,
                    baseUrl = cleanUrl.ifBlank { "https://api.openai.com/v1" },
                    modelId = cleanModel,
                    apiKey = cleanKey,
                    enabled = cleanKey.isNotBlank(),
                    isDefault = mode == ProviderSelectionMode.CUSTOM_BYOK_FIRST && cleanKey.isNotBlank(),
                    priorityOrder = if (mode == ProviderSelectionMode.CUSTOM_BYOK_FIRST) 0 else list.size,
                    isLowCostTier = true,
                    validationState = ProviderValidationState.NOT_VALIDATED,
                    lastValidationMessage = if (cleanKey.isNotBlank()) "Key saved (tap Validate to test)." else "No key configured.",
                    requiresApiKey = true
                )
                if (existingIdx >= 0) list[existingIdx] = updated else list.add(updated)
                if (updated.isDefault) {
                    for (i in list.indices) {
                        if (list[i].id != updated.id) list[i] = list[i].copy(isDefault = false)
                    }
                }
                prefs[Keys.AI_PROVIDERS_JSON] = encodeProviders(normalizePriorities(list))
            }
        }
    }

    suspend fun saveProvidersList(providers: List<AiProviderProfile>) {
        context.touchAiDataStore.edit { prefs ->
            val normalized = normalizePriorities(providers)
            prefs[Keys.AI_PROVIDERS_JSON] = encodeProviders(normalized)
        }
    }

    suspend fun updateProviderRoutingFlags(
        mode: ProviderSelectionMode,
        allowFallback: Boolean,
        costAware: Boolean,
        localModelEnabled: Boolean
    ) {
        context.touchAiDataStore.edit {
            it[Keys.PROVIDER_MODE] = mode.name
            it[Keys.ALLOW_CROSS_PROVIDER_FALLBACK] = allowFallback
            it[Keys.COST_AWARE_ROUTING] = costAware
            it[Keys.LOCAL_MODEL_ENABLED] = localModelEnabled
        }
    }

    suspend fun updateSaveConversationArchive(saveArchive: Boolean) {
        context.touchAiDataStore.edit { it[Keys.SAVE_CONVERSATION_ARCHIVE] = saveArchive }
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

    suspend fun updateFloatingAssistantEnabled(enabled: Boolean) {
        context.touchAiDataStore.edit { it[Keys.FLOATING_ASSISTANT_ENABLED] = enabled }
    }

    suspend fun updateNotificationBriefingSettings(
        enabled: Boolean,
        paused: Boolean,
        excludedPackages: Set<String>
    ) {
        context.touchAiDataStore.edit {
            it[Keys.NOTIF_BRIEFING_ENABLED] = enabled
            it[Keys.NOTIF_BRIEFING_PAUSED] = paused
            it[Keys.EXCLUDED_NOTIF_PACKAGES] = excludedPackages
                .map { pkg -> pkg.trim() }
                .filter { pkg -> pkg.isNotBlank() }
                .joinToString(",")
        }
    }

    suspend fun updateAnonymousUsageStats(enabled: Boolean) {
        context.touchAiDataStore.edit { it[Keys.ANONYMOUS_USAGE_STATS] = enabled }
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

    private fun normalizePriorities(list: List<AiProviderProfile>): List<AiProviderProfile> {
        val sorted = list.sortedBy { it.priorityOrder }
        val hasDefault = sorted.any { it.isDefault && it.enabled }
        return sorted.mapIndexed { index, item ->
            item.copy(
                priorityOrder = index,
                isDefault = if (hasDefault) item.isDefault && item.enabled else (index == 0)
            )
        }
    }

    private fun encodeProviders(providers: List<AiProviderProfile>): String {
        val rawList = providers.map { p ->
            mapOf<String, Any?>(
                "id" to p.id,
                "displayName" to p.displayName,
                "kind" to p.kind.name,
                "baseUrl" to p.baseUrl,
                "modelId" to p.modelId,
                "apiKeyEnc" to if (p.apiKey.isBlank()) "" else KeystoreCrypto.encrypt(p.apiKey),
                "enabled" to p.enabled,
                "isDefault" to p.isDefault,
                "priorityOrder" to p.priorityOrder,
                "isLowCostTier" to p.isLowCostTier,
                "validationState" to p.validationState.name,
                "lastValidationMessage" to p.lastValidationMessage,
                "requiresApiKey" to p.requiresApiKey
            )
        }
        return listAdapter.toJson(rawList)
    }

    private fun decodeProviders(
        rawJson: String?,
        legacyName: String,
        legacyUrl: String,
        legacyModel: String,
        legacyKey: String
    ): List<AiProviderProfile> {
        if (rawJson.isNullOrBlank()) {
            val base = defaultAiProviders().toMutableList()
            if (legacyUrl.isNotBlank() || legacyKey.isNotBlank()) {
                base.add(
                    AiProviderProfile(
                        id = "custom_legacy",
                        displayName = legacyName,
                        kind = AiProviderKind.OPENAI_COMPATIBLE,
                        baseUrl = legacyUrl.ifBlank { "https://api.openai.com/v1" },
                        modelId = legacyModel,
                        apiKey = legacyKey,
                        enabled = legacyKey.isNotBlank(),
                        isDefault = false,
                        priorityOrder = base.size,
                        isLowCostTier = true,
                        validationState = ProviderValidationState.NOT_VALIDATED,
                        lastValidationMessage = "Imported custom provider (tap Validate to verify).",
                        requiresApiKey = true
                    )
                )
            }
            return normalizePriorities(base)
        }
        return try {
            val parsed = listAdapter.fromJson(rawJson).orEmpty()
            val mapped = parsed.mapNotNull { item ->
                val id = (item["id"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val kind = enumValues<AiProviderKind>().firstOrNull { it.name == item["kind"] }
                    ?: AiProviderKind.OPENAI_COMPATIBLE
                val validation = enumValues<ProviderValidationState>().firstOrNull { it.name == item["validationState"] }
                    ?: ProviderValidationState.NOT_VALIDATED
                AiProviderProfile(
                    id = id,
                    displayName = (item["displayName"] as? String)?.ifBlank { id } ?: id,
                    kind = kind,
                    baseUrl = (item["baseUrl"] as? String).orEmpty(),
                    modelId = (item["modelId"] as? String).orEmpty(),
                    apiKey = KeystoreCrypto.decrypt((item["apiKeyEnc"] as? String).orEmpty()),
                    enabled = (item["enabled"] as? Boolean) ?: false,
                    isDefault = (item["isDefault"] as? Boolean) ?: false,
                    priorityOrder = (item["priorityOrder"] as? Number)?.toInt() ?: 0,
                    isLowCostTier = (item["isLowCostTier"] as? Boolean) ?: false,
                    validationState = validation,
                    lastValidationMessage = (item["lastValidationMessage"] as? String).orEmpty(),
                    requiresApiKey = (item["requiresApiKey"] as? Boolean) ?: (kind != AiProviderKind.FIREBASE_GEMINI)
                )
            }
            if (mapped.isEmpty()) defaultAiProviders() else normalizePriorities(mapped)
        } catch (_: Exception) {
            defaultAiProviders()
        }
    }

    private fun decodeStringMap(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return try {
            val obj = mapAdapter.fromJson(rawJson).orEmpty()
            buildMap {
                obj.forEach { (key, value) ->
                    val str = (value as? String)?.trim().orEmpty()
                    if (key.isNotBlank() && str.isNotBlank()) put(key, str)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val clean = linkedMapOf<String, Any?>()
        map.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                clean[k.trim()] = v.trim()
            }
        }
        return mapAdapter.toJson(clean)
    }

    companion object {
        private val secureRandom = SecureRandom()
        private const val UID_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generateLocalTouchAiId(): String {
            fun block(len: Int): String = buildString {
                repeat(len) {
                    append(UID_ALPHABET[secureRandom.nextInt(UID_ALPHABET.length)])
                }
            }
            return "TAI-${block(4)}-${block(4)}-${block(4)}"
        }
    }
}

