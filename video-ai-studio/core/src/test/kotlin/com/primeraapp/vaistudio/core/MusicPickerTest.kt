package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class MusicPickerTest {
    private fun t(n: String, sec: Long) = MusicTrack(id = n, name = n, fileName = "$n.mp3", durationMs = sec * 1000)

    @Test fun doesNotRepeatWhileTracksLastAndPrefersLongEnough() {
        val lib = listOf(t("corta", 10), t("a", 60), t("b", 90))
        val r = MusicPicker.inOrder(lib, listOf(30_000, 30_000, 30_000))
        assertEquals(listOf("a", "b", "corta"), r.map { it!!.id })      // las largas primero; la corta solo cuando no queda otra
    }

    @Test fun repeatsWhenFewerTracksThanReelsAndHandlesEmpty() {
        assertEquals(listOf("a", "a"), MusicPicker.inOrder(listOf(t("a", 60)), listOf(30_000, 30_000)).map { it!!.id })
        assertEquals(listOf(null, null), MusicPicker.inOrder(emptyList(), listOf(1L, 2L)))
    }

    @Test fun hookSkipsQuietIntroButNotWhenTooShort() {
        // ventanas de 20 ms: 8 s de intro suave (-40 dB) y luego fuerte (-12 dB) hasta 60 s
        val lv = FloatArray(3000) { if (it < 400) -40f else -12f }
        val h = MusicPicker.hookStartMs(lv, 20, 60_000, 30_000)
        assertTrue("h=$h", h in 7_000..8_000)
        assertEquals(0L, MusicPicker.hookStartMs(lv, 20, 60_000, 55_000))          // dejaría menos de lo necesario
        assertEquals(0L, MusicPicker.hookStartMs(FloatArray(3000) { -12f }, 20, 60_000, 30_000))   // sin intro
        assertEquals(0L, MusicPicker.hookStartMs(FloatArray(3) { -12f }, 20, 60_000, 1_000))
    }
}

class FillersTest {
    @Test fun detectsOnlyWholeCuesMadeOfFiller() {
        assertTrue(Fillers.isFiller("Eh..."));  assertTrue(Fillers.isFiller("Mmm, este"));  assertTrue(Fillers.isFiller("O sea, eh"))
        assertFalse(Fillers.isFiller("Eh, vamos a empezar"))
        assertFalse(Fillers.isFiller("Bueno"))                // sin muletilla "fuerte" no se corta (podría ser contenido)
        assertFalse(Fillers.isFiller("")); assertFalse(Fillers.isFiller("no"))
        val r = Fillers.ranges(listOf(SubtitleCue(startMs = 1000, endMs = 1600, text = "Eh"), SubtitleCue(startMs = 2000, endMs = 4000, text = "Hola a todos")))
        assertEquals(listOf(1000L..1599L), r)
    }
}

class ReframeMathTest {
    @Test fun shiftIsClampedToWhatCanBeCropped() {
        val src = 16f / 9f; val dst = 9f / 16f
        val w = ReframeMath.visibleFraction(src, dst)
        assertEquals(0.316f, w, 0.01f)
        assertEquals(-0.5f, ReframeMath.shiftNdc(0.5f, src, dst), 1e-4f)              // cara a la derecha → el video se mueve a la izquierda
        assertEquals(-(1f - w), ReframeMath.shiftNdc(1f, src, dst), 1e-4f)           // tope: no muestra bordes vacíos
        assertEquals(0f, ReframeMath.shiftNdc(0.9f, 1f, 1f), 1e-6f)                  // si el video ya es del formato, nada
    }

    @Test fun decidePrefersFacesThenMotionThenNothing() {
        assertEquals(0.4f, ReframeMath.decide(listOf(0.1f, 0.4f, 0.9f, 0.4f), listOf(-0.5f))!!, 1e-6f)
        assertEquals(-0.2f, ReframeMath.decide(listOf(0.3f), listOf(-0.2f, -0.2f, -0.2f, -0.3f, -0.1f))!!, 1e-6f)
        assertNull(ReframeMath.decide(emptyList(), listOf(0.1f)))
    }
}
