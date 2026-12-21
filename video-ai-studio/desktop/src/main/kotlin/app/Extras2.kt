package app

import java.io.File
import javax.sound.sampled.*

/** Aproximación (NO es detección de caras): posición horizontal (-1 izquierda .. 1 derecha) del color de piel en unos cuadros. Null si casi no hay piel. */
object Skin {
    fun isSkin(r: Int, g: Int, b: Int): Boolean = r > 95 && g > 40 && b > 20 && (maxOf(r, g, b) - minOf(r, g, b)) > 15 && kotlin.math.abs(r - g) > 15 && r > g && r > b
    fun centroid(frames: List<ByteArray>, w: Int, h: Int): Float? {
        var sx = 0.0; var n = 0
        frames.forEach { f -> for (y in 0 until h) for (x in 0 until w) { val i = (y * w + x) * 3; if (isSkin(f[i].toInt() and 0xFF, f[i + 1].toInt() and 0xFF, f[i + 2].toInt() and 0xFF)) { sx += x; n++ } } }
        if (frames.isEmpty() || n < frames.size * w * h * 0.01) return null
        return (((sx / n) / (w - 1)) * 2 - 1).toFloat().coerceIn(-1f, 1f)
    }
}

/** Grabación de voz desde el micrófono a un WAV (44,1 kHz, 16 bits, mono). */
class VoiceRecorder {
    @Volatile private var line: TargetDataLine? = null
    private var thread: Thread? = null
    var error: String? = null

    fun start(out: File): Boolean {
        val fmt = AudioFormat(44100f, 16, 1, true, false)
        return try {
            val l = AudioSystem.getTargetDataLine(fmt); l.open(fmt); l.start(); line = l
            thread = Thread { try { AudioSystem.write(AudioInputStream(l), AudioFileFormat.Type.WAVE, out) } catch (e: Exception) { error = e.message } }.apply { isDaemon = true; start() }
            true
        } catch (e: Exception) { error = e.message ?: "No hay micrófono disponible."; false }
    }

    fun stop() { line?.let { it.stop(); it.close() }; thread?.join(3000); line = null; thread = null }
}
