package com.jarvisai.assistant.presentation.chat

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.local.db.entity.ChatMessageEntity
import com.jarvisai.assistant.data.local.db.entity.PersonalityProfileEntity
import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import com.jarvisai.assistant.data.remote.AiStreamEvent
import com.jarvisai.assistant.data.repository.ChatRepository
import com.jarvisai.assistant.data.repository.PersonalityRepository
import com.jarvisai.assistant.data.repository.ProviderRepository
import com.jarvisai.assistant.domain.action.DeviceCommandParser
import com.jarvisai.assistant.util.MediaExtractors
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingAttachment(
    val label: String,
    val extractedText: String? = null,
    val imageBase64: String? = null,
    val imageMimeType: String? = null
)

data class ChatUiState(
    val conversationId: String? = null,
    val conversationTitle: String = "AI Chat",
    val messages: List<ChatMessageEntity> = emptyList(),
    val streamingText: String = "",
    val isStreaming: Boolean = false,
    val activeProvider: ProviderConfigEntity? = null,
    val activePersonality: PersonalityProfileEntity? = null,
    val customSystemPromptOverride: String = "",
    val pendingAttachment: PendingAttachment? = null,
    val statusBanner: String? = null
)

class ChatViewModel(
    private val context: Context,
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository,
    private val personalityRepository: PersonalityRepository,
    private val deviceActionController: DeviceActionController
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null
    private var streamJob: Job? = null

    init {
        refreshContext()
    }

    fun refreshContext() {
        viewModelScope.launch {
            val activeProvider = providerRepository.getActiveProvider()?.first
            val activeProfile = personalityRepository.getActiveProfile()
            _uiState.update {
                it.copy(
                    activeProvider = activeProvider,
                    activePersonality = activeProfile
                )
            }
        }
    }

    fun openConversation(conversationId: String?) {
        refreshContext()
        if (conversationId.isNullOrBlank()) {
            if (_uiState.value.conversationId == null) {
                startNewConversation()
            }
            return
        }
        if (_uiState.value.conversationId == conversationId) return
        subscribeToConversation(conversationId)
    }

    fun startNewConversation() {
        messagesJob?.cancel()
        streamJob?.cancel()
        _uiState.update {
            it.copy(
                conversationId = null,
                conversationTitle = "New Conversation",
                messages = emptyList(),
                streamingText = "",
                isStreaming = false,
                pendingAttachment = null
            )
        }
    }

    private fun subscribeToConversation(id: String) {
        messagesJob?.cancel()
        _uiState.update { it.copy(conversationId = id) }
        messagesJob = viewModelScope.launch {
            val conv = chatRepository.getConversation(id)
            _uiState.update { it.copy(conversationTitle = conv?.title ?: "AI Chat") }
            chatRepository.observeMessages(id).collect { msgs ->
                val updatedConv = chatRepository.getConversation(id)
                _uiState.update {
                    it.copy(
                        conversationTitle = updatedConv?.title ?: it.conversationTitle,
                        messages = msgs
                    )
                }
            }
        }
    }

    fun setSystemPromptOverride(prompt: String) {
        _uiState.update { it.copy(customSystemPromptOverride = prompt) }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Preparing image...") }
            MediaExtractors.encodeImageToBase64(context, uri)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            pendingAttachment = PendingAttachment(
                                label = "Image: ${res.fileName}",
                                imageBase64 = res.base64,
                                imageMimeType = res.mimeType
                            ),
                            statusBanner = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBanner = err.message ?: "Failed to read image.") }
                }
        }
    }

    fun attachPdf(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = "Extracting PDF text...") }
            MediaExtractors.extractPdfText(context, uri)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            pendingAttachment = PendingAttachment(
                                label = "PDF (${res.pageCount}p): ${res.fileName}",
                                extractedText = res.text
                            ),
                            statusBanner = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBanner = err.message ?: "Failed to extract PDF.") }
                }
        }
    }

    fun clearAttachment() {
        _uiState.update { it.copy(pendingAttachment = null) }
    }

    fun sendMessage(rawText: String) {
        val trimmed = rawText.trim()
        val attachment = _uiState.value.pendingAttachment
        if (trimmed.isEmpty() && attachment == null) return
        if (_uiState.value.isStreaming) return

        viewModelScope.launch {
            refreshContext()
            val convId = _uiState.value.conversationId ?: run {
                val created = chatRepository.createConversation()
                subscribeToConversation(created.id)
                created.id
            }

            val finalPrompt = buildString {
                if (trimmed.isNotEmpty()) append(trimmed)
                if (!attachment?.extractedText.isNullOrBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append("[Attached ${attachment?.label}]\n")
                    append(attachment?.extractedText)
                }
            }

            chatRepository.appendMessage(
                conversationId = convId,
                role = "user",
                content = finalPrompt.ifBlank { "Analyze this attachment." },
                attachmentLabel = attachment?.label
            )
            _uiState.update { it.copy(pendingAttachment = null, statusBanner = null) }

            // Check local device action first if no attachment was supplied
            if (attachment == null) {
                val localCommand = DeviceCommandParser.parse(trimmed)
                if (localCommand != null) {
                    val result = deviceActionController.executeCommand(localCommand)
                    chatRepository.appendMessage(
                        conversationId = convId,
                        role = "assistant",
                        content = result.message,
                        providerLabel = "Device Action",
                        isError = !result.executed
                    )
                    return@launch
                }
            }

            startStreaming(
                conversationId = convId,
                imageBase64 = attachment?.imageBase64,
                imageMimeType = attachment?.imageMimeType
            )
        }
    }

    private fun startStreaming(
        conversationId: String,
        imageBase64: String? = null,
        imageMimeType: String? = null
    ) {
        streamJob?.cancel()
        val provider = _uiState.value.activeProvider
        val providerLabel = provider?.let { "${it.name} • ${it.modelId}" }

        _uiState.update { it.copy(isStreaming = true, streamingText = "") }

        streamJob = viewModelScope.launch {
            var completed = false
            chatRepository.streamAssistantReply(
                conversationId = conversationId,
                imageBase64 = imageBase64,
                imageMimeType = imageMimeType,
                systemPromptOverride = _uiState.value.customSystemPromptOverride
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        _uiState.update { it.copy(streamingText = it.streamingText + event.text) }
                    }
                    is AiStreamEvent.Completed -> {
                        completed = true
                        _uiState.update { it.copy(isStreaming = false, streamingText = "") }
                        chatRepository.appendMessage(
                            conversationId = conversationId,
                            role = "assistant",
                            content = event.fullText,
                            providerLabel = providerLabel
                        )
                    }
                    is AiStreamEvent.Error -> {
                        completed = true
                        val partial = _uiState.value.streamingText
                        _uiState.update { it.copy(isStreaming = false, streamingText = "") }
                        val body = if (partial.isNotBlank()) {
                            "$partial\n\n[Interrupted: ${event.message}]"
                        } else {
                            event.message
                        }
                        chatRepository.appendMessage(
                            conversationId = conversationId,
                            role = "assistant",
                            content = body,
                            providerLabel = providerLabel,
                            isError = true
                        )
                    }
                }
            }
            if (!completed) {
                val partial = _uiState.value.streamingText
                _uiState.update { it.copy(isStreaming = false, streamingText = "") }
                if (partial.isNotBlank()) {
                    chatRepository.appendMessage(
                        conversationId = conversationId,
                        role = "assistant",
                        content = "$partial\n\n[Stopped]",
                        providerLabel = providerLabel
                    )
                }
            }
        }
    }

    fun stopGeneration() {
        val partial = _uiState.value.streamingText
        val convId = _uiState.value.conversationId
        val provider = _uiState.value.activeProvider
        streamJob?.cancel()
        _uiState.update { it.copy(isStreaming = false, streamingText = "") }
        if (convId != null && partial.isNotBlank()) {
            viewModelScope.launch {
                chatRepository.appendMessage(
                    conversationId = convId,
                    role = "assistant",
                    content = "$partial\n\n[Stopped by user]",
                    providerLabel = provider?.let { "${it.name} • ${it.modelId}" }
                )
            }
        }
    }

    fun retryLastMessage() {
        val convId = _uiState.value.conversationId ?: return
        if (_uiState.value.isStreaming) return
        val msgs = _uiState.value.messages
        val last = msgs.lastOrNull() ?: return
        viewModelScope.launch {
            if (last.role == "assistant") {
                chatRepository.deleteMessage(last.id)
            }
            startStreaming(convId)
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }
}
