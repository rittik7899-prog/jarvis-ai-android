package com.jarvisai.assistant.presentation.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.remote.AiStreamEvent
import com.jarvisai.assistant.data.repository.ChatRepository
import com.jarvisai.assistant.data.repository.ProviderRepository
import com.jarvisai.assistant.domain.action.AgentActionParser
import com.jarvisai.assistant.domain.action.DeviceCommandParser
import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.util.Constants
import com.jarvisai.assistant.util.HudSoundEffects
import com.jarvisai.assistant.util.TtsSpeaker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VoiceUiState(
    val coreState: AICoreState = AICoreState.IDLE,
    val audioLevel: Float = 0f,
    val selectedLanguageTag: String = Constants.LANG_EN_US,
    val continuousMode: Boolean = false,
    val autoSpeak: Boolean = true,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val availableVoices: List<String> = emptyList(),
    val selectedVoiceName: String? = null,
    val lastHeardText: String = "",
    val partialTranscript: String = "",
    val assistantReply: String = "",
    val actionNote: String? = null,
    val errorMessage: String? = null,
    val shouldLaunchSystemSpeechFallback: Boolean = false,
    val hasActiveProvider: Boolean = false,
    val activeProviderLabel: String = "Free AI Ready"
)

class VoiceViewModel(
    private val context: Context,
    private val chatRepository: ChatRepository,
    private val providerRepository: ProviderRepository,
    private val deviceActionController: DeviceActionController,
    private val appPreferences: AppPreferences,
    private val hudSoundEffects: HudSoundEffects
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceUiState())
    val uiState: StateFlow<VoiceUiState> = _uiState.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private val ttsSpeaker = TtsSpeaker(context)
    private var aiJob: Job? = null

    init {
        ttsSpeaker.onVoicesLoaded = { voices ->
            _uiState.update { it.copy(availableVoices = voices) }
        }
        ttsSpeaker.onStart = {
            _uiState.update { it.copy(coreState = AICoreState.SPEAKING) }
        }
        ttsSpeaker.onDone = {
            viewModelScope.launch {
                _uiState.update { it.copy(coreState = AICoreState.IDLE, audioLevel = 0f) }
                if (_uiState.value.continuousMode) {
                    startListening()
                }
            }
        }
        ttsSpeaker.onError = {
            _uiState.update { it.copy(coreState = AICoreState.IDLE, audioLevel = 0f) }
        }

        viewModelScope.launch {
            val lang = appPreferences.preferredLanguage.first()
            _uiState.update { it.copy(selectedLanguageTag = lang) }
            refreshProviderStatus()
        }
    }

    fun refreshProviderStatus() {
        viewModelScope.launch {
            val active = providerRepository.getActiveProvider()?.first
            _uiState.update {
                it.copy(
                    hasActiveProvider = active != null,
                    activeProviderLabel = active?.let { p -> "${p.name} • ${p.modelId}" }
                        ?: "Free AI Ready"
                )
            }
        }
    }

    fun selectLanguage(tag: String) {
        _uiState.update { it.copy(selectedLanguageTag = tag) }
        viewModelScope.launch { appPreferences.setPreferredLanguage(tag) }
    }

    fun toggleContinuousMode(enabled: Boolean) {
        _uiState.update { it.copy(continuousMode = enabled) }
    }

    fun toggleAutoSpeak(enabled: Boolean) {
        _uiState.update { it.copy(autoSpeak = enabled) }
        if (!enabled) stopSpeaking()
    }

    fun updateSpeechRate(rate: Float) {
        _uiState.update { it.copy(speechRate = rate.coerceIn(0.6f, 1.8f)) }
        syncTtsSettings()
    }

    fun updateSpeechPitch(pitch: Float) {
        _uiState.update { it.copy(speechPitch = pitch.coerceIn(0.6f, 1.6f)) }
        syncTtsSettings()
    }

    fun selectVoice(voiceName: String) {
        _uiState.update { it.copy(selectedVoiceName = voiceName) }
        syncTtsSettings()
    }

    private fun syncTtsSettings() {
        val state = _uiState.value
        ttsSpeaker.updateSettings(state.speechRate, state.speechPitch, state.selectedVoiceName)
    }

    fun consumeSystemSpeechFallback() {
        _uiState.update { it.copy(shouldLaunchSystemSpeechFallback = false) }
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _uiState.update {
                it.copy(
                    coreState = AICoreState.IDLE,
                    shouldLaunchSystemSpeechFallback = true,
                    errorMessage = "Using system voice popup..."
                )
            }
            return
        }

        stopSpeaking()
        aiJob?.cancel()
        destroyRecognizer()

        val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (recognizer == null) {
            _uiState.update { it.copy(shouldLaunchSystemSpeechFallback = true) }
            return
        }
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _uiState.update {
                    it.copy(
                        coreState = AICoreState.LISTENING,
                        errorMessage = null,
                        partialTranscript = "",
                        actionNote = null
                    )
                }
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _uiState.update { it.copy(audioLevel = normalized) }
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _uiState.update { it.copy(audioLevel = 0f, coreState = AICoreState.THINKING) }
            }

            override fun onError(error: Int) {
                val triggerFallback = error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic or Voice Popup and try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network error during speech recognition."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is required."
                    else -> "Voice input stopped (code $error). Opening Voice Popup..."
                }
                _uiState.update {
                    it.copy(
                        coreState = if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            triggerFallback
                        ) AICoreState.IDLE else AICoreState.ERROR,
                        errorMessage = msg,
                        audioLevel = 0f,
                        shouldLaunchSystemSpeechFallback = triggerFallback
                    )
                }
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isBlank()) {
                    _uiState.update { it.copy(coreState = AICoreState.IDLE, audioLevel = 0f) }
                    return
                }
                processSpokenQuery(spoken)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _uiState.update { it.copy(partialTranscript = partial) }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, _uiState.value.selectedLanguageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        _uiState.update { it.copy(coreState = AICoreState.LISTENING, errorMessage = null) }
        hudSoundEffects.playWake()
        runCatching { recognizer.startListening(intent) }.onFailure {
            _uiState.update {
                it.copy(coreState = AICoreState.IDLE, shouldLaunchSystemSpeechFallback = true)
            }
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        _uiState.update { it.copy(coreState = AICoreState.IDLE, audioLevel = 0f) }
    }

    fun processSpokenQuery(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        _uiState.update {
            it.copy(
                lastHeardText = clean,
                partialTranscript = "",
                coreState = AICoreState.THINKING,
                errorMessage = null,
                actionNote = null
            )
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val command = DeviceCommandParser.parse(clean)
            if (command != null) {
                val res = deviceActionController.executeCommand(command)
                if (res.executed) hudSoundEffects.playComplete() else hudSoundEffects.playError()
                _uiState.update {
                    it.copy(
                        assistantReply = res.message,
                        actionNote = if (res.executed) "Executed device action" else "Action failed",
                        coreState = if (res.executed) AICoreState.IDLE else AICoreState.ERROR
                    )
                }
                if (_uiState.value.autoSpeak) {
                    speakText(res.message)
                }
                return@launch
            }

            val active = providerRepository.getActiveProvider()
            if (active == null) {
                val msg = "No AI provider available. Open Providers to add an API key or Free AI."
                _uiState.update {
                    it.copy(assistantReply = msg, coreState = AICoreState.IDLE)
                }
                if (_uiState.value.autoSpeak) speakText(msg)
                return@launch
            }

            _uiState.update { it.copy(assistantReply = "") }
            val conv = chatRepository.createConversation("Voice: ${clean.take(36)}")
            chatRepository.appendMessage(conv.id, "user", clean)

            chatRepository.streamAssistantReply(conv.id).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        _uiState.update {
                            val cleanStream = (it.assistantReply + event.text).substringBefore("[[ACTION:")
                            it.copy(assistantReply = cleanStream)
                        }
                    }
                    is AiStreamEvent.Completed -> {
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

                        chatRepository.appendMessage(
                            conversationId = conv.id,
                            role = "assistant",
                            content = finalBody,
                            providerLabel = "${active.first.name} • ${active.first.modelId}"
                        )
                        hudSoundEffects.playComplete()
                        _uiState.update {
                            it.copy(
                                assistantReply = finalBody,
                                actionNote = if (actionResults.isNotEmpty()) "Executed device action" else null,
                                coreState = AICoreState.IDLE
                            )
                        }
                        if (_uiState.value.autoSpeak) {
                            speakText(finalBody)
                        } else if (_uiState.value.continuousMode) {
                            startListening()
                        }
                    }
                    is AiStreamEvent.Error -> {
                        hudSoundEffects.playError()
                        _uiState.update {
                            it.copy(
                                coreState = AICoreState.ERROR,
                                errorMessage = event.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun speakText(text: String) {
        syncTtsSettings()
        _uiState.update { it.copy(coreState = AICoreState.SPEAKING) }
        val ok = ttsSpeaker.speak(text, _uiState.value.selectedLanguageTag)
        if (!ok) {
            _uiState.update { it.copy(coreState = AICoreState.IDLE) }
        }
    }

    fun replayLastReply() {
        val reply = _uiState.value.assistantReply
        if (reply.isNotBlank()) speakText(reply)
    }

    fun stopSpeaking() {
        ttsSpeaker.stop()
        if (_uiState.value.coreState == AICoreState.SPEAKING) {
            _uiState.update { it.copy(coreState = AICoreState.IDLE) }
        }
    }

    private fun destroyRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    override fun onCleared() {
        super.onCleared()
        aiJob?.cancel()
        destroyRecognizer()
        ttsSpeaker.shutdown()
    }
}
