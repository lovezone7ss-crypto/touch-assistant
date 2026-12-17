package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryEntity
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.ProviderSelectionMode
import com.example.i18n.ConversationLanguageMode
import com.example.search.SearchResultItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

private const val TAG = "AiOrchestrator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

private val SECRET_PATTERNS = listOf(
    Regex("""AIza[0-9A-Za-z\-_]{20,}"""),
    Regex("""sk-[a-zA-Z0-9\-_]{16,}"""),
    Regex("""xi-[a-zA-Z0-9\-_]{16,}"""),
    Regex("""Bearer\s+[A-Za-z0-9\-_.=]{16,}""", RegexOption.IGNORE_CASE),
    Regex("""\b(?:pin|password|passcode|otp|secret\s*key)\s*(?:is|:|=)\s*\S+""", RegexOption.IGNORE_CASE)
)

sealed interface AiStreamEvent {
    data class Partial(val accumulatedText: String, val providerLabel: String) : AiStreamEvent
    data class Completed(val fullText: String, val providerLabel: String) : AiStreamEvent
    data class Error(val message: String, val providerLabel: String) : AiStreamEvent
}

data class ProviderHealthStatus(
    val geminiConfigured: Boolean = true,
    val customProviderConfigured: Boolean = false,
    val lastActiveProvider: String = "Firebase Gemini (gemini-4-hydrogen)",
    val lastError: String? = null
)

