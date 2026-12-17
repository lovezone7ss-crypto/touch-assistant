package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val touchAiId: String = "",
    val displayName: String = "Friend",
    val email: String? = null,
    val appLanguage: String = "en",
    val conversationLanguage: String = "auto",
    val selectedVoiceId: String = "aria_f1",
    val voicePitch: Double = 1.0,
    val voiceSpeed: Double = 1.0,
    val personalityMode: String = "FRIENDLY",
    val regionalStyle: String = "STANDARD",
    val customInstructions: String? = null,
    val wakeWord: String = "Hey Touch",
    val assistantNickname: String = "Touch AI",
    val idleTimeoutSeconds: Long = 20L,
    val syncEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val title: String = "",
    val content: String = "",
    val pinned: Boolean = false,
    val source: String = "manual",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudConversationSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val language: String = "en",
    val providerUsed: String = "Touch AI (Gemini)",
    val favorite: Boolean = false,
    val messageCount: Long = 0L,
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFavoriteEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = "RESPONSE",
    val title: String = "",
    val content: String = "",
    val commandAction: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSavedBook(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val entryCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSavedBookEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val title: String = "",
    val content: String = "",
    val entryType: String = "NOTE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
