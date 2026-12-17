package com.example.device

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

data class ReminderScheduleOutcome(
    val scheduled: Boolean,
    val statusMessage: String
)

class PlannerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Daily Task Reminder"
        val notes = intent.getStringExtra(EXTRA_TASK_NOTES).orEmpty()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ReminderScheduler.ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            taskId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Touch AI Reminder: $title")
            .setContentText(notes.ifBlank { "Scheduled task from your Smart Daily Planner." })
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(taskId.hashCode(), notif)
        } catch (_: SecurityException) {
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_TASK_NOTES = "extra_task_notes"
    }
}

object ReminderScheduler {
    const val CHANNEL_ID = "touch_ai_planner_reminders"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Touch AI Task Reminders",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Scheduled reminders from your Smart Daily Planner."
                    }
                )
            }
        }
    }

    fun scheduleTaskReminder(
        context: Context,
        taskId: String,
        title: String,
        notes: String,
        triggerAtMillis: Long,
        notificationsEnabledInApp: Boolean
    ): ReminderScheduleOutcome {
        if (!notificationsEnabledInApp) {
            return ReminderScheduleOutcome(
                scheduled = false,
                statusMessage = "Task saved locally, but notification reminders are turned OFF in Touch AI Notification Settings."
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return ReminderScheduleOutcome(
                scheduled = false,
                statusMessage = "Task saved locally, but reminder notification was NOT scheduled because Notifications permission is not granted."
            )
        }
        if (triggerAtMillis <= System.currentTimeMillis()) {
            return ReminderScheduleOutcome(
                scheduled = false,
                statusMessage = "Task saved locally. Choose a future time to schedule a reminder alert."
            )
        }

        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return ReminderScheduleOutcome(false, "Task saved locally; Android AlarmManager is unavailable.")

        return try {
            ensureChannel(context)
            val intent = Intent(context, PlannerReminderReceiver::class.java).apply {
                putExtra(PlannerReminderReceiver.EXTRA_TASK_ID, taskId)
                putExtra(PlannerReminderReceiver.EXTRA_TASK_TITLE, title)
                putExtra(PlannerReminderReceiver.EXTRA_TASK_NOTES, notes)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                taskId.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            ReminderScheduleOutcome(
                scheduled = true,
                statusMessage = "Reminder notification scheduled via Android AlarmManager."
            )
        } catch (e: Exception) {
            ReminderScheduleOutcome(
                scheduled = false,
                statusMessage = "Task saved locally, but reminder scheduling failed: ${e.localizedMessage ?: "Permission restricted"}"
            )
        }
    }

    fun cancelTaskReminder(context: Context, taskId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, PlannerReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        am.cancel(pending)
        pending.cancel()
    }
}
