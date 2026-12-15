package com.primeraapp.vaistudio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeLevelerTest {
    private fun clip(speechDb: Float, silenceDb: Float = -60f) = FloatArray(200) { if (it % 2 == 0) speechDb else silenceDb } .also { }

    @Test fun measuresSpeechIgnoringSilence() {
        val loud = VolumeLeveler.speechLevelDb(clip(-18f))
        val quiet = VolumeLeveler.speechLevelDb(clip(-30f))
        assertNotNull(loud); assertNotNull(quiet)
        assertEquals(-18f, loud!!, 0.5f); assertEquals(-30f, quiet!!, 0.5f)
    }
    @Test fun almostSilenceHasNoMeasure() {
        assertNull(VolumeLeveler.speechLevelDb(FloatArray(200) { -80f }))
        assertNull(VolumeLeveler.speechLevelDb(FloatArray(5) { -10f }))
    }
    @Test fun quietClipsGoUpLoudOnesGoDown() {
        val g = VolumeLeveler.gains(listOf(-20f, -26f, -14f))   // objetivo = mediana = -20
        assertEquals(1f, g[0], 1e-4f)
        assertTrue(g[1] > 1.5f && g[1] <= VolumeLeveler.MAX_GAIN)
        assertTrue(g[2] < 0.6f && g[2] >= VolumeLeveler.MIN_GAIN)
    }
    @Test fun smallDifferencesAndUnknownAreLeftAlone() {
        val g = VolumeLeveler.gains(listOf(-20f, -20.5f, null))
        assertEquals(listOf(1f, 1f, 1f), g)
    }
    @Test fun gainsAreCapped() {
        val g = VolumeLeveler.gains(listOf(-20f, -50f, -5f))
        assertEquals(VolumeLeveler.MAX_GAIN, g[1], 1e-4f)
        assertEquals(VolumeLeveler.MIN_GAIN, g[2], 1e-4f)
    }
}
