package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class PickedMediaInfo(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long
)

object MediaUtils {
    const val MAX_IMAGE_DIM = 1600
    const val PROFILE_IMAGE_DIM = 512
    const val MAX_VIDEO_BYTES = 64L * 1024L * 1024L
    const val MAX_DOC_BYTES = 50L * 1024L * 1024L

    fun inspectAndCompressImage(context: Context, uri: Uri, maxLongSide: Int = MAX_IMAGE_DIM): PickedMediaInfo? {
        return try {
            val resolver = context.contentResolver
            val name = queryDisplayName(context, uri) ?: "photo_${System.currentTimeMillis()}.jpg"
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

            val ratio = maxLongSide.toFloat() / max(decoded.width, decoded.height).toFloat()
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).roundToInt().coerceAtLeast(1),
                    (decoded.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val outDir = File(context.cacheDir, "compressed_media").apply { mkdirs() }
            val outFile = File(outDir, "img_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 80, fos)
            }
            if (scaled != decoded) decoded.recycle()
            scaled.recycle()

            PickedMediaInfo(
                uriString = Uri.fromFile(outFile).toString(),
                displayName = name,
                sizeBytes = outFile.length()
            )
        } catch (_: Exception) {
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
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {
        }
        return PickedMediaInfo(
            uriString = uri.toString(),
            displayName = name,
            sizeBytes = size
        )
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
