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
    val energy: Float = -1f, // 0 = muy tranquila … 1 = muy intensa; -1 = aún sin analizar
    val bpm: Int = 0,        // pulsos por minuto aproximados; 0 = no se pudo decidir
    val loudDb: Float = 0f,  // volumen medio de la canción (dBFS, negativo); 0 = sin analizar
) {
    /** Falta escucharla. -1 = nunca analizada; -2 = ya se intentó y no se pudo (no se vuelve a intentar). */
    val needsAnalysis: Boolean get() = energy > -1.5f && energy < 0f
    val energyLabel: String get() = when { energy < 0f -> "sin analizar"; energy >= 0.62f -> "alta"; energy >= 0.35f -> "media"; else -> "baja" }
}

/** Lo que se mide de una canción escuchándola (en el teléfono, sin enviarla a ningún lado). */
data class MusicProfile(val energy: Float, val bpm: Int, val loudDb: Float)

object MusicFeatures {
    /**
     * Perfil aproximado a partir del volumen por ventanas ([levelsDb] en dBFS cada [windowMs] ms).
     * energía = volumen medio (60 %) + cuánto "golpea" (subidas bruscas, 40 %); bpm = repetición de los golpes (70–160).
     * Son estimaciones para ayudar a elegir, no medidas de estudio.
     */
    fun analyze(levelsDb: FloatArray, windowMs: Int): MusicProfile {
        val v = levelsDb.filter { it > -60f }
        if (levelsDb.size < 50 || v.size < 25 || windowMs <= 0) return MusicProfile(-1f, 0, 0f)
        val loud = v.average().toFloat()
        val onset = FloatArray(levelsDb.size) { i -> if (i == 0) 0f else maxOf(0f, levelsDb[i] - levelsDb[i - 1]) }
        val flux = onset.average().toFloat()
        val energy = (0.6f * ((loud + 30f) / 18f).coerceIn(0f, 1f) + 0.4f * (flux / 1.2f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
        return MusicProfile(energy, bpmOf(onset, windowMs), loud)
    }

    private fun bpmOf(onset: FloatArray, windowMs: Int): Int {
        val n = onset.size
        val mean = onset.average().toFloat()
        val x = FloatArray(n) { onset[it] - mean }
        val minLag = (60_000.0 / 180 / windowMs).toInt().coerceAtLeast(2)
        val maxLag = (60_000.0 / 60 / windowMs).toInt().coerceAtMost(n / 3)
        if (maxLag <= minLag) return 0
        var best = 0; var bestScore = 0f; var sum = 0f; var count = 0
        val r = FloatArray(maxLag + 1)
        for (lag in minLag..maxLag) {
            var acc = 0f
            for (i in lag until n) acc += x[i] * x[i - lag]
            r[lag] = acc / (n - lag)
            sum += r[lag]; count++
            if (r[lag] > bestScore) { bestScore = r[lag]; best = lag }
        }
        if (best == 0 || bestScore <= 0f || bestScore < (sum / count) * 1.4f) return 0
        var bpm = 60_000.0 / (best * windowMs)
        while (bpm < 70) bpm *= 2
        while (bpm > 160) bpm /= 2
        return Math.round(bpm).toInt()
    }

    /** Estilos sugeridos (de [MusicMoods.ALL]) según energía y ritmo, para canciones que el usuario aún no etiquetó. */
    fun suggestMoods(p: MusicProfile): List<String> = when {
        p.energy < 0f -> emptyList()
        p.energy >= 0.62f -> if (p.bpm >= 118) listOf("energética", "motivadora") else listOf("motivadora", "dramática")
        p.energy >= 0.35f -> if (p.bpm >= 100) listOf("inspiradora", "tecnológica") else listOf("inspiradora")
        else -> listOf("tranquila", "emotiva")
    }

    /** Volumen para que todas las canciones queden parejas bajo la voz: las muy fuertes bajan y las suaves suben (entre 0,55× y 1,6× de [base]). */
    fun volumeFor(m: MusicTrack, base: Float): Float {
        if (m.loudDb >= -1f) return base
        val factor = Math.pow(10.0, ((-18f - m.loudDb) / 20f).toDouble()).toFloat().coerceIn(0.55f, 1.6f)
        return (base * factor).coerceAtMost(0.6f)
    }
}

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

/**
 * Música de entrada y de salida de un podcast largo. La intro suena sola al principio (sin bajar con la voz) y se va;
 * la salida acompaña el final y, como baja con la voz, sube cuando el locutor calla. Ambas entran y salen suave al exportar.
 */
object PodcastMusic {
    const val INTRO_MS = 8_000L
    const val OUTRO_MS = 20_000L
    const val MIN_TOTAL_MS = 45_000L   // más corto que esto, intro y salida se pisarían
    const val INTRO_PREFIX = "Intro · "
    const val OUTRO_PREFIX = "Salida · "
    const val INTRO_VOLUME = 0.22f   // antes 0,35: la entrada sonaba demasiado fuerte
    const val OUTRO_VOLUME = 0.28f

    /** Desde dónde sonar: salta la intro de la canción solo si queda canción suficiente para [lenMs]. */
    fun trimFor(m: MusicTrack, lenMs: Long): Long = if (m.hookMs > 0 && m.durationMs - m.hookMs >= lenMs) m.hookMs else 0L

    /**
     * Pone (o reemplaza) la música de intro y de salida. [introUri]/[outroUri] son los archivos de audio ya copiados al proyecto.
     * Devuelve la línea de tiempo igual si es demasiado corta para llevar ambas. Activa «bajar música con la voz».
     */
    fun apply(t: Timeline, intro: Pair<MusicTrack, String>?, outro: Pair<MusicTrack, String>?): Timeline {
        val total = t.totalMs
        if (total < MIN_TOTAL_MS || (intro == null && outro == null)) return t
        val kept = t.tracks.filterNot { it.name.startsWith(INTRO_PREFIX) || it.name.startsWith(OUTRO_PREFIX) }
        val added = mutableListOf<AudioTrack>()
        intro?.let { (m, uri) ->
            val trim = trimFor(m, INTRO_MS)
            val len = minOf(INTRO_MS, m.durationMs - trim)
            if (len > 1_000) added += AudioTrack(kind = TrackKind.MUSIC, uri = uri, name = INTRO_PREFIX + m.name, durationMs = len,
                startMs = 0, volume = MusicFeatures.volumeFor(m, INTRO_VOLUME).coerceAtMost(0.32f), trimStartMs = trim, duck = false,
                fadeInMs = 2500, fadeOutMs = 4500)   // entra poco a poco y se apaga durante la segunda mitad
        }
        outro?.let { (m, uri) ->
            val trim = trimFor(m, OUTRO_MS)
            val len = minOf(OUTRO_MS, m.durationMs - trim)
            if (len > 1_000) added += AudioTrack(kind = TrackKind.MUSIC, uri = uri, name = OUTRO_PREFIX + m.name, durationMs = len,
                startMs = total - len, volume = MusicFeatures.volumeFor(m, OUTRO_VOLUME).coerceAtMost(0.4f), trimStartMs = trim, duck = true,
                fadeInMs = 3000, fadeOutMs = 8000)
        }
        return t.copy(tracks = kept + added, duckMusic = true)
    }

    /** Texto que se dice en los primeros / últimos [windowMs] (para que la IA elija el tono), acotado a [maxChars]. */
    fun spokenAtStart(t: Timeline, windowMs: Long = 90_000, maxChars: Int = 500) =
        t.subtitles.filter { it.startMs < windowMs }.joinToString(" ") { it.text }.take(maxChars)
    fun spokenAtEnd(t: Timeline, windowMs: Long = 90_000, maxChars: Int = 500) =
        t.subtitles.filter { it.endMs > t.totalMs - windowMs }.joinToString(" ") { it.text }.takeLast(maxChars)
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
