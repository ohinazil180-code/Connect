package com.example.data.remote

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.CachedCallHistoryEntity
import com.example.data.local.CallHistoryCacheDao
import com.example.data.model.CallDirection
import com.example.data.model.CallHistoryEntry
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.MessageType
import com.example.util.StreamTokenGenerator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import io.getstream.video.android.core.Call
import io.getstream.video.android.core.GEO
import io.getstream.video.android.core.StreamVideo
import io.getstream.video.android.core.StreamVideoBuilder
import io.getstream.video.android.model.User as StreamUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class AudioOutputOption(
    val id: String,
    val label: String,
    val kind: AudioRouteKind
)

enum class AudioRouteKind {
    SPEAKER,
    EARPIECE,
    BLUETOOTH,
    WIRED
}

class CallRepository(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val callHistoryCacheDao: CallHistoryCacheDao,
    private val chatRepository: ChatRepository
) {
    private val auth = Firebase.auth
    val webRtcManager: WebRtcCallManager = WebRtcCallManager(appContext, db)

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    @Volatile
    private var resolvedStreamApiKey: String? = null
    private val streamInitMutex = Mutex()

    fun isStreamConfigured(): Boolean {
        val localKey = BuildConfig.STREAM_API_KEY
        val effective = resolvedStreamApiKey ?: localKey
        return effective.isNotBlank() && effective != "STREAM_API_KEY_DEFAULT_VALUE"
    }

    suspend fun ensureStreamInitialized(uid: String, name: String, photoUrl: String?): StreamVideo? {
        return streamInitMutex.withLock {
            try {
                if (StreamVideo.isInstalled) {
                    StreamVideo.instance()
                } else {
                    val firebaseIdToken = try {
                        auth.currentUser?.getIdToken(false)?.await()?.token
                    } catch (_: Exception) {
                        null
                    }
                    val tokenResult = withTimeoutOrNull(9_000L) {
                        StreamTokenGenerator.fetchOrGenerateTokenWithConfig(
                            userId = uid,
                            appSecret = BuildConfig.STREAM_APP_SECRET,
                            firebaseIdToken = firebaseIdToken
                        )
                    } ?: return@withLock null
                    val apiKey = tokenResult.apiKey?.takeIf { it.isNotBlank() }
                        ?: BuildConfig.STREAM_API_KEY.takeIf { it.isNotBlank() && it != "STREAM_API_KEY_DEFAULT_VALUE" }
                    if (apiKey.isNullOrBlank()) {
                        Log.w("CallRepo", "Stream API key not configured locally or returned by token server")
                        return@withLock null
                    }
                    resolvedStreamApiKey = apiKey
                    val streamUser = StreamUser(
                        id = uid,
                        name = name.ifBlank { "Friend" },
                        image = photoUrl ?: ""
                    )
                    StreamVideoBuilder(
                        context = appContext,
                        apiKey = apiKey,
                        user = streamUser,
                        token = tokenResult.token,
                        geo = GEO.GlobalEdgeNetwork
                    ).build()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("CallRepo", "StreamVideo initialization skipped/failed: ${e.message}")
                null
            }
        }
    }

    fun getStreamCall(callId: String): Call? {
        return try {
            if (!StreamVideo.isInstalled) null else StreamVideo.instance().call("default", callId)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun startStreamCall(
        callId: String,
        participantIds: List<String>,
        isVideo: Boolean
    ): Call? {
        if (!StreamVideo.isInstalled) {
            val user = auth.currentUser
            if (user != null) {
                ensureStreamInitialized(
                    uid = user.uid,
                    name = user.displayName ?: user.email?.substringBefore("@") ?: "Friend",
                    photoUrl = user.photoUrl?.toString()
                )
            }
        }
        val call = getStreamCall(callId) ?: return null
        return try {
            val createRes = call.create(memberIds = participantIds)
            if (createRes.isSuccess) {
                call.ring()
            }
            val joinRes = call.join(create = true)
            if (!joinRes.isSuccess) {
                Log.w("CallRepo", "Stream join failed on startStreamCall; using WebRTC fallback")
                return null
            }
            call.microphone.setEnabled(true)
            call.camera.setEnabled(isVideo)
            call
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CallRepo", "Stream call setup issue: ${e.message}")
            null
        }
    }

    suspend fun joinStreamCall(callId: String, isVideo: Boolean): Call? {
        if (!StreamVideo.isInstalled) {
            val user = auth.currentUser
            if (user != null) {
                ensureStreamInitialized(
                    uid = user.uid,
                    name = user.displayName ?: user.email?.substringBefore("@") ?: "Friend",
                    photoUrl = user.photoUrl?.toString()
                )
            }
        }
        val call = getStreamCall(callId) ?: return null
        return try {
            val joinRes = call.join(create = true)
            if (!joinRes.isSuccess) {
                Log.w("CallRepo", "Stream join failed on joinStreamCall; using WebRTC fallback")
                return null
            }
            call.microphone.setEnabled(true)
            call.camera.setEnabled(isVideo)
            call
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CallRepo", "Stream join issue: ${e.message}")
            null
        }
    }

    suspend fun leaveStreamCall(callId: String) {
        try {
            getStreamCall(callId)?.leave()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun observeActiveCallsForUser(): Flow<List<CallRecord>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CallRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter {
                        it.status == CallStatus.RINGING.key || it.status == CallStatus.ACTIVE.key
                    }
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

    fun observeCallDocument(callId: String): Flow<CallRecord?> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || callId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        CallRecord::class.java,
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
                    throw error
                }
        )
    }

    fun observeCallHistory(): Flow<List<CallHistoryEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "callHistory/$uid/entries"
        emitAll(
            db.collection("callHistory").document(uid).collection("entries")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    val entries = snapshot.toObjects(
                        CallHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { !it.hidden }
                    callHistoryCacheDao.upsertAll(
                        entries.map {
                            CachedCallHistoryEntity(
                                entryId = it.id,
                                callId = it.callId,
                                chatId = it.chatId,
                                peerUid = it.peerUid,
                                peerName = it.peerName,
                                peerPhotoUrl = it.peerPhotoUrl,
                                direction = it.direction,
                                callType = it.callType,
                                groupCall = it.groupCall,
                                durationSec = it.durationSec,
                                createdAtMillis = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    )
                    entries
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

    fun observeCachedCallHistory(): Flow<List<CachedCallHistoryEntity>> =
        callHistoryCacheDao.observeCallHistory()

    private val rtdb: com.google.firebase.database.FirebaseDatabase by lazy {
        try {
            com.google.firebase.database.FirebaseDatabase.getInstance("https://gen-lang-client-0821515368-default-rtdb.firebaseio.com")
        } catch (_: Exception) {
            com.google.firebase.database.FirebaseDatabase.getInstance()
        }
    }

    suspend fun createCallRecord(
        chatId: String,
        callType: CallType,
        groupCall: Boolean,
        participants: List<String>
    ): kotlin.Result<String> {
        val callId = "call_${chatId.take(24)}_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            val boundedParticipants = (listOf(uid) + participants).distinct().take(8)
            val payload = mapOf(
                "chatId" to chatId,
                "callType" to callType.key,
                "groupCall" to groupCall,
                "initiatorId" to uid,
                "participants" to boundedParticipants,
                "status" to CallStatus.RINGING.key,
                "durationSec" to 0L,
                "participantStates" to mapOf(uid to mapOf("joined" to true)),
                "startedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("calls").document(callId).set(payload).await()
            try {
                for (partUid in boundedParticipants) {
                    if (partUid != uid) {
                        rtdb.reference.child("ringingCalls").child(partUid).child(callId).setValue(
                            mapOf(
                                "callId" to callId,
                                "chatId" to chatId,
                                "initiatorId" to uid,
                                "callType" to callType.key,
                                "timestamp" to com.google.firebase.database.ServerValue.TIMESTAMP
                            )
                        )
                    }
                }
            } catch (_: Exception) {}
            kotlin.Result.success(callId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            kotlin.Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: CallStatus,
        durationSec: Long = 0L,
        participants: List<String>? = null
    ): kotlin.Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to status.key,
                "durationSec" to durationSec.coerceIn(0L, 86400L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == CallStatus.ACTIVE) {
                updates["answeredAt"] = FieldValue.serverTimestamp()
            }
            if (status == CallStatus.ENDED || status == CallStatus.MISSED || status == CallStatus.DECLINED) {
                updates["endedAt"] = FieldValue.serverTimestamp()
            }
            if (participants != null) {
                updates["participants"] = participants.distinct().take(8)
            }
            db.collection("calls").document(callId).update(updates).await()
            if (status != CallStatus.RINGING) {
                try {
                    rtdb.reference.child("ringingCalls").child(uid).child(callId).removeValue()
                } catch (_: Exception) {}
            }
            kotlin.Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            kotlin.Result.failure(e)
        }
    }

    suspend fun logCallHistoryAndChatEvent(
        callId: String,
        chatId: String,
        memberUids: List<String>,
        peerUid: String?,
        peerName: String,
        peerPhotoUrl: String?,
        direction: CallDirection,
        callType: CallType,
        groupCall: Boolean,
        durationSec: Long,
        emitChatEvent: Boolean = true
    ): kotlin.Result<Unit> {
        val uid = auth.currentUser?.uid ?: return kotlin.Result.failure(IllegalStateException("Not signed in"))
        val entryId = "${callId}_${uid.take(8)}"
        val path = "callHistory/$uid/entries/$entryId"
        return try {
            val payload = mapOf(
                "callId" to callId,
                "chatId" to chatId,
                "peerUid" to peerUid,
                "peerName" to peerName.take(50).ifBlank { "Friend" },
                "peerPhotoUrl" to peerPhotoUrl?.take(1000),
                "direction" to direction.key,
                "callType" to callType.key,
                "groupCall" to groupCall,
                "durationSec" to durationSec.coerceAtLeast(0L),
                "hidden" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("callHistory").document(uid).collection("entries").document(entryId).set(payload).await()

            if (emitChatEvent) {
                val label = when (direction) {
                    CallDirection.MISSED -> if (callType == CallType.VIDEO) "Missed video call" else "Missed audio call"
                    else -> {
                        val kindLabel = if (callType == CallType.VIDEO) "Video call" else "Audio call"
                        if (durationSec > 0) "$kindLabel · ${durationSec / 60}m ${durationSec % 60}s" else kindLabel
                    }
                }
                chatRepository.sendMessage(
                    chatId = chatId,
                    memberUids = memberUids,
                    text = label,
                    type = MessageType.CALL,
                    callId = callId
                )
            }
            kotlin.Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            kotlin.Result.failure(e)
        }
    }

    suspend fun hideCallHistoryEntry(entryId: String): kotlin.Result<Unit> {
        val uid = auth.currentUser?.uid ?: return kotlin.Result.failure(IllegalStateException("Not signed in"))
        val path = "callHistory/$uid/entries/$entryId"
        return try {
            db.collection("callHistory").document(uid).collection("entries").document(entryId)
                .update("hidden", true).await()
            kotlin.Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            kotlin.Result.failure(e)
        }
    }

    fun getAvailableAudioOutputs(): List<AudioOutputOption> {
        val options = mutableListOf(
            AudioOutputOption("earpiece", "Earpiece", AudioRouteKind.EARPIECE),
            AudioOutputOption("speaker", "Phone speaker", AudioRouteKind.SPEAKER)
        )
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null) {
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            devices.forEach { device ->
                when (device.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> {
                        val label = device.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth audio"
                        if (options.none { it.kind == AudioRouteKind.BLUETOOTH }) {
                            options.add(AudioOutputOption("bluetooth", "Bluetooth ($label)", AudioRouteKind.BLUETOOTH))
                        }
                    }
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_USB_HEADSET -> {
                        if (options.none { it.kind == AudioRouteKind.WIRED }) {
                            options.add(AudioOutputOption("wired", "Wired headset", AudioRouteKind.WIRED))
                        }
                    }
                }
            }
        }
        return options
    }

    fun applyAudioOutput(kind: AudioRouteKind) {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            when (kind) {
                AudioRouteKind.SPEAKER -> {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = true
                }
                AudioRouteKind.EARPIECE,
                AudioRouteKind.WIRED -> {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                }
                AudioRouteKind.BLUETOOTH -> {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val bt = audioManager.availableCommunicationDevices
                            .firstOrNull {
                                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                            }
                        if (bt != null) audioManager.setCommunicationDevice(bt)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
}
