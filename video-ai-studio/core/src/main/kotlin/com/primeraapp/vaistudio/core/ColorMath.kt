package com.primeraapp.vaistudio.core

/**
 * Corrección de color como matriz (para la VISTA PREVIA, que la pinta con un filtro de Android).
 * La exportación usa los efectos de Media3; las fórmulas son equivalentes en intención pero no idénticas al píxel.
 * Formato de salida = ColorMatrix de Android: 4 filas (R, G, B, A) × 5 columnas (r, g, b, a, desplazamiento 0..255).
 */
object ColorMath {
    /** Transformación afín sobre RGB en 0..1: salida = m (3x3) · entrada + o. */
    private class Aff(val m: FloatArray, val o: FloatArray) {
        /** Aplica primero [this] y después [next]. */
        fun then(next: Aff): Aff {
            val nm = FloatArray(9); val no = FloatArray(3)
            for (r in 0..2) {
                for (c in 0..2) nm[r * 3 + c] = (0..2).sumOf { k -> (next.m[r * 3 + k] * m[k * 3 + c]).toDouble() }.toFloat()
                no[r] = (0..2).sumOf { k -> (next.m[r * 3 + k] * o[k]).toDouble() }.toFloat() + next.o[r]
            }
            return Aff(nm, no)
        }
    }

    private val ID = Aff(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f), floatArrayOf(0f, 0f, 0f))
    private fun gains(r: Float, g: Float, b: Float) = Aff(floatArrayOf(r, 0f, 0f, 0f, g, 0f, 0f, 0f, b), floatArrayOf(0f, 0f, 0f))

    private fun saturation(s: Float): Aff {
        val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
        return Aff(floatArrayOf(
            lr * (1 - s) + s, lg * (1 - s), lb * (1 - s),
            lr * (1 - s), lg * (1 - s) + s, lb * (1 - s),
            lr * (1 - s), lg * (1 - s), lb * (1 - s) + s,
        ), floatArrayOf(0f, 0f, 0f))
    }

    private fun build(c: ColorAdjust): Aff {
        val a = c.clamped()
        var t = ID
        val sat = if (a.filter == ColorFilter.BW) 0f else 1f + a.saturation
        if (sat != 1f) t = t.then(saturation(sat))
        var r = 1f + 0.3f * a.temperature; var g = 1f + 0.03f * a.temperature; var b = 1f - 0.3f * a.temperature
        when (a.filter) { ColorFilter.WARM -> { r *= 1.08f; b *= 0.9f }; ColorFilter.COOL -> { r *= 0.9f; b *= 1.08f }; else -> {} }
        if (r != 1f || g != 1f || b != 1f) t = t.then(gains(r, g, b))
        val k = 1f + a.contrast
        if (k != 1f) t = t.then(Aff(floatArrayOf(k, 0f, 0f, 0f, k, 0f, 0f, 0f, k), floatArrayOf(0.5f * (1 - k), 0.5f * (1 - k), 0.5f * (1 - k))))
        if (a.brightness != 0f) t = t.then(Aff(ID.m, floatArrayOf(a.brightness, a.brightness, a.brightness)))
        return t
    }

    fun matrix(c: ColorAdjust): FloatArray {
        val t = build(c)
        val out = FloatArray(20)
        for (r in 0..2) { for (k in 0..2) out[r * 5 + k] = t.m[r * 3 + k]; out[r * 5 + 4] = t.o[r] * 255f }
        out[18] = 1f // alfa intacto
        return out
    }

    /** Aplica la matriz a un color 0..255 (para pruebas). */
    fun apply(c: ColorAdjust, r: Int, g: Int, b: Int): Triple<Int, Int, Int> {
        val m = matrix(c)
        fun ch(row: Int) = (m[row * 5] * r + m[row * 5 + 1] * g + m[row * 5 + 2] * b + m[row * 5 + 4]).toInt().coerceIn(0, 255)
        return Triple(ch(0), ch(1), ch(2))
    }
}
