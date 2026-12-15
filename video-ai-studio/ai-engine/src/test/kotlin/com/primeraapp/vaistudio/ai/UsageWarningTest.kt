package com.primeraapp.vaistudio.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageWarningTest {
    @Test fun nearLimitAt80Percent() {
        assertTrue(Usage.isNearLimit(8, 10)); assertTrue(Usage.isNearLimit(10, 10)); assertFalse(Usage.isNearLimit(7, 10))
        assertFalse(Usage.isNearLimit(500, null)); assertFalse(Usage.isNearLimit(1, 0))
    }
    @Test fun warningsListOnlyNearItems() {
        val u = Usage("Ana", listOf(Usage.Item("Subtítulos", 2, 10, 8), Usage.Item("Imágenes IA", 9, 10, 1), Usage.Item("Asistente", 3, null, null)))
        assertEquals(1, u.warnings().size)
        assertTrue(u.describe().contains("⚠ Imágenes IA"))
    }
}
