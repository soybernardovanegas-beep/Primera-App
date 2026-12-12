package com.primeraapp.vaistudio.core

import kotlin.math.abs

/** Una muestra de imagen: tiempo (ms de la FUENTE) y luminancia 0..1 de una miniatura (p. ej. 32x18). */
class FrameSample(val timeMs: Long, val luma: FloatArray)

/**
 * Edición automática SIN IA en la nube: todo sale de números de la imagen y el audio, en el teléfono.
 * Son heurísticas (cambios de imagen, movimiento, volumen), no entienden el contenido.
 */
object AutoEdit {
    /** Diferencia media (0..1) entre muestras consecutivas. Tamaño n-1. */
    fun diffs(s: List<FrameSample>): FloatArray = FloatArray(maxOf(0, s.size - 1)) { i ->
        val a = s[i].luma; val b = s[i + 1].luma
        val n = minOf(a.size, b.size)
        if (n == 0) 0f else { var sum = 0f; for (k in 0 until n) sum += abs(a[k] - b[k]); sum / n }
    }

    private fun median(v: FloatArray): Float = if (v.isEmpty()) 0f else v.sorted().let { it[it.size / 2] }

    /**
     * Cortes de escena (ms de la fuente): saltos de la diferencia claramente por encima de lo normal del clip
     * (mediana + k·MAD) y de un mínimo absoluto. Evita escenas más cortas que [minSceneMs].
     */
    fun sceneCuts(s: List<FrameSample>, startMs: Long, endMs: Long, minSceneMs: Long = 1500, minAbs: Float = 0.10f, k: Float = 4f): List<Long> {
        val d = diffs(s)
        if (d.isEmpty()) return emptyList()
        val med = median(d)
        val mad = median(FloatArray(d.size) { abs(d[it] - med) })
        val thr = maxOf(minAbs, med + k * 1.4826f * mad)
        val cuts = mutableListOf<Long>()
        var last = startMs
        for (i in d.indices) {
            if (d[i] < thr) continue
            // solo el máximo local, para no cortar dos veces el mismo salto
            if ((i > 0 && d[i - 1] > d[i]) || (i < d.lastIndex && d[i + 1] > d[i])) continue
            val t = (s[i].timeMs + s[i + 1].timeMs) / 2
            if (t - last >= minSceneMs && endMs - t >= minSceneMs) { cuts += t; last = t }
        }
        return cuts
    }

    /** Pasa cortes (fuente, por clip) a posiciones globales de la línea de tiempo, de la última a la primera. */
    fun cutsToTimeline(t: Timeline, cutsByClip: Map<String, List<Long>>): List<Long> {
        val out = mutableListOf<Long>()
        t.clips.forEachIndexed { i, c ->
            cutsByClip[c.id]?.forEach { src ->
                if (src > c.startMs && src < c.endMs) out += t.startOf(i) + ((src - c.startMs) / c.speed).toLong()
            }
        }
        return out.sortedDescending()
    }

    /** Movimiento por intervalo de [binMs] (máx. de las diferencias que caen en él), relativo al inicio del recorte. */
    fun motionBins(s: List<FrameSample>, startMs: Long, durationMs: Long, binMs: Long = 1000): FloatArray {
        val bins = FloatArray(((durationMs + binMs - 1) / binMs).toInt().coerceAtLeast(0))
        val d = diffs(s)
        for (i in d.indices) {
            val mid = (s[i].timeMs + s[i + 1].timeMs) / 2 - startMs
            val b = (mid / binMs).toInt()
            if (b in bins.indices) bins[b] = maxOf(bins[b], d[i])
        }
        return bins
    }

    /** Volumen por intervalo: media de (dBFS + 80) acotada a ≥0, a partir de ventanas de [windowMs]. */
    fun audioBins(levelsDb: FloatArray, windowMs: Int, binMs: Long = 1000): FloatArray {
        val per = (binMs / windowMs).toInt().coerceAtLeast(1)
        return FloatArray((levelsDb.size + per - 1) / per) { b ->
            var sum = 0f; var n = 0
            for (i in b * per until minOf(levelsDb.size, (b + 1) * per)) { sum += (levelsDb[i] + 80f).coerceAtLeast(0f); n++ }
            if (n == 0) 0f else sum / n
        }
    }

