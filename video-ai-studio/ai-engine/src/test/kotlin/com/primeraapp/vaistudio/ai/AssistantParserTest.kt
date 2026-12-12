package com.primeraapp.vaistudio.ai

import com.primeraapp.vaistudio.ai.AssistantAction.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AssistantParserTest {
    private fun parse(s: String) = AssistantParser.parse(JSONObject(s))

    @Test fun clampsEveryNumber() {
        val p = parse("""{"actions":[{"type":"set_speed","speed":99},{"type":"set_volume","volume":-3},{"type":"remove_silences","sensitivity":7,"minSilenceMs":5},{"type":"trim_to_duration","seconds":100000}]}""")
        assertEquals(SetSpeed(4f), p.actions[0]); assertEquals(SetVolume(0f), p.actions[1])
        assertEquals(RemoveSilences(1f, 300), p.actions[2]); assertEquals(TrimToDuration(600), p.actions[3])
    }

    @Test fun dropsUnknownAndInvalidActionsAndReportsThem() {
        val p = parse("""{"actions":[{"type":"delete_project"},{"type":"set_format","format":"8k"},{"type":"add_text","text":"  "},{"type":"subtitle_style","style":"verde"},{"type":"add_subtitles"}]}""")
        assertEquals(listOf(AddSubtitles), p.actions)
        assertEquals(4, p.unsupported.size)
        assertTrue(p.sendsAudio)
    }

    @Test fun jsonNullsAreNotTheStringNull() {
        val p = parse("""{"actions":[{"type":"subtitle_style","style":"rojo","size":null}],"unsupported":[null,"  ","Sin música"]}""")
        assertEquals(SubtitleStyleChange("rojo", null), p.actions[0])
        assertEquals(listOf("Sin música"), p.unsupported)
    }

    @Test fun addTextFixesTimesAndDefaults() {
        val a = parse("""{"actions":[{"type":"add_text","text":"OFERTA","startSec":5,"endSec":1,"position":"arriba"}]}""").actions[0] as AddText
        assertEquals(5.5, a.endSec, 1e-9); assertEquals("center", a.position)
        assertEquals(60, (parse("""{"actions":[{"type":"add_text","text":"${"x".repeat(100)}"}]}""").actions[0] as AddText).text.length)
    }

    @Test fun limitsActionCountAndSurvivesGarbage() {
        val many = (1..20).joinToString(",") { """{"type":"add_subtitles"}""" }
        assertEquals(8, parse("""{"actions":[$many]}""").actions.size)
        assertEquals(AssistantPlan(emptyList(), emptyList()), parse("{}"))
        assertEquals(0, parse("""{"actions":"hola","unsupported":5}""").actions.size)
    }

    @Test fun everyActionHasHumanDescription() {
        listOf(RemoveSilences(.5f, 600), AddSubtitles, SetSpeed(1.5f), SetVolume(1f), MuteOriginal, TrimToDuration(30), SetFormat("vertical_1080"),
            SubtitleStyleChange("rojo", "grande"), AddText("Hola", 1.0, 3.0, "top")).forEach { assertTrue(it.describe().isNotBlank()) }
        assertTrue(AddText("Hola", 1.0, 3.0, "top").describe().contains("arriba"))
    }

    @Test fun usageParsesLimitsAndUnlimited() {
        val u = Usage.parse(JSONObject("""{"name":"Ana","day":"2026-12-12","kinds":{"transcribe":{"limit":30,"used":4,"remaining":26},"assistant":{"limit":null,"used":7,"remaining":null},"generate":{"limit":0,"used":0,"remaining":0}}}"""))
        assertEquals(3, u.items.size)
        assertEquals(26, u.items[0].remaining); assertNull(u.items[1].limit)
        val d = u.describe()
        assertTrue(d.contains("4 de 30 (quedan 26)")); assertTrue(d.contains("7 hoy (sin límite)"))
    }
}
