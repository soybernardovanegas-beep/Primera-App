package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class AutoEditTest {
    private fun frame(t: Long, base: Float, rnd: Random, noise: Float = 0.01f) =
        FrameSample(t, FloatArray(64) { (base + (rnd.nextFloat() - 0.5f) * noise).coerceIn(0f, 1f) })

    /** Escenas de luminancia 0.2 -> 0.7 -> 0.35, una muestra cada 500 ms; los saltos caen en 9 750 y 19 750 ms. */
    private fun scenes(): List<FrameSample> {
        val r = Random(1)
        return (0 until 60).map { i -> frame(i * 500L, when { i < 20 -> 0.2f; i < 40 -> 0.7f; else -> 0.35f }, r) }
    }

    private fun clip(dur: Long, id: String = "a", speed: Float = 1f, start: Long = 0, end: Long = dur) =
        TimelineClip(id = id, assetId = "x", uri = "u", name = "n", sourceDurationMs = dur, startMs = start, endMs = end, speed = speed)

    @Test fun findsRealSceneChangesOnly() {
        val cuts = AutoEdit.sceneCuts(scenes(), 0, 30_000)
        assertEquals(2, cuts.size)
        assertTrue(abs(cuts[0] - 9_750) <= 250); assertTrue(abs(cuts[1] - 19_750) <= 250)
    }

    @Test fun noCutsInContinuousVideoEvenWithNoise() {
        val r = Random(2)
        val s = (0 until 60).map { frame(it * 500L, 0.5f, r, noise = 0.06f) }
        assertTrue(AutoEdit.sceneCuts(s, 0, 30_000).isEmpty())
        assertTrue(AutoEdit.sceneCuts(emptyList(), 0, 1000).isEmpty())
        assertTrue(AutoEdit.sceneCuts(s.take(1), 0, 1000).isEmpty())
    }

    @Test fun cutsNearEdgesOrTooCloseAreDropped() {
        val r = Random(3)
        // salto a los 500 ms del inicio y otro a 600 ms después: ninguno cumple escena mínima de 1,5 s
        val s = (0 until 20).map { i -> frame(i * 500L, if (i < 2) 0.1f else if (i < 3) 0.8f else 0.3f, r) }
        assertTrue(AutoEdit.sceneCuts(s, 0, 10_000).isEmpty())
    }

    @Test fun cutsMapToTimelineWithSpeedAndOffsets() {
        val t = Timeline(listOf(clip(10_000, "a", speed = 2f, start = 2_000, end = 10_000), clip(10_000, "b")))
        // clip a dura 4 s en la línea de tiempo; corte en fuente 6 000 => 2 000 ms de clip => global 2 000. Clip b empieza en 4 000.
        val g = AutoEdit.cutsToTimeline(t, mapOf("a" to listOf(6_000L, 1_000L), "b" to listOf(5_000L)))
        assertEquals(listOf(9_000L, 2_000L), g)   // 1 000 queda fuera del recorte de a y se ignora
    }

    @Test fun audioAndMotionBins() {
        val db = FloatArray(100) { if (it < 50) -80f else -20f }   // 2 s de 20 ms: 1 s callado, 1 s fuerte
        val b = AutoEdit.audioBins(db, 20, 1000)
        assertEquals(2, b.size); assertEquals(0f, b[0]); assertEquals(60f, b[1], 1e-3f)
        val r = Random(4)
        val s = (0..4).map { frame(it * 500L, if (it < 3) 0.2f else 0.8f, r) }
        val m = AutoEdit.motionBins(s, 0, 2000, 1000)
        assertTrue(m[1] > 0.3f && m[0] < 0.05f)
    }

    @Test fun highlightsPickBusiestSegmentsInOrder() {
        // 20 s: actividad en 3–5 s y 14–16 s
        val motion = FloatArray(20) { if (it in 3..5 || it in 14..16) 1f else 0.05f }
        val audio = FloatArray(20) { if (it in 3..5 || it in 14..16) 50f else 5f }
        val r = AutoEdit.highlights(motion, audio, 20_000, 6_000)
        assertEquals(2, r.size)
        assertTrue(r[0].first in 2_000..4_000 && r[1].first in 13_000..15_000)
        assertTrue(r.sumOf { it.last - it.first + 1 } <= 7_000)
        assertTrue(r[0].first < r[1].first)
    }

    @Test fun highlightsDoNothingWhenAlreadyShortAndNeverOverlap() {
        assertTrue(AutoEdit.highlights(FloatArray(5), FloatArray(5), 5_000, 10_000).isEmpty())
        val rnd = Random(5)
        val m = FloatArray(60) { rnd.nextFloat() }; val a = FloatArray(60) { rnd.nextFloat() * 60 }
        val r = AutoEdit.highlights(m, a, 60_000, 15_000)
        assertTrue(r.zipWithNext().all { (x, y) -> x.last < y.first })
        assertTrue(r.sumOf { it.last - it.first + 1 } in 12_000..18_000)
    }

    @Test fun colorSuggestionIsGentleAndNeutralWhenGood() {
        val r = Random(6)
        fun frames(lo: Float, hi: Float) = (0 until 10).map { FrameSample(it * 500L, FloatArray(64) { lo + (hi - lo) * r.nextFloat() }) }
        val dark = AutoEdit.suggestColor(frames(0.05f, 0.35f))
        assertTrue(dark.brightness > 0.05f && dark.brightness <= 0.2f); assertTrue(dark.contrast > 0f && dark.contrast <= 0.25f)
        val good = AutoEdit.suggestColor(frames(0.05f, 0.9f))
        assertTrue(good.isNeutral || abs(good.brightness) < 0.05f)
        val bright = AutoEdit.suggestColor(frames(0.6f, 0.98f))
        assertTrue(bright.brightness < 0f && bright.brightness >= -0.2f)
        assertTrue(AutoEdit.suggestColor(emptyList()).isNeutral)
    }

    @Test fun highlightsAcrossManyShortClipsRespectsTarget() {
        // 60 clips de 5 s: antes dejaba >=3 s de cada uno (180 s) aunque el objetivo fuera 30 s
        val rnd = Random(9)
        val k = 60
        val r = AutoEdit.highlightsAcross(List(k) { FloatArray(5) { rnd.nextFloat() } }, List(k) { FloatArray(5) { rnd.nextFloat() * 50 } },
            List(k) { 5_000L }, List(k) { 1f }, 30_000L)
        val kept = r.sumOf { l -> l.sumOf { it.last - it.first + 1 } }
        assertTrue("kept=$kept", kept in 27_000..33_000)
        assertTrue(r.count { it.isEmpty() } > 40)
    }

    @Test fun reelWindowsPickBestNonOverlapping() {
        // 100 s con actividad fuerte en 10–19 s y 60–69 s
        val motion = FloatArray(100) { if (it in 10..19 || it in 60..69) 1f else 0.05f }
        val audio = FloatArray(100) { if (it in 10..19 || it in 60..69) 50f else 5f }
        val r = AutoEdit.reelWindows(motion, audio, 100_000, 10_000, 3)
        assertEquals(3, r.size)
        assertTrue(r.take(2).any { it.first == 10_000L } && r.take(2).any { it.first == 60_000L })
        assertTrue(r.all { it.last - it.first + 1 == 10_000L })
        for (i in r.indices) for (j in i + 1 until r.size) assertTrue(r[i].last < r[j].first || r[j].last < r[i].first)
        assertTrue(AutoEdit.reelWindows(motion, audio, 100_000, 120_000, 2).isEmpty())
        assertEquals(1, AutoEdit.reelWindows(FloatArray(20), FloatArray(20), 20_000, 15_000, 3).size)
    }

    @Test fun snapToCuesDoesNotCutSentences() {
        val cues = listOf(SubtitleCue(startMs = 8_000, endMs = 11_000, text = "a"), SubtitleCue(startMs = 18_000, endMs = 21_000, text = "b"))
        val r = AutoEdit.snapToCues(10_000L..19_999L, cues, 100_000)
        assertEquals(8_000L, r.first); assertEquals(20_999L, r.last)
        val far = AutoEdit.snapToCues(10_000L..19_999L, listOf(SubtitleCue(startMs = 2_000, endMs = 11_000, text = "x")), 100_000)
        assertEquals(10_000L, far.first)
    }
}
