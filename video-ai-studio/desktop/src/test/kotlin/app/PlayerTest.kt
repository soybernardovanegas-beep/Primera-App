package app
import com.primeraapp.vaistudio.core.*
import java.io.File
import kotlin.test.*
class PlayerTest { @Test fun audioPipeProducesPcm() {
    val ff = Ffmpeg.find("") ?: return
    val d = java.nio.file.Files.createTempDirectory("pl").toFile(); val a = File(d, "a.mp4")
    ProcessBuilder("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=160x120:d=2:r=5", "-f", "lavfi", "-i", "sine=f=300:d=2", "-shortest", "-pix_fmt", "yuv420p", a.path).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
    val tl = Timeline(clips = listOf(TimelineClip(assetId = "a", uri = a.toURI().toString(), name = "a", sourceDurationMs = 2000)))
    val cmd = AiSubs.audioCommand(ff.ffmpegPath, tl, { File(java.net.URI(it.uri)) }, { true }, null, 44100, true)
    val bytes = ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start().let { it.inputStream.readBytes() }
    assertTrue(bytes.size in 340_000..360_000, "bytes ${bytes.size}") // 2 s * 44100 * 4
} }
