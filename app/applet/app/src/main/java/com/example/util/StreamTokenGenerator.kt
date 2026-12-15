package com.example.util

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object StreamTokenGenerator {
    private const val BASE64_URL_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    suspend fun fetchOrGenerateToken(
        userId: String,
        appSecret: String,
        serverUrl: String = "https://saffatchat-server.onrender.com/"
    ): String = withContext(Dispatchers.IO) {
        val cleanServer = serverUrl.trimEnd('/')
        val urlsToTry = listOf(
            "$cleanServer/token?user_id=$userId",
            "$cleanServer/?user_id=$userId",
            "$cleanServer/token/$userId",
            "$cleanServer/api/token?user_id=$userId"
        )
        for (urlStr in urlsToTry) {
            try {
                val url = URL(urlStr)
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                }
                if (connection.responseCode in 200..299) {
                    val responseText = connection.inputStream.bufferedReader().use { it.readText().trim() }
                    val token = parseTokenResponse(responseText)
                    if (!token.isNullOrBlank()) {
                        Log.d("StreamToken", "Successfully fetched token from $urlStr")
                        return@withContext token
                    }
                }
            } catch (e: Exception) {
                Log.w("StreamToken", "Failed to fetch token from $urlStr: ${e.message}")
            }
        }

        // Fallback to local generation if secret is available
        if (appSecret.isNotBlank() && appSecret != "STREAM_APP_SECRET_DEFAULT_VALUE") {
            try {
                Log.d("StreamToken", "Falling back to local token generation for user $userId")
                return@withContext createUserToken(userId, appSecret)
            } catch (e: Exception) {
                Log.w("StreamToken", "Local token generation failed: ${e.message}")
            }
        }

        throw IllegalStateException("Unable to obtain Stream token from server $serverUrl or local secret.")
    }

    private fun parseTokenResponse(response: String): String? {
        val trimmed = response.trim()
        if (trimmed.startsWith("{")) {
            val tokenMatch = Regex(""""(?:token|access_token|jwt)"\s*:\s*"([^"]+)"""").find(trimmed)
            if (tokenMatch != null) {
                val matchedVal = tokenMatch.groupValues[1]
                if (matchedVal.length > 20) return matchedVal
            }
            val anyStringMatch = Regex(""""[a-zA-Z0-9_-]+"\s*:\s*"([a-zA-Z0-9_.-]{30,})"""").findAll(trimmed)
            for (match in anyStringMatch) {
                val valStr = match.groupValues[1]
                if (!valStr.contains("http") && valStr.split(".").size >= 2) {
                    return valStr
                }
            }
        } else if (trimmed.length > 20 && !trimmed.contains("<html", ignoreCase = true)) {
            return trimmed.removeSurrounding("\"")
        }
        return null
    }

    fun createUserToken(
        userId: String,
        appSecret: String,
        issuedAtEpochSec: Long = System.currentTimeMillis() / 1000L,
        ttlSeconds: Long = 24L * 60L * 60L
    ): String {
        val escapedUid = userId
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        val headerJson = """{"alg":"HS256","typ":"JWT"}"""
        val exp = issuedAtEpochSec + ttlSeconds
        val payloadJson = """{"user_id":"$escapedUid","iat":$issuedAtEpochSec,"exp":$exp}"""
        val encodedHeader = base64UrlEncode(headerJson.toByteArray(Charsets.UTF_8))
        val encodedPayload = base64UrlEncode(payloadJson.toByteArray(Charsets.UTF_8))
        val signingInput = "$encodedHeader.$encodedPayload"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(appSecret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val signatureBytes = mac.doFinal(signingInput.toByteArray(Charsets.UTF_8))
        val encodedSignature = base64UrlEncode(signatureBytes)
        return "$signingInput.$encodedSignature"
    }

    internal fun base64UrlEncode(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val out = StringBuilder(((input.size + 2) / 3) * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val hasB1 = i + 1 < input.size
            val hasB2 = i + 2 < input.size
            val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(BASE64_URL_ALPHABET[(triple ushr 18) and 0x3F])
            out.append(BASE64_URL_ALPHABET[(triple ushr 12) and 0x3F])
            if (hasB1) out.append(BASE64_URL_ALPHABET[(triple ushr 6) and 0x3F])
            if (hasB2) out.append(BASE64_URL_ALPHABET[triple and 0x3F])
            i += 3
        }
        return out.toString()
    }
}
