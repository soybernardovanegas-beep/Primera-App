package com.primeraapp.vaistudio.core

/** Qué ilustrar y cuándo (lo propone la IA a partir del texto de los subtítulos). */
data class VisualPlan(val startMs: Long, val endMs: Long, val prompt: String)

/**
 * Dónde van las imágenes de apoyo según la forma del cuadro, para no tapar la cara:
 * - Vertical: centradas, a media altura baja, pequeñas (sobre el pecho, sobre los subtítulos).
 * - Horizontal: en la esquina superior derecha (la persona suele estar al centro).
 * Es una regla fija (no detecta la cara); se puede mover o quitar cada imagen.
 */
object Visuals {
    const val MAX_PER_REEL = 6
    const val MIN_GAP_MS = 6_000L

    data class Slot(val x: Float, val y: Float, val width: Float)
    fun slot(aspect: Float): Slot = if (TextLayout.isLandscape(aspect)) Slot(0.82f, 0.28f, 0.26f) else Slot(0.5f, 0.55f, 0.40f)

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

    fun toOverlay(plan: VisualPlan, uri: String, aspect: Float): ImageOverlay {
        val sl = slot(aspect)
        return ImageOverlay(uri = uri, startMs = plan.startMs, endMs = plan.endMs, xFraction = sl.x, yFraction = sl.y, widthFraction = sl.width, anim = TextAnim.POP, prompt = plan.prompt)
    }
}
