package com.example.voice

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class ElevenLabsAccountVoice(
    val voiceId: String,
    val name: String
)

class ElevenLabsClient(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()
) {
    private val moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Any::class.java
    )
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    companion object {
        const val DEFAULT_BASE_URL = "https://api.elevenlabs.io/v1"
    }

    suspend fun fetchAvailableVoices(apiKey: String): Result<List<ElevenLabsAccountVoice>> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.length < 10) {
                return@withContext Result.failure(
                    IllegalArgumentException("Enter a valid ElevenLabs API key before validating.")
                )
            }
            val cleanBase = baseUrl.trimEnd('/')
            val request = Request.Builder()
                .url("$cleanBase/voices")
                .header("xi-api-key", cleanKey)
                .header("Accept", "application/json")
                .get()
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException(parseElevenLabsHttpError(response.code, raw))
                        )
                    }
                    val root = mapAdapter.fromJson(raw).orEmpty()
                    val arr = root["voices"] as? List<*> ?: return@withContext Result.success(emptyList())
                    val list = buildList {
                        for (entry in arr) {
                            val item = entry as? Map<*, *> ?: continue
                            val id = (item["voice_id"] as? String)?.trim().orEmpty()
                            val name = (item["name"] as? String)?.trim().orEmpty()
                            if (id.isNotBlank() && name.isNotBlank()) {
                                add(ElevenLabsAccountVoice(voiceId = id, name = name))
                            }
                        }
                    }
                    Result.success(list)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.localizedMessage ?: "Network error connecting to ElevenLabs.")
                )
            }
        }

    suspend fun synthesizeSpeechAudio(
        apiKey: String,
        voiceId: String,
        text: String,
        speed: Float = 1.0f,
        languageCode: String? = null
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanVoiceId = voiceId.trim()
        val cleanText = text.trim().take(2500)
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("ElevenLabs API key is not configured."))
        }
        if (cleanVoiceId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("No ElevenLabs Voice ID configured for the selected voice."))
        }
        if (cleanText.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Cannot synthesize empty text."))
        }

        val voiceSettings = mapOf<String, Any?>(
            "stability" to 0.5,
            "similarity_boost" to 0.75,
            "speed" to speed.coerceIn(0.7f, 1.2f).toDouble()
        )

        val payload = linkedMapOf<String, Any?>(
            "text" to cleanText,
            "model_id" to "eleven_multilingual_v2",
            "voice_settings" to voiceSettings
        )
        if (!languageCode.isNullOrBlank()) {
            payload["language_code"] = languageCode.substringBefore('-').lowercase()
        }

        val cleanBase = baseUrl.trimEnd('/')
        val request = Request.Builder()
            .url("$cleanBase/text-to-speech/$cleanVoiceId")
            .header("xi-api-key", cleanKey)
            .header("Accept", "audio/mpeg")
            .header("Content-Type", "application/json")
            .post(mapAdapter.toJson(payload).toRequestBody("application/json".toMediaType()))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val raw = response.body?.string().orEmpty()
                    return@withContext Result.failure(
                        IllegalStateException(parseElevenLabsHttpError(response.code, raw))
                    )
                }
                val bytes = response.body?.bytes() ?: ByteArray(0)
                if (bytes.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("ElevenLabs returned an empty audio stream.")
                    )
                }
                Result.success(bytes)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "ElevenLabs synthesis network failure.")
            )
        }
    }

    fun autoMatchReferenceVoices(
        accountVoices: List<ElevenLabsAccountVoice>,
        existingMappings: Map<String, String>
    ): Map<String, String> {
        val merged = existingMappings.toMutableMap()
        referenceVoiceNames().forEach { slot ->
            val matched = accountVoices.firstOrNull {
                it.name.equals(slot.displayName, ignoreCase = true)
            }
            if (matched != null) {
                merged[slot.id] = matched.voiceId
            }
        }
        return merged
    }

    private fun parseElevenLabsHttpError(code: Int, rawBody: String): String {
        val detailMessage = try {
            val json = mapAdapter.fromJson(rawBody)
            val detail = json?.get("detail")
            when (detail) {
                is Map<*, *> -> (detail["message"] as? String)?.takeIf { it.isNotBlank() }
                is String -> detail.takeIf { it.isNotBlank() }
                else -> (json?.get("message") as? String)?.takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
        return when (code) {
            401, 403 -> detailMessage ?: "HTTP $code: Invalid or unauthorized ElevenLabs API key."
            404 -> detailMessage ?: "HTTP 404: ElevenLabs Voice ID not found or inaccessible in your account."
            429 -> detailMessage ?: "HTTP 429: ElevenLabs quota or rate limit exceeded."
            else -> detailMessage ?: "HTTP $code: ElevenLabs API request failed."
        }
    }
}
