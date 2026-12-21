package app

import com.primeraapp.vaistudio.core.*
import com.primeraapp.vaistudio.projects.TimelineJson
import org.json.JSONObject
import java.io.File

object Peaks {
    data class Stats(val yAvg: Double, val yLow: Double, val yHigh: Double, val satAvg: Double)

    /** PCM s16le mono -> un pico normalizado (0..1) por cada [stepMs]. */
    fun fromPcm(b: ByteArray, rate: Int, stepMs: Int): FloatArray {
        val perStep = (rate * stepMs / 1000).coerceAtLeast(1)
        val n = b.size / 2
        return FloatArray((n + perStep - 1) / perStep) { i ->
            var m = 0
            for (j in i * perStep until minOf(n, (i + 1) * perStep)) { val v = (b[2 * j].toInt() and 0xFF) or (b[2 * j + 1].toInt() shl 8); m = maxOf(m, kotlin.math.abs(v.toShort().toInt())) }
            (m / 32768f).coerceIn(0f, 1f)
        }
    }
}

/** Mejora automática: lleva el brillo medio hacia ~118 (de 255), abre el contraste si el rango es corto y sube un poco el color si está apagado. */
object Enhance {
    fun suggest(s: Peaks.Stats): ColorAdjust {
        val bright = ((118 - s.yAvg) / 255.0 * 0.9).coerceIn(-0.25, 0.25)
        val range = s.yHigh - s.yLow
        val contrast = if (range < 180) ((180 - range) / 180.0 * 0.5).coerceIn(0.0, 0.3) else 0.0
        val sat = if (s.satAvg < 35) ((35 - s.satAvg) / 35.0 * 0.4).coerceIn(0.0, 0.3) else 0.0
        return ColorAdjust(brightness = bright.toFloat(), contrast = contrast.toFloat(), saturation = sat.toFloat()).clamped()
    }
}

/** Versiones de cada proyecto + copia en una carpeta elegida + archivo de recuperación por cierres inesperados. */
object Versions {
    private const val KEEP = 20
    private fun dir(id: String) = File(DesktopPaths.root, "versiones/$id").also { it.mkdirs() }
    private val fmt get() = java.text.SimpleDateFormat("yyyyMMdd-HHmmss")

    fun snapshot(id: String, name: String, t: Timeline, root: File = DesktopPaths.root): File? = runCatching {
        val d = File(root, "versiones/$id").also { it.mkdirs() }
        val last = d.listFiles()?.maxByOrNull { it.name }
        val body = JSONObject().put("name", name).put("timeline", TimelineJson.toJson(t)).toString()
        if (last != null && last.readText() == body) return@runCatching last
        File(d, fmt.format(java.util.Date()) + ".json").also { f -> f.writeText(body); d.listFiles()?.sortedBy { it.name }?.dropLast(KEEP)?.forEach { it.delete() } }
    }.getOrNull()

    fun list(id: String, root: File = DesktopPaths.root): List<File> = File(root, "versiones/$id").listFiles()?.sortedByDescending { it.name }.orEmpty()
    fun read(f: File): Timeline? = runCatching { TimelineJson.fromJson(JSONObject(f.readText()).getJSONObject("timeline")) }.getOrNull()
    fun label(f: File): String = runCatching { val s = f.nameWithoutExtension; "${s.substring(6, 8)}/${s.substring(4, 6)}/${s.substring(0, 4)} ${s.substring(9, 11)}:${s.substring(11, 13)}:${s.substring(13, 15)}" }.getOrDefault(f.name)

    /** Copia el proyecto (JSON) a la carpeta de respaldo del usuario (p. ej. Drive o un disco externo). */
    fun backupTo(dir: String, id: String, name: String, t: Timeline): Boolean = runCatching {
        if (dir.isBlank()) return false
        val d = File(dir).also { it.mkdirs() }
        File(d, name.replace(Regex("[^\\p{L}\\p{N} _.-]"), "_").take(60) + "-" + id.take(8) + ".json").writeText(JSONObject().put("timeline", TimelineJson.toJson(t)).toString()); true
    }.getOrDefault(false)

