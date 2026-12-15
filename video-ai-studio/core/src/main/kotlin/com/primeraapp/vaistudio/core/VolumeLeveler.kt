package com.primeraapp.vaistudio.core

import kotlin.math.log10
import kotlin.math.pow

/**
 * Nivela el volumen de la voz entre clips: mide cuán fuerte se habla en cada uno (ignorando silencios y ruido de fondo) y propone una
 * ganancia por clip para acercarlos al nivel típico. Nunca sube más de ×2 (límite de la app) ni baja de ×0.4, y no toca diferencias pequeñas.
 */
object VolumeLeveler {
    const val MIN_GAIN = 0.4f
    const val MAX_GAIN = 2f
    private const val IGNORE_BELOW_DB = 1.0f   // diferencias menores que esto no se corrigen
    private const val SPEECH_WINDOW_DB = 25f   // se considera voz lo que está a menos de 25 dB del tramo más fuerte
    private const val MIN_SPEECH_WINDOWS = 25  // ~0,5 s de voz como mínimo para fiarse de la medida

    /** Nivel de la voz en dBFS a partir de niveles por ventana (dBFS). Null si casi no hay voz que medir. */
    fun speechLevelDb(levelsDb: FloatArray): Float? {
        if (levelsDb.size < MIN_SPEECH_WINDOWS) return null
        val sorted = levelsDb.sortedArray()
        val p95 = sorted[(sorted.size * 0.95f).toInt().coerceIn(0, sorted.lastIndex)]
        if (p95 < -60f) return null   // prácticamente silencio
        val speech = levelsDb.filter { it >= p95 - SPEECH_WINDOW_DB }
        if (speech.size < MIN_SPEECH_WINDOWS) return null
        // promedio de energía (no de decibeles), que es lo que se oye como volumen
        val meanPower = speech.map { 10.0.pow(it / 10.0) }.average()
        return (10 * log10(meanPower)).toFloat()
    }

    /** Ganancia (multiplicador) por clip hacia el nivel mediano. Clips sin medida (null) o ya parecidos quedan en 1. */
    fun gains(levelsDb: List<Float?>): List<Float> {
        val known = levelsDb.filterNotNull().sorted()
        if (known.size < 2) return levelsDb.map { 1f }
        val target = known[known.size / 2]
        return levelsDb.map { l ->
            if (l == null) 1f
            else {
                val diff = target - l
                if (kotlin.math.abs(diff) < IGNORE_BELOW_DB) 1f else 10.0.pow(diff / 20.0).toFloat().coerceIn(MIN_GAIN, MAX_GAIN)
            }
        }
    }
}
