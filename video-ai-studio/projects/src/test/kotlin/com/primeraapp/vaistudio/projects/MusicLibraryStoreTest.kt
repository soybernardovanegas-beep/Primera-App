package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.MusicTrack
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class MusicLibraryStoreTest {
    private val dir = File.createTempFile("mus", "dir").also { it.delete(); it.mkdirs() }
    private val store = MusicLibraryStore(dir)
    private fun track(n: String) = MusicTrack(name = n, fileName = "$n.mp3", durationMs = 60_000).also { File(dir, it.fileName).writeText("x") }

    @Test fun addTagsRemoveRoundTrip() {
        val a = track("a"); val b = track("b")
        store.add(a); store.add(b)
        assertEquals(listOf("a", "b"), store.list().map { it.name })
        store.setTags(a.id, listOf("energética", "energética", "divertida"))
        assertEquals(listOf("energética", "divertida"), store.list().first { it.id == a.id }.tags)
        store.remove(b.id)
        assertEquals(listOf("a"), store.list().map { it.name }); assertFalse(File(dir, "b.mp3").exists())
    }

    @Test fun missingFileOrCorruptIndexIsIgnored() {
        val a = track("a"); store.add(a); File(dir, "a.mp3").delete()
        assertTrue(store.list().isEmpty())
        File(dir, "indice.json").writeText("{roto"); assertTrue(store.list().isEmpty())
    }
}
