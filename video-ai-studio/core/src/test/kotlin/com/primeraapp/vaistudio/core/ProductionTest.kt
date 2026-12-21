package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class ProductionTest {
    private fun clip(n: String, ms: Long = 4000, speed: Float = 1f) = TimelineClip(assetId = n, uri = "file:///$n.mp4", name = n, sourceDurationMs = ms, speed = speed)
    private fun tl(vararg c: TimelineClip) = Timeline(clips = c.toList())

    @Test fun markersSplit() {
        var t = tl(clip("a", 10000))
        t = MarkerOps.add(t, 3000, "gancho"); t = MarkerOps.add(t, 7000, "")
        assertEquals(listOf(3000L, 7000L), t.markers.map { it.ms }); assertEquals("Marcador 2", t.markers[1].name)
        val s = MarkerOps.splitAtMarkers(t)
        assertEquals(3, s.clips.size); assertEquals(10000, s.totalMs)
    }

    @Test fun rampKeepsSourceCoverage() {
        val t = tl(clip("a", 6000))
        val r = RampOps.ramp(t, t.clips[0].id, 0.5f, 2f, 6)
        assertEquals(6, r.clips.size)
        assertEquals(0, r.clips.first().startMs); assertEquals(6000, r.clips.last().endMs)
        r.clips.zipWithNext().forEach { (a, b) -> assertEquals(a.endMs, b.startMs) }
        assertTrue(r.clips.first().speed < r.clips.last().speed)
        assertTrue(r.totalMs < 6000 && r.totalMs > 6000 / 2.1)
    }

    @Test fun pasteStyleOnlyStyle() {
        val a = clip("a").copy(zoom = 1.5f, flipH = true, color = ColorAdjust(brightness = 0.1f), speed = 1.5f)
        val t = tl(a, clip("b"), clip("c"))
        val p = StyleOps.paste(t, StyleOps.copy(a), setOf(t.clips[1].id))
        assertEquals(1.5f, p.clips[1].zoom); assertTrue(p.clips[1].flipH); assertEquals(1f, p.clips[1].speed); assertEquals(1f, p.clips[2].zoom)
    }

    @Test fun groupOps() {
        val t = tl(clip("a"), clip("b"), clip("c")); val ids = setOf(t.clips[0].id, t.clips[2].id)
        assertEquals(1, GroupOps.delete(t, ids).clips.size)
        assertEquals(listOf(2f, 1f, 2f), GroupOps.speed(t, ids, 2f).clips.map { it.speed })
        assertEquals(listOf("b", "a", "c"), GroupOps.moveToEdge(t, ids, false).clips.map { it.name })
        assertEquals(listOf("a", "c", "b"), GroupOps.moveToEdge(t, ids, true).clips.map { it.name })
    }

    @Test fun adBuilderMathAndNoInvention() {
        val base = tl(clip("a", 14000))
        val r = AdBuilder.build(base, AdSpec("¿Sigues cortando con tijera?", 94900, 149900, 199900, true, true, 10, "Escríbenos por WhatsApp"))
        val by = r.timeline.texts.associateBy { it.id }
        assertEquals("1 por \$94.900 · 2 por \$149.900 · 3 por \$199.900", by["ad-price"]!!.text)
        assertEquals("Combo 2: ahorras \$39.900 · Combo 3: ahorras \$84.800", by["ad-save"]!!.text)
        assertEquals("Envío gratis · Pagas al recibir", by["ad-ship"]!!.text); assertEquals("Garantía 10 días", by["ad-guar"]!!.text)
        assertEquals(14000 - 6000, by["ad-price"]!!.startMs)
        assertTrue(r.timeline.texts.all { it.yFraction in AdBuilder.SAFE_TOP..AdBuilder.SAFE_BOTTOM })
        // combo no más barato: no se afirma ahorro
        val bad = AdBuilder.build(base, AdSpec("x", 100000, 200000, null))
        assertNull(bad.timeline.texts.firstOrNull { it.id == "ad-save" }); assertTrue(bad.warnings.isNotEmpty())
        // nada se inventa
        val none = AdBuilder.build(base, AdSpec("x"))
        assertTrue(none.timeline.texts.map { it.id } == listOf("ad-hook"))
        // rehacer reemplaza, no duplica
        assertEquals(r.timeline.texts.size, AdBuilder.build(r.timeline, AdSpec("¿Sigues cortando con tijera?", 94900, 149900, 199900, true, true, 10, "Escríbenos por WhatsApp")).timeline.texts.size)
        assertTrue(AdBuilder.build(tl(clip("a", 5000)), AdSpec("x")).warnings.isNotEmpty())
    }

    @Test fun variants() {
        val base = AdBuilder.build(tl(clip("a", 3000), clip("b", 3000), clip("c", 3000), clip("d", 3000)), AdSpec("Gancho base")).timeline
        val v = Variants.make(base, "Comparación", listOf("¿Sigues con la pulidora?", "Tu taladro ya lo hace", " "), true, 3)
        assertEquals(2, v.size)
        assertEquals("AD3-comparacion-sigues-con-la-pulidora", v[0].name); assertEquals("AD4-comparacion-tu-taladro-ya-lo-hace", v[1].name)
        assertEquals("¿Sigues con la pulidora?", v[0].timeline.texts.single { it.id == "ad-hook" }.text)
        assertEquals(base.totalMs, v[1].timeline.totalMs)
        assertEquals("a", v[1].timeline.clips.first().name); assertNotEquals(v[0].timeline.clips.map { it.name }, v[1].timeline.clips.map { it.name })
        assertEquals(setOf("a", "b", "c", "d"), v[1].timeline.clips.map { it.name }.toSet())
    }

    @Test fun review() {
        val t = Timeline(clips = listOf(clip("a", 500), clip("b")), subtitles = listOf(SubtitleCue(startMs = 0, endMs = 1000, text = "x".repeat(40)), SubtitleCue(startMs = 900, endMs = 2000, text = "hola")),
            texts = listOf(TextOverlay(text = "uno dos tres cuatro cinco seis siete ocho", startMs = 0, endMs = 1000, yFraction = 0.9f)))
        val f = Review.check(t, { it.name == "b" }, mapOf(t.clips[0].id to -40.0), mapOf(t.clips[0].id to 0.0)).map { it.text }
        assertTrue(f.any { "No encuentro el archivo de «b»" in it }); assertTrue(f.any { "menos de 0,7" in it }); assertTrue(f.any { "muy rápido" in it })
        assertTrue(f.any { "superponen" in it }); assertTrue(f.any { "8 palabras" in it }); assertTrue(f.any { "zona segura" in it }); assertTrue(f.any { "muy bajo" in it }); assertTrue(f.any { "saturar" in it })
        assertEquals("No encontré problemas.", Review.check(tl(clip("a")), { false }).single().text)
    }
}
