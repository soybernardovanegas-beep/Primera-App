package com.primeraapp.vaistudio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameFitShiftTest {
    @Test fun neverExposesEdges() {
        for (k in listOf(1f, 0.8f, 0.6f)) for (x in listOf(-1f, -0.5f, 0.3f, 1f)) {
            val half = k * (16f / 9f) / (9f / 16f)
            val s = FrameFit.shiftOut(x, 16f / 9f, 9f / 16f, k)
            assertTrue(Math.abs(s) <= maxOf(0f, half - 1f) + 1e-4f)
        }
    }
    @Test fun noShiftWhenWholeFrameFits() {
        assertEquals(0f, FrameFit.shiftOut(0.8f, 16f / 9f, 9f / 16f, (9f / 16f) / (16f / 9f)), 1e-4f)
    }
}
