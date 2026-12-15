package com.example.util

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class StreamTokenResult(
    val token: String,
    val apiKey: String? = null
)

object StreamTokenGenerator {
    private const val BASE64_URL_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    suspend fun fetchOrGenerateTokenWithConfig(
        userId: String,
        appSecret: String,
        serverUrl: String = "https://saffatchat-server.onrender.com/"
    ): StreamTokenResult = withContext(Dispatchers.IO) {
        val cleanServer = serverUrl.trimEnd('/')
        val encodedUid = try {
            URLEncoder.encode(userId, "UTF-8")
        } catch (_: Exception) {
            userId
        }

        // Try GET endpoints first (Render free tier cold-start can take up to 25s)
        val getUrls = listOf(
            "$cleanServer/token?user_id=$encodedUid",
            "$cleanServer/token?userId=$encodedUid",
            "$cleanServer/get-token?user_id=$encodedUid",
            "$cleanServer/?user_id=$encodedUid",
            "$cleanServer/token/$encodedUid",
            "$cleanServer/api/token?user_id=$encodedUid"
        )
        for (urlStr in getUrls) {
            val result = tryFetchGet(urlStr)
            if (result != null) return@withContext result
        }

        // Also try POST JSON endpoints in case Render server exposes POST /token or POST /
        val postUrls = listOf(
            "$cleanServer/token",
            "$cleanServer/get-token",
            "$cleanServer/api/token",
            "$cleanServer/"
        )
        val jsonBody = """{"user_id":"${escapeJson(userId)}","userId":"${escapeJson(userId)}"}"""
        for (urlStr in postUrls) {
            val result = tryFetchPost(urlStr, jsonBody)
            if (result != null) return@withContext result
        }

        // Fallback to local generation if secret is available
        if (appSecret.isNotBlank() && appSecret != "STREAM_APP_SECRET_DEFAULT_VALUE") {
            try {
                Log.d("StreamToken", "Falling back to local token generation for user $userId")
                return@withContext StreamTokenResult(token = createUserToken(userId, appSecret), apiKey = null)
            } catch (e: Exception) {
                Log.w("StreamToken", "Local token generation failed: ${e.message}")
            }
        }

        throw IllegalStateException("Unable to obtain Stream token from server $serverUrl or local secret.")
    }

    suspend fun fetchOrGenerateToken(
        userId: String,
        appSecret: String,
        serverUrl: String = "https://saffatchat-server.onrender.com/"
    ): String = fetchOrGenerateTokenWithConfig(userId, appSecret, serverUrl).token

    private fun tryFetchGet(urlStr: String): StreamTokenResult? {
        return try {
            val url = URL(urlStr)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 25000
                readTimeout = 25000
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            if (connection.responseCode in 200..299) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText().trim() }
                parseTokenResult(responseText)?.also {
                    Log.d("StreamToken", "Successfully fetched token (GET) from $urlStr")
                }
            } else null
        } catch (e: Exception) {
            Log.w("StreamToken", "GET failed for $urlStr: ${e.message}")
            null
        }
    }

    private fun tryFetchPost(urlStr: String, body: String): StreamTokenResult? {
        return try {
            val url = URL(urlStr)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 25000
                readTimeout = 25000
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode in 200..299) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText().trim() }
                parseTokenResult(responseText)?.also {
                    Log.d("StreamToken", "Successfully fetched token (POST) from $urlStr")
                }
            } else null
        } catch (e: Exception) {
            Log.w("StreamToken", "POST failed for $urlStr: ${e.message}")
            null
        }
    }

    private fun parseTokenResult(response: String): StreamTokenResult? {
        val trimmed = response.trim()
        if (trimmed.startsWith("{")) {
            try {
                val json = JSONObject(trimmed)
                val token = listOf("token", "access_token", "jwt", "streamToken")
                    .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.length > 20 } }
                val apiKey = listOf("apiKey", "api_key", "streamApiKey", "key")
                    .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() && it != "null" } }
                if (!token.isNullOrBlank()) {
                    return StreamTokenResult(token = token, apiKey = apiKey)
                }
            } catch (_: Exception) {
            }
            val tokenMatch = Regex(""""(?:token|access_token|jwt)"\s*:\s*"([^"]+)"""").find(trimmed)
            if (tokenMatch != null) {
                val matchedVal = tokenMatch.groupValues[1]
                if (matchedVal.length > 20) return StreamTokenResult(matchedVal)
            }
            val anyStringMatch = Regex(""""[a-zA-Z0-9_-]+"\s*:\s*"([a-zA-Z0-9_.-]{30,})"""").findAll(trimmed)
            for (match in anyStringMatch) {
                val valStr = match.groupValues[1]
                if (!valStr.contains("http") && valStr.split(".").size >= 2) {
                    return StreamTokenResult(valStr)
                }
            }
        } else if (trimmed.length > 20 && !trimmed.contains("<html", ignoreCase = true)) {
            return StreamTokenResult(trimmed.removeSurrounding("\""))
        }
        return null
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    fun createUserToken(
        userId: String,
        appSecret: String,
        issuedAtEpochSec: Long = System.currentTimeMillis() / 1000L,
        ttlSeconds: Long = 24L * 60L * 60L
    ): String {
        val escapedUid = escapeJson(userId)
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
