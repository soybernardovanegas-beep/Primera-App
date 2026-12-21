package com.primeraapp.vaistudio.projects

import com.primeraapp.vaistudio.core.AudioOverride
import com.primeraapp.vaistudio.core.ClipFx
import com.primeraapp.vaistudio.core.StabTrack
import com.primeraapp.vaistudio.core.ColorAdjust
import com.primeraapp.vaistudio.core.ColorFilter
import com.primeraapp.vaistudio.core.AudioTrack
import com.primeraapp.vaistudio.core.SubtitleCue
import com.primeraapp.vaistudio.core.SubtitleFonts
import com.primeraapp.vaistudio.core.SubtitleStyle
import com.primeraapp.vaistudio.core.TextOverlay
import com.primeraapp.vaistudio.core.ImageOverlay
import com.primeraapp.vaistudio.core.Marker
import com.primeraapp.vaistudio.core.PipClip
import com.primeraapp.vaistudio.core.Timeline
import com.primeraapp.vaistudio.core.TimelineClip
import com.primeraapp.vaistudio.core.TrackKind
import org.json.JSONArray
import org.json.JSONObject

/** Serialización de la estructura de edición (no guarda el video, solo referencias y ajustes). */
object TimelineJson {
    const val VERSION = 1

    fun toJson(t: Timeline): JSONObject = JSONObject().apply {
        put("version", VERSION)
        put("clips", JSONArray().also { a -> t.clips.forEach { a.put(clip(it)) } })
        t.audioOverride?.let { o ->
            put("audioOverride", JSONObject().put("uri", o.uri).put("name", o.name)
                .put("durationMs", o.durationMs).put("volume", o.volume.toDouble()))
        }
        put("tracks", JSONArray().also { a -> t.tracks.forEach { a.put(track(it)) } })
        put("texts", JSONArray().also { a -> t.texts.forEach { a.put(text(it)) } })
        put("subtitles", JSONArray().also { a -> t.subtitles.forEach { a.put(JSONObject().put("id", it.id).put("startMs", it.startMs).put("endMs", it.endMs).put("text", it.text)) } })
        if (t.duckMusic) put("duckMusic", true)
        if (t.subtitlesHidden) put("subtitlesHidden", true)
        if (t.markers.isNotEmpty()) put("markers", JSONArray(t.markers.map { m -> JSONObject().put("id", m.id).put("ms", m.ms).put("name", m.name) }))
        if (t.pips.isNotEmpty()) put("pips", JSONArray(t.pips.map { p -> JSONObject().put("id", p.id).put("uri", p.uri).put("name", p.name).put("src", p.sourceDurationMs).put("startMs", p.startMs).put("endMs", p.endMs).put("atMs", p.atMs).put("x", p.xFraction.toDouble()).put("y", p.yFraction.toDouble()).put("w", p.widthFraction.toDouble()).put("vol", p.volume.toDouble()).put("round", p.rounded) }))
        if (t.images.isNotEmpty()) put("images", JSONArray(t.images.map { i -> JSONObject().put("id", i.id).put("uri", i.uri).put("startMs", i.startMs).put("endMs", i.endMs).put("x", i.xFraction.toDouble()).put("y", i.yFraction.toDouble()).put("w", i.widthFraction.toDouble()).put("anim", i.anim.name).put("prompt", i.prompt).also { o -> if (i.aspect != 1f) o.put("aspect", i.aspect.toDouble()) } }))
        put("subtitleStyle", t.subtitleStyle.let { JSONObject().put("sizePx", it.sizePx).put("yFraction", it.yFraction.toDouble()).put("textColor", it.textColor).put("bgColor", it.bgColor).put("highlight", it.highlight).put("highlightColor", it.highlightColor).put("font", it.font).put("shape", it.shape.name).apply { if (it.keywords) put("keywords", true).put("keywordColor", it.keywordColor); if (it.anim != com.primeraapp.vaistudio.core.SubtitleAnim.NONE) put("anim", it.anim.name) } })
    }

