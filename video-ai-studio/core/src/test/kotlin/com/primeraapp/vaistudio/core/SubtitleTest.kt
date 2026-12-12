package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class SubtitleTest {
    private fun clip(dur: Long = 10_000) = TimelineClip(assetId = "a", uri = "u", name = "a", sourceDurationMs = dur)

    @Test fun srtRoundTrip() {
        val cues = listOf(SubtitleCue(startMs = 1_500, endMs = 3_250, text = "Hola\nmundo"), SubtitleCue(startMs = 3_600_000 + 5, endMs = 3_601_000, text = "Fin"))
        val parsed = Srt.parse(Srt.format(cues))
        assertEquals(cues.map { Triple(it.startMs, it.endMs, it.text) }, parsed.map { Triple(it.startMs, it.endMs, it.text) })
    }

    @Test fun srtParsesWindowsLineEndingsDotsAndBom() {
        val raw = "\uFEFF1\r\n00:00:01.5 --> 00:00:02.000\r\nHola\r\n\r\n2\r\n00:00:03,000 --> 00:00:04,000\r\nChao\r\n"
        val p = Srt.parse(raw)
        assertEquals(2, p.size); assertEquals(1500, p[0].startMs); assertEquals("Chao", p[1].text)
    }

    @Test fun srtIgnoresGarbage() {
        assertTrue(Srt.parse("esto no es srt").isEmpty())
    }

    @Test fun splitterKeepsAllTextAndTiming() {
        val text = "Este es un texto bastante largo que debe partirse en varios subtítulos cortos para poder leerse bien en pantalla"
        val cues = SubtitleSplitter.split(text, 1000, 9000)
        assertTrue(cues.size > 1)
        assertEquals(1000, cues.first().startMs); assertEquals(9000, cues.last().endMs)
        assertEquals(text, cues.joinToString(" ") { it.text.replace("\n", " ") })
        cues.zipWithNext().forEach { (a, b) -> assertEquals(a.endMs, b.startMs) }
        assertTrue(cues.all { c -> c.text.lines().all { it.length <= 40 } })
    }

    @Test fun keepRangesRemovesSilenceAndShiftsSubtitles() {
        val c = clip(10_000)
        val t0 = Timeline(listOf(c), subtitles = listOf(SubtitleCue(id = "s", startMs = 6_000, endMs = 8_000, text = "x")))
        // se quita 2 s..4 s
        val t = TimelineOps.keepRanges(t0, c.id, listOf(0L..2_000L, 4_000L..10_000L))
        assertEquals(2, t.clips.size)
        assertEquals(8_000, t.totalMs)
        assertEquals(4_000, t.subtitles[0].startMs)   // 6 s - 2 s quitados
        assertEquals(6_000, t.subtitles[0].endMs)
    }

    @Test fun keepRangesWithSpeed() {
        val c = clip(10_000).copy(speed = 2f)                     // dura 5 s en la timeline
        val t = TimelineOps.keepRanges(Timeline(listOf(c)), c.id, listOf(0L..4_000L, 6_000L..10_000L))
        assertEquals(4_000, t.totalMs)                              // (4+4) s fuente / 2
        assertTrue(t.clips.all { it.speed == 2f })
    }

    @Test fun keepRangesDropsTinyRangesAndEmptyRemovesClip() {
        val c = clip(10_000)
        val t = TimelineOps.keepRanges(Timeline(listOf(c)), c.id, listOf(0L..50L, 1_000L..5_000L))
        assertEquals(1, t.clips.size); assertEquals(4_000, t.totalMs)
        assertEquals(0, TimelineOps.keepRanges(Timeline(listOf(c)), c.id, listOf(0L..10L)).clips.size)
    }

    @Test fun keepRangesShiftsLaterClipsContent() {
        val a = clip(10_000); val b = clip(10_000).copy(id = "b")
        val t0 = Timeline(listOf(a, b), subtitles = listOf(SubtitleCue(startMs = 12_000, endMs = 14_000, text = "en b")))
        val t = TimelineOps.keepRanges(t0, a.id, listOf(0L..5_000L))
        assertEquals(7_000, t.subtitles[0].startMs)                 // 12 s - 5 s quitados
    }

    @Test fun styleIsClampedToSafeZone() {
        val t = TimelineOps.setSubtitleStyle(Timeline(), SubtitleStyle(yFraction = 0.99f))
        assertEquals(0.65f, t.subtitleStyle.yFraction)
    }

    @Test fun invalidCuesAreDropped() {
        val t = TimelineOps.setSubtitles(Timeline(), listOf(SubtitleCue(startMs = 5, endMs = 5, text = "a"), SubtitleCue(startMs = 0, endMs = 10, text = " ")))
        assertTrue(t.subtitles.isEmpty())
    }
}
