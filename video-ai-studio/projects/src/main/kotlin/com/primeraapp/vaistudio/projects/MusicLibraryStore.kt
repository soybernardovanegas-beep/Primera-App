package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.MusicTrack
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Biblioteca de música del usuario: una carpeta con las canciones y un índice JSON (escritura atómica). Un índice dañado se ignora. */
class MusicLibraryStore(val dir: File) {
    private val index get() = File(dir, "indice.json")

    fun list(): List<MusicTrack> = try {
        if (!index.exists()) emptyList() else {
            val a = JSONArray(index.readText())
            (0 until a.length()).mapNotNull { runCatching { parse(a.getJSONObject(it)) }.getOrNull() }.filter { File(dir, it.fileName).exists() }
        }
    } catch (e: Exception) { emptyList() }

    fun file(t: MusicTrack) = File(dir, t.fileName)

    fun add(t: MusicTrack) = write(list().filter { it.id != t.id } + t)
    fun setTags(id: String, tags: List<String>) = write(list().map { if (it.id == id) it.copy(tags = tags.distinct()) else it })
    /** Guarda lo medido de la canción; las etiquetas sugeridas solo se usan si la persona no puso las suyas. */
    fun setProfile(id: String, p: com.primeraapp.vaistudio.core.MusicProfile, suggestedTags: List<String>) =
        write(list().map { if (it.id == id) it.copy(energy = p.energy, bpm = p.bpm, loudDb = p.loudDb, tags = if (it.tags.isEmpty()) suggestedTags else it.tags) else it })
    fun remove(id: String) {
        list().firstOrNull { it.id == id }?.let { File(dir, it.fileName).delete() }
        write(list().filter { it.id != id })
    }

    private fun write(all: List<MusicTrack>) {
        dir.mkdirs()
        val tmp = File(index.path + ".tmp")
        tmp.writeText(JSONArray(all.map { JSONObject().put("id", it.id).put("name", it.name).put("file", it.fileName).put("dur", it.durationMs).put("hook", it.hookMs).put("energy", it.energy.toDouble()).put("bpm", it.bpm).put("loud", it.loudDb.toDouble()).put("tags", JSONArray(it.tags)) }).toString())
        if (!tmp.renameTo(index)) { index.delete(); check(tmp.renameTo(index)) { "No pude guardar la biblioteca" } }
    }

    private fun parse(o: JSONObject): MusicTrack {
        val t = o.optJSONArray("tags")
        return MusicTrack(o.getString("id"), o.getString("name"), o.getString("file"), o.getLong("dur"), (0 until (t?.length() ?: 0)).map { t!!.getString(it) }, o.optLong("hook", 0),
            o.optDouble("energy", -1.0).toFloat(), o.optInt("bpm", 0), o.optDouble("loud", 0.0).toFloat())
    }
}
