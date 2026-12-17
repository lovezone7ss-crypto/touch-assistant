package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.automation.AutomationState
import com.example.automation.TouchAiAccessibilityService
import com.example.data.local.AutomationRoutineEntity
import com.example.data.local.PlannerTaskEntity
import com.example.data.prefs.AssistantSettings
import com.example.device.DeviceControlManager
import com.example.i18n.LocalizedStrings
import com.example.ui.RoutineActionCodec
import com.example.ui.components.ActiveAutomationBanner
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ProGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber
import java.text.DateFormat
import java.util.Date

@Composable
fun AutomationSettingsScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    automationState: AutomationState,
    routines: List<AutomationRoutineEntity>,
    plannerTasks: List<PlannerTaskEntity>,
    routineStatusBanner: String?,
    plannerStatusBanner: String?,
    deviceManager: DeviceControlManager,
    onBack: (() -> Unit)? = null,
    onSaveWakeAndTimeout: (Boolean, String, Int) -> Unit,
    onSaveContextConsent: (Boolean) -> Unit,
    onSaveRoutine: (
        id: String?,
        name: String,
        description: String,
        triggerType: String,
        triggerPhrase: String,
        actions: List<String>,
        enabled: Boolean
    ) -> Unit,
    onToggleRoutineEnabled: (AutomationRoutineEntity, Boolean) -> Unit,
    onRunRoutine: (String) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onSavePlannerTask: (
        id: String?,
        name: String,
        notes: String,
        dueAtMillis: Long?,
        enableReminder: Boolean
    ) -> Unit,
    onToggleTaskCompleted: (PlannerTaskEntity) -> Unit,
    onDeleteTask: (String) -> Unit,
    onOpenPlannerScreen: () -> Unit = {}
) {
    val context = LocalContext.current
    val isServiceEnabled = remember(automationState.serviceConnected) {
        TouchAiAccessibilityService.isServiceEnabled(context)
    }
    var wakeEnabled by remember(settings.wakeWordEnabled) { mutableStateOf(settings.wakeWordEnabled) }
    var wakePhrase by remember(settings.wakeWordPhrase) { mutableStateOf(settings.wakeWordPhrase) }
    var timeoutSec by remember(settings.idleTimeoutSeconds) { mutableIntStateOf(settings.idleTimeoutSeconds) }
    var contextConsent by remember(settings.automationScreenContextConsent) {
        mutableStateOf(settings.automationScreenContextConsent)
    }
    var showRestrictedGuide by remember { mutableStateOf(false) }

    var showRoutineDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<AutomationRoutineEntity?>(null) }
    var deleteConfirmRoutine by remember { mutableStateOf<AutomationRoutineEntity?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .let { if (onBack != null) it.navigationBarsPadding() else it }
        ) {
            if (onBack != null) {
                SubScreenTopBar(
                    title = strings.automationSettingsTitle,
                    backDescription = strings.backLabel,
                    onBack = onBack
                )
            } else {
                Text(
                    text = strings.automationSettingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextWhite,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)
                )
            }

            if (automationState.isAutomationRunning) {
                ActiveAutomationBanner(
                    text = strings.automationBannerText,
                    stopLabel = strings.stopAction,
                    onStop = { TouchAiAccessibilityService.cancelAutomation("Stopped from Automation Settings") }
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                // 1. Accessibility Service & Restricted Settings Guide
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = CyanGlow)
                                Text(
                                    text = if (isServiceEnabled) "Accessibility Service: ENABLED" else "Accessibility Service: DISABLED",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isServiceEnabled) SuccessGreen else WarningAmber,
                                    modifier = Modifier.testTag("accessibility_status_label")
                                )
                            }
                            Text(
                                text = "Purpose: Enables optional Back, Home, scrolling, safe taps, and consent-gated visible screen reading. Touching the screen during automation cancels immediately. Protected permission dialogs and destructive buttons are never tapped.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                            Text(
                                text = "Last Status: ${automationState.lastActionStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanGlow
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { deviceManager.openAccessibilitySettings() },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("open_accessibility_settings_button")
                                ) {
                                    Text("Accessibility Settings")
                                }
                                OutlinedButton(
                                    onClick = {
                                        TouchAiAccessibilityService.startGuidedAutomationPreview(
                                            "Guided Automation Test — tap anywhere or press Stop to cancel"
                                        )
                                    },
                                    modifier = Modifier.height(48.dp).testTag("test_automation_banner_button")
                                ) {
                                    Icon(Icons.Default.TouchApp, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Test Cancel")
                                }
                            }
                            OutlinedButton(
                                onClick = { showRestrictedGuide = !showRestrictedGuide },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restricted_settings_guide_toggle")
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (showRestrictedGuide) "Hide Restricted Settings Guide" else "Android 13+ Restricted Settings Guide")
                            }
                            if (showRestrictedGuide) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SurfaceCardBottom,
                                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth().testTag("restricted_settings_guide_card")
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "If Android shows 'Restricted setting' for Accessibility:",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = WarningAmber
                                        )
                                        Text(
                                            text = "1. Open Android App Info for Touch AI.\n" +
                                                "2. Tap the overflow menu (⋮) if available in the top-right corner.\n" +
                                                "3. Select 'Allow restricted settings' if provided by Android.\n" +
                                                "4. Complete any required device PIN/biometric verification.\n" +
                                                "5. Return to Android Accessibility Settings.\n" +
                                                "6. Enable Touch AI Screen Automation manually. (Steps vary slightly by OEM & Android version.)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextWhite
                                        )
                                        OutlinedButton(
                                            onClick = { deviceManager.openAppDetailsSettings() },
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open Android App Info")
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Allow screen context for explicit workflows",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = contextConsent,
                                    onCheckedChange = {
                                        contextConsent = it
                                        onSaveContextConsent(it)
                                    },
                                    modifier = Modifier.testTag("automation_context_consent_switch")
                                )
                            }
                        }
                    }
                }

                // 2. User-Created Automation Routines
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = CyanGlow)
                                    Column {
                                        Text("Automation Routines (${routines.size})", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                        Text("User-created safe workflows with ON/OFF enforcement.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        editingRoutine = null
                                        showRoutineDialog = true
                                    },
                                    modifier = Modifier.height(48.dp).testTag("add_routine_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New")
                                }
                            }
                            if (!routineStatusBanner.isNullOrBlank()) {
                                Text(routineStatusBanner, style = MaterialTheme.typography.labelSmall, color = CyanGlow, modifier = Modifier.testTag("routine_status_banner"))
                            }
                        }
                    }
                }

                if (routines.isEmpty()) {
                    item {
                        Text(
                            text = "No custom routines yet. Tap New to create a routine (e.g. Flashlight ON + Battery check).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                } else {
                    items(routines, key = { it.id }) { routine ->
                        val steps = remember(routine.actionsJson) { RoutineActionCodec.decode(routine.actionsJson) }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SurfaceCardBottom,
                            border = BorderStroke(1.dp, if (routine.enabled) ElectricBlue.copy(alpha = 0.5f) else BorderSubtle),
                            modifier = Modifier.fillMaxWidth().testTag("routine_card_${routine.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(routine.name, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                        Text(
                                            text = if (routine.triggerType == "VOICE_PHRASE" && routine.triggerPhrase.isNotBlank()) {
                                                "Voice trigger: \"${routine.triggerPhrase}\""
                                            } else {
                                                "Manual / Tap trigger"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanGlow
                                        )
                                    }
                                    Switch(
                                        checked = routine.enabled,
                                        onCheckedChange = { onToggleRoutineEnabled(routine, it) },
                                        modifier = Modifier.testTag("routine_switch_${routine.id}")
                                    )
                                }
                                if (steps.isNotEmpty()) {
                                    Text(
                                        text = "Steps: ${steps.joinToString(" → ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                                Text(
                                    text = "Last: ${routine.lastRunStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (routine.enabled) TextMuted else WarningAmber
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onRunRoutine(routine.id) },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("run_routine_${routine.id}")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (routine.enabled) "Run" else "Run (Off)")
                                    }
                                    IconButton(
                                        onClick = {
                                            editingRoutine = routine
                                            showRoutineDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.editLabel, tint = TextWhite)
                                    }
                                    IconButton(onClick = { deleteConfirmRoutine = routine }) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.deleteLabel, tint = ErrorCrimson)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Smart Daily Planner Summary & Quick Add
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.EventNote, contentDescription = null, tint = ProGold)
                                    Column {
                                        Text("Smart Daily Planner (${plannerTasks.size})", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                        Text("Say \"Add task ...\" or tap + to manage tasks & reminders.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showTaskDialog = true },
                                    modifier = Modifier.height(48.dp).testTag("quick_add_planner_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Task")
                                }
                            }
                            if (!plannerStatusBanner.isNullOrBlank()) {
                                Text(plannerStatusBanner, style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                            }
                            plannerTasks.take(4).forEach { task ->
                                PlannerTaskRow(
                                    task = task,
                                    onToggle = { onToggleTaskCompleted(task) },
                                    onDelete = { onDeleteTask(task.id) }
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenPlannerScreen,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_full_planner_button")
                            ) {
                                Text("Open Full Daily Planner")
                            }
                        }
                    }
                }

                // 4. Wake Phrase & Idle Timeout
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Wake Phrase & Listening Idle Timeout", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Text(
                                text = "Android restricts third-party apps from keeping an unrestricted always-on background microphone. Active tasks always complete before the idle timer starts.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Enable In-App Wake Phrase", style = MaterialTheme.typography.bodyLarge, color = TextWhite)
                                Switch(checked = wakeEnabled, onCheckedChange = { wakeEnabled = it })
                            }
                            val wakeValidation = remember(wakePhrase) {
                                com.example.voice.WakeWordMatcher.validateWakePhrase(wakePhrase)
                            }
                            OutlinedTextField(
                                value = wakePhrase,
                                onValueChange = { wakePhrase = it },
                                label = { Text("Custom Wake Phrase") },
                                isError = !wakeValidation.valid,
                                supportingText = {
                                    Text(
                                        text = wakeValidation.errorMessage
                                            ?: "Matches spoken SpeechRecognizer transcripts strictly for \"${wakeValidation.normalizedPhrase}\".",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (wakeValidation.valid) TextMuted else ErrorCrimson
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Listening Idle Timeout (starts AFTER task finishes)", style = MaterialTheme.typography.labelLarge, color = TextWhite)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(10, 20, 30).forEach { sec ->
                                    FilterChip(
                                        selected = timeoutSec == sec,
                                        onClick = { timeoutSec = sec },
                                        label = { Text("${sec}s") }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    if (wakeValidation.valid) {
                                        wakePhrase = wakeValidation.normalizedPhrase
                                        onSaveWakeAndTimeout(wakeEnabled, wakeValidation.normalizedPhrase, timeoutSec)
                                    }
                                },
                                enabled = wakeValidation.valid,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(strings.saveLabel)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRoutineDialog) {
        RoutineEditorDialog(
            existing = editingRoutine,
            saveLabel = strings.saveLabel,
            cancelLabel = strings.cancelAction,
            onDismiss = { showRoutineDialog = false },
            onSave = { name, desc, triggerType, phrase, actions, enabled ->
                onSaveRoutine(editingRoutine?.id, name, desc, triggerType, phrase, actions, enabled)
                showRoutineDialog = false
            }
        )
    }

    deleteConfirmRoutine?.let { routineToDelete ->
        AlertDialog(
            onDismissRequest = { deleteConfirmRoutine = null },
            title = { Text("Delete Routine?") },
            text = { Text("Delete \"${routineToDelete.name}\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRoutine(routineToDelete.id)
                        deleteConfirmRoutine = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson)
                ) { Text(strings.deleteLabel, color = TextWhite) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmRoutine = null }) { Text(strings.cancelAction) }
            }
        )
    }

    if (showTaskDialog) {
        PlannerTaskEditorDialog(
            saveLabel = strings.saveLabel,
            cancelLabel = strings.cancelAction,
            onDismiss = { showTaskDialog = false },
            onSave = { title, notes, dueMillis, remind ->
                onSavePlannerTask(null, title, notes, dueMillis, remind)
                showTaskDialog = false
            }
        )
    }
}

