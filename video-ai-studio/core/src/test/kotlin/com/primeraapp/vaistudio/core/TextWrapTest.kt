package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class TextWrapTest {
    @Test fun blankTextNeverBecomesEmpty() {
        // el caso del registro de fallos: " " se convertía en "" y la exportación fallaba con "width and height must be > 0"
        assertEquals("", TextWrap.wrap(" ", 26))
        for (t in listOf(" ", "", "   ", "\n", " \n ")) assertTrue("'$t'", TextWrap.safe(t).isNotEmpty() && TextWrap.safe(t).isNotBlank().not())
        assertEquals(TextWrap.NBSP, TextWrap.safe(" ", 26))
    }

    @Test fun wrapsLongLinesAndKeepsNormalText() {
        assertEquals("Hola a todos", TextWrap.safe("Hola   a todos"))
        val w = TextWrap.safe("esta es una frase bastante larga para partir", 22)
        assertTrue(w.lines().size >= 2 && w.lines().all { it.length <= 22 })
    }
}
