package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.SubtitleCue
import com.primeraapp.vaistudio.core.Timeline
import com.primeraapp.vaistudio.core.TimelineClip
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TranscribeCacheTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun tl(end: Long = 600_000, speed: Float = 1f) = Timeline(listOf(TimelineClip(assetId = "a", uri = "file:///v.mp4", name = "v", sourceDurationMs = 600_000, endMs = end, speed = speed)))
    private val cue = SubtitleCue("c1", 100, 900, "hola")

    @Test fun savedPartsComeBackForTheSameAudioAndSurviveANewInstance() {
        val f = File(tmp.root, "c.json"); val k = TranscribeCache.key(tl(), "es", false, 120_000)
        TranscribeCache(f).put(k, 0, listOf(cue)); TranscribeCache(f).put(k, 1, listOf(cue.copy(id = "c2", text = "adiós")))
        val back = TranscribeCache(f).load(k)
        assertEquals(setOf(0, 1), back.keys); assertEquals("adiós", back[1]!!.single().text); assertEquals(100, back[0]!!.single().startMs)
    }
    @Test fun anyChangeToTheAudioDiscardsIt() {
        val f = File(tmp.root, "c.json"); val c = TranscribeCache(f)
        c.put(TranscribeCache.key(tl(), "es", false, 120_000), 0, listOf(cue))
        assertTrue(c.load(TranscribeCache.key(tl(end = 500_000), "es", false, 120_000)).isEmpty())
        assertTrue(c.load(TranscribeCache.key(tl(speed = 1.2f), "es", false, 120_000)).isEmpty())
        assertTrue(c.load(TranscribeCache.key(tl(), "en", false, 120_000)).isEmpty())
        assertTrue(c.load(TranscribeCache.key(tl(), "es", true, 120_000)).isEmpty())
        assertEquals(1, c.load(TranscribeCache.key(tl(), "es", false, 120_000)).size)
    }
    @Test fun oldBrokenOrClearedCacheGivesNothing() {
        val f = File(tmp.root, "c.json"); val k = TranscribeCache.key(tl(), "es", false, 120_000)
        var now = 0L; val c = TranscribeCache(f) { now }
        c.put(k, 0, listOf(cue)); now = TranscribeCache.MAX_AGE_MS + 1
        assertTrue(c.load(k).isEmpty())
        f.writeText("{no es json"); assertTrue(TranscribeCache(f).load(k).isEmpty())
        TranscribeCache(f).put(k, 0, listOf(cue)); TranscribeCache(f).clear(); assertTrue(TranscribeCache(f).load(k).isEmpty())
    }
}
