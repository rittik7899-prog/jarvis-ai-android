package com.jarvisai.assistant.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.jarvisai.assistant.data.local.datastore.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight synthesized sci-fi HUD sound effects via AudioTrack.
 * Requires no external audio assets or permissions.
 */
class HudSoundEffects(private val appPreferences: AppPreferences) {

    private val scope = CoroutineScope(Dispatchers.IO)

    fun playWake() = playToneSequence(listOf(520.0 to 55, 780.0 to 70))
    fun playSend() = playToneSequence(listOf(640.0 to 45))
    fun playComplete() = playToneSequence(listOf(660.0 to 50, 880.0 to 75))
    fun playError() = playToneSequence(listOf(320.0 to 90, 220.0 to 110))

    private fun playToneSequence(notes: List<Pair<Double, Int>>) {
        scope.launch {
            val enabled = runCatching { appPreferences.hudSfxEnabled.first() }.getOrDefault(true)
            if (!enabled) return@launch

            val sampleRate = 22_050
            val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
            if (totalSamples <= 0) return@launch

            val buffer = ShortArray(totalSamples)
            var offset = 0
            notes.forEach { (freqHz, durationMs) ->
                val count = (sampleRate * durationMs) / 1000
                for (i in 0 until count) {
                    val env = if (i < count / 6) {
                        i.toDouble() / (count / 6.0)
                    } else if (i > count * 5 / 6) {
                        (count - i).toDouble() / (count / 6.0)
                    } else {
                        1.0
                    }
                    val sample = sin(2.0 * PI * freqHz * i / sampleRate) * env * 0.22
                    buffer[offset + i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
                offset += count
            }

            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(notes.sumOf { it.second }.toLong() + 40L)
                track.release()
            }
        }
    }
}
