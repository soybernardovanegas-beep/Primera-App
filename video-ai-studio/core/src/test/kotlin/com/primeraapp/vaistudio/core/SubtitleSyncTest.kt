package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Después de quitar silencios cada subtítulo debe seguir cayendo sobre el MISMO instante del contenido (no se desincroniza). */
class SubtitleSyncTest {
    private fun clip(id: String, ms: Long, speed: Float = 1f) = TimelineClip(id = id, assetId = id, uri = "content://$id", name = id, sourceDurationMs = ms, speed = speed)

    /** Instante de la línea de tiempo donde queda el punto [srcMs] de la fuente del clip [uri], según los clips resultantes (null si fue quitado). */
    private fun timelinePosOf(t: Timeline, uri: String, srcMs: Long): Long? {
        var acc = 0L
        for (c in t.clips) {
            if (c.uri == uri && srcMs >= c.startMs && srcMs <= c.endMs) return acc + ((srcMs - c.startMs) / c.speed).toLong()
            acc += c.durationMs
        }
        return null
    }

    @Test fun subtitlesStayOnTheirContentAfterManySilenceCuts() {
        val rnd = Random(7)
        repeat(60) { round ->
            val speed = if (round % 3 == 0) 1.25f else 1f
            val a = clip("a", 240_000, speed); val b = clip("b", 120_000)
            // subtítulos pegados a sus instantes de la fuente de cada clip (tiempos de la timeline antes de cortar)
            val cues = mutableListOf<Triple<String, Long, SubtitleCue>>()   // uri, fuente, cue
            var tl = 0L
            for (c in listOf(a, b)) {
                var s = 1_000L
                while (s < c.sourceDurationMs - 3_000) {
                    cues += Triple(c.uri, s, SubtitleCue(startMs = tl + (s / c.speed).toLong(), endMs = tl + ((s + 1_500) / c.speed).toLong(), text = "c$s${c.id}"))
                    s += 2_000L + rnd.nextLong(0, 1_500)
                }
                tl += c.durationMs
            }
            var t = Timeline(listOf(a, b), subtitles = cues.map { it.third })
            // silencios al azar (60 por clip) en milisegundos de la FUENTE
            for (c in listOf(a, b)) {
                val keep = mutableListOf<LongRange>(); var pos = 0L
                while (pos < c.sourceDurationMs) {
                    val cut = if (rnd.nextInt(4) == 0) rnd.nextLong(600, 1_200) else 0L
                    val len = rnd.nextLong(1_500, 4_000)
                    val end = minOf(pos + len, c.sourceDurationMs)
                    keep += pos..end
                    pos = end + cut
                }
                t = TimelineOps.keepRanges(t, c.id, keep)
            }
            val byText = t.subtitles.associateBy { it.text }
            for ((uri, src, cue) in cues) {
                val got = byText["c$src${uri.removePrefix("content://")}"] ?: continue   // los que caen en lo quitado desaparecen
                val expected = timelinePosOf(t, uri, src) ?: continue
                assertTrue("round $round: subtítulo en fuente $src de $uri quedó en ${got.startMs} y el contenido está en $expected", kotlin.math.abs(got.startMs - expected) <= 60)
            }
        }
    }
}

class SubtitleStretchTest {
    @Test fun onlyRealDriftIsCorrected() {
        assertEquals(1.0, SubtitleSync.stretchFactor(120_000, 120_040), 0.0)      // 40 ms: ruido de medición
        assertEquals(1.0, SubtitleSync.stretchFactor(120_000, 0), 0.0)
        assertEquals(1.0, SubtitleSync.stretchFactor(120_000, 200_000), 0.0)      // 40 % de diferencia: no es un desvío de empalmes
        assertEquals(120_000.0 / 121_500.0, SubtitleSync.stretchFactor(120_000, 121_500), 1e-9)   // el audio quedó 1,5 s largo
    }
    @Test fun stretchMapsAudioTimeBackToTimelineTime() {
        val k = SubtitleSync.stretchFactor(100_000, 102_000)
        val s = SubtitleSync.stretch(listOf(SubtitleCue(startMs = 51_000, endMs = 52_020, text = "x")), k).single()
        assertEquals(50_000.0, s.startMs.toDouble(), 1.0); assertEquals(1_020.0, (s.endMs - s.startMs).toDouble(), 25.0)
        assertEquals(listOf(SubtitleCue(id = "a", startMs = 1, endMs = 2, text = "t")), SubtitleSync.stretch(listOf(SubtitleCue(id = "a", startMs = 1, endMs = 2, text = "t")), 1.0))
    }
    @Test fun shiftMovesAllCuesAndClampsToTheVideo() {
        val c = TimelineClip(assetId = "a", uri = "u", name = "n", sourceDurationMs = 10_000)
        val t = Timeline(listOf(c), subtitles = listOf(SubtitleCue(startMs = 100, endMs = 1_100, text = "a"), SubtitleCue(startMs = 9_000, endMs = 10_000, text = "b")))
        val back = SubtitleSync.shift(t, -500).subtitles
        assertEquals(0L, back[0].startMs); assertEquals(600L, back[0].endMs); assertEquals(8_500L, back[1].startMs)
        val fwd = SubtitleSync.shift(t, 800).subtitles
        assertEquals(900L, fwd[0].startMs); assertEquals(10_000L, fwd[1].endMs)
        assertTrue(SubtitleSync.shift(t, 9_950).subtitles.size <= 1)   // lo que queda fuera del video desaparece
    }
}
