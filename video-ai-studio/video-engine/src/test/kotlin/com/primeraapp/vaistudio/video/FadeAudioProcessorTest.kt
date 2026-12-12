package com.primeraapp.vaistudio.video

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.primeraapp.vaistudio.core.ClipFx
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class FadeAudioProcessorTest {
    private val rate = 1000 // 1 muestra = 1 ms: fácil de razonar

    private fun run(fx: ClipFx, seconds: Int, chunk: Int = 777, channels: Int = 1): ShortArray {
        val p = FadeAudioProcessor(fx, seconds * 1_000_000L)
        p.configure(AudioFormat(rate, channels, C.ENCODING_PCM_16BIT)); p.flush()
        val total = seconds * rate
        val out = ArrayList<Short>()
        var i = 0
        while (i < total) {
            val n = minOf(chunk, total - i)
            val b = ByteBuffer.allocate(n * channels * 2).order(ByteOrder.nativeOrder())
            repeat(n * channels) { b.putShort(10_000) }
            b.flip(); p.queueInput(b)
            val o = p.output; while (o.remaining() >= 2) out += o.short
            i += n
        }
        return out.toShortArray()
    }

    @Test fun fadesInAndOutAndKeepsMiddleUntouched() {
        val s = run(ClipFx(fadeInMs = 500, fadeOutMs = 500), 4)
        assertEquals(4000, s.size)
        assertEquals(0, s[0].toInt()); assertTrue(s[250] in 4900..5100)   // mitad del fundido de entrada
        assertEquals(10_000, s[500].toInt()); assertEquals(10_000, s[2000].toInt())
        assertTrue(s[3750] in 4900..5100); assertTrue(s[3999] < 30)
    }

    @Test fun noFadeIsIdentityAndChunkSizeDoesNotMatter() {
        assertTrue(run(ClipFx(), 2).all { it.toInt() == 10_000 })
        assertArrayEquals(run(ClipFx(fadeInMs = 300, fadeOutMs = 300), 3, chunk = 1000), run(ClipFx(fadeInMs = 300, fadeOutMs = 300), 3, chunk = 13))
    }

    @Test fun stereoChannelsGetTheSameGainAndFlushRestarts() {
        val s = run(ClipFx(fadeInMs = 1000), 2, channels = 2)
        assertEquals(s[2 * 500], s[2 * 500 + 1])
        val p = FadeAudioProcessor(ClipFx(fadeInMs = 1000), 2_000_000L)
        p.configure(AudioFormat(rate, 1, C.ENCODING_PCM_16BIT)); p.flush()
        fun feed(): Int { val b = ByteBuffer.allocate(2).order(ByteOrder.nativeOrder()); b.putShort(10_000); b.flip(); p.queueInput(b); return p.output.short.toInt() }
        assertEquals(0, feed()); assertTrue(feed() in 5..15)
        p.flush(); assertEquals(0, feed())
    }

    @Test fun rejectsNon16BitAudio() {
        val p = FadeAudioProcessor(ClipFx(fadeInMs = 100), 1_000_000L)
        assertThrows(androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException::class.java) { p.configure(AudioFormat(rate, 1, C.ENCODING_PCM_FLOAT)) }
    }
}