    fun fromJson(o: JSONObject): Timeline = Timeline(
        clips = o.optJSONArray("clips").objects().map {
            TimelineClip(
                id = it.getString("id"), assetId = it.getString("assetId"), uri = it.getString("uri"),
                name = it.getString("name"), sourceDurationMs = it.getLong("sourceDurationMs"),
                startMs = it.getLong("startMs"), endMs = it.getLong("endMs"),
                speed = it.getDouble("speed").toFloat(), volume = it.getDouble("volume").toFloat(),
                muted = it.getBoolean("muted"),
                color = it.optJSONObject("color")?.let { c ->
                    ColorAdjust(c.optDouble("brightness", 0.0).toFloat(), c.optDouble("contrast", 0.0).toFloat(), c.optDouble("saturation", 0.0).toFloat(),
                        runCatching { ColorFilter.valueOf(c.optString("filter", "NONE")) }.getOrDefault(ColorFilter.NONE), c.optDouble("temperature", 0.0).toFloat()).clamped()
                } ?: ColorAdjust(),
                rotation = (it.optInt("rotation", 0) / 90 * 90).mod(360), flipH = it.optBoolean("flipH", false),
                zoom = it.optDouble("zoom", 1.0).toFloat().coerceIn(1f, 4f), panX = it.optDouble("panX", 0.0).toFloat().coerceIn(-1f, 1f), panY = it.optDouble("panY", 0.0).toFloat().coerceIn(-1f, 1f),
                fitAmount = it.optDouble("fit", 0.0).toFloat().coerceIn(0f, 1f),
                reframeX = it.optDouble("reframeX", 0.0).toFloat().coerceIn(-1f, 1f),
                stab = it.optJSONObject("stab")?.let { st ->
                    runCatching {
                        val dx = st.getJSONArray("dx"); val dy = st.getJSONArray("dy")
                        StabTrack(st.getLong("firstMs"), st.getLong("stepMs"), FloatArray(dx.length()) { i -> dx.getDouble(i).toFloat() }, FloatArray(dy.length()) { i -> dy.getDouble(i).toFloat() }, st.getDouble("zoom").toFloat())
                    }.getOrNull()
                },
                fx = it.optJSONObject("fx")?.let { f -> ClipFx(f.optLong("fadeInMs", 0), f.optLong("fadeOutMs", 0), f.optDouble("zoomEnd", 1.0).toFloat(), f.optLong("keyColor", 0L), f.optDouble("keySim", 0.3).toFloat(), f.optLong("keyBg", 0xFF000000)).clamped() } ?: ClipFx(),
            )
        },
        audioOverride = o.optJSONObject("audioOverride")?.let {
            AudioOverride(it.getString("uri"), it.getString("name"), it.getLong("durationMs"), it.getDouble("volume").toFloat())
        },
        tracks = o.optJSONArray("tracks").objects().map {
            AudioTrack(it.getString("id"), TrackKind.valueOf(it.getString("kind")), it.getString("uri"),
                it.getString("name"), it.getLong("durationMs"), it.getLong("startMs"), it.getDouble("volume").toFloat(), it.optLong("trimStartMs", 0), it.optBoolean("duck", true), it.optLong("fadeInMs", 1500), it.optLong("fadeOutMs", 3000))
        },
        texts = o.optJSONArray("texts").objects().map {
            TextOverlay(it.getString("id"), it.getString("text"), it.getLong("startMs"), it.getLong("endMs"),
                it.getInt("sizePx"), it.getDouble("yFraction").toFloat(), it.getLong("textColor"), it.getLong("bgColor"),
                runCatching { com.primeraapp.vaistudio.core.TextAnim.valueOf(it.optString("anim", "NONE")) }.getOrDefault(com.primeraapp.vaistudio.core.TextAnim.NONE))
        },
        // proyectos guardados antes de la Fase 3 no tienen estos campos
        subtitles = o.optJSONArray("subtitles").objects().map {
            SubtitleCue(it.getString("id"), it.getLong("startMs"), it.getLong("endMs"), it.getString("text"))
        },
        duckMusic = o.optBoolean("duckMusic", false),
        subtitlesHidden = o.optBoolean("subtitlesHidden", false),
        markers = o.optJSONArray("markers").objects().map { Marker(it.getString("id"), it.getLong("ms"), it.optString("name", "")) },
        pips = o.optJSONArray("pips").objects().map { PipClip(it.getString("id"), it.getString("uri"), it.optString("name", "video"), it.getLong("src"), it.getLong("startMs"), it.getLong("endMs"), it.getLong("atMs"), it.optDouble("x", 0.78).toFloat(), it.optDouble("y", 0.22).toFloat(), it.optDouble("w", 0.34).toFloat(), it.optDouble("vol", 0.0).toFloat(), it.optBoolean("round", true)) },
        images = o.optJSONArray("images").objects().map {
            ImageOverlay(it.getString("id"), it.getString("uri"), it.getLong("startMs"), it.getLong("endMs"), it.optDouble("x", 0.5).toFloat(), it.optDouble("y", 0.6).toFloat(), it.optDouble("w", 0.4).toFloat(),
                runCatching { com.primeraapp.vaistudio.core.TextAnim.valueOf(it.optString("anim", "POP")) }.getOrDefault(com.primeraapp.vaistudio.core.TextAnim.POP), it.optString("prompt", ""), it.optDouble("aspect", 1.0).toFloat())
        },
        subtitleStyle = o.optJSONObject("subtitleStyle")?.let {
            SubtitleStyle(it.getInt("sizePx"), it.getDouble("yFraction").toFloat(), it.getLong("textColor"), it.getLong("bgColor"), it.optBoolean("highlight", false), it.optLong("highlightColor", 0xFFE53935), it.optString("font", SubtitleFonts.DEFAULT), runCatching { com.primeraapp.vaistudio.core.SubtitleShape.valueOf(it.optString("shape", "RECT")) }.getOrDefault(com.primeraapp.vaistudio.core.SubtitleShape.RECT), it.optBoolean("keywords", false), it.optLong("keywordColor", 0xFFFFD400), runCatching { com.primeraapp.vaistudio.core.SubtitleAnim.valueOf(it.optString("anim", "NONE")) }.getOrDefault(com.primeraapp.vaistudio.core.SubtitleAnim.NONE))
        } ?: SubtitleStyle(),
    )

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private fun clip(c: TimelineClip) = JSONObject().put("id", c.id).put("assetId", c.assetId).put("uri", c.uri)
        .put("name", c.name).put("sourceDurationMs", c.sourceDurationMs).put("startMs", c.startMs)
        .put("endMs", c.endMs).put("speed", c.speed.toDouble()).put("volume", c.volume.toDouble()).put("muted", c.muted)
        .apply { if (c.reframeX != 0f) put("reframeX", c.reframeX.toDouble()) }
        .apply { if (c.fitAmount != 0f) put("fit", c.fitAmount.toDouble()) }
        .apply { if (c.rotation != 0) put("rotation", c.rotation); if (c.flipH) put("flipH", true); if (c.zoom != 1f) put("zoom", c.zoom.toDouble()).put("panX", c.panX.toDouble()).put("panY", c.panY.toDouble()) }
        .apply { c.stab?.let { st -> put("stab", JSONObject().put("firstMs", st.firstMs).put("stepMs", st.stepMs).put("zoom", st.zoom.toDouble())
            .put("dx", org.json.JSONArray(st.dx.map { v -> v.toDouble() })).put("dy", org.json.JSONArray(st.dy.map { v -> v.toDouble() }))) } }
        .apply { if (!c.fx.isNone) put("fx", JSONObject().put("fadeInMs", c.fx.fadeInMs).put("fadeOutMs", c.fx.fadeOutMs).put("zoomEnd", c.fx.zoomEnd.toDouble()).put("keyColor", c.fx.keyColor).put("keySim", c.fx.keySim.toDouble()).put("keyBg", c.fx.keyBg)) }
        .apply { if (!c.color.isNeutral) put("color", JSONObject().put("brightness", c.color.brightness.toDouble()).put("contrast", c.color.contrast.toDouble())
            .put("saturation", c.color.saturation.toDouble()).put("filter", c.color.filter.name).put("temperature", c.color.temperature.toDouble())) }

    private fun track(t: AudioTrack) = JSONObject().put("id", t.id).put("kind", t.kind.name).put("uri", t.uri)
        .put("name", t.name).put("durationMs", t.durationMs).put("startMs", t.startMs).put("volume", t.volume.toDouble()).apply { if (t.trimStartMs != 0L) put("trimStartMs", t.trimStartMs); if (!t.duck) put("duck", false); if (t.fadeInMs != 1500L) put("fadeInMs", t.fadeInMs); if (t.fadeOutMs != 3000L) put("fadeOutMs", t.fadeOutMs) }

    private fun text(t: TextOverlay) = JSONObject().put("id", t.id).put("text", t.text).put("startMs", t.startMs)
        .put("endMs", t.endMs).put("sizePx", t.sizePx).put("yFraction", t.yFraction.toDouble())
        .put("textColor", t.textColor).put("bgColor", t.bgColor).apply { if (t.anim != com.primeraapp.vaistudio.core.TextAnim.NONE) put("anim", t.anim.name) }
}
