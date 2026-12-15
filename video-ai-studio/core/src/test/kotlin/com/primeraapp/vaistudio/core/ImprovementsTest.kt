package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class ImprovementsTest {
    private fun clip(name: String, dur: Long = 10_000, uri: String = "content://v/$name", id: String = name) =
        TimelineClip(id = id, assetId = "a$name", uri = uri, name = name, sourceDurationMs = dur)
    private fun tl(vararg c: TimelineClip) = Timeline(c.toList())

    // ---- historial con nombres ----
    @Test fun historyKeepsLabelsThroughUndoRedo() {
        var h = History(tl())
        h = h.push(tl(clip("a")), "Agregar video")
        h = h.push(tl(clip("a"), clip("b")), "Duplicar")
        assertEquals(listOf("Duplicar" to 0, "Agregar video" to -1, "Inicio" to -2), h.entries().map { it.label to it.offset })
        h = h.undo()
        assertEquals(listOf("Duplicar" to 1, "Agregar video" to 0, "Inicio" to -1), h.entries().map { it.label to it.offset })
        h = h.redo()
        assertEquals("Duplicar", h.entries().first().label)
    }

    @Test fun historyJumpGoesBackAndForward() {
        var h = History(tl())
        h = h.push(tl(clip("a")), "A").push(tl(clip("a"), clip("b")), "B").push(tl(clip("a"), clip("b"), clip("c")), "C")
        val back = h.jump(-2)
        assertEquals(1, back.present.clips.size); assertEquals("A", back.presentLabel)
        val fwd = back.jump(2)
        assertEquals(3, fwd.present.clips.size); assertEquals("C", fwd.presentLabel)
        assertEquals(h.present, h.jump(-99).jump(99).present) // fuera de rango no rompe nada
        assertEquals(0, h.jump(-99).present.clips.size)
    }

    @Test fun historyNewActionDropsRedoAndLabels() {
        var h = History(tl()).push(tl(clip("a")), "A").push(tl(clip("a"), clip("b")), "B")
        h = h.undo().push(tl(clip("z")), "Z")
        assertFalse(h.canRedo)
        assertEquals(listOf("Z", "A", "Inicio"), h.entries().map { it.label })
    }

    @Test fun historySameStateIsNotRecorded() {
        val h = History(tl(clip("a"))); assertSame(h, h.push(tl(clip("a")), "nada"))
    }

    // ---- video repetido ----
    @Test fun hasSourceDetectsSameUriOrSameNameAndLength() {
        val t = tl(clip("v.mp4", 12_000, "content://x/1"))
        assertTrue(TimelineOps.hasSource(t, "content://x/1", "otro.mp4", 1))
        assertTrue(TimelineOps.hasSource(t, "content://x/2", "v.mp4", 12_000))
        assertFalse(TimelineOps.hasSource(t, "content://x/2", "v.mp4", 13_000))
        assertFalse(TimelineOps.hasSource(Timeline(), "content://x/1", "v.mp4", 12_000))
    }

    // ---- revisión antes de exportar ----
    @Test fun reviewFlagsTheSameSegmentTwice() {
        val a = clip("v.mp4", 12_000, "content://x/1", "a"); val b = clip("v.mp4", 12_000, "content://x/1", "b").copy(speed = 1.2f)
        val r = ExportCheck.review(tl(a, b))
        assertTrue(ExportCheck.hasWarnings(r)); assertTrue(r.any { "2 veces" in it.text })
    }

    @Test fun reviewDoesNotFlagSplitsOfTheSameFile() {
        val a = clip("v.mp4", 12_000, "content://x/1", "a").copy(endMs = 6_000)
        val b = clip("v.mp4", 12_000, "content://x/1", "b").copy(startMs = 6_000)
        assertTrue(ExportCheck.review(tl(a, b)).isEmpty())
    }

    @Test fun reviewNoSoundAndMutedInfo() {
        val m = clip("a").copy(muted = true)
        assertTrue(ExportCheck.review(tl(m)).any { it.severity == Severity.WARN && "sin sonido" in it.text })
        val withMusic = Timeline(listOf(m), tracks = listOf(AudioTrack(kind = TrackKind.MUSIC, uri = "u", name = "m", durationMs = 5_000)))
        assertTrue(ExportCheck.review(withMusic).none { it.severity == Severity.WARN })
        val some = tl(m, clip("b"))
        val r = ExportCheck.review(some); assertEquals(1, r.size); assertEquals(Severity.INFO, r[0].severity)
    }

    @Test fun reviewBlankAndOutOfRangeItems() {
        val t = Timeline(listOf(clip("a", 10_000)),
            subtitles = listOf(SubtitleCue(startMs = 0, endMs = 1000, text = "  "), SubtitleCue(startMs = 11_000, endMs = 12_000, text = "x"), SubtitleCue(startMs = 1000, endMs = 2000, text = "ok")),
            texts = listOf(TextOverlay(text = "t", startMs = 20_000, endMs = 21_000)),
            tracks = listOf(AudioTrack(kind = TrackKind.MUSIC, uri = "u", name = "cancion", durationMs = 5_000, startMs = 15_000)))
        val r = ExportCheck.review(t).map { it.text }
        assertTrue(r.any { "vacíos" in it }); assertTrue(r.any { "subtítulo(s) empiezan después" in it })
        assertTrue(r.any { "texto(s)" in it }); assertTrue(r.any { "cancion" in it })
    }

    @Test fun reviewOfACleanProjectIsEmpty() {
        assertTrue(ExportCheck.review(tl(clip("a"))).isEmpty()); assertTrue(ExportCheck.review(Timeline()).isEmpty())
    }

    // ---- reordenar arrastrando ----
    @Test fun dropIndexFollowsTheDraggedCenter() {
        val t = tl(clip("a"), clip("b"), clip("c")) // 10 s cada uno: centros 5, 15, 25 s
        assertEquals(0, TimelineOps.indexForDrop(t, "a", 0))
        assertEquals(1, TimelineOps.indexForDrop(t, "a", 12_000))   // centro en 17 s: pasa a b
        assertEquals(2, TimelineOps.indexForDrop(t, "a", 30_000))   // al final
        assertEquals(2, TimelineOps.indexForDrop(t, "c", 0))
        assertEquals(0, TimelineOps.indexForDrop(t, "c", -30_000))
        assertEquals(1, TimelineOps.indexForDrop(t, "c", -12_000))
        assertEquals(0, TimelineOps.indexForDrop(t, "zz", 5))
    }

    @Test fun dropThenMoveReorders() {
        val t = tl(clip("a"), clip("b"), clip("c"))
        val moved = TimelineOps.move(t, "a", TimelineOps.indexForDrop(t, "a", 22_000))
        assertEquals(listOf("b", "c", "a"), moved.clips.map { it.id })
    }

    // ---- Ver todo ----
    @Test fun fitZoomShowsTheWholeVideo() {
        val dp = ViewMath.fitDp(360f, 120_000)            // 2 min en 360 dp
        assertEquals(2.88f, dp, 0.01f)
        assertTrue(dp * 120f <= 360f)
        assertEquals(ViewMath.MIN_DP_PER_SEC, ViewMath.fitDp(360f, 23 * 60 * 60_000L), 0f)  // larguísimo: no baja del mínimo
        assertEquals(ViewMath.MAX_DP_PER_SEC, ViewMath.fitDp(360f, 100), 0f)
        assertEquals(60f, ViewMath.fitDp(360f, 0), 0f)
    }
}

