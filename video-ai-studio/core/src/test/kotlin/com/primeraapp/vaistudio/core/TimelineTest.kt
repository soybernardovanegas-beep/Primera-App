package com.primeraapp.vaistudio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineTest {
    private fun clip(name: String, dur: Long = 10_000) =
        TimelineClip(assetId = name, uri = "content://$name", name = name, sourceDurationMs = dur)

    private fun tl(vararg c: TimelineClip) = Timeline(c.toList())

    @Test fun totalIsSumOfClipDurations() {
        assertEquals(15_000, tl(clip("a"), clip("b", 5_000)).totalMs)
    }

    @Test fun speedChangesDuration() {
        val t = TimelineOps.setSpeed(tl(clip("a")), tl(clip("a")).clips[0].id, 2f)
        // el id es distinto: no debe cambiar nada
        assertEquals(10_000, t.totalMs)
        val c = clip("a")
        assertEquals(5_000, TimelineOps.setSpeed(tl(c), c.id, 2f).totalMs)
        assertEquals(20_000, TimelineOps.setSpeed(tl(c), c.id, 0.5f).totalMs)
    }

    @Test fun speedIsClamped() {
        val c = clip("a")
        assertEquals(TimelineOps.MAX_SPEED, TimelineOps.setSpeed(tl(c), c.id, 99f).clips[0].speed)
    }

    @Test fun splitDividesAtPlayhead() {
        val t = TimelineOps.splitAt(tl(clip("a")), 4_000)
        assertEquals(2, t.clips.size)
        assertEquals(4_000, t.clips[0].durationMs)
        assertEquals(6_000, t.clips[1].durationMs)
        assertEquals(t.clips[0].endMs, t.clips[1].startMs)
        assertEquals(10_000, t.totalMs)
    }

    @Test fun splitWithSpeedUsesSourceTime() {
        val c = clip("a").copy(speed = 2f) // dura 5 s en la timeline
        val t = TimelineOps.splitAt(tl(c), 1_000) // 1 s timeline = 2 s fuente
        assertEquals(2_000, t.clips[0].endMs)
        assertEquals(5_000, t.totalMs)
    }

    @Test fun splitTooCloseToEdgeDoesNothing() {
        val t = tl(clip("a"))
        assertEquals(t, TimelineOps.splitAt(t, 50))
        assertEquals(t, TimelineOps.splitAt(t, 9_950))
    }

    @Test fun splitInSecondClip() {
        val t = TimelineOps.splitAt(tl(clip("a"), clip("b")), 15_000)
        assertEquals(3, t.clips.size)
        assertEquals("b", t.clips[1].name)
        assertEquals(5_000, t.clips[1].durationMs)
    }

    @Test fun trimLimitsRange() {
        val c = clip("a")
        val t = TimelineOps.trim(tl(c), c.id, 2_000, 6_000)
        assertEquals(4_000, t.totalMs)
        assertEquals(tl(c), TimelineOps.trim(tl(c), c.id, 2_000, 2_050)) // muy corto
        assertEquals(10_000, TimelineOps.trim(tl(c), c.id, -5, 99_000).totalMs)
    }

    @Test fun duplicateInsertsCopyWithNewId() {
        val c = clip("a")
        val t = TimelineOps.duplicate(tl(c, clip("b")), c.id)
        assertEquals(listOf("a", "a", "b"), t.clips.map { it.name })
        assertTrue(t.clips[0].id != t.clips[1].id)
    }

    @Test fun removeAndMove() {
        val a = clip("a"); val b = clip("b"); val c = clip("c")
        assertEquals(listOf("b", "c"), TimelineOps.remove(tl(a, b, c), a.id).clips.map { it.name })
        assertEquals(listOf("b", "c", "a"), TimelineOps.move(tl(a, b, c), a.id, 2).clips.map { it.name })
        assertEquals(listOf("c", "a", "b"), TimelineOps.move(tl(a, b, c), c.id, 0).clips.map { it.name })
    }

    @Test fun locateFindsClipAndOffset() {
        val t = tl(clip("a"), clip("b", 5_000))
        val l = t.locate(12_000)!!
        assertEquals(1, l.index); assertEquals(2_000, l.offsetMs); assertEquals(10_000, l.startsAtMs)
        assertEquals(1, t.locate(99_000)!!.index) // más allá del final: último clip
        assertEquals(null, Timeline().locate(0))
    }

    @Test fun historyUndoRedo() {
        var h = History(tl())
        h = h.push(tl(clip("a")))
        h = h.push(tl(clip("a"), clip("b")))
        assertEquals(2, h.present.clips.size)
        h = h.undo(); assertEquals(1, h.present.clips.size)
        h = h.undo(); assertEquals(0, h.present.clips.size); assertFalse(h.canUndo)
        h = h.redo(); assertEquals(1, h.present.clips.size)
        h = h.push(tl(clip("z"))) // una acción nueva borra el "rehacer"
        assertFalse(h.canRedo)
    }

    @Test fun audioOverrideSurvivesEdits() {
        val c = clip("a")
        val o = AudioOverride("content://limpio.wav", "limpio.wav", 10_000)
        var t = TimelineOps.setAudioOverride(tl(c), o)
        t = TimelineOps.splitAt(t, 4_000)
        t = TimelineOps.duplicate(t, t.clips[0].id)
        t = TimelineOps.setSpeed(t, t.clips[0].id, 2f)
        assertEquals(o, t.audioOverride)
        assertEquals(null, TimelineOps.setAudioOverride(t, null).audioOverride)
        assertEquals(1.5f, TimelineOps.setOverrideVolume(t, 1.5f).audioOverride!!.volume)
    }

    @Test fun tracksAndTexts() {
        var t = tl(clip("a"))
        val tr = AudioTrack(kind = TrackKind.MUSIC, uri = "file:///m.m4a", name = "m", durationMs = 30_000)
        t = TimelineOps.addTrack(t, tr)
        t = TimelineOps.setTrackVolume(t, tr.id, 9f)
        assertEquals(2f, t.tracks[0].volume)
        t = TimelineOps.setTrackStart(t, tr.id, 99_000)
        assertEquals(10_000, t.tracks[0].startMs) // no pasa del final del video
        assertEquals(0, TimelineOps.removeTrack(t, tr.id).tracks.size)

        val tx = TextOverlay(text = "Hola", startMs = 1000, endMs = 1000, yFraction = 0.95f)
        t = TimelineOps.addText(t, tx)
        assertEquals(1300, t.texts[0].endMs)            // duración mínima
        assertEquals(0.65f, t.texts[0].yFraction)        // dentro de la zona segura
        t = TimelineOps.updateText(t, t.texts[0].copy(text = "Chao", yFraction = 0.01f))
        assertEquals("Chao", t.texts[0].text); assertEquals(0.14f, t.texts[0].yFraction)
        assertEquals(0, TimelineOps.removeText(t, tx.id).texts.size)
    }

    @Test fun editsKeepTracksAndTexts() {
        val c = clip("a")
        var t = TimelineOps.addText(tl(c), TextOverlay(text = "x", startMs = 0, endMs = 2000))
        t = TimelineOps.addTrack(t, AudioTrack(kind = TrackKind.VOICE, uri = "u", name = "v", durationMs = 1000))
        t = TimelineOps.splitAt(t, 4_000)
        assertEquals(1, t.texts.size); assertEquals(1, t.tracks.size)
    }
}
