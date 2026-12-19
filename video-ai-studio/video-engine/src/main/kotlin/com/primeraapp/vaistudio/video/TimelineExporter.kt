package com.primeraapp.vaistudio.video

import android.content.Context
import android.os.Looper
import androidx.core.net.toUri
import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import com.primeraapp.vaistudio.core.TextWrap
import androidx.media3.effect.TextOverlay as GlTextOverlay
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.primeraapp.vaistudio.core.Timeline
import com.primeraapp.vaistudio.core.SubtitleCue
import com.primeraapp.vaistudio.core.SubtitleStyle
import com.primeraapp.vaistudio.core.WordTiming
import com.primeraapp.vaistudio.core.TextOverlay
import com.primeraapp.vaistudio.core.TimelineClip
import java.io.File

data class ExportPreset(val label: String, val width: Int, val height: Int, val videoBitrate: Int) {
    /** Tamaño estimado en bytes: video + ~128 kbps de audio. */
    fun estimateBytes(durationMs: Long): Long = (videoBitrate + 128_000L) * durationMs / 8000

    companion object {
        val Vertical720 = ExportPreset("720p vertical (9:16)", 720, 1280, 5_000_000)
        val Vertical1080 = ExportPreset("1080p vertical (9:16)", 1080, 1920, 10_000_000)
        val Horizontal1080 = ExportPreset("1080p horizontal (16:9)", 1920, 1080, 10_000_000)
        val all = listOf(Vertical720, Vertical1080, Horizontal1080)
    }
}

/**
 * Exporta un [Timeline] con Media3 Transformer (codificación por hardware).
 * Debe crearse y usarse desde el hilo principal (Transformer necesita un Looper).
 */
class TimelineExporter(private val context: Context) {
    private var transformer: Transformer? = null
    private val holder = ProgressHolder()

    interface Callback {
        fun onDone(file: File)
        fun onError(message: String)
    }

