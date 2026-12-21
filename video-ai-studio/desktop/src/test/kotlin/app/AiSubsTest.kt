package app

import com.primeraapp.vaistudio.ai.TranscriptionException
import com.primeraapp.vaistudio.core.*
import com.primeraapp.vaistudio.projects.TranscribeCache
import java.io.File
import kotlin.test.*

class AiSubsTest {
    private fun sh(vararg a: String) = ProcessBuilder(*a).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
    @Test fun chunksResumesAndShifts() {
        val ff = Ffmpeg.find("") ?: return
        val d = java.nio.file.Files.createTempDirectory("ai").toFile()
        val a = File(d, "a.mp4")
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=320x240:d=150:r=5", "-f", "lavfi", "-i", "sine=f=300:d=150", "-shortest", "-pix_fmt", "yuv420p", a.path))
        val tl = Timeline(clips = listOf(TimelineClip(assetId = "a", uri = a.toURI().toString(), name = "a", sourceDurationMs = 150_000)))
        val cache = TranscribeCache(File(d, "cache.json"))
        var calls = 0; var fail = true; val lens = mutableListOf<Long>(); val sizes = mutableListOf<Long>()
        val tr = { f: File, dur: Long -> calls++; lens += dur; sizes += f.length(); if (calls == 2 && fail) throw TranscriptionException("caído"); listOf(SubtitleCue(startMs = 1000, endMs = 2000, text = "hola")) }
        val e = assertFailsWith<IllegalStateException> { AiSubs.run(ff, tl, "es", false, cache, { File(java.net.URI(it.uri)) }, tr, {}) }
        assertTrue(e.message!!.contains("Guardé el avance (1 de 2"), e.message)
        fail = false
        val r = AiSubs.run(ff, tl, "es", false, cache, { File(java.net.URI(it.uri)) }, tr, {})
        assertEquals(2, r.size); assertEquals(1000, r[0].startMs); assertEquals(121_000, r[1].startMs) // 2.ª parte desplazada 2 min
        assertEquals(3, calls) // la parte 1 no se repitió
        assertEquals(120_000L, lens[0]); assertEquals(30_000L, lens[2]); assertTrue(sizes.all { it > 1000 })
    }
}
