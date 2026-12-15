package com.primeraapp.vaistudio.video

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.primeraapp.vaistudio.core.ClipFx
import com.primeraapp.vaistudio.core.FxMath

/** Entrada y salida suaves del volumen de un clip (PCM 16 bits). Usa la misma curva que el fundido de imagen. */
@UnstableApi
class FadeAudioProcessor(private val fx: ClipFx, private val durUs: Long, private val smooth: Boolean = false) : BaseAudioProcessor() {
    private var frames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: java.nio.ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        val ch = inputAudioFormat.channelCount
        val rate = inputAudioFormat.sampleRate
        while (inputBuffer.remaining() >= 2 * ch) {
            val g = FxMath.brightness(frames * 1_000_000L / rate, durUs, fx).let { if (smooth) it * it * (3f - 2f * it) else it }   // curva suave: sin escalón al empezar ni al terminar el fundido
            repeat(ch) { out.putShort((inputBuffer.short * g).toInt().coerceIn(-32768, 32767).toShort()) }
            frames++
        }
        out.flip()
    }

    override fun onFlush() { frames = 0 }
}
