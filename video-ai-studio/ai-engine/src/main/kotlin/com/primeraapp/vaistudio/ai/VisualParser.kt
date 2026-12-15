package com.primeraapp.vaistudio.ai

import com.primeraapp.vaistudio.core.VisualPlan
import com.primeraapp.vaistudio.core.Visuals
import org.json.JSONObject

/** Valida lo que responde el servicio para las imágenes: tiempos dentro del video, descripciones razonables, separadas entre sí. */
object VisualParser {
    fun parse(json: JSONObject, durationMs: Long, max: Int): List<VisualPlan> {
        val arr = json.optJSONArray("visuals") ?: return emptyList()
        val plans = mutableListOf<VisualPlan>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val prompt = o.optString("prompt", "").trim().replace(Regex("\\s+"), " ")
            val s = o.optLong("startMs", -1); val e = o.optLong("endMs", -1)
            if (prompt.length < 8 || prompt.length > 800 || s < 0 || s >= durationMs || e <= s) continue
            plans += VisualPlan(s, minOf(e, durationMs), prompt)
        }
        return Visuals.fit(plans, durationMs, max)
    }

    /** Bytes de la imagen que devuelve /image. Falla con un mensaje claro si no es una imagen. */
    fun decodeImage(json: JSONObject): ByteArray {
        val data = json.optString("data", "")
        if (data.isEmpty()) throw TranscriptionException("El servicio no devolvió la imagen.")
        val bytes = try { java.util.Base64.getDecoder().decode(data) } catch (e: IllegalArgumentException) { throw TranscriptionException("La imagen llegó dañada.") }
        if (bytes.size < 100) throw TranscriptionException("La imagen llegó vacía.")
        return bytes
    }
}
