package com.primeraapp.vaistudio.core

/** Un texto animado que se muestra cuando se dice algo importante. [kind]: "dato" (cifra, precio, plazo), "idea" (concepto clave) o "seccion" (cambio de tema). */
data class Callout(val startMs: Long, val endMs: Long, val text: String, val kind: String)

object Callouts {
    const val MIN_GAP_MS = 8_000L
    private const val MAX_CHARS = 24

    /** Cifras que se dicen en los subtítulos: precios ($94.900), porcentajes (50 %), "10 mil", "3 millones"… Sin IA. */
    private val NUMBER = Regex("""(?<![\p{L}\d])(\$\s?)?(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d+)?)\s?(%|por ciento|mil|millones|millón|k\b)?""", RegexOption.IGNORE_CASE)

    fun fromNumbers(cues: List<SubtitleCue>, max: Int): List<Callout> {
        val found = mutableListOf<Pair<Int, Callout>>()   // puntaje, llamada
        for (c in cues) {
            for (m in NUMBER.findAll(c.text)) {
                val cur = m.groupValues[1]; val num = m.groupValues[2]; val unit = m.groupValues[3].lowercase()
                val digits = num.count { it.isDigit() }
                val big = num.replace(".", "").replace(",", "").toLongOrNull()?.let { it >= 100 } ?: false
                val score = when {
                    cur.isNotEmpty() -> 3
                    unit == "%" || unit == "por ciento" -> 3
                    unit == "mil" || unit == "millones" || unit == "millón" || unit == "k" -> 2
                    big || num.contains('.') && digits >= 4 -> 1
                    else -> 0
                }
                if (score == 0) continue
                val shown = buildString {
                    append(if (cur.isNotEmpty()) "$" else ""); append(num)
                    when (unit) { "%", "por ciento" -> append("%"); "" -> {}; else -> append(" ").append(unit) }
                }
                if (shown.length > MAX_CHARS) continue
                found += score to Callout(c.startMs, c.endMs, shown, "dato")
            }
        }
        return spaced(found.sortedByDescending { it.first }.map { it.second }, max)
    }

    /** Se quedan como máximo [max], separadas al menos [MIN_GAP_MS] entre sí, en orden de aparición. */
    fun spaced(items: List<Callout>, max: Int): List<Callout> {
        val out = mutableListOf<Callout>()
        for (c in items) {
            if (out.size >= max) break
            if (out.any { kotlin.math.abs(it.startMs - c.startMs) < MIN_GAP_MS }) continue
            out += c
        }
        return out.sortedBy { it.startMs }
    }

    /** Convierte las llamadas en textos de la línea de tiempo (pop o subir), sin tapar otros textos y dentro del video. */
    fun toOverlays(t: Timeline, items: List<Callout>, aspect: Float = 9f / 16f): List<TextOverlay> {
        val L = TextLayout.forAspect(aspect)
        val total = t.totalMs
        val taken = t.texts.map { it.startMs to it.endMs }.toMutableList()
        val out = mutableListOf<TextOverlay>()
        for (c in items.sortedBy { it.startMs }) {
            val start = c.startMs.coerceIn(0, total)
            val end = minOf(total, start + (c.endMs - c.startMs).coerceIn(1_800L, 3_500L))
            if (end - start < TimelineOps.MIN_TEXT_MS * 3) continue
            if (taken.any { start < it.second && end > it.first }) continue
            taken += start to end
            out += when (c.kind) {
                "dato" -> TextOverlay(text = c.text, startMs = start, endMs = end, sizePx = L.datoSize, yFraction = L.datoY, textColor = 0xFF000000, bgColor = 0xFFFFD400, anim = TextAnim.POP)
                "seccion" -> TextOverlay(text = c.text, startMs = start, endMs = end, sizePx = L.ideaSize, yFraction = L.seccionY, textColor = 0xFFFFFFFF, bgColor = 0xFFE53935, anim = TextAnim.SLIDE)
                else -> TextOverlay(text = c.text, startMs = start, endMs = end, sizePx = L.ideaSize, yFraction = L.ideaY, textColor = 0xFFFFFFFF, bgColor = 0xCC000000, anim = TextAnim.POP)
            }
        }
        return out
    }
}
