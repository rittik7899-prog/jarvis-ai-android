package com.jarvisai.assistant.presentation.tools

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.local.db.entity.ProviderConfigEntity
import com.jarvisai.assistant.data.remote.AiStreamEvent
import com.jarvisai.assistant.data.remote.WebToolsClient
import com.jarvisai.assistant.data.repository.ChatRepository
import com.jarvisai.assistant.data.repository.ProviderRepository
import com.jarvisai.assistant.util.MediaExtractors
import com.jarvisai.assistant.util.ResultWrapper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AiToolKind(val title: String, val subtitle: String) {
    TRANSLATE("Translator", "EN • BN • HI & custom"),
    WEB("Web & URL Reader", "Summarize URLs or search topics"),
    PDF("PDF Analyzer", "On-device text extraction"),
    IMAGE("Image Analyzer", "Vision model analysis"),
    WRITING("Writing", "Draft, rewrite & polish"),
    CODING("Coding", "Write, debug & explain"),
    STUDY("Study", "Notes, summary & quiz")
}

data class ToolsUiState(
    val selectedTool: AiToolKind = AiToolKind.TRANSLATE,
    val activeProvider: ProviderConfigEntity? = null,
    val pdfFileName: String? = null,
    val pdfPageCount: Int = 0,
    val pdfExtractedText: String = "",
    val imageFileName: String? = null,
    val imageBase64: String? = null,
    val imageMimeType: String? = null,
    val targetLanguage: String = "Bengali (বাংলা)",
    val writingMode: String = "Polish & Improve",
    val codingLanguage: String = "Kotlin",
    val studyMode: String = "Explain Simply",
    val outputText: String = "",
    val isRunning: Boolean = false,
    val errorMessage: String? = null
)

