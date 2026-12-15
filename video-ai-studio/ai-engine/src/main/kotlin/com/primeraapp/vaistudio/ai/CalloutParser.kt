package com.primeraapp.vaistudio.ai

import com.primeraapp.vaistudio.core.Callout
import org.json.JSONObject

/** Valida lo que responde el servicio para los textos animados: tiempos dentro del video, texto corto, tipos conocidos, separados entre sí. */
object CalloutParser {
    private val KINDS = setOf("dato", "idea", "seccion")

    fun parse(json: JSONObject, durationMs: Long, max: Int): List<Callout> {
        val arr = json.optJSONArray("callouts") ?: return emptyList()
        val items = mutableListOf<Callout>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text", "").trim().replace(Regex("\\s+"), " ")
            val s = o.optLong("startMs", -1); val e = o.optLong("endMs", -1)
            if (text.isEmpty() || text.length > 24 || s < 0 || s >= durationMs || e <= s) continue
            items += Callout(s, minOf(e, durationMs), text, o.optString("kind", "idea").lowercase().let { if (it in KINDS) it else "idea" })
        }
        return com.primeraapp.vaistudio.core.Callouts.spaced(items, max)
    }
}
