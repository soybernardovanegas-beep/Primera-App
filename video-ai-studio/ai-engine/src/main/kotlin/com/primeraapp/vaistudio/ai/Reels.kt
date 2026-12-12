package com.primeraapp.vaistudio.ai

import org.json.JSONObject

/** Un reel propuesto por la IA: tramo en ms de la línea de tiempo, con título y motivo. */
data class ReelPick(val startMs: Long, val endMs: Long, val title: String, val reason: String)

/** Valida lo que responde el servicio: no se confía en él (rangos dentro del video, mínimo 3 s, sin solapes, textos acotados). */
object ReelParser {
    fun parse(json: JSONObject, durationMs: Long, maxCount: Int): List<ReelPick> {
        val arr = json.optJSONArray("reels") ?: return emptyList()
        val out = mutableListOf<ReelPick>()
        for (i in 0 until arr.length()) {
            if (out.size >= maxCount) break
            val o = arr.optJSONObject(i) ?: continue
            if (!o.has("startMs") || !o.has("endMs")) continue
            val s = o.optLong("startMs", -1).coerceAtLeast(0)
            val e = o.optLong("endMs", -1).coerceAtMost(durationMs)
            if (e - s < 3_000) continue
            if (out.any { s < it.endMs && e > it.startMs }) continue
            out += ReelPick(
                s, e,
                o.optString("title", "").trim().take(80).ifEmpty { "Reel ${out.size + 1}" },
                o.optString("reason", "").trim().take(200),
            )
        }
        return out
    }
}
