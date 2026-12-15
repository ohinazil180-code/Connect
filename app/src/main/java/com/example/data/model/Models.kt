package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class PrivacyAudience(val key: String) {
    EVERYONE("everyone"),
    CONTACTS("contacts"),
    NOBODY("nobody");

    companion object {
        fun fromKey(raw: String?): PrivacyAudience =
            entries.firstOrNull { it.key == raw } ?: EVERYONE
    }
}

enum class ChatType(val key: String) {
    DIRECT("direct"),
    GROUP("group");

    companion object {
        fun fromKey(raw: String?): ChatType = entries.firstOrNull { it.key == raw } ?: DIRECT
    }
}

enum class MessageType(val key: String) {
    TEXT("text"),
    IMAGE("image"),
    VIDEO("video"),
    DOCUMENT("document"),
    AUDIO("audio"),
    SYSTEM("system"),
    CALL("call");

    companion object {
        fun fromKey(raw: String?): MessageType = entries.firstOrNull { it.key == raw } ?: TEXT
    }
}

enum class CallType(val key: String) {
    AUDIO("audio"),
    VIDEO("video");

    companion object {
        fun fromKey(raw: String?): CallType = entries.firstOrNull { it.key == raw } ?: AUDIO
    }
}

enum class CallStatus(val key: String) {
    RINGING("ringing"),
    ACTIVE("active"),
    ENDED("ended"),
    MISSED("missed"),
    DECLINED("declined");

    companion object {
        fun fromKey(raw: String?): CallStatus = entries.firstOrNull { it.key == raw } ?: ENDED
    }
}

enum class CallDirection(val key: String) {
    INCOMING("incoming"),
    OUTGOING("outgoing"),
    MISSED("missed");

    companion object {
        fun fromKey(raw: String?): CallDirection = entries.firstOrNull { it.key == raw } ?: OUTGOING
    }
}

enum class GroupRoleMode(val key: String) {
    EVERYONE("everyone"),
    ADMINS("admins");

    companion object {
        fun fromKey(raw: String?): GroupRoleMode = entries.firstOrNull { it.key == raw } ?: ADMINS
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String? = null,
    val name: String = "",
    val username: String? = null,
    val photoUrl: String? = null,
    val bio: String? = null,
    val online: Boolean = true,
    val lastSeen: Timestamp? = null,
    val privacy: Map<String, Any> = defaultPrivacyMap(),
    val blocked: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun readReceiptsEnabled(): Boolean = privacy["readReceipts"] as? Boolean ?: true
    fun onlineStatusEnabled(): Boolean = privacy["onlineStatus"] as? Boolean ?: true
    fun lastSeenAudience(): PrivacyAudience = PrivacyAudience.fromKey(privacy["lastSeen"] as? String)
    fun photoAudience(): PrivacyAudience = PrivacyAudience.fromKey(privacy["photo"] as? String)
    fun aboutAudience(): PrivacyAudience = PrivacyAudience.fromKey(privacy["about"] as? String)
    fun addToGroupsAudience(): PrivacyAudience = PrivacyAudience.fromKey(privacy["addToGroups"] as? String)
    fun whoCanCallAudience(): PrivacyAudience = PrivacyAudience.fromKey(privacy["whoCanCall"] as? String)

    companion object {
        fun defaultPrivacyMap(): Map<String, Any> = mapOf(
            "lastSeen" to PrivacyAudience.EVERYONE.key,
            "photo" to PrivacyAudience.EVERYONE.key,
            "about" to PrivacyAudience.EVERYONE.key,
            "addToGroups" to PrivacyAudience.EVERYONE.key,
            "whoCanCall" to PrivacyAudience.EVERYONE.key,
            "readReceipts" to true,
            "onlineStatus" to true
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserDirectoryEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val name: String = "",
    val nameLower: String = "",
    val username: String? = null,
    val photoUrl: String? = null,
    val bio: String? = null,
    val online: Boolean = false,
    val discoverable: Boolean = true,
    val privacyLastSeen: String = PrivacyAudience.EVERYONE.key,
    val privacyPhoto: String = PrivacyAudience.EVERYONE.key,
    val privacyAbout: String = PrivacyAudience.EVERYONE.key,
    val privacyAddToGroups: String = PrivacyAudience.EVERYONE.key,
    val privacyWhoCanCall: String = PrivacyAudience.EVERYONE.key,
    val privacyOnlineStatus: Boolean = true,
    val lastSeen: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val type: String = ChatType.DIRECT.key,
    val participants: List<String> = emptyList(),
    val admins: List<String> = emptyList(),
    val createdBy: String = "",
    val name: String? = null,
    val description: String? = null,
    val photoUrl: String? = null,
    val inviteCode: String? = null,
    val inviteEnabled: Boolean = false,
    val editInfoMode: String = GroupRoleMode.ADMINS.key,
    val sendMessagesMode: String = GroupRoleMode.EVERYONE.key,
    val lastMessageText: String? = null,
    val lastMessageType: String? = null,
    val lastMessageSenderId: String? = null,
    val lastMessageAt: Timestamp? = null,
    val activeCallId: String? = null,
    val pinnedMessageId: String? = null,
    val archivedBy: List<String> = emptyList(),
    val pinnedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    val acceptedBy: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun chatTypeEnum(): ChatType = ChatType.fromKey(type)
    fun isGroupChat(): Boolean = chatTypeEnum() == ChatType.GROUP
    fun isArchivedFor(uid: String): Boolean = uid in archivedBy
    fun isPinnedFor(uid: String): Boolean = uid in pinnedBy
    fun isMutedFor(uid: String): Boolean = uid in mutedBy
    fun isAcceptedFor(uid: String): Boolean = isGroupChat() || uid == createdBy || uid in acceptedBy
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val type: String = MessageType.TEXT.key,
    val text: String = "",
    val mediaUrl: String? = null,
    val mediaName: String? = null,
    val mediaSize: Long? = null,
    val thumbnailUrl: String? = null,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val replyToSender: String? = null,
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val deliveredTo: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val deletedFor: List<String> = emptyList(),
    val starredBy: List<String> = emptyList(),
    val deletedForAll: Boolean = false,
    val callId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun messageTypeEnum(): MessageType = MessageType.fromKey(type)
}

@Keep
@IgnoreExtraProperties
data class TypingStatus(
    @DocumentId val id: String = "",
    val uid: String = "",
    val senderName: String? = null,
    val memberUids: List<String> = emptyList(),
    val typing: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupInvitePreview(
    @DocumentId val id: String = "",
    val code: String = "",
    val chatId: String = "",
    val adminUid: String = "",
    val name: String = "",
    val description: String? = null,
    val photoUrl: String? = null,
    val memberCount: Long = 1L,
    val enabled: Boolean = true,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val callType: String = CallType.AUDIO.key,
    val groupCall: Boolean = false,
    val initiatorId: String = "",
    val participants: List<String> = emptyList(),
    val status: String = CallStatus.RINGING.key,
    val durationSec: Long = 0L,
    val participantStates: Map<String, Any> = emptyMap(),
    val startedAt: Timestamp? = null,
    val answeredAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallHistoryEntry(
    @DocumentId val id: String = "",
    val callId: String = "",
    val chatId: String = "",
    val peerUid: String? = null,
    val peerName: String = "",
    val peerPhotoUrl: String? = null,
    val direction: String = CallDirection.OUTGOING.key,
    val callType: String = CallType.AUDIO.key,
    val groupCall: Boolean = false,
    val durationSec: Long = 0L,
    val hidden: Boolean = false,
    val createdAt: Timestamp? = null
)
