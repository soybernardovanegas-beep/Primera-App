package com.primeraapp.vaistudio.ai

import org.json.JSONObject

/** Uso diario de una persona. [remaining] null = sin límite. */
data class Usage(val name: String, val items: List<Item>) {
    data class Item(val label: String, val used: Int, val limit: Int?, val remaining: Int?)

    fun describe(): String = items.joinToString("\n") { i ->
        "${if (isNearLimit(i.used, i.limit)) "⚠ " else ""}${i.label}: ${if (i.limit == null) "${i.used} hoy (sin límite)" else "${i.used} de ${i.limit} (quedan ${i.remaining})"}"
    }

    /** Textos de aviso para lo que ya va en 80 % del límite diario o más. Vacío si todo va holgado. */
    fun warnings(): List<String> = items.filter { isNearLimit(it.used, it.limit) }.map { i ->
        if (i.used >= (i.limit ?: Int.MAX_VALUE)) "${i.label}: ya llegaste al límite de hoy (${i.limit})." else "${i.label}: llevas ${i.used} de ${i.limit}, cerca del límite de hoy."
    }

    companion object {
        /** true si ya se usó el 80 % o más de un límite (los que no tienen límite nunca avisan). */
        fun isNearLimit(used: Int, limit: Int?): Boolean = limit != null && limit > 0 && used * 5 >= limit * 4

        private val LABELS = listOf("transcribe" to "Subtítulos", "assistant" to "Asistente", "generate" to "Generador", "image" to "Imágenes IA")
        fun parse(o: JSONObject): Usage {
            val k = o.getJSONObject("kinds")
            return Usage(o.optString("name", ""), LABELS.mapNotNull { (key, label) ->
                k.optJSONObject(key)?.let { x ->
                    Item(label, x.optInt("used", 0), if (x.isNull("limit")) null else x.getInt("limit"), if (x.isNull("remaining")) null else x.getInt("remaining"))
                }
            })
        }
    }
}
