package com.shahzadmem.onvideostudio

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/** Small, fully local audio helpers. Speech uses an installed offline Android TTS voice when available. */
object OfflineAudioTracks {
    suspend fun createNarration(context: Context, text: String, output: File): File? {
        val initialized = CompletableDeferred<TextToSpeech?>()
        val tts = TextToSpeech(context.applicationContext) { status ->
            if (!initialized.isCompleted) {
                initialized.complete(if (status == TextToSpeech.SUCCESS) ttsHolder else null)
            }
        }
        // Keep the engine reference available to the asynchronous initialization callback.
        ttsHolder = tts
        return try {
            val engine = withTimeout(15_000L) { initialized.await() } ?: return null
            val offlineVoice = engine.voices
                ?.filter { !it.isNetworkConnectionRequired }
                ?.sortedByDescending { it.locale.language == Locale.getDefault().language }
                ?.firstOrNull() ?: return null
            if (engine.setVoice(offlineVoice) != TextToSpeech.SUCCESS) return null
            val localeResult = engine.setLanguage(offlineVoice.locale)
            if (localeResult == TextToSpeech.LANG_MISSING_DATA || localeResult == TextToSpeech.LANG_NOT_SUPPORTED) return null

            val finished = CompletableDeferred<Boolean>()
            val utteranceId = "studio_narration"
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) {
                    if (id == utteranceId && !finished.isCompleted) finished.complete(true)
                }
                @Deprecated("Deprecated in Android")
                override fun onError(id: String?) {
                    if (id == utteranceId && !finished.isCompleted) finished.complete(false)
                }
                override fun onError(id: String?, errorCode: Int) {
                    if (id == utteranceId && !finished.isCompleted) finished.complete(false)
                }
            })
            output.parentFile?.mkdirs()
            val result = engine.synthesizeToFile(text.take(700), Bundle(), output, utteranceId)
            if (result != TextToSpeech.SUCCESS) return null
            val ok = withTimeout(90_000L) { finished.await() }
            output.takeIf { ok && it.isFile && it.length() > 1_024L }
        } catch (_: Exception) {
            null
        } finally {
            tts.shutdown()
            if (ttsHolder === tts) ttsHolder = null
        }
    }

    @Volatile private var ttsHolder: TextToSpeech? = null

    /** Creates a gentle, royalty-free synthesized ambient bed as PCM WAV. */
    fun createAmbientMusic(output: File, durationSeconds: Int = 24): File {
        val sampleRate = 22_050
        val channels = 1
        val bitsPerSample = 16
        val sampleCount = sampleRate * durationSeconds
        val dataBytes = sampleCount * channels * bitsPerSample / 8
        output.parentFile?.mkdirs()
        FileOutputStream(output).use { stream ->
            stream.write(byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte()))
            writeInt(stream, 36 + dataBytes)
            stream.write(byteArrayOf('W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte()))
            stream.write(byteArrayOf('f'.code.toByte(), 'm'.code.toByte(), 't'.code.toByte(), ' '.code.toByte()))
            writeInt(stream, 16)
            writeShort(stream, 1)
            writeShort(stream, channels)
            writeInt(stream, sampleRate)
            writeInt(stream, sampleRate * channels * bitsPerSample / 8)
            writeShort(stream, channels * bitsPerSample / 8)
            writeShort(stream, bitsPerSample)
            stream.write(byteArrayOf('d'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte()))
            writeInt(stream, dataBytes)

            val chord = intArrayOf(220, 277, 330, 277)
            val buffer = ByteArray(8192)
            var bufferIndex = 0
            for (i in 0 until sampleCount) {
                val seconds = i.toDouble() / sampleRate
                val beat = (seconds / 3.0).toInt() % chord.size
                val base = chord[beat].toDouble()
                val fade = minOf(1.0, seconds / 1.5, (durationSeconds - seconds) / 1.5).coerceAtLeast(0.0)
                val pulse = 0.55 + 0.45 * sin(2.0 * PI * seconds / 6.0)
                val wave = sin(2.0 * PI * base * seconds) * 0.10 +
                    sin(2.0 * PI * base * 1.5 * seconds) * 0.035 +
                    sin(2.0 * PI * base * 2.0 * seconds) * 0.018
                val value = (wave * pulse * fade * 32767.0).toInt().coerceIn(-32768, 32767)
                buffer[bufferIndex++] = (value and 0xFF).toByte()
                buffer[bufferIndex++] = ((value shr 8) and 0xFF).toByte()
                if (bufferIndex >= buffer.size) {
                    stream.write(buffer)
                    bufferIndex = 0
                }
            }
            if (bufferIndex > 0) stream.write(buffer, 0, bufferIndex)
        }
        return output
    }

    private fun writeInt(out: FileOutputStream, value: Int) {
        out.write(value and 0xFF); out.write((value shr 8) and 0xFF)
        out.write((value shr 16) and 0xFF); out.write((value shr 24) and 0xFF)
    }
    private fun writeShort(out: FileOutputStream, value: Int) {
        out.write(value and 0xFF); out.write((value shr 8) and 0xFF)
    }
}
