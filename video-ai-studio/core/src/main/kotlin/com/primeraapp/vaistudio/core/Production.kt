package com.primeraapp.vaistudio.core

import java.text.Normalizer
import java.util.UUID
import kotlin.math.roundToLong

/** Punto con nombre en la línea de tiempo (ms de la línea de tiempo). */
data class Marker(val id: String = UUID.randomUUID().toString(), val ms: Long, val name: String)

object MarkerOps {
    fun add(t: Timeline, ms: Long, name: String): Timeline {
        val at = ms.coerceIn(0, t.totalMs)
        return t.copy(markers = (t.markers + Marker(ms = at, name = name.ifBlank { "Marcador ${t.markers.size + 1}" })).sortedBy { it.ms })
    }
    fun remove(t: Timeline, id: String) = t.copy(markers = t.markers.filterNot { it.id == id })
    /** Divide la línea de tiempo en cada marcador (los muy cerca de un borde no cortan). */
    fun splitAtMarkers(t: Timeline): Timeline = t.markers.map { it.ms }.distinct().fold(t) { acc, ms -> TimelineOps.splitAt(acc, ms) }
}

/** Estilo de un clip (color, encuadre, efectos) para copiarlo a otros. No incluye tiempos, velocidad, volumen ni archivo. */
data class ClipStyle(val color: ColorAdjust, val zoom: Float, val panX: Float, val panY: Float, val reframeX: Float, val fitAmount: Float, val flipH: Boolean, val fx: ClipFx)

object StyleOps {
    fun copy(c: TimelineClip) = ClipStyle(c.color, c.zoom, c.panX, c.panY, c.reframeX, c.fitAmount, c.flipH, c.fx)
    fun paste(t: Timeline, s: ClipStyle, ids: Set<String>): Timeline =
        t.copy(clips = t.clips.map { if (it.id in ids) it.copy(color = s.color, zoom = s.zoom, panX = s.panX, panY = s.panY, reframeX = s.reframeX, fitAmount = s.fitAmount, flipH = s.flipH, fx = s.fx) else it })
}

object GroupOps {
    fun delete(t: Timeline, ids: Set<String>) = t.copy(clips = t.clips.filterNot { it.id in ids })
    fun speed(t: Timeline, ids: Set<String>, v: Float) = t.copy(clips = t.clips.map { if (it.id in ids) it.copy(speed = v.coerceIn(TimelineOps.MIN_SPEED, TimelineOps.MAX_SPEED)) else it })
    fun volume(t: Timeline, ids: Set<String>, v: Float) = t.copy(clips = t.clips.map { if (it.id in ids) it.copy(volume = v.coerceIn(0f, 2f)) else it })
    fun muted(t: Timeline, ids: Set<String>, m: Boolean) = t.copy(clips = t.clips.map { if (it.id in ids) it.copy(muted = m) else it })
    /** Mueve los clips elegidos (en su orden) al inicio o al final. */
    fun moveToEdge(t: Timeline, ids: Set<String>, toStart: Boolean): Timeline {
        val (a, b) = t.clips.partition { it.id in ids }
        return t.copy(clips = if (toStart) a + b else b + a)
    }
}

object RampOps {
    /** Rampa de velocidad: divide el clip en [steps] tramos iguales del original y da a cada uno una velocidad entre [from] y [to]. */
    fun ramp(t: Timeline, clipId: String, from: Float, to: Float, steps: Int = 6): Timeline {
        val i = t.clips.indexOfFirst { it.id == clipId }; if (i < 0) return t
        val c = t.clips[i]; val n = steps.coerceIn(2, 12)
        if (c.sourceLengthMs / n < TimelineOps.MIN_CLIP_MS) return t
        val parts = (0 until n).map { k ->
            val s = c.startMs + (c.sourceLengthMs * k.toDouble() / n).roundToLong()
            val e = if (k == n - 1) c.endMs else c.startMs + (c.sourceLengthMs * (k + 1).toDouble() / n).roundToLong()
            val sp = (from + (to - from) * (k.toFloat() / (n - 1))).coerceIn(TimelineOps.MIN_SPEED, TimelineOps.MAX_SPEED)
            // los fundidos del clip original solo quedan en su primer y último tramo
            val fx = c.fx.copy(fadeInMs = if (k == 0) c.fx.fadeInMs else 0, fadeOutMs = if (k == n - 1) c.fx.fadeOutMs else 0)
            c.copy(id = UUID.randomUUID().toString(), startMs = s, endMs = e, speed = sp, fx = fx)
        }
        return t.copy(clips = t.clips.toMutableList().apply { removeAt(i); addAll(i, parts) })
    }
}