class ToolsViewModel(
    private val context: Context,
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository,
    private val webToolsClient: WebToolsClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(ToolsUiState())
    val uiState: StateFlow<ToolsUiState> = _uiState.asStateFlow()

    private var runJob: Job? = null

    init {
        refreshProvider()
    }

    fun refreshProvider() {
        viewModelScope.launch {
            val active = providerRepository.getActiveProvider()?.first
            _uiState.update { it.copy(activeProvider = active) }
        }
    }

    fun selectTool(tool: AiToolKind) {
        _uiState.update { it.copy(selectedTool = tool, errorMessage = null) }
    }

    fun setTargetLanguage(lang: String) = _uiState.update { it.copy(targetLanguage = lang) }
    fun setWritingMode(mode: String) = _uiState.update { it.copy(writingMode = mode) }
    fun setCodingLanguage(lang: String) = _uiState.update { it.copy(codingLanguage = lang) }
    fun setStudyMode(mode: String) = _uiState.update { it.copy(studyMode = mode) }

    fun loadPdf(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            MediaExtractors.extractPdfText(context, uri)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            pdfFileName = res.fileName,
                            pdfPageCount = res.pageCount,
                            pdfExtractedText = res.text
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not extract PDF.") }
                }
        }
    }

    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            MediaExtractors.encodeImageToBase64(context, uri)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            imageFileName = res.fileName,
                            imageBase64 = res.base64,
                            imageMimeType = res.mimeType
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message ?: "Could not decode image.") }
                }
        }
    }

    fun runTool(inputText: String) {
        val state = _uiState.value
        runJob?.cancel()
        _uiState.update { it.copy(isRunning = true, outputText = "", errorMessage = null) }

        runJob = viewModelScope.launch {
            var prompt: String
            var systemPrompt: String
            var imgB64: String? = null
            var imgMime: String? = null

            when (state.selectedTool) {
                AiToolKind.WEB -> {
                    val trimmed = inputText.trim()
                    if (trimmed.isEmpty()) {
                        _uiState.update {
                            it.copy(isRunning = false, errorMessage = "Enter a webpage URL (https://...) or a search topic.")
                        }
                        return@launch
                    }
                    val fetched = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                        webToolsClient.fetchUrlText(trimmed)
                    } else {
                        webToolsClient.searchWeb(trimmed)
                    }
                    when (fetched) {
                        is ResultWrapper.Error -> {
                            _uiState.update { it.copy(isRunning = false, errorMessage = fetched.message) }
                            return@launch
                        }
                        is ResultWrapper.Success -> {
                            systemPrompt = "You are a concise web research analyst. Summarize clearly using bullet points."
                            prompt = "Query/URL: $trimmed\n\nExtracted Live Content:\n${fetched.data}"
                        }
                        ResultWrapper.Loading -> return@launch
                    }
                }

                AiToolKind.PDF -> {
                    if (state.pdfExtractedText.isBlank()) {
                        _uiState.update { it.copy(isRunning = false, errorMessage = "Please select a PDF file first.") }
                        return@launch
                    }
                    val question = inputText.trim().ifEmpty { "Summarize the key points and action items from this PDF." }
                    systemPrompt = "You are a precise document analyst. Answer based strictly on the provided PDF text."
                    prompt = "Document: ${state.pdfFileName} (${state.pdfPageCount} pages)\n\n" +
                        "Task: $question\n\nPDF Text:\n${state.pdfExtractedText}"
                }

                AiToolKind.IMAGE -> {
                    if (state.imageBase64.isNullOrBlank()) {
                        _uiState.update { it.copy(isRunning = false, errorMessage = "Please choose an image first.") }
                        return@launch
                    }
                    imgB64 = state.imageBase64
                    imgMime = state.imageMimeType
                    systemPrompt = "You are a helpful visual analysis assistant."
                    prompt = inputText.trim().ifEmpty { "Describe this image in detail and extract any visible text." }
                }

                AiToolKind.TRANSLATE -> {
                    if (inputText.isBlank()) {
                        _uiState.update { it.copy(isRunning = false, errorMessage = "Enter text to translate.") }
                        return@launch
                    }
                    systemPrompt = "You are an accurate multilingual translator fluent in English, Bengali, and Hindi."
                    prompt = "Translate the following text into ${state.targetLanguage}. Preserve tone and meaning:\n\n$inputText"
                }

                AiToolKind.WRITING -> {
                    if (inputText.isBlank()) {
                        _uiState.update { it.copy(isRunning = false, errorMessage = "Enter topic or draft text.") }
                        return@launch
                    }
                    systemPrompt = "You are an expert editor and writer."
                    prompt = "Mode: ${state.writingMode}\n\nInput:\n$inputText"
                }

                AiToolKind.CODING -> {
                    if (inputText.isBlank()) {
                        _uiState.update { it.copy(isRunning = false, errorMessage = "Describe the code task or paste code.") }
                        return@launch
                    }
                    systemPrompt = "You are a senior software engineer specializing in ${state.codingLanguage}."
                    prompt = "Language/Stack: ${state.codingLanguage}\n\nRequest:\n$inputText"
                }

                AiToolKind.STUDY -> {
                    if (inputText.isBlank()) {
                        _uiState.update { it.copy(isRunning = false, errorMessage = "Enter a topic or study notes.") }
                        return@launch
                    }
                    systemPrompt = "You are a clear and engaging study tutor."
                    prompt = "Study Mode: ${state.studyMode}\n\nTopic / Notes:\n$inputText"
                }
            }

            chatRepository.streamSinglePrompt(
                prompt = prompt,
                systemPrompt = systemPrompt,
                imageBase64 = imgB64,
                imageMimeType = imgMime
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> _uiState.update { it.copy(outputText = it.outputText + event.text) }
                    is AiStreamEvent.Completed -> _uiState.update { it.copy(isRunning = false, outputText = event.fullText) }
                    is AiStreamEvent.Error -> _uiState.update { it.copy(isRunning = false, errorMessage = event.message) }
                }
            }
        }
    }

    fun stop() {
        runJob?.cancel()
        _uiState.update { it.copy(isRunning = false) }
    }
}
