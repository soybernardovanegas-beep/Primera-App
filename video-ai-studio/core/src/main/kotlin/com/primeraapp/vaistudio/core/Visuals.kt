package com.primeraapp.vaistudio.core

/** Qué ilustrar y cuándo (lo propone la IA a partir del texto de los subtítulos). */
data class VisualPlan(val startMs: Long, val endMs: Long, val prompt: String)

/**
 * Dónde van las imágenes de apoyo según la forma del cuadro, para no tapar la cara:
 * - Vertical: en los dos recuadros de la zona segura de Instagram (uno abajo y otro arriba, alternando).
 * - Horizontal: en la esquina superior derecha (la persona suele estar al centro).
 * Es una regla fija (no detecta la cara); se puede mover o quitar cada imagen.
 */
object Visuals {
    const val MAX_PER_REEL = 6
    const val MIN_GAP_MS = 6_000L

    data class Slot(val x: Float, val y: Float, val width: Float, val aspect: Float = 1f) {
        /** Forma que se le pide a Gemini para este recuadro. */
        val request: String get() = when { aspect >= 3f -> "21:9"; aspect >= 1.4f -> "16:9"; else -> "1:1" }
    }

    /** Los dos recuadros verdes de la zona segura de Instagram (vertical): abajo y arriba, medidos sobre la guía de 9:16. */
    val BOTTOM_BOX = Slot(0.5f, 0.739f, 0.722f, 1.754f)
    val TOP_BOX = Slot(0.5f, 0.17f, 0.722f, 3.94f)

    /** Vertical: alterna recuadro inferior (0, 2, 4…) y superior (1, 3, 5…). Horizontal: esquina superior derecha, cuadrada. */
    fun slot(aspect: Float, index: Int = 0): Slot =
        if (TextLayout.isLandscape(aspect)) Slot(0.82f, 0.28f, 0.26f) else if (index % 2 == 0) BOTTOM_BOX else TOP_BOX

    /** Recorte centrado (x, y, ancho, alto) de una imagen w×h para que tenga la forma [aspect] (ancho/alto). */
    fun centerCrop(w: Int, h: Int, aspect: Float): IntArray {
        if (w <= 0 || h <= 0 || aspect <= 0f) return intArrayOf(0, 0, maxOf(w, 0), maxOf(h, 0))
        val cur = w.toFloat() / h
        return if (cur > aspect) { val nw = (h * aspect).toInt().coerceIn(1, w); intArrayOf((w - nw) / 2, 0, nw, h) }
        else { val nh = (w / aspect).toInt().coerceIn(1, h); intArrayOf(0, (h - nh) / 2, w, nh) }
    }

    /** Recorta los planes al video, quita los que chocan entre sí y devuelve a lo sumo [max]. */
    fun fit(plans: List<VisualPlan>, totalMs: Long, max: Int): List<VisualPlan> {
        val out = mutableListOf<VisualPlan>()
        for (p in plans.sortedBy { it.startMs }) {
            if (out.size >= max.coerceAtMost(MAX_PER_REEL)) break
            val s = p.startMs.coerceAtLeast(0)
            val e = minOf(p.endMs, totalMs)
            if (e - s < 1_500 || p.prompt.isBlank()) continue
            if (out.isNotEmpty() && s - out.last().endMs < MIN_GAP_MS) continue
            out += VisualPlan(s, e, p.prompt.trim())
        }
        return out
    }

    fun toOverlay(plan: VisualPlan, uri: String, aspect: Float, index: Int = 0): ImageOverlay {
        val sl = slot(aspect, index)
        return ImageOverlay(uri = uri, startMs = plan.startMs, endMs = plan.endMs, xFraction = sl.x, yFraction = sl.y, widthFraction = sl.width, aspect = sl.aspect, anim = TextAnim.POP, prompt = plan.prompt)
    }
}
