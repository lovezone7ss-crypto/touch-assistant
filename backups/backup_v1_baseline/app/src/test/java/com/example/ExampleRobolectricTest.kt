package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.automation.TouchAiAccessibilityService
import com.example.data.local.ConversationEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.local.TouchAiDatabase
import com.example.device.DeviceControlManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app metadata and brand name match Touch AI Assistant`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Touch AI Assistant", context.getString(R.string.app_name))
    }

    @Test
    fun `room database persists memories conversations and favorites locally`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TouchAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.touchAiDao()
            val memory = MemoryEntity(
                category = MemoryCategory.PREFERRED_NAME.name,
                title = "Name",
                content = "Arif"
            )
            dao.upsertMemory(memory)
            val savedMemories = dao.getMemoriesOnce()
            assertEquals(1, savedMemories.size)
            assertEquals("Arif", savedMemories.first().content)

            val conv = ConversationEntity(title = "Weather Check", languageCode = "en")
            dao.upsertConversation(conv)
            assertEquals("Weather Check", dao.getConversationById(conv.id)?.title)

            val fav = FavoriteEntity(
                kind = "COMMAND",
                title = "Battery",
                content = "Check battery status",
                commandAction = "Battery status"
            )
            dao.upsertFavorite(fav)
            dao.deleteMemoryById(memory.id)
            assertTrue(dao.getMemoriesOnce().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `accessibility automation state cancels immediately on touch or cancel call`() {
        TouchAiAccessibilityService.startGuidedAutomationPreview("Test step")
        assertTrue(TouchAiAccessibilityService.automationState.value.isAutomationRunning)

        TouchAiAccessibilityService.cancelAutomation("Cancelled immediately because user touched the screen.")
        assertFalse(TouchAiAccessibilityService.automationState.value.isAutomationRunning)
    }

    @Test
    fun `device control manager handles local offline utility commands`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dcm = DeviceControlManager(context)
        val timeRes = dcm.tryHandleLocalDeviceCommand("What time is it?") { false }
        assertTrue(timeRes.handled)
        assertTrue(timeRes.replyText.contains("Current time"))

        val batteryRes = dcm.tryHandleLocalDeviceCommand("battery status") { false }
        assertTrue(batteryRes.handled)
        assertTrue(batteryRes.replyText.contains("Battery level"))
    }

    @Test
    fun `home dashboard renders core actions navigation and language switching works`() {
        // Advance past the 850ms splash overlay and wait for it to disappear
        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("splash_overlay").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("home_ai_orb").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("home_ai_orb").assertIsDisplayed()
        composeRule.onNodeWithTag("home_greeting").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("action_voice_chat").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("action_quick_actions").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("action_search_online").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("action_more_tools").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_history").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_favorites").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").assertIsDisplayed()

        // Navigate to Settings -> Language Settings -> Switch to Bengali -> verify localized title
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_language").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_lang_bn").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithText("ভাষা সেটিংস").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("ভাষা সেটিংস").onFirst().assertIsDisplayed()

        // Switch to Arabic (RTL) and verify localized header
        composeRule.onNodeWithTag("app_lang_ar").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithText("إعدادات اللغة").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("إعدادات اللغة").onFirst().assertIsDisplayed()
    }
}
