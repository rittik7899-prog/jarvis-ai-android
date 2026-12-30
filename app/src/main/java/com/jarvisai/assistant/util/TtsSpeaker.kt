package com.jarvisai.assistant.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/**
 * Shared Android TextToSpeech manager with automatic script detection (Bengali/Hindi/English),
 * graceful locale fallback when regional voice packs are missing, and pending-speech queueing.
 */
class TtsSpeaker(context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false
    private var pendingText: String? = null
    private var pendingPreferredTag: String = Constants.LANG_EN_US
    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f
    private var selectedVoiceName: String? = null

    var onStart: ((String?) -> Unit)? = null
    var onDone: ((String?) -> Unit)? = null
    var onError: ((String?) -> Unit)? = null
    var onVoicesLoaded: ((List<String>) -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                val voices = runCatching {
                    tts?.voices
                        ?.filter { it.locale.language in listOf("en", "bn", "hi") }
                        ?.map { it.name }
                        ?.sorted()
                        ?.take(25)
                        ?: emptyList()
                }.getOrDefault(emptyList())
                onVoicesLoaded?.invoke(voices)

                pendingText?.let { queued ->
                    val tag = pendingPreferredTag
                    pendingText = null
                    speak(queued, tag)
                }
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                onStart?.invoke(utteranceId)
            }

            override fun onDone(utteranceId: String?) {
                onDone?.invoke(utteranceId)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onError?.invoke(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                onError?.invoke(utteranceId)
            }
        })
    }

    fun updateSettings(rate: Float, pitch: Float, voiceName: String?) {
        speechRate = rate.coerceIn(0.6f, 1.8f)
        speechPitch = pitch.coerceIn(0.6f, 1.6f)
        selectedVoiceName = voiceName
    }

    fun speak(rawText: String, preferredLanguageTag: String = Constants.LANG_EN_US): Boolean {
        val clean = sanitizeForSpeech(rawText)
        if (clean.isEmpty()) return false

        if (!isReady) {
            pendingText = clean
            pendingPreferredTag = preferredLanguageTag
            return true
        }

        val engine = tts ?: return false
        engine.setSpeechRate(speechRate)
        engine.setPitch(speechPitch)

        val chosenLocale = pickWorkingLocale(engine, clean, preferredLanguageTag)
        if (chosenLocale != null) {
            engine.language = chosenLocale
        }

        val explicitVoice = selectedVoiceName
        if (!explicitVoice.isNullOrBlank() && chosenLocale?.language == Locale.forLanguageTag(preferredLanguageTag).language) {
            engine.voices?.firstOrNull { it.name == explicitVoice }?.let {
                engine.voice = it
            }
        }

        val utteranceId = UUID.randomUUID().toString()
        val res = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (res != TextToSpeech.SUCCESS) {
            onError?.invoke(utteranceId)
            return false
        }
        return true
    }

    fun stop() {
        pendingText = null
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        pendingText = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }

    private fun pickWorkingLocale(
        engine: TextToSpeech,
        text: String,
        preferredTag: String
    ): Locale? {
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        val hasHindi = text.any { it in '\u0900'..'\u097F' }

        val candidates = buildList {
            when {
                hasBengali -> {
                    add(Locale("bn", "BD"))
                    add(Locale("bn", "IN"))
                    add(Locale("bn"))
                }
                hasHindi -> {
                    add(Locale("hi", "IN"))
                    add(Locale("hi"))
                }
                else -> {
                    val pref = Locale.forLanguageTag(preferredTag)
                    if (pref.language == "en") add(pref)
                    add(Locale.US)
                    add(Locale("en", "IN"))
                    add(Locale.UK)
                }
            }
            add(Locale.getDefault())
            add(Locale.US)
        }

        return candidates.firstOrNull { locale ->
            runCatching {
                engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
            }.getOrDefault(false)
        }
    }

    companion object {
        fun sanitizeForSpeech(raw: String): String {
            return raw
                .replace(Regex("""\[\[ACTION:[^\]]*]]"""), "")
                .replace(Regex("""```[\s\S]*?```"""), " code block ")
                .replace(Regex("""^\[.*?]\s*"""), "")
                .replace("*", "")
                .replace("#", "")
                .replace("`", "")
                .replace(Regex("""\s+"""), " ")
                .trim()
        }
    }
}
