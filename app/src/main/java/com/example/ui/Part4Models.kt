package com.example.ui

import com.example.device.CapturedNotificationItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

enum class ConfirmedActionKind {
    CALL,
    SMS,
    SHARE,
    AI_NOTIFICATION_BRIEFING,
    AI_SCREEN_SUMMARY
}

data class PendingConfirmedAction(
    val id: String,
    val kind: ConfirmedActionKind,
    val title: String,
    val reason: String,
    val targetRecipient: String,
    val payloadText: String,
    val sourceItems: List<CapturedNotificationItem> = emptyList()
)

object RoutineActionCodec {
    private val moshi = Moshi.Builder().build()
    private val listAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )

    fun encode(actions: List<String>): String {
        val cleaned = actions.map { it.trim() }.filter { it.isNotBlank() }
        return listAdapter.toJson(cleaned)
    }

    fun decode(rawJson: String): List<String> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            listAdapter.fromJson(rawJson).orEmpty().map { it.trim() }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

object VoiceTaskParser {
    private val prefixes = listOf(
        "add task ",
        "create task ",
        "new task ",
        "add to planner ",
        "remind me to ",
        "টাস্ক যোগ কর ",
        "রিমাইন্ডার দাও ",
        "टास्क जोड़ो ",
        "याद दिलाओ ",
        "أضف مهمة ",
        "agregar tarea ",
        "recuérdame "
    )

    fun parseTaskTitle(rawPrompt: String): String? {
        val trimmed = rawPrompt.trim()
        val lower = trimmed.lowercase()
        val matched = prefixes.firstOrNull { lower.startsWith(it) } ?: return null
        val title = trimmed.substring(matched.length).trim()
        return title.takeIf { it.isNotBlank() }
    }
}
