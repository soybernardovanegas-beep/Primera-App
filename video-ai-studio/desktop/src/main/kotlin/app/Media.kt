package app

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.io.File
import java.util.concurrent.TimeUnit

/** FFmpeg/ffprobe (fase 1: leer la duración de un video y sacar un cuadro para la vista previa). Se busca en la carpeta elegida y en el PATH de Windows. */
class Ffmpeg private constructor(private val ffmpeg: String, private val ffprobe: String) {
    val ffmpegPath get() = ffmpeg
    fun hasAudio(file: File): Boolean = runCatching { run(listOf(ffprobe, "-v", "error", "-select_streams", "a:0", "-show_entries", "stream=codec_type", "-of", "csv=p=0", file.absolutePath), 15).contains("audio") }.getOrDefault(false)
    data class Info(val durationMs: Long, val width: Int, val height: Int, val rotation: Int)

    fun probe(file: File): Info? = runCatching {
        val out = run(listOf(ffprobe, "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=width,height:stream_side_data=rotation:format=duration", "-of", "default=nw=1", file.absolutePath), 15)
        val m = out.lines().mapNotNull { l -> l.split("=", limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1].trim() } }.toMap()
        val dur = ((m["duration"]?.toDoubleOrNull() ?: return null) * 1000).toLong()
        val rot = (m["rotation"]?.toDoubleOrNull()?.toInt() ?: 0).let { ((it % 360) + 360) % 360 }
        Info(dur, m["width"]?.toIntOrNull() ?: 0, m["height"]?.toIntOrNull() ?: 0, rot)
    }.getOrNull()

    /** Duración de un archivo de audio (o null si no se puede leer). */
    fun probeAudioMs(file: File): Long? = runCatching { (run(listOf(ffprobe, "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", file.absolutePath), 15).trim().toDouble() * 1000).toLong() }.getOrNull()

    /** Silencios (inicio, fin en ms de ORIGEN) del tramo [fromMs, toMs] de un archivo. */
    fun silences(file: File, fromMs: Long, toMs: Long, noiseDb: Int, minMs: Long): List<LongRange> = runCatching {
        val out = run(listOf(ffmpeg, "-hide_banner", "-nostats", "-ss", "%.3f".format(java.util.Locale.US, fromMs / 1000.0), "-t", "%.3f".format(java.util.Locale.US, (toMs - fromMs) / 1000.0), "-i", file.absolutePath,
            "-vn", "-af", "silencedetect=n=${noiseDb}dB:d=${"%.3f".format(java.util.Locale.US, minMs / 1000.0)}", "-f", "null", "-"), 600)
        val res = mutableListOf<LongRange>(); var start: Long? = null
        out.lines().forEach { l ->
            Regex("silence_start: (-?[\\d.]+)").find(l)?.let { start = fromMs + (it.groupValues[1].toDouble() * 1000).toLong().coerceAtLeast(0) }
            Regex("silence_end: (-?[\\d.]+)").find(l)?.let { e -> start?.let { s0 -> res += s0 until (fromMs + (e.groupValues[1].toDouble() * 1000).toLong()); start = null } }
        }
        start?.let { res += it until toMs }
        res
    }.getOrDefault(emptyList())

    /** Picos de volumen (0..1) cada [stepMs] del tramo [fromMs, toMs] del archivo. Vacío si no tiene audio. */
    fun waveform(file: File, fromMs: Long, toMs: Long, stepMs: Int = 50): FloatArray = runCatching {
        val p = ProcessBuilder(ffmpeg, "-hide_banner", "-loglevel", "error", "-ss", "%.3f".format(java.util.Locale.US, fromMs / 1000.0), "-t", "%.3f".format(java.util.Locale.US, (toMs - fromMs) / 1000.0), "-i", file.absolutePath,
            "-vn", "-ac", "1", "-ar", "8000", "-f", "s16le", "pipe:1").redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val bytes = p.inputStream.readBytes(); p.waitFor(60, TimeUnit.SECONDS)
        Peaks.fromPcm(bytes, 8000, stepMs)
    }.getOrDefault(FloatArray(0))

    /** Brillo/contraste/color medidos (signalstats) en unos cuadros del clip. */
    fun stats(file: File, fromMs: Long, toMs: Long): Peaks.Stats? = runCatching {
        val out = run(listOf(ffmpeg, "-hide_banner", "-nostats", "-ss", "%.3f".format(java.util.Locale.US, fromMs / 1000.0), "-t", "%.3f".format(java.util.Locale.US, minOf(toMs - fromMs, 8000L) / 1000.0), "-i", file.absolutePath,
            "-an", "-vf", "fps=2,signalstats,metadata=print:file=-", "-f", "null", "-"), 60)
        fun avg(k: String) = out.lines().mapNotNull { l -> l.substringAfter("lavfi.signalstats.$k=", "").takeIf { it.isNotEmpty() }?.trim()?.toDoubleOrNull() }.let { if (it.isEmpty()) null else it.average() }
        Peaks.Stats(avg("YAVG") ?: return null, avg("YLOW") ?: return null, avg("YHIGH") ?: return null, avg("SATAVG") ?: 40.0)
    }.getOrNull()

    /** Cuadros RGB crudos (w×h) del tramo, [fps] por segundo, para análisis. */
    fun rawFrames(file: File, fromMs: Long, toMs: Long, w: Int, h: Int, fps: Int = 1): List<ByteArray> = runCatching {
        val p = ProcessBuilder(ffmpeg, "-hide_banner", "-loglevel", "error", "-ss", "%.3f".format(java.util.Locale.US, fromMs / 1000.0), "-t", "%.3f".format(java.util.Locale.US, minOf(toMs - fromMs, 20_000L) / 1000.0), "-i", file.absolutePath,
            "-an", "-vf", "fps=$fps,scale=$w:$h", "-pix_fmt", "rgb24", "-f", "rawvideo", "pipe:1").redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val all = p.inputStream.readBytes(); p.waitFor(60, TimeUnit.SECONDS)
        val sz = w * h * 3; (0 until all.size / sz).map { all.copyOfRange(it * sz, (it + 1) * sz) }
    }.getOrDefault(emptyList())

    /** Mejora una grabación de voz: quita ruido de fondo y graves molestos. */
    fun denoise(input: File, out: File): Boolean = runCatching {
        run(listOf(ffmpeg, "-y", "-hide_banner", "-loglevel", "error", "-i", input.absolutePath, "-af", "highpass=f=80,afftdn=nf=-25,loudnorm=I=-18:TP=-2", "-ar", "44100", "-c:a", "aac", "-b:a", "160k", out.absolutePath), 300)
        out.length() > 0
    }.getOrDefault(false)

    /** Un cuadro del video en [ms] (origen), de a lo sumo [maxW] px de ancho. */
    fun frame(file: File, ms: Long, maxW: Int = 960): ImageBitmap? = runCatching {
        val p = ProcessBuilder(ffmpeg, "-hide_banner", "-loglevel", "error", "-ss", "%.3f".format(ms / 1000.0), "-i", file.absolutePath, "-frames:v", "1",
            "-vf", "scale='min($maxW,iw)':-2", "-f", "image2pipe", "-vcodec", "png", "-").redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val bytes = p.inputStream.readBytes()
        if (!p.waitFor(15, TimeUnit.SECONDS)) p.destroyForcibly()
        if (bytes.isEmpty()) null else org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()

    private fun run(cmd: List<String>, timeoutS: Long): String {
        val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(timeoutS, TimeUnit.SECONDS)) p.destroyForcibly()
        return out
    }

    companion object {
        private val exe = if (System.getProperty("os.name").lowercase().contains("win")) ".exe" else ""

        /** [dir] (opcional) = carpeta con ffmpeg y ffprobe; si no, el PATH del sistema. Null si no están. */
        fun find(dir: String): Ffmpeg? {
            val candidates = buildList {
                if (dir.isNotBlank()) add(File(dir)); add(File(DesktopPaths.root, "ffmpeg")); add(File(DesktopPaths.root, "ffmpeg/bin"))
                System.getenv("PATH")?.split(File.pathSeparator)?.forEach { add(File(it)) }
            }
            for (d in candidates) {
                val f = File(d, "ffmpeg$exe"); val p = File(d, "ffprobe$exe")
                if (f.isFile && p.isFile) return Ffmpeg(f.absolutePath, p.absolutePath)
            }
            return null
        }
    }
}
