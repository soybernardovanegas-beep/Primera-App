package com.primeraapp.vaistudio.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Corrección para estabilizar un clip. [dx] y [dy] están en coordenadas -1..1 de la imagen (lo que hay que desplazarla)
 * y se miden cada [stepMs] a partir de [firstMs] (tiempo de la FUENTE, para que siga valiendo si el clip se divide o recorta).
 * [zoom] es el acercamiento que esconde los bordes que deja el desplazamiento.
 */
data class StabTrack(val firstMs: Long, val stepMs: Long, val dx: FloatArray, val dy: FloatArray, val zoom: Float) {
    /** Corrección en [sourceMs], interpolada entre muestras (0,0 fuera del tramo analizado). */
    fun at(sourceMs: Long): Pair<Float, Float> {
        if (dx.isEmpty() || sourceMs < firstMs) return 0f to 0f
        val f = (sourceMs - firstMs).toDouble() / stepMs
        val i = f.toInt()
        if (i >= dx.size - 1) return if (i >= dx.size) 0f to 0f else dx[dx.size - 1] to dy[dy.size - 1]
        val t = (f - i).toFloat()
        return (dx[i] + (dx[i + 1] - dx[i]) * t) to (dy[i] + (dy[i + 1] - dy[i]) * t)
    }
    override fun equals(other: Any?) = other is StabTrack && firstMs == other.firstMs && stepMs == other.stepMs && zoom == other.zoom && dx.contentEquals(other.dx) && dy.contentEquals(other.dy)
    override fun hashCode() = 31 * (31 * firstMs.hashCode() + stepMs.hashCode()) + dx.contentHashCode()
}

/**
 * Estabilización ligera por análisis de movimiento global entre fotogramas consecutivos (traslación, no rotación ni
 * perspectiva). Quita temblor lento de mano; no corrige vibración rápida (se analiza a ~10 cuadros/s) ni rolling shutter.
 */
object Stabilizer {
    /**
     * Desplazamiento (en píxeles, con subpíxel) del contenido de [a] a [b]: b(p + s) ≈ a(p). Busca en ±[radius] px
     * comparando (diferencia cuadrática: su mínimo es casi una parábola, lo que permite afinar a subpíxel) siempre la misma zona interior (para que las distintas pruebas sean comparables).
     */
    fun motion(a: FloatArray, b: FloatArray, w: Int, h: Int, radius: Int): Pair<Float, Float> {
        val r = radius
        require(w > 2 * r + 2 && h > 2 * r + 2) { "Imagen demasiado chica" }
        fun sad(sx: Int, sy: Int): Float {
            var sum = 0f
            for (y in r until h - r) for (x in r until w - r) { val d = b[(y + sy) * w + x + sx] - a[y * w + x]; sum += d * d }
            return sum / ((w - 2 * r) * (h - 2 * r))
        }
        val cost = Array(2 * r + 1) { j -> FloatArray(2 * r + 1) { i -> sad(i - r, j - r) } }
        var bi = r; var bj = r; var best = cost[bj][bi]
        for (j in 0..2 * r) for (i in 0..2 * r) if (cost[j][i] < best - 1e-9f) { best = cost[j][i]; bi = i; bj = j }
        // Afinado subpíxel: se ajusta un paraboloide a los 9 vecinos del mínimo (en 2D, porque x e y se influyen entre sí).
        var fx = 0f; var fy = 0f
        if (bi in 1 until 2 * r && bj in 1 until 2 * r) {
            val z = { j: Int, i: Int -> cost[bj + j][bi + i] }
            val gx = (z(0, 1) - z(0, -1)) / 2f; val gy = (z(1, 0) - z(-1, 0)) / 2f
            val hxx = z(0, 1) - 2 * z(0, 0) + z(0, -1); val hyy = z(1, 0) - 2 * z(0, 0) + z(-1, 0)
            val hxy = (z(1, 1) - z(1, -1) - z(-1, 1) + z(-1, -1)) / 4f
            val det = hxx * hyy - hxy * hxy
            if (hxx > 1e-9f && det > 1e-12f) { fx = ((-gx * hyy + gy * hxy) / det).coerceIn(-0.75f, 0.75f); fy = ((-gy * hxx + gx * hxy) / det).coerceIn(-0.75f, 0.75f) }
        }
        return (bi - r + fx) to (bj - r + fy)
    }

    /** Ruta acumulada de la cámara (px, respecto al primer cuadro). */
    fun path(frames: List<FloatArray>, w: Int, h: Int, radius: Int = 6): Pair<FloatArray, FloatArray> {
        val px = FloatArray(frames.size); val py = FloatArray(frames.size)
        for (i in 1 until frames.size) {
            val (sx, sy) = motion(frames[i - 1], frames[i], w, h, radius)
            px[i] = px[i - 1] + sx; py[i] = py[i - 1] + sy
        }
        return px to py
    }

    private fun smooth(v: FloatArray, half: Int) = FloatArray(v.size) { i ->
        val a = max(0, i - half); val b = min(v.lastIndex, i + half)
        var s = 0f; for (k in a..b) s += v[k]; s / (b - a + 1)
    }

    /**
     * Arma la corrección: la ruta suavizada (ventana de ±[smoothMs]) menos la real, limitada al margen que da el zoom.
     * Devuelve null si no hay suficientes cuadros.
     */
    fun plan(frames: List<FloatArray>, w: Int, h: Int, firstMs: Long, stepMs: Long, smoothMs: Long = 800, maxZoom: Float = 1.15f): StabTrack? {
        if (frames.size < 5) return null
        val (px, py) = path(frames, w, h)
        val half = max(1, (smoothMs / stepMs).toInt())
        val sx = smooth(px, half); val sy = smooth(py, half)
        // Corrección en px: mover el contenido de P a S. En coordenadas -1..1: x = 2/w · px, y = -2/h · px (el eje y de la imagen va hacia abajo).
        val cx = FloatArray(frames.size) { (sx[it] - px[it]) * 2f / w }
        val cy = FloatArray(frames.size) { -(sy[it] - py[it]) * 2f / h }
        val needed = max(cx.maxOf { abs(it) }, cy.maxOf { abs(it) })
        val zoom = (1f + needed * 1.05f).coerceIn(1.04f, maxZoom)
        val limit = zoom - 1f
        return StabTrack(firstMs, stepMs, FloatArray(cx.size) { cx[it].coerceIn(-limit, limit) }, FloatArray(cy.size) { cy[it].coerceIn(-limit, limit) }, zoom)
    }

    /** Cuánto bajó la agitación (energía de las diferencias entre cuadros) al pasar de la ruta real a la suavizada: 0..1. */
    fun jitterReduction(frames: List<FloatArray>, w: Int, h: Int, smoothMs: Long = 800, stepMs: Long = 100): Float {
        val (px, py) = path(frames, w, h)
        val half = max(1, (smoothMs / stepMs).toInt())
        fun energy(x: FloatArray, y: FloatArray): Double { var e = 0.0; for (i in 1 until x.size) e += (x[i] - x[i - 1]).let { it * it } + (y[i] - y[i - 1]).let { it * it }; return e }
        val before = energy(px, py)
        return if (before <= 1e-9) 0f else (1.0 - energy(smooth(px, half), smooth(py, half)) / before).toFloat().coerceIn(0f, 1f)
    }
}
