package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedChatEntity::class,
        CachedMessageEntity::class,
        CachedUserEntity::class,
        DraftEntity::class,
        CachedCallHistoryEntity::class,
        AiMessageEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatCacheDao(): ChatCacheDao
    abstract fun messageCacheDao(): MessageCacheDao
    abstract fun userCacheDao(): UserCacheDao
    abstract fun draftDao(): DraftDao
    abstract fun callHistoryCacheDao(): CallHistoryCacheDao
    abstract fun aiMessageDao(): AiMessageDao

    suspend fun clearUserSessionData() {
        chatCacheDao().clearAll()
        messageCacheDao().clearAll()
        userCacheDao().clearAll()
        draftDao().clearAll()
        callHistoryCacheDao().clearAll()
        aiMessageDao().clearAll()
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "saffatchat_cache.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
