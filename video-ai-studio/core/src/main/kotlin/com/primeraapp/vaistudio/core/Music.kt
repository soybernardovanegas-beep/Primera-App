package com.primeraapp.vaistudio.core

import java.util.UUID

/** Canción de la biblioteca del usuario. [fileName] es el archivo dentro de la carpeta de la biblioteca; [tags] = estilos que puso el usuario. */
data class MusicTrack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val fileName: String,
    val durationMs: Long,
    val tags: List<String> = emptyList(),
)

object MusicMoods {
    val ALL = listOf("energética", "tranquila", "motivadora", "divertida", "dramática", "inspiradora", "tecnológica", "emotiva")
}

object MusicPicker {
    /**
     * Elección SIN IA: reparte las canciones en orden para que los reels no repitan música mientras alcancen,
     * prefiriendo canciones que duren al menos lo que dura el reel. [reelMs] = duración de cada reel.
     */
    fun inOrder(tracks: List<MusicTrack>, reelMs: List<Long>): List<MusicTrack?> {
        if (tracks.isEmpty()) return reelMs.map { null }
        val used = mutableSetOf<String>()
        return reelMs.mapIndexed { i, need ->
            val fresh = tracks.filter { it.id !in used }.ifEmpty { used.clear(); tracks }
            val pick = fresh.firstOrNull { it.durationMs >= need } ?: fresh.maxByOrNull { it.durationMs } ?: tracks[i % tracks.size]
            used += pick.id
            pick
        }
    }
}
