package app

import com.primeraapp.vaistudio.core.*
import java.io.File
import kotlin.test.*

class ExportTest {
    private fun sh(vararg a: String) = ProcessBuilder(*a).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
    @Test fun exportsRealVideo() {
        val ff = Ffmpeg.find("") ?: return // sin FFmpeg en este equipo no se puede probar
        val d = java.nio.file.Files.createTempDirectory("vt").toFile()
        val a = File(d, "a.mp4"); val b = File(d, "b.mp4"); val m = File(d, "m.mp3")
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=640x360:d=4:r=30", "-f", "lavfi", "-i", "sine=f=440:d=4", "-shortest", "-pix_fmt", "yuv420p", a.path))
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc2=s=360x640:d=3:r=30", "-pix_fmt", "yuv420p", b.path))
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "sine=f=220:d=10", m.path))
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=320x180:d=1", "-frames:v", "1", File(d, "i.png").path))
        val tl = Timeline(
            clips = listOf(TimelineClip(assetId = "a", uri = a.toURI().toString(), name = "a", sourceDurationMs = 4000, startMs = 500, endMs = 3500, speed = 1.5f,
                    color = ColorAdjust(brightness = 0.1f, contrast = 0.2f, saturation = -0.3f, temperature = 0.4f, filter = ColorFilter.WARM), zoom = 1.5f, panX = 0.5f, reframeX = 0.3f, rotation = 90, flipH = true,
                    fx = ClipFx(fadeInMs = 300, fadeOutMs = 300, zoomEnd = 1.2f)),
                TimelineClip(assetId = "b", uri = b.toURI().toString(), name = "b", sourceDurationMs = 3000, fitAmount = 1f, stab = StabTrack(-1, 0, FloatArray(0), FloatArray(0), 1.08f))),
            subtitles = listOf(SubtitleCue(startMs = 100, endMs = 1800, text = "Hola mundo {prueba}\ncon salto")),
            texts = listOf(TextOverlay(text = "Gancho", startMs = 0, endMs = 2000, anim = TextAnim.POP)),
            tracks = listOf(AudioTrack(kind = TrackKind.MUSIC, uri = m.toURI().toString(), name = "m", durationMs = 4000, startMs = 0, volume = 0.3f)),
            subtitleStyle = SubtitleStyle(anim = SubtitleAnim.WORDS, keywords = true), duckMusic = true,
            images = listOf(ImageOverlay(uri = File(d, "i.png").toURI().toString(), startMs = 500, endMs = 2500, widthFraction = 0.6f, aspect = 16f / 9f)),
        )
        for (fmt in listOf(ExportFormat.VERTICAL, ExportFormat.HORIZONTAL)) {
            val out = File(d, "out_${fmt.name}.mp4"); var last = 0f
            val err = Exporter.run(ff, ExportRequest(tl, fmt, out, { c -> File(java.net.URI(c.uri)) }, { ff.hasAudio(it) }), { last = it }, { false })
            assertNull(err, err)
            val info = ff.probe(out)!!
            assertEquals(fmt.w, info.width); assertEquals(fmt.h, info.height)
            assertTrue(info.durationMs in 4800..5300, "duración ${info.durationMs}") // 3000/1.5=2000 + 3000 = 5000
            assertTrue(last > 0.5f)
        }
        if (System.getenv("KEEP_EXPORT") != null) File(d, "out_VERTICAL.mp4").copyTo(File("build/shots/export.mp4"), true)
        val dr = File(d, "draft.mp4")
        assertNull(Exporter.run(ff, ExportRequest(tl, ExportFormat.VERTICAL, dr, { c -> File(java.net.URI(c.uri)) }, { ff.hasAudio(it) }, draft = true), {}, { false }))
        assertEquals(540, ff.probe(dr)!!.width)
        // clip faltante → mensaje claro
        val bad = Exporter.run(ff, ExportRequest(tl, ExportFormat.VERTICAL, File(d, "x.mp4"), { null }, { false }), {}, { false })
        assertTrue(bad!!.contains("No encuentro"))
    }

    @Test fun detectsSilences() {
        val ff = Ffmpeg.find("") ?: return
        val d = java.nio.file.Files.createTempDirectory("sil").toFile(); val a = File(d, "s.wav")
        assertEquals(0, sh("ffmpeg", "-y", "-f", "lavfi", "-i", "sine=f=400:d=2", "-f", "lavfi", "-i", "anullsrc=r=44100:cl=mono", "-f", "lavfi", "-i", "sine=f=400:d=2", "-filter_complex", "[0][1:a]concat=n=2:v=0:a=1[x];[x]atrim=0:4[y];[y]anull[o]", "-t", "4", "-map", "[o]", a.path))
        val s = ff.silences(a, 0, 4000, -35, 500)
        assertTrue(s.isNotEmpty(), "sin silencios detectados: $s")
    }
}
