package com.example.data.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.SavedBookEntity
import com.example.data.local.SavedBookEntryEntity
import com.example.data.prefs.AssistantSettings
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptSilentGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onResult: (Boolean) -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onResult(true)
        return
    }
    val activity = context.findActivity() ?: run {
        onResult(false)
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onResult(false)
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onResult(true)
            } else {
                onResult(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onResult(false)
        }
    }
}

fun launchInteractiveGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSuccess: (FirebaseUser) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val user = result.user ?: Firebase.auth.currentUser
                if (user != null) {
                    onSuccess(user)
                } else {
                    onError("Signed in, but user session was unavailable.")
                }
            } else {
                onError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onError(e.localizedMessage ?: "Google Sign-In failed.")
        }
    }
}

suspend fun performFirebaseSignOut(credentialManager: CredentialManager) {
    withContext(NonCancellable + kotlinx.coroutines.Dispatchers.IO) {
        try {
            kotlinx.coroutines.withTimeoutOrNull(1000L) {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            }
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
        } finally {
            Firebase.auth.signOut()
        }
    }
}

class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing cloud sync.")

    fun observeCloudMemories(): Flow<List<CloudMemoryItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/memories"
        emitAll(
            db.collection("users").document(uid).collection("memories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudMemoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(settings: AssistantSettings, email: String?): Result<CloudUserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "touchAiId" to settings.touchAiId.take(40).ifBlank { "TAI-${uid.take(8).uppercase()}" },
                    "displayName" to settings.preferredName.take(100),
                    "appLanguage" to settings.appLanguage.code,
                    "conversationLanguage" to settings.conversationLanguage.code,
                    "selectedVoiceId" to settings.selectedVoiceProfileId.take(60),
                    "voicePitch" to settings.voicePitch.toDouble(),
                    "voiceSpeed" to settings.voiceSpeed.toDouble(),
                    "personalityMode" to settings.personalityMode.name,
                    "regionalStyle" to settings.regionalStyle.name,
                    "customInstructions" to settings.customInstructions.take(2000),
                    "wakeWord" to settings.wakeWordPhrase.take(60),
                    "assistantNickname" to settings.assistantNickname.take(60),
                    "idleTimeoutSeconds" to settings.idleTimeoutSeconds.toLong(),
                    "syncEnabled" to settings.cloudSyncEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) {
                    updates["email"] = email.take(120)
                }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "touchAiId" to settings.touchAiId.take(40).ifBlank { "TAI-${uid.take(8).uppercase()}" },
                    "displayName" to settings.preferredName.take(100),
                    "email" to email?.take(120),
                    "appLanguage" to settings.appLanguage.code,
                    "conversationLanguage" to settings.conversationLanguage.code,
                    "selectedVoiceId" to settings.selectedVoiceProfileId.take(60),
                    "voicePitch" to settings.voicePitch.toDouble(),
                    "voiceSpeed" to settings.voiceSpeed.toDouble(),
                    "personalityMode" to settings.personalityMode.name,
                    "regionalStyle" to settings.regionalStyle.name,
                    "customInstructions" to settings.customInstructions.take(2000),
                    "wakeWord" to settings.wakeWordPhrase.take(60),
                    "assistantNickname" to settings.assistantNickname.take(60),
                    "idleTimeoutSeconds" to settings.idleTimeoutSeconds.toLong(),
                    "syncEnabled" to settings.cloudSyncEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            val saved = docRef.get().await().toObject(
                CloudUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: CloudUserProfile(userId = uid, touchAiId = settings.touchAiId)
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchUserProfile(): Result<CloudUserProfile?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid"
        return try {
            val snap = db.collection("users").document(uid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncMemory(memory: MemoryEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeFirestoreId(memory.id)
        val docPath = "users/$uid/memories/$docId"
        return try {
            val docRef = db.collection("users").document(uid).collection("memories").document(docId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "category" to memory.category.take(50),
                        "title" to memory.title.take(120).ifBlank { "Memory" },
                        "content" to memory.content.take(4000).ifBlank { "-" },
                        "pinned" to memory.pinned,
                        "source" to memory.source.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "category" to memory.category.take(50),
                        "title" to memory.title.take(120).ifBlank { "Memory" },
                        "content" to memory.content.take(4000).ifBlank { "-" },
                        "pinned" to memory.pinned,
                        "source" to memory.source.take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudMemory(memoryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeFirestoreId(memoryId)
        val docPath = "users/$uid/memories/$docId"
        return try {
            db.collection("users").document(uid).collection("memories").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudMemories(): Result<List<CloudMemoryItem>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/memories"
        return try {
            val snap = db.collection("users").document(uid).collection("memories").get().await()
            Result.success(
                snap.toObjects(
                    CloudMemoryItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun syncConversation(
        conversation: ConversationEntity,
        messages: List<ChatMessageEntity>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val convId = sanitizeFirestoreId(conversation.id)
        val convPath = "users/$uid/conversations/$convId"
        return try {
            val convRef = db.collection("users").document(uid).collection("conversations").document(convId)
            val snap = convRef.get().await()
            if (snap.exists()) {
                convRef.update(
                    mapOf(
                        "title" to conversation.title.take(140).ifBlank { "Conversation" },
                        "language" to conversation.languageCode.take(20),
                        "providerUsed" to conversation.providerUsed.take(60),
                        "favorite" to conversation.favorite,
                        "messageCount" to messages.size.toLong(),
                        "lastMessagePreview" to conversation.lastMessagePreview.take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                convRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to conversation.title.take(140).ifBlank { "Conversation" },
                        "language" to conversation.languageCode.take(20),
                        "providerUsed" to conversation.providerUsed.take(60),
                        "favorite" to conversation.favorite,
                        "messageCount" to messages.size.toLong(),
                        "lastMessagePreview" to conversation.lastMessagePreview.take(400),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            messages.takeLast(40).forEach { msg ->
                val msgId = sanitizeFirestoreId(msg.id)
                val msgRef = convRef.collection("messages").document(msgId)
                val existingMsg = msgRef.get().await()
                if (!existingMsg.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "conversationId" to convId,
                        "role" to msg.role.take(20),
                        "content" to msg.content.take(20000).ifBlank { "-" },
                        "provider" to msg.provider.take(60),
                        "favorite" to msg.favorite,
                        "searchCitations" to msg.searchCitations?.take(4000),
                        "createdAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    msgRef.set(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, convPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudConversation(conversationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val convId = sanitizeFirestoreId(conversationId)
        val path = "users/$uid/conversations/$convId"
        return try {
            db.collection("users").document(uid).collection("conversations").document(convId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudFavorite(favoriteId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val favId = sanitizeFirestoreId(favoriteId)
        val path = "users/$uid/favorites/$favId"
        return try {
            db.collection("users").document(uid).collection("favorites").document(favId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun syncFavorite(favorite: FavoriteEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val favId = sanitizeFirestoreId(favorite.id)
        val path = "users/$uid/favorites/$favId"
        return try {
            val docRef = db.collection("users").document(uid).collection("favorites").document(favId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "kind" to favorite.kind,
                    "title" to favorite.title.take(140).ifBlank { "Favorite" },
                    "content" to favorite.content.take(8000).ifBlank { "-" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!favorite.commandAction.isNullOrBlank()) {
                    updates["commandAction"] = favorite.commandAction.take(500)
                }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "kind" to favorite.kind,
                    "title" to favorite.title.take(140).ifBlank { "Favorite" },
                    "content" to favorite.content.take(8000).ifBlank { "-" },
                    "commandAction" to favorite.commandAction?.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncSavedBook(book: SavedBookEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val bookId = sanitizeFirestoreId(book.id)
        val path = "users/$uid/savedBooks/$bookId"
        return try {
            val docRef = db.collection("users").document(uid).collection("savedBooks").document(bookId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "name" to book.name.take(100).ifBlank { "Saved Book" },
                        "description" to book.description.take(400),
                        "entryCount" to book.entryCount.toLong().coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to book.name.take(100).ifBlank { "Saved Book" },
                        "description" to book.description.take(400),
                        "entryCount" to book.entryCount.toLong().coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudSavedBook(bookId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = sanitizeFirestoreId(bookId)
        val path = "users/$uid/savedBooks/$docId"
        return try {
            db.collection("users").document(uid).collection("savedBooks").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudSavedBooks(): Result<List<CloudSavedBook>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/savedBooks"
        return try {
            val snap = db.collection("users").document(uid).collection("savedBooks").get().await()
            Result.success(
                snap.toObjects(
                    CloudSavedBook::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun syncSavedBookEntry(entry: SavedBookEntryEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val bookId = sanitizeFirestoreId(entry.bookId)
        val entryId = sanitizeFirestoreId(entry.id)
        val path = "users/$uid/savedBooks/$bookId/entries/$entryId"
        return try {
            val docRef = db.collection("users").document(uid)
                .collection("savedBooks").document(bookId)
                .collection("entries").document(entryId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "title" to entry.title.take(140).ifBlank { "Entry" },
                        "content" to entry.content.take(8000).ifBlank { "-" },
                        "entryType" to if (entry.entryType == "COMMAND") "COMMAND" else "NOTE",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "bookId" to bookId,
                        "title" to entry.title.take(140).ifBlank { "Entry" },
                        "content" to entry.content.take(8000).ifBlank { "-" },
                        "entryType" to if (entry.entryType == "COMMAND") "COMMAND" else "NOTE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudSavedBookEntry(bookId: String, entryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanBookId = sanitizeFirestoreId(bookId)
        val cleanEntryId = sanitizeFirestoreId(entryId)
        val path = "users/$uid/savedBooks/$cleanBookId/entries/$cleanEntryId"
        return try {
            db.collection("users").document(uid)
                .collection("savedBooks").document(cleanBookId)
                .collection("entries").document(cleanEntryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudSavedBookEntries(bookId: String): Result<List<CloudSavedBookEntry>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanBookId = sanitizeFirestoreId(bookId)
        val path = "users/$uid/savedBooks/$cleanBookId/entries"
        return try {
            val snap = db.collection("users").document(uid)
                .collection("savedBooks").document(cleanBookId)
                .collection("entries").get().await()
            Result.success(
                snap.toObjects(
                    CloudSavedBookEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private fun sanitizeFirestoreId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "item" }
}
