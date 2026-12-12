package com.primeraapp.vaistudio.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Reducción de ruido de fondo estacionario (ventilador, aire acondicionado, zumbido, siseo)
 * por sustracción espectral, en streaming y para un solo canal.
 *
 * El ruido se estima en cada banda de frecuencia como el mínimo de la potencia suavizada en
 * una ventana móvil de ~1,5 s (estadística de mínimos), así que no necesita un tramo de
 * "solo ruido". No quita voces de fondo ni ruidos que cambian rápido (golpes, música).
 *
 * @param strength 0..1. Más alto = quita más ruido pero con más riesgo de sonido "metálico".
 */
class SpectralDenoiser(sampleRate: Int, strength: Float = 0.6f) {
    private val n = if (sampleRate <= 24_000) 512 else 1024 // ~21-32 ms
    private val hop = n / 4
    private val bins = n / 2 + 1
    private val fft = Fft(n)
    private val window = FloatArray(n) { (0.5 - 0.5 * cos(2.0 * PI * it / n)).toFloat() }
    private val olaScale = 1f / 1.5f // suma de ventanas Hann con solape del 75 %

    private val over = 1f + 2.5f * strength.coerceIn(0f, 1f)      // sobre-sustracción
    private val floor = 0.35f - 0.27f * strength.coerceIn(0f, 1f) // ganancia mínima

    private val histLen = max(8, (1.5f * sampleRate / hop).toInt())
    private val hist = Array(histLen) { FloatArray(bins) { Float.MAX_VALUE } }
    private var histPos = 0
    private val smoothPow = FloatArray(bins)
    private val noise = FloatArray(bins)
    private val prevGain = FloatArray(bins) { 1f }
    private var frames = 0

    private val inBuf = FloatArray(n)
    private var inFill = n - hop // empieza con silencio para que el borde inicial quede completo
    private val outBuf = FloatArray(n)

    private val re = FloatArray(n)
    private val im = FloatArray(n)
    private val gain = FloatArray(bins)

    private var fed = 0L
    private var emitted = 0L
    private var toDrop = (n - hop).toLong()

    /** Procesa [length] muestras de [input]; devuelve las muestras ya listas (con retardo interno). */
    fun process(input: FloatArray, length: Int = input.size): FloatArray {
        val raw = FloatArray(length + n)
        var o = 0
        for (i in 0 until length) {
            inBuf[inFill++] = input[i]
            fed++
            if (inFill == n) o = emit(raw, o)
        }
        return take(raw, o)
    }

    /** Al terminar el audio: devuelve las muestras restantes. Entre todas, salen exactamente las entregadas. */
    fun finish(): FloatArray {
        val raw = FloatArray(2 * n)
        var o = 0
        for (i in 0 until n) {
            inBuf[inFill++] = 0f
            if (inFill == n) o = emit(raw, o)
        }
        return take(raw, o)
    }

    private fun take(raw: FloatArray, count: Int): FloatArray {
        var from = 0
        if (toDrop > 0) {
            val d = min(toDrop, count.toLong()).toInt()
            from = d; toDrop -= d
        }
        val avail = count - from
        val n2 = min(avail.toLong(), fed - emitted).toInt().coerceAtLeast(0)
        emitted += n2
        return raw.copyOfRange(from, from + n2)
    }

    private fun emit(out: FloatArray, start: Int): Int {
        for (i in 0 until n) { re[i] = inBuf[i] * window[i]; im[i] = 0f }
        fft.transform(re, im)

        val slot = hist[histPos]
        histPos = (histPos + 1) % histLen
        for (k in 0 until bins) {
            val p = re[k] * re[k] + im[k] * im[k]
            smoothPow[k] = if (frames == 0) p else 0.6f * smoothPow[k] + 0.4f * p
            slot[k] = smoothPow[k]
        }
        for (k in 0 until bins) {
            var m = Float.MAX_VALUE
            for (h in hist) if (h[k] < m) m = h[k]
            noise[k] = if (m == Float.MAX_VALUE) smoothPow[k] else m * 2.2f // compensa el sesgo del mínimo
        }

        for (k in 0 until bins) {
            val p = re[k] * re[k] + im[k] * im[k]
            val mag = sqrt(p)
            val sub = max(mag - over * sqrt(noise[k]), floor * mag)
            var g = if (mag > 1e-9f) sub / mag else 1f
            g = if (g < prevGain[k]) 0.6f * prevGain[k] + 0.4f * g else 0.3f * prevGain[k] + 0.7f * g
            prevGain[k] = g
            gain[k] = g
        }
        // suavizado en frecuencia para reducir el "ruido musical"
        for (k in 0 until bins) {
            val a = gain[max(0, k - 1)]; val b = gain[k]; val c = gain[min(bins - 1, k + 1)]
            val g = 0.25f * a + 0.5f * b + 0.25f * c
            re[k] *= g; im[k] *= g
            if (k in 1 until n / 2) { re[n - k] = re[k]; im[n - k] = -im[k] }
        }
        fft.transform(re, im, inverse = true)

        for (i in 0 until n) outBuf[i] += re[i] * window[i] * olaScale
        // salen las primeras `hop` muestras ya completas
        var o = start
        for (i in 0 until hop) out[o++] = outBuf[i]
        System.arraycopy(outBuf, hop, outBuf, 0, n - hop)
        java.util.Arrays.fill(outBuf, n - hop, n, 0f)
        System.arraycopy(inBuf, hop, inBuf, 0, n - hop)
        inFill = n - hop
        frames++
        return o
    }
}
