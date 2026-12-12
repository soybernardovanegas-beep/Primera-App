package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class CrashReportTest {
    @Test fun formatIncludesContextAndStack() {
        val s = CrashReport.format(IllegalStateException("boom"), "2026-12-12T10:00:00Z", "0.1.0", "Pixel 7", "main")
        assertTrue(s.startsWith("=== 2026-12-12T10:00:00Z · v0.1.0 · Pixel 7 · hilo main ===\n"))
        assertTrue(s.contains("IllegalStateException: boom")); assertTrue(s.contains("CrashReportTest"))
    }

    @Test fun appendKeepsNewestWholeEntries() {
        val e = { n: Int -> "=== e$n ===\n" + "x".repeat(100) + "\n\n" }
        var log = ""
        for (i in 1..20) log = CrashReport.append(log, e(i), max = 500)
        assertTrue(log.length <= 500); assertTrue(log.startsWith("=== e")); assertTrue(log.contains("=== e20 ==="))
        assertFalse(log.contains("=== e1 ==="))
        assertEquals(10, CrashReport.append("", "0123456789abc", max = 10).length) // una sola entrada enorme se recorta
    }
}
