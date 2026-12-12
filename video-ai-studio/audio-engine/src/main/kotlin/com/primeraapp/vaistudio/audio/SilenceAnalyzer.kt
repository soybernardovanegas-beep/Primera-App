package com.primeraapp.vaistudio.audio

import android.content.Context
import android.net.Uri
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/** Mide el nivel de un archivo en ventanas de [WINDOW_MS] ms, decodificando por bloques (sin cargarlo entero). */
object SilenceAnalyzer {
    const val WINDOW_MS = 20

    /** Devuelve dBFS por ventana, desde el inicio del archivo. */
    fun levels(
        context: Context,
        uri: Uri,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit = {},
    ): FloatArray {
        val out = ArrayList<Float>(4096)
        var framesPerWindow = 0
        var channels = 1
        var sumSq = 0.0
        var count = 0
        PcmDecoder.decode(
            context, uri, isCancelled, onProgress,
            onFormat = { f -> channels = f.channels; framesPerWindow = max(1, f.sampleRate * WINDOW_MS / 1000) },
            onChunk = { pcm, n ->
                var i = 0
                while (i + channels <= n) {
                    var mono = 0f
                    for (c in 0 until channels) mono += pcm[i + c] / 32768f
                    mono /= channels
                    sumSq += mono.toDouble() * mono
                    if (++count == framesPerWindow) {
                        out.add((20 * log10(max(sqrt(sumSq / count), 1e-6))).toFloat())
                        sumSq = 0.0; count = 0
                    }
                    i += channels
                }
            },
        )
        return out.toFloatArray()
    }

    /** Recorta los niveles al tramo [startMs, endMs) del archivo. */
    fun slice(levels: FloatArray, startMs: Long, endMs: Long): FloatArray {
        val a = (startMs / WINDOW_MS).toInt().coerceIn(0, levels.size)
        val b = (endMs / WINDOW_MS).toInt().coerceIn(a, levels.size)
        return levels.copyOfRange(a, b)
    }
}
