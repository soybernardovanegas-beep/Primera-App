package app
import com.primeraapp.vaistudio.core.*
import kotlinx.coroutines.*
import java.io.File
import kotlin.test.*
class QueueTest { @Test fun queueRunsSequentially() {
    val ff = Ffmpeg.find("") ?: return
    val d = java.nio.file.Files.createTempDirectory("q").toFile(); val a = File(d, "a.mp4")
    ProcessBuilder("ffmpeg", "-y", "-f", "lavfi", "-i", "testsrc=s=320x240:d=2:r=10", "-f", "lavfi", "-i", "sine=d=2", "-shortest", "-pix_fmt", "yuv420p", a.path).redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() }
    val st = AppState(CoroutineScope(Dispatchers.Default))
    val t = Timeline(clips = listOf(TimelineClip(assetId = "a", uri = a.toURI().toString(), name = "a", sourceDurationMs = 2000)))
    st.enqueue("uno", t, ExportFormat.HORIZONTAL, File(d, "1.mp4")); st.enqueue("dos", t, ExportFormat.VERTICAL, File(d, "2.mp4"))
    val end = System.currentTimeMillis() + 120_000
    while (st.queue.any { it.status != "Listo" && it.status != "Error" } && System.currentTimeMillis() < end) Thread.sleep(200)
    assertEquals(listOf("Listo", "Listo"), st.queue.map { it.status }, st.queue.mapNotNull { it.error }.joinToString())
    assertTrue(File(d, "1.mp4").length() > 0 && File(d, "2.mp4").length() > 0)
} }
