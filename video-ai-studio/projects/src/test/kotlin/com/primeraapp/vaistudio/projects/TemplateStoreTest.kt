package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TemplateStoreTest {
    private val dir = File.createTempFile("tpl", "dir").also { it.delete(); it.mkdirs() }
    private val store = TemplateStore(File(dir, "plantillas.json"))
    private fun tpl(name: String) = UserTemplate(name = name, format = "vertical_1080",
        slots = listOf(TemplateSlot("GANCHO", false, 0, 3000, 0.2f, 0xFF000000, 0xFFFFD400, 64)), subtitleStyle = SubtitleStyle(sizePx = 70))

    @Test fun saveListDeleteRoundTrip() {
        assertTrue(store.list().isEmpty())
        val a = tpl("A"); val b = tpl("B")
        store.save(a); store.save(b)
        assertEquals(listOf(a, b), store.list())
        store.save(a.copy(name = "A2")); assertEquals(listOf("B", "A2"), store.list().map { it.name })
        store.delete(b.id); assertEquals(listOf("A2"), store.list().map { it.name })
    }

    @Test fun corruptFileOrEntryDoesNotBreak() {
        File(dir, "plantillas.json").writeText("{no es json"); assertTrue(store.list().isEmpty())
        store.save(tpl("ok")); assertEquals(1, store.list().size)
        val f = File(dir, "plantillas.json")
        f.writeText("""[{"id":"x"},""" + f.readText().drop(1))   // una entrada rota entre las buenas
        assertEquals(listOf("ok"), store.list().map { it.name })
    }
}
