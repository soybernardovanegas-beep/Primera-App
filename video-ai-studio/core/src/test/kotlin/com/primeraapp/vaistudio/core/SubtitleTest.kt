package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class SubtitleTest {
    private fun clip(dur: Long = 10_000) = TimelineClip(assetId = "a", uri = "u", name = "a", sourceDurationMs = dur)

    @Test fun srtRoundTrip() {
        val cues = listOf(SubtitleCue(startMs = 1_500, endMs = 3_250, text = "Hola\nmundo"), SubtitleCue(startMs = 3_600_000 + 5, endMs = 3_601_000, text = "Fin"))
        val parsed = Srt.parse(Srt.format(cues))
        assertEquals(cues.map { Triple(it.startMs, it.endMs, it.text) }, parsed.map { Triple(it.startMs, it.endMs, it.text) })
    }

    @Test fun srtParsesWindowsLineEndingsDotsAndBom() {
        val raw = "\uFEFF1\r\n00:00:01.5 --> 00:00:02.000\r\nHola\r\n\r\n2\r\n00:00:03,000 --> 00:00:04,000\r\nChao\r\n"
        val p = Srt.parse(raw)
        assertEquals(2, p.size); assertEquals(1500, p[0].startMs); assertEquals("Chao", p[1].text)
    }

    @Test fun srtIgnoresGarbage() {
        assertTrue(Srt.parse("esto no es srt").isEmpty())
    }

    @Test fun splitterKeepsAllTextAndTiming() {
        val text = "Este es un texto bastante largo que debe partirse en varios subtítulos cortos para poder leerse bien en pantalla"
        val cues = SubtitleSplitter.split(text, 1000, 9000)
        assertTrue(cues.size > 1)
        assertEquals(1000, cues.first().startMs); assertEquals(9000, cues.last().endMs)
        assertEquals(text, cues.joinToString(" ") { it.text.replace("\n", " ") })
        cues.zipWithNext().forEach { (a, b) -> assertEquals(a.endMs, b.startMs) }
        assertTrue(cues.all { c -> c.text.lines().all { it.length <= 40 } })
    }

    @Test fun keepRangesRemovesSilenceAndShiftsSubtitles() {
        val c = clip(10_000)
        val t0 = Timeline(listOf(c), subtitles = listOf(SubtitleCue(id = "s", startMs = 6_000, endMs = 8_000, text = "x")))
        // se quita 2 s..4 s
        val t = TimelineOps.keepRanges(t0, c.id, listOf(0L..2_000L, 4_000L..10_000L))
        assertEquals(2, t.clips.size)
        assertEquals(8_000, t.totalMs)
        assertEquals(4_000, t.subtitles[0].startMs)   // 6 s - 2 s quitados
        assertEquals(6_000, t.subtitles[0].endMs)
    }

    @Test fun keepRangesWithSpeed() {
        val c = clip(10_000).copy(speed = 2f)                     // dura 5 s en la timeline
        val t = TimelineOps.keepRanges(Timeline(listOf(c)), c.id, listOf(0L..4_000L, 6_000L..10_000L))
        assertEquals(4_000, t.totalMs)                              // (4+4) s fuente / 2
        assertTrue(t.clips.all { it.speed == 2f })
    }

    @Test fun keepRangesDropsTinyRangesAndEmptyRemovesClip() {
        val c = clip(10_000)
        val t = TimelineOps.keepRanges(Timeline(listOf(c)), c.id, listOf(0L..50L, 1_000L..5_000L))
        assertEquals(1, t.clips.size); assertEquals(4_000, t.totalMs)
        assertEquals(0, TimelineOps.keepRanges(Timeline(listOf(c)), c.id, listOf(0L..10L)).clips.size)
    }

    @Test fun keepRangesShiftsLaterClipsContent() {
        val a = clip(10_000); val b = clip(10_000).copy(id = "b")
        val t0 = Timeline(listOf(a, b), subtitles = listOf(SubtitleCue(startMs = 12_000, endMs = 14_000, text = "en b")))
        val t = TimelineOps.keepRanges(t0, a.id, listOf(0L..5_000L))
        assertEquals(7_000, t.subtitles[0].startMs)                 // 12 s - 5 s quitados
    }

    @Test fun styleIsClampedToSafeZone() {
        val t = TimelineOps.setSubtitleStyle(Timeline(), SubtitleStyle(yFraction = 0.99f))
        assertEquals(0.65f, t.subtitleStyle.yFraction)
    }

    @Test fun invalidCuesAreDropped() {
        val t = TimelineOps.setSubtitles(Timeline(), listOf(SubtitleCue(startMs = 5, endMs = 5, text = "a"), SubtitleCue(startMs = 0, endMs = 10, text = " ")))
        assertTrue(t.subtitles.isEmpty())
    }

    @Test fun trimToDurationCutsEndAndKeepsContentInside() {
        val a = clip(10_000); val b = clip(10_000).copy(id = "b"); val c = clip(10_000).copy(id = "c")
        val t0 = Timeline(listOf(a, b, c),
            subtitles = listOf(SubtitleCue(startMs = 1000, endMs = 2000, text = "dentro"), SubtitleCue(startMs = 14_000, endMs = 18_000, text = "cruza"), SubtitleCue(startMs = 25_000, endMs = 26_000, text = "fuera")),
            texts = listOf(TextOverlay(text = "t", startMs = 22_000, endMs = 24_000)))
        val t = TimelineOps.trimToDuration(t0, 15_000)
        assertEquals(15_000, t.totalMs); assertEquals(2, t.clips.size)
        assertEquals(listOf("dentro", "cruza"), t.subtitles.map { it.text })
        assertEquals(15_000, t.subtitles[1].endMs)           // el que cruza se recorta
        assertTrue(t.texts.isEmpty())
        assertEquals(t0, TimelineOps.trimToDuration(t0, 99_000)) // ya cabe: sin cambios
    }

    @Test fun trimToDurationWithSpeed() {
        val c = clip(10_000).copy(speed = 2f) // dura 5 s
        val t = TimelineOps.trimToDuration(Timeline(listOf(c)), 3_000)
        assertEquals(3_000, t.totalMs)
        assertEquals(6_000, t.clips[0].endMs)  // 3 s de timeline = 6 s de fuente
    }

    // ---- color y plantillas ----
    @Test fun colorIsClampedAndNeutralDetected() {
        assertTrue(ColorAdjust().isNeutral)
        val base = Timeline(listOf(clip(5000)))
        val t = TimelineOps.setColor(base, base.clips[0].id, ColorAdjust(brightness = 9f, contrast = -9f, saturation = 5f, filter = ColorFilter.BW))
        val c = t.clips[0].color
        assertEquals(0.4f, c.brightness); assertEquals(-0.5f, c.contrast); assertEquals(1f, c.saturation); assertFalse(c.isNeutral)
    }

    @Test fun colorSurvivesSplitAndAllClips() {
        val a = clip(10_000)
        val t0 = TimelineOps.setColor(Timeline(listOf(a)), a.id, ColorAdjust(saturation = -1f))
        val t1 = TimelineOps.splitAt(t0, 4_000)
        assertEquals(2, t1.clips.size); assertTrue(t1.clips.all { it.color.saturation == -1f })
        val t2 = TimelineOps.setColorAll(t1, ColorAdjust(filter = ColorFilter.WARM))
        assertTrue(t2.clips.all { it.color.filter == ColorFilter.WARM })
    }

    @Test fun templateAddsTextsInSafeZoneAndNeverFakeContent() {
        val t = Timeline(listOf(clip(20_000)))
        val tpl = Templates.byId("anuncio_oferta")!!
        val r = Templates.apply(t, tpl, mapOf("hook" to "  ¿Aún cortas con tijera?  ", "offer" to "Pagas al recibir"))
        assertEquals("vertical_1080", r.format)
        assertEquals(listOf("¿Aún cortas con tijera?", "Pagas al recibir"), r.timeline.texts.map { it.text })
        assertEquals(0L, r.timeline.texts[0].startMs); assertEquals(3000L, r.timeline.texts[0].endMs)
        assertEquals(15_000L, r.timeline.texts[1].startMs); assertEquals(20_000L, r.timeline.texts[1].endMs)
        assertTrue(r.timeline.texts.all { it.yFraction in 0.14f..0.65f })
    }

    @Test fun templateRequiresFieldsAndClips() {
        val tpl = Templates.byId("solo_gancho")!!
        assertThrows(IllegalArgumentException::class.java) { Templates.apply(Timeline(listOf(clip(5000))), tpl, mapOf("hook" to " ")) }
        assertThrows(IllegalArgumentException::class.java) { Templates.apply(Timeline(), tpl, mapOf("hook" to "x")) }
        // video más corto que 3 s: no se sale del video
        val r = Templates.apply(Timeline(listOf(clip(2_000))), tpl, mapOf("hook" to "Hola"))
        assertEquals(2_000L, r.timeline.texts[0].endMs)
        assertTrue(Templates.apply(Timeline(listOf(clip(5000))), Templates.byId("demo_limpia")!!, emptyMap()).timeline.texts.isEmpty())
    }

    @Test fun fadeMath() {
        val fx = ClipFx(fadeInMs = 1000, fadeOutMs = 1000)
        val dur = 10_000_000L
        assertEquals(0f, FxMath.brightness(0, dur, fx)); assertEquals(0.5f, FxMath.brightness(500_000, dur, fx), 1e-4f)
        assertEquals(1f, FxMath.brightness(5_000_000, dur, fx)); assertEquals(0.5f, FxMath.brightness(9_500_000, dur, fx), 1e-4f)
        assertEquals(0f, FxMath.brightness(dur, dur, fx))
        assertEquals(1f, FxMath.brightness(0, dur, ClipFx()))
        // clip más corto que los dos fundidos: nunca pasa de lo posible y llega a 1 como máximo en el medio
        val short = FxMath.brightness(500_000, 1_000_000, fx); assertTrue(short in 0.99f..1f)
    }

    @Test fun zoomMathAndClamp() {
        val fx = ClipFx(zoomEnd = 1.2f)
        assertEquals(1f, FxMath.zoom(0, 1000, fx)); assertEquals(1.1f, FxMath.zoom(500, 1000, fx), 1e-4f); assertEquals(1.2f, FxMath.zoom(5000, 1000, fx), 1e-4f)
        assertEquals(1f, FxMath.zoom(500, 1000, ClipFx()))
        val c = ClipFx(-5, 99999, 9f).clamped(); assertEquals(0L, c.fadeInMs); assertEquals(2000L, c.fadeOutMs); assertEquals(1.5f, c.zoomEnd)
        val base = Timeline(listOf(clip(5000)))
        assertEquals(ClipFx(fadeInMs = 500), TimelineOps.setFx(base, base.clips[0].id, ClipFx(fadeInMs = 500)).clips[0].fx)
    }

    @Test fun captureAndReapplyUserTemplateOnDifferentLength() {
        var t = Timeline(listOf(clip(20_000)))
        t = TimelineOps.addText(t, TextOverlay(text = "GANCHO", startMs = 0, endMs = 3_000, yFraction = 0.2f))
        t = TimelineOps.addText(t, TextOverlay(text = "OFERTA", startMs = 15_000, endMs = 20_000, yFraction = 0.25f, textColor = 0xFFFFFFFF, bgColor = 0xFFE53935))
        t = TimelineOps.setSubtitleStyle(t, SubtitleStyle(sizePx = 78))
        val u = Templates.capture(t, "  Mi anuncio ", "vertical_1080")
        assertEquals("Mi anuncio", u.name); assertEquals(2, u.slots.size)
        assertFalse(u.slots[0].fromEnd); assertTrue(u.slots[1].fromEnd); assertEquals(0L, u.slots[1].offsetMs)
        val other = Timeline(listOf(clip(8_000)))
        val r = Templates.applyUser(other, u, listOf("Nuevo gancho", "Nueva oferta"))
        assertEquals(listOf("Nuevo gancho", "Nueva oferta"), r.timeline.texts.map { it.text })
        assertEquals(8_000L, r.timeline.texts[1].endMs); assertEquals(3_000L, r.timeline.texts[1].startMs)  // 5 s al final
        assertEquals(0xFFE53935, r.timeline.texts[1].bgColor); assertEquals(78, r.timeline.subtitleStyle.sizePx)
        assertThrows(IllegalArgumentException::class.java) { Templates.applyUser(other, u, listOf("solo uno", "")) }
        assertThrows(IllegalArgumentException::class.java) { Templates.capture(t, " ", "vertical_1080") }
    }

    @Test fun youtubeTemplateIsHorizontal() {
        val r = Templates.apply(Timeline(listOf(clip(10_000))), Templates.byId("youtube_titulo")!!, mapOf("title" to "Cómo cortar lámina"))
        assertEquals("horizontal_1080", r.format); assertEquals(1, r.timeline.texts.size)
    }

    @Test fun wordTimingIsProportionalAndBounded() {
        val txt = "ab cdefgh ij"           // pesos 3, 7, 3 => 13 en total, en 1300 ms
        assertEquals(0, WordTiming.activeWord(txt, 0, 1300, 0)); assertEquals(0, WordTiming.activeWord(txt, 0, 1300, 299))
        assertEquals(1, WordTiming.activeWord(txt, 0, 1300, 300)); assertEquals(1, WordTiming.activeWord(txt, 0, 1300, 999))
        assertEquals(2, WordTiming.activeWord(txt, 0, 1300, 1000)); assertEquals(2, WordTiming.activeWord(txt, 0, 1300, 1299))
        assertEquals(-1, WordTiming.activeWord(txt, 0, 1300, 1300)); assertEquals(-1, WordTiming.activeWord(txt, 100, 1300, 50))
        assertEquals(-1, WordTiming.activeWord("   ", 0, 1000, 10)); assertEquals(-1, WordTiming.activeWord("a", 5, 5, 5))
        assertEquals(1, WordTiming.activeWord("uno\ndos", 1000, 2000, 1900))      // saltos de línea cuentan como espacio
    }

    @Test fun viewMathNeverNeedsHugeWidths() {
        // 16 min a 400 dp/s: el ancho completo sería enorme, pero la ventana de un teléfono (360 dp) es siempre chica
        val total = 974_900L
        val view = ViewMath.viewMs(360f, 400f)
        assertEquals(900L, view)
        assertEquals(total - view, ViewMath.clampStart(10_000_000, view, total)); assertEquals(0L, ViewMath.clampStart(-5, view, total))
        assertEquals(0L, ViewMath.clampStart(50, 20_000, 5_000))  // video más corto que la ventana
        assertNull(ViewMath.visible(0, 1000, 5000, 900)); assertEquals(5000L until 5300L, ViewMath.visible(0, 5300, 5000, 900))
        assertEquals(5200L until 5900L, ViewMath.visible(5200, 9000, 5000, 900))
        assertEquals(40f, ViewMath.dpOf(ViewMath.sliderOf(40f)), 1e-3f)
        assertEquals(ViewMath.MAX_DP_PER_SEC, ViewMath.dpOf(99f)); assertEquals(ViewMath.MIN_DP_PER_SEC, ViewMath.dpOf(-9f))
    }

    @Test fun rotateCyclesAndFlipToggles() {
        val base = Timeline(listOf(clip(5000), clip(5000)))
        val id = base.clips[0].id
        var t = base
        repeat(5) { t = TimelineOps.rotate(t, id) }
        assertEquals(90, t.clips[0].rotation); assertEquals(0, t.clips[1].rotation)
        t = TimelineOps.rotate(TimelineOps.rotate(TimelineOps.rotate(t, id), id), id); assertEquals(0, t.clips[0].rotation)
        assertTrue(TimelineOps.toggleFlip(t, id).clips[0].flipH); assertFalse(TimelineOps.toggleFlip(TimelineOps.toggleFlip(t, id), id).clips[0].flipH)
        // se conserva al dividir
        val split = TimelineOps.splitAt(TimelineOps.rotate(base, id), 2000)
        assertTrue(split.clips.take(2).all { it.rotation == 90 })
    }

    @Test fun frameZoomClampsAndTemperatureCountsAsAdjustment() {
        val base = Timeline(listOf(clip(5000))); val id = base.clips[0].id
        val f = TimelineOps.setFrame(base, id, 9f, -3f, 0.5f).clips[0]
        assertEquals(4f, f.zoom); assertEquals(-1f, f.panX); assertEquals(0.5f, f.panY)
        assertEquals(1f, TimelineOps.setFrame(base, id, 0.2f, 0f, 0f).clips[0].zoom)
        assertFalse(ColorAdjust(temperature = 0.4f).isNeutral); assertEquals(1f, ColorAdjust(temperature = 7f).clamped().temperature)
        assertEquals(4f, TimelineOps.splitAt(TimelineOps.setFrame(base, id, 4f, 0f, 0f), 2000).clips[1].zoom)  // se conserva al dividir
    }

    @Test fun draggingTimelineMovesPlayheadBothWays() {
        val d = 0.06f // dp por ms
        assertEquals(9_000L, ViewMath.dragPlayhead(10_000, 60f, d, 100_000))   // dedo a la derecha: retrocede 1 s
        assertEquals(11_000L, ViewMath.dragPlayhead(10_000, -60f, d, 100_000)) // dedo a la izquierda: avanza
        assertEquals(0L, ViewMath.dragPlayhead(500, 600f, d, 100_000)); assertEquals(100_000L, ViewMath.dragPlayhead(99_900, -600f, d, 100_000))
        assertEquals(-3_000L, ViewMath.startCentered(0, 6_000)); assertEquals(7_000L, ViewMath.startCentered(10_000, 6_000))
    }
}
