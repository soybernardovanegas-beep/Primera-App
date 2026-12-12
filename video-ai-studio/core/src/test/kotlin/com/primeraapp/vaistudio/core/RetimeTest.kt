package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class RetimeTest {
    private fun clip(s: Long, e: Long, speed: Float = 1f, id: String = "c") = TimelineClip(id = id, assetId = "a", uri = "u", name = "n", sourceDurationMs = 100_000, startMs = s, endMs = e, speed = speed)
    private fun cue(s: Long, e: Long) = SubtitleCue(startMs = s, endMs = e, text = "x")

    @Test fun trimmingTheStartShiftsSubtitlesBack() {
        val old = Timeline(listOf(clip(0, 60_000)), subtitles = listOf(cue(20_000, 24_000)))
        val new = old.copy(clips = listOf(clip(10_000, 60_000)))
        val r = SubtitleRetime.retime(old, new).single()
        assertEquals(10_000L, r.startMs); assertEquals(14_000L, r.endMs)
    }

    @Test fun deletingTheMiddleKeepsLaterSubtitlesAndDropsDeletedOnes() {
        val old = Timeline(listOf(clip(0, 30_000, id = "a")), subtitles = listOf(cue(5_000, 8_000), cue(12_000, 15_000), cue(25_000, 28_000)))
        // se borran los segundos 10–20: queda 0–10 y 20–30 (mismo archivo, dos clips)
        val new = old.copy(clips = listOf(clip(0, 10_000, id = "a"), clip(20_000, 30_000, id = "b")))
        val r = SubtitleRetime.retime(old, new)
        assertEquals(2, r.size)
        assertEquals(5_000L, r[0].startMs)
        assertEquals(15_000L, r[1].startMs) // 25 s de origen → 10 s + 5 s
    }

    @Test fun speedChangeScalesSubtitles() {
        val old = Timeline(listOf(clip(0, 60_000)), subtitles = listOf(cue(20_000, 30_000)))
        val new = old.copy(clips = listOf(clip(0, 60_000, speed = 2f)))
        val r = SubtitleRetime.retime(old, new).single()
        assertEquals(10_000L, r.startMs); assertTrue(kotlin.math.abs(r.endMs - 15_000L) <= 2)
    }

    @Test fun glossaryReplacesWholeWordsIgnoringCase() {
        val rules = Glossary.parse("dropy=Dropi\n  xolbeta = XOLVETA\nlinea sin igual\n=x")
        assertEquals(2, rules.size)
        assertEquals("Uso Dropi y XOLVETA, no dropying.", Glossary.apply("Uso dropy y Xolbeta, no dropying.", rules))
    }
}
