package com.jarvisai.assistant.presentation.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jarvisai.assistant.data.device.DeviceActionController
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import com.jarvisai.assistant.data.remote.AiStreamEvent
import com.jarvisai.assistant.data.repository.ChatRepository
import com.jarvisai.assistant.data.repository.ProviderRepository
import com.jarvisai.assistant.domain.action.DeviceCommandParser
import com.jarvisai.assistant.domain.model.AICoreState
import com.jarvisai.assistant.util.Constants
import com.jarvisai.assistant.util.HudSoundEffects
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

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
    val hasActiveProvider: Boolean = false,
    val activeProviderLabel: String = "No AI key (Device commands active)"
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
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var aiJob: Job? = null

    init {
        viewModelScope.launch {
            val lang = appPreferences.preferredLanguage.first()
            _uiState.update { it.copy(selectedLanguageTag = lang) }
            refreshProviderStatus()
        }
        initTts()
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

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                applyTtsSettings()
                val voices = runCatching {
                    tts?.voices
                        ?.filter { it.locale.language in listOf("en", "bn", "hi") }
                        ?.map { it.name }
                        ?.sorted()
                        ?.take(25)
                        ?: emptyList()
                }.getOrDefault(emptyList())
                _uiState.update { it.copy(availableVoices = voices) }
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _uiState.update { it.copy(coreState = AICoreState.SPEAKING) }
            }

            override fun onDone(utteranceId: String?) {
                viewModelScope.launch {
                    _uiState.update { it.copy(coreState = AICoreState.IDLE, audioLevel = 0f) }
                    if (_uiState.value.continuousMode) {
                        startListening()
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _uiState.update { it.copy(coreState = AICoreState.IDLE, audioLevel = 0f) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _uiState.update { it.copy(coreState = AICoreState.IDLE, audioLevel = 0f) }
            }
        })
    }

    private fun applyTtsSettings() {
        val instance = tts ?: return
        if (!ttsReady) return
        val locale = Locale.forLanguageTag(_uiState.value.selectedLanguageTag)
        instance.language = locale
        instance.setSpeechRate(_uiState.value.speechRate)
        instance.setPitch(_uiState.value.speechPitch)
        val chosenVoiceName = _uiState.value.selectedVoiceName
        if (!chosenVoiceName.isNullOrBlank()) {
            instance.voices?.firstOrNull { it.name == chosenVoiceName }?.let {
                instance.voice = it
            }
        }
    }

    fun selectLanguage(tag: String) {
        _uiState.update { it.copy(selectedLanguageTag = tag) }
        viewModelScope.launch { appPreferences.setPreferredLanguage(tag) }
        applyTtsSettings()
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
        applyTtsSettings()
    }

    fun updateSpeechPitch(pitch: Float) {
        _uiState.update { it.copy(speechPitch = pitch.coerceIn(0.6f, 1.6f)) }
        applyTtsSettings()
    }

    fun selectVoice(voiceName: String) {
        _uiState.update { it.copy(selectedVoiceName = voiceName) }
        applyTtsSettings()
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _uiState.update {
                it.copy(
                    coreState = AICoreState.ERROR,
                    errorMessage = "Speech recognition service is not installed or unavailable on this device."
                )
            }
            return
        }

        stopSpeaking()
        aiJob?.cancel()
        destroyRecognizer()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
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
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic and try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network error during speech recognition."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is required."
                    else -> "Voice input stopped (code $error)."
                }
                _uiState.update {
                    it.copy(
                        coreState = if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                        ) AICoreState.IDLE else AICoreState.ERROR,
                        errorMessage = msg,
                        audioLevel = 0f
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
        recognizer.startListening(intent)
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

            // Active BYOK or auto-seeded Free AI provider
            val active = providerRepository.getActiveProvider()
            if (active == null) {
                val msg = "No AI provider available. Open Providers to add an API key or Free AI."
                _uiState.update {
                    it.copy(
                        assistantReply = msg,
                        coreState = AICoreState.IDLE
                    )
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
                        _uiState.update { it.copy(assistantReply = it.assistantReply + event.text) }
                    }
                    is AiStreamEvent.Completed -> {
                        chatRepository.appendMessage(
                            conversationId = conv.id,
                            role = "assistant",
                            content = event.fullText,
                            providerLabel = "${active.first.name} • ${active.first.modelId}"
                        )
                        _uiState.update {
                            it.copy(
                                assistantReply = event.fullText,
                                coreState = AICoreState.IDLE
                            )
                        }
                        if (_uiState.value.autoSpeak) {
                            speakText(event.fullText)
                        } else if (_uiState.value.continuousMode) {
                            startListening()
                        }
                    }
                    is AiStreamEvent.Error -> {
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
        val clean = text
            .replace(Regex("""```[\s\S]*?```"""), " code block ")
            .replace("*", "")
            .replace("#", "")
            .trim()
        if (clean.isEmpty() || !ttsReady) return
        applyTtsSettings()
        _uiState.update { it.copy(coreState = AICoreState.SPEAKING) }
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun replayLastReply() {
        val reply = _uiState.value.assistantReply
        if (reply.isNotBlank()) speakText(reply)
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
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
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
