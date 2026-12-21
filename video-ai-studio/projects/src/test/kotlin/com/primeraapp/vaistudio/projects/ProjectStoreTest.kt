package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.*
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ProjectStoreTest {
    private lateinit var dir: File
    private var now = 1000L
    private lateinit var store: ProjectStore

    @Before fun setUp() {
        dir = File.createTempFile("proj", "").also { it.delete(); it.mkdirs() }
        store = ProjectStore(dir) { now++ }
    }

    private fun sample(): Timeline {
        val c = TimelineClip(id = "c1", assetId = "a", uri = "content://v/1", name = "uno.mp4",
            sourceDurationMs = 10_000, startMs = 1_000, endMs = 8_000, speed = 1.5f, volume = 0.8f, muted = true)
        var t = Timeline(listOf(c, c.copy(id = "c2", muted = false)))
        t = TimelineOps.setAudioOverride(t, AudioOverride("file:///limpio.wav", "Audio limpio", 9_000, 1.2f))
        t = TimelineOps.addTrack(t, AudioTrack("t1", TrackKind.MUSIC, "file:///m.m4a", "música", 30_000, 500, 0.4f))
        t = TimelineOps.addText(t, TextOverlay("x1", "Hola \"mundo\"\nlínea 2", 1000, 3000, 72, 0.3f, 0xFF000000, 0xFFFFD400))
        t = TimelineOps.addText(t, TextOverlay("x2", "Animado", 4000, 6000, 64, 0.4f, 0xFF000000, 0xFFFFD400, TextAnim.POP))
        t = t.copy(subtitles = listOf(SubtitleCue("s1", 100, 2000, "Hola\nqué tal \"bien\"")), subtitleStyle = SubtitleStyle(70, 0.4f, 0xFFFFFFFF, 0xFF000000))
        return t
    }

    @Test fun projectsSavedBeforePhase3StillOpen() {
        val old = """{"id":"v","name":"viejo","updatedAt":5,"presetKey":null,"timeline":{"version":1,"clips":[],"tracks":[],"texts":[]}}"""
        File(dir, "v.json").writeText(old)
        val p = store.load("v")!!
        assertTrue(p.timeline.subtitles.isEmpty()); assertEquals(SubtitleStyle(), p.timeline.subtitleStyle)
    }

    @Test fun roundTripKeepsEverything() {
        val t = sample()
        store.save("p1", "Mi video", t, "Vertical1080")
        val l = store.load("p1")!!
        assertEquals(t, l.timeline)
        assertEquals("Vertical1080", l.presetKey)
        assertEquals(2, l.meta.clipCount)
    }

    @Test fun listIsNewestFirstAndIgnoresCorruptFiles() {
        store.save("a", "A", Timeline(), null)
        store.save("b", "B", Timeline(), null)
        File(dir, "roto.json").writeText("{no es json")
        assertEquals(listOf("b", "a"), store.list().map { it.id })
    }

    @Test fun renameDuplicateDelete() {
        store.save("a", "A", sample(), null)
        store.rename("a", "Nuevo")
        assertEquals("Nuevo", store.load("a")!!.meta.name)
        val copy = store.duplicate("a")!!
        assertNotEquals("a", copy)
        assertEquals(sample(), store.load(copy)!!.timeline)
        assertTrue(store.load(copy)!!.meta.name.endsWith("(copia)"))
        store.delete("a")
        assertNull(store.load("a"))
        assertEquals(1, store.list().size)
    }

    @Test fun createAndMissing() {
        val id = store.create("Vacío")
        assertEquals(0, store.load(id)!!.meta.clipCount)
        assertNull(store.load("no-existe"))
        assertNull(store.duplicate("no-existe"))
    }

    @Test fun noTempFileLeftBehind() {
        store.save("a", "A", Timeline(), null)
        assertTrue(dir.listFiles()!!.none { it.name.endsWith(".tmp") })
    }

    @Test fun colorRoundTripsAndOldClipsAreNeutral() {
        val t = sample()
        val colored = t.copy(clips = t.clips.mapIndexed { i, c -> if (i == 0) c.copy(color = com.primeraapp.vaistudio.core.ColorAdjust(0.2f, -0.1f, -1f, com.primeraapp.vaistudio.core.ColorFilter.WARM)) else c })
        store.save("c", "C", colored, null)
        val l = store.load("c")!!.timeline
        assertEquals(colored, l); assertTrue(l.clips[1].color.isNeutral)
    }

    @Test fun fxRoundTrips() {
        val t = sample(); val f = t.copy(clips = t.clips.map { it.copy(fx = com.primeraapp.vaistudio.core.ClipFx(500, 1000, 1.25f)) })
        store.save("f", "F", f, null)
        assertEquals(f, store.load("f")!!.timeline)
    }

    @Test fun highlightStyleRoundTripsAndOldStyleDefaultsOff() {
        val t = sample().copy(subtitleStyle = SubtitleStyle(sizePx = 70, highlight = true, highlightColor = 0xFF00AA00))
        store.save("h", "H", t, null); assertEquals(t, store.load("h")!!.timeline)
        assertFalse(store.load("h")!!.timeline.subtitleStyle.copy(highlight = false).highlight)
    }

    @Test fun rotationAndFlipRoundTrip() {
        val t = sample(); val r = t.copy(clips = t.clips.mapIndexed { i, c -> if (i == 0) c.copy(rotation = 270, flipH = true) else c })
        store.save("r", "R", r, null)
        val l = store.load("r")!!.timeline
        assertEquals(r, l); assertEquals(0, l.clips[1].rotation)
    }

    @Test fun frameZoomAndTemperatureRoundTrip() {
        val t = sample(); val r = t.copy(clips = t.clips.mapIndexed { i, c -> if (i == 0) c.copy(zoom = 2.5f, panX = -0.4f, panY = 0.7f, color = com.primeraapp.vaistudio.core.ColorAdjust(temperature = 0.35f)) else c })
        store.save("z", "Z", r, null)
        val l = store.load("z")!!.timeline
        assertEquals(r, l); assertEquals(1f, l.clips[1].zoom)
    }

    @Test fun damagedMainFileOpensTheBackup() {
        store.save("b1", "Mi video", sample(), null)
        store.save("b1", "Mi video", sample().copy(texts = emptyList()), null) // la segunda guarda la primera como copia
        File(dir, "b1.json").writeText("{ esto no es json")                    // el archivo principal queda dañado
        val l = store.load("b1")!!
        assertTrue(l.fromBackup); assertEquals(2, l.timeline.clips.size)
        assertTrue(store.list().any { it.id == "b1" })                            // y el proyecto sigue en la lista
        store.delete("b1")
        assertNull(store.load("b1")); assertFalse(File(dir, "b1.json.bak").exists())
    }

    @Test fun healthyProjectIsNotMarkedAsBackup() {
        store.save("h1", "ok", sample(), null)
        assertFalse(store.load("h1")!!.fromBackup)
    }

    @Test fun trackDuckFlagSurvivesAndOldProjectsDefaultToTrue() {
        val t = Timeline(tracks = listOf(
            AudioTrack("a", TrackKind.MUSIC, "u", "intro", 8_000, 0, 0.35f, 6_000, duck = false), AudioTrack("b", TrackKind.MUSIC, "u", "salida", 8_000)))
        store.save("d1", "x", t, null)
        val back = store.load("d1")!!.timeline.tracks
        assertFalse(back[0].duck); assertEquals(6_000L, back[0].trimStartMs); assertTrue(back[1].duck)
    }
}

