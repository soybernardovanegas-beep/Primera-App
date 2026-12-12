package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class MusicPickerTest {
    private fun t(n: String, sec: Long) = MusicTrack(id = n, name = n, fileName = "$n.mp3", durationMs = sec * 1000)

    @Test fun doesNotRepeatWhileTracksLastAndPrefersLongEnough() {
        val lib = listOf(t("corta", 10), t("a", 60), t("b", 90))
        val r = MusicPicker.inOrder(lib, listOf(30_000, 30_000, 30_000))
        assertEquals(listOf("a", "b", "corta"), r.map { it!!.id })      // las largas primero; la corta solo cuando no queda otra
    }

    @Test fun repeatsWhenFewerTracksThanReelsAndHandlesEmpty() {
        assertEquals(listOf("a", "a"), MusicPicker.inOrder(listOf(t("a", 60)), listOf(30_000, 30_000)).map { it!!.id })
        assertEquals(listOf(null, null), MusicPicker.inOrder(emptyList(), listOf(1L, 2L)))
    }
}
