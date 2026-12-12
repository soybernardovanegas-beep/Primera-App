package com.primeraapp.vaistudio.video

import android.content.Context
import android.os.Looper
import androidx.core.net.toUri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.Presentation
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
    fun exportVideo(timeline: Timeline, preset: ExportPreset, output: File, cb: Callback) {
        require(Looper.myLooper() == Looper.getMainLooper()) { "Llamar desde el hilo principal" }
        if (timeline.clips.isEmpty()) return cb.onError("No hay clips para exportar.")
        output.delete()

        val override = timeline.audioOverride
        val items = timeline.clips.map { videoItem(it, preset, removeAudio = override != null) }
        val sequences = mutableListOf(EditedMediaItemSequence.Builder(items).build())
        if (override != null) {
            val clip = MediaItem.ClippingConfiguration.Builder().setEndPositionMs(
                minOf(override.durationMs, timeline.totalMs)
            ).build()
            val mi = MediaItem.Builder().setUri(override.uri.toUri()).setClippingConfiguration(clip).build()
            val audio = EditedMediaItem.Builder(mi)
                .setRemoveVideo(true)
                .setEffects(Effects(listOfNotNull(gain(override.volume)), emptyList()))
                .build()
            sequences += EditedMediaItemSequence.Builder(listOf(audio)).build()
        }
        val composition = Composition.Builder(sequences).experimentalSetForceAudioTrack(true).build()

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
    fun exportAudio(timeline: Timeline, output: File, cb: Callback) {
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
        start(Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC), composition, output, cb)
    }

    private fun start(b: Transformer.Builder, composition: Composition, output: File, cb: Callback) {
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

    private fun describe(e: ExportException): String = when (e.errorCode) {
        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
        ExportException.ERROR_CODE_IO_NO_PERMISSION -> "No pude leer uno de los videos. Impórtalo de nuevo."
        ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
        ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED ->
            "Este teléfono no pudo codificar con esa calidad. Prueba 720p."
        ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            "Uno de los videos tiene un formato que este teléfono no puede leer."
        else -> "Falló la exportación (${e.errorCodeName})."
    }

    private fun mediaItem(c: TimelineClip) = MediaItem.Builder()
        .setUri(c.uri.toUri())
        .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(c.startMs).setEndPositionMs(c.endMs).build()
        ).build()

    private fun videoItem(c: TimelineClip, p: ExportPreset, removeAudio: Boolean): EditedMediaItem {
        val video = mutableListOf<Effect>()
        if (c.speed != 1f) video += SpeedChangeEffect(c.speed)
        video += Presentation.createForWidthAndHeight(p.width, p.height, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
        return EditedMediaItem.Builder(mediaItem(c))
            .setRemoveAudio(removeAudio || c.muted)
            .setEffects(Effects(audioEffects(c), video))
            .build()
    }

    private fun audioEffects(c: TimelineClip): List<AudioProcessor> {
        val list = mutableListOf<AudioProcessor>()
        if (c.speed != 1f) list += SonicAudioProcessor().apply { setSpeed(c.speed) }
        gain(c.volume)?.let { list += it }
        return list
    }

    private fun gain(volume: Float): AudioProcessor? {
        if (volume == 1f) return null
        return ChannelMixingAudioProcessor().apply {
            for (ch in 1..2) putChannelMixingMatrix(ChannelMixingMatrix.create(ch, ch).scaleBy(volume))
        }
    }
}
