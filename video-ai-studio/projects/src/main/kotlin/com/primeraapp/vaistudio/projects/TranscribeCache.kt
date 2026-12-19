package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.SubtitleCue
import com.primeraapp.vaistudio.core.Timeline
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Progreso de la transcripción por partes: cada parte terminada se guarda en un archivo del teléfono, así si el servicio se satura,
 * cancelas o Android cierra la app, al volver a pulsar «Generar» se continúa desde la primera parte pendiente (no se paga ni se espera de nuevo).
 * Solo vale para EXACTAMENTE el mismo audio (clips, cortes, velocidad, volúmenes, idioma, modo): si algo cambia, se descarta.
 */
class TranscribeCache(private val file: File, private val nowMs: () -> Long = System::currentTimeMillis) {
    companion object {
        const val MAX_AGE_MS = 48L * 3600_000

        /** Huella de todo lo que cambia el audio que se envía a transcribir. */
        fun key(t: Timeline, lang: String, verbatim: Boolean, chunkMs: Long): String {
            val sb = StringBuilder()
            sb.append(lang).append('|').append(verbatim).append('|').append(chunkMs).append('|').append(t.totalMs)
            t.clips.forEach { sb.append("|c:").append(it.uri).append(',').append(it.startMs).append(',').append(it.endMs).append(',').append(it.speed).append(',').append(it.volume).append(',').append(it.muted) }
            t.audioOverride?.let { sb.append("|o:").append(it.uri).append(',').append(it.volume) }
            t.tracks.forEach { sb.append("|t:").append(it.kind).append(',').append(it.uri).append(',').append(it.startMs).append(',').append(it.trimStartMs).append(',').append(it.volume) }
            return MessageDigest.getInstance("SHA-256").digest(sb.toString().toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }

    /** Partes ya listas (índice -> subtítulos con tiempos relativos al inicio de la parte) para esta huella; vacío si no hay o caducó. */
    fun load(key: String): Map<Int, List<SubtitleCue>> = try {
        if (!file.exists()) emptyMap() else {
            val o = JSONObject(file.readText())
            if (o.optString("key") != key || nowMs() - o.optLong("savedAt") > MAX_AGE_MS) emptyMap() else {
                val parts = o.getJSONObject("parts")
                parts.keys().asSequence().associate { k ->
                    val a = parts.getJSONArray(k)
                    k.toInt() to (0 until a.length()).map { i -> a.getJSONObject(i).let { c -> SubtitleCue(c.getString("id"), c.getLong("s"), c.getLong("e"), c.getString("t")) } }
                }
            }
        }
    } catch (e: Exception) { emptyMap() }

    fun put(key: String, index: Int, cues: List<SubtitleCue>) {
        val prev = load(key)
        val all = prev + (index to cues)
        val parts = JSONObject()
        all.forEach { (i, l) -> parts.put(i.toString(), JSONArray(l.map { c -> JSONObject().put("id", c.id).put("s", c.startMs).put("e", c.endMs).put("t", c.text) })) }
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(JSONObject().put("key", key).put("savedAt", nowMs()).put("parts", parts).toString())
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    fun clear() { file.delete() }
}
