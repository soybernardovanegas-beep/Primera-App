package com.primeraapp.vaistudio.video

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class ExactLengthAudioProcessorTest {
    private val fmt = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)

    /** Pasa [inFrames] cuadros de valor 7 por el procesador y devuelve (cuadros de salida, ¿todo lo de salida es 7 o silencio?). */
    private fun run(expectedUs: Long, inFrames: Int, chunk: Int = 1000): Pair<Int, List<Short>> {
        val p = ExactLengthAudioProcessor(expectedUs)
        p.configure(fmt); p.flush()
        val out = ArrayList<Short>()
        fun drain() { val b = p.output; while (b.remaining() >= 2) out.add(b.short) }
        var left = inFrames
        while (left > 0) {
            val n = minOf(chunk, left)
            val buf = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder())
            repeat(n * 2) { buf.putShort(7) }; buf.flip()
            p.queueInput(buf); drain(); left -= n
        }
        p.queueEndOfStream(); drain()
        return (out.size / 2) to out
    }

    @Test fun trimsAudioThatIsTooLong() {
        val (frames, data) = run(expectedUs = 1_000_000, inFrames = 48_000 + 1_024)      // 1 s esperado, llegó 1 s + 21 ms
        assertEquals(48_000, frames); assertTrue(data.all { it == 7.toShort() })
    }
    @Test fun padsSilenceWhenAudioIsTooShort() {
        val (frames, data) = run(expectedUs = 1_000_000, inFrames = 48_000 - 1_024)
        assertEquals(48_000, frames)
        assertTrue(data.takeLast(1_024 * 2).all { it == 0.toShort() }); assertTrue(data.take(1000).all { it == 7.toShort() })
    }
    @Test fun exactLengthPassesThroughAndManyCutsDoNotDrift() {
        assertEquals(24_000, run(500_000, 24_000).first)
        // 200 empalmes donde el audio llega 21 ms largo: sin el procesador serían 4,2 s de desfase; con él, cada uno mide exacto
        val total = (1..200).sumOf { run(500_000, 24_000 + 1_024).first }
        assertEquals(200 * 24_000, total)
    }
}
