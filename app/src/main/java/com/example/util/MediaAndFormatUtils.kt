package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class PickedMediaInfo(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String = "application/octet-stream",
    val localFilePath: String? = null
)

object MediaUtils {
    const val MAX_IMAGE_DIM = 1600
    const val PROFILE_IMAGE_DIM = 512
    const val MAX_CLOUD_MEDIA_BYTES = 24L * 1024L * 1024L
    const val MAX_VIDEO_BYTES = MAX_CLOUD_MEDIA_BYTES
    const val MAX_DOC_BYTES = MAX_CLOUD_MEDIA_BYTES

    fun durableMediaDir(context: Context): File =
        File(context.filesDir, "shared_media").apply { mkdirs() }

    fun inspectAndCompressImage(
        context: Context,
        uri: Uri,
        maxLongSide: Int = MAX_IMAGE_DIM,
        quality: Int = 82
    ): PickedMediaInfo? {
        return try {
            val resolver = context.contentResolver
            val rawName = queryDisplayName(context, uri)
                ?: "photo_${System.currentTimeMillis()}.jpg"
            val safeName = sanitizeFileName(rawName, defaultExt = "jpg")

            val orientation = try {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            val srcW = options.outWidth
            val srcH = options.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sampleSize = 1
            val longest = max(srcW, srcH)
            while (longest / sampleSize > maxLongSide * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val oriented = applyExifOrientation(decoded, orientation)
            if (oriented != decoded) decoded.recycle()

            val ratio = maxLongSide.toFloat() / max(oriented.width, oriented.height).toFloat()
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    oriented,
                    (oriented.width * ratio).roundToInt().coerceAtLeast(1),
                    (oriented.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                oriented
            }

            val outDir = durableMediaDir(context)
            val outFile = File(outDir, "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            if (scaled != oriented) oriented.recycle()
            scaled.recycle()

            PickedMediaInfo(
                uriString = Uri.fromFile(outFile).toString(),
                displayName = safeName,
                sizeBytes = outFile.length(),
                mimeType = "image/jpeg",
                localFilePath = outFile.absolutePath
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    fun copyUriToDurableFile(
        context: Context,
        uri: Uri,
        prefix: String = "file",
        maxBytes: Long = MAX_CLOUD_MEDIA_BYTES
    ): PickedMediaInfo? {
        val meta = inspectPickedFile(context, uri)
        if (meta.sizeBytes > maxBytes && meta.sizeBytes > 0L) return null

        val mime = context.contentResolver.getType(uri)
            ?: guessMimeTypeFromName(meta.displayName)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?: meta.displayName.substringAfterLast('.', "").takeIf { it.length in 1..6 }
        val safeName = sanitizeFileName(meta.displayName, defaultExt = ext)

        val outDir = durableMediaDir(context)
        val outFile = File(outDir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}_$safeName")
        return try {
            var totalBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > maxBytes) {
                            outFile.delete()
                            return null
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return null

            if (totalBytes <= 0L) {
                outFile.delete()
                return null
            }

            PickedMediaInfo(
                uriString = Uri.fromFile(outFile).toString(),
                displayName = safeName,
                sizeBytes = totalBytes,
                mimeType = mime,
                localFilePath = outFile.absolutePath
            )
        } catch (_: Exception) {
            outFile.delete()
            null
        }
    }

    fun inspectPickedFile(context: Context, uri: Uri): PickedMediaInfo {
        var name = "attachment_${System.currentTimeMillis()}"
        var size = 0L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {
        }
        val mime = try {
            context.contentResolver.getType(uri) ?: guessMimeTypeFromName(name)
        } catch (_: Exception) {
            guessMimeTypeFromName(name)
        }
        return PickedMediaInfo(
            uriString = uri.toString(),
            displayName = name,
            sizeBytes = size,
            mimeType = mime
        )
    }

    fun openFileWithFileProvider(
        context: Context,
        file: File,
        mimeType: String? = null
    ): Boolean {
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val resolvedMime = mimeType?.takeIf { it.isNotBlank() && it != "*/*" }
                ?: guessMimeTypeFromName(file.name)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareFileWithFileProvider(
        context: Context,
        file: File,
        mimeType: String? = null
    ): Boolean {
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: guessMimeTypeFromName(file.name)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = resolvedMime
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share media").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun guessMimeTypeFromName(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ENGLISH)
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "pdf" -> "application/pdf"
            "txt", "log", "csv" -> "text/plain"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "zip" -> "application/zip"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    fun sanitizeFileName(raw: String, defaultExt: String? = null): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifBlank { "file" }
        return if (!defaultExt.isNullOrBlank() && !cleaned.contains('.')) {
            "$cleaned.$defaultExt"
        } else {
            cleaned
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun cacheSizeBytes(context: Context): Long {
        fun folderSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        return folderSize(context.cacheDir)
    }

    fun clearAppCache(context: Context) {
        context.cacheDir?.listFiles()?.forEach { file ->
            file.deleteRecursively()
        }
    }
}

object FormatUtils {
    private val banglaDigitsMap = mapOf(
        '0' to '০', '1' to '১', '2' to '২', '3' to '৩', '4' to '৪',
        '5' to '৫', '6' to '৬', '7' to '৭', '8' to '৮', '9' to '৯'
    )

    fun localizeDigits(input: String, useBanglaDigits: Boolean): String {
        if (!useBanglaDigits) return input
        return buildString(input.length) {
            for (ch in input) {
                append(banglaDigitsMap[ch] ?: ch)
            }
        }
    }

    fun formatTime12h(millis: Long, useBanglaDigits: Boolean = false): String {
        val raw = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(millis))
        return localizeDigits(raw, useBanglaDigits)
    }

    fun formatDateDivider(millis: Long, useBangla: Boolean = false, useBanglaDigits: Boolean = false): String {
        val cal = Calendar.getInstance()
        val todayYear = cal.get(Calendar.YEAR)
        val todayDay = cal.get(Calendar.DAY_OF_YEAR)

        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val targetYear = target.get(Calendar.YEAR)
        val targetDay = target.get(Calendar.DAY_OF_YEAR)

        val label = when {
            todayYear == targetYear && todayDay == targetDay -> if (useBangla) "আজ" else "Today"
            todayYear == targetYear && todayDay - 1 == targetDay -> if (useBangla) "গতকাল" else "Yesterday"
            else -> SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH).format(Date(millis))
        }
        return localizeDigits(label, useBanglaDigits)
    }

    fun formatDurationMmSs(seconds: Long, useBanglaDigits: Boolean = false): String {
        val m = seconds / 60
        val s = seconds % 60
        val raw = String.format(Locale.ENGLISH, "%02d:%02d", m, s)
        return localizeDigits(raw, useBanglaDigits)
    }

    fun formatBytes(bytes: Long, useBanglaDigits: Boolean = false): String {
        val raw = when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.ENGLISH, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.ENGLISH, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
        return localizeDigits(raw, useBanglaDigits)
    }
}