class PodcastMusicTest {
    private fun song(name: String, durMs: Long, hook: Long = 0) = MusicTrack(id = name, name = name, fileName = "$name.mp3", durationMs = durMs, hookMs = hook)
    private fun podcast(totalMs: Long) = Timeline(listOf(TimelineClip(assetId = "a", uri = "content://v", name = "p.mp4", sourceDurationMs = totalMs)))

    @Test fun introAtStartOutroAtTheEnd() {
        val t = PodcastMusic.apply(podcast(600_000), song("A", 120_000) to "file:///a", song("B", 120_000) to "file:///b")
        val intro = t.tracks.first { it.name.startsWith("Intro") }; val outro = t.tracks.first { it.name.startsWith("Salida") }
        assertEquals(0L, intro.startMs); assertEquals(PodcastMusic.INTRO_MS, intro.durationMs); assertFalse(intro.duck)
        assertEquals(580_000L, outro.startMs); assertEquals(PodcastMusic.OUTRO_MS, outro.durationMs); assertTrue(outro.duck)
        assertEquals(600_000L, outro.startMs + outro.durationMs)        // termina justo con el video
        assertTrue(t.duckMusic)
    }

    @Test fun skipsTheSongIntroOnlyWhenEnoughSongRemains() {
        val t = PodcastMusic.apply(podcast(600_000), song("A", 60_000, hook = 6_000) to "u1", song("B", 22_000, hook = 6_000) to "u2")
        assertEquals(6_000L, t.tracks.first { it.name.startsWith("Intro") }.trimStartMs)   // quedan 54 s >= 8 s
        assertEquals(0L, t.tracks.first { it.name.startsWith("Salida") }.trimStartMs)      // quedarían 16 s < 20 s
    }

