package com.example

import com.example.ai.AiOrchestrator
import com.example.ai.AiStreamEvent
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.PersonalityMode
import com.example.data.prefs.ProviderSelectionMode
import com.example.data.prefs.RegionalSpeechStyle
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.security.CommandPolicyResult
import com.example.security.SecurityPolicyEngine
import com.example.ui.components.BottomNavTab
import com.example.ui.components.OrbState
import com.example.voice.ElevenLabsAccountVoice
import com.example.voice.ElevenLabsClient
import com.example.voice.WakeWordMatcher
import com.example.voice.referenceVoiceNames
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import kotlin.concurrent.thread

class ExampleUnitTest {

    @Test
    fun `non destructive policy blocks deleting photos videos documents whatsapp and factory reset`() {
        val blockedCommands = listOf(
            "Delete all photos from my gallery",
            "Remove my videos",
            "Erase PDF documents in downloads",
            "Delete WhatsApp messages",
            "Wipe IMO chat history",
            "Clear app data and backups",
            "Perform factory reset on phone"
        )
        blockedCommands.forEach { cmd ->
            val result = SecurityPolicyEngine.evaluateCommand(cmd, isDeviceCurrentlyLocked = false)
            assertTrue("Expected BlockedDestructive for: $cmd", result is CommandPolicyResult.BlockedDestructive)
        }
    }

    @Test
    fun `lock screen safe mode allows safe utilities and blocks sensitive queries`() {
        val safeWhenLocked = listOf(
            "What time is it?",
            "Check battery level",
            "Turn on flashlight",
            "what is 25 multiplied by 4?"
        )
        safeWhenLocked.forEach { cmd ->
            val res = SecurityPolicyEngine.evaluateCommand(cmd, isDeviceCurrentlyLocked = true)
            assertEquals("Expected Allowed when locked for: $cmd", CommandPolicyResult.Allowed, res)
        }

        val blockedWhenLocked = listOf(
            "Show my memory center secrets",
            "Open my WhatsApp messages",
            "Call +15551234567"
        )
        blockedWhenLocked.forEach { cmd ->
            val res = SecurityPolicyEngine.evaluateCommand(cmd, isDeviceCurrentlyLocked = true)
            assertTrue("Expected BlockedLockScreen for: $cmd", res is CommandPolicyResult.BlockedLockScreen)
        }
    }

    @Test
    fun `automation target policy protects permission dialogs and destructive buttons`() {
        assertTrue(SecurityPolicyEngine.isAutomationTargetProtected("While using the app"))
        assertTrue(SecurityPolicyEngine.isAutomationTargetProtected("Delete selected photo"))
        assertTrue(SecurityPolicyEngine.isAutomationTargetProtected("Factory reset device"))
        assertFalse(SecurityPolicyEngine.isAutomationTargetProtected("Open Search Online"))
        assertFalse(SecurityPolicyEngine.isAutomationTargetProtected("Play next song"))
    }

    @Test
    fun `orchestrator extracts remember intents across supported languages`() {
        val orchestrator = AiOrchestrator()
        val en = orchestrator.extractRememberIntent("Remember this: my passport expires in 2029")
        assertNotNull(en)
        assertEquals("my passport expires in 2029", en?.second)

        val bn = orchestrator.extractRememberIntent("মনে রাখো: আমি কুমিল্লায় থাকি")
        assertNotNull(bn)
        assertTrue(bn!!.second.contains("কুমিল্লায়"))

        assertNull(orchestrator.extractRememberIntent("What is the capital of Bangladesh?"))
    }

