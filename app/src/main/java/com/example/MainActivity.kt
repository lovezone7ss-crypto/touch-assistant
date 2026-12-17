package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assistant
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.automation.TouchAiAccessibilityService
import com.example.data.cloud.attemptSilentGoogleSignIn
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.security.configureAppCheck
import com.example.ui.TouchAiViewModel
import com.example.ui.components.BottomNavTab
import com.example.ui.components.TouchAiBottomNavBar
import com.example.ui.components.TouchAiOrb
import com.example.ui.navigation.Routes
import com.example.ui.screens.AboutTouchAiScreen
import com.example.ui.screens.AccountAndTouchIdScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AiProviderManagerScreen
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.screens.AutomationSettingsScreen
import com.example.ui.screens.BackgroundAssistantScreen
import com.example.ui.screens.CameraTaskAssistantScreen
import com.example.ui.screens.DailyPlannerScreen
import com.example.ui.screens.DeviceControlScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LanguageSettingsScreen
import com.example.ui.screens.MemoryCenterScreen
import com.example.ui.screens.MoreToolsHubScreen
import com.example.ui.screens.NotificationBriefingScreen
import com.example.ui.screens.NotificationsSettingsScreen
import com.example.ui.screens.OnboardingWizardScreen
import com.example.ui.screens.PermissionCenterScreen
import com.example.ui.screens.PersonalizationScreen
import com.example.ui.screens.PrivacySettingsScreen
import com.example.ui.screens.QuickActionsScreen
import com.example.ui.screens.SavedBooksScreen
import com.example.ui.screens.SearchOnlineScreen
import com.example.ui.screens.SecurityCenterScreen
import com.example.ui.screens.SettingsHubScreen
import com.example.ui.screens.SplashScreenOverlay
import com.example.ui.screens.SystemLockAndOverlayScreen
import com.example.ui.screens.UsageAndAdsScreen
import com.example.ui.screens.VoiceChatScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BottomNavBg
import com.example.ui.theme.CosmicBlack
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ProGold
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.TouchAiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var resumeBackgroundFromBoot by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure Firebase App Check first before any Firebase.ai / Firestore usage.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra("resume_background_assistant", false) == true) {
            resumeBackgroundFromBoot = true
            intent.removeExtra("resume_background_assistant")
        }

        setContent {
            val vm: TouchAiViewModel = viewModel(
                factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
            )
            TouchAiApp(
                vm = vm,
                resumeFromBootPending = resumeBackgroundFromBoot,
                onConsumeResumeFromBoot = { resumeBackgroundFromBoot = false }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("resume_background_assistant", false)) {
            resumeBackgroundFromBoot = true
            intent.removeExtra("resume_background_assistant")
        }
    }
}

private data class DrawerMenuItem(
    val label: String,
    val route: String,
    val icon: ImageVector
)

