package app
import java.io.File
import kotlin.test.*
class Fase4bTest {
    @Test fun skinCentroid() {
        val w = 40; val h = 20
        val f = ByteArray(w * h * 3) { 30 }  // fondo oscuro
        for (y in 5..14) for (x in 28..36) { val i = (y * w + x) * 3; f[i] = 210.toByte(); f[i + 1] = 150.toByte(); f[i + 2] = 120.toByte() }
        val c = Skin.centroid(listOf(f), w, h)!!
        assertTrue(c > 0.4f, "c=$c")
        assertNull(Skin.centroid(listOf(ByteArray(w * h * 3) { 30 }), w, h))
    }
    @Test fun denoiseReal() {
        val ff = Ffmpeg.find("") ?: return
        val d = java.nio.file.Files.createTempDirectory("dn").toFile(); val wav = File(d, "v.wav")
        ProcessBuilder("ffmpeg", "-y", "-f", "lavfi", "-i", "sine=f=300:d=2", "-f", "lavfi", "-i", "anoisesrc=d=2:a=0.05", "-filter_complex", "amix=inputs=2", wav.path).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
        val out = File(d, "v.m4a"); assertTrue(ff.denoise(wav, out)); assertNotNull(ff.probeAudioMs(out)); assertTrue(ff.probeAudioMs(out)!! in 1800..2300)
    }
    @Test fun summary() {
        val tl = com.primeraapp.vaistudio.core.Timeline(clips = listOf(com.primeraapp.vaistudio.core.TimelineClip(assetId = "a", uri = "x", name = "a", sourceDurationMs = 100_000)),
            texts = listOf(com.primeraapp.vaistudio.core.TextOverlay(text = "t", startMs = 0, endMs = 1000, yFraction = 0.9f)))
        val l = ExportSummary.lines(tl, ExportFormat.VERTICAL, Platform.META_REELS)
        assertTrue(l.any { it.second && it.first.contains("más de 90") }); assertTrue(l.any { it.second && it.first.contains("zona segura") })
        assertTrue(ExportSummary.lines(tl, ExportFormat.HORIZONTAL, Platform.META_REELS).any { it.first.contains("se ve mejor") })
    }
}
