package com.primeraapp.vaistudio.core

import java.util.UUID
import kotlin.math.roundToLong

/** Un fragmento de un video fuente colocado en la línea de tiempo. Inmutable. */
enum class ColorFilter(val label: String) { NONE("Ninguno"), BW("Blanco y negro"), WARM("Cálido"), COOL("Frío") }

/** Corrección de color de un clip. Todo en 0 / NONE = sin cambios. */
data class ColorAdjust(
    val brightness: Float = 0f,   // -0.4..0.4
    val contrast: Float = 0f,     // -0.5..0.5
    val saturation: Float = 0f,   // -1..1 (-1 = sin color)
    val filter: ColorFilter = ColorFilter.NONE,
    val temperature: Float = 0f,  // -1 (frío/azul) .. 1 (cálido/naranja)
) {
    val isNeutral get() = brightness == 0f && contrast == 0f && saturation == 0f && filter == ColorFilter.NONE && temperature == 0f
    fun clamped() = copy(brightness = brightness.coerceIn(-0.4f, 0.4f), contrast = contrast.coerceIn(-0.5f, 0.5f), saturation = saturation.coerceIn(-1f, 1f), temperature = temperature.coerceIn(-1f, 1f))
}

/** Entrada/salida suaves y zoom lento de un clip. Solo se ven en la exportación. */
data class ClipFx(
    val fadeInMs: Long = 0, val fadeOutMs: Long = 0, val zoomEnd: Float = 1f,
    /** Quitar un color de fondo (pantalla verde): ARGB del color a quitar (0 = no) y de qué color/relleno queda detrás. Solo escritorio. */
    val keyColor: Long = 0L, val keySim: Float = 0.3f, val keyBg: Long = 0xFF000000,
) {
    val isNone get() = fadeInMs == 0L && fadeOutMs == 0L && zoomEnd == 1f && keyColor == 0L
    fun clamped() = copy(fadeInMs = fadeInMs.coerceIn(0, 2000), fadeOutMs = fadeOutMs.coerceIn(0, 2000), zoomEnd = zoomEnd.coerceIn(1f, 1.5f), keySim = keySim.coerceIn(0.05f, 0.6f))
}

/** Reparto aproximado del tiempo de un subtítulo entre sus palabras (proporcional a su longitud). No es alineación real de voz. */
object WordTiming {
    /** Índice de la palabra activa en [nowMs], o -1 si [nowMs] cae fuera del subtítulo / no hay palabras. */
    fun activeWord(text: String, startMs: Long, endMs: Long, nowMs: Long): Int {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || nowMs < startMs || nowMs >= endMs || endMs <= startMs) return -1
        val weights = words.map { it.length + 1 }
        val frac = (nowMs - startMs).toDouble() / (endMs - startMs) * weights.sum()
        var acc = 0
        for ((i, w) in weights.withIndex()) { acc += w; if (frac < acc) return i }
        return words.lastIndex
    }
}

/** Matemática de los efectos (pura, para poder probarla). t y dur en microsegundos del clip YA con velocidad aplicada. */
object FxMath {
    /** 0 = negro, 1 = normal. Los fundidos se acortan si el clip es más corto que ambos. */
    fun brightness(tUs: Long, durUs: Long, fx: ClipFx): Float {
        if (durUs <= 0) return 1f
        val maxEach = durUs / 2
        val fin = minOf(fx.fadeInMs * 1000, maxEach); val fout = minOf(fx.fadeOutMs * 1000, maxEach)
        var f = 1f
        if (fin > 0 && tUs < fin) f = minOf(f, (tUs.coerceAtLeast(0).toFloat() / fin))
        if (fout > 0 && tUs > durUs - fout) f = minOf(f, ((durUs - tUs).coerceAtLeast(0).toFloat() / fout))
        return f.coerceIn(0f, 1f)
    }
    /** Escala de 1 a zoomEnd, lineal en el tiempo. */
    fun zoom(tUs: Long, durUs: Long, fx: ClipFx): Float =
        if (durUs <= 0 || fx.zoomEnd <= 1f) 1f else 1f + (fx.zoomEnd - 1f) * (tUs.toFloat() / durUs).coerceIn(0f, 1f)
}