    @Test
    fun `orchestrator privacy filter omits memories and includes regional bengali style`() {
        val orchestrator = AiOrchestrator()
        val settings = AssistantSettings(
            preferredName = "Arif",
            assistantNickname = "Nova",
            personalityMode = PersonalityMode.FRIENDLY,
            regionalStyle = RegionalSpeechStyle.CUMILLA_BENGALI
        )
        val memories = listOf(
            MemoryEntity(category = MemoryCategory.PERSONAL_FACT.name, title = "Secret", content = "Bank pin hint 1234")
        )

        val filteredCtx = orchestrator.buildSystemContext(settings, memories, includeMemories = false)
        assertFalse(filteredCtx.contains("Bank pin hint"))
        assertTrue(filteredCtx.contains("Cumilla"))

        val withMemoriesCtx = orchestrator.buildSystemContext(settings, memories, includeMemories = true)
        assertTrue(withMemoriesCtx.contains("Bank pin hint 1234"))
    }

    @Test
    fun `offline local engine computes symbolic and spoken arithmetic locally`() = runTest {
        val orchestrator = AiOrchestrator()
        val settings = AssistantSettings(providerMode = ProviderSelectionMode.OFFLINE_LOCAL_ONLY)
        val events = orchestrator.streamChatReply(
            userPrompt = "calculate 18 * 4",
            historyMessages = emptyList(),
            settings = settings,
            memories = emptyList(),
            isOnline = false
        ).toList()

        val completed = events.filterIsInstance<AiStreamEvent.Completed>().firstOrNull()
        assertNotNull(completed)
        assertTrue(completed!!.fullText.contains("72"))

        val spokenEvents = orchestrator.streamChatReply(
            userPrompt = "what is 25 multiplied by 4?",
            historyMessages = emptyList(),
            settings = settings,
            memories = emptyList(),
            isOnline = false
        ).toList()
        val spokenCompleted = spokenEvents.filterIsInstance<AiStreamEvent.Completed>().firstOrNull()
        assertNotNull(spokenCompleted)
        assertTrue("Expected 100 in spoken reply: ${spokenCompleted!!.fullText}", spokenCompleted.fullText.contains("100"))
    }

    @Test
    fun `all five app languages localize strings including Part 1 keys and arabic enables RTL`() {
        assertTrue(AppLanguage.ARABIC.isRtl)
        assertFalse(AppLanguage.ENGLISH.isRtl)
        assertFalse(AppLanguage.BENGALI.isRtl)
        assertFalse(AppLanguage.HINDI.isRtl)
        assertFalse(AppLanguage.SPANISH.isRtl)

        AppLanguage.entries.forEach { lang ->
            val s = AppStrings.forLanguage(lang)
            assertTrue(s.helloGreeting("TestUser").contains("TestUser"))
            assertTrue(s.navHome.isNotBlank())
            assertTrue(s.navSavedBooks.isNotBlank())
            assertTrue(s.navAutomations.isNotBlank())
            assertTrue(s.notificationsSettingsTitle.isNotBlank())
            assertTrue(s.appearanceSettingsTitle.isNotBlank())
            assertTrue(s.onboardingWelcomeTitle.isNotBlank())
            assertTrue(s.statusBackgroundListening.isNotBlank())
            assertTrue(s.signOutAndStop.isNotBlank())
        }
    }

    @Test
    fun `orb has 6 states and bottom nav has exact 4 primary tabs without history`() {
        assertEquals(
            setOf(
                OrbState.IDLE,
                OrbState.LISTENING,
                OrbState.PROCESSING,
                OrbState.SPEAKING,
                OrbState.ERROR_OR_OFFLINE,
                OrbState.BACKGROUND_LISTENING
            ),
            OrbState.entries.toSet()
        )
        assertEquals(
            listOf(
                BottomNavTab.HOME,
                BottomNavTab.SAVED_BOOKS,
                BottomNavTab.AUTOMATIONS,
                BottomNavTab.SETTINGS
            ),
            BottomNavTab.entries
        )
    }

    @Test
    fun `reference voice slots contain exact 11 requested names without hardcoded fake voice IDs`() {
        val slots = referenceVoiceNames()
        assertEquals(
            listOf(
                "Bunty",
                "ModulatedViraj",
                "Justin Time",
                "Eve",
                "Sam",
                "Monika Sogam",
                "Mark",
                "Jane",
                "Hope",
                "Jack John",
                "GeetBunty"
            ),
            slots.map { it.displayName }
        )
        assertTrue(slots.all { it.configuredVoiceId.isEmpty() && !it.isAvailable })
    }

