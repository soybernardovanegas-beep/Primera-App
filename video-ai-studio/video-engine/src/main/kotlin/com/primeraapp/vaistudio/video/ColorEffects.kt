package com.primeraapp.vaistudio.video

import androidx.media3.common.Effect
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import com.primeraapp.vaistudio.core.TimelineClip
import com.primeraapp.vaistudio.core.ClipFx
import com.primeraapp.vaistudio.core.FxMath
import com.primeraapp.vaistudio.core.ColorAdjust
import com.primeraapp.vaistudio.core.ColorFilter

/** Traduce la corrección de color del clip a efectos de Media3. Neutro → lista vacía (no toca el video). */
object ColorEffects {
    fun of(c: ColorAdjust): List<Effect> {
        if (c.isNeutral) return emptyList()
        val list = mutableListOf<Effect>()
        if (c.brightness != 0f) list += Brightness(c.brightness)
        if (c.contrast != 0f) list += Contrast(c.contrast)
        val sat = if (c.filter == ColorFilter.BW) -1f else c.saturation
        if (sat != 0f) list += HslAdjustment.Builder().adjustSaturation(sat * 100f).build()
        if (c.temperature != 0f) { // calidez: más rojo y menos azul (o al revés)
            list += RgbAdjustment.Builder().setRedScale(1f + 0.3f * c.temperature).setGreenScale(1f + 0.03f * c.temperature).setBlueScale(1f - 0.3f * c.temperature).build()
        }
        when (c.filter) {
            ColorFilter.WARM -> list += RgbAdjustment.Builder().setRedScale(1.08f).setBlueScale(0.9f).build()
            ColorFilter.COOL -> list += RgbAdjustment.Builder().setRedScale(0.9f).setBlueScale(1.08f).build()
            else -> {}
        }
        return list
    }

    /** Fundidos y zoom del clip. [durUs] = duración del clip en la línea de tiempo (ya con velocidad). */
    fun fx(fx: ClipFx, durUs: Long): List<Effect> {
        if (fx.isNone) return emptyList()
        val list = mutableListOf<Effect>()
        if (fx.zoomEnd > 1f) list += MatrixTransformation { t ->
            val z = FxMath.zoom(t, durUs, fx)
            android.graphics.Matrix().apply { setScale(z, z) }
        }
        if (fx.fadeInMs > 0 || fx.fadeOutMs > 0) list += RgbMatrix { t, _ ->
            val b = FxMath.brightness(t, durUs, fx)
            floatArrayOf(b, 0f, 0f, 0f,  0f, b, 0f, 0f,  0f, 0f, b, 0f,  0f, 0f, 0f, 1f)
        }
        return list
    }

    /** Giro y espejo del clip (se aplican a la imagen original, antes de ajustar al formato de salida). */
    fun geometry(c: TimelineClip): List<Effect> =
        if (c.rotation == 0 && !c.flipH) emptyList()
        else listOf(ScaleAndRotateTransformation.Builder().setRotationDegrees(c.rotation.toFloat()).setScale(if (c.flipH) -1f else 1f, 1f).build())

    /** Ver más del cuadro: encoge la imagen ya ajustada al formato (barras arriba y abajo). Va justo después de [Presentation]. */
    fun fit(k: Float, shift: Float = 0f): List<Effect> =
        if (k >= 0.999f && shift == 0f) emptyList()
        else listOf(MatrixTransformation { _ -> android.graphics.Matrix().apply { setScale(k, k); postTranslate(shift, 0f) } })

    /**
     * Acercamiento fijo de la imagen. Va DESPUÉS de ajustar al formato de salida, para que el zoom y la posición se midan
     * sobre lo que realmente se ve (igual que en la vista previa). Coordenadas -1..1: con zoom z sobran (z-1) a cada lado.
     */
    fun frameZoom(c: TimelineClip): List<Effect> {
        if (c.zoom <= 1f) return emptyList()
        val tx = -c.panX * (c.zoom - 1f); val ty = c.panY * (c.zoom - 1f)
        return listOf(MatrixTransformation { _ -> android.graphics.Matrix().apply { setScale(c.zoom, c.zoom); postTranslate(tx, ty) } })
    }

    /**
     * Reencuadre a vertical: desplaza la imagen (antes de ajustar al formato de salida) para que la persona quede en el centro
     * del recorte. Va después de girar/espejar y antes de [Presentation]. [srcAspect] y [dstAspect] = ancho/alto.
     */
    fun reframe(c: TimelineClip, srcAspect: Float, dstAspect: Float): List<Effect> {
        if (c.reframeX == 0f || c.rotation % 180 != 0) return emptyList()
        val x = if (c.flipH) -c.reframeX else c.reframeX
        val tx = com.primeraapp.vaistudio.core.ReframeMath.shiftNdc(x, srcAspect, dstAspect)
        if (tx == 0f) return emptyList()
        return listOf(MatrixTransformation { _ -> android.graphics.Matrix().apply { setTranslate(tx, 0f) } })
    }

    /** Estabilización: desplaza y acerca la imagen según la corrección analizada. Va sobre la imagen original (antes de girar o recortar). */
    fun stabilize(c: TimelineClip): List<Effect> {
        val st = c.stab ?: return emptyList()
        return listOf(MatrixTransformation { tUs ->
            // tUs es tiempo del clip ya con velocidad aplicada: se pasa a tiempo de la fuente para buscar la corrección
            val (dx, dy) = st.at(c.startMs + (tUs / 1000.0 * c.speed).toLong())
            android.graphics.Matrix().apply { setScale(st.zoom, st.zoom); postTranslate(dx, dy) }
        })
    }
}
