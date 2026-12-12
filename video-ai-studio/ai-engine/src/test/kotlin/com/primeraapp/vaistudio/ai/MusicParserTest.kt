package com.primeraapp.vaistudio.ai

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class MusicParserTest {
    @Test fun keepsOnlyKnownIdsInRangeOnePerReel() {
        val j = JSONObject("""{"picks":[{"reelIndex":1,"trackId":"b","why":" ok "},{"reelIndex":0,"trackId":"zzz"},{"reelIndex":0,"trackId":"a"},{"reelIndex":0,"trackId":"b"},{"reelIndex":7,"trackId":"a"},{"trackId":"a"}]}""")
        val r = MusicParser.parse(j, 2, setOf("a", "b"))
        assertEquals(listOf(0 to "a", 1 to "b"), r.map { it.reelIndex to it.trackId })
        assertEquals("ok", r[1].why)
        assertTrue(MusicParser.parse(JSONObject("{}"), 2, setOf("a")).isEmpty())
    }
}
