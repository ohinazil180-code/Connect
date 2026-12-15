package com.example.ui.viewmodel

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.AiMessageEntity
import com.example.data.remote.AiFileAttachmentPayload
import com.example.util.MediaUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val AI_VM_TAG = "AiChatViewModel"
private const val MAX_INLINE_AI_BYTES = 18L * 1024L * 1024L
private const val MAX_TEXT_CHARS_FOR_AI = 60_000

sealed interface AiStreamUiState {
    data object Idle : AiStreamUiState
    data object Loading : AiStreamUiState
    data class Streaming(val text: String) : AiStreamUiState
    data class Success(val text: String) : AiStreamUiState
    data class Error(val message: String) : AiStreamUiState
}

class AiChatViewModel(
    val uid: String,
    private val container: AppContainer
) : ViewModel() {

    val messages: StateFlow<List<AiMessageEntity>> = container.aiRepository.observeMessages(uid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _streamState = MutableStateFlow<AiStreamUiState>(AiStreamUiState.Idle)
    val streamState: StateFlow<AiStreamUiState> = _streamState.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<AiFileAttachmentPayload?>(null)
    val pendingAttachment: StateFlow<AiFileAttachmentPayload?> = _pendingAttachment.asStateFlow()

    private val _draftPrompt = MutableStateFlow("")
    val draftPrompt: StateFlow<String> = _draftPrompt.asStateFlow()

    private val _summaryState = MutableStateFlow<AiStreamUiState>(AiStreamUiState.Idle)
    val summaryState: StateFlow<AiStreamUiState> = _summaryState.asStateFlow()

    private var chatJob: Job? = null
    private var summaryJob: Job? = null

    fun setDraftPrompt(value: String) {
        _draftPrompt.value = value
    }

    fun clearAttachment() {
        _pendingAttachment.value = null
    }

    fun attachImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val payload = withContext(Dispatchers.IO) {
                val compressed = MediaUtils.inspectAndCompressImage(context, uri, maxLongSide = 1400)
                    ?: return@withContext null
                val localUri = Uri.parse(compressed.uriString)
                val bitmap = context.contentResolver.openInputStream(localUri)?.use {
                    BitmapFactory.decodeStream(it)
                } ?: return@withContext null
                AiFileAttachmentPayload(
                    displayName = compressed.displayName,
                    mimeType = "image/jpeg",
                    sizeBytes = compressed.sizeBytes,
                    uriString = compressed.uriString,
                    imageBitmap = bitmap
                )
            }
            if (payload != null) {
                _pendingAttachment.value = payload
            } else {
                _streamState.value = AiStreamUiState.Error("Unable to read selected image.")
            }
        }
    }

    fun attachDocumentFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                readDocumentPayload(context, uri)
            }
            result.onSuccess { payload ->
                _pendingAttachment.value = payload
            }.onFailure { err ->
                _streamState.value = AiStreamUiState.Error(err.message ?: "Unable to read selected file.")
            }
        }
    }

    private fun readDocumentPayload(context: Context, uri: Uri): Result<AiFileAttachmentPayload> {
        val resolver = context.contentResolver
        var displayName = "document_${System.currentTimeMillis()}"
        var declaredSize = -1L
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0) declaredSize = cursor.getLong(sizeIdx)
            }
        }

        if (declaredSize > MAX_INLINE_AI_BYTES) {
            return Result.failure(IllegalArgumentException("File exceeds 18 MB AI attachment limit."))
        }

        val mimeType = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: guessMimeType(displayName)
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return Result.failure(IllegalStateException("Could not open selected file."))

        if (rawBytes.size > MAX_INLINE_AI_BYTES) {
            return Result.failure(IllegalArgumentException("File exceeds 18 MB AI attachment limit."))
        }

        if (mimeType.startsWith("image/")) {
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return Result.failure(IllegalArgumentException("Unsupported image format."))
            return Result.success(
                AiFileAttachmentPayload(
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = rawBytes.size.toLong(),
                    uriString = uri.toString(),
                    imageBitmap = bitmap
                )
            )
        }

        val isTextLike = mimeType.startsWith("text/") ||
            mimeType in setOf("application/json", "application/xml", "application/csv") ||
            displayName.substringAfterLast('.', "").lowercase() in setOf(
                "txt", "md", "csv", "json", "xml", "log", "kt", "java", "py", "js", "ts", "html", "yaml", "yml"
            )

        return if (isTextLike) {
            val textSnippet = rawBytes.decodeToString().take(MAX_TEXT_CHARS_FOR_AI)
            Result.success(
                AiFileAttachmentPayload(
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = rawBytes.size.toLong(),
                    uriString = uri.toString(),
                    plainTextSnippet = textSnippet
                )
            )
        } else {
            Result.success(
                AiFileAttachmentPayload(
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = rawBytes.size.toLong(),
                    uriString = uri.toString(),
                    fileBytes = rawBytes
                )
            )
        }
    }

    private fun guessMimeType(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "txt", "log", "md" -> "text/plain"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "png" -> "image/png"
            "jpg", "jpeg", "webp" -> "image/jpeg"
            else -> "application/octet-stream"
        }
    }

    fun sendMessage(promptOverride: String? = null) {
        val textToSend = (promptOverride ?: _draftPrompt.value).trim()
        val attachment = _pendingAttachment.value
        if (textToSend.isBlank() && attachment == null) return

        _draftPrompt.value = ""
        _pendingAttachment.value = null
        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            _streamState.value = AiStreamUiState.Loading
            try {
                var latest = ""
                container.aiRepository.streamChatTurn(
                    ownerUid = uid,
                    history = messages.value,
                    promptText = textToSend,
                    attachment = attachment
                ).collect { partial ->
                    latest = partial
                    _streamState.value = AiStreamUiState.Streaming(partial)
                }
                _streamState.value = if (latest.isNotBlank()) {
                    AiStreamUiState.Success(latest)
                } else {
                    AiStreamUiState.Error("AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_VM_TAG, "AI chat timed out", e)
                _streamState.value = AiStreamUiState.Error("AI response timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_VM_TAG, "AI chat failed", e)
                _streamState.value = AiStreamUiState.Error(
                    e.localizedMessage ?: "Failed to generate AI response."
                )
            }
        }
    }

    fun summarizeConversation(chatTitle: String, transcriptLines: List<String>) {
        if (transcriptLines.isEmpty()) {
            _summaryState.value = AiStreamUiState.Error("No text messages available to summarize in this chat.")
            return
        }
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch {
            _summaryState.value = AiStreamUiState.Loading
            try {
                var latest = ""
                container.aiRepository.streamThreadSummary(chatTitle, transcriptLines).collect { partial ->
                    latest = partial
                    _summaryState.value = AiStreamUiState.Streaming(partial)
                }
                _summaryState.value = if (latest.isNotBlank()) {
                    AiStreamUiState.Success(latest)
                } else {
                    AiStreamUiState.Error("Summary returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_VM_TAG, "Thread summary timed out", e)
                _summaryState.value = AiStreamUiState.Error("Summary timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_VM_TAG, "Thread summary failed", e)
                _summaryState.value = AiStreamUiState.Error(
                    e.localizedMessage ?: "Failed to summarize conversation."
                )
            }
        }
    }

    fun resetSummaryState() {
        summaryJob?.cancel()
        _summaryState.value = AiStreamUiState.Idle
    }

    fun continueSummaryInAiChat(chatTitle: String, summaryText: String) {
        viewModelScope.launch {
            container.aiRepository.saveMessage(
                AiMessageEntity(
                    id = "ctx_${System.currentTimeMillis()}",
                    ownerUid = uid,
                    role = "model",
                    text = "Summary of **$chatTitle**:\n\n$summaryText",
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            _draftPrompt.value = "Based on the summary of $chatTitle, help me draft a follow-up reply."
        }
    }

    fun clearHistory() {
        chatJob?.cancel()
        viewModelScope.launch {
            container.aiRepository.clearMessages(uid)
            _streamState.value = AiStreamUiState.Idle
        }
    }

    fun dismissError() {
        if (_streamState.value is AiStreamUiState.Error) {
            _streamState.value = AiStreamUiState.Idle
        }
    }
}