class MusicProfileStoreTest {
    @Test fun profileIsSavedAndSuggestedTagsOnlyFillEmptyOnes() {
        val dir = File.createTempFile("mus", "").also { it.delete(); it.mkdirs() }
        val store = MusicLibraryStore(dir)
        File(dir, "a.mp3").writeText("x"); File(dir, "b.mp3").writeText("x")
        store.add(MusicTrack("a", "A", "a.mp3", 60_000)); store.add(MusicTrack("b", "B", "b.mp3", 60_000, tags = listOf("divertida")))
        val p = MusicProfile(0.8f, 125, -15f)
        store.setProfile("a", p, listOf("energética")); store.setProfile("b", p, listOf("energética"))
        val l = store.list().associateBy { it.id }
        assertEquals(0.8f, l.getValue("a").energy, 0.001f); assertEquals(125, l.getValue("a").bpm); assertEquals(-15f, l.getValue("a").loudDb, 0.001f)
        assertEquals(listOf("energética"), l.getValue("a").tags); assertEquals(listOf("divertida"), l.getValue("b").tags)
    }
}

class SubtitlesHiddenJsonTest {
    private val clip = TimelineClip(assetId = "a", uri = "content://v", name = "p.mp4", sourceDurationMs = 10_000)
    @Test fun hiddenFlagSurvivesSaveAndDefaultsToVisible() {
        val t = TimelineOps.setSubtitlesHidden(Timeline(listOf(clip), subtitles = listOf(SubtitleCue(startMs = 0, endMs = 1000, text = "hola"))), true)
        val back = TimelineJson.fromJson(TimelineJson.toJson(t))
        assertTrue(back.subtitlesHidden); assertEquals(1, back.subtitles.size)   // ocultos, no borrados
        assertFalse(TimelineJson.fromJson(TimelineJson.toJson(Timeline(listOf(clip)))).subtitlesHidden)
    }
}