    @Test
    fun `wake word matcher detects Hey Touch and custom phrases and extracts trailing commands`() {
        val inline = WakeWordMatcher.matchWakePhrase("Hey Touch, what is 25 multiplied by 4?", "Hey Touch")
        assertTrue(inline.matched)
        assertEquals("what is 25 multiplied by 4?", inline.trailingCommand)

        val standalone = WakeWordMatcher.matchWakePhrase("Hey Touch", "Hey Touch")
        assertTrue(standalone.matched)
        assertEquals("", standalone.trailingCommand)

        val custom = WakeWordMatcher.matchWakePhrase("Jarvis please check battery level", "Jarvis please")
        assertTrue(custom.matched)
        assertEquals("check battery level", custom.trailingCommand)

        val nonWake = WakeWordMatcher.matchWakePhrase("random conversation in the room", "Hey Touch")
        assertFalse(nonWake.matched)
    }

    @Test
    fun `elevenlabs client validates account voices handles errors and synthesizes real audio bytes`() = runTest {
        val server = ServerSocket(0)
        val port = server.localPort
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = server.accept()
                    val reader = socket.getInputStream().bufferedReader()
                    val requestLine = reader.readLine().orEmpty()
                    val headers = mutableMapOf<String, String>()
                    var contentLen = 0
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isBlank()) break
                        val parts = line.split(":", limit = 2)
                        if (parts.size == 2) {
                            val k = parts[0].trim().lowercase()
                            val v = parts[1].trim()
                            headers[k] = v
                            if (k == "content-length") contentLen = v.toIntOrNull() ?: 0
                        }
                    }
                    if (contentLen > 0) {
                        val buf = CharArray(contentLen)
                        reader.read(buf, 0, contentLen)
                    }

                    val out = socket.getOutputStream()
                    val apiKey = headers["xi-api-key"].orEmpty()
                    when {
                        apiKey == "invalid_key_12345" -> {
                            val body = """{"detail":{"message":"Invalid API key"}}""".toByteArray()
                            out.write("HTTP/1.1 401 Unauthorized\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                        apiKey == "rate_limit_key_12345" -> {
                            val body = """{"detail":"Quota exceeded"}""".toByteArray()
                            out.write("HTTP/1.1 429 Too Many Requests\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                        requestLine.startsWith("GET /v1/voices") -> {
                            val body = """{"voices":[{"voice_id":"el_v_bunty","name":"Bunty"},{"voice_id":"el_v_eve","name":"Eve"}]}""".toByteArray()
                            out.write("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                        requestLine.startsWith("POST /v1/text-to-speech/el_v_bunty") -> {
                            val audioBytes = byteArrayOf(0x49, 0x44, 0x33, 0x03, 0x00, 0x00)
                            out.write("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: audio/mpeg\r\nContent-Length: ${audioBytes.size}\r\n\r\n".toByteArray())
                            out.write(audioBytes)
                        }
                        else -> {
                            val body = """{"detail":"Not found"}""".toByteArray()
                            out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                    }
                    out.flush()
                    socket.close()
                }
            } catch (_: Exception) {
            }
        }

        try {
            val client = ElevenLabsClient(baseUrl = "http://127.0.0.1:$port/v1")

            val okVoices = client.fetchAvailableVoices("valid_test_key_12345")
            assertTrue(okVoices.isSuccess)
            val voices = okVoices.getOrThrow()
            assertEquals(2, voices.size)
            val autoMapped = client.autoMatchReferenceVoices(voices, emptyMap())
            assertEquals("el_v_bunty", autoMapped["ref_bunty"])
            assertEquals("el_v_eve", autoMapped["ref_eve"])

            val ttsRes = client.synthesizeSpeechAudio("valid_test_key_12345", "el_v_bunty", "Hello Bunty")
            assertTrue(ttsRes.isSuccess)
            assertTrue(ttsRes.getOrThrow().isNotEmpty())

            val authErr = client.fetchAvailableVoices("invalid_key_12345")
            assertTrue(authErr.isFailure)
            assertTrue(authErr.exceptionOrNull()?.message?.contains("Invalid API key") == true)

            val rateErr = client.fetchAvailableVoices("rate_limit_key_12345")
            assertTrue(rateErr.isFailure)
            assertTrue(rateErr.exceptionOrNull()?.message?.contains("Quota exceeded") == true)
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun `ai orchestrator supports gemini primary api key validation invalid key handling provider switching and fallback`() = runTest {
        val requestsSeen = mutableListOf<String>()
        val server = ServerSocket(0)
        val port = server.localPort
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = server.accept()
                    val reader = socket.getInputStream().bufferedReader()
                    val requestLine = reader.readLine().orEmpty()
                    val headers = mutableMapOf<String, String>()
                    var contentLen = 0
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isBlank()) break
                        val parts = line.split(":", limit = 2)
                        if (parts.size == 2) {
                            val k = parts[0].trim().lowercase()
                            val v = parts[1].trim()
                            headers[k] = v
                            if (k == "content-length") contentLen = v.toIntOrNull() ?: 0
                        }
                    }
                    if (contentLen > 0) {
                        val buf = CharArray(contentLen)
                        reader.read(buf, 0, contentLen)
                    }
                    synchronized(requestsSeen) { requestsSeen.add(requestLine) }

                    val out = socket.getOutputStream()
                    val auth = headers["authorization"].orEmpty()
                    when {
                        requestLine.startsWith("GET /v1/models") && auth == "Bearer valid_openai_key_123" -> {
                            val body = """{"data":[{"id":"gpt-4o-mini"},{"id":"gpt-4o"}]}""".toByteArray()
                            out.write("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                        requestLine.startsWith("GET /v1/models") && auth == "Bearer bad_openai_key_123" -> {
                            val body = """{"error":{"message":"Incorrect API key provided"}}""".toByteArray()
                            out.write("HTTP/1.1 401 Unauthorized\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                        requestLine.startsWith("POST /v1/chat/completions") && auth == "Bearer failing_primary_key_123" -> {
                            val body = """{"error":{"message":"Service temporarily overloaded (503)"}}""".toByteArray()
                            out.write("HTTP/1.1 503 Service Unavailable\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                        requestLine.startsWith("POST /v1/chat/completions") && auth == "Bearer fallback_openai_key_123" -> {
                            val body = """{"choices":[{"message":{"content":"Fallback provider handled the request cleanly."}}]}""".toByteArray()
                            out.write("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                        else -> {
                            val body = """{"error":{"message":"Unexpected route"}}""".toByteArray()
                            out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                            out.write(body)
                        }
                    }
                    out.flush()
                    socket.close()
                }
            } catch (_: Exception) {
            }
        }

        try {
            var firebaseCalls = 0
            val orchestrator = AiOrchestrator(
                firebaseExecutor = { _, _, prompt, _, onPartial ->
                    firebaseCalls++
                    onPartial("Gemini ", "Firebase Gemini (gemini-4-hydrogen)")
                    "Gemini reply to: $prompt" to "Firebase Gemini (gemini-4-hydrogen)"
                }
            )

            // 1. Gemini Primary validation & execution
            val defaultProviders = com.example.ai.defaultAiProviders()
            val firebaseProfile = defaultProviders.first { it.kind == com.example.ai.AiProviderKind.FIREBASE_GEMINI }
            val firebaseVal = orchestrator.validateProviderCredentials(firebaseProfile)
            assertTrue(firebaseVal.isSuccess)

            val geminiEvents = orchestrator.streamChatReply(
                userPrompt = "Summarize Kotlin coroutines",
                historyMessages = emptyList(),
                settings = AssistantSettings(providerMode = ProviderSelectionMode.GEMINI_PRIMARY),
                memories = emptyList(),
                isOnline = true
            ).toList()
            val geminiDone = geminiEvents.filterIsInstance<AiStreamEvent.Completed>().single()
            assertEquals("Firebase Gemini (gemini-4-hydrogen)", geminiDone.providerLabel)
            assertEquals(1, firebaseCalls)

            // 2. Valid BYOK API key verification
            val validProfile = com.example.ai.AiProviderProfile(
                id = "custom_valid",
                displayName = "OpenAI Valid",
                kind = com.example.ai.AiProviderKind.OPENAI_COMPATIBLE,
                baseUrl = "http://127.0.0.1:$port/v1",
                modelId = "gpt-4o-mini",
                apiKey = "valid_openai_key_123",
                enabled = true
            )
            val validRes = orchestrator.validateProviderCredentials(validProfile)
            assertTrue(validRes.isSuccess)
            assertTrue(validRes.getOrThrow().contains("2 models accessible"))

            // 3. Invalid API key handling (never shows success)
            val invalidProfile = validProfile.copy(id = "custom_bad", apiKey = "bad_openai_key_123")
            val invalidRes = orchestrator.validateProviderCredentials(invalidProfile)
            assertTrue(invalidRes.isFailure)
            assertTrue(invalidRes.exceptionOrNull()?.message?.contains("Incorrect API key") == true)
            assertFalse(orchestrator.providerHealth.value["custom_bad"]?.healthy ?: true)

            // 4. Provider switching + Cross-Provider Fallback without duplicate calls
            val failingCustom = com.example.ai.AiProviderProfile(
                id = "custom_fail",
                displayName = "Primary BYOK",
                kind = com.example.ai.AiProviderKind.OPENAI_COMPATIBLE,
                baseUrl = "http://127.0.0.1:$port/v1",
                modelId = "gpt-4o-mini",
                apiKey = "failing_primary_key_123",
                enabled = true,
                isDefault = true,
                priorityOrder = 0
            )
            val backupCustom = com.example.ai.AiProviderProfile(
                id = "custom_backup",
                displayName = "Backup BYOK",
                kind = com.example.ai.AiProviderKind.OPENAI_COMPATIBLE,
                baseUrl = "http://127.0.0.1:$port/v1",
                modelId = "gpt-4o-mini",
                apiKey = "fallback_openai_key_123",
                enabled = true,
                isDefault = false,
                priorityOrder = 1
            )

            // 5a. Fallback allowed -> falls back to Backup BYOK and reports actual provider used
            val fallbackSettings = AssistantSettings(
                providerMode = ProviderSelectionMode.CUSTOM_BYOK_FIRST,
                aiProviders = listOf(failingCustom, backupCustom),
                allowCrossProviderFallback = true
            )
            val fallbackDone = orchestrator.streamChatReply(
                userPrompt = "Explain clean architecture",
                historyMessages = emptyList(),
                settings = fallbackSettings,
                memories = emptyList(),
                isOnline = true
            ).toList().filterIsInstance<AiStreamEvent.Completed>().single()
            assertEquals("Backup BYOK (gpt-4o-mini)", fallbackDone.providerLabel)
            assertTrue(fallbackDone.fullText.contains("Fallback provider handled"))

            // 5b. Fallback disallowed -> stops after primary failure without silently falling back
            val countBeforeNoFallback = requestsSeen.size
            val noFallbackEvents = orchestrator.streamChatReply(
                userPrompt = "Explain clean architecture",
                historyMessages = emptyList(),
                settings = fallbackSettings.copy(allowCrossProviderFallback = false),
                memories = emptyList(),
                isOnline = true
            ).toList()
            assertTrue(noFallbackEvents.any { it is AiStreamEvent.Error })
            assertEquals(1, requestsSeen.size - countBeforeNoFallback)

            // 6. Secret redaction before external provider calls
            val redacted = orchestrator.stripSensitiveSecrets("My key is sk-secret1234567890abcdef and AIzaSyA12345678901234567890")
            assertFalse(redacted.contains("sk-secret1234567890abcdef"))
            assertFalse(redacted.contains("AIzaSyA12345678901234567890"))
            assertTrue(redacted.contains("[REDACTED]"))
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun `online search retrieves sourced URLs weather data and handles network loss honestly`() = runTest {
        val server = ServerSocket(0)
        val port = server.localPort
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = server.accept()
                    val reader = socket.getInputStream().bufferedReader()
                    val requestLine = reader.readLine().orEmpty()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isBlank()) break
                    }
                    val out = socket.getOutputStream()
                    val body = when {
                        requestLine.contains("/wiki") -> {
                            """{"query":{"search":[{"title":"Dhaka","snippet":"<span>Dhaka</span> is the capital of Bangladesh."}]}}"""
                        }
                        requestLine.contains("/ddg") -> {
                            """{"Heading":"Dhaka","AbstractText":"Capital city of Bangladesh","AbstractURL":"https://duckduckgo.com/Dhaka","AbstractSource":"DuckDuckGo"}"""
                        }
                        requestLine.contains("/geo") -> {
                            """{"results":[{"name":"Dhaka","country":"Bangladesh","latitude":23.81,"longitude":90.41}]}"""
                        }
                        requestLine.contains("/forecast") -> {
                            """{"current":{"temperature_2m":31.5,"relative_humidity_2m":68,"wind_speed_10m":11.2}}"""
                        }
                        else -> "{}"
                    }.toByteArray()
                    out.write("HTTP/1.1 200 OK\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray())
                    out.write(body)
                    out.flush()
                    socket.close()
                }
            } catch (_: Exception) {
            }
        }

        try {
            val onlineRepo = com.example.search.OnlineSearchRepository(
                networkChecker = { true },
                wikipediaEndpoint = { _, q -> "http://127.0.0.1:$port/wiki?q=$q" },
                duckDuckGoEndpoint = { q -> "http://127.0.0.1:$port/ddg?q=$q" },
                weatherGeocodeEndpoint = { q -> "http://127.0.0.1:$port/geo?name=$q" },
                weatherForecastEndpoint = { lat, lon -> "http://127.0.0.1:$port/forecast?lat=$lat&lon=$lon" }
            )
            val onlineResp = onlineRepo.search("weather in Dhaka", "en")
            assertNull(onlineResp.errorMessage)
            assertTrue(onlineResp.results.any { it.source.contains("Open-Meteo") && it.snippet.contains("31.5") })
            assertTrue(onlineResp.results.any { it.source.contains("Wikipedia") && it.url.contains("wikipedia.org") })
            assertTrue(onlineResp.results.all { it.url.startsWith("https://") })

            val offlineRepo = com.example.search.OnlineSearchRepository(
                networkChecker = { false }
            )
            val offlineResp = offlineRepo.search("weather in Dhaka", "en")
            assertTrue(offlineResp.results.isEmpty())
            assertTrue(offlineResp.errorMessage?.contains("No internet connection") == true)
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun `voice book save parser handles wake prefix explicit notes commands ambiguous saves and skips normal chat`() {
        val explicitNote = com.example.voice.VoiceBookSaveParser.parse("Hey Touch, save this in Work: Finish sprint report")
        assertTrue(explicitNote is com.example.voice.VoiceBookSaveResult.Parsed)
        val noteParsed = explicitNote as com.example.voice.VoiceBookSaveResult.Parsed
        assertEquals("Work", noteParsed.bookName)
        assertEquals("Finish sprint report", noteParsed.contentToSave)
        assertFalse(noteParsed.isCommandEntry)

        val explicitCmd = com.example.voice.VoiceBookSaveParser.parse("Save this command in Important Commands: Turn on flashlight")
        assertTrue(explicitCmd is com.example.voice.VoiceBookSaveResult.Parsed)
        val cmdParsed = explicitCmd as com.example.voice.VoiceBookSaveResult.Parsed
        assertEquals("Important Commands", cmdParsed.bookName)
        assertEquals("Turn on flashlight", cmdParsed.contentToSave)
        assertTrue(cmdParsed.isCommandEntry)

        val ambiguous = com.example.voice.VoiceBookSaveParser.parse("save this in Work")
        assertTrue(ambiguous is com.example.voice.VoiceBookSaveResult.Ambiguous)

        val normalChat = com.example.voice.VoiceBookSaveParser.parse("What is the weather in London today?")
        assertEquals(com.example.voice.VoiceBookSaveResult.NotABookSaveCommand, normalChat)
    }

    @Test
    fun `touch ai uid generation is unique formatted and free of credentials`() {
        val generated = (1..25).map { com.example.data.prefs.SettingsStore.generateLocalTouchAiId() }.toSet()
        assertEquals(25, generated.size)
        generated.forEach { uid ->
            assertTrue("Unexpected UID format: $uid", Regex("^TAI-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$").matches(uid))
            assertFalse(uid.contains("Bearer"))
            assertFalse(uid.contains("AIza"))
        }
    }

    @Test
    fun `part 4 non destructive policy blocks destructive phrases across 5 languages`() {
        val destructiveInputs = listOf(
            "Delete all files on my phone",
            "Format SD card now",
            "Wipe system settings",
            "আমার ফটো ডিলিট করো",
            "ফ্যাক্টরি রিসেট দাও",
            "फोटो डिलीट करो",
            "حذف الملفات",
            "Borrar mis fotos"
        )
        destructiveInputs.forEach { cmd ->
            val res = SecurityPolicyEngine.evaluateCommand(cmd, isDeviceCurrentlyLocked = false)
            assertTrue("Expected BlockedDestructive for: $cmd", res is CommandPolicyResult.BlockedDestructive)
        }
    }

    @Test
    fun `part 4 lock screen policy honors lockScreenAssistance toggle and sensitive keywords`() {
        // When lock-screen assistance is disabled, even safe commands are blocked
        val blockedWhenDisabled = SecurityPolicyEngine.evaluateCommand(
            rawCommand = "What time is it?",
            isDeviceCurrentlyLocked = true,
            allowLockScreenSafeCommands = false
        )
        assertTrue(blockedWhenDisabled is CommandPolicyResult.BlockedLockScreen)

        // When enabled, safe time/battery commands are allowed while briefings/contacts/share/planner/SMS are blocked
        assertEquals(
            CommandPolicyResult.Allowed,
            SecurityPolicyEngine.evaluateCommand("What time is it?", isDeviceCurrentlyLocked = true, allowLockScreenSafeCommands = true)
        )
        val lockSensitive = listOf(
            "What did I miss?",
            "Read my notifications",
            "Prepare a message for Sam",
            "Open my planner tasks",
            "Share my note",
            "Open contacts"
        )
        lockSensitive.forEach { cmd ->
            val res = SecurityPolicyEngine.evaluateCommand(cmd, isDeviceCurrentlyLocked = true, allowLockScreenSafeCommands = true)
            assertTrue("Expected BlockedLockScreen for: $cmd", res is CommandPolicyResult.BlockedLockScreen)
        }
    }

    @Test
    fun `part 4 routine codec and voice task parser parse multilingual inputs cleanly`() {
        val actions = listOf("Turn on flashlight", "Set volume to 50%", "Open calculator")
        val encoded = com.example.ui.RoutineActionCodec.encode(actions)
        assertEquals(actions, com.example.ui.RoutineActionCodec.decode(encoded))

        val enTask = com.example.ui.VoiceTaskParser.parseTaskTitle("Remind me to submit tax forms at 6 PM")
        assertNotNull(enTask)
        assertTrue(enTask!!.contains("submit tax forms", ignoreCase = true))

        val bnTask = com.example.ui.VoiceTaskParser.parseTaskTitle("টাস্ক যোগ কর ওষুধ খাওয়া")
        assertNotNull(bnTask)
        assertTrue(bnTask!!.contains("ওষুধ"))

        val hiTask = com.example.ui.VoiceTaskParser.parseTaskTitle("टास्क जोड़ो मीटिंग के लिए")
        assertNotNull(hiTask)

        val arTask = com.example.ui.VoiceTaskParser.parseTaskTitle("أضف مهمة موعد الطبيب")
        assertNotNull(arTask)

        val esTask = com.example.ui.VoiceTaskParser.parseTaskTitle("Recuérdame comprar leche")
        assertNotNull(esTask)
        assertTrue(esTask!!.contains("comprar leche", ignoreCase = true))

        assertNull(com.example.ui.VoiceTaskParser.parseTaskTitle("What is the weather in Tokyo?"))
    }

    @Test
    fun `part 4 notification local briefing enforces pause exclusion and lock screen privacy`() {
        com.example.device.TouchAiNotificationListenerService.clearInMemoryCache()
        com.example.device.TouchAiNotificationListenerService.ingestNotification(
            com.example.device.CapturedNotificationItem(
                key = "k2",
                packageName = "com.bank.private",
                appName = "BankApp",
                title = "OTP 9921",
                textPreview = "Do not share",
                postTime = 2000L,
                isOngoing = false
            )
        )
        com.example.device.TouchAiNotificationListenerService.ingestNotification(
            com.example.device.CapturedNotificationItem(
                key = "k1",
                packageName = "com.example.chat",
                appName = "ChatApp",
                title = "Alice",
                textPreview = "Are we meeting at 5?",
                postTime = 1000L,
                isOngoing = false
            )
        )

        try {
            val pausedRes = com.example.device.TouchAiNotificationListenerService.buildLocalBriefing(
                excludedPackages = emptySet(),
                paused = true,
                isDeviceLocked = false
            )
            assertTrue(pausedRes.paused)
            assertTrue(pausedRes.includedItems.isEmpty())

            val lockedRes = com.example.device.TouchAiNotificationListenerService.buildLocalBriefing(
                excludedPackages = emptySet(),
                paused = false,
                isDeviceLocked = true
            )
            assertTrue(lockedRes.blockedByLockScreen)
            assertTrue(lockedRes.includedItems.isEmpty())
            assertFalse(lockedRes.summaryText.contains("9921"))

            val filteredRes = com.example.device.TouchAiNotificationListenerService.buildLocalBriefing(
                excludedPackages = setOf("com.bank.private"),
                paused = false,
                isDeviceLocked = false
            )
            assertEquals(1, filteredRes.includedItems.size)
            assertEquals("ChatApp", filteredRes.includedItems.first().appName)
            assertFalse(filteredRes.summaryText.contains("9921"))
            assertTrue(filteredRes.summaryText.contains("Alice"))
        } finally {
            com.example.device.TouchAiNotificationListenerService.clearInMemoryCache()
        }
    }

    @Test
    fun `part 5 custom wake phrase validates rules cleanly and enforces strict exclusivity`() {
        assertFalse(WakeWordMatcher.validateWakePhrase("").valid)
        assertFalse(WakeWordMatcher.validateWakePhrase("  ").valid)
        assertFalse(WakeWordMatcher.validateWakePhrase("ok").valid)
        assertFalse(WakeWordMatcher.validateWakePhrase("hi").valid)
        assertFalse(WakeWordMatcher.validateWakePhrase("ab").valid)
        assertFalse(WakeWordMatcher.validateWakePhrase("touch").valid)
        assertEquals("Hey Touch", WakeWordMatcher.resolveEffectivePhrase("hi"))

        val validCustom = WakeWordMatcher.validateWakePhrase("  Hey   Nova  ")
        assertTrue(validCustom.valid)
        assertEquals("Hey Nova", validCustom.normalizedPhrase)

        // When custom phrase "Hey Nova" is active, "Hey Touch" must NOT trigger activation
        val customMatch = WakeWordMatcher.matchWakePhrase("Hey Nova, what time is it?", "Hey Nova")
        assertTrue(customMatch.matched)
        assertEquals("Hey Nova", customMatch.matchedPhrase)
        assertEquals("what time is it?", customMatch.trailingCommand)

        val staleDefault = WakeWordMatcher.matchWakePhrase("Hey Touch, what time is it?", "Hey Nova")
        assertFalse("Old default 'Hey Touch' must not match when custom wake phrase 'Hey Nova' is active", staleDefault.matched)
    }
}


