package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.Timeline
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ProjectMeta(
    val id: String,
    val name: String,
    val updatedAt: Long,
    val clipCount: Int,
    val durationMs: Long,
)

data class LoadedProject(val meta: ProjectMeta, val timeline: Timeline, val presetKey: String?)

/**
 * Un proyecto = un archivo JSON en [dir]. Se escribe a un temporal y se renombra, así un corte
 * de batería durante el guardado nunca deja un proyecto a medias.
 */
class ProjectStore(private val dir: File, private val clock: () -> Long = System::currentTimeMillis) {
    init { dir.mkdirs() }

    private fun file(id: String) = File(dir, "$id.json")

    fun create(name: String): String = UUID.randomUUID().toString().also { save(it, name, Timeline(), null) }

    fun save(id: String, name: String, timeline: Timeline, presetKey: String?) {
        val json = JSONObject()
            .put("id", id).put("name", name).put("updatedAt", clock()).put("presetKey", presetKey ?: JSONObject.NULL)
            .put("timeline", TimelineJson.toJson(timeline))
        val tmp = File(dir, "$id.json.tmp")
        tmp.writeText(json.toString())
        if (!tmp.renameTo(file(id))) { file(id).delete(); check(tmp.renameTo(file(id))) { "No pude guardar el proyecto" } }
    }

    fun load(id: String): LoadedProject? = runCatching { parse(file(id)) }.getOrNull()

    /** Más reciente primero. Los archivos dañados se ignoran. */
    fun list(): List<ProjectMeta> =
        (dir.listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
            .mapNotNull { runCatching { parse(it).meta }.getOrNull() }
            .sortedByDescending { it.updatedAt }

    fun rename(id: String, name: String) {
        val p = load(id) ?: return
        save(id, name, p.timeline, p.presetKey)
    }

    fun duplicate(id: String): String? {
        val p = load(id) ?: return null
        val newId = UUID.randomUUID().toString()
        save(newId, p.meta.name + " (copia)", p.timeline, p.presetKey)
        return newId
    }

    fun delete(id: String) { file(id).delete() }

    private fun parse(f: File): LoadedProject {
        val o = JSONObject(f.readText())
        val t = TimelineJson.fromJson(o.getJSONObject("timeline"))
        return LoadedProject(
            ProjectMeta(o.getString("id"), o.getString("name"), o.getLong("updatedAt"), t.clips.size, t.totalMs),
            t,
            if (o.isNull("presetKey")) null else o.getString("presetKey"),
        )
    }
}
