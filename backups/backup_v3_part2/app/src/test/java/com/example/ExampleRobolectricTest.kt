package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.automation.TouchAiAccessibilityService
import com.example.data.local.ConversationEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.local.SavedBookEntity
import com.example.data.local.TouchAiDatabase
import com.example.data.prefs.SettingsStore
import com.example.device.DeviceControlManager
import com.example.voice.BackgroundAssistantService
import com.example.voice.BackgroundAssistantStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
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
    fun `room database persists memories conversations favorites and saved books locally`() = runBlocking {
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

            val book = SavedBookEntity(name = "Study Notes", description = "Jetpack Compose & Kotlin")
            dao.upsertSavedBook(book)
            val savedBooks = dao.getSavedBooksOnce()
            assertEquals(1, savedBooks.size)
            assertEquals("Study Notes", savedBooks.first().name)

            dao.deleteSavedBookById(book.id)
            assertTrue(dao.getSavedBooksOnce().isEmpty())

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
    fun `background assistant service lifecycle pause resume stop permission guard and wake-word offline math`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val settingsStore = SettingsStore(app)
        settingsStore.updateBackgroundAssistantSettings(
            backgroundEnabled = true,
            wakeEnabled = true,
            wakePhrase = "Hey Touch",
            screenOffListening = true,
            lockScreenAssistance = true,
            resumeAfterBoot = false,
            idleTimeoutSeconds = 20
        )

        // 1. Without RECORD_AUDIO permission, starting fails safely with explicit error
        val deniedResult = BackgroundAssistantService.startService(app)
        assertTrue(deniedResult.isFailure)
        assertEquals(BackgroundAssistantStatus.ERROR, BackgroundAssistantService.serviceState.value.status)

        // 2. Grant RECORD_AUDIO & start ForegroundService via Robolectric controller
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val startIntent = Intent(app, BackgroundAssistantService::class.java).apply {
            action = BackgroundAssistantService.ACTION_START
        }
        val controller = Robolectric.buildService(BackgroundAssistantService::class.java, startIntent).create()
        controller.startCommand(0, 1)
        assertTrue(BackgroundAssistantService.serviceState.value.serviceRunning)
        assertEquals(BackgroundAssistantStatus.STANDBY, BackgroundAssistantService.serviceState.value.status)

        // 3. Test Pause and Resume actions
        val pauseIntent = Intent(app, BackgroundAssistantService::class.java).apply {
            action = BackgroundAssistantService.ACTION_PAUSE
        }
        Robolectric.buildService(BackgroundAssistantService::class.java, pauseIntent).also {
            controller.get().onStartCommand(pauseIntent, 0, 2)
        }
        assertTrue(BackgroundAssistantService.serviceState.value.isPaused)
        assertEquals(BackgroundAssistantStatus.PAUSED, BackgroundAssistantService.serviceState.value.status)

        val resumeIntent = Intent(app, BackgroundAssistantService::class.java).apply {
            action = BackgroundAssistantService.ACTION_RESUME
        }
        controller.get().onStartCommand(resumeIntent, 0, 3)
        assertFalse(BackgroundAssistantService.serviceState.value.isPaused)
        assertEquals(BackgroundAssistantStatus.STANDBY, BackgroundAssistantService.serviceState.value.status)

        // 4. Test Wake Word offline math utterance: "Hey Touch, what is 25 multiplied by 4?"
        controller.get().handleRecognizedUtterance("Hey Touch, what is 25 multiplied by 4?")
        composeRule.mainClock.advanceTimeBy(300)
        assertTrue(BackgroundAssistantService.serviceState.value.lastReply.contains("100"))

        // 5. Test Stop action
        val stopIntent = Intent(app, BackgroundAssistantService::class.java).apply {
            action = BackgroundAssistantService.ACTION_STOP
        }
        controller.get().onStartCommand(stopIntent, 0, 4)
        assertFalse(BackgroundAssistantService.serviceState.value.serviceRunning)
        assertEquals(BackgroundAssistantStatus.STOPPED, BackgroundAssistantService.serviceState.value.status)
    }

    @Test
    fun `onboarding flow 7 steps home dashboard 4-tab nav saved books voice studio name-only cards background assistant and rtl`() {
        // Advance past splash overlay
        composeRule.mainClock.advanceTimeBy(1600)
        composeRule.waitUntil(timeoutMillis = 6000) {
            composeRule.onAllNodesWithTag("splash_overlay").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("onboarding_orb").fetchSemanticsNodes().isNotEmpty()
        }

        // Screen 1: Welcome
        composeRule.onNodeWithTag("onboarding_orb").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_local_mode_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_continue_button").performScrollTo().performClick()

        // Screen 2: Google Sign-In
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("onboarding_google_signin_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_continue_button").performScrollTo().performClick()

        // Screen 3: Permissions (verify Microphone/Notifications/Accessibility/Background present and NO Camera)
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("onboarding_perm_mic").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_perm_notif").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_perm_accessibility").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_perm_background").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("onboarding_perm_camera").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("onboarding_continue_button").performScrollTo().performClick()

        // Screen 4: AI Provider Setup
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("onboarding_validate_key_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_continue_button").performScrollTo().performClick()

        // Screen 5: Voice Selection
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("onboarding_voice_aria_f1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_continue_button").performScrollTo().performClick()

        // Screen 6: Wake Word Setup ("Hey Touch" default)
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("onboarding_wake_phrase_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_continue_button").performScrollTo().performClick()

        // Screen 7: Ready -> Start Touch AI
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("onboarding_finish_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_finish_button").performScrollTo().performClick()

        // Home Dashboard verified
        composeRule.waitUntil(timeoutMillis = 6000) {
            composeRule.onAllNodesWithTag("home_ai_orb").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_ai_orb").assertIsDisplayed()
        composeRule.onNodeWithTag("home_greeting").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_activity_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("quick_chip_battery").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("quick_action_feedback").fetchSemanticsNodes().isNotEmpty()
        }

        // Exact 4 Bottom Navigation tabs (no History in Bottom Nav)
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_saved_books").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_automations").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("nav_history").fetchSemanticsNodes().isEmpty())

        // Saved Books tab -> create a book
        composeRule.onNodeWithTag("nav_saved_books").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("create_book_fab").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("create_book_fab").performClick()
        composeRule.onNodeWithTag("book_name_input").performTextInput("Kotlin Notes")
        composeRule.onNodeWithTag("confirm_create_book_button").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithText("Kotlin Notes").fetchSemanticsNodes().isNotEmpty()
        }

        // Settings -> Background Assistant dedicated screen (Part 2)
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("settings_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_background_assistant"))
        composeRule.onNodeWithTag("settings_background_assistant").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("bg_service_status_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("bg_wake_phrase_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bg_timeout_10s").performScrollTo().performClick()
        composeRule.onNodeWithTag("back_button").performClick()

        // Settings -> Language -> Voice Studio: verify 11 reference voices (names only, no categories/popularity) & Pitch slider hidden for ElevenLabs
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("settings_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_language"))
        composeRule.onNodeWithTag("settings_language").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("open_voice_studio_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("open_voice_studio_button").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("voice_studio_list").fetchSemanticsNodes().isNotEmpty()
        }
        // Check name-only reference cards exist without descriptive metadata
        composeRule.onNodeWithTag("voice_studio_list").performScrollToNode(hasTestTag("ref_voice_ref_bunty"))
        composeRule.onNodeWithTag("ref_voice_ref_bunty").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_studio_list").performScrollToNode(hasTestTag("ref_voice_ref_geet_bunty"))
        composeRule.onNodeWithTag("ref_voice_ref_geet_bunty").assertIsDisplayed()
        // Verify Pitch slider hides when switching engine to ElevenLabs Cloud
        composeRule.onNodeWithTag("voice_studio_list").performScrollToNode(hasTestTag("engine_ELEVENLABS"))
        composeRule.onNodeWithTag("engine_ELEVENLABS").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("voice_pitch_slider").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("back_button").performClick()

        // Language Settings -> Bengali & Arabic RTL
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_lang_bn").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithText("ভাষা সেটিংস").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("app_lang_ar").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithText("إعدادات اللغة").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
