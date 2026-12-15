package com.primeraapp.vaistudio.core

/**
 * Dónde van los textos automáticos según la forma del cuadro, para no tapar la cara.
 * - Vertical (9:16): título arriba, cifras e ideas bajo la cara (zona media-baja), subtítulos más abajo.
 * - Horizontal (16:9): la persona suele ocupar el centro; los textos de énfasis van en la franja de arriba y los subtítulos abajo.
 * Es una regla fija por forma de cuadro (no detecta la cara); se puede mover cada texto desde «Texto».
 */
object TextLayout {
    data class Slots(
        val hookY: Float, val hookSize: Int,
        val datoY: Float, val datoSize: Int,
        val seccionY: Float, val ideaY: Float, val ideaSize: Int,
        val subtitleY: Float, val subtitleSize: Int,
        val minY: Float, val maxY: Float,
    )

    private val vertical = Slots(
        hookY = 0.16f, hookSize = 64, datoY = 0.60f, datoSize = 96, seccionY = 0.16f, ideaY = 0.58f, ideaSize = 72,
        subtitleY = 0.72f, subtitleSize = 56, minY = 0.10f, maxY = 0.85f)
    private val landscape = Slots(
        hookY = 0.13f, hookSize = 48, datoY = 0.14f, datoSize = 72, seccionY = 0.12f, ideaY = 0.14f, ideaSize = 56,
        subtitleY = 0.85f, subtitleSize = 44, minY = 0.06f, maxY = 0.92f)

    fun isLandscape(aspect: Float) = aspect >= 1.2f
    fun forAspect(aspect: Float): Slots = if (isLandscape(aspect)) landscape else vertical
}
