package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class ExportPartsTest {
    private fun clip(ms: Long) = TimelineClip(assetId = "a", uri = "u", name = "n", sourceDurationMs = ms)
    private fun tl(n: Int, each: Long) = Timeline(List(n) { clip(each) })

    @Test fun shortVideosAreNotSplit() { assertEquals(1, ExportParts.split(tl(10, 30_000)).size) }
    @Test fun singleHugeClipCannotBeSplit() { assertEquals(1, ExportParts.split(tl(1, 20 * 60_000L)).size) }

    @Test fun longVideoSplitsOnClipBoundariesAndCoversEverything() {
        val t = tl(100, 10_000)    // 16 min 40 s
        val parts = ExportParts.split(t)
        assertTrue(parts.size in 5..7)
        assertEquals(t.totalMs, parts.sumOf { it.durationMs })
        assertEquals(100, parts.sumOf { it.timeline.clips.size })
        var from = 0L; parts.forEach { assertEquals(from, it.fromMs); assertEquals(it.durationMs, it.timeline.totalMs); from = it.toMs }
        assertTrue(parts.dropLast(1).all { it.durationMs >= ExportParts.TARGET_MS })
    }

    @Test fun overlaysAreShiftedAndClampedPerPart() {
        var t = tl(100, 10_000)
        t = t.copy(subtitles = listOf(SubtitleCue("s", 175_000, 185_000, "cruza el corte"), SubtitleCue("z", 400_000, 402_000, "tarde")))
        val parts = ExportParts.split(t)
        val a = parts[0]; val b = parts[1]
        assertEquals(a.toMs, b.fromMs)
        assertEquals("cruza el corte", a.timeline.subtitles.single().text); assertEquals(a.durationMs, a.timeline.subtitles.single().endMs)
        assertEquals("cruza el corte", b.timeline.subtitles.single().text); assertEquals(0L, b.timeline.subtitles.single().startMs)
        assertEquals(1, parts.count { p -> p.timeline.subtitles.any { it.text == "tarde" } })
    }

    @Test fun musicIsCutPerPartWithFadesOnlyAtItsRealStartAndEnd() {
        var t = tl(100, 10_000)
        t = t.copy(tracks = listOf(AudioTrack(kind = TrackKind.MUSIC, uri = "m", name = "m", durationMs = 2_000_000, trimStartMs = 5_000, fadeInMs = 1500, fadeOutMs = 3000)))
        val parts = ExportParts.split(t)
        val first = parts.first().timeline.tracks.single(); val mid = parts[1].timeline.tracks.single(); val last = parts.last().timeline.tracks.single()
        assertEquals(1500L, first.fadeInMs); assertEquals(0L, first.fadeOutMs); assertEquals(5_000L, first.trimStartMs)
        assertEquals(0L, mid.fadeInMs); assertEquals(0L, mid.fadeOutMs); assertEquals(5_000L + parts[1].fromMs, mid.trimStartMs); assertEquals(0L, mid.startMs)
        assertEquals(0L, last.fadeInMs); assertEquals(3000L, last.fadeOutMs)
        assertEquals(t.totalMs, parts.sumOf { it.timeline.tracks.single().durationMs })
    }

    @Test fun cleanedAudioAndDuckEnvelopeFollowThePart() {
        var t = tl(100, 10_000).copy(audioOverride = AudioOverride("o", "o", 1_000_000, 1f))
        val parts = ExportParts.split(t)
        assertEquals(parts[1].fromMs, parts[1].timeline.audioOverride!!.trimStartMs)
        val duck = FloatArray((t.totalMs / 20).toInt() + 1) { it.toFloat() }
        val d = ExportParts.duckFor(duck, parts[1])!!
        assertEquals((parts[1].fromMs / 20).toFloat(), d.first())
        assertTrue(d.size >= parts[1].durationMs / 20)
    }
}
