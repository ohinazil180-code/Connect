package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import com.example.util.MediaUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt

data class ParsedMediaUri(
    val chatId: String,
    val mediaId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

class MediaTransferRepository(
    private val appContext: Context,
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth
    private val remoteCacheDir: File
        get() = File(appContext.filesDir, "shared_media").apply { mkdirs() }
    private val avatarCacheDir: File
        get() = File(appContext.cacheDir, "avatar_cache").apply { mkdirs() }

    private val inFlightDownloads = ConcurrentHashMap<String, CompletableDeferred<kotlin.Result<File>>>()

    companion object {
        const val SCHEME_MEDIA = "saffatmedia"
        const val SCHEME_AVATAR = "saffatavatar"
        private const val CHUNK_RAW_BYTES = 420 * 1024
        private const val MAX_CHUNKS = 64
    }

    suspend fun uploadChatMedia(
        chatId: String,
        localFile: File,
        displayName: String,
        mimeType: String,
        onProgress: (Float) -> Unit = {}
    ): kotlin.Result<String> = withContext(Dispatchers.IO) {
        try {
            val uid = auth.currentUser?.uid
                ?: return@withContext kotlin.Result.failure(IllegalStateException("Not signed in"))
            if (!localFile.exists() || localFile.length() <= 0L) {
                return@withContext kotlin.Result.failure(IllegalStateException("Media file missing"))
            }

            val bytes = localFile.readBytes()
            val totalSize = bytes.size.toLong()
            val totalChunks = ((bytes.size + CHUNK_RAW_BYTES - 1) / CHUNK_RAW_BYTES).coerceAtLeast(1)
            if (totalChunks > MAX_CHUNKS) {
                return@withContext kotlin.Result.failure(
                    IllegalStateException("File too large for cross-device sync (max 24 MB)")
                )
            }

            val mediaId = "m_${UUID.randomUUID().toString().replace("-", "").take(18)}"
            val safeName = MediaUtils.sanitizeFileName(displayName).take(120)
            val safeMime = mimeType.ifBlank { MediaUtils.guessMimeTypeFromName(safeName) }.take(120)

            // Persist in local cache so sender views/opens immediately without re-downloading
            val cachedTarget = localCacheFileFor(chatId, mediaId, safeName)
            try {
                if (localFile.absolutePath != cachedTarget.absolutePath) {
                    localFile.copyTo(cachedTarget, overwrite = true)
                }
            } catch (_: Exception) {}

            for (index in 0 until totalChunks) {
                val start = index * CHUNK_RAW_BYTES
                val end = minOf(bytes.size, start + CHUNK_RAW_BYTES)
                val slice = bytes.copyOfRange(start, end)
                val b64 = Base64.encodeToString(slice, Base64.NO_WRAP)
                val chunkId = "${mediaId}_$index"

                val payload = mapOf(
                    "senderId" to uid,
                    "mediaId" to mediaId,
                    "index" to index,
                    "totalChunks" to totalChunks,
                    "dataBase64" to b64,
                    "mimeType" to safeMime,
                    "fileName" to safeName,
                    "sizeBytes" to totalSize,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                db.collection("chats").document(chatId)
                    .collection("mediaChunks").document(chunkId)
                    .set(payload)
                    .await()

                onProgress((index + 1).toFloat() / totalChunks.toFloat())
            }

            kotlin.Result.success(buildMediaUri(chatId, mediaId, safeName, safeMime, totalSize))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MediaTransfer", "uploadChatMedia failed: ${e.message}")
            kotlin.Result.failure(e)
        }
    }

    suspend fun uploadUserAvatar(
        uid: String,
        localImageFile: File
    ): kotlin.Result<String> = withContext(Dispatchers.IO) {
        try {
            val bitmap = BitmapFactory.decodeFile(localImageFile.absolutePath)
                ?: return@withContext kotlin.Result.failure(IllegalStateException("Invalid avatar image"))
            val ratio = 256f / max(bitmap.width, bitmap.height).toFloat()
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
                    (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }

            val baos = ByteArrayOutputStream()
            var q = 82
            do {
                baos.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
                q -= 10
            } while (baos.size() > 260_000 && q >= 35)

            if (scaled != bitmap) scaled.recycle()
            bitmap.recycle()

            val bytes = baos.toByteArray()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (b64.length > 390_000) {
                return@withContext kotlin.Result.failure(IllegalStateException("Avatar image exceeds limit"))
            }

            val payload = mapOf(
                "uid" to uid,
                "dataBase64" to b64,
                "mimeType" to "image/jpeg",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("userAvatars").document(uid).set(payload).await()

            val cacheFile = File(avatarCacheDir, "$uid.jpg")
            FileOutputStream(cacheFile).use { it.write(bytes) }

            kotlin.Result.success("$SCHEME_AVATAR://$uid?v=${System.currentTimeMillis()}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MediaTransfer", "uploadUserAvatar failed: ${e.message}")
            kotlin.Result.failure(e)
        }
    }

    suspend fun resolveToLocalFile(
        mediaUrl: String,
        fallbackName: String? = null
    ): kotlin.Result<File> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(mediaUrl)
            when (uri.scheme) {
                SCHEME_MEDIA -> {
                    val parsed = parseMediaUri(uri)
                        ?: return@withContext kotlin.Result.failure(IllegalArgumentException("Invalid media link"))
                    val targetName = fallbackName?.takeIf { it.isNotBlank() } ?: parsed.fileName
                    val cached = localCacheFileFor(parsed.chatId, parsed.mediaId, targetName)
                    if (cached.exists() && cached.length() > 0L) {
                        return@withContext kotlin.Result.success(cached)
                    }

                    val inflightKey = "${parsed.chatId}_${parsed.mediaId}"
                    val existing = inFlightDownloads[inflightKey]
                    if (existing != null) {
                        return@withContext existing.await()
                    }

                    val deferred = CompletableDeferred<kotlin.Result<File>>()
                    val prev = inFlightDownloads.putIfAbsent(inflightKey, deferred)
                    if (prev != null) {
                        return@withContext prev.await()
                    }

                    val res = downloadMediaChunks(parsed, cached)
                    deferred.complete(res)
                    inFlightDownloads.remove(inflightKey)
                    res
                }
                SCHEME_AVATAR -> {
                    val uid = uri.host?.takeIf { it.isNotBlank() }
                        ?: return@withContext kotlin.Result.failure(IllegalArgumentException("Invalid avatar URI"))
                    val cacheFile = File(avatarCacheDir, "$uid.jpg")
                    val snap = db.collection("userAvatars").document(uid).get().await()
                    val b64 = snap.getString("dataBase64")
                    if (!b64.isNullOrBlank()) {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        val tmp = File(avatarCacheDir, "${uid}_${System.currentTimeMillis()}.tmp")
                        FileOutputStream(tmp).use { it.write(bytes) }
                        tmp.renameTo(cacheFile)
                        kotlin.Result.success(cacheFile)
                    } else if (cacheFile.exists() && cacheFile.length() > 0L) {
                        kotlin.Result.success(cacheFile)
                    } else {
                        kotlin.Result.failure(IllegalStateException("Avatar not found"))
                    }
                }
                "file" -> {
                    val f = uri.path?.let { File(it) }
                    if (f != null && f.exists()) kotlin.Result.success(f)
                    else kotlin.Result.failure(IllegalStateException("Local file missing"))
                }
                "content" -> {
                    val copied = MediaUtils.copyUriToDurableFile(appContext, uri, prefix = "opened")
                    val f = copied?.localFilePath?.let { File(it) }
                    if (f != null && f.exists()) kotlin.Result.success(f)
                    else kotlin.Result.failure(IllegalStateException("Cannot access selected file"))
                }
                "http", "https" -> {
                    val safeName = MediaUtils.sanitizeFileName(
                        fallbackName ?: uri.lastPathSegment ?: "download_${mediaUrl.hashCode()}"
                    )
                    val cached = File(remoteCacheDir, "web_${mediaUrl.hashCode()}_$safeName")
                    if (cached.exists() && cached.length() > 0L) {
                        return@withContext kotlin.Result.success(cached)
                    }
                    val conn = (URL(mediaUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                    }
                    conn.inputStream.use { input ->
                        FileOutputStream(cached).use { out -> input.copyTo(out) }
                    }
                    kotlin.Result.success(cached)
                }
                else -> kotlin.Result.failure(IllegalArgumentException("Unsupported URI scheme: ${uri.scheme}"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            kotlin.Result.failure(e)
        }
    }

    private suspend fun downloadMediaChunks(parsed: ParsedMediaUri, target: File): kotlin.Result<File> {
        return try {
            val querySnap = db.collection("chats").document(parsed.chatId)
                .collection("mediaChunks")
                .whereEqualTo("mediaId", parsed.mediaId)
                .get()
                .await()

            val docs = querySnap.documents.sortedBy { it.getLong("index") ?: 0L }
            if (docs.isEmpty()) {
                return kotlin.Result.failure(IllegalStateException("Media chunks not found"))
            }

            val expectedTotal = (docs.firstOrNull()?.getLong("totalChunks") ?: docs.size.toLong()).toInt()
            if (docs.size < expectedTotal) {
                return kotlin.Result.failure(IllegalStateException("Incomplete media upload (${docs.size}/$expectedTotal)"))
            }

            val tempFile = File(target.parentFile, "${target.name}.${UUID.randomUUID().toString().take(6)}.tmp")
            FileOutputStream(tempFile).use { fos ->
                for (doc in docs) {
                    val b64 = doc.getString("dataBase64") ?: ""
                    if (b64.isNotEmpty()) {
                        fos.write(Base64.decode(b64, Base64.DEFAULT))
                    }
                }
            }
            if (!tempFile.renameTo(target)) {
                tempFile.copyTo(target, overwrite = true)
                tempFile.delete()
            }
            kotlin.Result.success(target)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            kotlin.Result.failure(e)
        }
    }

    fun buildMediaUri(
        chatId: String,
        mediaId: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Long
    ): String {
        val encName = URLEncoder.encode(fileName, "UTF-8")
        val encMime = URLEncoder.encode(mimeType, "UTF-8")
        return "$SCHEME_MEDIA://$chatId/$mediaId?name=$encName&mime=$encMime&size=$sizeBytes"
    }

    fun parseMediaUri(uri: Uri): ParsedMediaUri? {
        if (uri.scheme != SCHEME_MEDIA) return null
        val chatId = uri.host ?: return null
        val mediaId = uri.pathSegments.firstOrNull() ?: return null
        val fileName = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() } ?: "$mediaId.bin"
        val mime = uri.getQueryParameter("mime")?.takeIf { it.isNotBlank() }
            ?: MediaUtils.guessMimeTypeFromName(fileName)
        val size = uri.getQueryParameter("size")?.toLongOrNull() ?: 0L
        return ParsedMediaUri(chatId, mediaId, fileName, mime, size)
    }

    private fun localCacheFileFor(chatId: String, mediaId: String, fileName: String): File {
        val safe = MediaUtils.sanitizeFileName(fileName)
        return File(remoteCacheDir, "${chatId.take(18)}_${mediaId}_$safe")
    }

    inner class SaffatMediaFetcherFactory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != SCHEME_MEDIA && data.scheme != SCHEME_AVATAR) return null
            return Fetcher {
                val res = resolveToLocalFile(data.toString())
                val file = res.getOrElse { err ->
                    throw (err as? Exception ?: IllegalStateException(err.message ?: "Media fetch error"))
                }
                val mime = if (data.scheme == SCHEME_AVATAR) {
                    "image/jpeg"
                } else {
                    parseMediaUri(data)?.mimeType ?: MediaUtils.guessMimeTypeFromName(file.name)
                }
                SourceResult(
                    source = ImageSource(
                        file = file.toOkioPath(),
                        fileSystem = FileSystem.SYSTEM,
                        diskCacheKey = data.toString()
                    ),
                    mimeType = mime,
                    dataSource = DataSource.NETWORK
                )
            }
        }
    }
}
