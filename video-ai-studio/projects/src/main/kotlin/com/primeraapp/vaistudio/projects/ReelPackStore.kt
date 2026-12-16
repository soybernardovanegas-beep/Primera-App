package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.ReelPack
import com.primeraapp.vaistudio.core.SubtitleShape
import com.primeraapp.vaistudio.core.SubtitleStyle
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Paquetes de estilo para reels: un archivo JSON en el teléfono (escritura atómica). Un archivo dañado se ignora. */
class ReelPackStore(private val file: File) {
    fun list(): List<ReelPack> = try {
        if (!file.exists()) emptyList() else {
            val a = JSONArray(file.readText())
            (0 until a.length()).mapNotNull { runCatching { parse(a.getJSONObject(it)) }.getOrNull() }
        }
    } catch (e: Exception) { emptyList() }

    fun save(p: ReelPack) = write(list().filter { it.id != p.id } + p)
    fun delete(id: String) = write(list().filter { it.id != id })

    private fun write(all: List<ReelPack>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(JSONArray(all.map(::json)).toString())
        if (!tmp.renameTo(file)) { file.delete(); check(tmp.renameTo(file)) { "No pude guardar el paquete" } }
    }

    private fun json(p: ReelPack) = JSONObject().put("id", p.id).put("name", p.name).put("fit", p.fit.toDouble()).put("hook", p.hook)
        .put("music", p.musicMode).put("preset", p.presetLabel)
        .put("style", JSONObject().put("sizePx", p.style.sizePx).put("y", p.style.yFraction.toDouble()).put("fg", p.style.textColor).put("bg", p.style.bgColor)
            .put("hl", p.style.highlight).put("hlColor", p.style.highlightColor).put("font", p.style.font).put("shape", p.style.shape.name)
            .put("kw", p.style.keywords).put("kwColor", p.style.keywordColor).put("anim", p.style.anim.name))

    private fun parse(o: JSONObject): ReelPack {
        val s = o.getJSONObject("style")
        return ReelPack(
            o.getString("id"), o.getString("name"),
            SubtitleStyle(s.getInt("sizePx"), s.getDouble("y").toFloat(), s.getLong("fg"), s.getLong("bg"), s.optBoolean("hl", false), s.optLong("hlColor", 0xFFE53935),
                s.optString("font", com.primeraapp.vaistudio.core.SubtitleFonts.DEFAULT),
                runCatching { SubtitleShape.valueOf(s.optString("shape", "ROUNDED")) }.getOrDefault(SubtitleShape.ROUNDED),
                s.optBoolean("kw", false), s.optLong("kwColor", 0xFFFFD400),
                runCatching { com.primeraapp.vaistudio.core.SubtitleAnim.valueOf(s.optString("anim", "NONE")) }.getOrDefault(com.primeraapp.vaistudio.core.SubtitleAnim.NONE)),
            o.optDouble("fit", 0.5).toFloat().coerceIn(0f, 1f), o.optBoolean("hook", false), o.optString("music", "none"), o.optString("preset", ""),
        )
    }
}
