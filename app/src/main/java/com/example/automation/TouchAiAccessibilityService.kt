package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.security.SecurityPolicyEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AutomationState(
    val serviceConnected: Boolean = false,
    val isAutomationRunning: Boolean = false,
    val activeStepDescription: String = "",
    val lastActionStatus: String = "Idle"
)

class TouchAiAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _automationState.value = _automationState.value.copy(
            serviceConnected = true,
            lastActionStatus = "Accessibility service connected"
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        // CRITICAL SAFETY RULE: If the user physically touches the screen during an automated UI task,
        // immediately cancel automation and return control to the user.
        if (event.eventType == AccessibilityEvent.TYPE_TOUCH_INTERACTION_START &&
            _automationState.value.isAutomationRunning
        ) {
            cancelAutomation("Cancelled immediately because user touched the screen.")
        }
    }

    override fun onInterrupt() {
        cancelAutomation("Accessibility service interrupted.")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
        _automationState.value = _automationState.value.copy(
            serviceConnected = false,
            isAutomationRunning = false,
            activeStepDescription = ""
        )
    }

    fun performSafeCommand(command: String): Boolean {
        val lower = command.lowercase().trim()
        _automationState.value = _automationState.value.copy(
            isAutomationRunning = true,
            activeStepDescription = "Executing: $command"
        )
        val result = when {
            lower.contains("back") -> performGlobalAction(GLOBAL_ACTION_BACK)
            lower.contains("home") -> performGlobalAction(GLOBAL_ACTION_HOME)
            lower.contains("scroll down") -> scrollActiveContainer(forward = true)
            lower.contains("scroll up") -> scrollActiveContainer(forward = false)
            lower.startsWith("tap ") -> tapNodeByText(command.substringAfter("tap ").trim())
            else -> false
        }
        _automationState.value = _automationState.value.copy(
            isAutomationRunning = false,
            activeStepDescription = "",
            lastActionStatus = if (result) "Completed: $command" else "Target not found or blocked by policy"
        )
        return result
    }

    fun readVisibleScreenSummary(): String {
        val root = rootInActiveWindow ?: return "No active window content is available to inspect right now."
        val collected = mutableListOf<String>()
        collectNonSensitiveLabels(root, collected, limit = 24)
        return if (collected.isEmpty()) {
            "No readable non-password labels were exposed on the current screen."
        } else {
            collected.distinct().joinToString("\n• ", prefix = "• ")
        }
    }

    private fun collectNonSensitiveLabels(
        node: AccessibilityNodeInfo,
        out: MutableList<String>,
        limit: Int
    ) {
        if (out.size >= limit) return
        if (!node.isPassword) {
            val txt = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val candidate = txt.ifBlank { desc }
            if (candidate.isNotBlank() && candidate.length <= 140) {
                out.add(candidate)
            }
        }
        for (i in 0 until node.childCount) {
            if (out.size >= limit) break
            val child = node.getChild(i) ?: continue
            collectNonSensitiveLabels(child, out, limit)
        }
    }

    private fun scrollActiveContainer(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val scrollable = findFirstScrollable(root) ?: return false
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return scrollable.performAction(action)
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFirstScrollable(child)
            if (found != null) return found
        }
        return null
    }

    private fun tapNodeByText(targetText: String): Boolean {
        if (targetText.isBlank()) return false
        // Never allow tapping protected permission dialogs or destructive controls
        if (SecurityPolicyEngine.isAutomationTargetProtected(targetText)) {
            _automationState.value = _automationState.value.copy(
                lastActionStatus = "Blocked by security policy: cannot interact with protected/permission control."
            )
            return false
        }
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(targetText) ?: return false
        for (node in matches) {
            val text = "${node.text?.toString().orEmpty()} ${node.contentDescription?.toString().orEmpty()}"
            if (SecurityPolicyEngine.isAutomationTargetProtected(text)) {
                return false
            }
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable) {
                    return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                current = current.parent
            }
        }
        return false
    }

    companion object {
        @Volatile
        private var instance: TouchAiAccessibilityService? = null

        private val _automationState = MutableStateFlow(AutomationState())
        val automationState: StateFlow<AutomationState> = _automationState.asStateFlow()

        fun isServiceEnabled(context: Context): Boolean {
            if (instance != null) return true
            val expected = "${context.packageName}/${TouchAiAccessibilityService::class.java.name}"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                if (splitter.next().equals(expected, ignoreCase = true)) return true
            }
            return false
        }

        fun runSafeAction(command: String): Boolean {
            val svc = instance ?: return false
            return svc.performSafeCommand(command)
        }

        fun readScreenSummaryIfConsented(hasConsent: Boolean): Result<String> {
            if (!hasConsent) {
                return Result.failure(
                    IllegalStateException("Screen context reading is disabled. Enable 'Allow screen context for explicit workflows' in Automation Settings or Privacy Dashboard first.")
                )
            }
            val svc = instance
                ?: return Result.failure(
                    IllegalStateException("Touch AI Accessibility Service is not enabled in Android Settings.")
                )
            return Result.success(svc.readVisibleScreenSummary())
        }

        fun startGuidedAutomationPreview(description: String) {
            _automationState.value = _automationState.value.copy(
                isAutomationRunning = true,
                activeStepDescription = description,
                lastActionStatus = "Running: $description"
            )
        }

        fun cancelAutomation(reason: String = "Automation stopped by user.") {
            _automationState.value = _automationState.value.copy(
                isAutomationRunning = false,
                activeStepDescription = "",
                lastActionStatus = reason
            )
        }
    }
}
