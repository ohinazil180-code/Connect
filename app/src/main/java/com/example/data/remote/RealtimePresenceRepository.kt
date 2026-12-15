package com.example.data.remote

import android.util.Log
import com.example.data.model.TypingStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class RtdbPresenceState(
    val online: Boolean = false,
    val lastSeenMillis: Long = 0L
)

class RealtimePresenceRepository {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val rtdb: FirebaseDatabase by lazy {
        try {
            FirebaseDatabase.getInstance("https://gen-lang-client-0821515368-default-rtdb.firebaseio.com")
        } catch (_: Exception) {
            FirebaseDatabase.getInstance()
        }
    }

    private var activeUid: String? = null
    private var connectedListener: ValueEventListener? = null

    fun startPresenceTracking(uid: String) {
        if (uid.isBlank()) return
        stopPresenceTracking()
        activeUid = uid
        try {
            val userPresenceRef = rtdb.getReference("presence").child(uid)
            val connectedRef = rtdb.getReference(".info/connected")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected = snapshot.getValue(Boolean::class.java) ?: false
                    if (connected) {
                        val offlinePayload = mapOf(
                            "online" to false,
                            "lastSeen" to ServerValue.TIMESTAMP
                        )
                        val onlinePayload = mapOf(
                            "online" to true,
                            "lastSeen" to ServerValue.TIMESTAMP
                        )
                        userPresenceRef.onDisconnect().setValue(offlinePayload)
                        userPresenceRef.setValue(onlinePayload)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w("RTDB", "Presence connection listener cancelled: ${error.message}")
                }
            }
            connectedListener = listener
            connectedRef.addValueEventListener(listener)
        } catch (e: Exception) {
            Log.w("RTDB", "startPresenceTracking skipped: ${e.message}")
        }
    }

    fun stopPresenceTracking() {
        val prevListener = connectedListener
        if (prevListener != null) {
            try {
                rtdb.getReference(".info/connected").removeEventListener(prevListener)
            } catch (_: Exception) {
            }
        }
        connectedListener = null
        val uid = activeUid
        activeUid = null
        if (!uid.isNullOrBlank()) {
            try {
                rtdb.getReference("presence").child(uid).setValue(
                    mapOf(
                        "online" to false,
                        "lastSeen" to ServerValue.TIMESTAMP
                    )
                )
            } catch (_: Exception) {
            }
        }
    }

    suspend fun setOnlineState(uid: String, online: Boolean) {
        if (uid.isBlank()) return
        try {
            val ref = rtdb.getReference("presence").child(uid)
            if (online) {
                ref.onDisconnect().setValue(
                    mapOf("online" to false, "lastSeen" to ServerValue.TIMESTAMP)
                )
            }
            ref.setValue(
                mapOf("online" to online, "lastSeen" to ServerValue.TIMESTAMP)
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("RTDB", "setOnlineState failed: ${e.message}")
        }
    }

    fun observeAllPresence(): Flow<Map<String, RtdbPresenceState>> = callbackFlow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            trySend(emptyMap())
            close()
            return@callbackFlow
        }
        val ref = rtdb.getReference("presence")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val map = mutableMapOf<String, RtdbPresenceState>()
                for (child in snapshot.children) {
                    val userUid = child.key ?: continue
                    val online = child.child("online").getValue(Boolean::class.java) ?: false
                    val lastSeen = (child.child("lastSeen").value as? Number)?.toLong() ?: 0L
                    map[userUid] = RtdbPresenceState(online = online, lastSeenMillis = lastSeen)
                }
                trySend(map)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w("RTDB", "observeAllPresence cancelled: ${error.message}")
                trySend(emptyMap())
            }
        }
        try {
            ref.addValueEventListener(listener)
        } catch (e: Exception) {
            Log.w("RTDB", "observeAllPresence attach error: ${e.message}")
            trySend(emptyMap())
        }
        awaitClose {
            try {
                ref.removeEventListener(listener)
            } catch (_: Exception) {
            }
        }
    }

    suspend fun setTyping(chatId: String, uid: String, senderName: String, isTyping: Boolean) {
        if (chatId.isBlank() || uid.isBlank()) return
        try {
            val ref = rtdb.getReference("typing").child(chatId).child(uid)
            if (isTyping) {
                ref.onDisconnect().removeValue()
                ref.setValue(
                    mapOf(
                        "uid" to uid,
                        "senderName" to senderName.take(40),
                        "typing" to true,
                        "updatedAt" to ServerValue.TIMESTAMP
                    )
                ).await()
            } else {
                ref.removeValue().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("RTDB", "setTyping failed: ${e.message}")
        }
    }

    fun observeTyping(chatId: String, myUid: String): Flow<List<TypingStatus>> = callbackFlow {
        if (chatId.isBlank() || myUid.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val ref = rtdb.getReference("typing").child(chatId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val now = System.currentTimeMillis()
                val active = mutableListOf<TypingStatus>()
                for (child in snapshot.children) {
                    val keyUid = child.key ?: continue
                    if (keyUid == myUid) continue
                    val typing = child.child("typing").getValue(Boolean::class.java) ?: false
                    val updatedAt = (child.child("updatedAt").value as? Number)?.toLong() ?: now
                    val senderName = child.child("senderName").getValue(String::class.java) ?: "Someone"
                    if (typing && (now - updatedAt) < 12_000L) {
                        active.add(
                            TypingStatus(
                                uid = keyUid,
                                senderName = senderName,
                                typing = true
                            )
                        )
                    }
                }
                trySend(active)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        try {
            ref.addValueEventListener(listener)
        } catch (_: Exception) {
            trySend(emptyList())
        }
        awaitClose {
            try {
                ref.removeEventListener(listener)
            } catch (_: Exception) {
            }
        }
    }

    suspend fun saveFcmToken(uid: String, token: String) {
        if (uid.isBlank() || token.isBlank()) return
        try {
            rtdb.getReference("fcmTokens").child(uid).setValue(
                mapOf(
                    "token" to token,
                    "platform" to "android",
                    "updatedAt" to ServerValue.TIMESTAMP
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("RTDB", "saveFcmToken skipped: ${e.message}")
        }
    }
}
