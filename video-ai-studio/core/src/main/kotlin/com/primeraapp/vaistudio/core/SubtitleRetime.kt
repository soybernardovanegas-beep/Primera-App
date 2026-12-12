package com.primeraapp.vaistudio.core

import kotlin.math.roundToLong

/** Mantiene los subtítulos pegados a lo que se dice cuando se edita el video (cortar, borrar, mover, recortar, cambiar velocidad). */
object SubtitleRetime {
    /** Posición de [ms] (línea de tiempo [old]) dentro de [new], siguiendo el material de origen; null si esa parte ya no está. */
    fun map(old: Timeline, new: Timeline, ms: Long): Long? {
        val loc = old.locate(ms.coerceIn(0, old.totalMs)) ?: return null
        val c = loc.clip
        val src = c.startMs + (loc.offsetMs * c.speed).roundToLong()
        var acc = 0L
        var fallback: Long? = null
        for (n in new.clips) {
            if (n.uri == c.uri && src >= n.startMs && src <= n.endMs) {
                val t = acc + ((src - n.startMs) / n.speed).roundToLong()
                if (n.id == c.id) return t
                if (fallback == null) fallback = t
            }
            acc += n.durationMs
        }
        return fallback
    }

    /** Subtítulos de [old] reubicados en [new]. Los que quedan sin su parte de video se quitan. */
    fun retime(old: Timeline, new: Timeline): List<SubtitleCue> =
        old.subtitles.mapNotNull { c ->
            val s = map(old, new, c.startMs) ?: return@mapNotNull null
            val e = map(old, new, (c.endMs - 1).coerceAtLeast(c.startMs))?.plus(1) ?: return@mapNotNull null
            if (e - s < 100) null else c.copy(startMs = s, endMs = e)
        }

    fun clipsChanged(a: Timeline, b: Timeline) =
        a.clips.map { listOf(it.id, it.uri, it.startMs, it.endMs, it.speed) } != b.clips.map { listOf(it.id, it.uri, it.startMs, it.endMs, it.speed) }
}

/** Diccionario propio: corrige palabras que la transcripción suele escribir mal. Una regla por línea: «mal=bien». */
object Glossary {
    fun parse(text: String): List<Pair<String, String>> = text.lines().mapNotNull { l ->
        val i = l.indexOf('='); if (i <= 0) return@mapNotNull null
        val a = l.substring(0, i).trim(); val b = l.substring(i + 1).trim()
        if (a.isEmpty() || b.isEmpty()) null else a to b
    }

    /** Reemplaza palabras completas, sin distinguir mayúsculas. */
    fun apply(text: String, rules: List<Pair<String, String>>): String =
        rules.fold(text) { acc, (a, b) -> Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(a) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).replace(acc, Regex.escapeReplacement(b)) }

    fun applyAll(cues: List<SubtitleCue>, rules: List<Pair<String, String>>) =
        if (rules.isEmpty()) cues else cues.map { it.copy(text = apply(it.text, rules)) }
}
