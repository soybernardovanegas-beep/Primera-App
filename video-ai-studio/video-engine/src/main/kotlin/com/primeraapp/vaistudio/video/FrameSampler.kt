package com.primeraapp.vaistudio.video

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.primeraapp.vaistudio.core.FrameSample

/** Toma miniaturas (32x18) de un video para analizarlas en el teléfono. Lento: ~décimas de segundo por muestra. */
object FrameSampler {
    const val W = 32
    const val H = 18
    const val MIN_STEP_MS = 500L

    fun stepFor(spanMs: Long, maxSamples: Int) = maxOf(MIN_STEP_MS, spanMs / maxSamples)

    fun sample(
        context: Context, uri: Uri, startMs: Long, endMs: Long, maxSamples: Int = 120,
        cancelled: () -> Boolean = { false }, progress: (Float) -> Unit = {},
    ): List<FrameSample> {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            val step = stepFor(endMs - startMs, maxSamples)
            val out = ArrayList<FrameSample>()
            val total = ((endMs - startMs) / step).toInt().coerceAtLeast(1)
            var t = startMs; var n = 0
            val px = IntArray(W * H)
            while (t < endMs) {
                if (cancelled()) throw kotlinx.coroutines.CancellationException("cancelado")
                val bmp: Bitmap? = r.getScaledFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST, W, H)
                if (bmp != null) {
                    val b = if (bmp.width == W && bmp.height == H) bmp else Bitmap.createScaledBitmap(bmp, W, H, true)
                    b.getPixels(px, 0, W, 0, 0, W, H)
                    out += FrameSample(t, FloatArray(W * H) { i ->
                        val p = px[i]; (0.299f * ((p shr 16) and 255) + 0.587f * ((p shr 8) and 255) + 0.114f * (p and 255)) / 255f
                    })
                    if (b !== bmp) b.recycle(); bmp.recycle()
                }
                t += step; n++
                progress((n.toFloat() / total).coerceAtMost(1f))
            }
            return out
        } finally { r.release() }
    }
}
