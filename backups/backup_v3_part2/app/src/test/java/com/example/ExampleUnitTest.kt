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
}