/** Precios y datos REALES que escribe el usuario. Nada se inventa: lo que queda vacío no se pone en pantalla. */
data class AdSpec(
    val hook: String, val unitPrice: Long? = null, val combo2: Long? = null, val combo3: Long? = null,
    val freeShipping: Boolean = false, val cashOnDelivery: Boolean = false, val guaranteeDays: Int = 0, val cta: String = "",
)

object AdBuilder {
    const val HOOK_ID = "ad-hook"
    const val SAFE_TOP = 0.14f
    const val SAFE_BOTTOM = 0.65f
    fun money(v: Long): String = "$" + "%,d".format(java.util.Locale.US, v).replace(',', '.')

    /** Ahorro de un combo de [n] unidades; null si el combo no es realmente más barato (no se afirma ahorro). */
    fun savings(unit: Long, combo: Long, n: Int): Long? = (unit * n - combo).takeIf { it > 0 }

    data class Result(val timeline: Timeline, val warnings: List<String>)

    fun build(base: Timeline, s: AdSpec): Result {
        val warn = mutableListOf<String>()
        val total = base.totalMs
        val texts = mutableListOf<TextOverlay>()
        fun add(id: String, text: String, from: Long, size: Int, y: Float, fg: Long, bg: Long, anim: TextAnim) { texts += TextOverlay(id = id, text = text, startMs = from, endMs = total, sizePx = size, yFraction = y, textColor = fg, bgColor = bg, anim = anim) }
        if (total < 8000) return Result(base, listOf("El video debe durar al menos 8 s para armar el anuncio."))
        if (s.hook.isNotBlank()) texts += TextOverlay(id = HOOK_ID, text = s.hook.trim().take(60), startMs = 0, endMs = 3000, sizePx = 72, yFraction = 0.24f, textColor = 0xFF000000, bgColor = 0xFFFFD400, anim = TextAnim.POP)
        else warn += "Falta el gancho (primeros 3 s)."
        val offerFrom = total - if (total >= 12000) 6000L else 5000L
        val prices = buildList {
            s.unitPrice?.let { add("1 por ${money(it)}") }
            s.combo2?.let { add("2 por ${money(it)}") }
            s.combo3?.let { add("3 por ${money(it)}") }
        }
        if (prices.isEmpty()) warn += "No hay precios: el anuncio saldrá sin oferta."
        else add("ad-price", prices.joinToString(" · "), offerFrom, 60, 0.20f, 0xFFFFFFFF, 0xFFE53935, TextAnim.SLIDE)
        val u = s.unitPrice
        if (u != null) {
            val parts = listOf(2 to s.combo2, 3 to s.combo3).mapNotNull { (n, c) ->
                if (c == null) null else savings(u, c, n)?.let { "Combo $n: ahorras ${money(it)}" }.also { if (it == null) warn += "El combo de $n (${money(c)}) no es más barato que $n sueltos (${money(u * n)}): no se muestra ahorro." }
            }
            if (parts.isNotEmpty()) add("ad-save", parts.joinToString(" · "), offerFrom, 48, 0.29f, 0xFF000000, 0xFFFFD400, TextAnim.FADE)
        } else if (s.combo2 != null || s.combo3 != null) warn += "Sin precio de 1 unidad no se puede calcular el ahorro de los combos."
        val closeFrom = total - 3000
        if (s.cta.isNotBlank()) add("ad-cta", s.cta.trim().take(60), closeFrom, 56, 0.46f, 0xFF000000, 0xFFFFD400, TextAnim.FADE)
        val ship = listOfNotNull("Envío gratis".takeIf { s.freeShipping }, "Pagas al recibir".takeIf { s.cashOnDelivery }).joinToString(" · ")
        if (ship.isNotEmpty()) add("ad-ship", ship, closeFrom, 44, 0.54f, 0xFFFFFFFF, 0xFF1E1E1E, TextAnim.FADE)
        if (s.guaranteeDays > 0) add("ad-guar", "Garantía ${s.guaranteeDays} días", closeFrom, 44, 0.61f, 0xFFFFFFFF, 0xFF1E1E1E, TextAnim.FADE)
        val kept = base.texts.filterNot { it.id.startsWith("ad-") }
        return Result(base.copy(texts = kept + texts), warn)
    }
}

object Variants {
    data class Variant(val name: String, val timeline: Timeline)