    /** 0..1, o -1 si aún no se conoce. */
    fun progress(): Float {
        val t = transformer ?: return -1f
        return if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) holder.progress / 100f else -1f
    }

    fun cancel() {
        transformer?.cancel()
        transformer = null
    }

    /** MP4 H.264 + AAC. Si hay audio de reemplazo, se usa en lugar del original de los clips. */
    /**
     * [lite]: modo de rescate tras un fallo de procesamiento de imagen. 0 = todo; 1 = subtítulos con el método simple de texto (sin fondo redondeado, sombra ni centrado);
     * 2 = sin subtítulos ni textos; 3 = además sin efectos de color, zoom, giro ni estabilización.
     */
    /** [duck]: ganancia de la música por ventana de 20 ms (ver `Ducking`), o null para no bajarla. */
    fun exportVideo(timeline: Timeline, preset: ExportPreset, output: File, cb: Callback, duck: FloatArray? = null, lite: Int = 0) {
        require(Looper.myLooper() == Looper.getMainLooper()) { "Llamar desde el hilo principal" }
        if (timeline.clips.isEmpty()) return cb.onError("No hay clips para exportar.")
        output.delete()

        val override = timeline.audioOverride
        val items = timeline.clips.map { videoItem(it, preset, removeAudio = override != null, lite = lite) }
        val sequences = mutableListOf(EditedMediaItemSequence.Builder(items).build())
        if (override != null) {
            val clip = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(override.trimStartMs).setEndPositionMs(
                override.trimStartMs + minOf(override.durationMs, timeline.totalMs)
            ).build()
            val mi = MediaItem.Builder().setUri(override.uri.toUri()).setClippingConfiguration(clip).build()
            val audio = EditedMediaItem.Builder(mi)
                .setRemoveVideo(true)
                .setEffects(Effects(listOfNotNull(gain(override.volume)), emptyList()))
                .build()
            sequences += EditedMediaItemSequence.Builder(listOf(audio)).build()
        }
        // pistas extra: música y voz en off, cada una empieza en su startMs
        for (t in timeline.tracks) {
            val room = timeline.totalMs - t.startMs
            if (room <= 0) continue
            val len = minOf(t.durationMs, room)
            val clip = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(t.trimStartMs).setEndPositionMs(t.trimStartMs + len).build()
            val mi = MediaItem.Builder().setUri(t.uri.toUri()).setClippingConfiguration(clip).build()
            // la música entra y se apaga de forma progresiva (tiempos de cada pista) con curva suave
            val fade = if (t.kind == com.primeraapp.vaistudio.core.TrackKind.MUSIC) FadeAudioProcessor(com.primeraapp.vaistudio.core.ClipFx(fadeInMs = t.fadeInMs, fadeOutMs = t.fadeOutMs), len * 1000, smooth = true) else null
            val item = EditedMediaItem.Builder(mi).setRemoveVideo(true)
                .setEffects(Effects(listOfNotNull(gain(t.volume), fade, if (duck != null && t.duck && t.kind == com.primeraapp.vaistudio.core.TrackKind.MUSIC) DuckAudioProcessor(duck, t.startMs) else null), emptyList())).build()
            val sb = EditedMediaItemSequence.Builder()
            if (t.startMs > 0) sb.addGap(t.startMs * 1000)
            sequences += sb.addItem(item).build()
        }
        val compBuilder = Composition.Builder(sequences).experimentalSetForceAudioTrack(true)
        val subs = if (timeline.subtitlesHidden) emptyList() else timeline.subtitles
        val imageOverlays = if (lite < 2) timeline.images.mapNotNull { TimedImage.create(it, preset.width) } else emptyList()   // las que no se pueden leer se omiten
        if (lite < 2 && (timeline.texts.isNotEmpty() || subs.isNotEmpty() || imageOverlays.isNotEmpty())) {
            val scale = preset.width / 1080f
            val overlays = mutableListOf<androidx.media3.effect.TextureOverlay>()
            overlays += imageOverlays   // las imágenes van debajo de los textos y subtítulos
            timeline.texts.forEach { overlays += TimedText(it, scale) }
            // todos los subtítulos van en UN solo overlay (uno por frase cargaría la GPU en cada frame)
            if (subs.isNotEmpty()) overlays += if (lite == 0) SubtitleBitmapOverlay(subs, timeline.subtitleStyle, preset.width, preset.height)
                else SubtitleOverlay(subs, timeline.subtitleStyle, scale, simple = true)
            compBuilder.setEffects(Effects(emptyList(), listOf(OverlayEffect(overlays))))
        }
        val composition = compBuilder.build()

        val encoder = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(preset.videoBitrate).build())
            .build()
        start(
            Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoder),
            composition, output, cb,
        )
    }

    /** Solo el audio de los clips (con velocidad y volumen aplicados) como M4A (AAC). */
    fun exportAudio(timeline: Timeline, output: File, cb: Callback, forSpeechUpload: Boolean = false) {
        require(Looper.myLooper() == Looper.getMainLooper()) { "Llamar desde el hilo principal" }
        if (timeline.clips.isEmpty()) return cb.onError("No hay clips.")
        output.delete()
        val items = timeline.clips.map { c ->
            EditedMediaItem.Builder(mediaItem(c))
                .setRemoveVideo(true)
                .setRemoveAudio(c.muted)
                .setEffects(Effects(audioEffects(c), emptyList()))
                .build()
        }
        val composition = Composition.Builder(listOf(EditedMediaItemSequence.Builder(items).build()))
            .experimentalSetForceAudioTrack(true).build()
        val builder = Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC)
        // Para enviar a transcribir basta voz a 48 kbps (~1,8 MB cada 5 min en vez de ~4,8 MB): sube más rápido y se corta menos con poca señal.
        if (forSpeechUpload) builder.setEncoderFactory(
            androidx.media3.transformer.DefaultEncoderFactory.Builder(context)
                .setRequestedAudioEncoderSettings(androidx.media3.transformer.AudioEncoderSettings.Builder().setBitrate(48_000).build()).build())
        start(builder, composition, output, cb)
    }

    private fun start(b: Transformer.Builder, composition: Composition, output: File, cb: Callback) {
        b.setMaxDelayBetweenMuxerSamplesMs(MAX_MUXER_GAP_MS)   // por defecto son 10 s: con videos largos y muchos cortes un cambio de corte puede tardar más y la exportación se abortaba (MUXING_TIMEOUT)
        val t = b.addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                transformer = null
                cb.onDone(output)
            }

            override fun onError(composition: Composition, exportResult: ExportResult, e: ExportException) {
                transformer = null
                output.delete()
                cb.onError(describe(e))
            }
        }).build()
        transformer = t
        t.start(composition, output.absolutePath)
    }

    private companion object { const val MAX_MUXER_GAP_MS = 120_000L }

    private fun describe(e: ExportException): String = when (e.errorCode) {
        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
        ExportException.ERROR_CODE_IO_NO_PERMISSION -> "No pude leer uno de los videos. Impórtalo de nuevo."
        ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
        ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED ->
            "Este teléfono no pudo codificar con esa calidad. Prueba 720p."
        ExportException.ERROR_CODE_MUXING_TIMEOUT ->
            "La exportación se atascó más de 2 minutos sin avanzar (video muy largo o con muchísimos cortes). Prueba 720p o exporta por partes."
        ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            "Uno de los videos tiene un formato que este teléfono no puede leer."
        else -> "Falló la exportación (${e.errorCodeName})" + (generateSequence<Throwable>(e) { it.cause }.mapNotNull { it.message }.distinct().drop(1).firstOrNull()?.let { ": ${it.take(160)}" } ?: "") + "."
    }

    private fun mediaItem(c: TimelineClip) = MediaItem.Builder()
        .setUri(c.uri.toUri())
        .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(c.startMs).setEndPositionMs(c.endMs).build()
        ).build()

    private fun videoItem(c: TimelineClip, p: ExportPreset, removeAudio: Boolean, lite: Int = 0): EditedMediaItem {
        val video = mutableListOf<Effect>()
        if (lite >= 3) {
            if (c.speed != 1f) video += SpeedChangeEffect(c.speed)
            video += Presentation.createForWidthAndHeight(p.width, p.height, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
            return EditedMediaItem.Builder(mediaItem(c)).setRemoveAudio(removeAudio || c.muted).setEffects(Effects(audioEffects(c), video)).build()
        }
        video += ColorEffects.of(c.color)
        if (c.speed != 1f) video += SpeedChangeEffect(c.speed)
        video += ColorEffects.stabilize(c)
        video += ColorEffects.fx(c.fx, c.durationMs * 1000)
        video += ColorEffects.geometry(c)
        val dst = p.width.toFloat() / p.height
        val aspect = displayAspect(c)
        val src = aspect?.let { if (c.rotation % 180 != 0) 1f / it else it }
        if (c.fitAmount > 0f && src != null && src > dst + 0.01f) {
            // Ver más del cuadro: se recorta una ventana más ancha del video (centrada en la persona, sin salirse de los bordes) y se
            // acomoda completa en la pantalla con barras arriba y abajo. Así no se depende de escalar después y el tamaño del cuadro no cambia.
            val k = com.primeraapp.vaistudio.core.FrameFit.scale(src, dst, c.fitAmount)
            val v = (dst / src / k).coerceIn(0.05f, 1f)            // fracción del ancho del video que se ve
            val x = if (c.reframeX != 0f && c.rotation % 180 == 0) (if (c.flipH) -c.reframeX else c.reframeX) else 0f
            val cx = x.coerceIn(-(1f - v), 1f - v)
            if (v < 0.999f) video += androidx.media3.effect.Crop(cx - v, cx + v, -1f, 1f)
            video += Presentation.createForWidthAndHeight(p.width, p.height, Presentation.LAYOUT_SCALE_TO_FIT)
        } else {
            if (c.reframeX != 0f && aspect != null) video += ColorEffects.reframe(c, aspect, dst)
            video += Presentation.createForWidthAndHeight(p.width, p.height, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
        }
        video += ColorEffects.frameZoom(c)
        return EditedMediaItem.Builder(mediaItem(c))
            .setRemoveAudio(removeAudio || c.muted)
            .setEffects(Effects(audioEffects(c), video))
            .build()
    }

    /** Proporción (ancho/alto) del video tal como se ve, con la rotación propia del archivo. Null si no se puede leer. */
    private val aspectCache = HashMap<String, Float?>()   // por archivo: abrir el video para leer su tamaño es lento y esto corre en el hilo principal (con cientos de cortes causaba «no responde»)
    private fun displayAspect(c: TimelineClip): Float? = aspectCache.getOrPut(c.uri) { readAspect(c) }

    private fun readAspect(c: TimelineClip): Float? = runCatching {
        val r = android.media.MediaMetadataRetriever()
        try {
            r.setDataSource(context, c.uri.toUri())
            val w = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloat() ?: return@runCatching null
            val h = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloat() ?: return@runCatching null
            val rot = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot % 180 != 0) h / w else w / h
        } finally { r.release() }
    }.getOrNull()

    private fun audioEffects(c: TimelineClip): List<AudioProcessor> {
        val list = mutableListOf<AudioProcessor>()
        if (c.speed != 1f) list += SonicAudioProcessor().apply { setSpeed(c.speed) }
        gain(c.volume)?.let { list += it }
        if (c.fx.fadeInMs > 0 || c.fx.fadeOutMs > 0) list += FadeAudioProcessor(c.fx, c.durationMs * 1000)
        list += ExactLengthAudioProcessor(c.durationMs * 1000)   // el audio dura lo mismo que la imagen: sin desfase acumulado de labios
        return list
    }

    private fun gain(volume: Float): AudioProcessor? {
        if (volume == 1f) return null
        return ChannelMixingAudioProcessor().apply {
            for (ch in 1..2) putChannelMixingMatrix(ChannelMixingMatrix.create(ch, ch).scaleBy(volume))
        }
    }

}