    @Test fun shortSongEndsExactlyAtTheEndOfTheVideo() {
        val t = PodcastMusic.apply(podcast(300_000), null, song("corta", 12_000) to "u")
        val o = t.tracks.single(); assertEquals(12_000L, o.durationMs); assertEquals(288_000L, o.startMs)
    }

    @Test fun tooShortVideoGetsNoMusic() {
        val t = podcast(30_000); assertSame(t, PodcastMusic.apply(t, song("A", 60_000) to "u", song("B", 60_000) to "u2"))
        assertTrue(PodcastMusic.apply(podcast(600_000), null, null).tracks.isEmpty())
    }

    @Test fun applyingAgainReplacesPodcastTracksButKeepsOthers() {
        val voice = AudioTrack(kind = TrackKind.VOICE, uri = "v", name = "Voz en off", durationMs = 5_000)
        var t = podcast(600_000).copy(tracks = listOf(voice))
        t = PodcastMusic.apply(t, song("A", 60_000) to "u1", song("B", 60_000) to "u2")
        t = PodcastMusic.apply(t, song("C", 60_000) to "u3", song("D", 60_000) to "u4")
        assertEquals(3, t.tracks.size)
        assertEquals(listOf("Voz en off", "Intro · C", "Salida · D"), t.tracks.map { it.name })
    }

    @Test fun spokenTextAtTheEdges() {
        val cues = listOf(SubtitleCue(startMs = 1_000, endMs = 3_000, text = "hola a todos"), SubtitleCue(startMs = 300_000, endMs = 302_000, text = "mitad"),
            SubtitleCue(startMs = 590_000, endMs = 598_000, text = "gracias por escuchar"))
        val t = podcast(600_000).copy(subtitles = cues)
        assertEquals("hola a todos", PodcastMusic.spokenAtStart(t)); assertEquals("gracias por escuchar", PodcastMusic.spokenAtEnd(t))
    }
}


class SubtitleReuseTest {
    private fun tl(total: Long, subs: List<Pair<Long, Long>>): Timeline {
        val base = Timeline(listOf(TimelineClip(assetId = "a", uri = "u", name = "n", sourceDurationMs = total)))
        return base.copy(subtitles = subs.mapIndexed { i, (s, e) -> SubtitleCue(id = "s$i", startMs = s, endMs = e, text = "hola") })
    }
    @Test fun reusesWhenSubtitlesCoverTheVideo() { assertTrue(SubtitleReuse.covers(tl(100_000, listOf(0L to 40_000L, 40_000L to 98_000L)))) }
    @Test fun doesNotReuseWithoutSubtitlesOrPartialOnes() {
        assertFalse(SubtitleReuse.covers(tl(100_000, emptyList())))
        assertFalse(SubtitleReuse.covers(tl(100_000, listOf(0L to 30_000L))))
        assertFalse(SubtitleReuse.covers(tl(100_000, listOf(95_000L to 99_000L))))
    }
}