data class TimelineClip(
    val id: String = UUID.randomUUID().toString(),
    val assetId: String,
    val uri: String,
    val name: String,
    val sourceDurationMs: Long,
    val startMs: Long = 0,
    val endMs: Long = sourceDurationMs,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val color: ColorAdjust = ColorAdjust(),
    val fx: ClipFx = ClipFx(),
    val rotation: Int = 0,       // 0, 90, 180 o 270 grados (sentido contrario al reloj)
    val flipH: Boolean = false,  // espejo horizontal
    val zoom: Float = 1f,        // acercamiento fijo de la imagen: 1 (sin zoom) .. 4
    val panX: Float = 0f,        // -1 (izquierda) .. 1 (derecha); solo tiene efecto con zoom > 1
    val panY: Float = 0f,        // -1 (arriba) .. 1 (abajo)
    val stab: StabTrack? = null, // estabilización analizada (solo se aplica al exportar)
    val fitAmount: Float = 0f,   // cuánto del cuadro se ve: 0 = llena la pantalla (recorta los lados), 1 = se ve todo el cuadro (con barras arriba y abajo)
    val reframeX: Float = 0f,    // reencuadre a vertical: -1 (izquierda) .. 1 (derecha) = dónde está la persona en el video original; 0 = centro
) {
    /** Duración del clip en la línea de tiempo (ya aplicada la velocidad). */
    val durationMs: Long get() = ((endMs - startMs) / speed).roundToLong()
    val sourceLengthMs: Long get() = endMs - startMs
}

data class ClipLocation(val index: Int, val clip: TimelineClip, val offsetMs: Long, val startsAtMs: Long)

/** Audio que reemplaza al original de todo el video (p. ej. el audio limpiado). Empieza en 0. */
data class AudioOverride(
    val uri: String,
    val name: String,
    val durationMs: Long,
    val volume: Float = 1f,
    val trimStartMs: Long = 0,   // solo lo usa la exportación por partes: desde dónde del audio empieza esta parte
)

enum class TrackKind { MUSIC, VOICE }

/** Pista de audio extra (música o voz en off) que empieza en [startMs] de la línea de tiempo. */
data class AudioTrack(
    val id: String = UUID.randomUUID().toString(),
    val kind: TrackKind,
    val uri: String,
    val name: String,
    val durationMs: Long,
    val startMs: Long = 0,
    val volume: Float = 1f,
    val trimStartMs: Long = 0,   // desde dónde de la canción empieza a sonar (salta intros); durationMs ya es lo que queda desde ahí
    val duck: Boolean = true,    // música: bajar cuando hay voz (si el video lo pide con duckMusic). false = suena siempre a su volumen (p. ej. la intro de un podcast)
    val fadeInMs: Long = 1500,   // entrada progresiva del volumen (solo música)
    val fadeOutMs: Long = 3000,  // salida progresiva: la música se va apagando poco a poco
)

/** Texto en pantalla. Colores ARGB. [yFraction] = posición vertical (0 arriba, 1 abajo). */
/** Cómo entra y sale un texto en pantalla. */
enum class TextAnim(val label: String) { NONE("Sin animación"), FADE("Aparecer"), POP("Pop"), SLIDE("Subir") }

data class TextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val sizePx: Int = 64, // para un ancho de 1080 px; se escala con la resolución
    val yFraction: Float = 0.45f,
    val textColor: Long = 0xFF000000,
    val bgColor: Long = 0xFFFFD400,
    val anim: TextAnim = TextAnim.NONE,
)

/** Imagen de apoyo sobre el video (p. ej. generada con IA). Por defecto cuadrada ([aspect] = ancho/alto); [xFraction]/[yFraction] = centro (0..1); [widthFraction] = ancho respecto al ancho del cuadro. */
data class ImageOverlay(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val startMs: Long,
    val endMs: Long,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.6f,
    val widthFraction: Float = 0.4f,
    val anim: TextAnim = TextAnim.POP,
    val prompt: String = "",
    val aspect: Float = 1f,   // ancho / alto del recuadro (1 = cuadrada)
)

