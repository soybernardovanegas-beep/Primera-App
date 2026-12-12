package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class SpeedAllTest {
    @Test fun appliesToEveryClip() {
        val t = Timeline(List(5) { TimelineClip(assetId = "a", uri = "u", name = "n", sourceDurationMs = 10_000) })
        val r = TimelineOps.setSpeedAll(t, 1.2f)
        assertTrue(r.clips.all { it.speed == 1.2f })
        assertTrue(kotlin.math.abs(t.totalMs * 5 / 6 - r.totalMs) <= 5)
    }
}
