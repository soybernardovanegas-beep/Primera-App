package com.primeraapp.vaistudio.video

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Fuerza que el audio de un clip dure EXACTAMENTE lo mismo que su imagen ([expectedUs], microsegundos): recorta lo que sobre y rellena
 * con silencio lo que falte. Sin esto, al unir muchos cortes (p. ej. al quitar silencios) cada empalme suma o resta unos milisegundos
 * de audio (el audio comprimido se corta por bloques de ~21 ms) y la diferencia se ACUMULA: los labios y los subtítulos se van desfasando.
 */
@UnstableApi
class ExactLengthAudioProcessor(private val expectedUs: Long) : BaseAudioProcessor() {
    private var written = 0L
    private var limit = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        limit = framesFor(expectedUs, inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val frameBytes = 2 * inputAudioFormat.channelCount
        val inFrames = inputBuffer.remaining() / frameBytes
        if (inFrames == 0) return
        val take = minOf(inFrames.toLong(), (limit - written).coerceAtLeast(0)).toInt()
        if (take > 0) {
            val out = replaceOutputBuffer(take * frameBytes)
            val oldLimit = inputBuffer.limit()
            inputBuffer.limit(inputBuffer.position() + take * frameBytes)
            out.put(inputBuffer); out.flip()
            inputBuffer.limit(oldLimit)
            written += take
        }
        inputBuffer.position(inputBuffer.limit())   // lo que pasa del largo esperado se descarta
    }

    override fun onQueueEndOfStream() {
        // el audio quedó corto: se completa con silencio hasta el largo de la imagen (como mucho 10 s; más que eso no es un desfase de empalme)
        val frameBytes = 2 * inputAudioFormat.channelCount
        val missing = minOf(limit - written, 10L * inputAudioFormat.sampleRate)
        if (missing <= 0) return
        val out = replaceOutputBuffer((missing * frameBytes).toInt())
        out.put(ByteArray((missing * frameBytes).toInt()))   // se escriben ceros: el buffer puede venir reutilizado
        out.flip()
        written += missing
    }

    override fun onFlush() { written = 0 }

    companion object {
        fun framesFor(expectedUs: Long, sampleRate: Int): Long = Math.round(expectedUs * sampleRate / 1_000_000.0)
    }
}
