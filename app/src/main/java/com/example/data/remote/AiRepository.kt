package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.AiMessageDao
import com.example.data.local.AiMessageEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiFileAttachmentPayload(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val uriString: String? = null,
    val imageBitmap: Bitmap? = null,
    val fileBytes: ByteArray? = null,
    val plainTextSnippet: String? = null
)

class AiRepository(
    @Suppress("unused") private val appContext: Context,
    private val aiMessageDao: AiMessageDao
) {
    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "You are SaFFAtChAt AI, a helpful, concise assistant embedded inside a private messaging and calling app. " +
                        "Help users analyze attached files, photos, PDFs, and chat conversations clearly and respectfully. " +
                        "Use plain, scannable formatting and bullet points when helpful."
                )
            },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL throws HTTP 400).
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    fun observeMessages(ownerUid: String): Flow<List<AiMessageEntity>> =
        aiMessageDao.observeMessages(ownerUid)

    suspend fun saveMessage(message: AiMessageEntity) {
        aiMessageDao.insertMessage(message)
    }

    suspend fun clearMessages(ownerUid: String) {
        aiMessageDao.clearForUser(ownerUid)
    }

    fun streamChatTurn(
        ownerUid: String,
        history: List<AiMessageEntity>,
        promptText: String,
        attachment: AiFileAttachmentPayload?
    ): Flow<String> = flow {
        val cleanPrompt = promptText.trim().ifBlank {
            if (attachment != null) "Please inspect and summarize the attached file: ${attachment.displayName}."
            else ""
        }
        if (cleanPrompt.isBlank()) return@flow

        val userEntity = AiMessageEntity(
            id = "u_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            ownerUid = ownerUid,
            role = "user",
            text = cleanPrompt,
            attachmentName = attachment?.displayName,
            attachmentMimeType = attachment?.mimeType,
            attachmentUri = attachment?.uriString,
            attachmentSizeBytes = attachment?.sizeBytes,
            createdAtMillis = System.currentTimeMillis()
        )
        aiMessageDao.insertMessage(userEntity)

        val sdkHistory: List<Content> = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(18)
            .map { entry ->
                val role = if (entry.role == "model") "model" else "user"
                val contentText = if (!entry.attachmentName.isNullOrBlank()) {
                    "[Attached file: ${entry.attachmentName}]\n${entry.text}"
                } else {
                    entry.text
                }
                content(role) { text(contentText) }
            }

        val currentTurnContent = content("user") {
            if (attachment?.imageBitmap != null) {
                image(attachment.imageBitmap)
            } else if (attachment?.plainTextSnippet != null) {
                text("Attached file (${attachment.displayName}, ${attachment.mimeType}):\n```\n${attachment.plainTextSnippet}\n```")
            } else if (attachment?.fileBytes != null) {
                inlineData(attachment.fileBytes, attachment.mimeType)
            }
            text(cleanPrompt)
        }

        val fullReply = runWithFallback { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(currentTurnContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("AI returned an empty response.")
        }

        aiMessageDao.insertMessage(
            AiMessageEntity(
                id = "m_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
                ownerUid = ownerUid,
                role = "model",
                text = fullReply,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun streamThreadSummary(
        chatTitle: String,
        transcriptLines: List<String>
    ): Flow<String> = flow {
        val joined = transcriptLines.takeLast(40).joinToString("\n")
        val prompt = buildString {
            appendLine("Summarize the following conversation from \"$chatTitle\" clearly.")
            appendLine("Provide:")
            appendLine("1) A brief 2-3 sentence overview")
            appendLine("2) Key points & decisions (bullet points)")
            appendLine("3) Action items or follow-ups, if any")
            appendLine()
            appendLine("Messages:")
            append(joined)
        }

        val fullSummary = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullSummary.isBlank()) {
            throw IllegalStateException("Summary returned an empty response.")
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryChatModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackChatModel) }
    }
}
