package com.primeraapp.vaistudio.core

import java.util.UUID

/** Canción de la biblioteca del usuario. [fileName] es el archivo dentro de la carpeta de la biblioteca; [tags] = estilos que puso el usuario. */
data class MusicTrack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val fileName: String,
    val durationMs: Long,
    val tags: List<String> = emptyList(),
    val hookMs: Long = 0,   // dónde arranca con fuerza la canción (para saltar la intro); se calcula al importar
)

object MusicMoods {
    val ALL = listOf("energética", "tranquila", "motivadora", "divertida", "dramática", "inspiradora", "tecnológica", "emotiva")
}

object MusicPicker {
    /**
     * Elección SIN IA: reparte las canciones en orden para que los reels no repitan música mientras alcancen,
     * prefiriendo canciones que duren al menos lo que dura el reel. [reelMs] = duración de cada reel.
     */
    fun inOrder(tracks: List<MusicTrack>, reelMs: List<Long>): List<MusicTrack?> {
        if (tracks.isEmpty()) return reelMs.map { null }
        val used = mutableSetOf<String>()
        return reelMs.mapIndexed { i, need ->
            val fresh = tracks.filter { it.id !in used }.ifEmpty { used.clear(); tracks }
            val pick = fresh.firstOrNull { it.durationMs >= need } ?: fresh.maxByOrNull { it.durationMs } ?: tracks[i % tracks.size]
            used += pick.id
            pick
        }
    }

    /**
     * Dónde empieza a sonar "de verdad" una canción: el primer instante en que el volumen (media de 1 s) llega a un nivel
     * cercano al de lo más fuerte (percentil 90 menos 6 dB). Solo salta intros claras: máximo 30 s y nunca deja menos de
     * [neededMs] de canción. Devuelve 0 si no hay intro o no se puede decidir. [levelsDb] = dBFS por ventana de [windowMs].
     */
    fun hookStartMs(levelsDb: FloatArray, windowMs: Int, durationMs: Long, neededMs: Long): Long {
        if (levelsDb.size < 10 || windowMs <= 0) return 0
        val sorted = levelsDb.filter { it > -80f }.sorted()
        if (sorted.size < 10) return 0
        val loud = sorted[(sorted.size * 0.9).toInt().coerceAtMost(sorted.size - 1)]
        val thr = loud - 6f
        val w = (1000 / windowMs).coerceAtLeast(1)
        var sum = 0f
        for (i in levelsDb.indices) {
            sum += levelsDb[i]
            if (i >= w) sum -= levelsDb[i - w]
            if (i >= w - 1 && sum / w >= thr) {
                val start = ((i - w + 1) * windowMs - 300L).coerceAtLeast(0)
                return if (start < 2_500 || start > 30_000 || durationMs - start < neededMs) 0 else start
            }
        }
        return 0
    }
}

/** Muletillas: subtítulos que son solo relleno ("eh", "mmm", "este", "o sea"...). Solo se detectan frases completas, no palabras sueltas dentro de una frase. */
object Fillers {
    private val WORDS = setOf("eh", "ehh", "ehm", "em", "emm", "mm", "mmm", "mhm", "hmm", "hm", "ah", "ahh", "uh", "uhh", "um", "umm", "este", "esto", "pues", "bueno", "o", "sea", "osea", "entonces", "verdad", "no", "sí", "si", "ok", "okay")
    private val CORE = setOf("eh", "ehh", "ehm", "em", "emm", "mm", "mmm", "mhm", "hmm", "hm", "ah", "ahh", "uh", "uhh", "um", "umm", "este", "osea", "sea")

    fun isFiller(text: String): Boolean {
        val words = text.lowercase().replace(Regex("[^\\p{L}\\s]"), " ").split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > 4) return false
        return words.all { it in WORDS } && words.any { it in CORE }
    }

    /** Rangos (ms de la línea de tiempo, fin inclusive) de los subtítulos que son solo relleno. */
    fun ranges(cues: List<SubtitleCue>): List<LongRange> = cues.filter { isFiller(it.text) }.map { it.startMs..(it.endMs - 1) }
}

/** Reencuadre horizontal a vertical: matemática compartida por la vista previa y la exportación. */
object ReframeMath {
    /** Fracción del ancho del video que se ve al ajustar a [dstAspect] (ancho/alto) un video de [srcAspect]; 1 = se ve todo. */
    fun visibleFraction(srcAspect: Float, dstAspect: Float): Float = if (srcAspect <= dstAspect || srcAspect <= 0f) 1f else (dstAspect / srcAspect).coerceIn(0.05f, 1f)

    /** Desplazamiento (coordenadas -1..1 del video original) que lleva a [x] al centro del encuadre sin mostrar bordes vacíos. */
    fun shiftNdc(x: Float, srcAspect: Float, dstAspect: Float): Float {
        val room = 1f - visibleFraction(srcAspect, dstAspect)
        return (-x).coerceIn(-room, room)
    }

    /** Une lo que encontró el detector de caras (x en -1..1) y, si no alcanza, el movimiento. Mediana: ignora cuadros raros. Null = no hay base para decidir. */
    fun decide(faceX: List<Float>, motionX: List<Float>, minFaceFrames: Int = 3, minMotionFrames: Int = 5): Float? {
        fun median(l: List<Float>) = l.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }
        return when {
            faceX.size >= minFaceFrames -> median(faceX)
            motionX.size >= minMotionFrames -> median(motionX)
            else -> null
        }
    }
}