class AiOrchestrator(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build(),
    private val firebaseExecutor: (suspend (
        systemInstruction: String,
        history: List<ChatMessageEntity>,
        prompt: String,
        attachedImage: Bitmap?,
        onPartial: suspend (String, String) -> Unit
    ) -> Pair<String, String>)? = null
) {
    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private val _providerHealth = MutableStateFlow<Map<String, ProviderHealthRecord>>(emptyMap())
    val providerHealth: StateFlow<Map<String, ProviderHealthRecord>> = _providerHealth.asStateFlow()

    private val primaryModel by lazy {
        createGeminiModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun createGeminiModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun recordHealth(
        providerId: String,
        displayName: String,
        healthy: Boolean,
        status: String,
        latencyMs: Long
    ) {
        val current = _providerHealth.value.toMutableMap()
        current[providerId] = ProviderHealthRecord(
            providerId = providerId,
            displayName = displayName,
            healthy = healthy,
            lastStatus = status,
            lastLatencyMs = latencyMs,
            updatedAtMs = System.currentTimeMillis()
        )
        _providerHealth.value = current
    }

    fun classifyRouteIntent(prompt: String): AiRouteIntent {
        val lower = prompt.lowercase().trim()
        if (evaluateOfflineMath(prompt) != null) return AiRouteIntent.CALCULATION
        if (extractRememberIntent(prompt) != null) return AiRouteIntent.BOOK_OR_MEMORY_SAVE
        val deviceKeywords = listOf(
            "flashlight", "torch", "battery", "what time", "current time", "date today",
            "volume up", "volume down", "mute", "open calculator", "open dialer", "open settings"
        )
        if (deviceKeywords.any { lower.contains(it) }) return AiRouteIntent.DEVICE_CONTROL
        if (shouldAutoSearchOnline(prompt)) return AiRouteIntent.ONLINE_SEARCH
        return AiRouteIntent.GENERAL_AI
    }

    fun shouldAutoSearchOnline(prompt: String): Boolean {
        val lower = prompt.lowercase()
        val liveMarkers = listOf(
            "weather", "forecast", "temperature", "latest news", "today's news",
            "current price", "stock price", "score today", "who is the current",
            "search online", "look up", "live update", "breaking news"
        )
        return liveMarkers.any { lower.contains(it) }
    }

    fun stripSensitiveSecrets(text: String): String {
        var sanitized = text
        SECRET_PATTERNS.forEach { regex ->
            sanitized = regex.replace(sanitized, "[REDACTED]")
        }
        return sanitized
    }

    fun resolveOrderedProviders(settings: AssistantSettings): List<AiProviderProfile> {
        if (settings.providerMode == ProviderSelectionMode.OFFLINE_LOCAL_ONLY) {
            return emptyList()
        }
        val baseList = settings.aiProviders.ifEmpty { defaultAiProviders() }
        val available = baseList.filter { it.isAvailableForRouting }

        val ordered = when (settings.providerMode) {
            ProviderSelectionMode.GEMINI_PRIMARY -> {
                val gemini = available.filter {
                    it.kind == AiProviderKind.FIREBASE_GEMINI || it.kind == AiProviderKind.GEMINI_API_BYOK
                }.sortedBy { it.priorityOrder }
                val others = available.filter {
                    it.kind != AiProviderKind.FIREBASE_GEMINI && it.kind != AiProviderKind.GEMINI_API_BYOK
                }.sortedBy { it.priorityOrder }
                gemini + others
            }
            ProviderSelectionMode.CUSTOM_BYOK_FIRST -> {
                val custom = available.filter { it.kind != AiProviderKind.FIREBASE_GEMINI }
                    .sortedWith(compareByDescending<AiProviderProfile> { it.isDefault }.thenBy { it.priorityOrder })
                val firebase = available.filter { it.kind == AiProviderKind.FIREBASE_GEMINI }
                custom + firebase
            }
            ProviderSelectionMode.SMART_AUTO -> {
                if (settings.costAwareRoutingEnabled) {
                    available.sortedWith(
                        compareByDescending<AiProviderProfile> { it.isLowCostTier }
                            .thenByDescending { it.isDefault }
                            .thenBy { it.priorityOrder }
                    )
                } else {
                    available.sortedWith(
                        compareByDescending<AiProviderProfile> { it.isDefault }
                            .thenBy { it.priorityOrder }
                    )
                }
            }
            ProviderSelectionMode.OFFLINE_LOCAL_ONLY -> emptyList()
        }

        // Deduplicate by endpoint + model + kind + key so identical requests are never sent twice
        val deduplicated = ordered.distinctBy { p ->
            "${p.kind.name}|${p.baseUrl.trim().trimEnd('/').lowercase()}|${p.modelId.trim()}|${p.apiKey.trim()}"
        }

        return if (settings.allowCrossProviderFallback) deduplicated else deduplicated.take(1)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is SocketTimeoutException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        val msg = e.message.orEmpty().lowercase()
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
    }

    fun buildSystemContext(
        settings: AssistantSettings,
        memories: List<MemoryEntity>,
        includeMemories: Boolean = true
    ): String {
        val convLangInstruction = when (settings.conversationLanguage) {
            ConversationLanguageMode.AUTO ->
                "Reply in the exact language the user uses (supporting English, Bengali, Hindi, Arabic, Spanish, or any language they write/speak in)."
            else ->
                "Always conduct the conversation and reply in ${settings.conversationLanguage.label}."
        }

        val roleplayClause = if (settings.roleplayTransparencyMode) {
            "You may adopt an expressive roleplay style as requested, while remaining transparent that you are Touch AI Assistant if asked about your nature."
        } else {
            "Always remain transparent that you are Touch AI Assistant."
        }

        val memoryLines = if (includeMemories && memories.isNotEmpty()) {
            val sorted = memories.sortedByDescending { it.pinned }.take(14)
            "\nUser-approved Memory Center facts:\n" +
                sorted.joinToString("\n") { "- [${it.category}] ${it.title}: ${it.content}" }
        } else ""

        val customBlock = if (settings.customInstructions.isNotBlank()) {
            "\nUser custom instructions: ${settings.customInstructions}"
        } else ""

        return buildString {
            appendLine("You are ${settings.assistantNickname} (Touch AI Assistant), a helpful, secure, intelligent Android personal assistant.")
            appendLine("Address the user as '${settings.preferredName}' naturally when appropriate.")
            appendLine("Personality: ${settings.personalityMode.label} — ${settings.personalityMode.systemHint}")
            appendLine("Speech & regional style: ${settings.regionalStyle.promptHint}")
            appendLine(convLangInstruction)
            appendLine(roleplayClause)
            appendLine("Safety rule: Never claim you deleted user photos, videos, documents, messages, or app data. Touch AI enforces non-destructive data protection.")
            if (customBlock.isNotBlank()) appendLine(customBlock)
            if (memoryLines.isNotBlank()) appendLine(memoryLines)
        }
    }

    fun streamChatReply(
        userPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        settings: AssistantSettings,
        memories: List<MemoryEntity>,
        isOnline: Boolean,
        attachedImage: Bitmap? = null,
        searchResults: List<SearchResultItem> = emptyList(),
        localModelAvailability: LocalModelAvailability? = null
    ): Flow<AiStreamEvent> = flow {
        // 1. Offline mode or Local-Only routing check
        if (!isOnline || settings.providerMode == ProviderSelectionMode.OFFLINE_LOCAL_ONLY) {
            val offlineReply = generateOfflineIntelligenceReply(
                prompt = userPrompt,
                memories = memories,
                isOnline = isOnline,
                localModelAvailability = localModelAvailability
            )
            emit(AiStreamEvent.Completed(offlineReply, "Local Offline Engine"))
            return@flow
        }

        // Fast local arithmetic path even when online if user asked a pure math calculation
        val mathReply = if (attachedImage == null) evaluateOfflineMath(userPrompt) else null
        if (mathReply != null) {
            emit(AiStreamEvent.Completed(mathReply, "Local Calculator Engine"))
            return@flow
        }

        val orderedProviders = resolveOrderedProviders(settings)
        if (orderedProviders.isEmpty()) {
            emit(
                AiStreamEvent.Error(
                    "No enabled AI provider is configured. Enable a provider or add a valid API key in AI Providers.",
                    "AI Brain"
                )
            )
            return@flow
        }

        val augmentedPromptRaw = buildString {
            if (searchResults.isNotEmpty()) {
                appendLine("Retrieved live web search results (separate clearly from AI reasoning and cite source URLs):")
                searchResults.forEachIndexed { idx, item ->
                    appendLine("${idx + 1}. [${item.source}] ${item.title}: ${item.snippet} (${item.url})")
                }
                appendLine()
            }
            append(userPrompt)
        }

        val failureNotes = mutableListOf<String>()
        val attemptedSignatures = mutableSetOf<String>()

        for (provider in orderedProviders) {
            val signature = "${provider.kind.name}|${provider.baseUrl}|${provider.modelId}|${provider.apiKey}"
            if (!attemptedSignatures.add(signature)) continue

            // Image vision currently routes only to multimodal-capable Gemini paths
            if (attachedImage != null &&
                provider.kind != AiProviderKind.FIREBASE_GEMINI &&
                provider.kind != AiProviderKind.GEMINI_API_BYOK
            ) {
                continue
            }

            val isExternal = provider.kind != AiProviderKind.FIREBASE_GEMINI
            val applyPrivacyFilter = isExternal && settings.privacyFilterEnabled

            val systemContext = buildSystemContext(
                settings = settings,
                memories = memories,
                includeMemories = !applyPrivacyFilter
            )
            val safePrompt = if (applyPrivacyFilter) stripSensitiveSecrets(augmentedPromptRaw) else augmentedPromptRaw
            val safeHistory = if (applyPrivacyFilter) {
                historyMessages.map { it.copy(content = stripSensitiveSecrets(it.content)) }
            } else {
                historyMessages
            }

            val startedMs = System.currentTimeMillis()
            try {
                when (provider.kind) {
                    AiProviderKind.FIREBASE_GEMINI -> {
                        val (text, label) = if (firebaseExecutor != null) {
                            firebaseExecutor.invoke(systemContext, safeHistory, safePrompt, attachedImage) { partial, partialLabel ->
                                emit(AiStreamEvent.Partial(partial, partialLabel))
                            }
                        } else {
                            executeFirebaseGemini(systemContext, safeHistory, safePrompt, attachedImage) { partial, partialLabel ->
                                emit(AiStreamEvent.Partial(partial, partialLabel))
                            }
                        }
                        if (text.isNotBlank()) {
                            val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                            recordHealth(provider.id, label, true, "OK (${latency}ms)", latency)
                            emit(AiStreamEvent.Completed(text, label))
                            return@flow
                        } else {
                            throw IllegalStateException("Empty response returned by Firebase Gemini.")
                        }
                    }

                    AiProviderKind.GEMINI_API_BYOK -> {
                        val reply = callGeminiByokRest(
                            baseUrl = provider.baseUrl,
                            apiKey = provider.apiKey,
                            model = provider.modelId,
                            systemPrompt = systemContext,
                            history = safeHistory,
                            userPrompt = safePrompt
                        )
                        val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                        val label = "${provider.displayName} (${provider.modelId})"
                        recordHealth(provider.id, label, true, "OK (${latency}ms)", latency)
                        emit(AiStreamEvent.Completed(reply, label))
                        return@flow
                    }

                    AiProviderKind.OPENAI_COMPATIBLE -> {
                        val reply = callOpenAiCompatible(
                            baseUrl = provider.baseUrl,
                            apiKey = provider.apiKey,
                            model = provider.modelId,
                            systemPrompt = systemContext,
                            history = safeHistory,
                            userPrompt = safePrompt
                        )
                        val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                        val label = "${provider.displayName} (${provider.modelId})"
                        recordHealth(provider.id, label, true, "OK (${latency}ms)", latency)
                        emit(AiStreamEvent.Completed(reply, label))
                        return@flow
                    }

                    AiProviderKind.ANTHROPIC_COMPATIBLE -> {
                        val reply = callAnthropicMessages(
                            baseUrl = provider.baseUrl,
                            apiKey = provider.apiKey,
                            model = provider.modelId,
                            systemPrompt = systemContext,
                            history = safeHistory,
                            userPrompt = safePrompt
                        )
                        val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                        val label = "${provider.displayName} (${provider.modelId})"
                        recordHealth(provider.id, label, true, "OK (${latency}ms)", latency)
                        emit(AiStreamEvent.Completed(reply, label))
                        return@flow
                    }
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                    recordHealth(provider.id, provider.displayName, false, "Timed out", latency)
                    failureNotes.add("${provider.displayName}: timed out")
                } else {
                    throw e
                }
            } catch (e: Exception) {
                val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                val reason = classifyNetworkErrorMessage(e)
                safeLogWarn("Provider ${provider.displayName} failed: $reason", e)
                recordHealth(provider.id, provider.displayName, false, reason, latency)
                failureNotes.add("${provider.displayName}: $reason")
            }

            if (!settings.allowCrossProviderFallback) {
                break
            }
        }

        val combinedError = if (failureNotes.isEmpty()) {
            "All configured AI providers failed to respond."
        } else {
            failureNotes.joinToString(" | ")
        }
        emit(AiStreamEvent.Error(combinedError, orderedProviders.first().displayName))
    }

    private fun classifyNetworkErrorMessage(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            e is SocketTimeoutException || e is TimeoutCancellationException -> "Request timed out"
            e is IOException && raw.isBlank() -> "Network connection error"
            raw.contains("429") -> "Rate limit reached (HTTP 429)"
            raw.contains("401") || raw.contains("403") -> "Invalid or unauthorized API key"
            else -> raw.ifBlank { e.javaClass.simpleName }
        }
    }

    private suspend fun executeFirebaseGemini(
        systemInstructionText: String,
        historyMessages: List<ChatMessageEntity>,
        augmentedPrompt: String,
        attachedImage: Bitmap?,
        onPartial: suspend (String, String) -> Unit
    ): Pair<String, String> {
        var usedModelLabel = "Firebase Gemini (gemini-4-hydrogen)"
        val fullText = runWithGeminiFallback(
            onFallback = { usedModelLabel = "Firebase Gemini (gemini-3.5-flash-lite fallback)" }
        ) { model ->
            if (attachedImage != null) {
                val promptContent = content {
                    text("$systemInstructionText\n\nUser request: $augmentedPrompt")
                    image(attachedImage)
                }
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartial(buffer.toString(), usedModelLabel)
                    }
                }
                buffer.toString()
            } else {
                val chatHistory = buildList<Content> {
                    add(content("user") { text("System instructions for this session:\n$systemInstructionText") })
                    add(content("model") { text("Understood. I will follow these instructions.") })
                    historyMessages
                        .filter { it.role == "user" || it.role == "assistant" }
                        .takeLast(12)
                        .forEach { msg ->
                            val role = if (msg.role == "assistant") "model" else "user"
                            add(content(role) { text(msg.content) })
                        }
                }
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(augmentedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onPartial(buffer.toString(), usedModelLabel)
                    }
                }
                buffer.toString()
            }
        }
        return fullText to usedModelLabel
    }

    private suspend fun <T> runWithGeminiFallback(
        onFallback: () -> Unit,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            safeLogWarn("Primary gemini-4-hydrogen timed out; falling back to gemini-3.5-flash-lite", e)
            onFallback()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            safeLogWarn("Primary gemini-4-hydrogen hit transient failure; falling back to gemini-3.5-flash-lite", e)
            onFallback()
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun safeLogWarn(message: String, throwable: Throwable) {
        try {
            Log.w(TAG, message, throwable)
        } catch (_: Throwable) {
            // Ignored in pure JVM unit tests where android.util.Log is stubbed.
        }
    }

    suspend fun validateProviderCredentials(provider: AiProviderProfile): Result<String> = withContext(Dispatchers.IO) {
        if (provider.kind == AiProviderKind.FIREBASE_GEMINI) {
            return@withContext Result.success("Connected via Firebase App Check (gemini-4-hydrogen + fallback).")
        }
        val key = provider.apiKey.trim()
        if (key.length < 10) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid API key (minimum 10 characters)."))
        }
        val cleanBase = provider.baseUrl.trim().trimEnd('/')
        if (!cleanBase.startsWith("http://") && !cleanBase.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Base URL must start with http:// or https://"))
        }

        val startedMs = System.currentTimeMillis()
        try {
            val request = when (provider.kind) {
                AiProviderKind.GEMINI_API_BYOK -> {
                    Request.Builder()
                        .url("$cleanBase/models?key=$key")
                        .get()
                        .build()
                }
                AiProviderKind.OPENAI_COMPATIBLE -> {
                    val endpoint = if (cleanBase.endsWith("/models")) cleanBase else "$cleanBase/models"
                    Request.Builder()
                        .url(endpoint)
                        .header("Authorization", "Bearer $key")
                        .get()
                        .build()
                }
                AiProviderKind.ANTHROPIC_COMPATIBLE -> {
                    val endpoint = if (cleanBase.endsWith("/models")) cleanBase else "$cleanBase/models"
                    Request.Builder()
                        .url(endpoint)
                        .header("x-api-key", key)
                        .header("anthropic-version", "2023-06-01")
                        .get()
                        .build()
                }
                AiProviderKind.FIREBASE_GEMINI -> error("unreachable")
            }

            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
                if (resp.isSuccessful) {
                    val json = safeParseJsonMap(raw)
                    val count = (json?.get("models") as? List<*>)?.size
                        ?: (json?.get("data") as? List<*>)?.size
                        ?: 0
                    val msg = if (count > 0) "Verified! $count models accessible (${latency}ms)."
                    else "Verified! Credentials accepted (${latency}ms)."
                    recordHealth(provider.id, provider.displayName, true, msg, latency)
                    Result.success(msg)
                } else {
                    val errMsg = extractJsonErrorMessage(raw)
                        ?: "HTTP ${resp.code}: Credential validation failed."
                    recordHealth(provider.id, provider.displayName, false, errMsg, latency)
                    Result.failure(IllegalStateException(errMsg))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val latency = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
            val err = classifyNetworkErrorMessage(e)
            recordHealth(provider.id, provider.displayName, false, err, latency)
            Result.failure(IllegalStateException(err, e))
        }
    }

    suspend fun testCustomProviderConnection(
        baseUrl: String,
        apiKey: String,
        model: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val reply = callOpenAiCompatible(
                baseUrl = baseUrl,
                apiKey = apiKey,
                model = model,
                systemPrompt = "Reply with OK.",
                history = emptyList(),
                userPrompt = "Ping"
            )
            Result.success(reply.take(120))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun validateExternalApiKey(
        apiKey: String,
        baseUrl: String = ""
    ): Result<String> {
        val trimmedKey = apiKey.trim()
        val cleanBase = baseUrl.trim().trimEnd('/')
        val isGemini = cleanBase.isBlank() ||
            cleanBase.contains("generativelanguage.googleapis.com") ||
            trimmedKey.startsWith("AIza")
        val profile = if (isGemini) {
            AiProviderProfile(
                id = "onboarding_gemini",
                displayName = "Google Gemini API",
                kind = AiProviderKind.GEMINI_API_BYOK,
                baseUrl = cleanBase.ifBlank { "https://generativelanguage.googleapis.com/v1beta" },
                modelId = "gemini-2.5-flash",
                apiKey = trimmedKey
            )
        } else {
            AiProviderProfile(
                id = "onboarding_custom",
                displayName = "Custom OpenAI-Compatible API",
                kind = AiProviderKind.OPENAI_COMPATIBLE,
                baseUrl = cleanBase,
                modelId = "gpt-4o-mini",
                apiKey = trimmedKey
            )
        }
        return validateProviderCredentials(profile)
    }

    private suspend fun callGeminiByokRest(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanModel = model.trim().ifBlank { "gemini-2.5-flash" }
        val endpoint = "$cleanBase/models/$cleanModel:generateContent?key=${apiKey.trim()}"

        val contents = buildList<Map<String, Any>> {
            history.takeLast(8).forEach { msg ->
                if (msg.role == "user" || msg.role == "assistant") {
                    add(
                        mapOf(
                            "role" to if (msg.role == "assistant") "model" else "user",
                            "parts" to listOf(mapOf("text" to msg.content))
                        )
                    )
                }
            }
            add(
                mapOf(
                    "role" to "user",
                    "parts" to listOf(mapOf("text" to userPrompt))
                )
            )
        }

        val payloadMap = mapOf(
            "systemInstruction" to mapOf("parts" to listOf(mapOf("text" to systemPrompt))),
            "contents" to contents
        )
        val bodyJson = mapAdapter.toJson(payloadMap)

        val request = Request.Builder()
            .url(endpoint)
            .header("Content-Type", "application/json")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val err = extractJsonErrorMessage(raw) ?: raw.take(180)
                throw IllegalStateException("Gemini BYOK HTTP ${resp.code}: $err")
            }
            val parsed = safeParseJsonMap(raw).orEmpty()
            val candidates = parsed["candidates"] as? List<*>
            val firstCand = candidates?.firstOrNull() as? Map<*, *>
            val contentObj = firstCand?.get("content") as? Map<*, *>
            val parts = contentObj?.get("parts") as? List<*>
            val firstPart = parts?.firstOrNull() as? Map<*, *>
            val text = (firstPart?.get("text") as? String).orEmpty().trim()
            if (text.isBlank()) throw IllegalStateException("Gemini BYOK returned an empty reply.")
            text
        }
    }

    private suspend fun callOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"

        val messages = buildList<Map<String, String>> {
            add(mapOf("role" to "system", "content" to systemPrompt))
            history.takeLast(8).forEach { msg ->
                if (msg.role == "user" || msg.role == "assistant") {
                    add(mapOf("role" to msg.role, "content" to msg.content))
                }
            }
            add(mapOf("role" to "user", "content" to userPrompt))
        }

        val bodyJson = mapAdapter.toJson(
            mapOf(
                "model" to model.trim().ifBlank { "gpt-4o-mini" },
                "messages" to messages,
                "temperature" to 0.7
            )
        )

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val err = extractJsonErrorMessage(raw) ?: raw.take(180)
                throw IllegalStateException("Provider HTTP ${resp.code}: $err")
            }
            val parsed = safeParseJsonMap(raw).orEmpty()
            val choices = parsed["choices"] as? List<*>
            val firstChoice = choices?.firstOrNull() as? Map<*, *>
            val msgObj = firstChoice?.get("message") as? Map<*, *>
            val content = (msgObj?.get("content") as? String).orEmpty().trim()
            if (content.isBlank()) throw IllegalStateException("Provider returned an empty message.")
            content
        }
    }

    private suspend fun callAnthropicMessages(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val endpoint = if (cleanBase.endsWith("/messages")) cleanBase else "$cleanBase/messages"

        val messages = buildList<Map<String, String>> {
            history.takeLast(8).forEach { msg ->
                if (msg.role == "user" || msg.role == "assistant") {
                    add(mapOf("role" to msg.role, "content" to msg.content))
                }
            }
            add(mapOf("role" to "user", "content" to userPrompt))
        }

        val bodyJson = mapAdapter.toJson(
            mapOf(
                "model" to model.trim().ifBlank { "claude-3-5-haiku-latest" },
                "max_tokens" to 1024,
                "system" to systemPrompt,
                "messages" to messages
            )
        )

        val request = Request.Builder()
            .url(endpoint)
            .header("x-api-key", apiKey.trim())
            .header("anthropic-version", "2023-06-01")
            .header("Content-Type", "application/json")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val err = extractJsonErrorMessage(raw) ?: raw.take(180)
                throw IllegalStateException("Anthropic HTTP ${resp.code}: $err")
            }
            val parsed = safeParseJsonMap(raw).orEmpty()
            val blocks = parsed["content"] as? List<*>
            val text = blocks
                ?.mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
                ?.joinToString("\n")
                ?.trim()
                .orEmpty()
            if (text.isBlank()) throw IllegalStateException("Anthropic returned an empty reply.")
            text
        }
    }

    private fun safeParseJsonMap(raw: String): Map<String, Any?>? = try {
        if (raw.isBlank()) null else mapAdapter.fromJson(raw)
    } catch (_: Exception) {
        null
    }

    private fun extractJsonErrorMessage(raw: String): String? {
        val obj = safeParseJsonMap(raw) ?: return null
        val errField = obj["error"]
        return when (errField) {
            is Map<*, *> -> (errField["message"] as? String)?.takeIf { it.isNotBlank() }
            is String -> errField.takeIf { it.isNotBlank() }
            else -> (obj["message"] as? String)?.takeIf { it.isNotBlank() }
        }
    }

    fun extractRememberIntent(prompt: String): Pair<String, String>? {
        val trimmed = prompt.trim()
        val prefixes = listOf(
            "remember this:", "remember that", "remember this", "remember:",
            "save to memory:", "মনে রাখো:", "মনে রাখো", "याद रखो:", "تذكر:"
        )
        val lower = trimmed.lowercase()
        val matched = prefixes.firstOrNull { lower.startsWith(it) } ?: return null
        val fact = trimmed.substring(matched.length).trim().trimStart(':', '-', ' ')
        if (fact.isBlank()) return null
        val title = fact.split(" ").take(4).joinToString(" ").take(48)
        return title to fact
    }

    private fun generateOfflineIntelligenceReply(
        prompt: String,
        memories: List<MemoryEntity>,
        isOnline: Boolean,
        localModelAvailability: LocalModelAvailability?
    ): String {
        val lower = prompt.lowercase().trim()
        val mathResult = evaluateOfflineMath(prompt)
        if (mathResult != null) {
            return mathResult
        }

        // Check local Memory lookup
        if (lower.contains("my name") || lower.contains("remember") || lower.contains("memory")) {
            val matching = memories.filter {
                lower.contains(it.title.lowercase()) || it.category == "PREFERRED_NAME"
            }.take(3)
            if (matching.isNotEmpty()) {
                return "From your local Memory Center:\n" +
                    matching.joinToString("\n") { "• ${it.title}: ${it.content}" }
            }
        }

        val statusHeader = if (!isOnline) {
            "Offline Mode Active (No internet connection)."
        } else {
            "Local Offline Engine Active."
        }

        val modelNote = if (localModelAvailability?.isReadyForInference == true) {
            "Local model pack '${localModelAvailability.installedModelFileName}' was detected on disk, but native C++/MediaPipe LLM weights runner is not bundled in this build, so open-ended offline generation cannot run locally."
        } else {
            "No offline general LLM model is installed."
        }

        return "$statusHeader\n\n$modelNote Cloud AI responses and live web search require an internet connection and an active cloud provider. Local features working 100% offline right now: Calculator math (\"what is 25 multiplied by 4?\"), Device Control (\"Turn on flashlight\", \"Battery status\", \"Current time\"), Saved Books, and Memory Center."
    }

    fun evaluateOfflineMath(rawPrompt: String): String? {
        val cleaned = rawPrompt
            .lowercase()
            .replace("?", " ")
            .replace(",", " ")
            .replace(Regex("""\b(what is|whats|what's|calculate|compute|solve|calc|please|tell me)\b"""), " ")
            .replace(Regex("""\bmultiplied\s+by\b"""), " * ")
            .replace(Regex("""\bdivided\s+by\b"""), " / ")
            .replace(Regex("""\badded\s+to\b"""), " + ")
            .replace(Regex("""\btimes\b|\binto\b|×"""), " * ")
            .replace(Regex("""\bover\b|÷"""), " / ")
            .replace(Regex("""\bplus\b"""), " + ")
            .replace(Regex("""\bminus\b"""), " - ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val direct = evaluateSimpleMath(cleaned)
        if (direct != null) return "Offline Calculator Result: $cleaned = $direct"

        val percentMatch = Regex("""(-?\d+(?:\.\d+)?)\s*(?:%|percent)\s+of\s+(-?\d+(?:\.\d+)?)""").find(cleaned)
        if (percentMatch != null) {
            val pct = percentMatch.groupValues[1].toDoubleOrNull()
            val base = percentMatch.groupValues[2].toDoubleOrNull()
            if (pct != null && base != null) {
                val res = (pct / 100.0) * base
                val formatted = formatNumber(res)
                return "Offline Calculator Result: ${percentMatch.value} = $formatted"
            }
        }

        val embeddedMatch = Regex("""(-?\d+(?:\.\d+)?)\s*([+\-*/])\s*(-?\d+(?:\.\d+)?)""").find(cleaned)
        if (embeddedMatch != null) {
            val subExpr = embeddedMatch.value
            val evaluated = evaluateSimpleMath(subExpr)
            if (evaluated != null) {
                return "Offline Calculator Result: $subExpr = $evaluated"
            }
        }
        return null
    }

    private fun evaluateSimpleMath(expr: String): String? {
        val match = Regex("""^\s*(-?\d+(?:\.\d+)?)\s*([+\-*/])\s*(-?\d+(?:\.\d+)?)\s*$""").matchEntire(expr)
            ?: return null
        val a = match.groupValues[1].toDoubleOrNull() ?: return null
        val op = match.groupValues[2]
        val b = match.groupValues[3].toDoubleOrNull() ?: return null
        val res = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b == 0.0) return "Undefined (division by zero)" else a / b
            else -> return null
        }
        return formatNumber(res)
    }

    private fun formatNumber(res: Double): String =
        if (res % 1.0 == 0.0) res.toLong().toString()
        else String.format("%.4f", res).trimEnd('0').trimEnd('.')
}
