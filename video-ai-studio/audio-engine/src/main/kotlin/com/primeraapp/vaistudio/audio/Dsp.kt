package com.primeraapp.vaistudio.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** Filtro paso-alto biquad (quita retumbo y golpes de micrófono bajo ~80 Hz). */
class HighPass(sampleRate: Int, cutoffHz: Float = 80f) {
    private val b0: Float; private val b1: Float; private val b2: Float
    private val a1: Float; private val a2: Float
    private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f

    init {
        val w = 2.0 * PI * cutoffHz / sampleRate
        val q = 0.7071
        val alpha = sin(w) / (2 * q)
        val c = cos(w)
        val a0 = 1 + alpha
        b0 = ((1 + c) / 2 / a0).toFloat()
        b1 = (-(1 + c) / a0).toFloat()
        b2 = b0
        a1 = (-2 * c / a0).toFloat()
        a2 = ((1 - alpha) / a0).toFloat()
    }

    fun process(buf: FloatArray, length: Int = buf.size) {
        for (i in 0 until length) {
            val x = buf[i]
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            buf[i] = y
        }
    }
}

object Dsp {
    /** RMS en dBFS de las muestras "activas" (por encima de un umbral): aproxima el nivel de la voz. */
    fun activeRmsDb(sumSq: Double, count: Long): Float =
        if (count == 0L) -90f else (10 * log10(max(sumSq / count, 1e-12))).toFloat()

    /** Ganancia lineal para llevar [currentDb] a [targetDb], limitada a ±[maxDb]. */
    fun gainFor(currentDb: Float, targetDb: Float = -20f, maxDb: Float = 18f): Float {
        val d = (targetDb - currentDb).coerceIn(-maxDb, maxDb)
        return 10f.pow(d / 20f)
    }

    /** Saturación suave: deja pasar casi intacto hasta ~0.7 y nunca supera 0.97. */
    fun softLimit(x: Float): Float {
        val a = abs(x)
        if (a < 0.7f) return x
        val s = if (x < 0) -1f else 1f
        return s * (0.7f + 0.27f * tanh((a - 0.7f) / 0.27f))
    }

    fun rms(a: FloatArray, from: Int = 0, to: Int = a.size): Double {
        var s = 0.0
        for (i in from until to) s += a[i].toDouble() * a[i]
        return sqrt(s / max(1, to - from))
    }
}
