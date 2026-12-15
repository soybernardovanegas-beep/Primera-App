package com.primeraapp.vaistudio.audio

import kotlin.math.max
import kotlin.math.min

/**
 * Encuentra pausas largas a partir del nivel (dBFS) de ventanas cortas de audio.
 *
 * El umbral es relativo a cada grabación: entre el piso de ruido (percentil 10) y el nivel de
 * la voz (percentil 90). Así funciona igual con un micrófono flojo o uno fuerte.
 */
object SilenceDetector {
    data class Params(
        /** 0..1. Más alto = considera silencio más cosas (corta más). */
        val sensitivity: Float = 0.5f,
        /** Solo se cortan pausas de al menos este largo. */
        val minSilenceMs: Long = 600,
        /** Se deja este aire antes y después de cada tramo con voz, para que no suene cortado. */
        val paddingMs: Long = 150,
    )

    data class Result(
        /** Tramos que se conservan (ms desde el inicio del audio analizado). */
        val keep: List<LongRange>,
        /** Pausas que se quitarían. */
        val cuts: List<LongRange>,
        val noiseFloorDb: Float,
        val speechDb: Float,
        /** false si no hay diferencia clara entre voz y fondo (música, ruido parejo...): no se corta nada. */
        val reliable: Boolean,
    ) {
        val removedMs: Long get() = cuts.sumOf { it.last - it.first }
    }

    const val MIN_DYNAMIC_RANGE_DB = 12f
    const val MIN_CUT_MS = 100L

    /**
     * [reference] = niveles de la grabación COMPLETA de la que sale [windowDb]. El piso de ruido y el nivel de voz se miden ahí:
     * un clip ya cortado (unos segundos, casi todo voz) mide su propio 10 % más bajo como si fuera ruido y recortaría voz suave.
     */
    fun analyze(windowDb: FloatArray, windowMs: Int, p: Params = Params(), reference: FloatArray = windowDb): Result {
        val total = windowDb.size * windowMs.toLong()
        val all = listOf(0L..total)
        if (windowDb.size < 10) return Result(all, emptyList(), -90f, -90f, false)

        val sorted = (if (reference.size >= windowDb.size) reference else windowDb).sortedArray()
        val floor = sorted[(sorted.size * 0.10).toInt()]
        val speech = sorted[min(sorted.size - 1, (sorted.size * 0.90).toInt())]
        if (speech - floor < MIN_DYNAMIC_RANGE_DB) return Result(all, emptyList(), floor, speech, false)

        val ratio = 0.12f + 0.33f * p.sensitivity.coerceIn(0f, 1f)
        val thr = maxOf(floor + (speech - floor) * ratio, speech - 30f) // ver CueAligner: protege del silencio digital

        // 1) tramos con voz
        val voiced = mutableListOf<LongRange>()
        var start = -1
        for (i in windowDb.indices) {
            val loud = windowDb[i] > thr
            if (loud && start < 0) start = i
            if (!loud && start >= 0) { voiced += (start * windowMs.toLong())..(i * windowMs.toLong()); start = -1 }
        }
        if (start >= 0) voiced += (start * windowMs.toLong())..total
        if (voiced.isEmpty()) return Result(all, emptyList(), floor, speech, false)

        // 2) unir tramos separados por pausas cortas (< minSilence) y agregar el aire alrededor
        val merged = mutableListOf<LongRange>()
        for (r in voiced) {
            val last = merged.lastOrNull()
            if (last != null && r.first - last.last < p.minSilenceMs) merged[merged.lastIndex] = last.first..r.last
            else merged += r
        }
        val keep = mutableListOf<LongRange>()
        for (r in merged) {
            val padded = max(0, r.first - p.paddingMs)..min(total, r.last + p.paddingMs)
            val last = keep.lastOrNull()
            if (last != null && padded.first <= last.last) keep[keep.lastIndex] = last.first..max(last.last, padded.last)
            else keep += padded
        }

        // 3) cortes: las pausas reales (>= minSilence) menos el aire que se conserva a cada lado.
        //    Entre tramos unidos ya se garantizó que la pausa es >= minSilence; inicio y final se revisan aparte.
        val cuts = mutableListOf<LongRange>()
        var cursor = 0L
        for ((i, k) in keep.withIndex()) {
            val rawGap = if (i == 0) merged.first().first else k.first - cursor
            if (k.first - cursor >= MIN_CUT_MS && (i > 0 || rawGap >= p.minSilenceMs)) cuts += cursor..k.first
            cursor = k.last
        }
        if (total - cursor >= MIN_CUT_MS && total - merged.last().last >= p.minSilenceMs) cuts += cursor..total
        return Result(keep, cuts, floor, speech, true)
    }
}