@Composable
fun TouchAiApp(
    vm: TouchAiViewModel,
    resumeFromBootPending: Boolean = false,
    onConsumeResumeFromBoot: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val settings by vm.settings.collectAsStateWithLifecycle()
    val isSettingsLoaded by vm.isSettingsLoaded.collectAsStateWithLifecycle()
    val strings by vm.strings.collectAsStateWithLifecycle()
    val orbState by vm.orbState.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val chatState by vm.chatState.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val onboardingKeyState by vm.onboardingKeyState.collectAsStateWithLifecycle()
    val telemetry by vm.telemetry.collectAsStateWithLifecycle()
    val installedApps by vm.installedApps.collectAsStateWithLifecycle()
    val automationState by vm.automationState.collectAsStateWithLifecycle()
    val isDeviceLocked by vm.isDeviceLocked.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val savedBooks by vm.savedBooks.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val authStatusMessage by vm.authStatusMessage.collectAsStateWithLifecycle()
    val isAuthBusy by vm.isAuthBusy.collectAsStateWithLifecycle()
    val idleRemainingSec by vm.voiceIdleRemainingSec.collectAsStateWithLifecycle()
    val providerTestStatus by vm.providerTestStatus.collectAsStateWithLifecycle()
    val validatingProviderId by vm.validatingProviderId.collectAsStateWithLifecycle()
    val providerHealthMap by vm.providerHealthMap.collectAsStateWithLifecycle()
    val localModelAvailability by vm.localModelAvailability.collectAsStateWithLifecycle()
    val pendingBookSave by vm.pendingBookSave.collectAsStateWithLifecycle()
    val pendingConfirmedAction by vm.pendingConfirmedAction.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val plannerTasks by vm.plannerTasks.collectAsStateWithLifecycle()
    val routineStatusBanner by vm.routineStatusBanner.collectAsStateWithLifecycle()
    val plannerStatusBanner by vm.plannerStatusBanner.collectAsStateWithLifecycle()
    val floatingState by vm.floatingState.collectAsStateWithLifecycle()
    val cameraPrivacyState by vm.cameraPrivacyState.collectAsStateWithLifecycle()
    val capturedNotifications by vm.capturedNotifications.collectAsStateWithLifecycle()
    val notificationListenerConnected by vm.notificationListenerConnected.collectAsStateWithLifecycle()
    val briefingSummaryText by vm.briefingSummaryText.collectAsStateWithLifecycle()
    val bgServiceState by vm.backgroundServiceState.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(true) }
    var homePromptDraft by remember { mutableStateOf("") }
    var homeQuickFeedback by remember { mutableStateOf<String?>(null) }
    var showProInfoDialog by remember { mutableStateOf(false) }

    val homeMicLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            navController.navigate(Routes.VOICE)
            vm.startVoiceTurn(autoLoop = true)
        } else {
            navController.navigate(Routes.PERMISSIONS)
        }
    }

    LaunchedEffect(Unit) {
        delay(850)
        showSplash = false
        try {
            val cm = CredentialManager.create(context)
            attemptSilentGoogleSignIn(context, cm, scope) { }
        } catch (_: Exception) {
            // Silent sign-in is optional; Local-Only Mode remains active.
        }
    }

    LaunchedEffect(isSettingsLoaded, resumeFromBootPending) {
        if (isSettingsLoaded && resumeFromBootPending) {
            vm.resumeBackgroundAssistantAfterBootIfAllowed()
            onConsumeResumeFromBoot()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME

    fun navigateToTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToSubScreen(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    val primaryRoutes = setOf(
        Routes.HOME,
        Routes.SAVED_BOOKS,
        Routes.AUTOMATION,
        Routes.SETTINGS
    )

    val showPrimaryNav = currentRoute in primaryRoutes

    val selectedTab = when (currentRoute) {
        Routes.SAVED_BOOKS -> BottomNavTab.SAVED_BOOKS
        Routes.AUTOMATION -> BottomNavTab.AUTOMATIONS
        Routes.SETTINGS -> BottomNavTab.SETTINGS
        else -> BottomNavTab.HOME
    }

    val layoutDir = if (settings.appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val isOperationActive = chatState.isGenerating ||
        chatState.isSearchingWeb ||
        voiceState.isListening ||
        voiceState.isSpeaking ||
        automationState.isAutomationRunning

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        TouchAiTheme {
            val drawerItems = listOf(
                DrawerMenuItem(strings.navHome, Routes.HOME, Icons.Default.Home),
                DrawerMenuItem(strings.navSavedBooks, Routes.SAVED_BOOKS, Icons.AutoMirrored.Filled.MenuBook),
                DrawerMenuItem(strings.navAutomations, Routes.AUTOMATION, Icons.Default.Bolt),
                DrawerMenuItem(strings.aiChatTitle, Routes.CHAT, Icons.Default.AutoAwesome),
                DrawerMenuItem(strings.voiceChat, Routes.VOICE, Icons.Default.Mic),
                DrawerMenuItem(strings.quickActions, Routes.QUICK_ACTIONS, Icons.Default.Bolt),
                DrawerMenuItem(strings.searchOnline, Routes.SEARCH, Icons.Default.Search),
                DrawerMenuItem(strings.moreTools, Routes.TOOLS, Icons.Default.GridView),
                DrawerMenuItem(strings.aiProvidersTitle, Routes.PROVIDERS, Icons.Default.SmartToy),
                DrawerMenuItem(strings.memoryCenterTitle, Routes.MEMORY, Icons.Default.Memory),
                DrawerMenuItem(strings.personalizationTitle, Routes.PERSONALIZATION, Icons.Default.Palette),
                DrawerMenuItem(strings.voiceStudioTitle, Routes.VOICE_STUDIO, Icons.Default.RecordVoiceOver),
                DrawerMenuItem(strings.backgroundAssistantTitle, Routes.BACKGROUND_ASSISTANT, Icons.Default.Bolt),
                DrawerMenuItem(strings.languageSettingsTitle, Routes.LANGUAGE, Icons.Default.Language),
                DrawerMenuItem(strings.deviceControlTitle, Routes.DEVICE_CONTROL, Icons.Default.PhoneAndroid),
                DrawerMenuItem("Smart Daily Planner", Routes.PLANNER, Icons.Default.EventNote),
                DrawerMenuItem("Notification Briefing", Routes.NOTIFICATION_BRIEFING, Icons.Default.NotificationsActive),
                DrawerMenuItem(strings.securityCenterTitle, Routes.SECURITY, Icons.Default.Security),
                DrawerMenuItem(strings.permissionCenterTitle, Routes.PERMISSIONS, Icons.Default.VerifiedUser),
                DrawerMenuItem(strings.notificationsSettingsTitle, Routes.NOTIFICATIONS, Icons.Default.Notifications),
                DrawerMenuItem(strings.appearanceSettingsTitle, Routes.APPEARANCE, Icons.Default.Palette),
                DrawerMenuItem("System & Overlay", Routes.SYSTEM_OVERLAY, Icons.Default.Assistant),
                DrawerMenuItem(strings.cameraTaskPrompt, Routes.CAMERA_TASK, Icons.Default.CameraAlt),
                DrawerMenuItem(strings.navHistory, Routes.HISTORY, Icons.Default.History),
                DrawerMenuItem(strings.navFavorites, Routes.FAVORITES, Icons.Default.Star),
                DrawerMenuItem(strings.accountTitle, Routes.ACCOUNT, Icons.Default.AccountCircle),
                DrawerMenuItem(strings.privacySettingsTitle, Routes.PRIVACY, Icons.Default.PrivacyTip),
                DrawerMenuItem("Usage & Ads", Routes.USAGE_AND_ADS, Icons.Default.Analytics),
                DrawerMenuItem(strings.navSettings, Routes.SETTINGS, Icons.Default.Settings),
                DrawerMenuItem(strings.aboutTitle, Routes.ABOUT, Icons.Default.Info)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CosmicBlack)
                    // Global physical touch-to-cancel safety interception while automation is active
                    .pointerInput(automationState.isAutomationRunning) {
                        if (automationState.isAutomationRunning) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.changes.any { it.pressed }) {
                                        TouchAiAccessibilityService.cancelAutomation(
                                            "Cancelled immediately because user touched the screen."
                                        )
                                        break
                                    }
                                }
                            }
                        }
                    }
            ) {
                if (isSettingsLoaded && !settings.onboardingCompleted) {
                    OnboardingWizardScreen(
                        strings = strings,
                        settings = settings,
                        currentUser = currentUser,
                        isAuthBusy = isAuthBusy,
                        authStatusMessage = authStatusMessage,
                        voiceState = voiceState,
                        keyValidationState = onboardingKeyState,
                        deviceManager = vm.deviceManager,
                        onSelectAppLanguage = { vm.setAppLanguage(it) },
                        onSignInClick = { vm.signInWithGoogle(context) },
                        onValidateApiKey = { key, baseUrl -> vm.validateOnboardingApiKey(key, baseUrl) },
                        onSaveCustomProvider = { mode, name, baseUrl, model, key ->
                            vm.updateProviderConfig(mode, name, baseUrl, model, key)
                        },
                        onSelectVoice = { id, spd, ptch -> vm.updateVoiceSettings(id, spd, ptch) },
                        onPreviewVoice = { id, spd, ptch ->
                            val loc = vm.voiceEngine.resolveLocale(settings.conversationLanguage, settings.appLanguage)
                            vm.voiceEngine.speak(
                                text = "Hello ${settings.preferredName}, this is Touch AI Assistant.",
                                profileId = id,
                                speed = spd,
                                pitch = ptch,
                                locale = loc
                            )
                        },
                        onSaveWakeWord = { enabled, phrase, timeout ->
                            vm.updateWakeAndTimeout(enabled, phrase, timeout)
                        },
                        onCompleteOnboarding = {
                            vm.resetOnboardingApiKeyStatus()
                            vm.completeOnboarding()
                        }
                    )
                } else {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = SurfaceCardTop,
                                drawerContentColor = TextWhite
                            ) {
                                Column(
                                    modifier = Modifier
                                        .statusBarsPadding()
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = 12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                    ) {
                                        TouchAiOrb(state = orbState, size = 44.dp)
                                        Column {
                                            Text(
                                                text = "${strings.appTitlePrefix} ${strings.appTitleSuffix}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextWhite
                                            )
                                            Text(
                                                text = currentUser?.email ?: settings.touchAiId,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanGlow
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                                    drawerItems.forEach { item ->
                                        NavigationDrawerItem(
                                            label = { Text(item.label) },
                                            selected = currentRoute == item.route,
                                            onClick = {
                                                scope.launch { drawerState.close() }
                                                if (item.route in primaryRoutes) {
                                                    navigateToTopLevel(item.route)
                                                } else {
                                                    navigateToSubScreen(item.route)
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            colors = NavigationDrawerItemDefaults.colors(
                                                selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                                                selectedIconColor = CyanGlow,
                                                selectedTextColor = TextWhite,
                                                unselectedIconColor = TextMuted,
                                                unselectedTextColor = TextWhite
                                            ),
                                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                        )
                                    }
                                }
                            }
                        }
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isExpandedScreen = maxWidth >= 840.dp

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (isExpandedScreen && showPrimaryNav) {
                                    NavigationRail(
                                        containerColor = BottomNavBg,
                                        contentColor = TextWhite,
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        Spacer(Modifier.height(16.dp))
                                        NavigationRailItem(
                                            selected = selectedTab == BottomNavTab.HOME,
                                            onClick = { navigateToTopLevel(Routes.HOME) },
                                            icon = { Icon(Icons.Default.Home, contentDescription = strings.navHome) },
                                            label = { Text(strings.navHome) }
                                        )
                                        NavigationRailItem(
                                            selected = selectedTab == BottomNavTab.SAVED_BOOKS,
                                            onClick = { navigateToTopLevel(Routes.SAVED_BOOKS) },
                                            icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = strings.navSavedBooks) },
                                            label = { Text(strings.navSavedBooks) }
                                        )
                                        NavigationRailItem(
                                            selected = selectedTab == BottomNavTab.AUTOMATIONS,
                                            onClick = { navigateToTopLevel(Routes.AUTOMATION) },
                                            icon = { Icon(Icons.Default.Bolt, contentDescription = strings.navAutomations) },
                                            label = { Text(strings.navAutomations) }
                                        )
                                        NavigationRailItem(
                                            selected = selectedTab == BottomNavTab.SETTINGS,
                                            onClick = { navigateToTopLevel(Routes.SETTINGS) },
                                            icon = { Icon(Icons.Default.Settings, contentDescription = strings.navSettings) },
                                            label = { Text(strings.navSettings) }
                                        )
                                    }
                                }

                                Scaffold(
                                    containerColor = Color.Transparent,
                                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                    bottomBar = {
                                        if (!isExpandedScreen && showPrimaryNav) {
                                            TouchAiBottomNavBar(
                                                selectedTab = selectedTab,
                                                strings = strings,
                                                onSelectTab = { tab ->
                                                    when (tab) {
                                                        BottomNavTab.HOME -> navigateToTopLevel(Routes.HOME)
                                                        BottomNavTab.SAVED_BOOKS -> navigateToTopLevel(Routes.SAVED_BOOKS)
                                                        BottomNavTab.AUTOMATIONS -> navigateToTopLevel(Routes.AUTOMATION)
                                                        BottomNavTab.SETTINGS -> navigateToTopLevel(Routes.SETTINGS)
                                                    }
                                                }
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { innerPadding ->
                                    NavHost(
                                        navController = navController,
                                        startDestination = Routes.HOME,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                    ) {
                                        composable(Routes.HOME) {
                                            HomeDashboardScreen(
                                                strings = strings,
                                                settings = settings,
                                                orbState = orbState,
                                                audioRms = voiceState.rmsLevel,
                                                telemetry = telemetry,
                                                automationState = automationState,
                                                isDeviceLocked = isDeviceLocked,
                                                isSignedIn = currentUser != null,
                                                isOperationActive = isOperationActive,
                                                recentConversation = conversations.firstOrNull(),
                                                quickActionFeedback = homeQuickFeedback,
                                                promptDraft = homePromptDraft,
                                                onPromptChange = { homePromptDraft = it },
                                                onSendPrompt = {
                                                    val p = homePromptDraft.trim()
                                                    if (p.isNotBlank()) {
                                                        homePromptDraft = ""
                                                        vm.sendPrompt(p, useWebSearch = false, speakReply = false)
                                                        navigateToSubScreen(Routes.CHAT)
                                                    }
                                                },
                                                onMicClick = {
                                                    val granted = ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.RECORD_AUDIO
                                                    ) == PackageManager.PERMISSION_GRANTED
                                                    if (granted) {
                                                        navigateToSubScreen(Routes.VOICE)
                                                        vm.startVoiceTurn(autoLoop = true)
                                                    } else {
                                                        homeMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    }
                                                },
                                                onStopOperation = {
                                                    vm.cancelActiveAiTask()
                                                    TouchAiAccessibilityService.cancelAutomation("Stopped from Home")
                                                    homeQuickFeedback = "Stopped active operation."
                                                },
                                                onMenuClick = { scope.launch { drawerState.open() } },
                                                onAccountClick = { navigateToSubScreen(Routes.ACCOUNT) },
                                                onProClick = { showProInfoDialog = true },
                                                onNavigate = { route -> navigateToSubScreen(route) },
                                                onStopAutomation = {
                                                    TouchAiAccessibilityService.cancelAutomation("Stopped from Home banner")
                                                },
                                                onQuickTorch = {
                                                    val res = vm.deviceManager.setFlashlight(!telemetry.flashlightOn)
                                                    vm.refreshDeviceState()
                                                    homeQuickFeedback = res.fold(
                                                        onSuccess = { if (it) "Flashlight turned ON." else "Flashlight turned OFF." },
                                                        onFailure = { it.localizedMessage ?: "Flashlight unavailable on this device." }
                                                    )
                                                },
                                                onQuickBattery = {
                                                    vm.refreshDeviceState()
                                                    val t = vm.telemetry.value
                                                    homeQuickFeedback = "Battery: ${t.batteryPercent}% (${if (t.isCharging) "Charging" else "On Battery"}, ${t.batteryTempC}°C)"
                                                },
                                                onQuickTime = {
                                                    homeQuickFeedback = vm.deviceManager.currentDateTimeSummary()
                                                },
                                                onQuickCalculator = {
                                                    val opened = vm.deviceManager.openCalculator()
                                                    if (!opened) homeQuickFeedback = "Calculator app not found on this device."
                                                },
                                                onQuickPauseStop = {
                                                    vm.deviceManager.dispatchMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                                                    vm.cancelActiveAiTask()
                                                    homeQuickFeedback = "Media play/pause toggled."
                                                },
                                                onCustomShortcutClick = {
                                                    when (settings.customShortcutType) {
                                                        "CAMERA" -> navigateToSubScreen(Routes.CAMERA_TASK)
                                                        "SEARCH" -> navigateToSubScreen(Routes.SEARCH)
                                                        "VOICE" -> navigateToSubScreen(Routes.VOICE)
                                                        else -> {
                                                            if (!vm.deviceManager.openDialer()) {
                                                                homeQuickFeedback = "Dialer unavailable on this device."
                                                            }
                                                        }
                                                    }
                                                }
                                            )
                                        }

                                        composable(Routes.SAVED_BOOKS) {
                                            SavedBooksScreen(
                                                strings = strings,
                                                books = savedBooks,
                                                observeBookEntries = { bookId -> vm.observeBookEntries(bookId) },
                                                onCreateBook = { name, desc -> vm.createSavedBook(name, desc) },
                                                onUpdateBook = { book, name, desc -> vm.updateSavedBook(book, name, desc) },
                                                onDeleteBook = { vm.deleteSavedBook(it) },
                                                onSaveEntry = { bookId, title, content, entryType, existingId ->
                                                    vm.saveEntryToBook(bookId, title, content, entryType, existingId)
                                                },
                                                onDeleteEntry = { bookId, entryId -> vm.deleteBookEntry(bookId, entryId) },
                                                onRunSavedCommand = { cmd ->
                                                    vm.sendPrompt(cmd)
                                                    navigateToSubScreen(Routes.CHAT)
                                                },
                                                onOpenMemoryCenter = { navigateToSubScreen(Routes.MEMORY) }
                                            )
                                        }

                                        composable(Routes.CHAT) {
                                            AiChatScreen(
                                                strings = strings,
                                                chatState = chatState,
                                                voiceState = voiceState,
                                                settings = settings,
                                                isOnline = telemetry.isOnline,
                                                onBack = { navController.popBackStack() },
                                                onNewChat = { vm.startNewConversation() },
                                                onSend = { prompt, webSearch, bmp ->
                                                    vm.sendPrompt(prompt, useWebSearch = webSearch, speakReply = false, attachedImage = bmp)
                                                },
                                                onCancelTask = { vm.cancelActiveAiTask() },
                                                onStartVoiceInput = { vm.startVoiceTurn(autoLoop = false) },
                                                onStopVoiceInput = { vm.stopVoiceTurn() },
                                                onSpeakReply = { vm.speakText(it) },
                                                onToggleFavorite = { vm.toggleMessageFavorite(it) },
                                                onSaveToMemory = { text ->
                                                    vm.saveMemoryItem(
                                                        MemoryEntity(
                                                            category = MemoryCategory.PERSONAL_FACT.name,
                                                            title = text.split(" ").take(4).joinToString(" ").take(48),
                                                            content = text,
                                                            pinned = true,
                                                            source = "user"
                                                        )
                                                    )
                                                },
                                                onOpenCameraTask = { navigateToSubScreen(Routes.CAMERA_TASK) },
                                                pendingBookSave = pendingBookSave,
                                                onConfirmPendingBookSave = { book, content, isCmd ->
                                                    vm.confirmPendingBookSave(book, content, isCmd)
                                                },
                                                onDismissPendingBookSave = { vm.dismissPendingBookSave() },
                                                pendingConfirmedAction = pendingConfirmedAction,
                                                onConfirmSensitiveAction = { recipient, payload ->
                                                    vm.confirmPendingAction(recipient, payload)
                                                },
                                                onDismissSensitiveAction = { vm.dismissPendingAction() }
                                            )
                                        }

                                        composable(Routes.VOICE) {
                                            VoiceChatScreen(
                                                strings = strings,
                                                settings = settings,
                                                orbState = orbState,
                                                voiceState = voiceState,
                                                chatState = chatState,
                                                idleRemainingSec = idleRemainingSec,
                                                onBack = {
                                                    vm.stopVoiceTurn()
                                                    navController.popBackStack()
                                                },
                                                onStartListening = { vm.startVoiceTurn(autoLoop = true) },
                                                onInterruptAndListen = { vm.interruptAndStartVoiceTurn() },
                                                onStopAll = { vm.cancelActiveAiTask() },
                                                onOpenVoiceStudio = { navigateToSubScreen(Routes.VOICE_STUDIO) },
                                                pendingBookSave = pendingBookSave,
                                                onConfirmPendingBookSave = { book, content, isCmd ->
                                                    vm.confirmPendingBookSave(book, content, isCmd)
                                                },
                                                onDismissPendingBookSave = { vm.dismissPendingBookSave() },
                                                pendingConfirmedAction = pendingConfirmedAction,
                                                onConfirmSensitiveAction = { recipient, payload ->
                                                    vm.confirmPendingAction(recipient, payload)
                                                },
                                                onDismissSensitiveAction = { vm.dismissPendingAction() }
                                            )
                                        }

                                        composable(Routes.QUICK_ACTIONS) {
                                            QuickActionsScreen(
                                                strings = strings,
                                                telemetry = telemetry,
                                                onBack = { navController.popBackStack() },
                                                onToggleFlashlight = {
                                                    vm.deviceManager.setFlashlight(!telemetry.flashlightOn)
                                                    vm.refreshDeviceState()
                                                },
                                                onVolumeUp = {
                                                    vm.deviceManager.adjustMediaVolume(2)
                                                    vm.refreshDeviceState()
                                                },
                                                onVolumeDown = {
                                                    vm.deviceManager.adjustMediaVolume(-2)
                                                    vm.refreshDeviceState()
                                                },
                                                onOpenCalculator = { vm.deviceManager.openCalculator() },
                                                onOpenDialer = { vm.deviceManager.openDialer() },
                                                onToggleMedia = { vm.deviceManager.dispatchMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                                                onOpenCameraTask = { navigateToSubScreen(Routes.CAMERA_TASK) },
                                                onRunPrompt = { p ->
                                                    vm.sendPrompt(p)
                                                    navigateToSubScreen(Routes.CHAT)
                                                }
                                            )
                                        }

                                        composable(Routes.SEARCH) {
                                            SearchOnlineScreen(
                                                strings = strings,
                                                searchState = searchState,
                                                isOnline = telemetry.isOnline,
                                                onBack = { navController.popBackStack() },
                                                onSearch = { q -> vm.runOnlineSearch(q, alsoSummarize = true) }
                                            )
                                        }

                                        composable(Routes.TOOLS) {
                                            MoreToolsHubScreen(
                                                strings = strings,
                                                onBack = { navController.popBackStack() },
                                                onNavigate = { route -> navigateToSubScreen(route) }
                                            )
                                        }

                                        composable(Routes.PROVIDERS) {
                                            AiProviderManagerScreen(
                                                strings = strings,
                                                settings = settings,
                                                isOnline = telemetry.isOnline,
                                                providerTestStatus = providerTestStatus,
                                                validatingProviderId = validatingProviderId,
                                                providerHealthMap = providerHealthMap,
                                                localModelAvailability = localModelAvailability,
                                                onBack = { navController.popBackStack() },
                                                onUpdateRoutingFlags = { mode, fallback, costAware, localEnabled ->
                                                    vm.updateProviderRoutingFlags(mode, fallback, costAware, localEnabled)
                                                },
                                                onAddCustomProvider = { name, kind, baseUrl, modelId, apiKey ->
                                                    vm.addCustomProvider(name, kind, baseUrl, modelId, apiKey)
                                                },
                                                onUpdateProviderDetails = { id, name, baseUrl, modelId, apiKey ->
                                                    vm.updateProviderDetails(id, name, baseUrl, modelId, apiKey)
                                                },
                                                onValidateProvider = { id -> vm.validateProvider(id) },
                                                onSetDefaultProvider = { id -> vm.setDefaultProvider(id) },
                                                onToggleProviderEnabled = { id, enabled -> vm.toggleProviderEnabled(id, enabled) },
                                                onMoveProviderPriority = { id, moveUp -> vm.moveProviderPriority(id, moveUp) },
                                                onRemoveCredentials = { id -> vm.removeProviderCredentials(id) },
                                                onDeleteCustomProvider = { id -> vm.deleteCustomProvider(id) },
                                                onRemoveLocalModel = { vm.removeLocalModel() },
                                                onOpenOnlineSearch = { navigateToSubScreen(Routes.SEARCH) }
                                            )
                                        }

                                        composable(Routes.MEMORY) {
                                            MemoryCenterScreen(
                                                strings = strings,
                                                memories = memories,
                                                isSignedIn = currentUser != null,
                                                exportJsonProvider = { vm.exportMemoryJson() },
                                                onBack = { navController.popBackStack() },
                                                onSaveMemory = { vm.saveMemoryItem(it) },
                                                onDeleteMemory = { vm.deleteMemoryItem(it) },
                                                onClearAllMemories = { vm.clearAllMemories() },
                                                onOpenSavedBooks = { navigateToTopLevel(Routes.SAVED_BOOKS) }
                                            )
                                        }

                                        composable(Routes.PERSONALIZATION) {
                                            PersonalizationScreen(
                                                strings = strings,
                                                settings = settings,
                                                onBack = { navController.popBackStack() },
                                                onSave = { name, nick, mode, style, custom, roleplay ->
                                                    vm.updatePersonalization(name, nick, mode, style, custom, roleplay)
                                                }
                                            )
                                        }

                                        composable(Routes.VOICE_STUDIO) {
                                            VoiceStudioScreen(
                                                strings = strings,
                                                settings = settings,
                                                voiceState = voiceState,
                                                onBack = { navController.popBackStack() },
                                                onSelectEngineType = { vm.selectVoiceEngineType(it) },
                                                onUpdateVoice = { id, spd, ptch ->
                                                    vm.updateVoiceSettings(id, spd, ptch)
                                                },
                                                onPreviewVoice = { id, spd, ptch ->
                                                    val loc = vm.voiceEngine.resolveLocale(settings.conversationLanguage, settings.appLanguage)
                                                    vm.voiceEngine.speakWithSettings(
                                                        text = "Hello ${settings.preferredName}, this is Touch AI Assistant speaking.",
                                                        settings = settings.copy(selectedVoiceProfileId = id, voiceSpeed = spd, voicePitch = ptch),
                                                        locale = loc
                                                    )
                                                },
                                                onStopSpeaking = { vm.voiceEngine.stopSpeaking() },
                                                onValidateElevenLabsKey = { vm.validateAndSaveElevenLabsKey(it) },
                                                onSaveReferenceVoiceId = { pid, vid -> vm.saveReferenceVoiceId(pid, vid) },
                                                onToggleLanguageFallback = { vm.toggleVoiceLanguageFallback(it) },
                                                onTestLanguagePronunciation = { vm.testLanguagePronunciation(it) },
                                                onStartEnrollment = { vm.startOwnerVoiceEnrollment() },
                                                onStopEnrollment = { vm.voiceEngine.stopOwnerVoiceEnrollment() },
                                                onClearEnrollment = { vm.clearOwnerVoiceEnrollment() }
                                            )
                                        }

                                        composable(Routes.BACKGROUND_ASSISTANT) {
                                            BackgroundAssistantScreen(
                                                strings = strings,
                                                settings = settings,
                                                bgServiceState = bgServiceState,
                                                selectedVoiceDisplayName = vm.resolveSelectedVoiceDisplayName(),
                                                deviceManager = vm.deviceManager,
                                                onBack = { navController.popBackStack() },
                                                onSaveConfig = { bg, wake, phrase, screenOff, lockAssist, boot, timeout ->
                                                    vm.updateBackgroundAssistantSettings(
                                                        bg, wake, phrase, screenOff, lockAssist, boot, timeout
                                                    )
                                                },
                                                onSelectConversationLanguage = { vm.setConversationLanguage(it) },
                                                onOpenVoiceStudio = { navigateToSubScreen(Routes.VOICE_STUDIO) },
                                                onStartOrRestartService = { vm.startOrRestartBackgroundAssistant() },
                                                onTogglePauseService = { vm.togglePauseBackgroundAssistant() },
                                                onStopAssistantService = { vm.stopBackgroundAssistant() }
                                            )
                                        }

                                        composable(Routes.LANGUAGE) {
                                            LanguageSettingsScreen(
                                                strings = strings,
                                                settings = settings,
                                                onBack = { navController.popBackStack() },
                                                onSelectAppLanguage = { vm.setAppLanguage(it) },
                                                onSelectConversationLanguage = { vm.setConversationLanguage(it) },
                                                onOpenVoiceStudio = { navigateToSubScreen(Routes.VOICE_STUDIO) },
                                                onOpenPersonalization = { navigateToSubScreen(Routes.PERSONALIZATION) }
                                            )
                                        }

                                        composable(Routes.SECURITY) {
                                            SecurityCenterScreen(
                                                strings = strings,
                                                isDeviceLocked = isDeviceLocked,
                                                auditLogs = auditLogs,
                                                onBack = { navController.popBackStack() },
                                                onClearAuditLogs = { vm.clearAuditLogs() },
                                                onAuditEvent = { type, detail, blocked ->
                                                    vm.recordAuditLog(type, detail, blocked)
                                                }
                                            )
                                        }

                                        composable(Routes.PERMISSIONS) {
                                            PermissionCenterScreen(
                                                strings = strings,
                                                deviceManager = vm.deviceManager,
                                                onBack = { navController.popBackStack() }
                                            )
                                        }

                                        composable(Routes.DEVICE_CONTROL) {
                                            DeviceControlScreen(
                                                strings = strings,
                                                settings = settings,
                                                telemetry = telemetry,
                                                floatingState = floatingState,
                                                installedApps = installedApps,
                                                deviceManager = vm.deviceManager,
                                                onBack = { navController.popBackStack() },
                                                onRefresh = { vm.refreshDeviceState() },
                                                onToggleFloatingBubble = { enabled -> vm.setFloatingAssistantEnabled(enabled) },
                                                onRequestConfirmedAction = { action ->
                                                    vm.requestSensitiveConfirmation(action)
                                                    navigateToSubScreen(Routes.CHAT)
                                                },
                                                onOpenVoice = { navigateToSubScreen(Routes.VOICE) },
                                                onOpenQuickActions = { navigateToSubScreen(Routes.QUICK_ACTIONS) }
                                            )
                                        }

                                        composable(Routes.AUTOMATION) {
                                            AutomationSettingsScreen(
                                                strings = strings,
                                                settings = settings,
                                                automationState = automationState,
                                                routines = routines,
                                                plannerTasks = plannerTasks,
                                                routineStatusBanner = routineStatusBanner,
                                                plannerStatusBanner = plannerStatusBanner,
                                                deviceManager = vm.deviceManager,
                                                onBack = null,
                                                onSaveWakeAndTimeout = { enabled, phrase, sec ->
                                                    vm.updateWakeAndTimeout(enabled, phrase, sec)
                                                },
                                                onSaveContextConsent = { consent ->
                                                    vm.updatePrivacyAndSecurity(
                                                        privacyFilter = settings.privacyFilterEnabled,
                                                        cloudSync = settings.cloudSyncEnabled,
                                                        biometricGate = settings.biometricSensitiveGate,
                                                        automationConsent = consent
                                                    )
                                                },
                                                onSaveRoutine = { id, name, desc, triggerType, phrase, actions, enabled ->
                                                    vm.saveRoutine(id, name, desc, triggerType, phrase, actions, enabled)
                                                },
                                                onToggleRoutineEnabled = { routine, enabled ->
                                                    vm.toggleRoutineEnabled(routine, enabled)
                                                },
                                                onRunRoutine = { routineId ->
                                                    vm.runRoutineNow(routineId)
                                                },
                                                onDeleteRoutine = { routineId ->
                                                    vm.deleteRoutine(routineId)
                                                },
                                                onSavePlannerTask = { id, title, notes, dueMillis, enableReminder ->
                                                    vm.savePlannerTask(id, title, notes, dueMillis, enableReminder, source = "manual")
                                                },
                                                onToggleTaskCompleted = { task ->
                                                    vm.togglePlannerTaskCompleted(task)
                                                },
                                                onDeleteTask = { taskId ->
                                                    vm.deletePlannerTask(taskId)
                                                },
                                                onOpenPlannerScreen = { navigateToSubScreen(Routes.PLANNER) }
                                            )
                                        }

                                        composable(Routes.HISTORY) {
                                            HistoryScreen(
                                                strings = strings,
                                                conversations = conversations,
                                                onOpenConversation = { convId ->
                                                    vm.openConversation(convId)
                                                    navigateToSubScreen(Routes.CHAT)
                                                },
                                                onDeleteConversation = { vm.deleteConversation(it) },
                                                onBack = { navController.popBackStack() },
                                                saveConversationArchive = settings.saveConversationArchive,
                                                onToggleSaveArchive = { vm.setSaveConversationArchive(it) },
                                                onClearAllConversations = { vm.clearAllConversations() }
                                            )
                                        }

                                        composable(Routes.FAVORITES) {
                                            FavoritesScreen(
                                                strings = strings,
                                                favorites = favorites,
                                                onRunCommand = { cmd ->
                                                    vm.sendPrompt(cmd)
                                                    navigateToSubScreen(Routes.CHAT)
                                                },
                                                onAddCommand = { title, cmd ->
                                                    vm.saveFavoriteCommand(title, cmd)
                                                },
                                                onDeleteFavorite = { vm.deleteFavorite(it) }
                                            )
                                        }

                                        composable(Routes.SETTINGS) {
                                            SettingsHubScreen(
                                                strings = strings,
                                                settings = settings,
                                                currentUser = currentUser,
                                                onNavigate = { route ->
                                                    if (route in primaryRoutes) {
                                                        navigateToTopLevel(route)
                                                    } else {
                                                        navigateToSubScreen(route)
                                                    }
                                                },
                                                onRelaunchOnboarding = { vm.relaunchOnboarding() }
                                            )
                                        }

                                        composable(Routes.NOTIFICATIONS) {
                                            NotificationsSettingsScreen(
                                                strings = strings,
                                                settings = settings,
                                                deviceManager = vm.deviceManager,
                                                onBack = { navController.popBackStack() },
                                                onUpdateNotifications = { vm.updateNotificationSettings(it) },
                                                onOpenNotificationBriefing = { navigateToSubScreen(Routes.NOTIFICATION_BRIEFING) }
                                            )
                                        }

                                        composable(Routes.NOTIFICATION_BRIEFING) {
                                            NotificationBriefingScreen(
                                                strings = strings,
                                                settings = settings,
                                                isDeviceLocked = isDeviceLocked,
                                                listenerConnected = notificationListenerConnected,
                                                capturedNotifications = capturedNotifications,
                                                briefingSummaryText = briefingSummaryText,
                                                deviceManager = vm.deviceManager,
                                                onBack = { navController.popBackStack() },
                                                onUpdateBriefingSettings = { enabled, paused, excluded ->
                                                    vm.updateNotificationBriefingSettings(enabled, paused, excluded)
                                                },
                                                onRunLocalBriefing = { vm.runNotificationBriefing(useAiSummary = false) },
                                                onRunAiBriefing = { vm.runNotificationBriefing(useAiSummary = true) },
                                                onClearCache = { vm.clearCapturedNotifications() },
                                                pendingConfirmedAction = pendingConfirmedAction,
                                                onConfirmSensitiveAction = { recipient, payload ->
                                                    vm.confirmPendingAction(recipient, payload)
                                                },
                                                onDismissSensitiveAction = { vm.dismissPendingAction() }
                                            )
                                        }

                                        composable(Routes.PLANNER) {
                                            DailyPlannerScreen(
                                                strings = strings,
                                                tasks = plannerTasks,
                                                statusBanner = plannerStatusBanner,
                                                onBack = { navController.popBackStack() },
                                                onSaveTask = { id, title, notes, dueMillis, enableReminder ->
                                                    vm.savePlannerTask(id, title, notes, dueMillis, enableReminder, source = "manual")
                                                },
                                                onToggleTaskCompleted = { task -> vm.togglePlannerTaskCompleted(task) },
                                                onDeleteTask = { taskId -> vm.deletePlannerTask(taskId) }
                                            )
                                        }

                                        composable(Routes.APPEARANCE) {
                                            AppearanceSettingsScreen(
                                                strings = strings,
                                                settings = settings,
                                                onBack = { navController.popBackStack() },
                                                onUpdateAppearance = { motion, compact ->
                                                    vm.updateAppearanceSettings(motion, compact)
                                                },
                                                onSelectShortcut = { vm.updateCustomShortcut(it) },
                                                onOpenLanguageSettings = { navigateToSubScreen(Routes.LANGUAGE) }
                                            )
                                        }

                                        composable(Routes.SYSTEM_OVERLAY) {
                                            SystemLockAndOverlayScreen(
                                                strings = strings,
                                                settings = settings,
                                                floatingState = floatingState,
                                                isCellularCallActive = telemetry.isCellularCallActive,
                                                deviceManager = vm.deviceManager,
                                                onBack = { navController.popBackStack() },
                                                onToggleLockScreenAssistance = { vm.setLockScreenAssistanceEnabled(it) },
                                                onToggleFloatingBubble = { vm.setFloatingAssistantEnabled(it) },
                                                onOpenAutomation = { navigateToTopLevel(Routes.AUTOMATION) }
                                            )
                                        }

                                        composable(Routes.USAGE_AND_ADS) {
                                            UsageAndAdsScreen(
                                                strings = strings,
                                                settings = settings,
                                                conversationCount = conversations.size,
                                                memoryCount = memories.size,
                                                savedBookCount = savedBooks.size,
                                                routineCount = routines.size,
                                                plannerTaskCount = plannerTasks.size,
                                                onBack = { navController.popBackStack() },
                                                onToggleAnonymousStats = { vm.setAnonymousUsageStats(it) }
                                            )
                                        }

                                        composable(Routes.ACCOUNT) {
                                            AccountAndTouchIdScreen(
                                                strings = strings,
                                                settings = settings,
                                                currentUser = currentUser,
                                                isBusy = isAuthBusy,
                                                statusMessage = authStatusMessage,
                                                onBack = { navController.popBackStack() },
                                                onSignInClick = { vm.signInWithGoogle(context) },
                                                onSyncNowClick = { vm.syncNowToCloud() },
                                                onSignOutAndStopClick = { vm.signOutAndStopAssistant(context) },
                                                onOpenOsSettings = { vm.deviceManager.openAppDetailsSettings() }
                                            )
                                        }

                                        composable(Routes.PRIVACY) {
                                            PrivacySettingsScreen(
                                                strings = strings,
                                                settings = settings,
                                                isMicActive = voiceState.isListening,
                                                isOnline = telemetry.isOnline,
                                                isSignedIn = currentUser != null,
                                                bgServiceState = bgServiceState,
                                                automationState = automationState,
                                                cameraPrivacyState = cameraPrivacyState,
                                                capturedNotificationCount = capturedNotifications.size,
                                                auditLogs = auditLogs,
                                                onBack = { navController.popBackStack() },
                                                onUpdatePrivacy = { filter, sync, bio, autoConsent ->
                                                    vm.updatePrivacyAndSecurity(filter, sync, bio, autoConsent)
                                                },
                                                onOpenSecurityCenter = { navigateToSubScreen(Routes.SECURITY) },
                                                onUpdateSaveConversationArchive = { vm.setSaveConversationArchive(it) },
                                                onUpdateAnonymousUsageStats = { vm.setAnonymousUsageStats(it) }
                                            )
                                        }

                                        composable(Routes.ABOUT) {
                                            AboutTouchAiScreen(
                                                strings = strings,
                                                onBack = { navController.popBackStack() }
                                            )
                                        }

                                        composable(Routes.CAMERA_TASK) {
                                            CameraTaskAssistantScreen(
                                                strings = strings,
                                                onBack = { navController.popBackStack() },
                                                onAnalyzeCapturedPhoto = { bitmap, prompt ->
                                                    vm.sendPrompt(
                                                        rawPrompt = prompt,
                                                        useWebSearch = false,
                                                        speakReply = false,
                                                        attachedImage = bitmap
                                                    )
                                                    navigateToSubScreen(Routes.CHAT)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSplash || !isSettingsLoaded,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    SplashScreenOverlay(
                        strings = strings,
                        modifier = Modifier.testTag("splash_overlay")
                    )
                }

                if (showProInfoDialog) {
                    AlertDialog(
                        onDismissRequest = { showProInfoDialog = false },
                        icon = { Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ProGold) },
                        title = { Text("Touch AI Pro Engines") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Multi-AI Intelligence Active:\n• Primary: Firebase Gemini 4 Hydrogen\n• Failover: Gemini 3.5 Flash Lite\n• Custom BYOK API + Offline Engine\n• Cloud Sync ID: ${settings.touchAiId}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                showProInfoDialog = false
                                navigateToSubScreen(Routes.PROVIDERS)
                            }) {
                                Text(strings.aiProvidersTitle)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showProInfoDialog = false
                                navigateToSubScreen(Routes.ACCOUNT)
                            }) {
                                Text(strings.accountTitle)
                            }
                        }
                    )
                }
            }
        }
    }
}
