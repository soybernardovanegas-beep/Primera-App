package app
import com.primeraapp.vaistudio.core.*
import java.io.File
import kotlin.test.*
class ExtrasTest {
    @Test fun enhance() {
        val dark = Enhance.suggest(Peaks.Stats(50.0, 20.0, 110.0, 20.0))
        assertTrue(dark.brightness > 0.1f && dark.contrast > 0f && dark.saturation > 0f)
        val bright = Enhance.suggest(Peaks.Stats(200.0, 10.0, 250.0, 60.0))
        assertTrue(bright.brightness < 0f && bright.contrast == 0f)
        assertTrue(Enhance.suggest(Peaks.Stats(118.0, 10.0, 240.0, 50.0)).isNeutral)
    }
    @Test fun peaks() {
        val b = java.nio.ByteBuffer.allocate(16000 * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        repeat(16000) { b.putShort(if (it < 8000) 16384 else 0) }
        val p = Peaks.fromPcm(b.array(), 8000, 100)
        assertEquals(20, p.size); assertEquals(0.5f, p[0], 0.01f); assertEquals(0f, p[19])
    }
    @Test fun versions() {
        val root = java.nio.file.Files.createTempDirectory("v").toFile()
        val t1 = Timeline(texts = listOf(TextOverlay(text = "a", startMs = 0, endMs = 1000)))
        val f1 = Versions.snapshot("p1", "P", t1, root)!!
        assertEquals(f1.name, Versions.snapshot("p1", "P", t1, root)!!.name) // mismo contenido: no duplica
        assertEquals(1, Versions.list("p1", root).size)
        assertEquals("a", Versions.read(f1)!!.texts[0].text)
        Versions.writeRecovery("p1", "P", t1, root)
        assertEquals(1, Versions.pendingRecoveries(root).size); Versions.clearRecovery("p1", root); assertEquals(0, Versions.pendingRecoveries(root).size)
        assertTrue(Versions.backupTo(File(root, "resp").path, "p1", "Mi/proyecto", t1)); assertEquals(1, File(root, "resp").listFiles()!!.size)
    }
    @Test fun statsAndWaveReal() {
        val ff = Ffmpeg.find("") ?: return
        val d = java.nio.file.Files.createTempDirectory("sw").toFile(); val a = File(d, "a.mp4")
        ProcessBuilder("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=160x120:d=3:r=5", "-f", "lavfi", "-i", "sine=f=300:d=3", "-shortest", "-pix_fmt", "yuv420p", a.path).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
        val w = ff.waveform(a, 0, 3000); assertTrue(w.size in 55..65, "n=${w.size}"); assertTrue(w.max() > 0.1f)
        val s = ff.stats(a, 0, 3000); assertNotNull(s); assertTrue(s.yAvg in 1.0..254.0)
    }

    @Test fun adTemplate() {
        val t = Timeline(clips = listOf(TimelineClip(assetId = "a", uri = "x", name = "a", sourceDurationMs = 20_000)))
        val r = AdTemplate.apply(t, "Gancho", "Oferta", "Llamado")
        assertEquals(3, r.texts.size)
        assertTrue(r.texts.all { it.yFraction in AdTemplate.SAFE_TOP..AdTemplate.SAFE_BOTTOM })
        assertEquals(15_000, r.texts[1].startMs); assertEquals(20_000, r.texts[1].endMs)
        assertEquals(1, AdTemplate.apply(t, "Solo gancho", "", "").texts.size)
        assertEquals(0, AdTemplate.apply(t, "", "", "").texts.size)
    }
    @Test fun blurFitAndSilenceCutReal() {
        val ff = Ffmpeg.find("") ?: return
        val d = java.nio.file.Files.createTempDirectory("bf").toFile(); val a = File(d, "a.mp4")
        ProcessBuilder("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=640x360:d=4:r=10", "-f", "lavfi", "-i", "sine=f=400:d=1", "-f", "lavfi", "-i", "anullsrc=r=44100:cl=mono", "-filter_complex", "[1][2:a]concat=n=2:v=0:a=1,atrim=0:4[o]", "-map", "0:v", "-map", "[o]", "-t", "4", "-pix_fmt", "yuv420p", a.path).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
        val tl = Timeline(clips = listOf(TimelineClip(assetId = "a", uri = a.toURI().toString(), name = "a", sourceDurationMs = 4000, fitAmount = 1f)))
        val out = File(d, "o.mp4")
        assertNull(Exporter.run(ff, ExportRequest(tl, ExportFormat.VERTICAL, out, { File(java.net.URI(it.uri)) }, { true }, draft = true, blurFit = true), {}, { false }))
        assertEquals(540, ff.probe(out)!!.width)
        val (t2, removed) = cutSilences(ff, tl, { File(java.net.URI(it.uri)) }, 0.5f, 500)
        assertTrue(removed > 1500, "quitado $removed"); assertTrue(t2.totalMs < 2500)
    }
}
