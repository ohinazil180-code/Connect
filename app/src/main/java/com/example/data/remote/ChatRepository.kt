package com.example.data.remote

import com.example.data.local.CachedChatEntity
import com.example.data.local.CachedMessageEntity
import com.example.data.local.ChatCacheDao
import com.example.data.local.DraftDao
import com.example.data.local.DraftEntity
import com.example.data.local.MessageCacheDao
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ChatType
import com.example.data.model.GroupInvitePreview
import com.example.data.model.GroupRoleMode
import com.example.data.model.MessageType
import com.example.data.model.TypingStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ChatRepository(
    private val db: FirebaseFirestore,
    private val chatCacheDao: ChatCacheDao,
    private val messageCacheDao: MessageCacheDao,
    private val draftDao: DraftDao
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    fun observeChats(): Flow<List<ChatThread>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snapshot ->
                    val threads = snapshot.toObjects(
                        ChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ChatThread> { it.isPinnedFor(uid) }
                            .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    )
                    chatCacheDao.upsertChats(
                        threads.map { chat ->
                            CachedChatEntity(
                                chatId = chat.id,
                                type = chat.type,
                                title = chat.name ?: "",
                                subtitle = chat.description ?: "",
                                photoUrl = chat.photoUrl,
                                lastMessageText = chat.lastMessageText ?: "",
                                lastMessageType = chat.lastMessageType ?: MessageType.TEXT.key,
                                updatedAtMillis = chat.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                unreadCount = 0,
                                pinned = chat.isPinnedFor(uid),
                                muted = chat.isMutedFor(uid),
                                archived = chat.isArchivedFor(uid)
                            )
                        }
                    )
                    threads
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChat(chatId: String): Flow<ChatThread?> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || chatId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "chats/$chatId"
        emitAll(
            db.collection("chats").document(chatId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        ChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    fun observeCachedChats(): Flow<List<CachedChatEntity>> = chatCacheDao.observeChats()

    fun observeAllDrafts(): Flow<Map<String, String>> = draftDao.observeAllDrafts()
        .map { list -> list.associate { it.chatId to it.text } }

    suspend fun saveDraft(chatId: String, text: String) {
        if (text.isBlank()) {
            draftDao.deleteDraft(chatId)
        } else {
            draftDao.upsertDraft(DraftEntity(chatId, text, System.currentTimeMillis()))
        }
    }

    fun observeMessages(chatId: String, pageSize: Long = 30L): Flow<List<ChatMessage>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || chatId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    val sortedAll = snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<ChatMessage> { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                            .thenBy { it.id }
                    )
                    val list = if (sortedAll.size > pageSize.toInt()) {
                        sortedAll.takeLast(pageSize.toInt())
                    } else {
                        sortedAll
                    }
                    messageCacheDao.upsertMessages(
                        list.map { msg ->
                            CachedMessageEntity(
                                messageId = msg.id,
                                chatId = chatId,
                                senderId = msg.senderId,
                                memberUidsCsv = msg.memberUids.joinToString(","),
                                type = msg.type,
                                text = msg.text,
                                mediaUrl = msg.mediaUrl,
                                mediaName = msg.mediaName,
                                mediaSize = msg.mediaSize,
                                replyToId = msg.replyToId,
                                replyToText = msg.replyToText,
                                replyToSender = msg.replyToSender,
                                forwarded = msg.forwarded,
                                edited = msg.edited,
                                deletedForAll = msg.deletedForAll,
                                pendingSend = false,
                                sendFailed = false,
                                createdAtMillis = msg.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    )
                    list
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCachedMessages(chatId: String): Flow<List<CachedMessageEntity>> =
        messageCacheDao.observeMessages(chatId)

    fun observeTyping(chatId: String): Flow<List<TypingStatus>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || chatId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chats/$chatId/typing"
        emitAll(
            db.collection("chats").document(chatId).collection("typing")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TypingStatus::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.uid != uid && it.typing }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    suspend fun setTyping(chatId: String, senderName: String, memberUids: List<String>, typing: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (chatId.isBlank() || memberUids.isEmpty()) return
        val docRef = db.collection("chats").document(chatId).collection("typing").document(uid)
        try {
            val payload = mapOf(
                "uid" to uid,
                "senderName" to senderName.take(40),
                "memberUids" to memberUids.take(50),
                "typing" to typing,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    suspend fun getOrCreateDirectChat(peerUid: String): Result<String> {
        val path = "chats"
        return try {
            val uid = requireUserId()
            if (peerUid.isBlank()) {
                return Result.failure(IllegalArgumentException("Invalid recipient."))
            }
            val participants = listOf(uid, peerUid).distinct().sorted()
            val deterministicId = if (participants.size == 1) {
                "dm_${participants[0].take(20)}_${participants[0].take(20)}"
            } else {
                "dm_${participants[0].take(20)}_${participants[1].take(20)}"
            }

            // 1. Check via list query first (safe even if deterministic doc doesn't exist yet)
            val existingSnap = try {
                db.collection("chats")
                    .whereArrayContains("participants", uid)
                    .get()
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val existingMatch = existingSnap?.documents?.firstOrNull { doc ->
                val type = doc.getString("type")
                val members = (doc.get("participants") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                doc.id == deterministicId || (
                    type == ChatType.DIRECT.key &&
                        if (peerUid == uid) members.size == 1 && uid in members
                        else peerUid in members && members.size == 2
                    )
            }
            if (existingMatch != null) {
                return Result.success(existingMatch.id)
            }

            // 2. Try creating (or verifying) deterministic DM document
            val docRef = db.collection("chats").document(deterministicId)
            val snap = try {
                docRef.get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (snap == null || !snap.exists()) {
                val payload = mapOf(
                    "type" to ChatType.DIRECT.key,
                    "participants" to participants,
                    "admins" to participants,
                    "createdBy" to uid,
                    "inviteEnabled" to false,
                    "editInfoMode" to GroupRoleMode.ADMINS.key,
                    "sendMessagesMode" to GroupRoleMode.EVERYONE.key,
                    "archivedBy" to emptyList<String>(),
                    "pinnedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "acceptedBy" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                try {
                    chatCacheDao.upsertChats(
                        listOf(
                            CachedChatEntity(
                                chatId = deterministicId,
                                type = ChatType.DIRECT.key,
                                title = "",
                                subtitle = "",
                                photoUrl = null,
                                lastMessageText = "",
                                lastMessageType = MessageType.TEXT.key,
                                updatedAtMillis = System.currentTimeMillis(),
                                unreadCount = 0,
                                pinned = false,
                                muted = false,
                                archived = false
                            )
                        )
                    )
                } catch (_: Exception) {
                }
            }
            Result.success(deterministicId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        name: String,
        description: String?,
        photoUrl: String?,
        memberUids: List<String>,
        creatorName: String
    ): Result<String> {
        val cleanName = name.trim()
        if (cleanName.length !in 1..50) {
            return Result.failure(IllegalArgumentException("Group name must be 1 to 50 characters"))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val allParticipants = (listOf(uid) + memberUids).distinct().take(50)
        if (allParticipants.size < 2) {
            return Result.failure(IllegalArgumentException("Select at least 1 other member"))
        }
        val chatId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val inviteCode = UUID.randomUUID().toString().replace("-", "").take(10)
        val chatPath = "chats/$chatId"
        return try {
            val chatPayload = mapOf(
                "type" to ChatType.GROUP.key,
                "participants" to allParticipants,
                "admins" to listOf(uid),
                "createdBy" to uid,
                "name" to cleanName,
                "description" to description?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "photoUrl" to photoUrl?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                "inviteCode" to inviteCode,
                "inviteEnabled" to true,
                "editInfoMode" to GroupRoleMode.ADMINS.key,
                "sendMessagesMode" to GroupRoleMode.EVERYONE.key,
                "lastMessageText" to "$creatorName created group \"$cleanName\"",
                "lastMessageType" to MessageType.SYSTEM.key,
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "archivedBy" to emptyList<String>(),
                "pinnedBy" to emptyList<String>(),
                "mutedBy" to emptyList<String>(),
                "acceptedBy" to allParticipants,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val chatRef = db.collection("chats").document(chatId)
            val msgId = "sys_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val sysMsgRef = chatRef.collection("messages").document(msgId)
            val sysPayload = mapOf(
                "senderId" to uid,
                "memberUids" to allParticipants,
                "type" to MessageType.SYSTEM.key,
                "text" to "$creatorName created group \"$cleanName\"",
                "forwarded" to false,
                "edited" to false,
                "deletedForAll" to false,
                "reactions" to emptyMap<String, String>(),
                "deliveredTo" to listOf(uid),
                "readBy" to listOf(uid),
                "deletedFor" to emptyList<String>(),
                "starredBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val inviteRef = db.collection("groupInvites").document(inviteCode)
            val invitePayload = mapOf(
                "code" to inviteCode,
                "chatId" to chatId,
                "adminUid" to uid,
                "name" to cleanName,
                "description" to description?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "photoUrl" to photoUrl?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                "memberCount" to allParticipants.size.toLong(),
                "enabled" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            chatRef.set(chatPayload).await()
            sysMsgRef.set(sysPayload).await()
            inviteRef.set(invitePayload).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, chatPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatId: String,
        memberUids: List<String>,
        text: String,
        type: MessageType = MessageType.TEXT,
        mediaUrl: String? = null,
        mediaName: String? = null,
        mediaSize: Long? = null,
        replyTo: ChatMessage? = null,
        replyToSenderName: String? = null,
        forwarded: Boolean = false,
        callId: String? = null
    ): Result<String> {
        val cleanText = text.trim().take(4000)
        if (type == MessageType.TEXT && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message text cannot be empty"))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeMembers = (memberUids + uid).distinct().take(50)
        val msgId = "msg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val nowMillis = System.currentTimeMillis()

        // 1. Optimistically enqueue into Room cache (CLOCK / pendingSend = true)
        val cachedEntity = CachedMessageEntity(
            messageId = msgId,
            chatId = chatId,
            senderId = uid,
            memberUidsCsv = safeMembers.joinToString(","),
            type = type.key,
            text = cleanText,
            mediaUrl = mediaUrl,
            mediaName = mediaName,
            mediaSize = mediaSize,
            replyToId = replyTo?.id,
            replyToText = replyTo?.text?.take(300),
            replyToSender = replyToSenderName?.take(50),
            forwarded = forwarded,
            edited = false,
            deletedForAll = false,
            pendingSend = true,
            sendFailed = false,
            createdAtMillis = nowMillis
        )
        messageCacheDao.upsertMessage(cachedEntity)

        val msgPath = "chats/$chatId/messages/$msgId"
        return try {
            val payload = mapOf(
                "senderId" to uid,
                "memberUids" to safeMembers,
                "type" to type.key,
                "text" to cleanText,
                "mediaUrl" to mediaUrl?.take(2000),
                "mediaName" to mediaName?.take(256),
                "mediaSize" to mediaSize,
                "replyToId" to replyTo?.id,
                "replyToText" to replyTo?.text?.take(300),
                "replyToSender" to replyToSenderName?.take(50),
                "forwarded" to forwarded,
                "edited" to false,
                "reactions" to emptyMap<String, String>(),
                "deliveredTo" to listOf(uid),
                "readBy" to listOf(uid),
                "deletedFor" to emptyList<String>(),
                "starredBy" to emptyList<String>(),
                "deletedForAll" to false,
                "callId" to callId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val chatRef = db.collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document(msgId)
            msgRef.set(payload).await()

            val previewText = when (type) {
                MessageType.IMAGE -> if (cleanText.isNotEmpty()) cleanText else "Photo"
                MessageType.VIDEO -> if (cleanText.isNotEmpty()) cleanText else "Video"
                MessageType.DOCUMENT -> mediaName ?: "Document"
                MessageType.CALL -> cleanText.ifEmpty { "Call" }
                else -> cleanText
            }.take(500)

            chatRef.update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to type.key,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            messageCacheDao.upsertMessage(cachedEntity.copy(pendingSend = false, sendFailed = false))
            draftDao.deleteDraft(chatId)
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            messageCacheDao.upsertMessage(cachedEntity.copy(pendingSend = true, sendFailed = true))
            handleFirestoreError(e, OperationType.CREATE, msgPath)
            Result.failure(e)
        }
    }

    suspend fun flushOutboxQueue() {
        val uid = auth.currentUser?.uid ?: return
        val pending = messageCacheDao.getPendingOutbox()
        for (item in pending) {
            val members = item.memberUidsCsv.split(",").filter { it.isNotBlank() }.ifEmpty { listOf(uid) }
            try {
                val payload = mapOf(
                    "senderId" to uid,
                    "memberUids" to members,
                    "type" to item.type,
                    "text" to item.text,
                    "mediaUrl" to item.mediaUrl,
                    "mediaName" to item.mediaName,
                    "mediaSize" to item.mediaSize,
                    "replyToId" to item.replyToId,
                    "replyToText" to item.replyToText,
                    "replyToSender" to item.replyToSender,
                    "forwarded" to item.forwarded,
                    "edited" to false,
                    "reactions" to emptyMap<String, String>(),
                    "deliveredTo" to listOf(uid),
                    "readBy" to listOf(uid),
                    "deletedFor" to emptyList<String>(),
                    "starredBy" to emptyList<String>(),
                    "deletedForAll" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                db.collection("chats").document(item.chatId)
                    .collection("messages").document(item.messageId)
                    .set(payload).await()
                messageCacheDao.upsertMessage(item.copy(pendingSend = false, sendFailed = false))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    suspend fun markMessagesDeliveredAndRead(chatId: String, messages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        for (msg in messages) {
            if (msg.senderId == uid) continue
            val needsDeliver = uid !in msg.deliveredTo
            val needsRead = readReceiptsEnabled && uid !in msg.readBy
            if (!needsDeliver && !needsRead) continue
            try {
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (needsDeliver) updates["deliveredTo"] = FieldValue.arrayUnion(uid)
                if (needsRead) updates["readBy"] = FieldValue.arrayUnion(uid)
                db.collection("chats").document(chatId).collection("messages").document(msg.id)
                    .update(updates).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    suspend fun reactToMessage(chatId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
            db.collection("chats").document(chatId).collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        val cleanText = newText.trim().take(4000)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to cleanText,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForMe(chatId: String, messageId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/$chatId/messages/$messageId"
        return try {
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deletedFor" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deletedForAll" to true,
                        "text" to "This message was deleted",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val starred = uid in message.starredBy
        val op = if (starred) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            db.collection("chats").document(chatId).collection("messages").document(message.id)
                .update(
                    mapOf(
                        "starredBy" to op,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pinMessage(chatId: String, messageId: String?): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "pinnedMessageId" to (messageId ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChatFlag(chatId: String, field: String, enable: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/$chatId"
        return try {
            val op = if (enable) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
            db.collection("chats").document(chatId).update(
                mapOf(
                    field to op,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(chatId: String, name: String, description: String?, photoUrl: String?): Result<Unit> {
        val cleanName = name.trim()
        if (cleanName.length !in 1..50) return Result.failure(IllegalArgumentException("Name 1-50 chars required"))
        val path = "chats/$chatId"
        return try {
            requireUserId()
            val updates = mapOf(
                "name" to cleanName,
                "description" to (description?.trim()?.take(300) ?: ""),
                "photoUrl" to photoUrl?.take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("chats").document(chatId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupPermissions(
        chatId: String,
        editInfoMode: GroupRoleMode,
        sendMessagesMode: GroupRoleMode,
        inviteEnabled: Boolean,
        inviteCode: String?
    ): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "editInfoMode" to editInfoMode.key,
                    "sendMessagesMode" to sendMessagesMode.key,
                    "inviteEnabled" to inviteEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!inviteCode.isNullOrBlank()) {
                val invRef = db.collection("groupInvites").document(inviteCode)
                if (invRef.get().await().exists()) {
                    invRef.update(
                        mapOf(
                            "enabled" to inviteEnabled,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun promoteOrRemoveGroupMember(
        chat: ChatThread,
        targetUid: String,
        makeAdmin: Boolean? = null,
        removeMember: Boolean = false
    ): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            requireUserId()
            val newParticipants = if (removeMember) chat.participants.filter { it != targetUid } else chat.participants
            val newAdmins = when {
                removeMember -> chat.admins.filter { it != targetUid }
                makeAdmin == true -> (chat.admins + targetUid).distinct()
                makeAdmin == false -> chat.admins.filter { it != targetUid }
                else -> chat.admins
            }.ifEmpty { listOfNotNull(newParticipants.firstOrNull()) }

            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participants" to newParticipants,
                    "admins" to newAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addGroupMembers(chat: ChatThread, addedUids: List<String>): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            requireUserId()
            val merged = (chat.participants + addedUids).distinct().take(50)
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participants" to merged,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun exitGroup(chat: ChatThread): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/${chat.id}"
        return try {
            val remaining = chat.participants.filter { it != uid }
            val remainingAdmins = chat.admins.filter { it != uid }
                .ifEmpty { listOfNotNull(remaining.firstOrNull()) }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "participants" to remaining,
                    "admins" to remainingAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchGroupInvitePreview(code: String): Result<GroupInvitePreview?> {
        val path = "groupInvites/$code"
        return try {
            requireUserId()
            val snap = db.collection("groupInvites").document(code).get().await()
            val preview = snap.toObject(GroupInvitePreview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(preview)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinGroupViaInvite(chatId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "chats/$chatId"
        return try {
            db.collection("chats").document(chatId).update(
                mapOf(
                    "participants" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
