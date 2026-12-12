package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.SubtitleStyle
import com.primeraapp.vaistudio.core.TemplateSlot
import com.primeraapp.vaistudio.core.UserTemplate
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Plantillas del usuario: un archivo JSON en el teléfono (escritura atómica). Un archivo dañado se ignora, no rompe la app. */
class TemplateStore(private val file: File) {
    fun list(): List<UserTemplate> = try {
        if (!file.exists()) emptyList() else {
            val a = JSONArray(file.readText())
            (0 until a.length()).mapNotNull { runCatching { parse(a.getJSONObject(it)) }.getOrNull() }
        }
    } catch (e: Exception) { emptyList() }

    fun save(t: UserTemplate) = write(list().filter { it.id != t.id } + t)
    fun delete(id: String) = write(list().filter { it.id != id })

    private fun write(all: List<UserTemplate>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(JSONArray(all.map(::json)).toString())
        if (!tmp.renameTo(file)) { file.delete(); check(tmp.renameTo(file)) { "No pude guardar la plantilla" } }
    }

    private fun json(t: UserTemplate) = JSONObject().put("id", t.id).put("name", t.name).put("format", t.format)
        .put("sub", JSONObject().put("sizePx", t.subtitleStyle.sizePx).put("y", t.subtitleStyle.yFraction.toDouble())
            .put("fg", t.subtitleStyle.textColor).put("bg", t.subtitleStyle.bgColor)
            .put("font", t.subtitleStyle.font).put("shape", t.subtitleStyle.shape.name).put("hl", t.subtitleStyle.highlight).put("hlColor", t.subtitleStyle.highlightColor))
        .put("slots", JSONArray(t.slots.map { s -> JSONObject().put("label", s.label).put("fromEnd", s.fromEnd).put("offsetMs", s.offsetMs)
            .put("durationMs", s.durationMs).put("y", s.yFraction.toDouble()).put("fg", s.textColor).put("bg", s.bgColor).put("sizePx", s.sizePx) }))

    private fun parse(o: JSONObject): UserTemplate {
        val sub = o.getJSONObject("sub"); val sl = o.getJSONArray("slots")
        return UserTemplate(o.getString("id"), o.getString("name"), o.getString("format"),
            (0 until sl.length()).map { i -> sl.getJSONObject(i).let { s ->
                TemplateSlot(s.getString("label"), s.getBoolean("fromEnd"), s.getLong("offsetMs"), s.getLong("durationMs"),
                    s.getDouble("y").toFloat(), s.getLong("fg"), s.getLong("bg"), s.optInt("sizePx", 64)) } },
            SubtitleStyle(sub.getInt("sizePx"), sub.getDouble("y").toFloat(), sub.getLong("fg"), sub.getLong("bg"),
                sub.optBoolean("hl", false), sub.optLong("hlColor", 0xFFE53935),
                sub.optString("font", com.primeraapp.vaistudio.core.SubtitleFonts.DEFAULT),
                runCatching { com.primeraapp.vaistudio.core.SubtitleShape.valueOf(sub.optString("shape", "RECT")) }.getOrDefault(com.primeraapp.vaistudio.core.SubtitleShape.RECT)))
    }
}
