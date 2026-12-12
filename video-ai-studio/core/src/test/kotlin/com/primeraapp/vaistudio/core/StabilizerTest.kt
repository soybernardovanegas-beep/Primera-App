package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class StabilizerTest {
    private val w = 96; private val h = 54

    /** Imagen analítica con textura en todas las escalas, vista con un desplazamiento (ox, oy) en píxeles. */
    private fun frame(ox: Float, oy: Float) = FloatArray(w * h) { i ->
        val x = (i % w) + ox; val y = (i / w) + oy
        (0.5f + 0.2f * sin(0.35f * x) + 0.2f * sin(0.23f * y + 1f) + 0.1f * sin(0.11f * (x + y)) + 0.1f * sin(0.7f * x + 0.5f * y)).coerceIn(0f, 1f)
    }

    @Test fun motionRecoversKnownShiftWithSubpixelPrecision() {
        // b(p + s) = a(p)  =>  b = a visto con offset (oa - s)
        for ((sx, sy) in listOf(2.0f to -1.0f, -3.4f to 2.6f, 0f to 0f, 5.5f to -4.5f)) {
            val a = frame(10f, 20f); val b = frame(10f - sx, 20f - sy)
            val (ex, ey) = Stabilizer.motion(a, b, w, h, 6)
            assertEquals("x de $sx", sx, ex, 0.3f); assertEquals("y de $sy", sy, ey, 0.3f)
        }
    }

    @Test fun pathMatchesTrueCameraWalk() {
        val r = Random(7); var ox = 0f; var oy = 0f
        val offsets = (0 until 40).map { ox += (r.nextFloat() - 0.5f) * 4f; oy += (r.nextFloat() - 0.5f) * 3f; ox to oy }
        val (px, py) = Stabilizer.path(offsets.map { frame(it.first, it.second) }, w, h)
        for (i in offsets.indices) { assertEquals(offsets[0].first - offsets[i].first, px[i], 0.7f); assertEquals(offsets[0].second - offsets[i].second, py[i], 0.7f) }
    }

    @Test fun planReducesJitterAndStaysWithinZoomMargin() {
        val r = Random(3)
        val frames = (0 until 60).map { i -> frame(i * 0.5f + (r.nextFloat() - 0.5f) * 5f, (r.nextFloat() - 0.5f) * 4f) } // paneo suave + temblor
        val red = Stabilizer.jitterReduction(frames, w, h)
        assertTrue("reducción $red", red > 0.5f)
        val t = Stabilizer.plan(frames, w, h, 1000, 100)!!
        assertEquals(60, t.dx.size); assertTrue(t.zoom in 1.04f..1.15f)
        assertTrue(t.dx.all { abs(it) <= t.zoom - 1f + 1e-6f } && t.dy.all { abs(it) <= t.zoom - 1f + 1e-6f })
    }

    @Test fun steadyVideoNeedsAlmostNoCorrection() {
        val frames = List(20) { frame(5f, 5f) }
        val t = Stabilizer.plan(frames, w, h, 0, 100)!!
        assertTrue(t.dx.all { abs(it) < 0.01f } && t.dy.all { abs(it) < 0.01f }); assertEquals(1.04f, t.zoom, 1e-4f)
        assertNull(Stabilizer.plan(frames.take(3), w, h, 0, 100))
    }

    @Test fun trackInterpolatesAndIsZeroOutside() {
        val t = StabTrack(1000, 100, floatArrayOf(0f, 0.1f, 0.2f), floatArrayOf(0f, -0.1f, 0f), 1.1f)
        assertEquals(0f to 0f, t.at(500)); assertEquals(0.05f, t.at(1050).first, 1e-5f); assertEquals(-0.05f, t.at(1050).second, 1e-5f)
        assertEquals(0.2f, t.at(1200).first, 1e-5f); assertEquals(0f to 0f, t.at(5000))
        val clip = TimelineClip(assetId = "a", uri = "u", name = "n", sourceDurationMs = 10_000)
        val s = TimelineOps.splitAt(TimelineOps.setStab(Timeline(listOf(clip)), clip.id, t), 4000)
        assertTrue(s.clips.size == 2 && s.clips.all { it.stab == t })   // la corrección sigue valiendo en cada pedazo
    }
}