/** Video superpuesto (picture-in-picture) sobre la línea principal. [startMs]/[endMs] = tramo del archivo; [atMs] = cuándo entra en la línea de tiempo. */
data class PipClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val sourceDurationMs: Long,
    val startMs: Long = 0,
    val endMs: Long = sourceDurationMs,
    val atMs: Long = 0,
    val xFraction: Float = 0.78f,
    val yFraction: Float = 0.22f,
    val widthFraction: Float = 0.34f,
    val volume: Float = 0f,   // 0 = sin sonido (el audio principal manda)
    val rounded: Boolean = true,
) {
    val durationMs get() = endMs - startMs
    val atEndMs get() = atMs + durationMs

    companion object {
        /** Los pips que caen dentro de [fromMs, toMs) con sus tiempos movidos a 0 (para reels y exportación por partes). */
        fun window(pips: List<PipClip>, fromMs: Long, toMs: Long): List<PipClip> = pips.mapNotNull { p ->
            val a = maxOf(p.atMs, fromMs); val b = minOf(p.atEndMs, toMs)
            if (b <= a) null else p.copy(id = UUID.randomUUID().toString(), startMs = p.startMs + (a - p.atMs), endMs = p.startMs + (b - p.atMs), atMs = a - fromMs)
        }
    }
}

/** Estilo único para todos los subtítulos. Colores ARGB. */
data class SubtitleStyle(
    val sizePx: Int = 56,
    val yFraction: Float = 0.72f,
    val textColor: Long = 0xFFFFFFFF,
    val bgColor: Long = 0xB3000000,
    /** Resalta la palabra que se está diciendo (tiempos APROXIMADOS: reparto por longitud de palabra dentro de cada subtítulo). */
    val highlight: Boolean = false,
    val highlightColor: Long = 0xFFE53935,
    /** Id de [SubtitleFonts]: tipografías del sistema Android (no se descarga nada ni se agrega ningún archivo). */
    val font: String = "podcast",
    /** Forma del fondo del subtítulo. */
    val shape: SubtitleShape = SubtitleShape.ROUNDED,
    /** Resalta en color 1 o 2 palabras clave de cada subtítulo (ver [KeyWords]). */
    val keywords: Boolean = false,
    val keywordColor: Long = 0xFFFFD400,
    /** Animación con que entra y sale cada subtítulo. */
    val anim: SubtitleAnim = SubtitleAnim.NONE,
) {
    /** El estilo que traía la app antes (amarillo sólido, a media pantalla, sobre la cara): se reemplaza solo al generar subtítulos. */
    val isLegacyDefault get() = sizePx == 60 && yFraction == 0.58f && textColor == 0xFF000000 && bgColor == 0xFFFFD400 && shape == SubtitleShape.RECT
    companion object { const val MIN_SIZE = 30; const val MAX_SIZE = 130 }
}

/** Paquete de estilo para reels: subtítulos, encuadre, gancho, música y formato, para repetir el mismo look con un toque. */
data class ReelPack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val style: SubtitleStyle,
    val fit: Float,
    val hook: Boolean,
    val musicMode: String,   // "none" | "ai" | "order"
    val presetLabel: String,
)

enum class SubtitleShape(val label: String) { RECT("Rectángulo"), ROUNDED("Redondeado"), NONE("Sin fondo (con sombra)") }