    fun writeRecovery(id: String, name: String, t: Timeline, root: File = DesktopPaths.root) = runCatching {
        File(root, "recuperacion").also { it.mkdirs() }.let { File(it, "$id.json").writeText(JSONObject().put("name", name).put("at", System.currentTimeMillis()).put("timeline", TimelineJson.toJson(t)).toString()) }
    }
    fun clearRecovery(id: String, root: File = DesktopPaths.root) { File(root, "recuperacion/$id.json").delete() }
    /** Proyectos con cambios que no llegaron a guardarse (el programa se cerró de golpe). */
    fun pendingRecoveries(root: File = DesktopPaths.root): List<Triple<String, String, Timeline>> =
        File(root, "recuperacion").listFiles()?.mapNotNull { f -> runCatching { val o = JSONObject(f.readText()); Triple(f.nameWithoutExtension, o.optString("name", "Proyecto"), TimelineJson.fromJson(o.getJSONObject("timeline"))) }.getOrNull() }.orEmpty()
}

/** Quita las pausas de cada clip (FFmpeg `silencedetect`). Devuelve la línea de tiempo nueva y los ms quitados. */
fun cutSilences(ff: Ffmpeg, tl: Timeline, resolve: (TimelineClip) -> java.io.File?, sensitivity: Float, minMs: Long): Pair<Timeline, Long> {
    val noise = (-45 + 20 * sensitivity).toInt()
    var removed = 0L
    val out = mutableListOf<TimelineClip>()
    tl.clips.forEach { c ->
        val file = resolve(c) ?: error("no encuentro «${c.name}»")
        val sil = ff.silences(file, c.startMs, c.endMs, noise, minMs)
        var cur = c.startMs
        val keeps = mutableListOf<LongRange>()
        sil.sortedBy { it.first }.forEach { s -> val a = maxOf(s.first, c.startMs); val b = minOf(s.last, c.endMs); if (a - cur >= 300) keeps += cur until a; cur = maxOf(cur, b) }
        if (c.endMs - cur >= 300) keeps += cur until c.endMs
        if (keeps.isEmpty() || sil.isEmpty()) { out += c; return@forEach }
        keeps.forEach { k -> out += c.copy(id = java.util.UUID.randomUUID().toString(), startMs = k.first, endMs = k.last + 1) }
        removed += (c.endMs - c.startMs) - keeps.sumOf { it.last + 1 - it.first }
    }
    return if (removed <= 0) tl to 0L else tl.copy(clips = out) to removed
}

/** Estructura de anuncio para Meta (gancho, oferta, llamado) con textos que escribe el usuario, dentro de las zonas seguras de Reels/Stories. */
object AdTemplate {
    fun apply(t: Timeline, hook: String, offer: String, cta: String): Timeline {
        val total = t.totalMs; if (total < 3000) return t
        val texts = mutableListOf<TextOverlay>()
        if (hook.isNotBlank()) texts += TextOverlay(text = hook.trim().take(60), startMs = 0, endMs = minOf(3000, total), sizePx = 72, yFraction = 0.24f, textColor = 0xFF000000, bgColor = 0xFFFFD400, anim = TextAnim.POP)
        if (offer.isNotBlank() && total >= 8000) texts += TextOverlay(text = offer.trim().take(80), startMs = total - 5000, endMs = total, sizePx = 64, yFraction = 0.22f, textColor = 0xFFFFFFFF, bgColor = 0xFFE53935, anim = TextAnim.SLIDE)
        if (cta.isNotBlank() && total >= 8000) texts += TextOverlay(text = cta.trim().take(60), startMs = total - 3000, endMs = total, sizePx = 56, yFraction = 0.55f, textColor = 0xFF000000, bgColor = 0xFFFFD400, anim = TextAnim.FADE)
        return t.copy(texts = t.texts + texts)
    }
    const val SAFE_TOP = 0.14f
    const val SAFE_BOTTOM = 0.65f
}
