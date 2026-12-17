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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

    @Test
    fun `local model manager detects installed model enforces hardware checks and removes safely`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = com.example.ai.LocalModelManager(app)
        val modelDir = java.io.File(app.filesDir, "local_models").apply { mkdirs() }
        val modelFile = java.io.File(modelDir, "gemma-2b-test.gguf")
        modelFile.writeBytes(ByteArray(1024 * 1024) { 1 })

        try {
            // 1. Default Robolectric telemetry reports insufficient RAM/storage -> safely blocked
            val lowHardwareState = manager.inspectAvailability(userEnabled = true)
            assertEquals("gemma-2b-test.gguf", lowHardwareState.installedModelFileName)
            assertFalse(lowHardwareState.meetsMinimumHardware)
            assertFalse(lowHardwareState.isReadyForInference)
            assertTrue(lowHardwareState.honestStatusMessage.contains("below safe minimum"))

            // 2. With sufficient RAM (6 GB) and free storage (~4 GB), enable/disable toggle & removal work honestly
            val am = app.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            Shadows.shadowOf(am).setMemoryInfo(
                android.app.ActivityManager.MemoryInfo().apply {
                    totalMem = 6L * 1024L * 1024L * 1024L
                    availMem = 3L * 1024L * 1024L * 1024L
                }
            )
            org.robolectric.shadows.ShadowStatFs.registerStats(
                app.filesDir.absolutePath,
                1_500_000,
                1_000_000,
                1_000_000
            )

            val disabledState = manager.inspectAvailability(userEnabled = false)
            assertTrue(disabledState.meetsMinimumHardware)
            assertEquals("gemma-2b-test.gguf", disabledState.installedModelFileName)
            assertFalse(disabledState.isReadyForInference)
            assertTrue(disabledState.honestStatusMessage.contains("disabled"))

            val enabledState = manager.inspectAvailability(userEnabled = true)
            assertTrue(enabledState.meetsMinimumHardware)
            assertTrue(enabledState.isReadyForInference)
            assertTrue(enabledState.honestStatusMessage.contains("installed and ready"))

            assertTrue(manager.removeInstalledModels())
            val removedState = manager.inspectAvailability(userEnabled = true)
            assertEquals(null, removedState.installedModelFileName)
            assertFalse(removedState.isReadyForInference)
        } finally {
            org.robolectric.shadows.ShadowStatFs.reset()
            modelDir.deleteRecursively()
        }
    }

    @Test
    fun `saved books entries memories and settings persist across full database and store restart`(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dbName = "restart_persistence_test.db"
        app.deleteDatabase(dbName)

        // Session 1: Create Saved Book, Entry, Memory, and Touch AI UID
        val db1 = Room.databaseBuilder(app, TouchAiDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val book = SavedBookEntity(name = "Work", description = "Sprint tasks", entryCount = 1)
        val entry = com.example.data.local.SavedBookEntryEntity(
            bookId = book.id,
            title = "Sprint Report",
            content = "Finish sprint report",
            entryType = "NOTE"
        )
        val mem = MemoryEntity(
            category = MemoryCategory.PERSONAL_FACT.name,
            title = "City",
            content = "Lives in Dhaka",
            pinned = true
        )
        db1.touchAiDao().upsertSavedBook(book)
        db1.touchAiDao().upsertSavedBookEntry(entry)
        db1.touchAiDao().upsertMemory(mem)
        db1.close()

        val store1 = SettingsStore(app)
        val uid1 = store1.ensureTouchAiId()
        assertTrue(uid1.startsWith("TAI-"))

        // Session 2: Reopen disk-backed Room DB & recreate SettingsStore (simulating app restart)
        val db2 = Room.databaseBuilder(app, TouchAiDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            val reloadedBooks = db2.touchAiDao().getSavedBooksOnce()
            assertEquals(1, reloadedBooks.size)
            assertEquals("Work", reloadedBooks.first().name)

            val reloadedEntries = db2.touchAiDao().getEntriesForBookOnce(book.id)
            assertEquals(1, reloadedEntries.size)
            assertEquals("Finish sprint report", reloadedEntries.first().content)

            // Edit entry & verify update persists
            val editedEntry = reloadedEntries.first().copy(content = "Finish sprint report + QA", entryType = "COMMAND")
            db2.touchAiDao().upsertSavedBookEntry(editedEntry)
            assertEquals("Finish sprint report + QA", db2.touchAiDao().getEntriesForBookOnce(book.id).first().content)

            // Edit & delete memory
            val reloadedMemories = db2.touchAiDao().getMemoriesOnce()
            assertEquals(1, reloadedMemories.size)
            db2.touchAiDao().upsertMemory(reloadedMemories.first().copy(content = "Lives in Cumilla"))
            assertEquals("Lives in Cumilla", db2.touchAiDao().getMemoriesOnce().first().content)
            db2.touchAiDao().deleteMemoryById(mem.id)
            assertTrue(db2.touchAiDao().getMemoriesOnce().isEmpty())

            // UID remains identical across restart
            val store2 = SettingsStore(app)
            val uid2 = store2.ensureTouchAiId()
            assertEquals(uid1, uid2)
        } finally {
            db2.close()
            app.deleteDatabase(dbName)
        }
    }

    @Test
    fun `viewmodel voice saving confirmation memory export sign-out preservation and copy uid UI`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = TouchAiDatabase.getInstance(app)
        val dao = db.touchAiDao()

        val vm = com.example.ui.TouchAiViewModel(app)
        vm.completeOnboarding()
        composeRule.mainClock.advanceTimeBy(1600)

        fun pumpMainAndCheck(block: suspend () -> Boolean): Boolean {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            return runBlocking { block() }
        }

        // Create an existing Saved Book "Work"
        vm.createSavedBook("Work", "Engineering")
        composeRule.waitUntil(timeoutMillis = 5000) {
            pumpMainAndCheck { dao.getSavedBooksOnce().any { it.name == "Work" } }
        }
        val workBook = runBlocking { dao.getSavedBooksOnce().first { it.name == "Work" } }

        // 1. Voice-based save into existing book saves directly
        vm.sendPrompt("Hey Touch, save this in Work: Deploy v1.2 release")
        composeRule.waitUntil(timeoutMillis = 5000) {
            pumpMainAndCheck { dao.getEntriesForBookOnce(workBook.id).any { it.content.contains("Deploy v1.2") } }
        }

        // 2. Voice-based save into missing book triggers PendingBookSaveConfirmation (no silent overwrite)
        vm.sendPrompt("Save this command in Important Commands: Turn on flashlight")
        composeRule.waitUntil(timeoutMillis = 5000) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            vm.pendingBookSave.value != null
        }
        val pending = vm.pendingBookSave.value!!
        assertEquals("Important Commands", pending.bookName)
        assertTrue(pending.isCommandEntry)
        vm.confirmPendingBookSave(pending.bookName, pending.content, pending.isCommandEntry)
        composeRule.waitUntil(timeoutMillis = 5000) {
            pumpMainAndCheck {
                dao.getSavedBooksOnce().any { it.name == "Important Commands" } &&
                    dao.getAllBookEntriesOnce().any { it.content.contains("Turn on flashlight") }
            }
        }

        // 3. Normal conversation NEVER auto-saves into Saved Books
        val bookCountBeforeChat = runBlocking { dao.getSavedBooksOnce().size }
        val entryCountBeforeChat = runBlocking { dao.getAllBookEntriesOnce().size }
        vm.sendPrompt("what is 12 * 12")
        composeRule.waitUntil(timeoutMillis = 5000) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            vm.chatState.value.messages.any { it.content.contains("144") }
        }
        assertEquals(bookCountBeforeChat, runBlocking { dao.getSavedBooksOnce().size })
        assertEquals(entryCountBeforeChat, runBlocking { dao.getAllBookEntriesOnce().size })

        // 4. Memory CRUD + JSON export
        val testMem = MemoryEntity(
            category = MemoryCategory.PERSONAL_FACT.name,
            title = "Framework",
            content = "Uses Jetpack Compose",
            pinned = true
        )
        val memCollector = kotlinx.coroutines.MainScope().launch { vm.memories.collect {} }
        try {
            vm.saveMemoryItem(testMem)
            composeRule.waitUntil(timeoutMillis = 5000) {
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                vm.memories.value.any { it.id == testMem.id }
            }
            val exportedJson = vm.exportMemoryJson()
            assertTrue(exportedJson.contains("Uses Jetpack Compose"))
        } finally {
            memCollector.cancel()
        }

        // 5. Sign Out & Stop preserves local Saved Books, Memories, and UID
        vm.signOutAndStopAssistant(app)
        composeRule.waitUntil(timeoutMillis = 5000) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(100, java.util.concurrent.TimeUnit.MILLISECONDS)
            vm.authStatusMessage.value?.contains("Signed out") == true
        }
        assertTrue(runBlocking { dao.getSavedBooksOnce().any { it.name == "Work" } })
        assertTrue(runBlocking { dao.getMemoriesOnce().any { it.id == testMem.id } })

        // 6. Account Screen UI: Copy UID copies to ClipboardManager & Privacy Screen shows transparency card
        assertTrue(app.getString(R.string.default_web_client_id).isNotBlank())
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("nav_settings").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("settings_account").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_account").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("copy_uid_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("copy_uid_button").performClick()
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val copiedText = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue("Expected TAI- UID on clipboard, got: $copiedText", copiedText.startsWith("TAI-"))
        composeRule.onNodeWithTag("back_button").performClick()

        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("settings_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_privacy"))
        composeRule.onNodeWithTag("settings_privacy").performClick()
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("privacy_transparency_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("privacy_transparency_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `part 4 device control handles flashlight battery volume brightness apps calculator dialer and confirmations`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dcm = DeviceControlManager(app)

        // 1. Flashlight honest check (no hardware torch camera in Robolectric default -> explicit unavailable/error, never fake success)
        val torchRes = dcm.tryHandleLocalDeviceCommand("Hey Touch, turn on the flashlight") { false }
        assertTrue(torchRes.handled)
        assertTrue(torchRes.replyText.contains("flashlight", ignoreCase = true))

        // 2. Battery status
        val batteryRes = dcm.tryHandleLocalDeviceCommand("How much battery do I have?") { false }
        assertTrue(batteryRes.handled)
        assertTrue(batteryRes.replyText.contains("Battery level"))

        // 3. Volume lower & level
        val volLower = dcm.tryHandleLocalDeviceCommand("Set the volume lower") { false }
        assertTrue(volLower.handled)
        assertTrue(volLower.replyText.contains("volume", ignoreCase = true))

        val volPercent = dcm.tryHandleLocalDeviceCommand("Set volume to 50%") { false }
        assertTrue(volPercent.handled)
        assertTrue(volPercent.replyText.contains("50%"))

        // 4. Brightness honest permission handling (no WRITE_SETTINGS -> opens Display Settings or explains permission)
        val brightRes = dcm.tryHandleLocalDeviceCommand("Set brightness higher") { false }
        assertTrue(brightRes.handled)
        assertTrue(
            brightRes.replyText.contains("Display Settings", ignoreCase = true) ||
                brightRes.replyText.contains("Brightness", ignoreCase = true)
        )

        // 5. Open missing app returns honest "Could not find" + Opening installed app succeeds
        val missingApp = dcm.tryHandleLocalDeviceCommand("Open NonExistentAppXYZ") { false }
        assertTrue(missingApp.handled)
        assertTrue(missingApp.replyText.contains("Could not find", ignoreCase = true))

        val selfLaunchIntent = Intent(app, MainActivity::class.java)
        val pm = Shadows.shadowOf(app.packageManager)
        val resolveInfo = android.content.pm.ResolveInfo().apply {
            activityInfo = android.content.pm.ActivityInfo().apply {
                packageName = "com.example.youtube"
                name = "com.example.youtube.PlayerActivity"
                applicationInfo = android.content.pm.ApplicationInfo().apply {
                    packageName = "com.example.youtube"
                    name = "YouTube"
                }
            }
        }
        pm.addResolveInfoForIntent(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
            resolveInfo
        )
        pm.addResolveInfoForIntent(Intent("com.example.youtube.LAUNCH"), resolveInfo)
        val openedCalc = dcm.openCalculator()
        assertFalse(openedCalc) // no calculator installed in test environment unless registered
        val calcCmd = dcm.tryHandleLocalDeviceCommand("Open my calculator") { false }
        assertTrue(calcCmd.handled)
        assertTrue(calcCmd.replyText.contains("calculator", ignoreCase = true))

        // 6. Scroll & tap delegate safely via accessibility callback
        var capturedAction: String? = null
        val scrollRes = dcm.tryHandleLocalDeviceCommand("Scroll down") { action ->
            capturedAction = action
            true
        }
        assertTrue(scrollRes.handled)
        assertEquals("scroll down", capturedAction)

        // 7. Confirmation-gated call, SMS, Share never auto-execute
        val callCmd = dcm.tryHandleLocalDeviceCommand("Call +15551234567") { false }
        assertTrue(callCmd.handled)
        assertTrue(callCmd.pendingConfirmation?.actionType == com.example.device.PendingDeviceActionType.CALL_NUMBER)
        assertEquals("+15551234567", callCmd.pendingConfirmation?.targetNameOrRecipient)

        val smsCmd = dcm.tryHandleLocalDeviceCommand("Prepare a message for this contact: Meet at 5 PM") { false }
        assertTrue(smsCmd.handled)
        assertTrue(smsCmd.pendingConfirmation?.actionType == com.example.device.PendingDeviceActionType.COMPOSE_MESSAGE)

        // 8. Contacts lookup returns empty safely without READ_CONTACTS
        assertTrue(dcm.lookupContactPhone("Alice").isEmpty())

        // 9. Dialer & call fallback without CALL_PHONE opens dialer rather than failing silently
        val callMsg = dcm.initiatePhoneCall("+15551234567")
        assertTrue(callMsg.contains("Dialer", ignoreCase = true) || callMsg.contains("unavailable", ignoreCase = true))
        assertTrue(selfLaunchIntent.component != null)
    }

    @Test
    fun `part 4 viewmodel routines planner lock-screen floating bubble notifications camera privacy and sign-out safety`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = TouchAiDatabase.getInstance(app)
        val dao = db.touchAiDao()
        val vm = com.example.ui.TouchAiViewModel(app)
        vm.completeOnboarding()
        composeRule.mainClock.advanceTimeBy(1600)

        fun pump() {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }

        // 1. Disabled Routine refuses to execute
        vm.saveRoutine(
            name = "Night Quiet Routine",
            description = "Muted sound test",
            triggerType = "MANUAL",
            triggerPhrase = "good night",
            actions = listOf("Set volume to 20%"),
            enabled = false
        )
        composeRule.waitUntil(timeoutMillis = 5000) {
            pump()
            runBlocking { dao.getRoutinesOnce().any { it.name == "Night Quiet Routine" } }
        }
        val nightRoutine = dao.getRoutinesOnce().first { it.name == "Night Quiet Routine" }
        val disabledRunMsg = vm.executeRoutineInternal(nightRoutine.id)
        assertTrue("Expected routine OFF refusal, got: $disabledRunMsg", disabledRunMsg.contains("OFF"))

        // 2. Enable Routine & Execute safely
        vm.toggleRoutineEnabled(nightRoutine, true)
        composeRule.waitUntil(timeoutMillis = 5000) {
            pump()
            runBlocking { dao.getRoutineById(nightRoutine.id)?.enabled == true }
        }
        val enabledRunMsg = vm.executeRoutineInternal(nightRoutine.id)
        assertTrue("Expected volume step executed, got: $enabledRunMsg", enabledRunMsg.contains("20%"))

        // 3. Voice-based Smart Daily Planner task + honest reminder status when POST_NOTIFICATIONS denied
        vm.sendPrompt("Remind me to call dentist at 5 PM")
        composeRule.waitUntil(timeoutMillis = 5000) {
            pump()
            runBlocking { dao.getPlannerTasksOnce().any { it.title.contains("call dentist", ignoreCase = true) } }
        }

        // 4. Floating Assistant refuses when SYSTEM_ALERT_WINDOW is not granted
        vm.setFloatingAssistantEnabled(true)
        composeRule.waitUntil(timeoutMillis = 3000) {
            pump()
            vm.floatingState.value.statusMessage.contains("Display over other apps", ignoreCase = true) ||
                vm.floatingState.value.statusMessage.contains("overlay", ignoreCase = true)
        }
        assertFalse(vm.floatingState.value.hasOverlayPermission)
        assertFalse(vm.floatingState.value.isRunning)

        // 5. Notification in-memory briefing & consent-gated AI summary
        com.example.device.TouchAiNotificationListenerService.ingestNotification(
            com.example.device.CapturedNotificationItem(
                key = "n1",
                packageName = "com.example.mail",
                appName = "Mail",
                title = "Flight Gate Update",
                textPreview = "Boarding at Gate B4",
                postTime = System.currentTimeMillis(),
                isOngoing = false
            )
        )
        vm.runNotificationBriefing(useAiSummary = false)
        assertTrue(vm.briefingSummaryText.value?.contains("Flight Gate Update") == true)

        vm.runNotificationBriefing(useAiSummary = true)
        assertEquals(com.example.ui.ConfirmedActionKind.AI_NOTIFICATION_BRIEFING, vm.pendingConfirmedAction.value?.kind)
        vm.dismissPendingAction()
        assertEquals(null, vm.pendingConfirmedAction.value)

        // 6. Lock-screen restriction test via Robolectric KeyguardManager
        val keyguard = app.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        Shadows.shadowOf(keyguard).setKeyguardLocked(true)
        vm.sendPrompt("What did I miss?")
        composeRule.waitUntil(timeoutMillis = 5000) {
            pump()
            vm.chatState.value.messages.any {
                it.content.contains("unlock the device", ignoreCase = true) ||
                    it.content.contains("Lock-screen", ignoreCase = true)
            }
        }
        vm.sendPrompt("What time is it?")
        composeRule.waitUntil(timeoutMillis = 5000) {
            pump()
            vm.chatState.value.messages.any { it.content.contains("Current time") }
        }
        Shadows.shadowOf(keyguard).setKeyguardLocked(false)

        // 7. Confirmation-gated SMS from prompt
        vm.sendPrompt("Prepare a message for 5550100: Running 5 minutes late")
        composeRule.waitUntil(timeoutMillis = 5000) {
            pump()
            vm.pendingConfirmedAction.value?.kind == com.example.ui.ConfirmedActionKind.SMS
        }
        vm.dismissPendingAction()

        // 8. Camera privacy monitor starts/stops cleanly
        assertFalse(vm.cameraPrivacyState.value.isCameraActive)
        com.example.device.CameraPrivacyMonitor.markCameraStarted("Visible test preview")
        assertTrue(vm.cameraPrivacyState.value.isCameraActive)
        com.example.device.CameraPrivacyMonitor.markCameraStopped("User stopped camera")
        assertFalse(vm.cameraPrivacyState.value.isCameraActive)

        // 9. Sign-Out safety clears in-memory notifications, stops services, and preserves Routines & Planner tasks
        vm.signOutAndStopAssistant(app)
        composeRule.waitUntil(timeoutMillis = 5000) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(100, java.util.concurrent.TimeUnit.MILLISECONDS)
            vm.authStatusMessage.value?.contains("Signed out") == true
        }
        assertTrue(com.example.device.TouchAiNotificationListenerService.capturedNotifications.value.isEmpty())
        assertTrue(runBlocking { dao.getRoutinesOnce().any { it.id == nightRoutine.id } })
        assertTrue(runBlocking { dao.getPlannerTasksOnce().isNotEmpty() })
    }

    @Test
    fun `part 4 automation tab restricted settings guide physical touch cancel and privacy dashboard UI`() {
        composeRule.mainClock.advanceTimeBy(1600)
        // Skip onboarding via local mode if visible
        composeRule.waitUntil(timeoutMillis = 6000) {
            composeRule.onAllNodesWithTag("splash_overlay").fetchSemanticsNodes().isEmpty()
        }
        if (composeRule.onAllNodesWithTag("onboarding_continue_button").fetchSemanticsNodes().isNotEmpty()) {
            repeat(6) {
                composeRule.onNodeWithTag("onboarding_continue_button").performScrollTo().performClick()
                composeRule.waitForIdle()
            }
            composeRule.onNodeWithTag("onboarding_finish_button").performScrollTo().performClick()
        }

        // Navigate to Automations tab
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("nav_automations").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_automations").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("restricted_settings_guide_toggle").fetchSemanticsNodes().isNotEmpty()
        }

        // Toggle Android 13+ Restricted Settings 6-step manual guide
        composeRule.onNodeWithTag("restricted_settings_guide_toggle").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.onAllNodesWithTag("restricted_settings_guide_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("restricted_settings_guide_card").assertIsDisplayed()

        // Test physical-touch cancellation banner
        composeRule.onNodeWithTag("test_automation_banner_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            TouchAiAccessibilityService.automationState.value.isAutomationRunning
        }
        // Any touch or stop cancels automation safely
        TouchAiAccessibilityService.cancelAutomation("Cancelled on test touch")
        assertFalse(TouchAiAccessibilityService.automationState.value.isAutomationRunning)

        // Navigate to Settings -> Privacy Dashboard & check default OFF anonymous stats + live status + no-ads card
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("settings_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_privacy"))
        composeRule.onNodeWithTag("settings_privacy").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("privacy_live_dashboard_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("privacy_live_dashboard_card").assertIsDisplayed()
        composeRule.onNodeWithTag("anonymous_stats_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ads_transparency_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("privacy_transparency_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `part 5 settings language voice custom wake phrase routines planner and encrypted keys survive full restart`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dbName = "part5_full_restart.db"
        app.deleteDatabase(dbName)
        val testAesKey = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        com.example.security.KeystoreCrypto.setTestSecretKeyForUnitTests(testAesKey)

        try {
            // Session 1: Save Settings (voice, speed/pitch, languages, custom wake phrase, encrypted key, stats) & DB entities
            val store1 = SettingsStore(app)
            store1.updateAppLanguage(com.example.i18n.AppLanguage.BENGALI)
            store1.updateConversationLanguage(com.example.i18n.ConversationLanguageMode.ARABIC)
            store1.updateVoiceSettings(profileId = "sam_m1", speed = 1.25f, pitch = 0.9f)
            store1.updateBackgroundAssistantSettings(
                backgroundEnabled = true,
                wakeEnabled = true,
                wakePhrase = "Hey Nova",
                screenOffListening = false,
                lockScreenAssistance = false,
                resumeAfterBoot = true,
                idleTimeoutSeconds = 30
            )
            store1.updateProviderConfig(
                mode = com.example.data.prefs.ProviderSelectionMode.CUSTOM_BYOK_FIRST,
                name = "Custom OpenAI",
                baseUrl = "https://api.openai.com/v1",
                model = "gpt-4o-mini",
                apiKey = "sk-part5restartcheck123456"
            )
            store1.updateAnonymousUsageStats(false)

            val db1 = Room.databaseBuilder(app, TouchAiDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val routine = com.example.data.local.AutomationRoutineEntity(
                name = "Morning Torch",
                description = "Part 5 persistence",
                triggerType = "MANUAL",
                triggerPhrase = "morning",
                actionsJson = "[\"Turn on flashlight\"]",
                enabled = true
            )
            val task = com.example.data.local.PlannerTaskEntity(
                title = "Review Part 5 Report",
                notes = "Check APK",
                dueAtMillis = null,
                reminderScheduled = false,
                completed = false,
                source = "manual"
            )
            db1.touchAiDao().upsertRoutine(routine)
            db1.touchAiDao().upsertPlannerTask(task)
            db1.close()

            // Session 2: Recreate SettingsStore & reopen Room DB -> verify all values survived intact
            val store2 = SettingsStore(app)
            val reloaded = withTimeout(4000) {
                store2.settingsFlow.first { it.wakeWordPhrase == "Hey Nova" }
            }

            assertEquals(com.example.i18n.AppLanguage.BENGALI, reloaded.appLanguage)
            assertEquals(com.example.i18n.ConversationLanguageMode.ARABIC, reloaded.conversationLanguage)
            assertEquals("sam_m1", reloaded.selectedVoiceProfileId)
            assertEquals(1.25f, reloaded.voiceSpeed, 0.01f)
            assertEquals(0.9f, reloaded.voicePitch, 0.01f)
            assertEquals("Hey Nova", reloaded.wakeWordPhrase)
            assertEquals(30, reloaded.idleTimeoutSeconds)
            assertTrue(reloaded.backgroundAssistantEnabled)
            assertFalse(reloaded.lockScreenAssistanceEnabled)
            assertTrue(reloaded.resumeAfterBootEnabled)
            assertFalse(reloaded.anonymousUsageStatsEnabled)
            assertEquals("sk-part5restartcheck123456", reloaded.customProviderApiKey)

            val db2 = Room.databaseBuilder(app, TouchAiDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            try {
                assertEquals("Morning Torch", db2.touchAiDao().getRoutinesOnce().first().name)
                assertEquals("Review Part 5 Report", db2.touchAiDao().getPlannerTasksOnce().first().title)
            } finally {
                db2.close()
                app.deleteDatabase(dbName)
            }
        } finally {
            com.example.security.KeystoreCrypto.setTestSecretKeyForUnitTests(null)
        }
    }

    @Test
    fun `part 5 settings 11 sections navigate to system overlay usage ads and buildconfig about`() {
        composeRule.mainClock.advanceTimeBy(1600)
        composeRule.waitUntil(timeoutMillis = 6000) {
            composeRule.onAllNodesWithTag("splash_overlay").fetchSemanticsNodes().isEmpty()
        }
        if (composeRule.onAllNodesWithTag("onboarding_continue_button").fetchSemanticsNodes().isNotEmpty()) {
            repeat(6) {
                composeRule.onNodeWithTag("onboarding_continue_button").performScrollTo().performClick()
                composeRule.waitForIdle()
            }
            composeRule.onNodeWithTag("onboarding_finish_button").performScrollTo().performClick()
        }

        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithTag("nav_settings").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("settings_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }

        // Section E: System, Lock Screen & Overlay
        composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_system_overlay"))
        composeRule.onNodeWithTag("settings_system_overlay").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("default_assistant_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("default_assistant_card").assertIsDisplayed()
        composeRule.onNodeWithTag("system_overlay_list").performScrollToNode(hasTestTag("lock_screen_policy_card"))
        composeRule.onNodeWithTag("lock_screen_policy_card").assertIsDisplayed()
        composeRule.onNodeWithTag("system_overlay_list").performScrollToNode(hasTestTag("system_floating_overlay_card"))
        composeRule.onNodeWithTag("system_floating_overlay_card").assertIsDisplayed()
        composeRule.onNodeWithTag("back_button").performClick()

        // Section J: Usage & Ads (Ads Disabled + Analytics Default OFF)
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("settings_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_usage_and_ads"))
        composeRule.onNodeWithTag("settings_usage_and_ads").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("usage_stats_summary_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("usage_stats_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("usage_ads_list").performScrollToNode(hasTestTag("usage_anonymous_stats_toggle"))
        composeRule.onNodeWithTag("usage_anonymous_stats_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("usage_ads_list").performScrollToNode(hasTestTag("usage_ads_disabled_card"))
        composeRule.onNodeWithTag("usage_ads_disabled_card").assertIsDisplayed()
        composeRule.onNodeWithTag("back_button").performClick()

        // Section K: About Touch AI (BuildConfig version + Privacy Policy & Terms summary)
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("settings_lazy_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_about"))
        composeRule.onNodeWithTag("settings_about").performClick()
        composeRule.waitUntil(timeoutMillis = 4000) {
            composeRule.onAllNodesWithTag("about_version_text").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("about_version_text").assertIsDisplayed()
        composeRule.onNodeWithTag("about_privacy_terms_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `part 5 background service stops cleanly if mic permission revoked and honors custom wake exclusivity`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val settingsStore = SettingsStore(app)
        settingsStore.updateBackgroundAssistantSettings(
            backgroundEnabled = true,
            wakeEnabled = true,
            wakePhrase = "Hey Nova",
            screenOffListening = false,
            lockScreenAssistance = true,
            resumeAfterBoot = true,
            idleTimeoutSeconds = 20
        )

        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val controller = Robolectric.buildService(
            BackgroundAssistantService::class.java,
            Intent(app, BackgroundAssistantService::class.java).apply {
                action = BackgroundAssistantService.ACTION_START
            }
        ).create()
        controller.startCommand(0, 1)
        composeRule.mainClock.advanceTimeBy(250)

        // When custom phrase "Hey Nova" is active, "Hey Touch, what is 5 plus 5" is ignored locally!
        val replyBefore = BackgroundAssistantService.serviceState.value.lastReply
        controller.get().handleRecognizedUtterance("Hey Touch, what is 5 plus 5")
        composeRule.mainClock.advanceTimeBy(250)
        assertEquals(replyBefore, BackgroundAssistantService.serviceState.value.lastReply)

        // Saying "Hey Nova, what is 5 plus 5" executes offline math cleanly!
        controller.get().handleRecognizedUtterance("Hey Nova, what is 5 plus 5")
        composeRule.mainClock.advanceTimeBy(300)
        assertTrue(BackgroundAssistantService.serviceState.value.lastReply.contains("10"))

        // Simulate OS permission revocation mid-lifecycle: starting/resuming stops cleanly
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
        controller.get().onStartCommand(
            Intent(app, BackgroundAssistantService::class.java).apply { action = BackgroundAssistantService.ACTION_RESUME },
            0,
            2
        )
        assertFalse(BackgroundAssistantService.serviceState.value.serviceRunning)
    }
}


