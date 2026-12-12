package com.primeraapp.vaistudio.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder

/** Decodifica la pista de audio de cualquier video/audio a PCM 16-bit entrelazado, por bloques. */
object PcmDecoder {
    class NoAudioException : Exception("El archivo no tiene pista de audio.")

    data class Info(val sampleRate: Int, val channels: Int)

    /**
     * [onFormat] se llama una vez con el formato real, antes del primer bloque.
     * [onChunk] recibe (muestras entrelazadas, cantidad válida). [onProgress] va de 0 a 1.
     */
    fun decode(
        context: Context,
        uri: Uri,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit = {},
        onFormat: (Info) -> Unit,
        onChunk: (ShortArray, Int) -> Unit,
    ) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw NoAudioException()
            extractor.selectTrack(track)
            val inFormat = extractor.getTrackFormat(track)
            val durationUs =
                if (inFormat.containsKey(MediaFormat.KEY_DURATION)) inFormat.getLong(MediaFormat.KEY_DURATION) else 0L

            val c = MediaCodec.createDecoderByType(inFormat.getString(MediaFormat.KEY_MIME)!!)
            codec = c
            c.configure(inFormat, null, null, 0)
            c.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var formatSent = false
            var pcmFloat = false
            var chunk = ShortArray(16_384)

            while (true) {
                if (isCancelled()) return
                if (!inputDone) {
                    val i = c.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val size = extractor.readSampleData(c.getInputBuffer(i)!!, 0)
                        if (size < 0) {
                            c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            c.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                            if (durationUs > 0) onProgress((extractor.sampleTime.toFloat() / durationUs).coerceIn(0f, 1f))
                            extractor.advance()
                        }
                    }
                }

                val o = c.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = c.outputFormat
                    pcmFloat = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    if (!formatSent) {
                        onFormat(Info(f.getInteger(MediaFormat.KEY_SAMPLE_RATE), f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)))
                        formatSent = true
                    }
                } else if (o >= 0) {
                    if (!formatSent) { // algunos códecs no avisan del cambio de formato
                        val f = c.outputFormat
                        onFormat(Info(f.getInteger(MediaFormat.KEY_SAMPLE_RATE), f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)))
                        formatSent = true
                    }
                    val buf = c.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                    buf.position(info.offset); buf.limit(info.offset + info.size)
                    val samples = if (pcmFloat) info.size / 4 else info.size / 2
                    if (chunk.size < samples) chunk = ShortArray(samples)
                    if (pcmFloat) {
                        val fb = buf.asFloatBuffer()
                        for (k in 0 until samples) chunk[k] = (fb.get(k).coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                    } else {
                        buf.asShortBuffer().get(chunk, 0, samples)
                    }
                    if (samples > 0) onChunk(chunk, samples)
                    val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    c.releaseOutputBuffer(o, false)
                    if (eos) break
                }
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }
}
