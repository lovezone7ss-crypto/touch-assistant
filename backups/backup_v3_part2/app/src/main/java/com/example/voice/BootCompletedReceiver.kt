package com.example.voice

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.prefs.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Handles BOOT_COMPLETED when Background Assistant auto-resume is enabled by the user.
 * Because Android 14+ (API 34+) restricts starting a `microphone` foreground service directly from
 * a BOOT_COMPLETED receiver, Touch AI safely falls back to posting a tap-to-resume notification
 * instead of crashing with ForegroundServiceStartNotAllowedException.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsStore(context.applicationContext).settingsFlow.first()
                if (!settings.backgroundAssistantEnabled || !settings.resumeAfterBootEnabled) {
                    return@launch
                }

                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hasMic) {
                    val res = BackgroundAssistantService.startService(context.applicationContext)
                    if (res.isSuccess) return@launch
                }

                postBootResumeNotification(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postBootResumeNotification(context: Context) {
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!hasNotif) return

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    BackgroundAssistantService.BOOT_CHANNEL_ID,
                    "Touch AI Boot Reminder",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        val resumeIntent = PendingIntent.getActivity(
            context,
            201,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra("resume_background_assistant", true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, BackgroundAssistantService.BOOT_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Touch AI Background Assistant Ready")
            .setContentText("Android restarted. Tap to resume hands-free voice standby.")
            .setAutoCancel(true)
            .setContentIntent(resumeIntent)
            .build()

        nm.notify(BackgroundAssistantService.BOOT_NOTIFICATION_ID, notif)
    }
}
