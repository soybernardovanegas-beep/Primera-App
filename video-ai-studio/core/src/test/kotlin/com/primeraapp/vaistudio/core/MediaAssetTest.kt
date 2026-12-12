package com.primeraapp.vaistudio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaAssetTest {
    @Test fun formatDuration_formatsMinutesSecondsTenths() {
        assertEquals("1:05.5", 65_500L.formatDuration())
        assertEquals("0:00.0", 0L.formatDuration())
    }

    @Test fun portraitDetection() {
        val a = MediaAsset("1", "content://x", "a.mp4", 1000, 1080, 1920, 10)
        assertTrue(a.isPortrait)
        assertEquals("1080x1920", a.resolutionLabel)
    }
}
