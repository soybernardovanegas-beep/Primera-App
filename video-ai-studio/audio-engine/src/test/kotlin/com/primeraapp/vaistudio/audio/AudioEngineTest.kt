package com.primeraapp.vaistudio.audio

import java.util.Random
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEngineTest {
    private val sr = 16_000

    private fun db(x: Double) = 20 * log10(x.coerceAtLeast(1e-9))

    /** Ráfagas de tono de 440 Hz (0,4 s) con pausas (0,2 s) entre 2 s y 7 s, como una voz entrecortada. */
    private fun speechLike(noiseSigma: Double): Pair<FloatArray, FloatArray> {
        val rnd = Random(42)
        val total = 8 * sr
        val clean = FloatArray(total)
        val noisy = FloatArray(total)
        for (i in 0 until total) {
            val t = i.toDouble() / sr
            val on = t in 2.0..7.0 && (t % 0.6) < 0.4
            val tone = if (on) 0.3 * sin(2 * PI * 440 * t) else 0.0
            clean[i] = tone.toFloat()
            noisy[i] = (tone + noiseSigma * rnd.nextGaussian()).toFloat()
        }
        return clean to noisy
    }

    private fun denoise(x: FloatArray, strength: Float): FloatArray {
        val d = SpectralDenoiser(sr, strength)
        val out = ArrayList<Float>(x.size)
        var pos = 0
        while (pos < x.size) {
            val len = minOf(1000, x.size - pos)
            d.process(x.copyOfRange(pos, pos + len)).forEach { out.add(it) }
            pos += len
        }
        d.finish().forEach { out.add(it) }
        return out.toFloatArray()
    }

    @Test fun fftRoundTrip() {
        val f = Fft(256)
        val re = FloatArray(256) { sin(it * 0.3f) }
        val orig = re.copyOf()
        val im = FloatArray(256)
        f.transform(re, im); f.transform(re, im, inverse = true)
        for (i in re.indices) assertEquals(orig[i], re[i], 1e-4f)
    }

    @Test fun fftFindsToneBin() {
        val f = Fft(1024)
        val re = FloatArray(1024) { sin(2 * PI * 64 * it / 1024).toFloat() }
        val im = FloatArray(1024)
        f.transform(re, im)
        val mags = FloatArray(512) { kotlin.math.hypot(re[it], im[it]) }
        assertEquals(64, mags.indices.maxByOrNull { mags[it] })
    }

    @Test fun denoiserKeepsLengthExactly() {
        val (_, noisy) = speechLike(0.03)
        assertEquals(noisy.size, denoise(noisy, 0.6f).size)
    }

    @Test fun denoiserReducesNoiseInPauseAndKeepsSpeech() {
        val (_, noisy) = speechLike(0.03)
        val out = denoise(noisy, 0.7f)
        // pausa final: solo ruido (7.2 s - 7.9 s)
        val a = (7.2 * sr).toInt(); val b = (7.9 * sr).toInt()
        val drop = db(Dsp.rms(noisy, a, b)) - db(Dsp.rms(out, a, b))
        assertTrue("el ruido debe bajar al menos 10 dB, bajó $drop", drop > 10)
        // zona con ráfagas (4 s - 6 s): el nivel de la señal se conserva dentro de 3 dB
        val c = 4 * sr; val d = 6 * sr
        val diff = db(Dsp.rms(out, c, d)) - db(Dsp.rms(noisy, c, d))
        assertTrue("la señal cambió $diff dB", kotlin.math.abs(diff) < 3)
    }

    @Test fun cleanSpeechLikeIsNotDamaged() {
        val (clean, _) = speechLike(0.0)
        val out = denoise(clean, 0.6f)
        val c = 4 * sr; val d = 6 * sr
        assertEquals(0.0, db(Dsp.rms(out, c, d)) - db(Dsp.rms(clean, c, d)), 2.0)
    }

    @Test fun highPassRemovesLowRumble() {
        val hp = HighPass(sr, 80f)
        val rumble = FloatArray(sr * 2) { (0.5 * sin(2 * PI * 20 * it / sr)).toFloat() }
        hp.process(rumble)
        assertTrue(Dsp.rms(rumble, sr, 2 * sr) < 0.05)
        val hp2 = HighPass(sr, 80f)
        val voice = FloatArray(sr * 2) { (0.5 * sin(2 * PI * 500 * it / sr)).toFloat() }
        hp2.process(voice)
        assertEquals(0.5 / Math.sqrt(2.0), Dsp.rms(voice, sr, 2 * sr), 0.03)
    }

    @Test fun gainAndLimiter() {
        assertEquals(1f, Dsp.gainFor(-20f), 1e-4f)
        assertEquals(2f, Dsp.gainFor(-26.02f), 0.01f)
        assertTrue(Dsp.gainFor(-80f) <= 8.01f) // máx +18 dB
        assertTrue(Dsp.softLimit(5f) < 0.98f)
        assertEquals(0.3f, Dsp.softLimit(0.3f), 1e-6f)
    }

    @Test fun wavHeaderIsValid() {
        val h = Wav.header(44100, 2, 1000)
        assertEquals("RIFF", String(h, 0, 4)); assertEquals("WAVE", String(h, 8, 4))
        assertEquals(44, h.size)
    }
}
