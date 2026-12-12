package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class DuckingTest {
    private fun clip(dur: Long, uri: String = "u", muted: Boolean = false, speed: Float = 1f) =
        TimelineClip(assetId = "a", uri = uri, name = "n", sourceDurationMs = dur, muted = muted, speed = speed)

    /** 10 s: voz (-20 dB) de 2 a 4 s, ruido de fondo (-60 dB) el resto. */
    private fun speechLevels() = FloatArray(500) { if (it in 100 until 200) -20f else -60f }

    @Test fun maskFindsVoiceAndIgnoresFlatAudio() {
        val m = Ducking.voiceMask(speechLevels())
        assertTrue(m[150] && !m[50] && !m[300])
        assertTrue(Ducking.voiceMask(FloatArray(500) { -30f }).none { it })               // sin rango dinámico: no hay voz clara
        assertTrue(Ducking.voiceMask(FloatArray(500) { Ducking.NO_AUDIO }).none { it })   // sin audio
    }

    @Test fun envelopeDucksBeforeHoldsAfterAndRecovers() {
        val e = Ducking.envelope(Ducking.voiceMask(speechLevels()))
        assertEquals(1f, e[10], 1e-4f)                        // lejos de la voz: volumen normal
        assertEquals(0.25f, e[150], 1e-4f)                    // durante la voz: bajo
        assertTrue(e[99] < 1f)                                // empieza a bajar antes de la primera palabra
        assertTrue(e[205] < 0.5f)                             // se mantiene un momento tras la voz
        assertTrue(e[215] > e[205] && e[300] > 0.99f)         // y luego sube de forma gradual
        assertTrue(e.all { it in 0.25f - 1e-4f..1f + 1e-4f })
    }

    @Test fun shortGapsBetweenWordsDoNotPump() {
        val lv = FloatArray(300) { if (it % 20 < 15 && it in 50 until 250) -20f else -60f }  // palabras con pausas de 100 ms
        val e = Ducking.envelope(Ducking.voiceMask(lv))
        assertTrue((60 until 240).all { e[it] < 0.3f })
    }

    @Test fun voiceLevelsFollowSpeedMutingOverrideAndVoiceTracks() {
        val lv = FloatArray(500) { if (it in 100 until 200) -20f else -60f }   // voz 2–4 s del archivo
        // clip a 2x que empieza en 0: la voz cae en 1–2 s de la línea de tiempo
        val t = Timeline(listOf(clip(10_000, speed = 2f)))
        val v = Ducking.voiceLevels(t) { lv }
        assertEquals(-20f, v[75]); assertEquals(-60f, v[10]); assertEquals(-60f, v[110])
        // silenciado: no cuenta como voz
        assertTrue(Ducking.voiceLevels(Timeline(listOf(clip(10_000, muted = true)))) { lv }.all { it == Ducking.NO_AUDIO })
        // el audio de reemplazo manda sobre el original
        val ov = Timeline(listOf(clip(10_000)), audioOverride = AudioOverride("ov", "n", 10_000, 1f))
        assertTrue(Ducking.voiceLevels(ov) { u -> if (u == "ov") FloatArray(500) { -20f } else lv }[10] == -20f)
        // voz en off que empieza a los 5 s
        val vt = Timeline(listOf(clip(10_000, muted = true)), tracks = listOf(AudioTrack(uri = "v", name = "v", durationMs = 2000, startMs = 5000, kind = TrackKind.VOICE)))
        val vv = Ducking.voiceLevels(vt) { FloatArray(100) { -20f } }
        assertEquals(-20f, vv[260]); assertEquals(Ducking.NO_AUDIO, vv[100])
    }
}