/** Imagen de apoyo con entrada/salida animada (la misma animación que los textos). Tarjeta cuadrada con esquinas redondeadas. */
internal class TimedImage private constructor(private val o: com.primeraapp.vaistudio.core.ImageOverlay, private val card: android.graphics.Bitmap) : BitmapOverlay() {
    override fun getBitmap(presentationTimeUs: Long): android.graphics.Bitmap = card

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val f = com.primeraapp.vaistudio.core.TextAnimator.frame(o.anim, presentationTimeUs / 1000, o.startMs, o.endMs)
        return OverlaySettings.Builder()
            .setAlphaScale(f.alpha)
            .setScale(f.scale, f.scale)
            .setBackgroundFrameAnchor(2f * o.xFraction - 1f, 1f - 2f * (o.yFraction + f.dy))   // x: -1 izquierda, 1 derecha; y: 1 arriba, -1 abajo
            .build()
    }

    companion object {
        fun create(o: com.primeraapp.vaistudio.core.ImageOverlay, frameWidth: Int): TimedImage? {
            val path = android.net.Uri.parse(o.uri).path ?: return null
            val side = (frameWidth * o.widthFraction).toInt().coerceIn(48, 1600)
            val sideH = (side / o.aspect.coerceIn(0.2f, 6f)).toInt().coerceAtLeast(24)
            return try {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(path, bounds)
                if (bounds.outWidth <= 0) return null
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= side) sample *= 2
                val src = android.graphics.BitmapFactory.decodeFile(path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
                val card = android.graphics.Bitmap.createBitmap(side, sideH, android.graphics.Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(card)
                val r = minOf(side, sideH) * 0.08f
                val rect = android.graphics.RectF(0f, 0f, side.toFloat(), sideH.toFloat())
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
                c.save(); c.clipPath(android.graphics.Path().apply { addRoundRect(rect, r, r, android.graphics.Path.Direction.CW) })
                c.drawBitmap(src, android.graphics.Rect(0, 0, src.width, src.height), rect, paint)   // se ajusta al recuadro (la app ya la recortó a esta forma)
                c.restore()
                paint.style = android.graphics.Paint.Style.STROKE; paint.color = Color.WHITE; paint.strokeWidth = minOf(side, sideH) * 0.02f
                c.drawRoundRect(rect.apply { inset(paint.strokeWidth / 2, paint.strokeWidth / 2) }, r, r, paint)
                src.recycle()
                TimedImage(o, card)
            } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }
        }
    }
}