class TextAnimatorTest {
    @Test fun invisibleOutsideTheWindowAndFullyVisibleInTheMiddle() {
        for (a in TextAnim.values()) {
            if (a == TextAnim.NONE) continue
            assertEquals(0f, TextAnimator.frame(a, 999, 1000, 4000).alpha, 0f)
            assertEquals(0f, TextAnimator.frame(a, 4001, 1000, 4000).alpha, 0f)
            val mid = TextAnimator.frame(a, 2500, 1000, 4000)
            assertEquals(1f, mid.alpha, 0.001f); assertEquals(1f, mid.scale, 0.001f); assertEquals(0f, mid.dy, 0.001f)
        }
    }
    @Test fun noneIsAlwaysSolidInsideTheWindow() {
        assertEquals(AnimFrame(1f, 1f, 0f), TextAnimator.frame(TextAnim.NONE, 1000, 1000, 4000))
        assertEquals(AnimFrame(1f, 1f, 0f), TextAnimator.frame(TextAnim.NONE, 4000, 1000, 4000))
    }
    @Test fun popGrowsAndSlideRisesAtTheStart() {
        val p0 = TextAnimator.frame(TextAnim.POP, 1000, 1000, 4000); val p1 = TextAnimator.frame(TextAnim.POP, 1200, 1000, 4000)
        assertTrue(p0.scale < p1.scale && p0.alpha < p1.alpha)
        val s0 = TextAnimator.frame(TextAnim.SLIDE, 1000, 1000, 4000)
        assertTrue(s0.dy > 0.05f && s0.alpha == 0f)
    }
    @Test fun fadesOutAtTheEndAndShortTextsStillWork() {
        assertTrue(TextAnimator.frame(TextAnim.FADE, 3950, 1000, 4000).alpha < 0.5f)
        val f = TextAnimator.frame(TextAnim.POP, 1150, 1000, 1300)   // dura 300 ms: entrada y salida se acortan
        assertTrue(f.alpha > 0f && f.alpha <= 1f)
    }
}

class MusicFeaturesTest {
    /** Envolvente de 20 ms: fondo de [base] dB con un golpe de +[hit] dB cada [periodMs]. */
    private fun pulses(seconds: Int, periodMs: Int, base: Float = -40f, hit: Float = 22f): FloatArray {
        val w = 20; val n = seconds * 1000 / w
        return FloatArray(n) { i -> if ((i * w) % periodMs < w * 2) base + hit else base }
    }
    @Test fun findsTheTempoOfARegularPulse() {
        assertEquals(120.0, MusicFeatures.analyze(pulses(40, 500), 20).bpm.toDouble(), 4.0)
        assertEquals(100.0, MusicFeatures.analyze(pulses(40, 600), 20).bpm.toDouble(), 4.0)
    }
    @Test fun aFlatSignalHasNoTempo() {
        assertEquals(0, MusicFeatures.analyze(FloatArray(2000) { -30f }, 20).bpm)
    }
    @Test fun loudPunchySongsHaveMoreEnergyThanSoftFlatOnes() {
        // música real nunca es plana: se agrega una variación determinista de ±3 dB entre ventanas
        val loudBase = pulses(40, 500, base = -16f, hit = 10f)
        val punchy = MusicFeatures.analyze(FloatArray(loudBase.size) { loudBase[it] + ((it * 7919) % 7 - 3) }, 20)
        val soft = MusicFeatures.analyze(FloatArray(2000) { -36f }, 20)
        assertTrue(punchy.energy > 0.62f); assertTrue(soft.energy < 0.35f)
    }
    @Test fun tooShortOrSilentGivesNoProfile() {
        assertEquals(-1f, MusicFeatures.analyze(FloatArray(10) { -20f }, 20).energy, 0f)
        assertEquals(-1f, MusicFeatures.analyze(FloatArray(2000) { -90f }, 20).energy, 0f)
    }
    @Test fun moodsFollowEnergy() {
        assertEquals(listOf("energética", "motivadora"), MusicFeatures.suggestMoods(MusicProfile(0.8f, 125, -14f)))
        assertEquals(listOf("tranquila", "emotiva"), MusicFeatures.suggestMoods(MusicProfile(0.2f, 70, -30f)))
        assertTrue(MusicFeatures.suggestMoods(MusicProfile(-1f, 0, 0f)).isEmpty())
    }
    @Test fun volumeEvensOutLoudAndSoftSongsAndKeepsUnknownAsIs() {
        val base = 0.25f
        fun t(db: Float) = MusicTrack(name = "x", fileName = "x", durationMs = 1000, loudDb = db)
        assertEquals(base, MusicFeatures.volumeFor(t(0f), base), 0f)
        assertTrue(MusicFeatures.volumeFor(t(-10f), base) < base)
        assertTrue(MusicFeatures.volumeFor(t(-28f), base) > base)
        assertTrue(MusicFeatures.volumeFor(t(-60f), base) <= base * 1.6f + 0.0001f)
    }
}

