package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.ReelPack
import com.primeraapp.vaistudio.core.SubtitleShape
import com.primeraapp.vaistudio.core.SubtitleStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReelPackStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun roundTripKeepsEverything() {
        val s = ReelPackStore(File(tmp.root, "paquetes.json"))
        val p = ReelPack(name = "Podcast", style = SubtitleStyle(sizePx = 60, yFraction = 0.8f, shape = SubtitleShape.NONE, keywords = true, keywordColor = 0xFF3DDC97, anim = com.primeraapp.vaistudio.core.SubtitleAnim.WORDS), fit = 0.5f, hook = true, musicMode = "ai", presetLabel = "Vertical 1080")
        s.save(p)
        val back = s.list().single()
        assertEquals(p, back)
    }
    @Test fun deleteAndCorruptFile() {
        val f = File(tmp.root, "p.json"); val s = ReelPackStore(f)
        val p = ReelPack(name = "A", style = SubtitleStyle(), fit = 0f, hook = false, musicMode = "none", presetLabel = "")
        s.save(p); s.delete(p.id); assertTrue(s.list().isEmpty())
        f.writeText("{no es json"); assertTrue(s.list().isEmpty())
    }
}