    fun slug(s: String, max: Int = 24): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), "-").trim('-').take(max).trim('-').ifEmpty { "v" }

    /** Una variante por gancho. Con [reorder], cada variante rota el orden de los clips después del primero (el primero abre el video). */
    fun make(base: Timeline, angle: String, hooks: List<String>, reorder: Boolean, firstNumber: Int = 1): List<Variant> =
        hooks.map { it.trim() }.filter { it.isNotEmpty() }.mapIndexed { i, hook ->
            var t = base
            val has = t.texts.any { it.id == AdBuilder.HOOK_ID }
            t = if (has) t.copy(texts = t.texts.map { if (it.id == AdBuilder.HOOK_ID) it.copy(text = hook.take(60)) else it })
            else t.copy(texts = t.texts + TextOverlay(id = AdBuilder.HOOK_ID, text = hook.take(60), startMs = 0, endMs = minOf(3000, t.totalMs), sizePx = 72, yFraction = 0.24f, textColor = 0xFF000000, bgColor = 0xFFFFD400, anim = TextAnim.POP))
            if (reorder && t.clips.size > 2) {
                val rest = t.clips.drop(1); val k = i % rest.size
                t = t.copy(clips = listOf(t.clips.first()) + rest.drop(k) + rest.take(k))
            }
            Variant("AD${firstNumber + i}-${slug(angle)}-${slug(hook)}", t)
        }
}

object Review {
    enum class Sev { ERROR, WARN, INFO }
    data class Finding(val sev: Sev, val text: String)

    /** [meanDb]/[peakDb]: volumen medido por clip (id → dB), si se midió. */
    fun check(t: Timeline, missing: (TimelineClip) -> Boolean, meanDb: Map<String, Double> = emptyMap(), peakDb: Map<String, Double> = emptyMap()): List<Finding> {
        val out = mutableListOf<Finding>()
        if (t.clips.isEmpty()) return listOf(Finding(Sev.ERROR, "No hay clips."))
        t.clips.filter(missing).forEach { out += Finding(Sev.ERROR, "No encuentro el archivo de «${it.name}»: ubícalo antes de exportar.") }
        t.pips.filter { p -> p.uri.isBlank() }.forEach { out += Finding(Sev.ERROR, "La capa «${it.name}» no tiene archivo.") }
        t.clips.forEachIndexed { i, c -> if (c.durationMs < 700) out += Finding(Sev.WARN, "El clip ${i + 1} («${c.name}») dura menos de 0,7 s.") }
        val subs = t.subtitles.sortedBy { it.startMs }
        subs.forEach { c ->
            val secs = (c.endMs - c.startMs) / 1000.0
            if (secs > 0 && c.text.length / secs > 20) out += Finding(Sev.WARN, "Subtítulo muy rápido para leer (${(c.text.length / secs).toInt()} letras/s): «${c.text.take(30)}…»")
            if (c.text.length > 84) out += Finding(Sev.WARN, "Subtítulo muy largo (${c.text.length} letras): «${c.text.take(30)}…»")
        }
        subs.zipWithNext().filter { (a, b) -> b.startMs < a.endMs }.forEach { (a, _) -> out += Finding(Sev.WARN, "Dos subtítulos se superponen cerca de ${a.startMs / 1000} s.") }
        t.texts.forEach { x ->
            val words = x.text.trim().split(Regex("\\s+")).size
            if (words > 7) out += Finding(Sev.WARN, "El texto «${x.text.take(24)}…» tiene $words palabras (mejor máximo 7 por pantalla).")
            if (x.yFraction < AdBuilder.SAFE_TOP || x.yFraction > AdBuilder.SAFE_BOTTOM) out += Finding(Sev.WARN, "El texto «${x.text.take(24)}…» queda fuera de la zona segura de Reels.")
        }
        if (t.clips.all { it.muted } && t.tracks.isEmpty() && t.audioOverride == null) out += Finding(Sev.WARN, "El video no tiene sonido.")
        t.clips.forEachIndexed { i, c ->
            meanDb[c.id]?.let { if (it < -35) out += Finding(Sev.WARN, "El audio del clip ${i + 1} suena muy bajo (${"%.0f".format(it)} dB).") }
            peakDb[c.id]?.let { if (it > -0.5) out += Finding(Sev.WARN, "El audio del clip ${i + 1} llega al máximo y puede saturar.") }
        }
        if (t.clips.size > 1) {
            val abrupt = t.clips.dropLast(1).count { it.fx.fadeOutMs == 0L && t.clips[t.clips.indexOf(it) + 1].fx.fadeInMs == 0L }
            if (abrupt == t.clips.size - 1 && t.clips.size > 4) out += Finding(Sev.INFO, "Todos los cortes son directos; es normal en anuncios rápidos, pero puedes probar una transición.")
        }
        if (out.none { it.sev != Sev.INFO }) out += Finding(Sev.INFO, "No encontré problemas.")
        return out
    }
}
