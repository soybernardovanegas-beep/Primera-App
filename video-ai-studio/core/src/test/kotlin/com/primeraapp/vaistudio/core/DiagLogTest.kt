package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class DiagLogTest {
    @Test fun keepsOnlyTheLastLinesAndOneLinePerEntry() {
        var t = ""
        repeat(100) { t = DiagLog.append(t, DiagLog.line("10:%02d".format(it % 60), "Exportando video…", 12_345, "OK")) }
        assertEquals(DiagLog.MAX_LINES, t.lines().filter { it.isNotBlank() }.size)
        assertEquals("10:20 | Exportando video… | 12.3 s | OK", DiagLog.line("10:20", "Exportando video…", 12_345, "OK"))
        assertFalse(DiagLog.line("1", "a\nb", 1, "x\ny").contains("\n"))
        assertTrue(DiagLog.report("H", "").contains("sin tareas"))
    }
}
