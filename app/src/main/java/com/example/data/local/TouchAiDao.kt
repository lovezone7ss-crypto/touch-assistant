package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TouchAiDao {
    // Memories
    @Query("SELECT * FROM memories ORDER BY pinned DESC, updatedAt DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY pinned DESC, updatedAt DESC")
    suspend fun getMemoriesOnce(): List<MemoryEntity>

    @Upsert
    suspend fun upsertMemory(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemoryById(id: String)

    @Query("DELETE FROM memories")
    suspend fun deleteAllMemories()

    // Conversations
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    suspend fun getConversationsOnce(): List<ConversationEntity>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): ConversationEntity?

    @Upsert
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversationById(id: String)

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    // Messages
    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getMessagesOnce(conversationId: String): List<ChatMessageEntity>

    @Upsert
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Update
    suspend fun updateMessage(message: ChatMessageEntity)

    // Favorites
    @Query("SELECT * FROM favorites ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites ORDER BY updatedAt DESC")
    suspend fun getFavoritesOnce(): List<FavoriteEntity>

    @Upsert
    suspend fun upsertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun deleteFavoriteById(id: String)

    // Security Audit Logs
    @Query("SELECT * FROM security_audit_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("DELETE FROM security_audit_logs")
    suspend fun clearAuditLogs()

    // Saved Books
    @Query("SELECT * FROM saved_books ORDER BY updatedAt DESC")
    fun observeSavedBooks(): Flow<List<SavedBookEntity>>

    @Query("SELECT * FROM saved_books ORDER BY updatedAt DESC")
    suspend fun getSavedBooksOnce(): List<SavedBookEntity>

    @Query("SELECT * FROM saved_books WHERE id = :id LIMIT 1")
    suspend fun getSavedBookById(id: String): SavedBookEntity?

    @Upsert
    suspend fun upsertSavedBook(book: SavedBookEntity)

    @Query("DELETE FROM saved_books WHERE id = :id")
    suspend fun deleteSavedBookById(id: String)

    // Saved Book Entries
    @Query("SELECT * FROM saved_book_entries WHERE bookId = :bookId ORDER BY updatedAt DESC")
    fun observeEntriesForBook(bookId: String): Flow<List<SavedBookEntryEntity>>

    @Query("SELECT * FROM saved_book_entries WHERE bookId = :bookId ORDER BY updatedAt DESC")
    suspend fun getEntriesForBookOnce(bookId: String): List<SavedBookEntryEntity>

    @Query("SELECT * FROM saved_book_entries ORDER BY updatedAt DESC")
    suspend fun getAllBookEntriesOnce(): List<SavedBookEntryEntity>

    @Query("SELECT COUNT(*) FROM saved_book_entries WHERE bookId = :bookId")
    suspend fun countEntriesForBook(bookId: String): Int

    @Upsert
    suspend fun upsertSavedBookEntry(entry: SavedBookEntryEntity)

    @Query("DELETE FROM saved_book_entries WHERE id = :id")
    suspend fun deleteSavedBookEntryById(id: String)

    // Automation Routines
    @Query("SELECT * FROM automation_routines ORDER BY updatedAt DESC")
    fun observeRoutines(): Flow<List<AutomationRoutineEntity>>

    @Query("SELECT * FROM automation_routines ORDER BY updatedAt DESC")
    suspend fun getRoutinesOnce(): List<AutomationRoutineEntity>

    @Query("SELECT * FROM automation_routines WHERE id = :id LIMIT 1")
    suspend fun getRoutineById(id: String): AutomationRoutineEntity?

    @Upsert
    suspend fun upsertRoutine(routine: AutomationRoutineEntity)

    @Query("DELETE FROM automation_routines WHERE id = :id")
    suspend fun deleteRoutineById(id: String)

    // Smart Daily Planner Tasks
    @Query("SELECT * FROM planner_tasks ORDER BY completed ASC, COALESCE(dueAtMillis, 9223372036854775807) ASC, updatedAt DESC")
    fun observePlannerTasks(): Flow<List<PlannerTaskEntity>>

    @Query("SELECT * FROM planner_tasks ORDER BY completed ASC, updatedAt DESC")
    suspend fun getPlannerTasksOnce(): List<PlannerTaskEntity>

    @Upsert
    suspend fun upsertPlannerTask(task: PlannerTaskEntity)

    @Query("DELETE FROM planner_tasks WHERE id = :id")
    suspend fun deletePlannerTaskById(id: String)
}
