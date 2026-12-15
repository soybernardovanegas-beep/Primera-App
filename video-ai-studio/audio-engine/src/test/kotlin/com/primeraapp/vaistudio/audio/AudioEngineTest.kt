package com.primeraapp.vaistudio.audio

import java.util.Random
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    // ---- detector de silencios ----
    /** 20 ms por ventana: voz a -20 dB (con variación) y pausas a -55 dB. */
    private fun levels(vararg segs: Pair<Boolean, Int>): FloatArray {
        val rnd = Random(7)
        val l = ArrayList<Float>()
        for ((voice, ms) in segs) repeat(ms / 20) { l.add(if (voice) -20f + rnd.nextFloat() * 6f - 3f else -55f + rnd.nextFloat() * 4f) }
        return l.toFloatArray()
    }

    @Test fun silenceDetectorFindsLongPauses() {
        // voz 2 s, pausa 1.5 s, voz 2 s, pausa 0.3 s, voz 1 s
        val l = levels(true to 2000, false to 1500, true to 2000, false to 300, true to 1000)
        val r = SilenceDetector.analyze(l, 20)
        assertTrue(r.reliable)
        assertEquals(1, r.cuts.size)                         // la pausa de 0.3 s no se corta
        val cut = r.cuts[0]
        assertTrue("el corte empieza tras el aire de 150 ms", kotlin.math.abs(cut.first - 2150) <= 40)
        assertTrue(kotlin.math.abs(cut.last - 3350) <= 40)
        assertEquals(2, r.keep.size)                          // voz+pausa corta unidas, y el bloque final
        assertEquals(0L, r.keep.first().first)
        assertEquals(l.size * 20L, r.keep.last().last)
    }

    @Test fun silenceDetectorTrimsLongLeadAndTail() {
        val l = levels(false to 2000, true to 3000, false to 2500)
        val r = SilenceDetector.analyze(l, 20)
        assertEquals(2, r.cuts.size)
        assertEquals(0L, r.cuts[0].first); assertEquals(l.size * 20L, r.cuts[1].last)
    }

    @Test fun silenceDetectorDoesNothingWhenNoClearVoice() {
        val flat = FloatArray(500) { -30f + (it % 3) }
        val r = SilenceDetector.analyze(flat, 20)
        assertFalse(r.reliable); assertTrue(r.cuts.isEmpty())
        assertTrue(SilenceDetector.analyze(FloatArray(3), 20).cuts.isEmpty())
    }

    @Test fun higherSensitivityCutsAtLeastAsMuch() {
        // pausas con "aire" medio (respiración, -38 dB)
        val rnd = Random(3)
        val l = ArrayList<Float>()
        repeat(4) { repeat(100) { l.add(-20f + rnd.nextFloat() * 4) }; repeat(60) { l.add(-38f + rnd.nextFloat() * 3) } }
        repeat(100) { l.add(-60f) }
        val a = SilenceDetector.analyze(l.toFloatArray(), 20, SilenceDetector.Params(sensitivity = 0.1f))
        val b = SilenceDetector.analyze(l.toFloatArray(), 20, SilenceDetector.Params(sensitivity = 0.9f))
        assertTrue(b.removedMs >= a.removedMs)
    }

    @Test fun longerMinSilenceKeepsMore() {
        val l = levels(true to 2000, false to 800, true to 2000)
        assertEquals(1, SilenceDetector.analyze(l, 20, SilenceDetector.Params(minSilenceMs = 600)).cuts.size)
        assertEquals(0, SilenceDetector.analyze(l, 20, SilenceDetector.Params(minSilenceMs = 1500)).cuts.size)
    }

    // ---- ajuste de subtítulos a la voz ----
    private fun realLevels(): FloatArray =
        javaClass.getResource("/levels_tts.csv")!!.readText().split(',').map { it.toFloat() }.toFloatArray()

    @Test fun cueAlignerFixesModelTimingsOnRealSpeech() {
        // Audio real (voz sintética): frase A, pausa de 2 s, frase B. Medido con ffmpeg sobre los archivos
        // originales: la voz de A termina en 5720 ms; la de B empieza en 8251 ms y termina en 13691 ms.
        // Los tiempos de abajo son EXACTAMENTE los que devolvió gemini-3.5-flash-lite en la prueba real.
        val fromModel = listOf(
            CueAligner.Span(0, 2200), CueAligner.Span(2200, 5900), CueAligner.Span(7800, 11200), CueAligner.Span(11200, 13000),
        )
        val fixed = CueAligner.snap(fromModel, realLevels(), 20)
        fun err(a: Long, truth: Long) = kotlin.math.abs(a - truth)
        // fin de la frase A: el modelo falló 180 ms
        assertTrue("fin A: antes ${err(5900, 5720)} ms, después ${err(fixed[1].endMs, 5720)} ms", err(fixed[1].endMs, 5720) <= 60)
        // inicio de B: el modelo falló 451 ms
        assertTrue("inicio B: antes ${err(7800, 8251)} ms, después ${err(fixed[2].startMs, 8251)} ms", err(fixed[2].startMs, 8251) <= 60)
        // final de B: el modelo falló 691 ms
        assertTrue("fin B: antes ${err(13000, 13691)} ms, después ${err(fixed[3].endMs, 13691)} ms", err(fixed[3].endMs, 13691) <= 80)
        fixed.zipWithNext().forEach { (a, b) -> assertTrue(a.endMs <= b.startMs) }
        assertTrue(fixed.all { it.endMs > it.startMs })
    }

    @Test fun cueAlignerKeepsTimesWhenNoNearbyBoundary() {
        val l = FloatArray(500) { -20f + (it % 5) } // voz continua, sin pausas
        val spans = listOf(CueAligner.Span(1000, 3000))
        assertEquals(spans, CueAligner.snap(spans, l, 20))
        assertEquals(spans, CueAligner.snap(spans, FloatArray(4), 20))
    }

    @Test fun cueAlignerDoesNotMoveFarther() {
        val l = levels(false to 3000, true to 2000, false to 3000)    // voz entre 3.0 y 5.0 s
        val r = CueAligner.snap(listOf(CueAligner.Span(3300, 4800)), l, 20, maxShiftMs = 500)[0]
        assertTrue(r.startMs in 2900..3100)    // arranque a ~3.0 s, dentro del radio de 500 ms
        assertTrue(r.endMs in 4900..5100)
        val far = CueAligner.snap(listOf(CueAligner.Span(1000, 2000)), l, 20, maxShiftMs = 500)[0]
        assertEquals(CueAligner.Span(1000, 2000), far)    // el arranque real está a 2 s de distancia: no se mueve
    }

    // Un clip ya cortado (2-3 s, casi todo voz) no debe analizarse "contra sí mismo": su 10 % más bajo es voz suave, no ruido de fondo.
    private fun softAndLoudSpeech(): FloatArray {
        val l = ArrayList<Float>()
        fun add(db: Float, ms: Int) = repeat(ms / 20) { l += db }
        repeat(20) { add(-70f, 1000); add(-22f, 1500); add(-45f, 1000); add(-24f, 1500) }   // pausas largas + voz fuerte + palabras suaves
        return l.toFloatArray()
    }

    @Test fun cutSliceKeepsSoftSpeechWhenThresholdComesFromTheWholeRecording() {
        val whole = softAndLoudSpeech()
        val slice = whole.copyOfRange(50, 50 + 4000 / 20)          // 4 s: voz fuerte + palabra suave, sin pausa
        val alone = SilenceDetector.analyze(slice, 20)               // como antes: el umbral sale del propio trozo
        val ref = SilenceDetector.analyze(slice, 20, reference = whole)
        assertTrue("sin referencia recortaba voz suave", alone.cuts.isNotEmpty())
        assertTrue("con la grabación completa de referencia no se corta nada", ref.cuts.isEmpty())
        assertEquals(listOf(0L..4000L), ref.keep)
    }

    @Test fun realPausesAreStillCutWithWholeRecordingAsReference() {
        val whole = softAndLoudSpeech()
        val r = SilenceDetector.analyze(whole.copyOfRange(0, 20 * 1000 / 20 + 3000 / 20), 20, reference = whole)   // incluye 1 s de pausa al inicio
        assertTrue(r.cuts.isNotEmpty() && r.cuts.first().first == 0L)
    }
}
