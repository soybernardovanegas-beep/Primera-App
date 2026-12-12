package com.primeraapp.vaistudio.core

import kotlin.math.max
import kotlin.math.min

/** "Bajar la música cuando hay voz": ganancia de la música en ventanas de [WINDOW_MS] ms de la línea de tiempo. */
object Ducking {
    const val WINDOW_MS = 20
    const val NO_AUDIO = -100f

    /** Hay voz donde el nivel supera un umbral relativo (como el detector de silencios). Sin rango dinámico claro → nunca hay voz. */
    fun voiceMask(levelsDb: FloatArray): BooleanArray {
        val heard = levelsDb.filter { it > NO_AUDIO + 1f }.sorted()
        if (heard.size < 25) return BooleanArray(levelsDb.size)
        val floor = heard[(heard.size * 0.10).toInt()]; val speech = heard[(heard.size * 0.90).toInt().coerceAtMost(heard.size - 1)]
        if (speech - floor < 12f) return BooleanArray(levelsDb.size)
        val thr = max(floor + (speech - floor) * 0.3f, speech - 30f)
        return BooleanArray(levelsDb.size) { levelsDb[it] > thr }
    }

    /**
     * Ganancia por ventana: 1 sin voz, [duckGain] con voz. Se mantiene [holdMs] tras la voz (no pumpea entre palabras)
     * y se suaviza: baja en [attackMs] y sube en [releaseMs].
     */
    fun envelope(mask: BooleanArray, duckGain: Float = 0.25f, holdMs: Int = 250, attackMs: Int = 80, releaseMs: Int = 500): FloatArray {
        val hold = holdMs / WINDOW_MS
        val target = FloatArray(mask.size) { 1f }
        var lastVoice = -1_000_000
        for (i in mask.indices) { if (mask[i]) lastVoice = i; if (i - lastVoice <= hold) target[i] = duckGain }
        // los umbrales se ven un poco antes de que empiece la voz: se baja antes de la primera palabra
        val lead = attackMs / WINDOW_MS
        val lowered = target.copyOf()
        for (i in target.indices) if (target[i] == duckGain) for (k in max(0, i - lead) until i) lowered[k] = min(lowered[k], duckGain)
        val down = 1f / max(1, attackMs / WINDOW_MS); val up = 1f / max(1, releaseMs / WINDOW_MS)
        val out = FloatArray(mask.size); var g = 1f
        for (i in lowered.indices) { g = if (lowered[i] < g) max(lowered[i], g - down * (1f - duckGain)) else min(lowered[i], g + up * (1f - duckGain)); out[i] = g }
        return out
    }

    /**
     * Nivel de voz de TODA la línea de tiempo en ventanas de 20 ms. [levelsOf] da los niveles (dBFS cada 20 ms desde el inicio del archivo) de un archivo.
     * Fuente de voz: el audio de reemplazo si existe; si no, el audio original de los clips que no estén silenciados. Más las pistas de voz en off.
     */
    fun voiceLevels(t: Timeline, levelsOf: (String) -> FloatArray): FloatArray {
        val n = (t.totalMs / WINDOW_MS).toInt() + 1
        val out = FloatArray(n) { NO_AUDIO }
        fun put(i: Int, v: Float) { if (i in 0 until n && v > out[i]) out[i] = v }
        val ov = t.audioOverride
        if (ov != null) {
            val lv = levelsOf(ov.uri); for (i in lv.indices) put(i, lv[i])
        } else {
            var start = 0L
            for (c in t.clips) {
                if (!c.muted) {
                    val lv = levelsOf(c.uri)
                    val firstWin = (start / WINDOW_MS).toInt(); val lastWin = ((start + c.durationMs) / WINDOW_MS).toInt()
                    for (w in firstWin until min(lastWin, n)) {
                        val src = c.startMs + ((w * WINDOW_MS - start) * c.speed).toLong()
                        val idx = (src / WINDOW_MS).toInt()
                        if (idx in lv.indices) put(w, lv[idx])
                    }
                }
                start += c.durationMs
            }
        }
        for (tr in t.tracks) if (tr.kind == TrackKind.VOICE) {
            val lv = levelsOf(tr.uri); val off = (tr.startMs / WINDOW_MS).toInt()
            for (i in lv.indices) put(off + i, lv[i])
        }
        return out
    }
}
