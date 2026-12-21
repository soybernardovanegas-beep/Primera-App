package com.primeraapp.vaistudio.core

/**
 * Exportación por partes de videos largos: se corta SOLO en los límites entre clips (nunca a mitad de un clip, para no romper
 * sus fundidos ni zooms), cada parte se exporta por separado y al final se unen sin recodificar. Si una parte falla, las anteriores se conservan.
 */
object ExportParts {
    const val LONG_MS = 6 * 60_000L      // desde esta duración se exporta por partes
    const val TARGET_MS = 3 * 60_000L    // tamaño aproximado de cada parte

    data class Part(val timeline: Timeline, val fromMs: Long, val toMs: Long) { val durationMs get() = toMs - fromMs }

    /** Una sola parte (= exportación normal) si el video es corto o no se puede cortar en límites de clip. */
    fun split(t: Timeline, longMs: Long = LONG_MS, targetMs: Long = TARGET_MS): List<Part> {
        val total = t.totalMs
        if (total <= longMs || t.clips.size < 2) return listOf(Part(t, 0, total))
        val groups = mutableListOf<List<TimelineClip>>(); var cur = mutableListOf<TimelineClip>(); var acc = 0L
        for (c in t.clips) { cur += c; acc += c.durationMs; if (acc >= targetMs) { groups += cur; cur = mutableListOf(); acc = 0 } }
        if (cur.isNotEmpty()) { if (groups.isNotEmpty() && acc < targetMs / 3) groups[groups.lastIndex] = groups.last() + cur else groups += cur }
        if (groups.size < 2) return listOf(Part(t, 0, total))
        var from = 0L
        return groups.map { g -> val len = g.sumOf { it.durationMs }; Part(build(t, g, from, from + len), from, from + len).also { from += len } }
    }

    private fun build(t: Timeline, clips: List<TimelineClip>, from: Long, to: Long): Timeline {
        val total = t.totalMs
        fun inWin(s: Long, e: Long) = e > from && s < to
        val tracks = t.tracks.mapNotNull { tr ->
            val tStart = tr.startMs; val tEnd = minOf(tStart + tr.durationMs, total)
            val a = maxOf(tStart, from); val b = minOf(tEnd, to)
            if (b <= a) null else tr.copy(
                startMs = a - from, trimStartMs = tr.trimStartMs + (a - tStart), durationMs = b - a,
                fadeInMs = if (a == tStart) tr.fadeInMs else 0, fadeOutMs = if (b == tEnd) tr.fadeOutMs else 0,
            )
        }
        return t.copy(
            clips = clips,
            subtitles = t.subtitles.filter { inWin(it.startMs, it.endMs) }.map { it.copy(startMs = (it.startMs - from).coerceAtLeast(0), endMs = (it.endMs - from).coerceAtMost(to - from)) },
            texts = t.texts.filter { inWin(it.startMs, it.endMs) }.map { it.copy(startMs = (it.startMs - from).coerceAtLeast(0), endMs = (it.endMs - from).coerceAtMost(to - from)) },
            images = t.images.filter { inWin(it.startMs, it.endMs) }.map { it.copy(startMs = (it.startMs - from).coerceAtLeast(0), endMs = (it.endMs - from).coerceAtMost(to - from)) },
            tracks = tracks,
            pips = PipClip.window(t.pips, from, to),
            audioOverride = t.audioOverride?.let { o -> o.copy(trimStartMs = o.trimStartMs + from, durationMs = (o.durationMs - from).coerceAtLeast(0)) },
        )
    }

    /** La parte de la envolvente de «bajar música» (ventanas de 20 ms) que corresponde a [p]. */
    fun duckFor(duck: FloatArray?, p: Part): FloatArray? = duck?.let {
        val w = Ducking.WINDOW_MS
        val a = (p.fromMs / w).toInt().coerceAtMost(it.size); val b = ((p.toMs / w) + 2).toInt().coerceAtMost(it.size)
        it.copyOfRange(a, b)
    }
}