/** Texto visible solo entre startMs y endMs. Se dibuja nosotros en un bitmap centrado (fondo por línea) para que nunca quede cortado ni corrido. */
internal class TimedText(private val o: TextOverlay, private val scale: Float) : BitmapOverlay() {
    private val bitmap: android.graphics.Bitmap = build()

    private fun build(): android.graphics.Bitmap {
        val maxW = (1080 * scale * 0.94f).toInt()
        val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (o.sizePx * scale).coerceAtLeast(12f); color = o.textColor.toInt(); typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val txt = TextWrap.safe(o.text)
        val pad = paint.textSize * 0.22f
        val inner = (maxW - 2 * pad).toInt().coerceAtLeast(40)
        val layout = android.text.StaticLayout.Builder.obtain(txt, 0, txt.length, paint, inner).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).build()
        var widest = 0f
        for (i in 0 until layout.lineCount) widest = maxOf(widest, layout.getLineWidth(i))
        val w = (widest + 2 * pad).toInt().coerceIn(8, maxW); val h = (layout.height + 2 * pad).toInt().coerceAtLeast(8)
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        if (Color.alpha(o.bgColor.toInt()) > 0) {
            val bg = android.graphics.Paint().apply { color = o.bgColor.toInt() }
            for (i in 0 until layout.lineCount) {   // un rectángulo por renglón, centrado
                val lw = layout.getLineWidth(i); val cx = w / 2f
                c.drawRect(cx - lw / 2 - pad * 0.5f, pad + layout.getLineTop(i), cx + lw / 2 + pad * 0.5f, pad + layout.getLineBottom(i), bg)
            }
        }
        c.translate((w - layout.width) / 2f, pad)
        layout.draw(c)
        return bmp
    }

    override fun getBitmap(presentationTimeUs: Long): android.graphics.Bitmap = bitmap

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val f = com.primeraapp.vaistudio.core.TextAnimator.frame(o.anim, presentationTimeUs / 1000, o.startMs, o.endMs)
        return OverlaySettings.Builder()
            .setAlphaScale(f.alpha)
            .setScale(f.scale, f.scale)
            .setBackgroundFrameAnchor(0f, 1f - 2f * (o.yFraction + f.dy)) // x centrado; y: 1 = arriba, -1 = abajo
            .build()
    }

    companion object {
        /** Parte las líneas largas (el overlay no hace salto de línea solo). */
        fun wrap(text: String, max: Int = 22): String = text.split('\n').joinToString("\n") { raw ->
            val lines = mutableListOf<String>(); var line = ""
            for (w in raw.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
                if (line.isEmpty()) line = w
                else if (line.length + 1 + w.length <= max) line += " $w"
                else { lines += line; line = w }
            }
            if (line.isNotEmpty()) lines += line
            lines.joinToString("\n")
        }
    }
}

