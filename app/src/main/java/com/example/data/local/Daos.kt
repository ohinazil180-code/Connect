package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatCacheDao {
    @Query("SELECT * FROM cached_chats ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeChats(): Flow<List<CachedChatEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChats(chats: List<CachedChatEntity>)

    @Query("DELETE FROM cached_chats")
    suspend fun clearAll()
}

@Dao
interface MessageCacheDao {
    @Query("SELECT * FROM cached_messages WHERE chatId = :chatId ORDER BY createdAtMillis ASC LIMIT 1000")
    fun observeMessages(chatId: String): Flow<List<CachedMessageEntity>>

    @Query("SELECT * FROM cached_messages WHERE pendingSend = 1 ORDER BY createdAtMillis ASC")
    suspend fun getPendingOutbox(): List<CachedMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<CachedMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: CachedMessageEntity)

    @Query("DELETE FROM cached_messages WHERE messageId = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("DELETE FROM cached_messages")
    suspend fun clearAll()
}

@Dao
interface UserCacheDao {
    @Query("SELECT * FROM cached_users ORDER BY name ASC")
    fun observeUsers(): Flow<List<CachedUserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsers(users: List<CachedUserEntity>)

    @Query("DELETE FROM cached_users")
    suspend fun clearAll()
}

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts")
    fun observeAllDrafts(): Flow<List<DraftEntity>>

    @Query("SELECT * FROM drafts WHERE chatId = :chatId LIMIT 1")
    suspend fun getDraft(chatId: String): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraft(draft: DraftEntity)

    @Query("DELETE FROM drafts WHERE chatId = :chatId")
    suspend fun deleteDraft(chatId: String)

    @Query("DELETE FROM drafts")
    suspend fun clearAll()
}

@Dao
interface CallHistoryCacheDao {
    @Query("SELECT * FROM cached_call_history ORDER BY createdAtMillis DESC")
    fun observeCallHistory(): Flow<List<CachedCallHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<CachedCallHistoryEntity>)

    @Query("DELETE FROM cached_call_history")
    suspend fun clearAll()
}

@Dao
interface AiMessageDao {
    @Query("SELECT * FROM ai_messages WHERE ownerUid = :ownerUid ORDER BY createdAtMillis ASC")
    fun observeMessages(ownerUid: String): Flow<List<AiMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AiMessageEntity)

    @Query("DELETE FROM ai_messages WHERE ownerUid = :ownerUid")
    suspend fun clearForUser(ownerUid: String)

    @Query("DELETE FROM ai_messages")
    suspend fun clearAll()
}
