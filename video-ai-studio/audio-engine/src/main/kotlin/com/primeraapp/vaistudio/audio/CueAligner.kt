package com.primeraapp.vaistudio.audio

import kotlin.math.abs
import kotlin.math.min

/**
 * Los modelos de transcripción aciertan el texto pero fallan en los tiempos (decenas a cientos de ms).
 * Aquí se ajusta cada inicio al arranque real de la voz y cada final al fin real, buscando
 * solo dentro de [maxShiftMs]; si no hay un arranque claro cerca, el tiempo se deja como está.
 */
object CueAligner {
    data class Span(val startMs: Long, val endMs: Long)

    const val MIN_QUIET_MS = 160

    fun snap(spans: List<Span>, levels: FloatArray, windowMs: Int, maxShiftMs: Long = 800): List<Span> {
        if (levels.size < 10) return spans
        val sorted = levels.sortedArray()
        val floor = sorted[(sorted.size * 0.10).toInt()]
        val speech = sorted[min(sorted.size - 1, (sorted.size * 0.90).toInt())]
        if (speech - floor < SilenceDetector.MIN_DYNAMIC_RANGE_DB) return spans
        // el umbral nunca baja de "voz - 30 dB": con silencio digital (piso de -120 dB) el siseo no cuenta como voz
        val thr = maxOf(floor + (speech - floor) * 0.3f, speech - 30f)
        fun loud(i: Int) = levels[i] > thr
        // Un borde real tiene silencio sostenido al lado; una caída corta es solo el espacio entre palabras.
        val quietWindows = (MIN_QUIET_MS / windowMs).coerceAtLeast(1)
        fun quietBefore(i: Int) = (1..quietWindows).all { k -> i - k < 0 || !loud(i - k) }
        fun quietFrom(i: Int) = (0 until quietWindows).all { k -> i + k >= levels.size || !loud(i + k) }

        val radius = (maxShiftMs / windowMs).toInt()
        fun idx(ms: Long) = (ms / windowMs).toInt().coerceIn(0, levels.size - 1)

        // arranques: ventana sonora precedida de silencio
        fun nearestOnset(ms: Long): Long? {
            val c = idx(ms)
            var best: Int? = null
            for (d in 0..radius) for (i in intArrayOf(c - d, c + d)) {
                if (i in 1 until levels.size && loud(i) && quietBefore(i)) { if (best == null || abs(i - c) < abs(best - c)) best = i }
            }
            return best?.let { it * windowMs.toLong() }
        }
        // finales: ventana silenciosa precedida de sonido
        fun nearestOffset(ms: Long): Long? {
            val c = idx(ms)
            var best: Int? = null
            for (d in 0..radius) for (i in intArrayOf(c - d, c + d)) {
                if (i in 1 until levels.size && !loud(i) && loud(i - 1) && quietFrom(i)) { if (best == null || abs(i - c) < abs(best - c)) best = i }
            }
            return best?.let { it * windowMs.toLong() }
        }

        val out = ArrayList<Span>(spans.size)
        for (sp in spans) {
            val s = nearestOnset(sp.startMs) ?: sp.startMs
            var e = nearestOffset(sp.endMs) ?: sp.endMs
            if (e <= s) e = sp.endMs.coerceAtLeast(s + 200)
            out += Span(s, e)
        }
        // sin solapes entre vecinos
        for (i in 0 until out.size - 1) if (out[i].endMs > out[i + 1].startMs) out[i] = out[i].copy(endMs = out[i + 1].startMs)
        return out
    }
}