class CalloutsTest {
    private fun cue(s: Long, text: String) = SubtitleCue(id = "c$s", startMs = s, endMs = s + 4_000, text = text)
    @Test fun findsPricesPercentagesAndRoundAmountsButNotSmallCounts() {
        val cues = listOf(
            cue(0, "Hoy cuesta $94.900 con envío gratis"), cue(10_000, "Ahorras el 50 por ciento"),
            cue(20_000, "Son tres pasos y solo 1 minuto"), cue(30_000, "Más de 10 mil personas"),
            cue(40_000, "Llegó en 2 días"),
        )
        val r = Callouts.fromNumbers(cues, 10)
        assertEquals(listOf("$94.900", "50%", "10 mil"), r.map { it.text })
        assertTrue(r.all { it.kind == "dato" })
    }
    @Test fun keepsTheBestOnesSpacedApartAndInOrder() {
        val cues = listOf(cue(0, "cuesta $50.000"), cue(3_000, "y $60.000"), cue(20_000, "el 30%"))
        val r = Callouts.fromNumbers(cues, 2)
        assertEquals(2, r.size); assertTrue(r[0].startMs < r[1].startMs); assertTrue(r[1].startMs - r[0].startMs >= Callouts.MIN_GAP_MS)
    }
    @Test fun overlaysAreAnimatedStayInsideTheVideoAndAvoidExistingTexts() {
        val base = Timeline(listOf(TimelineClip(assetId = "a", uri = "u", name = "n", sourceDurationMs = 30_000)))
        val t = TimelineOps.addText(base, TextOverlay(text = "ya hay", startMs = 9_000, endMs = 12_000))
        val out = Callouts.toOverlays(t, listOf(Callout(10_000, 14_000, "50%", "dato"), Callout(20_000, 24_000, "Ideas", "idea"), Callout(29_500, 33_000, "Tarde", "seccion")))
        assertEquals(listOf("Ideas"), out.map { it.text })   // la primera choca con un texto; la última queda sin tiempo
        assertTrue(out.all { it.anim != TextAnim.NONE && it.endMs <= 30_000 })
    }
}

class TextLayoutTest {
    private fun clip() = TimelineClip(assetId = "a", uri = "content://v", name = "p.mp4", sourceDurationMs = 60_000)
    @Test fun landscapeKeepsTextOffTheCenter() {
        val L = TextLayout.forAspect(16f / 9f)
        assertTrue(L.hookY < 0.2f && L.datoY < 0.2f && L.subtitleY > 0.8f)
        val V = TextLayout.forAspect(9f / 16f)
        assertTrue(V.datoY > 0.5f && V.hookY < 0.2f)
    }
    @Test fun calloutsUseSlotsOfTheFrameShape() {
        val t = Timeline(listOf(clip()))
        val items = listOf(Callout(10_000, 12_500, "\$94.900", "dato"))
        val land = Callouts.toOverlays(t, items, 16f / 9f).single()
        val vert = Callouts.toOverlays(t, items, 9f / 16f).single()
        assertEquals(TextLayout.forAspect(16f / 9f).datoY, land.yFraction)
        assertEquals(TextLayout.forAspect(9f / 16f).datoY, vert.yFraction)
        assertTrue(land.yFraction < vert.yFraction)
    }
    @Test fun slotsFitInsideTheAllowedRange() {
        listOf(16f / 9f, 9f / 16f).forEach { a ->
            val s = TextLayout.forAspect(a)
            listOf(s.hookY, s.datoY, s.seccionY, s.ideaY, s.subtitleY).forEach { assertTrue(it in s.minY..s.maxY) }
        }
    }
}

