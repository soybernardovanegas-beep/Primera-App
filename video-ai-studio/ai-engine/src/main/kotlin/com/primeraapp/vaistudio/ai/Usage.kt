package com.primeraapp.vaistudio.ai

import org.json.JSONObject

/** Uso diario de una persona. [remaining] null = sin límite. */
data class Usage(val name: String, val items: List<Item>) {
    data class Item(val label: String, val used: Int, val limit: Int?, val remaining: Int?)

    fun describe(): String = items.joinToString("\n") { i ->
        "${i.label}: ${if (i.limit == null) "${i.used} hoy (sin límite)" else "${i.used} de ${i.limit} (quedan ${i.remaining})"}"
    }

    companion object {
        private val LABELS = listOf("transcribe" to "Subtítulos", "assistant" to "Asistente", "generate" to "Generador")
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
