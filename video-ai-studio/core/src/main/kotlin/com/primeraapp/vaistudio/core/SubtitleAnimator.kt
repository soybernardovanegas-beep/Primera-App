package com.primeraapp.vaistudio.core

/** Animación de entrada/salida de cada subtítulo. */
enum class SubtitleAnim(val label: String) {
    NONE("Sin animación"), FADE("Aparecer"), POP("Pop"), RISE("Subir suave"), ZOOM("Zoom cine"), BOUNCE("Rebote"), WORDS("Palabra por palabra")
}

/** Estado visual de un subtítulo en un instante. [visibleWords] = cuántas palabras se muestran (Int.MAX_VALUE = todas). */
data class SubFrame(val alpha: Float, val scale: Float, val dy: Float, val visibleWords: Int = Int.MAX_VALUE) {
    /** Sin ningún efecto activo: el cuadro se puede guardar y reutilizar. */
    val steady get() = alpha >= 0.999f && scale == 1f && dy == 0f && visibleWords == Int.MAX_VALUE
}

/** Cálculo único (vista previa y exportación) de las animaciones de subtítulos. */
object SubtitleAnimator {
    const val ENTER_MS = 280L
    const val EXIT_MS = 160L

    fun frame(anim: SubtitleAnim, text: String, ms: Long, startMs: Long, endMs: Long): SubFrame {
        if (ms < startMs || ms >= endMs) return SubFrame(0f, 1f, 0f)
        if (anim == SubtitleAnim.NONE) return SubFrame(1f, 1f, 0f)
        val dur = (endMs - startMs).coerceAtLeast(1)
        val enter = minOf(ENTER_MS, dur / 3).coerceAtLeast(1)
        val exit = minOf(EXIT_MS, dur / 4).coerceAtLeast(1)
        val tin = ((ms - startMs).toFloat() / enter).coerceIn(0f, 1f)
        val tout = ((endMs - ms).toFloat() / exit).coerceIn(0f, 1f)
        val fade = tin * tout
        return when (anim) {
            SubtitleAnim.FADE -> SubFrame(fade, 1f, 0f)
            SubtitleAnim.POP -> SubFrame(minOf(1f, tin * 3f) * tout, (0.7f + 0.3f * easeOutBack(tin)) * (0.94f + 0.06f * tout), 0f)
            SubtitleAnim.RISE -> SubFrame(fade, 1f, (1f - easeOut(tin)) * 0.04f - (1f - tout) * 0.015f)
            SubtitleAnim.ZOOM -> SubFrame(fade, (1.18f - 0.18f * easeOut(tin)) * (0.97f + 0.03f * tout), 0f)
            SubtitleAnim.BOUNCE -> SubFrame(minOf(1f, tin * 4f) * tout, 1f, -(1f - easeOutBounce(tin)) * 0.07f)
            SubtitleAnim.WORDS -> {
                // las palabras aparecen una a una durante el 85 % del subtítulo (tiempos aproximados, igual que el resaltado)
                val w = WordTiming.activeWord(text, startMs, startMs + (dur * 0.85).toLong(), ms)
                SubFrame(minOf(1f, tin * 4f) * tout, 1f, 0f, if (w < 0) Int.MAX_VALUE else w + 1)
            }
            SubtitleAnim.NONE -> SubFrame(1f, 1f, 0f)
        }.let { f -> if (f.alpha >= 0.999f && f.scale in 0.9995f..1.0005f && kotlin.math.abs(f.dy) < 0.0005f) f.copy(alpha = 1f, scale = 1f, dy = 0f) else f }
    }

    private fun easeOut(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)
    private fun easeOutBack(t: Float): Float { val c1 = 1.70158f; val c3 = c1 + 1f; val u = t - 1f; return 1f + c3 * u * u * u + c1 * u * u }
    private fun easeOutBounce(t: Float): Float {
        val n = 7.5625f; val d = 2.75f
        return when {
            t < 1 / d -> n * t * t
            t < 2 / d -> { val u = t - 1.5f / d; n * u * u + 0.75f }
            t < 2.5f / d -> { val u = t - 2.25f / d; n * u * u + 0.9375f }
            else -> { val u = t - 2.625f / d; n * u * u + 0.984375f }
        }
    }
}