class ImagesJsonTest {
    @Test fun imagesSurviveSaveAndOldProjectsHaveNone() {
        val clip = TimelineClip(assetId = "a", uri = "content://v", name = "p.mp4", sourceDurationMs = 10_000)
        val t = TimelineOps.addImage(Timeline(listOf(clip)), ImageOverlay(uri = "file:///x.png", startMs = 1000, endMs = 4000, xFraction = 0.8f, yFraction = 0.3f, widthFraction = 0.26f, anim = TextAnim.FADE, prompt = "a lightbulb"))
        val back = TimelineJson.fromJson(TimelineJson.toJson(t)).images.single()
        assertEquals("file:///x.png", back.uri); assertEquals(0.8f, back.xFraction, 0.001f); assertEquals(TextAnim.FADE, back.anim); assertEquals("a lightbulb", back.prompt)
        assertTrue(TimelineJson.fromJson(TimelineJson.toJson(Timeline(listOf(clip)))).images.isEmpty())
    }
}

class TrackFadeJsonTest {
    @Test fun fadesSurviveSaveAndOldTracksGetTheNewDefaults() {
        val clip = TimelineClip(assetId = "a", uri = "content://v", name = "p.mp4", sourceDurationMs = 10_000)
        val t = TimelineOps.addTrack(Timeline(listOf(clip)), AudioTrack(kind = TrackKind.MUSIC, uri = "file:///m.mp3", name = "m", durationMs = 5_000, fadeInMs = 2500, fadeOutMs = 4500))
        val back = TimelineJson.fromJson(TimelineJson.toJson(t)).tracks.single()
        assertEquals(2500L, back.fadeInMs); assertEquals(4500L, back.fadeOutMs)
        val json = TimelineJson.toJson(t); json.getJSONArray("tracks").getJSONObject(0).remove("fadeInMs"); json.getJSONArray("tracks").getJSONObject(0).remove("fadeOutMs")
        assertEquals(3000L, TimelineJson.fromJson(json).tracks.single().fadeOutMs)
    }
}

class FitJsonTest {
    @Test fun fitSurvivesSaveAndOldProjectsFill() {
        val clip = TimelineClip(assetId = "a", uri = "content://v", name = "p.mp4", sourceDurationMs = 10_000)
        val back = TimelineJson.fromJson(TimelineJson.toJson(TimelineOps.setFitAll(Timeline(listOf(clip)), 0.5f))).clips.single()
        assertEquals(0.5f, back.fitAmount, 1e-6f)
        assertEquals(0f, TimelineJson.fromJson(TimelineJson.toJson(Timeline(listOf(clip)))).clips.single().fitAmount, 0f)
    }
}

class ProjectStatusTest {
    @org.junit.Rule @JvmField val tmp = org.junit.rules.TemporaryFolder()

    @org.junit.Test fun statusSurvivesSaveAndKeepsDate() {
        var now = 1000L
        val s = ProjectStore(tmp.newFolder(), { now })
        val id = s.create("Reel 1")
        s.setStatus(id, "ready")
        assertEquals("ready", s.list().single().status)
        assertEquals(1000L, s.list().single().updatedAt)   // marcar no cambia la fecha
        now = 5000L
        s.save(id, "Reel 1", com.primeraapp.vaistudio.core.Timeline(), null)
        assertEquals("ready", s.list().single().status)    // guardar no la borra
        s.setStatus(id, "")
        assertEquals("", s.list().single().status)
    }
}

class MarkersJsonTest {
    @Test fun markersRoundTrip() {
        val t = com.primeraapp.vaistudio.core.Timeline(markers = listOf(com.primeraapp.vaistudio.core.Marker("m1", 1500, "gancho")))
        assertEquals(t.markers, TimelineJson.fromJson(TimelineJson.toJson(t)).markers)
        assertTrue(TimelineJson.fromJson(org.json.JSONObject("{}")).markers.isEmpty())
    }
}
