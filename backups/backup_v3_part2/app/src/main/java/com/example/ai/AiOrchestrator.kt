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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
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
        .build()
) {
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

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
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
        searchResults: List<SearchResultItem> = emptyList()
    ): Flow<AiStreamEvent> = flow {
        // 1. Check Offline Local Mode
        if (!isOnline || settings.providerMode == ProviderSelectionMode.OFFLINE_LOCAL_ONLY) {
            val offlineReply = generateOfflineIntelligenceReply(userPrompt, settings, memories, isOnline)
            emit(AiStreamEvent.Completed(offlineReply, "Local Offline Engine"))
            return@flow
        }

        val useCustomFirst = settings.providerMode == ProviderSelectionMode.CUSTOM_BYOK_FIRST &&
            settings.customProviderBaseUrl.isNotBlank() &&
            settings.customProviderApiKey.isNotBlank()

        val systemInstructionText = buildSystemContext(
            settings = settings,
            memories = memories,
            includeMemories = !(useCustomFirst && settings.privacyFilterEnabled)
        )

        val augmentedPrompt = buildString {
            if (searchResults.isNotEmpty()) {
                appendLine("Retrieved live web search results (separate clearly from your own explanation and cite source titles/URLs):")
                searchResults.forEachIndexed { idx, item ->
                    appendLine("${idx + 1}. [${item.source}] ${item.title}: ${item.snippet} (${item.url})")
                }
                appendLine()
            }
            append(userPrompt)
        }

        // 2. If Custom BYOK OpenAI-compatible provider is selected first
        if (useCustomFirst && attachedImage == null) {
            try {
                val customReply = callCustomOpenAiCompatible(
                    baseUrl = settings.customProviderBaseUrl,
                    apiKey = settings.customProviderApiKey,
                    model = settings.customProviderModel,
                    systemPrompt = systemInstructionText,
                    history = historyMessages,
                    userPrompt = augmentedPrompt
                )
                emit(AiStreamEvent.Completed(customReply, settings.customProviderName))
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Custom provider failed, falling back to Firebase Gemini", e)
            }
        }

        // 3. Firebase AI Logic (gemini-4-hydrogen -> gemini-3.5-flash-lite failover)
        try {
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
                            emit(AiStreamEvent.Partial(buffer.toString(), usedModelLabel))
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
                            emit(AiStreamEvent.Partial(buffer.toString(), usedModelLabel))
                        }
                    }
                    buffer.toString()
                }
            }

            if (fullText.isNotBlank()) {
                emit(AiStreamEvent.Completed(fullText, usedModelLabel))
            } else {
                emit(AiStreamEvent.Error("AI returned an empty response. Please try again.", usedModelLabel))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI generation timed out", e)
            // If user configured a custom BYOK provider as secondary fallback, try it!
            if (!useCustomFirst && settings.customProviderBaseUrl.isNotBlank() && settings.customProviderApiKey.isNotBlank() && attachedImage == null) {
                try {
                    val backup = callCustomOpenAiCompatible(
                        settings.customProviderBaseUrl,
                        settings.customProviderApiKey,
                        settings.customProviderModel,
                        systemInstructionText,
                        historyMessages,
                        augmentedPrompt
                    )
                    emit(AiStreamEvent.Completed(backup, "${settings.customProviderName} (Fallback)"))
                    return@flow
                } catch (_: Exception) {
                }
            }
            emit(AiStreamEvent.Error("Request timed out after trying primary and fallback Gemini models.", "Firebase Gemini"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI generation failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "Failed to generate AI response.", "Firebase Gemini"))
        }
    }

    private suspend fun <T> runWithGeminiFallback(
        onFallback: () -> Unit,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary gemini-4-hydrogen timed out; falling back to gemini-3.5-flash-lite", e)
            onFallback()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary gemini-4-hydrogen hit transient failure; falling back to gemini-3.5-flash-lite", e)
            onFallback()
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun testCustomProviderConnection(
        baseUrl: String,
        apiKey: String,
        model: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val reply = callCustomOpenAiCompatible(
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
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.length < 10) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid API key (minimum 10 characters)."))
        }
        try {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val request = if (cleanBase.isBlank() || cleanBase.contains("generativelanguage.googleapis.com") || trimmedKey.startsWith("AIza")) {
                val host = if (cleanBase.isBlank()) "https://generativelanguage.googleapis.com/v1beta" else cleanBase
                Request.Builder()
                    .url("$host/models?key=$trimmedKey")
                    .get()
                    .build()
            } else {
                val endpoint = if (cleanBase.endsWith("/models")) cleanBase else "$cleanBase/models"
                Request.Builder()
                    .url(endpoint)
                    .header("Authorization", "Bearer $trimmedKey")
                    .get()
                    .build()
            }

            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = try {
                        JSONObject(raw).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                    } catch (_: Exception) {
                        null
                    }
                    Result.failure(
                        IllegalStateException(errMsg ?: "HTTP ${resp.code}: Validation failed.")
                    )
                } else {
                    val count = try {
                        val json = JSONObject(raw)
                        json.optJSONArray("models")?.length()
                            ?: json.optJSONArray("data")?.length()
                            ?: 0
                    } catch (_: Exception) {
                        0
                    }
                    Result.success(
                        if (count > 0) "Verified! $count models accessible."
                        else "Verified! Key accepted by endpoint."
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun callCustomOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"

        val messagesJson = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            history.takeLast(8).forEach { msg ->
                if (msg.role == "user" || msg.role == "assistant") {
                    put(JSONObject().put("role", msg.role).put("content", msg.content))
                }
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }

        val bodyJson = JSONObject()
            .put("model", model)
            .put("messages", messagesJson)
            .put("temperature", 0.7)
            .toString()

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Provider HTTP ${resp.code}: ${raw.take(180)}")
            }
            val parsed = JSONObject(raw)
            val content = parsed
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
            content.trim()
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
        settings: AssistantSettings,
        memories: List<MemoryEntity>,
        isOnline: Boolean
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

        return "$statusHeader\n\nCloud AI responses and web search require an internet connection (or switch AI Provider Mode away from Offline-Only). Meanwhile, local device commands still work: try \"Turn on flashlight\", \"Battery status\", \"Current time\", \"Open calculator\", or \"Volume up\"."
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
