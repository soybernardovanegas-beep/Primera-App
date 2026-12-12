package com.primeraapp.vaistudio.ai

import org.json.JSONObject

/** Acciones que el asistente puede proponer. Lista cerrada: coincide con lo que la app sabe hacer. */
sealed interface AssistantAction {
    fun describe(): String

    data class RemoveSilences(val sensitivity: Float, val minSilenceMs: Long) : AssistantAction {
        override fun describe() = "Quitar silencios de más de ${"%.1f".format(minSilenceMs / 1000.0)} s (sensibilidad ${(sensitivity * 100).toInt()} %)"
    }
    data object AddSubtitles : AssistantAction {
        override fun describe() = "Generar subtítulos automáticos (envía el audio a tu servicio)"
    }
    data class SetSpeed(val speed: Float) : AssistantAction {
        override fun describe() = "Velocidad de todos los clips: ${speed}x"
    }
    data class SetVolume(val volume: Float) : AssistantAction {
        override fun describe() = "Volumen de todos los clips: ${(volume * 100).toInt()} %"
    }
    data object MuteOriginal : AssistantAction {
        override fun describe() = "Silenciar el audio original de todos los clips"
    }
    data class TrimToDuration(val seconds: Int) : AssistantAction {
        override fun describe() = "Dejar el video en máximo $seconds s (se recorta el final)"
    }
    data class SetFormat(val format: String) : AssistantAction {
        override fun describe() = "Formato de exportación: " + when (format) {
            "vertical_720" -> "720p vertical"; "vertical_1080" -> "1080p vertical (TikTok/Reels/Shorts)"; else -> "1080p horizontal"
        }
    }
    data class SubtitleStyleChange(val style: String?, val size: String?) : AssistantAction {
        override fun describe() = "Estilo de subtítulos:" + (style?.let { " $it" } ?: "") + (size?.let { ", tamaño $it" } ?: "")
    }
    data class AddText(val text: String, val startSec: Double, val endSec: Double, val position: String) : AssistantAction {
        override fun describe() = "Texto \"$text\" de ${"%.1f".format(startSec)} s a ${"%.1f".format(endSec)} s (${when (position) { "top" -> "arriba"; "bottom" -> "abajo"; else -> "centro" }})"
    }
}

data class AssistantPlan(val actions: List<AssistantAction>, val unsupported: List<String>) {
    val sendsAudio get() = actions.any { it is AssistantAction.AddSubtitles }
}

/** Valida lo que responde el servicio. No se confía en él: valores acotados, tipos desconocidos descartados. */
object AssistantParser {
    const val MAX_ACTIONS = 8
    private val FORMATS = setOf("vertical_720", "vertical_1080", "horizontal_1080")
    private val STYLES = setOf("amarillo", "rojo", "negro", "blanco")
    private val SIZES = setOf("pequeño", "medio", "grande")
    private val POSITIONS = setOf("top", "center", "bottom")

    fun parse(json: JSONObject): AssistantPlan {
        val actions = mutableListOf<AssistantAction>()
        val unsupported = mutableListOf<String>()
        val arr = json.optJSONArray("actions")
        for (i in 0 until (arr?.length() ?: 0)) {
            val o = arr!!.optJSONObject(i) ?: continue
            val a = action(o)
            if (a != null) actions += a else unsupported += "Acción no reconocida: ${o.optString("type").take(40)}"
        }
        json.optJSONArray("unsupported")?.let { u ->
            for (i in 0 until u.length()) u.optString(i, "").trim().take(160).takeIf { it.isNotEmpty() && it != "null" }?.let(unsupported::add)
        }
        return AssistantPlan(actions.take(MAX_ACTIONS), unsupported.take(6))
    }

    private fun JSONObject.num(k: String, lo: Double, hi: Double, d: Double): Double =
        if (isNull(k) || !has(k)) d else optDouble(k, d).takeIf { !it.isNaN() }?.coerceIn(lo, hi) ?: d

    private fun JSONObject.str(k: String): String? = if (isNull(k) || !has(k)) null else optString(k).trim().takeIf { it.isNotEmpty() }

    private fun action(o: JSONObject): AssistantAction? = when (o.optString("type")) {
        "remove_silences" -> AssistantAction.RemoveSilences(o.num("sensitivity", 0.0, 1.0, 0.5).toFloat(), o.num("minSilenceMs", 300.0, 3000.0, 600.0).toLong())
        "add_subtitles" -> AssistantAction.AddSubtitles
        "set_speed" -> AssistantAction.SetSpeed(o.num("speed", 0.25, 4.0, 1.0).toFloat())
        "set_volume" -> AssistantAction.SetVolume(o.num("volume", 0.0, 2.0, 1.0).toFloat())
        "mute_original" -> AssistantAction.MuteOriginal
        "trim_to_duration" -> AssistantAction.TrimToDuration(o.num("seconds", 1.0, 600.0, 30.0).toInt())
        "set_format" -> o.str("format")?.takeIf { it in FORMATS }?.let { AssistantAction.SetFormat(it) }
        "subtitle_style" -> {
            val st = o.str("style")?.takeIf { it in STYLES }
            val sz = o.str("size")?.takeIf { it in SIZES }
            if (st == null && sz == null) null else AssistantAction.SubtitleStyleChange(st, sz)
        }
        "add_text" -> o.str("text")?.take(60)?.let { t ->
            val start = o.num("startSec", 0.0, 36000.0, 0.0)
            val end = maxOf(o.num("endSec", 0.0, 36000.0, start + 3), start + 0.5)
            AssistantAction.AddText(t, start, end, o.str("position")?.takeIf { it in POSITIONS } ?: "center")
        }
        else -> null
    }
}

data class GeneratedContent(
    val hooks: List<String>, val script: String, val ctas: List<String>, val onScreenTexts: List<String>,
    val titles: List<String>, val description: String, val hashtags: List<String>,
)

object ContentParser {
    private fun list(o: JSONObject, k: String, max: Int): List<String> {
        val a = o.optJSONArray(k) ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optString(it, "").trim().takeIf { s -> s.isNotEmpty() && s != "null" } }.take(max)
    }
    fun parse(o: JSONObject) = GeneratedContent(
        list(o, "hooks", 5), o.optString("script", "").trim().take(2000), list(o, "ctas", 5), list(o, "onScreenTexts", 8).map { it.take(60) },
        list(o, "titles", 5), o.optString("description", "").trim().take(400), list(o, "hashtags", 12).map { it.removePrefix("#").replace(" ", "") },
    )
}
