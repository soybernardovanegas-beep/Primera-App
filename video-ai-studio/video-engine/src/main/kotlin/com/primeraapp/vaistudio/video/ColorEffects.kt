package com.primeraapp.vaistudio.video

import androidx.media3.common.Effect
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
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
        when (c.filter) {
            ColorFilter.WARM -> list += RgbAdjustment.Builder().setRedScale(1.08f).setBlueScale(0.9f).build()
            ColorFilter.COOL -> list += RgbAdjustment.Builder().setRedScale(0.9f).setBlueScale(1.08f).build()
            else -> {}
        }
        return list
    }
}
