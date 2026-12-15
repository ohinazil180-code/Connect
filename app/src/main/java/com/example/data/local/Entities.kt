package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_chats")
data class CachedChatEntity(
    @PrimaryKey val chatId: String,
    val type: String,
    val title: String,
    val subtitle: String,
    val photoUrl: String?,
    val lastMessageText: String,
    val lastMessageType: String,
    val updatedAtMillis: Long,
    val unreadCount: Int,
    val pinned: Boolean,
    val muted: Boolean,
    val archived: Boolean
)

@Entity(tableName = "cached_messages")
data class CachedMessageEntity(
    @PrimaryKey val messageId: String,
    val chatId: String,
    val senderId: String,
    val memberUidsCsv: String,
    val type: String,
    val text: String,
    val mediaUrl: String?,
    val mediaName: String?,
    val mediaSize: Long?,
    val replyToId: String?,
    val replyToText: String?,
    val replyToSender: String?,
    val forwarded: Boolean,
    val edited: Boolean,
    val deletedForAll: Boolean,
    val pendingSend: Boolean,
    val sendFailed: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "cached_users")
data class CachedUserEntity(
    @PrimaryKey val uid: String,
    val name: String,
    val username: String?,
    val photoUrl: String?,
    val bio: String?,
    val online: Boolean,
    val lastSeenMillis: Long
)

@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey val chatId: String,
    val text: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_call_history")
data class CachedCallHistoryEntity(
    @PrimaryKey val entryId: String,
    val callId: String,
    val chatId: String,
    val peerUid: String?,
    val peerName: String,
    val peerPhotoUrl: String?,
    val direction: String,
    val callType: String,
    val groupCall: Boolean,
    val durationSec: Long,
    val createdAtMillis: Long
)

@Entity(tableName = "ai_messages")
data class AiMessageEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val role: String,
    val text: String,
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val attachmentUri: String? = null,
    val attachmentSizeBytes: Long? = null,
    val isError: Boolean = false,
    val createdAtMillis: Long
)
