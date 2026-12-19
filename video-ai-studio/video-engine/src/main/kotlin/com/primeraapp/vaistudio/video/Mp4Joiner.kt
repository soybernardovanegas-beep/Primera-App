package com.primeraapp.vaistudio.video

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Une varios MP4 hechos con la MISMA configuración (las partes de una exportación) sin recodificar: copia las muestras de video y audio
 * en orden, sumando a cada parte su desplazamiento ([offsetsUs], en microsegundos, = duración acumulada de las partes anteriores en la línea de tiempo).
 */
object Mp4Joiner {
    private fun kindOf(f: MediaFormat): String? = f.getString(MediaFormat.KEY_MIME)?.let { if (it.startsWith("video/")) "video" else if (it.startsWith("audio/")) "audio" else null }

    fun join(parts: List<File>, offsetsUs: List<Long>, out: File, isCancelled: () -> Boolean, onProgress: (Float) -> Unit) {
        require(parts.isNotEmpty() && parts.size == offsetsUs.size)
        out.delete()
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var started = false
        try {
            val track = HashMap<String, Int>()
            MediaExtractor().also { ex ->
                try {
                    ex.setDataSource(parts[0].absolutePath)
                    for (i in 0 until ex.trackCount) { val f = ex.getTrackFormat(i); val k = kindOf(f) ?: continue; if (k !in track) track[k] = muxer.addTrack(f) }
                } finally { ex.release() }
            }
            check(track.isNotEmpty()) { "Las partes no tienen video ni audio." }
            muxer.start(); started = true
            val buf = ByteBuffer.allocateDirect(8 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            val lastPts = HashMap<Int, Long>()
            for ((pi, p) in parts.withIndex()) {
                val ex = MediaExtractor()
                try {
                    ex.setDataSource(p.absolutePath)
                    val kinds = HashMap<Int, String>()
                    for (i in 0 until ex.trackCount) { val k = kindOf(ex.getTrackFormat(i)) ?: continue; if (k in track) { ex.selectTrack(i); kinds[i] = k } }
                    while (true) {
                        if (isCancelled()) throw java.util.concurrent.CancellationException("Cancelado")
                        val ti = ex.sampleTrackIndex
                        if (ti < 0) break
                        val kind = kinds[ti]
                        if (kind != null) {
                            buf.clear()
                            val size = ex.readSampleData(buf, 0)
                            if (size < 0) break
                            val mt = track.getValue(kind)
                            var pts = ex.sampleTime + offsetsUs[pi]
                            // el audio no puede retroceder en el tiempo (el relleno del codificador puede solapar unos milisegundos con la parte anterior)
                            if (kind == "audio") { val lp = lastPts[mt]; if (lp != null && pts <= lp) pts = lp + 1; lastPts[mt] = pts }
                            info.set(0, size, pts, ex.sampleFlags)
                            muxer.writeSampleData(mt, buf, info)
                        }
                        ex.advance()
                    }
                } finally { ex.release() }
                onProgress((pi + 1f) / parts.size)
            }
        } finally {
            if (started) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }
}
