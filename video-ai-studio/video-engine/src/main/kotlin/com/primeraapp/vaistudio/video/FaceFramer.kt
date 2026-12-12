package com.primeraapp.vaistudio.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.media.FaceDetector
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.primeraapp.vaistudio.core.ReframeMath

/**
 * Busca dónde está la persona en un video horizontal para reencuadrarlo a vertical. Usa el detector de caras que trae Android
 * (solo caras de frente; no sigue movimientos) y, si no encuentra caras, el centro del movimiento. Devuelve la posición horizontal
 * mediana en -1..1 (izquierda..derecha) o null si no hay base para decidir.
 */
object FaceFramer {
    private const val W = 320

    data class Result(val x: Float, val byFaces: Boolean, val framesWithFace: Int, val frames: Int, val aspect: Float)

    fun analyze(context: Context, uri: Uri, startMs: Long, endMs: Long, cancelled: () -> Boolean = { false }, progress: (Float) -> Unit = {}): Result? {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            val vw = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloatOrNull() ?: return null
            val vh = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloatOrNull() ?: return null
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val aspect = if (rot % 180 != 0) vh / vw else vw / vh
            val h = (W / aspect).toInt().coerceAtLeast(2).let { it - it % 2 }
            val span = endMs - startMs
            val step = maxOf(1_500L, span / 30)
            val faces = ArrayList<Float>(); val motion = ArrayList<Float>()
            var prev: IntArray? = null
            var t = startMs; var n = 0; val total = (span / step).toInt().coerceAtLeast(1)
            while (t < endMs) {
                if (cancelled()) throw kotlinx.coroutines.CancellationException("cancelado")
                val bmp = r.getScaledFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST, W, h)
                if (bmp != null) {
                    val b565 = bmp.copy(Bitmap.Config.RGB_565, false)
                    findFace(b565)?.let { faces += (it / b565.width) * 2f - 1f }
                    // centro del movimiento entre cuadros seguidos (luminancia en una malla de 32 columnas)
                    val px = IntArray(b565.width * b565.height)
                    bmp.copy(Bitmap.Config.ARGB_8888, false).also { it.getPixels(px, 0, b565.width, 0, 0, b565.width, b565.height); it.recycle() }
                    val lum = IntArray(px.size) { i -> ((px[i] shr 16 and 255) * 3 + (px[i] shr 8 and 255) * 6 + (px[i] and 255)) / 10 }
                    prev?.takeIf { it.size == lum.size }?.let { pl ->
                        var sum = 0.0; var wsum = 0.0
                        for (i in lum.indices) { val d = kotlin.math.abs(lum[i] - pl[i]); if (d > 25) { sum += d.toDouble() * (i % b565.width); wsum += d } }
                        if (wsum > 200) motion += ((sum / wsum) / b565.width * 2 - 1).toFloat()
                    }
                    prev = lum
                    b565.recycle(); bmp.recycle()
                }
                t += step; n++; progress((n.toFloat() / total).coerceAtMost(1f))
            }
            val x = ReframeMath.decide(faces, motion) ?: return null
            return Result(x, faces.size >= 3, faces.size, n, aspect)
        } finally { r.release() }
    }

    /** Posición x (en píxeles) de la cara más grande, o null. */
    private fun findFace(b: Bitmap): Float? {
        if (b.width % 2 != 0) return null
        val det = FaceDetector(b.width, b.height, 3)
        val found = arrayOfNulls<FaceDetector.Face>(3)
        val n = det.findFaces(b, found)
        var best: FaceDetector.Face? = null
        for (i in 0 until n) { val f = found[i] ?: continue; if (f.confidence() >= 0.4f && (best == null || f.eyesDistance() > best.eyesDistance())) best = f }
        val p = PointF(); best?.getMidPoint(p) ?: return null
        return p.x
    }
}
