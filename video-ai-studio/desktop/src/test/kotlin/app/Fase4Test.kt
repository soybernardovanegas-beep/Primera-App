package app
import com.primeraapp.vaistudio.core.*
import com.primeraapp.vaistudio.projects.TimelineJson
import java.io.File
import kotlin.test.*
class Fase4Test {
    private fun sh(vararg a: String) = ProcessBuilder(*a).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
    @Test fun jsonRoundTrip() {
        val t = Timeline(clips = listOf(TimelineClip(assetId = "a", uri = "u", name = "a", sourceDurationMs = 5000, fx = ClipFx(fadeInMs = 300, keyColor = 0xFF00FF00, keySim = 0.4f, keyBg = 0xFF112233))),
            pips = listOf(PipClip(uri = "p", name = "p", sourceDurationMs = 4000, atMs = 1000, volume = 0.5f)))
        val r = TimelineJson.fromJson(TimelineJson.toJson(t))
        assertEquals(0xFF00FF00, r.clips[0].fx.keyColor); assertEquals(0.4f, r.clips[0].fx.keySim); assertEquals(0xFF112233, r.clips[0].fx.keyBg)
        assertEquals(1, r.pips.size); assertEquals(1000, r.pips[0].atMs); assertEquals(0.5f, r.pips[0].volume)
        // un proyecto antiguo (sin esos campos) se sigue leyendo
        assertTrue(TimelineJson.fromJson(TimelineJson.toJson(Timeline(clips = t.clips.map { it.copy(fx = ClipFx()) }))).pips.isEmpty())
    }
    @Test fun pipWindow() {
        val p = PipClip(uri = "p", name = "p", sourceDurationMs = 10_000, atMs = 5000)   // 5s..15s
        val w = PipClip.window(listOf(p), 8000, 12_000)[0]
        assertEquals(0, w.atMs); assertEquals(3000, w.startMs); assertEquals(7000, w.endMs)
        assertTrue(PipClip.window(listOf(p), 0, 4000).isEmpty())
    }
    @Test fun exportsPipKeyLogoTransition() {
        val ff = Ffmpeg.find("") ?: return
        val d = java.nio.file.Files.createTempDirectory("f4").toFile()
        val a = File(d, "a.mp4"); val g = File(d, "g.mp4"); val lg = File(d, "logo.png")
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=640x360:d=4:r=10", "-f", "lavfi", "-i", "sine=d=4", "-shortest", "-pix_fmt", "yuv420p", a.path))
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "color=c=0x00FF00:s=320x240:d=3:r=10", "-pix_fmt", "yuv420p", g.path))
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "color=c=red:s=100x50", "-frames:v", "1", lg.path))
        val tl = Timeline(
            clips = listOf(TimelineClip(assetId = "a", uri = a.toURI().toString(), name = "a", sourceDurationMs = 4000, fx = ClipFx(fadeOutMs = 500)),
                TimelineClip(assetId = "g", uri = g.toURI().toString(), name = "g", sourceDurationMs = 3000, fx = ClipFx(fadeInMs = 500, keyColor = 0xFF00FF00, keyBg = 0xFF3355AA))),
            pips = listOf(PipClip(uri = a.toURI().toString(), name = "pip", sourceDurationMs = 4000, atMs = 1000, endMs = 3000, volume = 0.5f)),
            images = listOf(ImageOverlay(uri = lg.toURI().toString(), startMs = 0, endMs = 2000, aspect = 2f)),
        )
        val out = File(d, "o.mp4")
        val err = Exporter.run(ff, ExportRequest(tl, ExportFormat.HORIZONTAL, out, { File(java.net.URI(it.uri)) }, { ff.hasAudio(it) }, draft = true, logo = LogoSpec(lg, 3, 0.2f, 0.7f)), {}, { false })
        assertNull(err, err)
        val i = ff.probe(out)!!; assertEquals(960, i.width); assertTrue(i.durationMs in 6800..7300, "dur ${i.durationMs}")
        File("build/shots").mkdirs(); sh("ffmpeg", "-y", "-ss", "5", "-i", out.path, "-frames:v", "1", "build/shots/key.png"); sh("ffmpeg", "-y", "-ss", "1.5", "-i", out.path, "-frames:v", "1", "build/shots/pip.png")
    }
}
