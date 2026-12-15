package com.primeraapp.vaistudio.ai

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class VisualParserTest {
    @Test fun keepsOnlyValidSpacedPlansInsideTheVideo() {
        val j = JSONObject("""{"visuals":[
            {"prompt":"a red toolbox on a table","startMs":5000,"endMs":8000},
            {"prompt":"too close to previous one","startMs":9000,"endMs":12000},
            {"prompt":"corta","startMs":20000,"endMs":23000},
            {"prompt":"outside the video duration","startMs":99000,"endMs":102000},
            {"prompt":"a growing plant in a pot","startMs":30000,"endMs":34000}]}""")
        assertEquals(listOf(5000L, 30000L), VisualParser.parse(j, 60_000, 5).map { it.startMs })
    }
    @Test fun missingListIsEmpty() { assertTrue(VisualParser.parse(JSONObject("{}"), 60_000, 3).isEmpty()) }
    @Test fun decodeImageChecksData() {
        val bytes = ByteArray(300) { it.toByte() }
        val ok = JSONObject().put("data", java.util.Base64.getEncoder().encodeToString(bytes))
        assertArrayEquals(bytes, VisualParser.decodeImage(ok))
        assertThrows(TranscriptionException::class.java) { VisualParser.decodeImage(JSONObject()) }
        assertThrows(TranscriptionException::class.java) { VisualParser.decodeImage(JSONObject().put("data", "###no-base64###")) }
        assertThrows(TranscriptionException::class.java) { VisualParser.decodeImage(JSONObject().put("data", "QUJD")) }
    }
}
