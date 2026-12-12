package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ColorMathTest {
    private fun near(a: Int, b: Int, tol: Int = 1) = assertTrue("$a vs $b", abs(a - b) <= tol)

    @Test fun neutralIsIdentity() {
        val (r, g, b) = ColorMath.apply(ColorAdjust(), 200, 100, 30)
        assertEquals(Triple(200, 100, 30), Triple(r, g, b))
        assertEquals(1f, ColorMath.matrix(ColorAdjust())[0]); assertEquals(1f, ColorMath.matrix(ColorAdjust())[18])
    }

    @Test fun brightnessAddsAndContrastSpreadsAroundGray() {
        val (r, _, _) = ColorMath.apply(ColorAdjust(brightness = 0.2f), 100, 100, 100)
        near(r, 100 + 51)
        val hi = ColorMath.apply(ColorAdjust(contrast = 0.5f), 200, 200, 200).first
        val lo = ColorMath.apply(ColorAdjust(contrast = 0.5f), 60, 60, 60).first
        assertTrue(hi > 200 && lo < 60)
        near(ColorMath.apply(ColorAdjust(contrast = 0.5f), 128, 128, 128).first, 128, 2)   // el gris medio no se mueve
    }

    @Test fun saturationAndBlackAndWhite() {
        val grey = ColorMath.apply(ColorAdjust(saturation = -1f), 220, 80, 40)
        near(grey.first, grey.second, 2); near(grey.second, grey.third, 2)
        val bw = ColorMath.apply(ColorAdjust(filter = ColorFilter.BW), 10, 200, 90)
        near(bw.first, bw.second, 2); near(bw.second, bw.third, 2)
        val vivid = ColorMath.apply(ColorAdjust(saturation = 1f), 200, 100, 100)
        assertTrue(vivid.first - vivid.second > 200 - 100)
    }

    @Test fun temperatureWarmsAndCools() {
        val warm = ColorMath.apply(ColorAdjust(temperature = 1f), 128, 128, 128)
        assertTrue(warm.first > 128 && warm.third < 128)
        val cool = ColorMath.apply(ColorAdjust(temperature = -1f), 128, 128, 128)
        assertTrue(cool.first < 128 && cool.third > 128)
        assertTrue(ColorMath.apply(ColorAdjust(filter = ColorFilter.WARM), 128, 128, 128).first > 128)
    }

    @Test fun combinedAdjustmentsStayInRange() {
        val (r, g, b) = ColorMath.apply(ColorAdjust(0.4f, 0.5f, 1f, ColorFilter.WARM, 1f), 250, 250, 250)
        assertTrue(r in 0..255 && g in 0..255 && b in 0..255)
        // el orden de composición importa: con brillo +, un negro puro se levanta
        assertTrue(ColorMath.apply(ColorAdjust(brightness = 0.3f), 0, 0, 0).first > 50)
    }
}
