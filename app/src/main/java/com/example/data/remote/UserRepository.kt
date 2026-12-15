package com.example.data.remote

import android.os.Build
import com.example.BuildConfig
import com.example.data.local.CachedUserEntity
import com.example.data.local.UserCacheDao
import com.example.data.model.PrivacyAudience
import com.example.data.model.UserAccount
import com.example.data.model.UserDirectoryEntry
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class UserRepository(
    private val db: FirebaseFirestore,
    private val userCacheDao: UserCacheDao
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeCurrentUserAccount(): Flow<UserAccount?> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeDirectoryUsers(): Flow<List<UserDirectoryEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "userDirectory"
        emitAll(
            db.collection("userDirectory")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    val entries = snapshot.toObjects(
                        UserDirectoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    userCacheDao.upsertUsers(
                        entries.map {
                            CachedUserEntity(
                                uid = it.uid,
                                name = it.name,
                                username = it.username,
                                photoUrl = it.photoUrl,
                                bio = it.bio,
                                online = it.online,
                                lastSeenMillis = it.lastSeen?.toDate()?.time ?: System.currentTimeMillis()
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

    fun observeCachedUsers(): Flow<List<CachedUserEntity>> = userCacheDao.observeUsers()

    suspend fun saveProfileSetup(
        name: String,
        username: String?,
        bio: String?,
        photoUrl: String?
    ): Result<Unit> {
        val trimmedName = name.trim()
        if (trimmedName.length !in 2..40) {
            return Result.failure(IllegalArgumentException("Name must be 2 to 40 characters"))
        }
        val cleanUsername = username?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (cleanUsername != null && !cleanUsername.matches(Regex("^[a-zA-Z0-9_]{3,20}$"))) {
            return Result.failure(IllegalArgumentException("Username must be 3–20 letters, digits, or underscore"))
        }
        val cleanBio = bio?.trim()?.take(139)?.takeIf { it.isNotEmpty() }
        val cleanPhoto = photoUrl?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }

        val currentUid = auth.currentUser?.uid
        var docPath = "users/${currentUid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email
            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("userDirectory").document(uid)
            docPath = userRef.path
            val existingUser = userRef.get().await()

            if (!existingUser.exists()) {
                val userPayload = mapOf(
                    "uid" to uid,
                    "email" to email,
                    "name" to trimmedName,
                    "username" to cleanUsername,
                    "photoUrl" to cleanPhoto,
                    "bio" to cleanBio,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "privacy" to UserAccount.defaultPrivacyMap(),
                    "blocked" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                val dirPayload = mapOf(
                    "uid" to uid,
                    "name" to trimmedName,
                    "nameLower" to trimmedName.lowercase(),
                    "username" to cleanUsername,
                    "photoUrl" to cleanPhoto,
                    "bio" to cleanBio,
                    "online" to true,
                    "discoverable" to true,
                    "privacyLastSeen" to PrivacyAudience.EVERYONE.key,
                    "privacyPhoto" to PrivacyAudience.EVERYONE.key,
                    "privacyAbout" to PrivacyAudience.EVERYONE.key,
                    "privacyAddToGroups" to PrivacyAudience.EVERYONE.key,
                    "privacyWhoCanCall" to PrivacyAudience.EVERYONE.key,
                    "privacyOnlineStatus" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                db.runBatch { batch ->
                    batch.set(userRef, userPayload)
                    batch.set(dirRef, dirPayload)
                }.await()
            } else {
                val userUpdate = mapOf(
                    "name" to trimmedName,
                    "username" to cleanUsername,
                    "bio" to cleanBio,
                    "photoUrl" to cleanPhoto,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                val dirUpdate = mapOf(
                    "name" to trimmedName,
                    "nameLower" to trimmedName.lowercase(),
                    "username" to cleanUsername,
                    "bio" to cleanBio,
                    "photoUrl" to cleanPhoto,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                val dirExists = dirRef.get().await().exists()
                db.runBatch { batch ->
                    batch.update(userRef, userUpdate)
                    if (dirExists) {
                        batch.update(dirRef, dirUpdate)
                    } else {
                        batch.set(dirRef, dirUpdate + mapOf(
                            "uid" to uid,
                            "discoverable" to true,
                            "createdAt" to FieldValue.serverTimestamp()
                        ))
                    }
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("userDirectory").document(uid)
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "online" to online,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (dirRef.get().await().exists()) {
                dirRef.update(
                    mapOf(
                        "online" to online,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePrivacy(
        lastSeen: PrivacyAudience? = null,
        photo: PrivacyAudience? = null,
        about: PrivacyAudience? = null,
        addToGroups: PrivacyAudience? = null,
        whoCanCall: PrivacyAudience? = null,
        readReceipts: Boolean? = null,
        onlineStatus: Boolean? = null
    ): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val dirRef = db.collection("userDirectory").document(uid)
            val currentDoc = userRef.get().await()
            val currentPrivacy = (currentDoc.get("privacy") as? Map<*, *>)
                ?.entries?.associate { (k, v) -> k.toString() to (v ?: "") }
                ?.toMutableMap()
                ?: UserAccount.defaultPrivacyMap().toMutableMap()

            lastSeen?.let { currentPrivacy["lastSeen"] = it.key }
            photo?.let { currentPrivacy["photo"] = it.key }
            about?.let { currentPrivacy["about"] = it.key }
            addToGroups?.let { currentPrivacy["addToGroups"] = it.key }
            whoCanCall?.let { currentPrivacy["whoCanCall"] = it.key }
            readReceipts?.let { currentPrivacy["readReceipts"] = it }
            onlineStatus?.let { currentPrivacy["onlineStatus"] = it }

            val dirUpdates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            lastSeen?.let { dirUpdates["privacyLastSeen"] = it.key }
            photo?.let { dirUpdates["privacyPhoto"] = it.key }
            about?.let { dirUpdates["privacyAbout"] = it.key }
            addToGroups?.let { dirUpdates["privacyAddToGroups"] = it.key }
            whoCanCall?.let { dirUpdates["privacyWhoCanCall"] = it.key }
            onlineStatus?.let { dirUpdates["privacyOnlineStatus"] = it }

            db.runBatch { batch ->
                batch.update(
                    userRef,
                    mapOf(
                        "privacy" to currentPrivacy,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(dirRef, dirUpdates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(targetUid: String, block: Boolean): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        val path = "users/${currentUid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val op = if (block) FieldValue.arrayUnion(targetUid) else FieldValue.arrayRemove(targetUid)
            userRef.update(
                mapOf(
                    "blocked" to op,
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

    suspend fun submitReport(
        reportedUid: String,
        chatId: String,
        reason: String,
        details: String?,
        snippetMessages: List<String>
    ): Result<Unit> {
        val reportId = "rep_${UUID.randomUUID().toString().take(12)}"
        val path = "reports/$reportId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "reporterId" to uid,
                "reportedUid" to reportedUid,
                "chatId" to chatId,
                "reason" to reason.trim().take(100),
                "details" to details?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "snippetMessages" to snippetMessages.take(5),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("reports").document(reportId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitFeedback(category: String, message: String): Result<Unit> {
        val cleanMsg = message.trim()
        if (cleanMsg.length < 5) {
            return Result.failure(IllegalArgumentException("Feedback must be at least 5 characters"))
        }
        val feedbackId = "fb_${UUID.randomUUID().toString().take(12)}"
        val path = "feedback/$feedbackId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "category" to category.trim().take(50),
                "message" to cleanMsg.take(1000),
                "appVersion" to BuildConfig.VERSION_NAME,
                "deviceModel" to "${Build.MANUFACTURER} ${Build.MODEL}".take(80),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("feedback").document(feedbackId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
