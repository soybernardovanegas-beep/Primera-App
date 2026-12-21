package app
import com.primeraapp.vaistudio.core.*
import java.io.File
import kotlin.test.*
class PartsTest {
    private fun sh(vararg a: String) = ProcessBuilder(*a).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
    @Test fun partsResumeAndJoin() {
        val ff = Ffmpeg.find("") ?: return
        val d = java.nio.file.Files.createTempDirectory("pt").toFile(); val a = File(d, "a.mp4")
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=320x240:d=3:r=15", "-f", "lavfi", "-i", "sine=f=300:d=3", "-shortest", "-pix_fmt", "yuv420p", a.path))
        val c = { n: String -> TimelineClip(assetId = n, uri = a.toURI().toString(), name = n, sourceDurationMs = 3000) }
        val tl = Timeline(clips = listOf(c("1"), c("2"), c("3"), c("4"), c("5")), subtitles = listOf(SubtitleCue(startMs = 7000, endMs = 8500, text = "en la parte 3")))
        val cache = File(d, "cache"); val out = File(d, "out.mp4")
        val e1 = Exporter.runParts(ff, ExportRequest(tl, ExportFormat.HORIZONTAL, out, { cl -> if (cl.assetId == "5") null else File(java.net.URI(cl.uri)) }, { true }, draft = true), cache, {}, { false }, longMs = 5000, targetMs = 6000)
        assertNotNull(e1); assertTrue(e1.contains("Guardé el avance (2 de 3"), e1)
        var note = ""
        val e2 = Exporter.runParts(ff, ExportRequest(tl, ExportFormat.HORIZONTAL, out, { File(java.net.URI(it.uri)) }, { true }, draft = true), cache, {}, { false }, longMs = 5000, targetMs = 6000, onNote = { note = it })
        assertNull(e2, e2); assertTrue(note.contains("2 de 3"), note)
        val info = ff.probe(out)!!; assertTrue(info.durationMs in 14_500..15_600, "dur ${info.durationMs}"); assertEquals(960, info.width)
    }
}
