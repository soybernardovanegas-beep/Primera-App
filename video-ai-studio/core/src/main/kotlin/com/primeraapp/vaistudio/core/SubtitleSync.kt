package com.primeraapp.vaistudio.core

object SubtitleSync {
    /**
     * Si el audio que se transcribió dura distinto de lo esperado (p. ej. al unir muchos cortes cada empalme suma o resta unos
     * milisegundos), los tiempos de la transcripción se estiran de forma proporcional para volver a coincidir con la línea de tiempo.
     * Solo corrige desvíos de 250 ms hasta 10 %: menos es ruido de medición y más no es un desvío de empalmes.
     */
    fun stretchFactor(expectedMs: Long, actualMs: Long): Double {
        if (expectedMs <= 0 || actualMs <= 0) return 1.0
        val diff = kotlin.math.abs(expectedMs - actualMs)
        val ratio = expectedMs.toDouble() / actualMs
        return if (diff >= 250 && ratio in 0.9..1.1) ratio else 1.0
    }

    fun stretch(cues: List<SubtitleCue>, factor: Double): List<SubtitleCue> =
        if (factor == 1.0) cues else cues.map { it.copy(startMs = Math.round(it.startMs * factor), endMs = Math.round(it.endMs * factor)) }

    /** Mueve todos los subtítulos [deltaMs] (positivo = más tarde). Nunca antes de 0 ni después del final del video. */
    fun shift(t: Timeline, deltaMs: Long): Timeline {
        val total = t.totalMs
        return t.copy(subtitles = t.subtitles.mapNotNull { c ->
            val s = (c.startMs + deltaMs).coerceAtLeast(0); val e = minOf(c.endMs + deltaMs, total)
            if (e - s >= 100) c.copy(startMs = s, endMs = e) else null
        })
    }
}
