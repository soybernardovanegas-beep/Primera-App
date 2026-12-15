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
    /** Marca de trabajo del proyecto: "" (sin marca), "review", "ready" o "discarded". */
    val status: String = "",
)

data class LoadedProject(val meta: ProjectMeta, val timeline: Timeline, val presetKey: String?, val fromBackup: Boolean = false)

/**
 * Un proyecto = un archivo JSON en [dir]. Se escribe a un temporal y se renombra, así un corte
 * de batería durante el guardado nunca deja un proyecto a medias.
 */
class ProjectStore(private val dir: File, private val clock: () -> Long = System::currentTimeMillis) {
    init { dir.mkdirs() }

    private fun file(id: String) = File(dir, "$id.json")
    private fun backup(id: String) = File(dir, "$id.json.bak")

    fun create(name: String): String = UUID.randomUUID().toString().also { save(it, name, Timeline(), null) }

    fun save(id: String, name: String, timeline: Timeline, presetKey: String?) {
        val json = JSONObject()
            .put("id", id).put("name", name).put("updatedAt", clock()).put("presetKey", presetKey ?: JSONObject.NULL)
            .put("timeline", TimelineJson.toJson(timeline))
        runCatching { JSONObject(file(id).readText()).optString("status", "") }.getOrDefault("").takeIf { it.isNotEmpty() }?.let { json.put("status", it) }   // guardar no borra la marca
        val tmp = File(dir, "$id.json.tmp")
        tmp.writeText(json.toString())
        // Copia de seguridad: la versión anterior se conserva (a lo sumo una vez por minuto) por si el archivo principal queda dañado.
        runCatching {
            val cur = file(id); val bak = backup(id)
            if (cur.exists() && parse(cur).timeline.clips.isNotEmpty() && (!bak.exists() || System.currentTimeMillis() - bak.lastModified() > BACKUP_EVERY_MS))
                cur.copyTo(bak, overwrite = true)
        }
        if (!tmp.renameTo(file(id))) { file(id).delete(); check(tmp.renameTo(file(id))) { "No pude guardar el proyecto" } }
    }

    /** Abre el proyecto; si el archivo principal está dañado, intenta la copia de seguridad ([LoadedProject.fromBackup]). */
    fun load(id: String): LoadedProject? =
        runCatching { parse(file(id)) }.getOrNull()
            ?: runCatching { parse(backup(id)).copy(fromBackup = true) }.getOrNull()

    /** Más reciente primero. Los archivos dañados se ignoran. */
    fun list(): List<ProjectMeta> =
        (dir.listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
            .mapNotNull { f -> load(f.name.removeSuffix(".json"))?.meta }
            .sortedByDescending { it.updatedAt }

    fun rename(id: String, name: String) {
        val p = load(id) ?: return
        save(id, name, p.timeline, p.presetKey)
    }

    /** Cambia la marca sin tocar la línea de tiempo ni la fecha de edición. */
    fun setStatus(id: String, status: String) {
        val f = file(id); if (!f.exists()) return
        val o = JSONObject(f.readText())
        if (status.isEmpty()) o.remove("status") else o.put("status", status)
        val tmp = File(dir, "$id.json.tmp"); tmp.writeText(o.toString())
        if (!tmp.renameTo(f)) { f.delete(); check(tmp.renameTo(f)) { "No pude guardar la marca" } }
    }

    fun duplicate(id: String): String? {
        val p = load(id) ?: return null
        val newId = UUID.randomUUID().toString()
        save(newId, p.meta.name + " (copia)", p.timeline, p.presetKey)
        return newId
    }

    fun delete(id: String) { file(id).delete(); backup(id).delete(); File(dir, "$id.json.tmp").delete() }

    private fun parse(f: File): LoadedProject {
        val o = JSONObject(f.readText())
        val t = TimelineJson.fromJson(o.getJSONObject("timeline"))
        return LoadedProject(
            ProjectMeta(o.getString("id"), o.getString("name"), o.getLong("updatedAt"), t.clips.size, t.totalMs, o.optString("status", "")),
            t,
            if (o.isNull("presetKey")) null else o.getString("presetKey"),
        )
    }

    private companion object { const val BACKUP_EVERY_MS = 60_000L }
}
