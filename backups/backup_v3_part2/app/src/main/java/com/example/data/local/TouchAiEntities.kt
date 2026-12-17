package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class MemoryCategory(val label: String) {
    PREFERRED_NAME("Preferred Name"),
    ASSISTANT_NICKNAME("Assistant Nickname"),
    LANGUAGE_PREF("Language Preferences"),
    VOICE_PREF("Voice Preferences"),
    PERSONALITY_PREF("Personality Preferences"),
    REGIONAL_STYLE("Regional Speech Style"),
    PERSONAL_FACT("Personal Facts"),
    CONVERSATION_SUMMARY("Conversation Summaries"),
    FREQUENT_COMMAND("Frequent Commands"),
    CUSTOM_INSTRUCTION("Custom Instructions")
}

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val category: String,
    val title: String,
    val content: String,
    val pinned: Boolean = false,
    val source: String = "manual",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val languageCode: String = "en",
    val providerUsed: String = "Touch AI (Gemini)",
    val favorite: Boolean = false,
    val messageCount: Int = 0,
    val lastMessagePreview: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val conversationId: String,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val provider: String = "Touch AI (Gemini)",
    val favorite: Boolean = false,
    val searchCitations: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val kind: String, // "RESPONSE" or "COMMAND"
    val title: String,
    val content: String,
    val commandAction: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "security_audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val eventType: String,
    val detail: String,
    val blocked: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_books")
data class SavedBookEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val entryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
