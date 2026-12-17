package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MemoryEntity::class,
        ConversationEntity::class,
        ChatMessageEntity::class,
        FavoriteEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TouchAiDatabase : RoomDatabase() {
    abstract fun touchAiDao(): TouchAiDao

    companion object {
        @Volatile
        private var INSTANCE: TouchAiDatabase? = null

        fun getInstance(context: Context): TouchAiDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TouchAiDatabase::class.java,
                    "touch_ai_assistant.db"
                ).fallbackToDestructiveMigration(false).build().also { INSTANCE = it }
            }
    }
}
