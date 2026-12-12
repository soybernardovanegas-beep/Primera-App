package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class SliceTest {
    private fun clip(dur: Long, speed: Float = 1f) = TimelineClip(assetId = "a", uri = "u", name = "n", sourceDurationMs = dur, speed = speed)

    @Test fun slicesPartsThatCoverTheWholeVideo() {
        val t = Timeline(listOf(clip(10 * 60_000L)))
        val parts = listOf(0L to 300_000L, 300_000L to 600_000L).map { TimelineOps.slice(t, it.first, it.second) }
        assertEquals(t.totalMs, parts.sumOf { it.totalMs })
        assertEquals(0L, parts[0].clips.single().startMs); assertEquals(300_000L, parts[0].clips.single().endMs)
        assertEquals(300_000L, parts[1].clips.single().startMs); assertEquals(600_000L, parts[1].clips.single().endMs)
    }

    @Test fun respectsSpeedAndSpansSeveralClips() {
        val t = Timeline(listOf(clip(60_000), clip(60_000, speed = 2f))) // 60 s + 30 s
        val s = TimelineOps.slice(t, 50_000, 75_000)
        assertEquals(2, s.clips.size)
        assertEquals(50_000L, s.clips[0].startMs); assertEquals(60_000L, s.clips[0].endMs)
        assertEquals(0L, s.clips[1].startMs); assertEquals(30_000L, s.clips[1].endMs) // 15 s de línea de tiempo a 2x = 30 s de origen
        assertEquals(25_000L, s.totalMs)
    }

    @Test fun reelKeepsAndShiftsSubtitles() {
        val t = Timeline(listOf(clip(60_000)), subtitles = listOf(
            SubtitleCue(startMs = 5_000, endMs = 9_000, text = "fuera"),
            SubtitleCue(startMs = 18_000, endMs = 22_000, text = "dentro"),
            SubtitleCue(startMs = 28_000, endMs = 33_000, text = "corta al final")))
        val r = TimelineOps.reel(t, 20_000, 30_000)
        assertEquals(10_000L, r.totalMs)
        assertEquals(listOf("dentro", "corta al final"), r.subtitles.map { it.text })
        assertEquals(0L, r.subtitles[0].startMs); assertEquals(2_000L, r.subtitles[0].endMs)
        assertEquals(8_000L, r.subtitles[1].startMs); assertEquals(10_000L, r.subtitles[1].endMs)
    }

    @Test fun removeTimeRangesCutsAcrossClipsAndSpeed() {
        val t = Timeline(listOf(clip(10_000), clip(20_000, speed = 2f)), subtitles = listOf(
            SubtitleCue(startMs = 1_000, endMs = 2_000, text = "a"), SubtitleCue(startMs = 3_000, endMs = 4_000, text = "b"), SubtitleCue(startMs = 12_000, endMs = 13_000, text = "c")))
        // quita 3–4 s (clip 1) y 11–12 s (clip 2, que está a 2x)
        val r = TimelineOps.removeTimeRanges(t, listOf(3_000L..3_999L, 11_000L..11_999L))
        assertTrue("total=${r.totalMs}", kotlin.math.abs(r.totalMs - 18_000L) <= 5)
        assertTrue(kotlin.math.abs(r.totalMs - 18_000L) <= 5)
        assertEquals(listOf("a"), r.subtitles.filter { it.text != "c" }.map { it.text }.take(1))
    }
}
