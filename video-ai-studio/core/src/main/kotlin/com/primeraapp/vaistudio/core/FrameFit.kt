package com.primeraapp.vaistudio.core

/**
 * Ajuste del cuadro: un video horizontal puesto en una pantalla vertical normalmente se recorta para llenarla (se ve solo ~1/3 del ancho).
 * Con [amount] de 0 a 1 se encoge la imagen ya recortada: 0 = llena la pantalla, 1 = se ve el cuadro completo (barras arriba y abajo).
 * Devuelve el factor de escala (≤ 1) que se aplica DESPUÉS de ajustar al formato de salida. Mismo cálculo en la vista previa y al exportar.
 */
object FrameFit {
    /** [srcAspect] y [dstAspect] = ancho/alto del video (ya girado) y de la pantalla de salida. */
    fun scale(srcAspect: Float, dstAspect: Float, amount: Float): Float {
        if (srcAspect <= 0f || dstAspect <= 0f || amount <= 0f) return 1f
        val whole = if (srcAspect > dstAspect) dstAspect / srcAspect else srcAspect / dstAspect   // escala a la que cabe todo el cuadro
        return 1f - amount.coerceIn(0f, 1f) * (1f - whole)
    }

    /** Qué fracción del ancho original se ve con ese ajuste (para explicarlo en pantalla). */
    fun visibleWidth(srcAspect: Float, dstAspect: Float, amount: Float): Float {
        val k = scale(srcAspect, dstAspect, amount)
        return if (srcAspect > dstAspect) (dstAspect / srcAspect / k).coerceAtMost(1f) else 1f
    }

    /**
     * Desplazamiento horizontal (coordenadas -1..1 de la pantalla) para centrar a la persona en [x] (-1..1 del video) cuando la imagen
     * ya está encogida por [k]. Nunca más de lo que sobra a cada lado, para no dejar bordes negros.
     */
    fun shiftOut(x: Float, srcAspect: Float, dstAspect: Float, k: Float): Float {
        if (srcAspect <= dstAspect || dstAspect <= 0f) return 0f
        val half = k * srcAspect / dstAspect          // medio ancho de la imagen en pantalla (1 = justo el ancho)
        val room = (half - 1f).coerceAtLeast(0f)
        return (-x * half).coerceIn(-room, room)
    }
}
