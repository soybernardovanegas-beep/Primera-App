package com.primeraapp.vaistudio.core

import kotlin.math.exp
import kotlin.math.ln

/** Cálculos de la ventana visible de la línea de tiempo: solo se dibuja lo que cabe en pantalla, sin importar el zoom ni la duración. */
object ViewMath {
    const val MIN_DP_PER_SEC = 1f
    const val MAX_DP_PER_SEC = 400f

    fun clampStart(startMs: Long, viewMs: Long, totalMs: Long): Long = startMs.coerceIn(0, (totalMs - viewMs).coerceAtLeast(0))

    fun viewMs(widthDp: Float, dpPerSecond: Float): Long = (widthDp / dpPerSecond * 1000f).toLong().coerceAtLeast(1)

    /** Parte [csMs, ceMs) de un clip que cae dentro de la ventana, o null si no se ve. */
    fun visible(csMs: Long, ceMs: Long, startMs: Long, viewMs: Long): LongRange? {
        val a = maxOf(csMs, startMs); val b = minOf(ceMs, startMs + viewMs)
        return if (b > a) a until b else null
    }

    /** El control de zoom es logarítmico: igual de fácil acercar de 1 a 10 dp/s que de 40 a 400. */
    fun sliderOf(dpPerSecond: Float) = ln(dpPerSecond.coerceIn(MIN_DP_PER_SEC, MAX_DP_PER_SEC))
    fun dpOf(slider: Float) = exp(slider).coerceIn(MIN_DP_PER_SEC, MAX_DP_PER_SEC)
    val sliderRange get() = ln(MIN_DP_PER_SEC)..ln(MAX_DP_PER_SEC)

    /** Zoom con el que cabe todo el video en [widthDp] (con un 4 % de margen). Para el botón «Ver todo». */
    fun fitDp(widthDp: Float, totalMs: Long): Float =
        if (totalMs <= 0 || widthDp <= 0f) 60f else (widthDp * 0.96f / (totalMs / 1000f)).coerceIn(MIN_DP_PER_SEC, MAX_DP_PER_SEC)

    /** Cabezal tras arrastrar la línea de tiempo [deltaDp] (dedo a la derecha = retrocede en el tiempo). */
    fun dragPlayhead(playheadMs: Long, deltaDp: Float, dpPerMs: Float, totalMs: Long): Long =
        (playheadMs - (deltaDp / dpPerMs).toLong()).coerceIn(0, totalMs)

    /** Inicio de la ventana con el cabezal fijo en el centro (puede ser negativo al principio del video). */
    fun startCentered(playheadMs: Long, viewMs: Long): Long = playheadMs - viewMs / 2
}
