package com.jarvisai.assistant.presentation.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.local.db.entity.ChatMessageEntity
import com.jarvisai.assistant.data.local.db.entity.PersonalityProfileEntity
import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import com.jarvisai.assistant.data.remote.AiStreamEvent
import com.jarvisai.assistant.data.repository.ChatRepository
import com.jarvisai.assistant.data.repository.PersonalityRepository
import com.jarvisai.assistant.data.repository.ProviderRepository
import com.jarvisai.assistant.domain.action.AgentActionParser
import com.jarvisai.assistant.domain.action.DeviceCommandParser
import com.jarvisai.assistant.util.Constants
import com.jarvisai.assistant.util.HudSoundEffects
import com.jarvisai.assistant.util.MediaExtractors
import com.jarvisai.assistant.util.TtsSpeaker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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
    val webSearchEnabled: Boolean = false,
    val autoSpeakEnabled: Boolean = true,
    val speakingMessageId: String? = null,
    val statusBanner: String? = null
)

class ChatViewModel(
    private val context: Context,
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository,
    private val personalityRepository: PersonalityRepository,
    private val deviceActionController: DeviceActionController,
    private val appPreferences: AppPreferences,
    private val hudSoundEffects: HudSoundEffects
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null
    private var streamJob: Job? = null
    private val ttsSpeaker = TtsSpeaker(context)
    private var consumedInitialPrompt: String? = null

    init {
        ttsSpeaker.onDone = { _uiState.update { it.copy(speakingMessageId = null) } }
        ttsSpeaker.onError = { _uiState.update { it.copy(speakingMessageId = null) } }
        viewModelScope.launch {
            val autoSpeak = appPreferences.chatAutoSpeak.first()
            _uiState.update { it.copy(autoSpeakEnabled = autoSpeak) }
        }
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

    fun openConversation(conversationId: String?, initialPrompt: String? = null) {
        refreshContext()
        if (!initialPrompt.isNullOrBlank() && consumedInitialPrompt != initialPrompt) {
            consumedInitialPrompt = initialPrompt
            if (conversationId.isNullOrBlank()) {
                startNewConversation()
            } else {
                subscribeToConversation(conversationId)
            }
            sendMessage(initialPrompt)
            return
        }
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
        ttsSpeaker.stop()
        _uiState.update {
            it.copy(
                conversationId = null,
                conversationTitle = "New Conversation",
                messages = emptyList(),
                streamingText = "",
                isStreaming = false,
                speakingMessageId = null,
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

    fun toggleWebSearch() {
        _uiState.update { it.copy(webSearchEnabled = !it.webSearchEnabled) }
    }

    fun toggleAutoSpeak() {
        val next = !_uiState.value.autoSpeakEnabled
        _uiState.update { it.copy(autoSpeakEnabled = next) }
        if (!next) {
            ttsSpeaker.stop()
            _uiState.update { it.copy(speakingMessageId = null) }
        }
        viewModelScope.launch { appPreferences.setChatAutoSpeak(next) }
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

        ttsSpeaker.stop()
        hudSoundEffects.playSend()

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

            if (attachment == null) {
                val localCommand = DeviceCommandParser.parse(trimmed)
                if (localCommand != null) {
                    val result = deviceActionController.executeCommand(localCommand)
                    val saved = chatRepository.appendMessage(
                        conversationId = convId,
                        role = "assistant",
                        content = result.message,
                        providerLabel = "Device Action",
                        isError = !result.executed
                    )
                    if (result.executed) hudSoundEffects.playComplete() else hudSoundEffects.playError()
                    if (_uiState.value.autoSpeakEnabled) {
                        speakMessageInternal(saved.id, result.message)
                    }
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
        val providerLabel = provider?.let { "${it.name} • ${it.modelId}" } ?: "Free AI"

        _uiState.update { it.copy(isStreaming = true, streamingText = "") }

        streamJob = viewModelScope.launch {
            var completed = false
            chatRepository.streamAssistantReply(
                conversationId = conversationId,
                imageBase64 = imageBase64,
                imageMimeType = imageMimeType,
                systemPromptOverride = _uiState.value.customSystemPromptOverride,
                useWebSearch = _uiState.value.webSearchEnabled
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        _uiState.update {
                            val updated = (it.streamingText + event.text).substringBefore("[[ACTION:")
                            it.copy(streamingText = updated)
                        }
                    }
                    is AiStreamEvent.Completed -> {
                        completed = true
                        _uiState.update { it.copy(isStreaming = false, streamingText = "") }
                        hudSoundEffects.playComplete()

                        val parsed = AgentActionParser.extractAndStrip(event.fullText)
                        val actionResults = parsed.commands.map { cmd ->
                            deviceActionController.executeCommand(cmd)
                        }
                        val finalBody = buildString {
                            if (parsed.cleanText.isNotBlank()) append(parsed.cleanText)
                            if (actionResults.isNotEmpty()) {
                                if (isNotEmpty()) append("\n\n")
                                actionResults.forEach { res ->
                                    append(if (res.executed) "✓ " else "⚠ ").append(res.message).append("\n")
                                }
                            }
                        }.trim().ifBlank { "Done." }

                        val saved = chatRepository.appendMessage(
                            conversationId = conversationId,
                            role = "assistant",
                            content = finalBody,
                            providerLabel = providerLabel
                        )
                        if (_uiState.value.autoSpeakEnabled) {
                            speakMessageInternal(saved.id, finalBody)
                        }
                    }
                    is AiStreamEvent.Error -> {
                        completed = true
                        val partial = _uiState.value.streamingText
                        _uiState.update { it.copy(isStreaming = false, streamingText = "") }
                        hudSoundEffects.playError()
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

    fun toggleSpeakMessage(message: ChatMessageEntity) {
        if (_uiState.value.speakingMessageId == message.id) {
            ttsSpeaker.stop()
            _uiState.update { it.copy(speakingMessageId = null) }
            return
        }
        viewModelScope.launch {
            speakMessageInternal(message.id, message.content)
        }
    }

    private suspend fun speakMessageInternal(messageId: String, text: String) {
        val langTag = runCatching { appPreferences.preferredLanguage.first() }
            .getOrDefault(Constants.LANG_EN_US)
        _uiState.update { it.copy(speakingMessageId = messageId) }
        val started = ttsSpeaker.speak(text, langTag)
        if (!started) {
            _uiState.update { it.copy(speakingMessageId = null) }
        }
    }

    fun buildExportIntent(onReady: (Intent) -> Unit) {
        val convId = _uiState.value.conversationId ?: return
        viewModelScope.launch {
            chatRepository.shareConversationIntent(convId)?.let(onReady)
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    override fun onCleared() {
        super.onCleared()
        streamJob?.cancel()
        ttsSpeaker.shutdown()
    }
}
