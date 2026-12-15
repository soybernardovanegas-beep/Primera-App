package com.primeraapp.vaistudio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyWordsTest {
    @Test fun numbersFirst() {
        val t = "Este cabezal cuesta 94.900 pesos con envío gratis"
        val words = t.split(" ")
        val picked = KeyWords.pick(t).map { words[it] }
        assertTrue("94.900" in picked)
        assertEquals(2, picked.size)
    }
    @Test fun skipsFillerWords() {
        val picked = KeyWords.pick("pero entonces también aunque", 2)
        assertTrue(picked.isEmpty())
    }
    @Test fun shortCuesGetOneAtMost() {
        assertEquals(1, KeyWords.pick("cortar lámina fácil").size)
        assertTrue(KeyWords.pick("hola").isEmpty())
    }
    @Test fun sameTextSameResult() {
        assertEquals(KeyWords.pick("Cortes rectos sin chispas ni deformar lámina"), KeyWords.pick("Cortes rectos sin chispas ni deformar lámina"))
    }
}