class MusicNeedsAnalysisTest {
    private fun m(e: Float) = MusicTrack(name = "a", fileName = "a.mp3", durationMs = 1000, energy = e)
    @Test fun onlyNeverAnalyzedSongsAreListened() {
        assertTrue(m(-1f).needsAnalysis)
        assertFalse(m(-2f).needsAnalysis)   // ya se intentó
        assertFalse(m(0.4f).needsAnalysis)
        assertFalse(m(0f).needsAnalysis)
    }
}

class VisualsTest {
    private fun tl(ms: Long) = Timeline(listOf(TimelineClip(assetId = "a", uri = "content://v", name = "p.mp4", sourceDurationMs = ms)))
    @Test fun fitDropsTooShortOverlappingAndExtraPlans() {
        val plans = listOf(
            VisualPlan(3_000, 6_000, "a red toolbox"), VisualPlan(7_000, 10_000, "demasiado cerca del anterior"),
            VisualPlan(20_000, 21_000, "dura menos de 1,5 s"), VisualPlan(30_000, 90_000, "se corta al final del video"), VisualPlan(40_000, 44_000, " "))
        val r = Visuals.fit(plans, 40_000, 5)
        assertEquals(listOf(3_000L, 30_000L), r.map { it.startMs }); assertEquals(40_000L, r.last().endMs)
        assertEquals(1, Visuals.fit(plans, 40_000, 1).size)
    }
    @Test fun landscapePutsImageInTopRightAndVerticalInCenter() {
        val p = VisualPlan(3_000, 6_000, "x")
        val land = Visuals.toOverlay(p, "file:///a.png", 16f / 9f); val vert = Visuals.toOverlay(p, "file:///a.png", 9f / 16f)
        assertTrue(land.xFraction > 0.7f && land.yFraction < 0.4f)
        assertEquals(0.5f, vert.xFraction); assertTrue(vert.widthFraction >= land.widthFraction)
    }
    @Test fun verticalImagesAlternateBetweenTheTwoSafeZoneBoxes() {
        val p = VisualPlan(3_000, 6_000, "x"); val v = 9f / 16f
        val a = Visuals.toOverlay(p, "u", v, 0); val b = Visuals.toOverlay(p, "u", v, 1); val c = Visuals.toOverlay(p, "u", v, 2)
        assertTrue(a.yFraction > 0.6f && b.yFraction < 0.3f); assertEquals(a.yFraction, c.yFraction)
        assertTrue(b.aspect > a.aspect && a.aspect > 1.5f)
        assertEquals("16:9", Visuals.BOTTOM_BOX.request); assertEquals("21:9", Visuals.TOP_BOX.request)
        assertEquals("1:1", Visuals.slot(16f / 9f).request)
    }
    @Test fun centerCropMatchesTheRequestedShape() {
        val r = Visuals.centerCrop(1024, 1024, 21f / 9f)   // cuadrada -> banda ancha
        assertEquals(1024, r[2]); assertEquals(438, r[3]); assertEquals(293, r[1])
        val q = Visuals.centerCrop(1920, 1080, 1f)          // ancha -> cuadrada
        assertEquals(1080, q[2]); assertEquals(1080, q[3]); assertEquals(420, q[0])
        val same = Visuals.centerCrop(1600, 900, 16f / 9f); assertEquals(1600, same[2]); assertEquals(900, same[3])
    }
    @Test fun addImageClampsToTheVideoAndRemoveWorks() {
        var t = TimelineOps.addImage(tl(10_000), ImageOverlay(uri = "u", startMs = 9_900, endMs = 50_000, widthFraction = 5f, xFraction = -1f))
        val i = t.images.single()
        assertTrue(i.endMs <= 10_000 && i.endMs - i.startMs >= TimelineOps.MIN_TEXT_MS)
        assertEquals(1f, i.widthFraction); assertEquals(0f, i.xFraction)
        assertTrue(TimelineOps.removeImage(t, i.id).images.isEmpty())
    }
    @Test fun reelCarriesImagesOfItsWindowShifted() {
        val t = TimelineOps.addImage(tl(60_000), ImageOverlay(uri = "u", startMs = 25_000, endMs = 28_000))
        val reel = TimelineOps.reel(t, 20_000, 40_000)
        assertEquals(5_000L, reel.images.single().startMs)
        assertTrue(TimelineOps.reel(t, 0, 10_000).images.isEmpty())
    }
}

