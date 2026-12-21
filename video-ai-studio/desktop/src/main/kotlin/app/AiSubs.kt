package app

import com.primeraapp.vaistudio.core.*
import com.primeraapp.vaistudio.projects.TranscribeCache
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Subtítulos con IA en Windows: saca el audio de la línea de tiempo con FFmpeg (por partes de 2 min), lo manda al servicio y guarda cada parte ya lista. */
object AiSubs {
    const val CHUNK_MS = 2 * 60_000L
    private fun f(x: Double) = String.format(Locale.US, "%.3f", x)

    /** Orden de FFmpeg que deja en [out] (.m4a mono) el audio de [tl] (solo los clips, con velocidad/volumen/silencio). */
    fun audioCommand(ff: String, tl: Timeline, resolve: (TimelineClip) -> File?, hasAudio: (File) -> Boolean, out: File?, rate: Int = 16000, stereo: Boolean = false): List<String> {
        val cl = if (stereo) "stereo" else "mono"
        val args = mutableListOf(ff, "-y", "-hide_banner", "-loglevel", "error")
        val fg = StringBuilder()
        tl.clips.forEachIndexed { i, c ->
            val file = resolve(c) ?: throw IllegalStateException("No encuentro el video «${c.name}». Usa «Ubicar video» en el panel de clips.")
            args += listOf("-vn", "-ss", f(c.startMs / 1000.0), "-t", f((c.endMs - c.startMs) / 1000.0), "-i", file.absolutePath)
            val dur = c.durationMs / 1000.0
            if (!c.muted && hasAudio(file)) fg.append("[$i:a]atempo=${f(c.speed.toDouble())},volume=${f(c.volume.toDouble())},aresample=$rate,aformat=channel_layouts=$cl,atrim=0:${f(dur)},asetpts=PTS-STARTPTS[a$i];")
            else fg.append("anullsrc=r=$rate:cl=$cl,atrim=0:${f(dur)},asetpts=PTS-STARTPTS[a$i];")
        }
        fg.append(tl.clips.indices.joinToString("") { "[a$it]" }).append("concat=n=${tl.clips.size}:v=0:a=1[aout]")
        args += listOf("-filter_complex", fg.toString(), "-map", "[aout]")
        args += if (out != null) listOf("-c:a", "aac", "-b:a", "48k", "-ac", "1", out.absolutePath) else listOf("-f", "s16le", "-ar", "$rate", "-ac", if (stereo) "2" else "1", "pipe:1")
        return args
    }

    private fun extract(ff: Ffmpeg, tl: Timeline, st: AppState?, resolve: (TimelineClip) -> File?, out: File) {
        val cmd = audioCommand(ff.ffmpegPath, tl, resolve, { ff.hasAudio(it) }, out)
        val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
        val log = p.inputStream.bufferedReader().readText()
        if (!p.waitFor(10, TimeUnit.MINUTES) || p.exitValue() != 0 || out.length() == 0L) throw IllegalStateException("No pude extraer el audio: ${log.trim().lines().take(3).joinToString(" ")}")
    }

    /** [transcribe] manda un archivo m4a y devuelve subtítulos con tiempos de esa parte. Lanza si falla; lo ya hecho queda en [cache]. */
    fun run(
        ff: Ffmpeg, tl: Timeline, lang: String, verbatim: Boolean, cache: TranscribeCache, resolve: (TimelineClip) -> File?,
        transcribe: (File, Long) -> List<SubtitleCue>, progress: (String) -> Unit, cancelled: () -> Boolean = { false },
    ): List<SubtitleCue> {
        val total = tl.totalMs
        val parts = (0 until ((total + CHUNK_MS - 1) / CHUNK_MS).toInt()).map { it * CHUNK_MS to minOf(total, (it + 1) * CHUNK_MS) }
        val key = TranscribeCache.key(tl, lang, verbatim, CHUNK_MS)
        val saved = cache.load(key)
        val all = mutableListOf<SubtitleCue>()
        var resumed = 0
        try {
            for ((i, part) in parts.withIndex()) {
                if (cancelled()) throw IllegalStateException("Cancelado.")
                val (from, to) = part
                val tag = if (parts.size > 1) " (parte ${i + 1} de ${parts.size})" else ""
                val back = saved[i]
                if (back != null) { back.forEach { all += it.copy(startMs = it.startMs + from, endMs = it.endMs + from) }; resumed++; continue }
                val m4a = File.createTempFile("vais_audio", ".m4a")
                try {
                    progress("Extrayendo audio$tag…")
                    extract(ff, if (parts.size > 1) TimelineOps.slice(tl, from, to) else tl, null, resolve, m4a)
                    progress("Transcribiendo$tag…")
                    var attempt = 0
                    var raw: List<SubtitleCue>? = null
                    while (raw == null) {
                        try { raw = transcribe(m4a, to - from) }
                        catch (e: com.primeraapp.vaistudio.ai.TranscriptionException) {
                            if (!e.busy || attempt >= 2) throw e
                            attempt++; progress("Transcribiendo$tag: el servicio está ocupado, reintento $attempt de 2…"); Thread.sleep(15_000L * attempt)
                        }
                    }
                    val done = raw!!.flatMap { c -> if (c.endMs - c.startMs > 5_000 || c.text.length > 44) SubtitleSplitter.split(c.text, c.startMs, c.endMs, maxChars = 22) else listOf(c) }
                    runCatching { cache.put(key, i, done) }
                    done.forEach { all += it.copy(startMs = it.startMs + from, endMs = it.endMs + from) }
                } finally { m4a.delete() }
            }
        } catch (e: Exception) {
            val n = cache.load(key).size
            if (n > 0 && parts.size > 1) throw IllegalStateException("${e.message ?: "falló"} — Guardé el avance ($n de ${parts.size} partes): al volver a pulsar «Generar con IA» continúa desde ahí.", e)
            throw e
        }
        if (all.isEmpty()) throw IllegalStateException("No se detectó voz para transcribir.")
        cache.clear()
        return all.sortedBy { it.startMs }
    }
}
