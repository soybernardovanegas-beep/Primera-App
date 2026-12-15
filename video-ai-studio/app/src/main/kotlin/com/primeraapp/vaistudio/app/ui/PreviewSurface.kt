package com.primeraapp.vaistudio.app.ui

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.Gravity
import android.view.TextureView
import android.widget.FrameLayout
import com.primeraapp.vaistudio.core.ColorAdjust
import com.primeraapp.vaistudio.core.ColorMath
import com.primeraapp.vaistudio.core.TimelineClip

/**
 * Superficie de la vista previa: un TextureView dentro de un contenedor. El color, el giro, el espejo y el zoom se aplican
 * aquí con transformaciones normales de Android (no dependen de los efectos de ExoPlayer, que no se aplicaban en caliente).
 * Es una APROXIMACIÓN de lo que hará la exportación.
 */
class PreviewSurface(context: Context) : FrameLayout(context) {
    val texture = TextureView(context)
    private var vw = 0f
    private var vh = 0f
    private var clip: TimelineClip? = null
    private var appliedColor: ColorAdjust? = null

    init {
        clipChildren = true
        addView(texture, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER))
        addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob -> if (r - l != or - ol || b - t != ob - ot) post { apply() } }
    }

    /** Tamaño del video tal como se ve (ya con la rotación propia del archivo y la proporción de píxel). */
    fun setVideoSize(width: Int, height: Int, pixelRatio: Float, unappliedRotation: Int) {
        val w = width * (if (pixelRatio > 0f) pixelRatio else 1f)
        val h = height.toFloat()
        if (unappliedRotation == 90 || unappliedRotation == 270) { vw = h; vh = w } else { vw = w; vh = h }
        apply()
    }

    fun setLook(c: TimelineClip?) { clip = c; apply() }

    private fun apply() {
        val cw = width.toFloat(); val ch = height.toFloat()
        if (cw <= 0f || ch <= 0f || vw <= 0f || vh <= 0f) return
        val c = clip
        val rot = c?.rotation ?: 0
        val rotated = rot % 180 != 0
        val va = (if (rotated) vh else vw) / (if (rotated) vw else vh)
        val (bw, bh) = if (va > cw / ch) (ch * va) to ch else cw to (cw / va)          // cubre el contenedor (recorta lo que sobre)
        val (childW, childH) = if (rotated) bh to bw else bw to bh                         // medidas sin rotar
        val lp = texture.layoutParams as LayoutParams
        if (lp.width != childW.toInt() || lp.height != childH.toInt()) { lp.width = childW.toInt(); lp.height = childH.toInt(); lp.gravity = Gravity.CENTER; texture.layoutParams = lp }
        val fitK = com.primeraapp.vaistudio.core.FrameFit.scale(va, cw / ch, c?.fitAmount ?: 0f)   // ver más del cuadro (barras)
        val zoom = (c?.zoom ?: 1f) * fitK
        texture.rotation = -rot.toFloat()                                                 // Media3 gira en sentido contrario al reloj
        texture.scaleX = (if (c?.flipH == true) -1f else 1f) * zoom
        texture.scaleY = zoom
        var reframe = 0f
        if (c != null && c.reframeX != 0f && !rotated && bw > cw + 1f) {
            val fx = if (c.flipH) -c.reframeX else c.reframeX
            reframe = if (c.fitAmount > 0f) {
                com.primeraapp.vaistudio.core.FrameFit.shiftOut(fx, va, cw / ch, fitK) * cw / 2f   // igual que al exportar: sin bordes vacíos
            } else {
                com.primeraapp.vaistudio.core.ReframeMath.shiftNdc(fx, va, cw / ch) * bw / 2f * zoom
            }
        }
        val userZoom = c?.zoom ?: 1f   // igual que al exportar: el zoom del usuario se mide sobre la pantalla, sin contar el ajuste del cuadro
        texture.translationX = -(c?.panX ?: 0f) * (userZoom - 1f) * cw / 2f + reframe
        texture.translationY = -(c?.panY ?: 0f) * (userZoom - 1f) * ch / 2f
        val color = c?.color ?: ColorAdjust()
        if (color != appliedColor) {
            appliedColor = color
            texture.setLayerPaint(if (color.isNeutral) null else Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix(ColorMath.matrix(color))) })
        }
    }
}
