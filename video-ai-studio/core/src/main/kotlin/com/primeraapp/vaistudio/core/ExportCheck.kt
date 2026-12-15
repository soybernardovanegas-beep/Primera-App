package com.primeraapp.vaistudio.core

enum class Severity { WARN, INFO }

data class ReviewIssue(val severity: Severity, val text: String)

/** Revisión de la línea de tiempo antes de exportar: solo señala cosas verificables, no opina del contenido. */
object ExportCheck {
    private const val SHORT_MS = 500L
    private const val LONG_MS = 10 * 60_000L

    fun review(t: Timeline): List<ReviewIssue> {
        val out = mutableListOf<ReviewIssue>()
        if (t.clips.isEmpty()) return out
        val total = t.totalMs

        // El mismo tramo del mismo archivo más de una vez (lo típico de importar o duplicar sin querer)
        t.clips.groupBy { Triple(it.uri, it.startMs, it.endMs) }.values.filter { it.size > 1 }.forEach { g ->
            val c = g.first()
            out += ReviewIssue(Severity.WARN, "«${c.name}» aparece ${g.size} veces con el mismo tramo (${c.startMs.formatDuration()}–${c.endMs.formatDuration()}). Si fue sin querer, elimina las copias: el video dura ${total.formatDuration()}.")
        }

        val muted = t.clips.count { it.muted }
        if (muted == t.clips.size && t.audioOverride == null && t.tracks.isEmpty())
            out += ReviewIssue(Severity.WARN, "Todos los clips están silenciados y no hay música ni voz: el video saldrá sin sonido.")
        else if (muted > 0)
            out += ReviewIssue(Severity.INFO, "$muted clip(s) están silenciados.")

        val blank = t.subtitles.count { it.text.isBlank() }
        if (blank > 0) out += ReviewIssue(Severity.WARN, "$blank subtítulo(s) están vacíos.")
        val subsOut = t.subtitles.count { it.startMs >= total }
        if (subsOut > 0) out += ReviewIssue(Severity.WARN, "$subsOut subtítulo(s) empiezan después de que termina el video y no se verán.")
        val textsOut = t.texts.count { it.startMs >= total }
        if (textsOut > 0) out += ReviewIssue(Severity.WARN, "$textsOut texto(s) en pantalla empiezan después de que termina el video y no se verán.")
        t.tracks.filter { it.startMs >= total }.forEach {
            out += ReviewIssue(Severity.WARN, "«${it.name}» empieza después de que termina el video y no sonará.")
        }

        val short = t.clips.count { it.durationMs < SHORT_MS }
        if (short > 0) out += ReviewIssue(Severity.INFO, "$short clip(s) duran menos de medio segundo.")
        if (total > LONG_MS) out += ReviewIssue(Severity.INFO, "El video dura ${total.formatDuration()}: exportar tardará y ocupará bastante espacio.")
        return out
    }

    fun hasWarnings(issues: List<ReviewIssue>) = issues.any { it.severity == Severity.WARN }
}

/** ¿Los subtítulos que ya tiene el proyecto sirven para no volver a transcribir? Solo si cubren casi todo el video. */
object SubtitleReuse {
    fun covers(t: Timeline, minFraction: Double = 0.9): Boolean {
        val subs = t.subtitles.filter { it.text.isNotBlank() && it.endMs > it.startMs }
        if (subs.isEmpty() || t.totalMs <= 0) return false
        val last = subs.maxOf { it.endMs }.coerceAtMost(t.totalMs)
        val spoken = subs.sumOf { (minOf(it.endMs, t.totalMs) - minOf(it.startMs, t.totalMs)).coerceAtLeast(0) }
        return last >= t.totalMs * minFraction && spoken >= t.totalMs * 0.2
    }
}
