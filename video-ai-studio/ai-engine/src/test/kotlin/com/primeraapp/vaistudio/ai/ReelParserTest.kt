package com.primeraapp.vaistudio.ai

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReelParserTest {
    private fun parse(s: String, dur: Long = 100_000, max: Int = 3) = ReelParser.parse(JSONObject(s), dur, max)

    @Test fun acceptsValidReelsAndBoundsTexts() {
        val r = parse("""{"reels":[{"startMs":10000,"endMs":40000,"title":"  Gancho fuerte  ","reason":"explica el problema"},{"startMs":50000,"endMs":999999,"title":"","reason":""}]}""")
        assertEquals(2, r.size)
        assertEquals("Gancho fuerte", r[0].title)
        assertEquals(100_000L, r[1].endMs)            // se acota a la duración del video
        assertEquals("Reel 2", r[1].title)
    }

    @Test fun dropsOverlapsTooShortMissingFieldsAndRespectsMax() {
        val r = parse("""{"reels":[{"startMs":0,"endMs":30000},{"startMs":20000,"endMs":50000},{"startMs":60000,"endMs":61000},{"title":"x"},{"startMs":60000,"endMs":80000},{"startMs":85000,"endMs":99000},{"startMs":-5,"endMs":2}]}""", max = 2)
        assertEquals(listOf(0L to 30_000L, 60_000L to 80_000L), r.map { it.startMs to it.endMs })
        assertTrue(parse("{}").isEmpty())
    }
}
