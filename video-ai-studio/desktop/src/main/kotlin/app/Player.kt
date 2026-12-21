package app

import com.primeraapp.vaistudio.core.*
import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine

/** Audio de la reproducción en la ventana: FFmpeg decodifica el audio de los clips desde la posición actual y se reproduce con Java Sound. */
class AudioPlayer {
    @Volatile private var proc: Process? = null
    @Volatile private var line: SourceDataLine? = null
    @Volatile var failed: String? = null

    fun start(ff: Ffmpeg, tl: Timeline, fromMs: Long, resolve: (TimelineClip) -> File?) {
        stop(); failed = null
        val rest = if (fromMs <= 0) tl else TimelineOps.slice(tl, fromMs, tl.totalMs)
        if (rest.clips.isEmpty()) return
        val cmd = runCatching { AiSubs.audioCommand(ff.ffmpegPath, rest, resolve, { ff.hasAudio(it) }, null, 44100, true) }.getOrElse { failed = it.message; return }
        Thread {
            try {
                val l = AudioSystem.getSourceDataLine(AudioFormat(44100f, 16, 2, true, false)); l.open(AudioFormat(44100f, 16, 2, true, false), 44100 * 4 / 4); l.start(); line = l
                val p = ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start(); proc = p
                val buf = ByteArray(16384)
                p.inputStream.use { i -> while (true) { val n = i.read(buf); if (n <= 0) break; l.write(buf, 0, n) } }
                l.drain()
            } catch (e: Exception) { if (proc != null) failed = "Sin salida de audio: ${e.message}" } finally { line?.close(); line = null }
        }.apply { isDaemon = true; start() }
    }

    fun stop() { proc?.destroyForcibly(); proc = null; line?.let { runCatching { it.stop(); it.flush(); it.close() } }; line = null }
}
