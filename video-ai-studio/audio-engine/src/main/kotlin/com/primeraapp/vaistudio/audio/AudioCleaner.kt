package com.primeraapp.vaistudio.audio

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Limpieza de audio local (sin subir nada a internet):
 * 1. quita retumbo (paso-alto 80 Hz)
 * 2. reduce ruido de fondo estacionario (sustracción espectral)
 * 3. nivela el volumen de la voz (≈ -20 dBFS) con limitador suave
 * Entrega un WAV 16-bit. Con denoise=false, highPass=false y normalize=false solo convierte a WAV.
 */
object AudioCleaner {
    data class Options(
        val denoise: Boolean = true,
        val strength: Float = 0.6f,
        val highPass: Boolean = true,
        val normalize: Boolean = true,
    )

    data class Report(val sampleRate: Int, val channels: Int, val durationMs: Long, val gainDb: Float)

    class Cancelled : Exception("Cancelado")

    fun clean(
        context: Context,
        input: Uri,
        output: File,
        options: Options = Options(),
        tempDir: File = context.cacheDir,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit = {},
    ): Report {
        val raw = File.createTempFile("clean_", ".pcm", tempDir)
        try {
            var sr = 0
            var ch = 0
            var hp: List<HighPass> = emptyList()
            var dn: List<SpectralDenoiser> = emptyList()
            var frames = 0L
            var activeSq = 0.0
            var activeN = 0L

            BufferedOutputStream(raw.outputStream(), 1 shl 16).use { out ->
                fun writeFrames(perCh: List<FloatArray>) {
                    val n = perCh[0].size
                    if (n == 0) return
                    val bb = ByteBuffer.allocate(n * ch * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (i in 0 until n) for (c in 0 until ch) {
                        val v = perCh[c][i]
                        if (abs(v) > 0.01f) { activeSq += v.toDouble() * v; activeN++ }
                        bb.putShort((v.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                    }
                    out.write(bb.array())
                    frames += n
                }

                PcmDecoder.decode(
                    context, input,
                    isCancelled = isCancelled,
                    onProgress = { onProgress(it * 0.7f) },
                    onFormat = { f ->
                        sr = f.sampleRate; ch = f.channels
                        hp = List(ch) { HighPass(sr) }
                        dn = List(ch) { SpectralDenoiser(sr, options.strength) }
                    },
                    onChunk = { pcm, count ->
                        val n = count / ch
                        val perCh = List(ch) { c ->
                            val a = FloatArray(n)
                            for (i in 0 until n) a[i] = pcm[i * ch + c] / 32768f
                            if (options.highPass) hp[c].process(a)
                            if (options.denoise) dn[c].process(a) else a
                        }
                        // cada canal devuelve la misma cantidad; se escribe lo que haya
                        writeFrames(perCh)
                    },
                )
                if (isCancelled()) throw Cancelled()
                if (ch == 0) throw PcmDecoder.NoAudioException()
                if (options.denoise) writeFrames(List(ch) { dn[it].finish() })
            }

            val gainDb: Float
            val gain: Float
            if (options.normalize && activeN > 0) {
                val cur = Dsp.activeRmsDb(activeSq, activeN)
                gain = Dsp.gainFor(cur)
                gainDb = 20f * kotlin.math.log10(gain)
            } else { gain = 1f; gainDb = 0f }

            val dataBytes = frames * ch * 2
            RandomAccessFile(output, "rw").use { it.setLength(0) }
            BufferedOutputStream(output.outputStream(), 1 shl 16).use { out ->
                out.write(Wav.header(sr, ch, dataBytes))
                BufferedInputStream(raw.inputStream(), 1 shl 16).use { inp ->
                    val buf = ByteArray(1 shl 16)
                    var done = 0L
                    while (true) {
                        if (isCancelled()) throw Cancelled()
                        val r = inp.read(buf)
                        if (r <= 0) break
                        val bb = ByteBuffer.wrap(buf, 0, r).order(ByteOrder.LITTLE_ENDIAN)
                        val o = ByteBuffer.allocate(r).order(ByteOrder.LITTLE_ENDIAN)
                        while (bb.remaining() >= 2) {
                            val v = Dsp.softLimit(bb.short / 32768f * gain)
                            o.putShort((v * 32767f).toInt().toShort())
                        }
                        out.write(o.array(), 0, o.position())
                        done += r
                        onProgress(0.7f + 0.3f * (done.toFloat() / dataBytes).coerceIn(0f, 1f))
                    }
                }
            }
            onProgress(1f)
            return Report(sr, ch, frames * 1000 / sr, gainDb)
        } catch (e: Throwable) {
            output.delete()
            throw e
        } finally {
            raw.delete()
        }
    }
}
