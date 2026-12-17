package com.example.device

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val textPreview: String,
    val postTime: Long,
    val isOngoing: Boolean
)

data class NotificationBriefingResult(
    val blockedByLockScreen: Boolean = false,
    val paused: Boolean = false,
    val itemCount: Int = 0,
    val summaryText: String = "",
    val includedItems: List<CapturedNotificationItem> = emptyList()
)

class TouchAiNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _listenerConnected.value = true
        try {
            val active = activeNotifications ?: emptyArray()
            active.take(MAX_ITEMS).forEach { recordStatusBarNotification(it) }
        } catch (_: Exception) {
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _listenerConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        recordStatusBarNotification(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        _capturedNotifications.value = _capturedNotifications.value.filterNot { it.key == sbn.key }
    }

    private fun recordStatusBarNotification(sbn: StatusBarNotification) {
        val pkg = sbn.packageName.orEmpty()
        if (pkg.isBlank() || pkg == packageName) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appLabel = try {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        } catch (_: Exception) {
            pkg
        }

        ingestNotification(
            CapturedNotificationItem(
                key = sbn.key,
                packageName = pkg,
                appName = appLabel,
                title = title,
                textPreview = text.take(220),
                postTime = sbn.postTime,
                isOngoing = sbn.isOngoing
            )
        )
    }

    companion object {
        private const val MAX_ITEMS = 25

        private val _listenerConnected = MutableStateFlow(false)
        val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

        private val _capturedNotifications = MutableStateFlow<List<CapturedNotificationItem>>(emptyList())
        val capturedNotifications: StateFlow<List<CapturedNotificationItem>> = _capturedNotifications.asStateFlow()

        fun hasListenerPermission(context: Context): Boolean {
            if (_listenerConnected.value) return true
            return try {
                val enabled = Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners"
                ).orEmpty()
                enabled.split(":").any { it.contains(context.packageName, ignoreCase = true) }
            } catch (_: Exception) {
                false
            }
        }

        fun ingestNotification(item: CapturedNotificationItem) {
            val current = _capturedNotifications.value.filterNot { it.key == item.key }
            _capturedNotifications.value = (listOf(item) + current).take(MAX_ITEMS)
        }

        fun clearInMemoryCache() {
            _capturedNotifications.value = emptyList()
        }

        fun buildLocalBriefing(
            excludedPackages: Set<String>,
            paused: Boolean,
            isDeviceLocked: Boolean
        ): NotificationBriefingResult {
            if (isDeviceLocked) {
                return NotificationBriefingResult(
                    blockedByLockScreen = true,
                    summaryText = "Lock-screen privacy protection: private notification details are hidden until you unlock your device."
                )
            }
            if (paused) {
                return NotificationBriefingResult(
                    paused = true,
                    summaryText = "Notification briefing is paused (Busy / Focus mode is on)."
                )
            }

            val visible = _capturedNotifications.value.filter { item ->
                item.packageName !in excludedPackages && !item.isOngoing
            }
            if (visible.isEmpty()) {
                return NotificationBriefingResult(
                    itemCount = 0,
                    summaryText = "No new unexcluded notifications captured in memory right now."
                )
            }

            val byApp = visible.groupBy { it.appName }
            val lines = buildString {
                append("On-Device Notification Briefing (${visible.size} recent notification(s) from ${byApp.size} app(s)):\n")
                visible.take(8).forEach { n ->
                    val detail = listOf(n.title, n.textPreview).filter { it.isNotBlank() }.joinToString(": ")
                    append("• [${n.appName}] $detail\n")
                }
                if (visible.size > 8) {
                    append("...and ${visible.size - 8} more.")
                }
            }.trim()

            return NotificationBriefingResult(
                itemCount = visible.size,
                summaryText = lines,
                includedItems = visible
            )
        }

        fun buildAiSummaryPrompt(items: List<CapturedNotificationItem>): String {
            val content = items.take(10).joinToString("\n") {
                "- [${it.appName}] ${it.title}: ${it.textPreview}"
            }
            return "Summarize these user-approved recent device notifications concisely by priority and suggested follow-up. Do not invent any messages not listed:\n$content"
        }
    }
}
