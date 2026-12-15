package com.primeraapp.vaistudio.ai

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CalloutParserTest {
    @Test fun keepsOnlyValidShortSpacedCallouts() {
        val j = JSONObject("""{"callouts":[
            {"text":"$94.900","kind":"dato","startMs":5000,"endMs":8000},
            {"text":"muy cerca","kind":"idea","startMs":9000,"endMs":12000},
            {"text":"","kind":"idea","startMs":20000,"endMs":23000},
            {"text":"una frase demasiado larga para mostrar","kind":"idea","startMs":30000,"endMs":33000},
            {"text":"Fuera","kind":"idea","startMs":99000,"endMs":102000},
            {"text":"Envío gratis","kind":"inventado","startMs":40000,"endMs":43000}]}""")
        val r = CalloutParser.parse(j, 60_000, 5)
        assertEquals(listOf("$94.900", "Envío gratis"), r.map { it.text })
        assertEquals(listOf("dato", "idea"), r.map { it.kind })
    }
    @Test fun missingListIsEmpty() { assertTrue(CalloutParser.parse(JSONObject("{}"), 60_000, 3).isEmpty()) }
}
