package com.primeraapp.vaistudio.core

/** Estado visual de un texto en un instante: [alpha] 0..1, [scale] 1 = tamaño normal, [dy] desplazamiento vertical como fracción del alto (positivo = hacia abajo). */
data class AnimFrame(val alpha: Float, val scale: Float, val dy: Float)

/**
 * Cálculo único de las animaciones de texto: lo usan la vista previa y la exportación, así se ven igual.
 * Entrada de [ENTER_MS] y salida de [EXIT_MS] (se acortan si el texto dura poco). Fuera de [startMs, endMs] el texto es invisible.
 */
object TextAnimator {
    const val ENTER_MS = 350L
    const val EXIT_MS = 250L

    fun frame(anim: TextAnim, ms: Long, startMs: Long, endMs: Long): AnimFrame {
        if (ms < startMs || ms > endMs) return AnimFrame(0f, 1f, 0f)
        if (anim == TextAnim.NONE) return AnimFrame(1f, 1f, 0f)
        val dur = (endMs - startMs).coerceAtLeast(1)
        val enter = minOf(ENTER_MS, dur / 2).coerceAtLeast(1)
        val exit = minOf(EXIT_MS, dur / 2).coerceAtLeast(1)
        val tin = ((ms - startMs).toFloat() / enter).coerceIn(0f, 1f)
        val tout = ((endMs - ms).toFloat() / exit).coerceIn(0f, 1f)
        val alpha = tin * tout
        return when (anim) {
            TextAnim.FADE -> AnimFrame(alpha, 1f, 0f)
            TextAnim.POP -> AnimFrame(alpha, (0.6f + 0.4f * easeOutBack(tin)) * (0.92f + 0.08f * tout), 0f)
            TextAnim.SLIDE -> AnimFrame(alpha, 1f, (1f - easeOut(tin)) * 0.06f - (1f - tout) * 0.03f)
            TextAnim.NONE -> AnimFrame(1f, 1f, 0f)
        }
    }

    private fun easeOut(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)
    private fun easeOutBack(t: Float): Float { val c1 = 1.70158f; val c3 = c1 + 1f; val u = t - 1f; return 1f + c3 * u * u * u + c1 * u * u }
}