/** Muestra el subtítulo activo; fuera de cualquier subtítulo se dibuja transparente. */
/** Fondo redondeado por línea, centrado sobre cada renglón de texto. */
/**
 * Subtítulos dibujados por nosotros en un bitmap del tamaño EXACTO del cuadro (siempre el mismo tamaño, transparente salvo el texto).
 * Evita que el texto cambie de tamaño de textura en cada subtítulo y dibuja forma, letra y sombra igual que la vista previa.
 */
internal class SubtitleBitmapOverlay(cues: List<SubtitleCue>, private val st: SubtitleStyle, private val w: Int, private val h: Int) : BitmapOverlay() {
    private val sorted = cues.sortedBy { it.startMs }
    private val k = w / 1080f
    private val blank: android.graphics.Bitmap by lazy { android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888) }
    private var key = Long.MIN_VALUE
    private var current: android.graphics.Bitmap? = null
    private val buffers = arrayOfNulls<android.graphics.Bitmap>(2)   // mientras anima se alternan dos (Media3 vuelve a subir la textura cuando cambia el bitmap)
    private var flip = 0

    override fun getBitmap(presentationTimeUs: Long): android.graphics.Bitmap {
        val ms = presentationTimeUs / 1000
        val i = sorted.indexOfFirst { ms >= it.startMs && ms < it.endMs }
        if (i < 0) return blank
        val cue = sorted[i]
        val word = if (st.highlight) WordTiming.activeWord(cue.text, cue.startMs, cue.endMs, ms) else -1
        val fr = com.primeraapp.vaistudio.core.SubtitleAnimator.frame(st.anim, cue.text, ms, cue.startMs, cue.endMs)
        if (!fr.steady) {
            if (fr.alpha <= 0f) return blank
            flip = 1 - flip
            val b = buffers[flip] ?: android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { buffers[flip] = it }
            b.eraseColor(Color.TRANSPARENT)
            key = Long.MIN_VALUE
            return render(cue, word, fr, b)
        }
        val kk = i * 1000L + (word + 1)
        if (kk != key || current == null) { current = render(cue, word, fr, null); key = kk }
        return current!!
    }

    private fun render(cue: SubtitleCue, word: Int, fr: com.primeraapp.vaistudio.core.SubFrame, into: android.graphics.Bitmap?): android.graphics.Bitmap {
        val bmp = into ?: android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val px = (st.sizePx * k).coerceAtLeast(12f)
        val f = com.primeraapp.vaistudio.core.SubtitleFonts.of(st.font)
        val tf = android.graphics.Typeface.create(f.family, if (f.bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = px; typeface = tf; color = st.textColor.toInt()
            if (st.shape == com.primeraapp.vaistudio.core.SubtitleShape.NONE) setShadowLayer(px / 14f + 2f, px / 42f, px / 42f, Color.BLACK)
        }
        val sp = SpannableString(TimedText.wrap(cue.text, 26))
        if (st.keywords) {
            val ms = Regex("\\S+").findAll(sp.toString()).toList()
            com.primeraapp.vaistudio.core.KeyWords.pick(cue.text).forEach { i -> ms.getOrNull(i)?.let { m -> sp.setSpan(ForegroundColorSpan(st.keywordColor.toInt()), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) } }
        }
        if (word >= 0) Regex("\\S+").findAll(sp.toString()).toList().getOrNull(word)?.let { m ->
            sp.setSpan(ForegroundColorSpan(0xFFFFFFFF.toInt()), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sp.setSpan(BackgroundColorSpan(st.highlightColor.toInt()), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (fr.visibleWords != Int.MAX_VALUE) Regex("\\S+").findAll(sp.toString()).forEachIndexed { n, m ->
            if (n >= fr.visibleWords) sp.setSpan(ForegroundColorSpan(Color.TRANSPARENT), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val maxW = (w * 0.86f).toInt().coerceAtLeast(1)
        val layout = android.text.StaticLayout.Builder.obtain(sp, 0, sp.length, paint, maxW).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).build()
        val x0 = (w - layout.width) / 2f
        val top = (h * st.yFraction - layout.height / 2f).coerceIn(0f, (h - layout.height).toFloat().coerceAtLeast(0f))
        if (fr.alpha < 0.999f) c.saveLayerAlpha(0f, 0f, w.toFloat(), h.toFloat(), (fr.alpha * 255).toInt().coerceIn(0, 255)) else c.save()
        c.translate(x0, top + fr.dy * h)
        if (fr.scale != 1f) c.scale(fr.scale, fr.scale, layout.width / 2f, layout.height / 2f)
        if (st.shape != com.primeraapp.vaistudio.core.SubtitleShape.NONE && Color.alpha(st.bgColor.toInt()) > 0) {
            val bg = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = st.bgColor.toInt() }
            val pad = px * 0.28f
            for (n in 0 until layout.lineCount) {
                val l = layout.getLineLeft(n) - pad; val r = layout.getLineRight(n) + pad
                if (st.shape == com.primeraapp.vaistudio.core.SubtitleShape.ROUNDED) c.drawRoundRect(l, layout.getLineTop(n).toFloat(), r, layout.getLineBottom(n).toFloat(), px * 0.32f, px * 0.32f, bg)
                else c.drawRect(l, layout.getLineTop(n).toFloat(), r, layout.getLineBottom(n).toFloat(), bg)
            }
        }
        layout.draw(c)
        c.restore()
        return bmp
    }
}

internal class RoundedLineBackground(private val color: Int, private val textPx: Int, private val tf: android.graphics.Typeface) : android.text.style.LineBackgroundSpan {
    override fun drawBackground(c: android.graphics.Canvas, p: android.graphics.Paint, left: Int, right: Int, top: Int, baseline: Int, bottom: Int,
                                text: CharSequence, start: Int, end: Int, lnum: Int) {
        val line = text.subSequence(start, end).toString().trimEnd()
        if (line.isEmpty()) return
        val m = android.graphics.Paint(p).apply { textSize = textPx.toFloat(); typeface = tf }
        val w = m.measureText(line)
        val pad = textPx * 0.28f
        val cx = (left + right) / 2f
        val paint = android.graphics.Paint().apply { this.color = this@RoundedLineBackground.color; isAntiAlias = true }
        c.drawRoundRect(cx - w / 2 - pad, top.toFloat(), cx + w / 2 + pad, bottom.toFloat(), textPx * 0.32f, textPx * 0.32f, paint)
    }
}

/** Sombra del texto para subtítulos sin fondo. */
internal class ShadowStyle(private val r: Float) : android.text.style.CharacterStyle() {
    override fun updateDrawState(tp: android.text.TextPaint) { tp.setShadowLayer(r, r / 3f, r / 3f, Color.BLACK) }
}

internal class SubtitleOverlay(
    cues: List<SubtitleCue>, private val style: SubtitleStyle, scale: Float, private val simple: Boolean = false,
) : GlTextOverlay() {
    private val sorted = cues.sortedBy { it.startMs }
    private val texts = sorted.map { build(it.text, style, scale) }
    private val blank = build(" ", style, scale)

    private fun build(t: String, st: SubtitleStyle, scale: Float): SpannableString {
        val s = SpannableString(TextWrap.safe(t, 26))
        s.setSpan(AbsoluteSizeSpan((st.sizePx * scale).toInt().coerceAtLeast(12)), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        s.setSpan(ForegroundColorSpan(st.textColor.toInt()), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val px = (st.sizePx * scale).toInt().coerceAtLeast(12)
        if (simple) { // modo de rescate: solo color, tamaño y fondo rectangular
            if (Color.alpha(st.bgColor.toInt()) > 0 && st.shape != com.primeraapp.vaistudio.core.SubtitleShape.NONE) s.setSpan(BackgroundColorSpan(st.bgColor.toInt()), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            return s
        }
        val f = com.primeraapp.vaistudio.core.SubtitleFonts.of(st.font)
        val tf = android.graphics.Typeface.create(f.family, if (f.bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        s.setSpan(android.text.style.TypefaceSpan(tf), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        // líneas centradas (como en la vista previa)
        s.setSpan(android.text.style.AlignmentSpan.Standard(android.text.Layout.Alignment.ALIGN_CENTER), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        when (st.shape) {
            com.primeraapp.vaistudio.core.SubtitleShape.RECT ->
                if (Color.alpha(st.bgColor.toInt()) > 0) s.setSpan(BackgroundColorSpan(st.bgColor.toInt()), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            com.primeraapp.vaistudio.core.SubtitleShape.ROUNDED ->
                if (Color.alpha(st.bgColor.toInt()) > 0) s.setSpan(RoundedLineBackground(st.bgColor.toInt(), px, tf), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            com.primeraapp.vaistudio.core.SubtitleShape.NONE ->
                s.setSpan(ShadowStyle(px / 14f + 2f), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return s
    }

    private fun indexAt(us: Long): Int {
        val ms = us / 1000
        return sorted.indexOfFirst { ms >= it.startMs && ms < it.endMs }
    }

    private val highlighted = HashMap<Long, SpannableString>() // (cue, palabra) -> texto ya armado, para no recrearlo en cada cuadro

    private fun withWord(cue: Int, word: Int): SpannableString = highlighted.getOrPut(cue.toLong() * 1000 + word) {
        val base = texts[cue]
        val s = SpannableString(base) // copia con los mismos spans
        val m = Regex("\\S+").findAll(base.toString()).toList().getOrNull(word) ?: return@getOrPut s
        s.setSpan(ForegroundColorSpan(0xFFFFFFFF.toInt()), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        s.setSpan(BackgroundColorSpan(style.highlightColor.toInt()), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        s
    }

    override fun getText(presentationTimeUs: Long): SpannableString {
        val i = indexAt(presentationTimeUs)
        if (i < 0) return blank
        if (!style.highlight) return texts[i]
        val w = WordTiming.activeWord(sorted[i].text, sorted[i].startMs, sorted[i].endMs, presentationTimeUs / 1000)
        return if (w < 0) texts[i] else withWord(i, w)
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings =
        OverlaySettings.Builder()
            .setAlphaScale(if (indexAt(presentationTimeUs) >= 0) 1f else 0f)
            .setBackgroundFrameAnchor(0f, 1f - 2f * style.yFraction)
            .build()
}