    private fun normalize(v: FloatArray): FloatArray {
        if (v.isEmpty()) return v
        val top = v.sorted()[(v.size * 0.95).toInt().coerceAtMost(v.size - 1)].coerceAtLeast(1e-6f)
        return FloatArray(v.size) { (v[it] / top).coerceIn(0f, 1f) }
    }

    /**
     * "Mejores momentos": tramos de [segBins] intervalos con más movimiento y volumen (55 % / 45 %), sin solaparse,
     * hasta llegar a [targetMs]. Devuelve rangos en ms RELATIVOS al inicio, ordenados y con los vecinos unidos.
     * Si el clip ya dura menos que el objetivo, no recorta nada (lista vacía).
     */
    fun highlights(motion: FloatArray, audio: FloatArray, durationMs: Long, targetMs: Long, binMs: Long = 1000, segBins: Int = 3): List<LongRange> {
        val n = ((durationMs + binMs - 1) / binMs).toInt()
        if (n == 0 || durationMs <= targetMs) return emptyList()
        val m = normalize(motion.copyOf(n)); val a = normalize(audio.copyOf(n))
        val score = FloatArray(n) { 0.55f * m[it] + 0.45f * a[it] }
        val seg = minOf(segBins, n)
        val starts = (0..n - seg).sortedByDescending { st -> (st until st + seg).sumOf { score[it].toDouble() } }
        val takenBins = BooleanArray(n)
        val chosen = mutableListOf<Int>()
        var total = 0L
        for (st in starts) {
            if (total >= targetMs) break
            if ((st until st + seg).any { takenBins[it] }) continue
            val len = minOf(seg * binMs, durationMs - st * binMs)
            if (total + len > targetMs && chosen.isNotEmpty() && total + len - targetMs > binMs) continue
            for (k in st until st + seg) takenBins[k] = true
            chosen += st; total += len
        }
        val ranges = chosen.sorted().map { (it * binMs) until minOf(durationMs, (it + seg) * binMs) }
        return ranges.fold(mutableListOf<LongRange>()) { acc, r ->
            if (acc.isNotEmpty() && r.first <= acc.last().last + 1) acc[acc.lastIndex] = acc.last().first..r.last else acc += r
            acc
        }
    }

    /**
     * "Mejores momentos" sobre varios clips a la vez: elige los tramos más activos de TODO el video hasta llegar a
     * [targetMs] (tiempo de la línea de tiempo, ya con la velocidad aplicada). Devuelve, por clip, los rangos en ms
     * RELATIVOS al inicio de su recorte; una lista vacía significa que ese clip no entra en el resumen.
     */
    fun highlightsAcross(motion: List<FloatArray>, audio: List<FloatArray>, spansMs: List<Long>, speeds: List<Float>,
                         targetMs: Long, binMs: Long = 1000, segBins: Int = 3): List<List<LongRange>> {
        val k = spansMs.size
        val bins = IntArray(k) { ((spansMs[it] + binMs - 1) / binMs).toInt() }
        val m = normalize(FloatArray(bins.sum()).also { out -> var o = 0; for (i in 0 until k) { motion[i].copyOf(bins[i]).copyInto(out, o); o += bins[i] } })
        val a = normalize(FloatArray(bins.sum()).also { out -> var o = 0; for (i in 0 until k) { audio[i].copyOf(bins[i]).copyInto(out, o); o += bins[i] } })
        val offs = IntArray(k); for (i in 1 until k) offs[i] = offs[i - 1] + bins[i - 1]
        class Cand(val clip: Int, val st: Int, val seg: Int, val score: Double)
        val cands = ArrayList<Cand>()
        for (i in 0 until k) {
            val seg = minOf(segBins, bins[i]); if (seg <= 0) continue
            for (st in 0..bins[i] - seg) {
                var sc = 0.0
                for (b in st until st + seg) sc += 0.55 * m[offs[i] + b] + 0.45 * a[offs[i] + b]
                cands += Cand(i, st, seg, sc / seg)
            }
        }
        cands.sortByDescending { it.score }
        val taken = Array(k) { BooleanArray(bins[it]) }
        val chosen = Array(k) { mutableListOf<Int>() }
        var total = 0L; var any = false
        for (c in cands) {
            if (total >= targetMs) break
            if ((c.st until c.st + c.seg).any { taken[c.clip][it] }) continue
            val srcLen = minOf(c.seg * binMs, spansMs[c.clip] - c.st * binMs)
            val len = (srcLen / speeds[c.clip]).toLong()
            if (any && total + len > targetMs && total + len - targetMs > binMs) continue
            for (b in c.st until c.st + c.seg) taken[c.clip][b] = true
            chosen[c.clip] += c.st; total += len; any = true
        }
        return List(k) { i ->
            chosen[i].sorted().map { (it * binMs) until minOf(spansMs[i], (it + minOf(segBins, bins[i])) * binMs) }
                .fold(mutableListOf<LongRange>()) { acc, r ->
                    if (acc.isNotEmpty() && r.first <= acc.last().last + 1) acc[acc.lastIndex] = acc.last().first..r.last else acc += r
                    acc
                }
        }
    }

