package com.primeraapp.vaistudio.video

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.primeraapp.vaistudio.core.Ducking

/** Baja el volumen de una pista (música) según [gains] (ventanas de 20 ms de la línea de tiempo). [trackStartMs] = dónde empieza la pista. */
@UnstableApi
class DuckAudioProcessor(private val gains: FloatArray, private val trackStartMs: Long) : BaseAudioProcessor() {
    private var frames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: java.nio.ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        val ch = inputAudioFormat.channelCount; val rate = inputAudioFormat.sampleRate
        while (inputBuffer.remaining() >= 2 * ch) {
            val ms = trackStartMs + frames * 1000L / rate
            val g = gains.getOrElse((ms / Ducking.WINDOW_MS).toInt()) { 1f }
            repeat(ch) { out.putShort((inputBuffer.short * g).toInt().coerceIn(-32768, 32767).toShort()) }
            frames++
        }
        out.flip()
    }

    override fun onFlush() { frames = 0 }
}