/** Tipografías disponibles en cualquier Android (familias del sistema). */
object SubtitleFonts {
    data class Font(val id: String, val label: String, val family: String, val bold: Boolean)
    const val DEFAULT = "moderna"
    val all = listOf(
        Font("moderna", "Moderna", "sans-serif-medium", false),
        Font("podcast", "Podcast (gruesa)", "sans-serif-black", false),
        Font("condensada", "Condensada", "sans-serif-condensed", true),
        Font("elegante", "Elegante", "serif", true),
    )
    fun of(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}

/** Un subtítulo en tiempo de la línea de tiempo (ms). */
data class SubtitleCue(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class Timeline(
    val clips: List<TimelineClip> = emptyList(),
    val audioOverride: AudioOverride? = null,
    val tracks: List<AudioTrack> = emptyList(),
    val texts: List<TextOverlay> = emptyList(),
    val subtitles: List<SubtitleCue> = emptyList(),
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val duckMusic: Boolean = false, // bajar la música cuando hay voz (se calcula al exportar)
    val images: List<ImageOverlay> = emptyList(),
    val subtitlesHidden: Boolean = false, // ocultar los subtítulos (vista previa y exportación) sin borrarlos
    val pips: List<PipClip> = emptyList(), // videos superpuestos (solo escritorio; Android los conserva al abrir pero no los dibuja)
    val markers: List<Marker> = emptyList(), // marcadores con nombre (solo escritorio)
) {
    val totalMs: Long get() = clips.sumOf { it.durationMs }

    /** Clip que está bajo [positionMs] (el último clip incluye su final exacto). */
    fun locate(positionMs: Long): ClipLocation? {
        if (clips.isEmpty()) return null
        var acc = 0L
        clips.forEachIndexed { i, c ->
            val end = acc + c.durationMs
            if (positionMs < end || i == clips.lastIndex) {
                return ClipLocation(i, c, (positionMs - acc).coerceIn(0, c.durationMs), acc)
            }
            acc = end
        }
        return null
    }

    fun startOf(index: Int): Long = clips.take(index).sumOf { it.durationMs }
}

object TimelineOps {
    const val MIN_CLIP_MS = 200L
    const val MIN_SPEED = 0.25f
    const val MAX_SPEED = 4f

    fun add(t: Timeline, clip: TimelineClip) = t.copy(clips = t.clips + clip)

    /** ¿Ya hay en la línea de tiempo un clip de este mismo archivo? (mismo Uri, o mismo nombre y misma duración). */
    fun hasSource(t: Timeline, uri: String, name: String, sourceDurationMs: Long): Boolean =
        t.clips.any { it.uri == uri || (it.name == name && it.sourceDurationMs == sourceDurationMs) }

    /**
     * Posición donde caería el clip [clipId] si se suelta tras arrastrarlo [deltaMs] en la línea de tiempo:
     * cuenta cuántos de los OTROS clips tienen su centro antes del centro del clip arrastrado. Resultado válido para [move].
     */
    fun indexForDrop(t: Timeline, clipId: String, deltaMs: Long): Int {
        val from = t.clips.indexOfFirst { it.id == clipId }
        if (from < 0) return 0
        val center = t.startOf(from) + t.clips[from].durationMs / 2 + deltaMs
        var acc = 0L
        var before = 0
        t.clips.forEachIndexed { i, c ->
            val mid = acc + c.durationMs / 2
            acc += c.durationMs
            if (i != from && mid < center) before++
        }
        return before
    }

    /** Divide el clip que está bajo [positionMs]. Sin cambios si dejaría un fragmento muy corto. */
    fun splitAt(t: Timeline, positionMs: Long): Timeline {
        val loc = t.locate(positionMs) ?: return t
        val c = loc.clip
        if (loc.offsetMs < MIN_CLIP_MS || c.durationMs - loc.offsetMs < MIN_CLIP_MS) return t
        val cut = c.startMs + (loc.offsetMs * c.speed).roundToLong()
        val a = c.copy(id = UUID.randomUUID().toString(), endMs = cut)
        val b = c.copy(id = UUID.randomUUID().toString(), startMs = cut)
        return t.copy(clips = t.clips.toMutableList().apply { removeAt(loc.index); addAll(loc.index, listOf(a, b)) })
    }

    fun trim(t: Timeline, clipId: String, startMs: Long, endMs: Long): Timeline = update(t, clipId) { c ->
        val s = startMs.coerceIn(0, c.sourceDurationMs)
        val e = endMs.coerceIn(0, c.sourceDurationMs)
        if (e - s < MIN_CLIP_MS) c else c.copy(startMs = s, endMs = e)
    }

    fun duplicate(t: Timeline, clipId: String): Timeline {
        val i = t.clips.indexOfFirst { it.id == clipId }
        if (i < 0) return t
        val copy = t.clips[i].copy(id = UUID.randomUUID().toString())
        return t.copy(clips = t.clips.toMutableList().apply { add(i + 1, copy) })
    }

    fun remove(t: Timeline, clipId: String) = t.copy(clips = t.clips.filterNot { it.id == clipId })

    fun move(t: Timeline, clipId: String, toIndex: Int): Timeline {
        val from = t.clips.indexOfFirst { it.id == clipId }
        if (from < 0) return t
        val to = toIndex.coerceIn(0, t.clips.lastIndex)
        if (from == to) return t
        return t.copy(clips = t.clips.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun setSpeed(t: Timeline, clipId: String, speed: Float) =
        update(t, clipId) { it.copy(speed = speed.coerceIn(MIN_SPEED, MAX_SPEED)) }

    fun setSpeedAll(t: Timeline, speed: Float) =
        t.copy(clips = t.clips.map { it.copy(speed = speed.coerceIn(MIN_SPEED, MAX_SPEED)) })

    fun setVolume(t: Timeline, clipId: String, volume: Float) =
        update(t, clipId) { it.copy(volume = volume.coerceIn(0f, 2f)) }

    fun setColor(t: Timeline, clipId: String, c: ColorAdjust) = update(t, clipId) { it.copy(color = c.clamped()) }
    fun setColorAll(t: Timeline, c: ColorAdjust) = t.copy(clips = t.clips.map { it.copy(color = c.clamped()) })

    fun setFrame(t: Timeline, clipId: String, zoom: Float, panX: Float, panY: Float) = update(t, clipId) {
        it.copy(zoom = zoom.coerceIn(1f, 4f), panX = panX.coerceIn(-1f, 1f), panY = panY.coerceIn(-1f, 1f))
    }

    fun setFit(t: Timeline, clipId: String, amount: Float) = update(t, clipId) { it.copy(fitAmount = amount.coerceIn(0f, 1f)) }
    fun setFitAll(t: Timeline, amount: Float) = t.copy(clips = t.clips.map { it.copy(fitAmount = amount.coerceIn(0f, 1f)) })

    fun setStab(t: Timeline, clipId: String, s: StabTrack?) = update(t, clipId) { it.copy(stab = s) }

    fun rotate(t: Timeline, clipId: String) = update(t, clipId) { it.copy(rotation = (it.rotation + 90) % 360) }
    fun toggleFlip(t: Timeline, clipId: String) = update(t, clipId) { it.copy(flipH = !it.flipH) }

    fun setFx(t: Timeline, clipId: String, fx: ClipFx) = update(t, clipId) { it.copy(fx = fx.clamped()) }

    fun setMuted(t: Timeline, clipId: String, muted: Boolean) =
        update(t, clipId) { it.copy(muted = muted) }

    // ---- pistas de audio ----
    fun addTrack(t: Timeline, track: AudioTrack) = t.copy(tracks = t.tracks + track)
    fun removeTrack(t: Timeline, id: String) = t.copy(tracks = t.tracks.filterNot { it.id == id })
    fun setTrackVolume(t: Timeline, id: String, v: Float) =
        t.copy(tracks = t.tracks.map { if (it.id == id) it.copy(volume = v.coerceIn(0f, 2f)) else it })
    fun setTrackStart(t: Timeline, id: String, startMs: Long) =
        t.copy(tracks = t.tracks.map { if (it.id == id) it.copy(startMs = startMs.coerceIn(0, t.totalMs)) else it })

    /** Solo los clips (con velocidad y recortes) entre [fromMs] y [toMs] de la línea de tiempo; sirve para procesar videos largos por partes. */
    fun slice(t: Timeline, fromMs: Long, toMs: Long): Timeline {
        val out = mutableListOf<TimelineClip>()
        var acc = 0L
        for (c in t.clips) {
            val cs = acc; val ce = acc + c.durationMs; acc = ce
            val a = maxOf(fromMs, cs); val b = minOf(toMs, ce)
            if (b - a < 1) continue
            val s0 = c.startMs + ((a - cs) * c.speed).roundToLong()
            val e0 = if (b >= ce) c.endMs else c.startMs + ((b - cs) * c.speed).roundToLong()
            out += c.copy(startMs = s0, endMs = e0.coerceAtLeast(s0 + 1))
        }
        return Timeline(clips = out)
    }

    /** Un reel: los clips entre [fromMs] y [toMs] más los subtítulos de ese tramo (con su estilo), con los tiempos movidos a 0. No incluye música ni voz. */
    fun reel(t: Timeline, fromMs: Long, toMs: Long): Timeline {
        val base = slice(t, fromMs, toMs)
        val total = base.totalMs
        val cues = t.subtitles.filter { it.endMs > fromMs && it.startMs < toMs }.map {
            it.copy(id = UUID.randomUUID().toString(), startMs = (it.startMs - fromMs).coerceAtLeast(0), endMs = (it.endMs - fromMs).coerceAtMost(total))
        }.filter { it.endMs > it.startMs }
        val imgs = t.images.filter { it.endMs > fromMs && it.startMs < toMs }.map { it.copy(id = UUID.randomUUID().toString(), startMs = (it.startMs - fromMs).coerceAtLeast(0), endMs = (it.endMs - fromMs).coerceAtMost(total)) }
        return base.copy(subtitles = cues, subtitleStyle = t.subtitleStyle, subtitlesHidden = t.subtitlesHidden, images = imgs, pips = PipClip.window(t.pips, fromMs, toMs))
    }

    /** Deja el video con a lo sumo [maxMs]: quita clips enteros del final y recorta el último. Reajusta lo que quede fuera. */
    fun trimToDuration(t: Timeline, maxMs: Long): Timeline {
        if (maxMs <= 0 || t.totalMs <= maxMs) return t
        var left = maxMs
        val kept = mutableListOf<TimelineClip>()
        for (c in t.clips) {
            if (left < MIN_CLIP_MS) break
            if (c.durationMs <= left) { kept += c; left -= c.durationMs }
            else { kept += c.copy(endMs = c.startMs + (left * c.speed).roundToLong()); left = 0 }
        }
        val total = kept.sumOf { it.durationMs }
        return t.copy(
            clips = kept,
            subtitles = t.subtitles.filter { it.startMs < total }.map { it.copy(endMs = minOf(it.endMs, total)) },
            texts = t.texts.filter { it.startMs < total }.map { it.copy(endMs = minOf(it.endMs, total)) },
            images = t.images.filter { it.startMs < total }.map { it.copy(endMs = minOf(it.endMs, total)) },
            tracks = t.tracks.filter { it.startMs < total },
        )
    }

    // ---- subtítulos ----
    fun setSubtitles(t: Timeline, cues: List<SubtitleCue>) =
        t.copy(subtitles = cues.filter { it.text.isNotBlank() && it.endMs > it.startMs }.sortedBy { it.startMs })
    fun updateSubtitle(t: Timeline, cue: SubtitleCue) = setSubtitles(t, t.subtitles.map { if (it.id == cue.id) cue else it })
    fun removeSubtitle(t: Timeline, id: String) = t.copy(subtitles = t.subtitles.filterNot { it.id == id })
    fun setDuckMusic(t: Timeline, on: Boolean) = t.copy(duckMusic = on)
    fun setSubtitlesHidden(t: Timeline, hidden: Boolean) = t.copy(subtitlesHidden = hidden)
    fun setSubtitleStyle(t: Timeline, s: SubtitleStyle) = t.copy(subtitleStyle = s.copy(yFraction = safeY(s.yFraction)))

    fun setReframe(t: Timeline, clipId: String, x: Float) =
        t.copy(clips = t.clips.map { if (it.id == clipId) it.copy(reframeX = x.coerceIn(-1f, 1f)) else it })

    /**
     * Quita tramos de la línea de tiempo ([cuts], en ms de la línea de tiempo, fin inclusive). Los subtítulos se reubican solos
     * (los que caen dentro de lo quitado desaparecen).
     */
    fun removeTimeRanges(t: Timeline, cuts: List<LongRange>): Timeline {
        if (cuts.isEmpty()) return t
        val sorted = cuts.sortedBy { it.first }
        var out = t
        var acc = 0L
        for (c in t.clips) {
            val cs = acc; val ce = acc + c.durationMs; acc = ce
            val hits = sorted.filter { it.last >= cs && it.first < ce }
            if (hits.isEmpty()) continue
            // lo que se conserva, en ms de la línea de tiempo, dentro de este clip
            val keepTl = mutableListOf<LongRange>()
            var cur = cs
            for (h in hits) {
                if (h.first > cur) keepTl += cur until minOf(h.first, ce)
                cur = maxOf(cur, h.last + 1)
            }
            if (cur < ce) keepTl += cur until ce
            val keepSrc = keepTl.map { (c.startMs + ((it.first - cs) * c.speed).roundToLong())..(c.startMs + ((it.last + 1 - cs) * c.speed).roundToLong()) }
            out = keepRanges(out, c.id, keepSrc)
        }
        return out
    }

    /**
     * Reemplaza el clip [clipId] por solo los tramos [keep] (en tiempo de la FUENTE, ms), conservando
     * velocidad, volumen y silencio. Los subtítulos y textos se reubican para seguir a su contenido.
     */
    fun keepRanges(t: Timeline, clipId: String, keep: List<LongRange>): Timeline {
        val i = t.clips.indexOfFirst { it.id == clipId }
        if (i < 0) return t
        val c = t.clips[i]
        val ranges = keep.map { it.first.coerceAtLeast(c.startMs)..it.last.coerceAtMost(c.endMs) }
            .filter { it.last - it.first >= MIN_CLIP_MS }
        if (ranges.isEmpty()) return remove(t, clipId)
        val parts = ranges.map { c.copy(id = UUID.randomUUID().toString(), startMs = it.first, endMs = it.last) }
        val clipStart = t.startOf(i)
        val oldEnd = clipStart + c.durationMs
        val shift = c.durationMs - parts.sumOf { it.durationMs }
        // tiempo (en la timeline) donde cae un punto fuente antes de recortar
        fun remap(ms: Long): Long = when {
            ms <= clipStart -> ms
            ms >= oldEnd -> ms - shift
            else -> {
                val src = c.startMs + ((ms - clipStart) * c.speed).toLong()
                var acc = 0L
                var out = clipStart
                for ((k, r) in ranges.withIndex()) {
                    if (src < r.first) { out = clipStart + acc; break }
                    if (src <= r.last) { out = clipStart + acc + ((src - r.first) / c.speed).toLong(); break }
                    acc += parts[k].durationMs
                    out = clipStart + acc
                }
                out
            }
        }
        val newClips = t.clips.toMutableList().apply { removeAt(i); addAll(i, parts) }
        return t.copy(
            clips = newClips,
            subtitles = t.subtitles.mapNotNull { sc ->
                val a = remap(sc.startMs); val b = remap(sc.endMs)
                if (b - a >= 100) sc.copy(startMs = a, endMs = b) else null
            },
            texts = t.texts.map { tx -> tx.copy(startMs = remap(tx.startMs), endMs = remap(tx.endMs).coerceAtLeast(remap(tx.startMs) + MIN_TEXT_MS)) },
            images = t.images.map { im -> im.copy(startMs = remap(im.startMs), endMs = remap(im.endMs).coerceAtLeast(remap(im.startMs) + MIN_TEXT_MS)) },
            tracks = t.tracks.map { tr -> tr.copy(startMs = remap(tr.startMs)) },
        )
    }

    // ---- textos ----
    const val MIN_TEXT_MS = 300L
    /** Los textos importantes deben quedar dentro de la zona segura de Reels/TikTok (14 %–65 %). */
    fun safeY(y: Float) = y.coerceIn(0.06f, 0.92f)

    fun addText(t: Timeline, o: TextOverlay): Timeline {
        val end = o.endMs.coerceAtLeast(o.startMs + MIN_TEXT_MS)
        return t.copy(texts = t.texts + o.copy(endMs = end, yFraction = safeY(o.yFraction)))
    }
    fun updateText(t: Timeline, o: TextOverlay): Timeline =
        t.copy(texts = t.texts.map {
            if (it.id == o.id) o.copy(endMs = o.endMs.coerceAtLeast(o.startMs + MIN_TEXT_MS), yFraction = safeY(o.yFraction)) else it
        })
    fun removeText(t: Timeline, id: String) = t.copy(texts = t.texts.filterNot { it.id == id })

    // ---- imágenes ----
    fun addImage(t: Timeline, o: ImageOverlay): Timeline {
        val total = t.totalMs
        val start = o.startMs.coerceIn(0, maxOf(0, total - MIN_TEXT_MS))
        val end = o.endMs.coerceIn(start + MIN_TEXT_MS, maxOf(total, start + MIN_TEXT_MS))
        return t.copy(images = t.images + o.copy(startMs = start, endMs = end, widthFraction = o.widthFraction.coerceIn(0.1f, 1f), xFraction = o.xFraction.coerceIn(0f, 1f), yFraction = o.yFraction.coerceIn(0f, 1f)))
    }
    fun removeImage(t: Timeline, id: String) = t.copy(images = t.images.filterNot { it.id == id })

    fun setAudioOverride(t: Timeline, override: AudioOverride?) = t.copy(audioOverride = override)

    fun setOverrideVolume(t: Timeline, volume: Float) =
        t.audioOverride?.let { t.copy(audioOverride = it.copy(volume = volume.coerceIn(0f, 2f))) } ?: t

    private fun update(t: Timeline, id: String, f: (TimelineClip) -> TimelineClip) =
        t.copy(clips = t.clips.map { if (it.id == id) f(it) else it })
}

/** Una fila del historial visible. [offset]: 0 = estado actual, negativo = pasos para deshacer, positivo = pasos para rehacer. */
data class HistoryEntry(val label: String, val offset: Int)

/** Historial inmutable para deshacer/rehacer. Cada estado guarda el nombre de la acción que lo produjo. */
data class History<T>(
    val present: T,
    val past: List<T> = emptyList(),
    val future: List<T> = emptyList(),
    val presentLabel: String = "",
    val pastLabels: List<String> = emptyList(),
    val futureLabels: List<String> = emptyList(),
) {
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    fun push(next: T, label: String = ""): History<T> =
        if (next == present) this
        else History(next, (past + present).takeLast(MAX), emptyList(), label, (pastLabels + presentLabel).takeLast(MAX), emptyList())

    fun undo(): History<T> =
        if (!canUndo) this
        else History(past.last(), past.dropLast(1), listOf(present) + future,
            pastLabels.lastOrNull().orEmpty(), pastLabels.dropLast(1), listOf(presentLabel) + futureLabels)

    fun redo(): History<T> =
        if (!canRedo) this
        else History(future.first(), past + present, future.drop(1),
            futureLabels.firstOrNull().orEmpty(), pastLabels + presentLabel, futureLabels.drop(1))

    /** Salta a otro punto del historial (ver [HistoryEntry.offset]). Fuera de rango, no cambia nada. */
    fun jump(offset: Int): History<T> {
        var h = this
        if (offset < 0) repeat(minOf(-offset, past.size)) { h = h.undo() }
        else repeat(minOf(offset, future.size)) { h = h.redo() }
        return h
    }

    /** Lista para mostrar: lo más nuevo primero; incluye lo que se puede rehacer. El primer estado se llama «Inicio». */
    fun entries(): List<HistoryEntry> {
        fun name(l: String) = l.ifBlank { "Cambio" }
        val out = mutableListOf<HistoryEntry>()
        for (k in future.indices.reversed()) out += HistoryEntry(name(futureLabels.getOrElse(k) { "" }), k + 1)
        out += HistoryEntry(if (past.isEmpty() && presentLabel.isBlank()) "Inicio" else name(presentLabel), 0)
        for (k in past.indices.reversed()) out += HistoryEntry(if (k == 0 && pastLabels.getOrElse(0) { "" }.isBlank()) "Inicio" else name(pastLabels.getOrElse(k) { "" }), -(past.size - k))
        return out
    }

    companion object { const val MAX = 100 }
}