    /**
     * Ventanas para reels: los [count] tramos continuos de [reelMs] con más movimiento y volumen, sin solaparse.
     * Devuelve rangos [primer ms, último ms] en tiempo de la línea de tiempo, ordenados del mejor al peor.
     * Si el video no da para [count] reels, devuelve menos; si dura menos que un reel, ninguno.
     */
    fun reelWindows(motion: FloatArray, audio: FloatArray, durationMs: Long, reelMs: Long, count: Int, binMs: Long = 1000): List<LongRange> {
        val n = ((durationMs + binMs - 1) / binMs).toInt()
        val w = (reelMs / binMs).toInt().coerceAtLeast(1)
        if (n < w || count <= 0 || durationMs < reelMs) return emptyList()
        val m = normalize(motion.copyOf(n)); val a = normalize(audio.copyOf(n))
        val prefix = DoubleArray(n + 1)
        for (i in 0 until n) prefix[i + 1] = prefix[i] + 0.55 * m[i] + 0.45 * a[i]
        val starts = (0..n - w).sortedByDescending { prefix[it + w] - prefix[it] }
        val taken = BooleanArray(n)
        val out = mutableListOf<LongRange>()
        for (st in starts) {
            if (out.size >= count) break
            if ((st until st + w).any { taken[it] }) continue
            for (b in st until st + w) taken[b] = true
            out += (st * binMs)..(minOf(durationMs, (st + w) * binMs) - 1)
        }
        return out
    }

    /**
     * Ajusta una ventana a los subtítulos para no cortar una frase: el inicio sube al comienzo de la frase que lo
     * contiene y el final al fin de la frase que lo contiene, siempre que el desplazamiento sea de [maxShiftMs] o menos.
     */
    fun snapToCues(r: LongRange, cues: List<SubtitleCue>, durationMs: Long, maxShiftMs: Long = 3000): LongRange {
        var s = r.first; var e = r.last + 1
        cues.firstOrNull { it.startMs < s && it.endMs > s && s - it.startMs <= maxShiftMs }?.let { s = it.startMs }
        cues.firstOrNull { it.startMs < e && it.endMs > e && it.endMs - e <= maxShiftMs }?.let { e = it.endMs }
        return s.coerceAtLeast(0)..(e.coerceAtMost(durationMs) - 1).coerceAtLeast(s)
    }

    /**
     * Sugerencia de color a partir de la luminancia de las muestras: acerca el brillo medio a ~0,45 y, si la imagen
     * usa poco rango (apagada), sube el contraste. Cambios suaves: nunca pasa de ±0,2 de brillo ni +0,25 de contraste.
     */
    fun suggestColor(s: List<FrameSample>): ColorAdjust {
        val all = s.flatMap { it.luma.asList() }.sorted()
        if (all.size < 50) return ColorAdjust()
        val mean = all.average().toFloat()
        val p5 = all[(all.size * 0.05).toInt()]; val p95 = all[(all.size * 0.95).toInt().coerceAtMost(all.size - 1)]
        val brightness = ((0.45f - mean) * 0.8f).coerceIn(-0.2f, 0.2f)
        val contrast = if (p95 - p5 < 0.6f) ((0.6f - (p95 - p5)) * 0.6f).coerceIn(0f, 0.25f) else 0f
        val c = ColorAdjust(brightness = if (abs(brightness) < 0.03f) 0f else brightness, contrast = if (contrast < 0.03f) 0f else contrast, saturation = 0f)
        return c.clamped()
    }
}