@Composable
fun DailyPlannerScreen(
    strings: LocalizedStrings,
    tasks: List<PlannerTaskEntity>,
    statusBanner: String?,
    onBack: () -> Unit,
    onSaveTask: (id: String?, title: String, notes: String, dueAtMillis: Long?, enableReminder: Boolean) -> Unit,
    onToggleTaskCompleted: (PlannerTaskEntity) -> Unit,
    onDeleteTask: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = "Smart Daily Planner",
                backDescription = strings.backLabel,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showAddDialog = true }, modifier = Modifier.testTag("planner_add_top_button")) {
                        Icon(Icons.Default.Add, contentDescription = "Add task", tint = CyanGlow)
                    }
                }
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Voice & Manual Task Planning", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Text(
                                text = "Create tasks here or say \"Add task ...\" / \"Remind me to ...\". Reminders honor Touch AI notification settings and Android permissions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                            if (!statusBanner.isNullOrBlank()) {
                                Text(statusBanner, style = MaterialTheme.typography.labelSmall, color = CyanGlow, modifier = Modifier.testTag("planner_status_banner"))
                            }
                            Button(
                                onClick = { showAddDialog = true },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("planner_add_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Daily Task")
                            }
                        }
                    }
                }

                if (tasks.isEmpty()) {
                    item {
                        Text("No tasks planned yet.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                    }
                } else {
                    items(tasks, key = { it.id }) { task ->
                        PlannerTaskRow(
                            task = task,
                            onToggle = { onToggleTaskCompleted(task) },
                            onDelete = { onDeleteTask(task.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        PlannerTaskEditorDialog(
            saveLabel = strings.saveLabel,
            cancelLabel = strings.cancelAction,
            onDismiss = { showAddDialog = false },
            onSave = { title, notes, dueMillis, remind ->
                onSaveTask(null, title, notes, dueMillis, remind)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun PlannerTaskRow(
    task: PlannerTaskEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceCardBottom,
        border = BorderStroke(1.dp, if (task.completed) SuccessGreen.copy(alpha = 0.4f) else BorderSubtle),
        modifier = Modifier.fillMaxWidth().testTag("planner_task_${task.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = task.completed, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.titleSmall, color = if (task.completed) TextMuted else TextWhite)
                if (task.notes.isNotBlank()) {
                    Text(task.notes, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                val dueLabel = task.dueAtMillis?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) }
                val meta = listOfNotNull(
                    if (task.source == "voice") "Voice" else "Manual",
                    dueLabel?.let { "Due $it" },
                    if (task.reminderScheduled) "Reminder Active" else null
                ).joinToString(" • ")
                Text(meta, style = MaterialTheme.typography.labelSmall, color = CyanGlow)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = ErrorCrimson, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun RoutineEditorDialog(
    existing: AutomationRoutineEntity?,
    saveLabel: String,
    cancelLabel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, List<String>, Boolean) -> Unit
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var desc by remember(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }
    var triggerType by remember(existing?.id) { mutableStateOf(existing?.triggerType ?: "MANUAL") }
    var triggerPhrase by remember(existing?.id) { mutableStateOf(existing?.triggerPhrase.orEmpty()) }
    var stepsText by remember(existing?.id) {
        mutableStateOf(
            existing?.let { RoutineActionCodec.decode(it.actionsJson).joinToString(", ") }
                ?: "battery status, time"
        )
    }
    var enabled by remember(existing?.id) { mutableStateOf(existing?.enabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Automation Routine" else "Edit Routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name (e.g. Night Check)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("routine_name_input")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = triggerType == "MANUAL",
                        onClick = { triggerType = "MANUAL" },
                        label = { Text("Manual") }
                    )
                    FilterChip(
                        selected = triggerType == "VOICE_PHRASE",
                        onClick = { triggerType = "VOICE_PHRASE" },
                        label = { Text("Voice Phrase") }
                    )
                }
                if (triggerType == "VOICE_PHRASE") {
                    OutlinedTextField(
                        value = triggerPhrase,
                        onValueChange = { triggerPhrase = it },
                        label = { Text("Voice Trigger (e.g. night check)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it },
                    label = { Text("Safe Steps (comma-separated)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("routine_steps_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("flashlight on", "flashlight off", "battery status", "scroll down", "open calculator").forEach { chip ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                stepsText = if (stepsText.isBlank()) chip else "$stepsText, $chip"
                            },
                            label = { Text("+ $chip") }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enabled", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val steps = stepsText.split(",", "\n").map { it.trim() }.filter { it.isNotBlank() }
                    onSave(name, desc, triggerType, triggerPhrase, steps, enabled)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_save_routine_button")
            ) { Text(saveLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelLabel) }
        }
    )
}

@Composable
private fun PlannerTaskEditorDialog(
    saveLabel: String,
    cancelLabel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Long?, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var offsetMinutes by remember { mutableIntStateOf(15) }
    var scheduleReminder by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Daily Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("planner_title_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Schedule Notification Reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = scheduleReminder, onCheckedChange = { scheduleReminder = it })
                }
                if (scheduleReminder) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 15, 60).forEach { mins ->
                            FilterChip(
                                selected = offsetMinutes == mins,
                                onClick = { offsetMinutes = mins },
                                label = { Text("In ${mins}m") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dueAt = if (scheduleReminder) System.currentTimeMillis() + offsetMinutes * 60_000L else null
                    onSave(title, notes, dueAt, scheduleReminder)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_save_planner_button")
            ) { Text(saveLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelLabel) }
        }
    )
}
