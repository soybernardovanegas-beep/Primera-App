package com.primeraapp.vaistudio.core

/** Parte líneas largas para los textos que se queman en el video. Nunca devuelve un texto vacío: un overlay vacío crea una imagen de 0 px y rompe la exportación. */
object TextWrap {
    const val NBSP = "\u00A0"

    fun wrap(text: String, max: Int = 22): String = text.split('\n').joinToString("\n") { raw ->
        val lines = mutableListOf<String>(); var line = ""
        for (w in raw.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            if (line.isEmpty()) line = w
            else if (line.length + 1 + w.length <= max) line += " $w"
            else { lines += line; line = w }
        }
        if (line.isNotEmpty()) lines += line
        lines.joinToString("\n")
    }

    /** Como [wrap], pero si el resultado queda en blanco devuelve un espacio duro (ocupa ancho, así la imagen nunca mide 0). */
    fun safe(text: String, max: Int = 22): String = wrap(text, max).ifBlank { NBSP }
}
