package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class ImprovementsTest {
    private fun clip(name: String, dur: Long = 10_000, uri: String = "content://v/$name", id: String = name) =
        TimelineClip(id = id, assetId = "a$name", uri = uri, name = name, sourceDurationMs = dur)
    private fun tl(vararg c: TimelineClip) = Timeline(c.toList())

    // ---- historial con nombres ----
    @Test fun historyKeepsLabelsThroughUndoRedo() {
        var h = History(tl())
        h = h.push(tl(clip("a")), "Agregar video")
        h = h.push(tl(clip("a"), clip("b")), "Duplicar")
        assertEquals(listOf("Duplicar" to 0, "Agregar video" to -1, "Inicio" to -2), h.entries().map { it.label to it.offset })
        h = h.undo()
        assertEquals(listOf("Duplicar" to 1, "Agregar video" to 0, "Inicio" to -1), h.entries().map { it.label to it.offset })
        h = h.redo()
        assertEquals("Duplicar", h.entries().first().label)
    }

    @Test fun historyJumpGoesBackAndForward() {
        var h = History(tl())
        h = h.push(tl(clip("a")), "A").push(tl(clip("a"), clip("b")), "B").push(tl(clip("a"), clip("b"), clip("c")), "C")
        val back = h.jump(-2)
        assertEquals(1, back.present.clips.size); assertEquals("A", back.presentLabel)
        val fwd = back.jump(2)
        assertEquals(3, fwd.present.clips.size); assertEquals("C", fwd.presentLabel)
        assertEquals(h.present, h.jump(-99).jump(99).present) // fuera de rango no rompe nada
        assertEquals(0, h.jump(-99).present.clips.size)
    }

    @Test fun historyNewActionDropsRedoAndLabels() {
        var h = History(tl()).push(tl(clip("a")), "A").push(tl(clip("a"), clip("b")), "B")
        h = h.undo().push(tl(clip("z")), "Z")
        assertFalse(h.canRedo)
        assertEquals(listOf("Z", "A", "Inicio"), h.entries().map { it.label })
    }

    @Test fun historySameStateIsNotRecorded() {
        val h = History(tl(clip("a"))); assertSame(h, h.push(tl(clip("a")), "nada"))
    }

    // ---- video repetido ----
    @Test fun hasSourceDetectsSameUriOrSameNameAndLength() {
        val t = tl(clip("v.mp4", 12_000, "content://x/1"))
        assertTrue(TimelineOps.hasSource(t, "content://x/1", "otro.mp4", 1))
        assertTrue(TimelineOps.hasSource(t, "content://x/2", "v.mp4", 12_000))
        assertFalse(TimelineOps.hasSource(t, "content://x/2", "v.mp4", 13_000))
        assertFalse(TimelineOps.hasSource(Timeline(), "content://x/1", "v.mp4", 12_000))
    }

    // ---- revisión antes de exportar ----
    @Test fun reviewFlagsTheSameSegmentTwice() {
        val a = clip("v.mp4", 12_000, "content://x/1", "a"); val b = clip("v.mp4", 12_000, "content://x/1", "b").copy(speed = 1.2f)
        val r = ExportCheck.review(tl(a, b))
        assertTrue(ExportCheck.hasWarnings(r)); assertTrue(r.any { "2 veces" in it.text })
    }

    @Test fun reviewDoesNotFlagSplitsOfTheSameFile() {
        val a = clip("v.mp4", 12_000, "content://x/1", "a").copy(endMs = 6_000)
        val b = clip("v.mp4", 12_000, "content://x/1", "b").copy(startMs = 6_000)
        assertTrue(ExportCheck.review(tl(a, b)).isEmpty())
    }

    @Test fun reviewNoSoundAndMutedInfo() {
        val m = clip("a").copy(muted = true)
        assertTrue(ExportCheck.review(tl(m)).any { it.severity == Severity.WARN && "sin sonido" in it.text })
        val withMusic = Timeline(listOf(m), tracks = listOf(AudioTrack(kind = TrackKind.MUSIC, uri = "u", name = "m", durationMs = 5_000)))
        assertTrue(ExportCheck.review(withMusic).none { it.severity == Severity.WARN })
        val some = tl(m, clip("b"))
        val r = ExportCheck.review(some); assertEquals(1, r.size); assertEquals(Severity.INFO, r[0].severity)
    }

    @Test fun reviewBlankAndOutOfRangeItems() {
        val t = Timeline(listOf(clip("a", 10_000)),
            subtitles = listOf(SubtitleCue(startMs = 0, endMs = 1000, text = "  "), SubtitleCue(startMs = 11_000, endMs = 12_000, text = "x"), SubtitleCue(startMs = 1000, endMs = 2000, text = "ok")),
            texts = listOf(TextOverlay(text = "t", startMs = 20_000, endMs = 21_000)),
            tracks = listOf(AudioTrack(kind = TrackKind.MUSIC, uri = "u", name = "cancion", durationMs = 5_000, startMs = 15_000)))
        val r = ExportCheck.review(t).map { it.text }
        assertTrue(r.any { "vacíos" in it }); assertTrue(r.any { "subtítulo(s) empiezan después" in it })
        assertTrue(r.any { "texto(s)" in it }); assertTrue(r.any { "cancion" in it })
    }

    @Test fun reviewOfACleanProjectIsEmpty() {
        assertTrue(ExportCheck.review(tl(clip("a"))).isEmpty()); assertTrue(ExportCheck.review(Timeline()).isEmpty())
    }

    // ---- reordenar arrastrando ----
    @Test fun dropIndexFollowsTheDraggedCenter() {
        val t = tl(clip("a"), clip("b"), clip("c")) // 10 s cada uno: centros 5, 15, 25 s
        assertEquals(0, TimelineOps.indexForDrop(t, "a", 0))
        assertEquals(1, TimelineOps.indexForDrop(t, "a", 12_000))   // centro en 17 s: pasa a b
        assertEquals(2, TimelineOps.indexForDrop(t, "a", 30_000))   // al final
        assertEquals(2, TimelineOps.indexForDrop(t, "c", 0))
        assertEquals(0, TimelineOps.indexForDrop(t, "c", -30_000))
        assertEquals(1, TimelineOps.indexForDrop(t, "c", -12_000))
        assertEquals(0, TimelineOps.indexForDrop(t, "zz", 5))
    }

    @Test fun dropThenMoveReorders() {
        val t = tl(clip("a"), clip("b"), clip("c"))
        val moved = TimelineOps.move(t, "a", TimelineOps.indexForDrop(t, "a", 22_000))
        assertEquals(listOf("b", "c", "a"), moved.clips.map { it.id })
    }

    // ---- Ver todo ----
    @Test fun fitZoomShowsTheWholeVideo() {
        val dp = ViewMath.fitDp(360f, 120_000)            // 2 min en 360 dp
        assertEquals(2.88f, dp, 0.01f)
        assertTrue(dp * 120f <= 360f)
        assertEquals(ViewMath.MIN_DP_PER_SEC, ViewMath.fitDp(360f, 23 * 60 * 60_000L), 0f)  // larguísimo: no baja del mínimo
        assertEquals(ViewMath.MAX_DP_PER_SEC, ViewMath.fitDp(360f, 100), 0f)
        assertEquals(60f, ViewMath.fitDp(360f, 0), 0f)
    }
}
