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
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
            "Turn on flashlight"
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
    fun `offline local engine computes math and reads local memories`() = runTest {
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
}
