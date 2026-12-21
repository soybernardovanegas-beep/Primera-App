package app
import com.primeraapp.vaistudio.core.*
import androidx.compose.ui.graphics.toAwtImage
import java.io.File
import kotlin.test.*
class Fase5Test {
    private fun video(d: File, name: String, color: String, sec: Int = 3): File {
        val f = File(d, name)
        ProcessBuilder("ffmpeg", "-y", "-f", "lavfi", "-i", "color=c=$color:s=640x360:r=25:d=$sec", "-f", "lavfi", "-i", "sine=f=440:d=$sec", "-shortest", "-c:v", "libx264", "-pix_fmt", "yuv420p", "-c:a", "aac", f.path).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
        return f
    }
    @Test fun proxyFxLoudnessSheet() {
        val ff = Ffmpeg.find("") ?: return
        val d = java.nio.file.Files.createTempDirectory("f5").toFile()
        val red = video(d, "r.mp4", "red"); val green = video(d, "g.mp4", "0x00B140")
        // copia liviana
        val px = File(d, "p.mp4"); assertTrue(ff.proxy(red, px)); assertTrue(px.length() > 0)
        val info = ff.probeAudioMs(px); assertNotNull(info); assertTrue(info!! in 2800..3300)
        // efectos en el cuadro: color y quitar fondo
        val c = TimelineClip(assetId = "a", uri = red.toURI().toString(), name = "r", sourceDurationMs = 3000)
        val plain = ff.frameFx(red, 500, c)!!; assertTrue(plain.width > 0)
        val gk = c.copy(uri = green.toURI().toString(), fx = ClipFx(keyColor = 0xFF00B140, keySim = 0.3f, keyBg = 0xFF0000FF))
        val img = ff.frameFx(green, 500, gk)!!
        val awt = img.toAwtImage(); val col = awt.getRGB(awt.width / 2, awt.height / 2)
        assertTrue((col and 0xFF) > 150 && ((col shr 8) and 0xFF) < 100, "color=${Integer.toHexString(col)}")
        File(d, "k.png").also { javax.imageio.ImageIO.write(img.toAwtImage(), "png", it) }
        // volumen
        val (mean, peak) = ff.loudness(red, 0, 3000)!!; assertTrue(mean < 0 && peak <= 0.1)
        // hoja de contacto
        val sheet = File(d, "hoja.png"); assertTrue(ff.contactSheet(listOf(red, green, red), sheet, cols = 2)); assertTrue(sheet.length() > 500)
        val bi = javax.imageio.ImageIO.read(sheet); assertTrue(bi.width > 500 && bi.height > 400, "${bi.width}x${bi.height}")
    }
}