class MusicFadeTest {
    @Test fun introIsQuieterAndFadesLongerThanBefore() {
        val m = MusicTrack(name = "c", fileName = "c.mp3", durationMs = 120_000, loudDb = -8f)   // canción fuerte
        val t = Timeline(listOf(TimelineClip(assetId = "a", uri = "u", name = "n", sourceDurationMs = 300_000)))
        val r = PodcastMusic.apply(t, m to "file:///i.mp3", m to "file:///o.mp3")
        val intro = r.tracks.first { it.name.startsWith(PodcastMusic.INTRO_PREFIX) }
        val outro = r.tracks.first { it.name.startsWith(PodcastMusic.OUTRO_PREFIX) }
        assertTrue(intro.volume <= 0.32f); assertTrue(outro.volume <= 0.4f)
        assertTrue(intro.fadeOutMs >= 4_000 && intro.fadeInMs >= 2_000); assertTrue(outro.fadeOutMs >= 8_000)
        assertEquals(3000L, AudioTrack(kind = TrackKind.MUSIC, uri = "u", name = "n", durationMs = 1000).fadeOutMs)   // las pistas normales también se apagan en 3 s
    }
}

class FrameFitTest {
    private val wide = 16f / 9f; private val tall = 9f / 16f
    @Test fun fillKeepsOldBehaviourAndWholeShowsEverything() {
        assertEquals(1f, FrameFit.scale(wide, tall, 0f), 1e-6f)
        val whole = FrameFit.scale(wide, tall, 1f)
        assertEquals(tall / wide, whole, 1e-4f)                        // 16:9 en 9:16 cabe a ~32 % de tamaño
        assertEquals(1f, FrameFit.visibleWidth(wide, tall, 1f), 1e-3f)  // se ve todo el ancho
        assertEquals(tall / wide, FrameFit.visibleWidth(wide, tall, 0f), 1e-4f)   // llenar: solo ~32 % del ancho
    }
    @Test fun middleShowsAboutHalfOfTheWidth() {
        val v = FrameFit.visibleWidth(wide, tall, 0.5f)
        assertTrue(v in 0.45f..0.52f)
    }
    @Test fun alreadyVerticalVideoIsUnchangedAndBadInputIsSafe() {
        assertEquals(1f, FrameFit.scale(tall, tall, 1f), 1e-6f)
        assertEquals(1f, FrameFit.scale(0f, tall, 1f)); assertEquals(1f, FrameFit.scale(wide, 0f, 1f))
        assertTrue(FrameFit.scale(wide, tall, 5f) >= tall / wide - 1e-4f)
    }
    @Test fun setFitClampsAndFitAllAppliesToEveryClip() {
        val a = TimelineClip(id = "a", assetId = "a", uri = "u", name = "a", sourceDurationMs = 5000); val b = a.copy(id = "b")
        val t = TimelineOps.setFitAll(Timeline(listOf(a, b)), 3f)
        assertTrue(t.clips.all { it.fitAmount == 1f })
        assertEquals(0.4f, TimelineOps.setFit(t, "a", 0.4f).clips[0].fitAmount); assertEquals(1f, TimelineOps.setFit(t, "a", 0.4f).clips[1].fitAmount)
    }
}
