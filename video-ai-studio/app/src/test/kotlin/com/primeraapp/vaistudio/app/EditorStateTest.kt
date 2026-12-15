package com.primeraapp.vaistudio.app

import com.primeraapp.vaistudio.core.*
import org.junit.Assert.*
import org.junit.Test

class EditorStateTest {
    @Test fun newProjectKeepsAppSettingsButClearsTheProject() {
        val clip = TimelineClip(assetId = "a", uri = "content://v", name = "v.mp4", sourceDurationMs = 5_000)
        val old = EditorState(
            history = History(Timeline(listOf(clip))), projectId = "p1", projectName = "Viejo", message = "algo", playheadMs = 3_000,
            transcribeUrl = "https://servicio.example.com", transcribeToken = "codigo-secreto", glossary = "mal=bien", verbatim = true, dpPerSecond = 90f,
            music = listOf(MusicTrack(name = "c", fileName = "c.mp3", durationMs = 1000)),
        )
        val n = old.forNewProject()
        assertEquals("https://servicio.example.com", n.transcribeUrl); assertEquals("codigo-secreto", n.transcribeToken)
        assertEquals("mal=bien", n.glossary); assertTrue(n.verbatim); assertEquals(90f, n.dpPerSecond); assertEquals(1, n.music.size)
        assertTrue(n.timeline.clips.isEmpty()); assertNull(n.projectId); assertEquals("", n.projectName); assertNull(n.message); assertEquals(0L, n.playheadMs)
    }
}

class ManualReelStateTest {
    @Test fun newProjectClearsChosenReelRanges() {
        val s = EditorState(reelMarkMs = 1000, reelRanges = listOf(0L..9_999L)).forNewProject()
        assertNull(s.reelMarkMs); assertTrue(s.reelRanges.isEmpty())
    }
}
