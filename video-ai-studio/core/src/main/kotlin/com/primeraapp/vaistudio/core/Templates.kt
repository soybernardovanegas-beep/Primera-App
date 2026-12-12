package com.primeraapp.vaistudio.core

/** Un campo de texto que el usuario debe escribir para usar la plantilla (nunca se pone texto de ejemplo en el video). */
data class TemplateField(val key: String, val label: String, val hint: String, val maxLen: Int = 40)

/** Resultado: la línea de tiempo modificada y el formato de exportación sugerido ("vertical_1080", etc.). */
data class TemplateResult(val timeline: Timeline, val format: String)

data class Template(
    val id: String, val name: String, val description: String,
    val fields: List<TemplateField>, val format: String = "vertical_1080",
)

/**
 * Plantillas = recetas sobre la línea de tiempo del usuario (textos, estilo de subtítulos, formato).
 * No traen medios propios ni música. Los textos respetan la zona segura vertical (0.14–0.65).
 */
object Templates {
    private val YELLOW = 0xFF000000L to 0xFFFFD400L
    private val RED = 0xFFFFFFFFL to 0xFFE53935L

    val all = listOf(
        Template("anuncio_oferta", "Anuncio con oferta", "Gancho arriba los primeros 3 s, oferta en los últimos 5 s y subtítulos amarillos. Formato vertical 1080p.",
            listOf(TemplateField("hook", "Gancho (máx. 6 palabras)", "¿Aún cortas lámina con tijera?", 48), TemplateField("offer", "Oferta final", "Pagas al recibir · Envío gratis", 48))),
        Template("solo_gancho", "Solo gancho", "Un texto grande arriba los primeros 3 s. Formato vertical 1080p.",
            listOf(TemplateField("hook", "Gancho", "Mira lo que hace este taladro", 48))),
        Template("youtube_titulo", "YouTube horizontal con título", "Título arriba los primeros 3 s, subtítulos blancos y formato horizontal 1080p.",
            listOf(TemplateField("title", "Título", "Cómo cortar lámina con un taladro", 48)), format = "horizontal_1080"),
        Template("demo_limpia", "Demostración limpia", "Sin textos fijos: subtítulos blancos pequeños y formato vertical 1080p.", emptyList()),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    fun apply(t: Timeline, template: Template, inputs: Map<String, String>): TemplateResult {
        require(t.clips.isNotEmpty()) { "Importa un video primero." }
        for (f in template.fields) require(!inputs[f.key].isNullOrBlank()) { "Falta: ${f.label}" }
        val total = t.totalMs
        var r = t.copy(texts = t.texts)
        fun text(key: String, start: Long, end: Long, y: Float, colors: Pair<Long, Long>) {
            val s = start.coerceIn(0, total - 1)
            val e = end.coerceIn(s + 300, total)
            r = TimelineOps.addText(r, TextOverlay(text = inputs.getValue(key).trim().take(template.fields.first { it.key == key }.maxLen), startMs = s, endMs = e, yFraction = y, textColor = colors.first, bgColor = colors.second))
        }
        when (template.id) {
            "anuncio_oferta" -> {
                text("hook", 0, minOf(3000, total), 0.2f, YELLOW)
                text("offer", maxOf(0, total - 5000), total, 0.2f, RED)
                r = TimelineOps.setSubtitleStyle(r, r.subtitleStyle.copy(sizePx = 60, textColor = YELLOW.first, bgColor = YELLOW.second))
            }
            "solo_gancho" -> text("hook", 0, minOf(3000, total), 0.2f, YELLOW)
            "youtube_titulo" -> {
                text("title", 0, minOf(3000, total), 0.2f, YELLOW)
                r = TimelineOps.setSubtitleStyle(r, r.subtitleStyle.copy(sizePx = 48, textColor = 0xFF000000, bgColor = 0xFFFFFFFF))
            }
            "demo_limpia" -> r = TimelineOps.setSubtitleStyle(r, r.subtitleStyle.copy(sizePx = 48, textColor = 0xFF000000, bgColor = 0xFFFFFFFF))
        }
        return TemplateResult(r, template.format)
    }

    // ---- plantillas del usuario ----
    /** Convierte los textos y el estilo de subtítulos del video actual en una plantilla reutilizable. Los textos se vuelven campos a rellenar. */
    fun capture(t: Timeline, name: String, format: String): UserTemplate {
        require(name.isNotBlank()) { "Ponle un nombre a la plantilla." }
        val total = t.totalMs
        val slots = t.texts.sortedBy { it.startMs }.map { o ->
            val fromEnd = o.startMs > total / 2
            TemplateSlot(label = o.text.take(40), fromEnd = fromEnd,
                offsetMs = if (fromEnd) (total - o.endMs).coerceAtLeast(0) else o.startMs,
                durationMs = o.endMs - o.startMs, yFraction = o.yFraction, textColor = o.textColor, bgColor = o.bgColor, sizePx = o.sizePx)
        }
        return UserTemplate(name = name.trim().take(40), format = format, slots = slots, subtitleStyle = t.subtitleStyle)
    }

    fun applyUser(t: Timeline, u: UserTemplate, texts: List<String>): TemplateResult {
        require(t.clips.isNotEmpty()) { "Importa un video primero." }
        require(texts.size == u.slots.size && texts.all { it.isNotBlank() }) { "Escribe el texto de cada campo." }
        val total = t.totalMs
        var r = t
        u.slots.forEachIndexed { i, sl ->
            val end0 = if (sl.fromEnd) total - sl.offsetMs else sl.offsetMs + sl.durationMs
            val end = end0.coerceIn(300, total)
            val start = (end - sl.durationMs).coerceIn(0, end - 300)
            r = TimelineOps.addText(r, TextOverlay(text = texts[i].trim().take(60), startMs = start, endMs = end, sizePx = sl.sizePx,
                yFraction = sl.yFraction, textColor = sl.textColor, bgColor = sl.bgColor))
        }
        return TemplateResult(TimelineOps.setSubtitleStyle(r, u.subtitleStyle), u.format)
    }
}

data class TemplateSlot(val label: String, val fromEnd: Boolean, val offsetMs: Long, val durationMs: Long, val yFraction: Float, val textColor: Long, val bgColor: Long, val sizePx: Int = 64)

data class UserTemplate(
    val id: String = java.util.UUID.randomUUID().toString(), val name: String, val format: String,
    val slots: List<TemplateSlot>, val subtitleStyle: SubtitleStyle,
)
