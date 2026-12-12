package com.primeraapp.vaistudio.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.primeraapp.vaistudio.app.EditorState
import com.primeraapp.vaistudio.app.ProjectViewModel
import kotlinx.coroutines.delay

/** Controlador que el editor usa para reproducir/pausar la vista previa. */
class PlayerControl {
    internal var toggle: () -> Unit = {}
    internal var playing: Boolean = false
    fun toggle() = toggle.invoke()
}

/**
 * Vista previa de la línea de tiempo: reproduce los clips recortados en orden, con velocidad,
 * silencio y volumen por clip. Si hay audio de reemplazo, un segundo reproductor lo sincroniza
 * (la sincronización de la vista previa es aproximada; la exportación es exacta).
 */
@Composable
fun PreviewPlayer(state: EditorState, vm: ProjectViewModel, control: PlayerControl, onPlaying: (Boolean) -> Unit) {
    val context = LocalContext.current
    val video = remember { ExoPlayer.Builder(context).build() }
    val audio = remember { ExoPlayer.Builder(context).build() }
    val s = rememberUpdatedState(state)
    val trackPlayers = remember { mutableMapOf<String, ExoPlayer>() }

    fun seekGlobal(ms: Long) {
        val t = s.value.timeline
        val loc = t.locate(ms) ?: return
        video.seekTo(loc.index, (loc.offsetMs * loc.clip.speed).toLong())
        audio.seekTo(ms)
    }

    // Lista de reproducción: solo cambia cuando cambian fuentes, recortes u orden.
    val mediaKey = state.timeline.clips.map { Triple(it.id, it.startMs, it.endMs) }
    LaunchedEffect(mediaKey) {
        val pos = s.value.playheadMs
        val items = s.value.timeline.clips.map {
            MediaItem.Builder().setUri(it.uri.toUri()).setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder().setStartPositionMs(it.startMs).setEndPositionMs(it.endMs).build()
            ).build()
        }
        video.setMediaItems(items, false)
        video.prepare()
        seekGlobal(pos)
    }

    val overrideUri = state.timeline.audioOverride?.uri
    LaunchedEffect(overrideUri) {
        if (overrideUri == null) audio.clearMediaItems()
        else { audio.setMediaItem(MediaItem.fromUri(overrideUri.toUri())); audio.prepare(); seekGlobal(s.value.playheadMs) }
    }

    LaunchedEffect(state.seekNonce) { seekGlobal(s.value.playheadMs) }

    DisposableEffect(Unit) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onPlaying(isPlaying)
                control.playing = isPlaying
                audio.playWhenReady = isPlaying && s.value.timeline.audioOverride != null
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) audio.pause()
            }
        }
        video.addListener(l)
        control.toggle = {
            if (video.isPlaying) video.pause()
            else {
                if (video.playbackState == Player.STATE_ENDED || s.value.playheadMs >= s.value.timeline.totalMs - 50) seekGlobal(0)
                video.play()
            }
        }
        onDispose { video.release(); audio.release(); trackPlayers.values.forEach { it.release() }; trackPlayers.clear() }
    }

    fun syncTracks(st: EditorState, global: Long, playing: Boolean) {
        val tracks = st.timeline.tracks
        (trackPlayers.keys - tracks.map { it.id }.toSet()).forEach { trackPlayers.remove(it)?.release() }
        for (t in tracks) {
            val p = trackPlayers.getOrPut(t.id) {
                ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(t.uri.toUri())); prepare() }
            }
            p.volume = t.volume.coerceAtMost(1f)
            val rel = global - t.startMs
            val inside = rel >= 0 && rel < t.durationMs
            if (playing && inside) {
                if (!p.isPlaying) { p.seekTo(rel); p.play() }
                else if (kotlin.math.abs(p.currentPosition - rel) > 400) p.seekTo(rel)
            } else if (p.isPlaying) p.pause()
        }
    }

    // Sigue el cabezal y aplica velocidad / volumen del clip actual.
    LaunchedEffect(Unit) {
        var pendingLook = Look(); var appliedLook = Look(); var pendingSince = 0L
        while (true) {
            delay(50)
            val st = s.value
            val clips = st.timeline.clips
            val idx = video.currentMediaItemIndex
            val clip = clips.getOrNull(idx) ?: continue
            if (video.playbackParameters.speed != clip.speed) video.setPlaybackSpeed(clip.speed)
            // Color, giro y zoom: ExoPlayer aplica los efectos a todo el reproductor, así que se cambian al cambiar de clip
            // o de ajuste. Se espera a que el ajuste se quede quieto (0,3 s) para no reiniciar la reproducción mientras mueves un control.
            val look = Look(clip.color, clip.rotation, clip.flipH, clip.zoom, clip.panX, clip.panY)
            if (look != pendingLook) { pendingLook = look; pendingSince = System.currentTimeMillis() }
            if (pendingLook != appliedLook && System.currentTimeMillis() - pendingSince >= 300) {
                appliedLook = pendingLook
                try {
                    val pos = video.currentPosition; val i = video.currentMediaItemIndex
                    video.setVideoEffects(com.primeraapp.vaistudio.video.ColorEffects.of(clip.color) + com.primeraapp.vaistudio.video.ColorEffects.geometry(clip))
                    video.prepare()            // los efectos nuevos se aplican al preparar de nuevo; se vuelve al mismo punto
                    video.seekTo(i, pos)
                } catch (e: Throwable) {
                    vm.showMessage("La vista previa no pudo mostrar el efecto (${e.message ?: e.javaClass.simpleName}). El video exportado sí lo aplica.")
                }
            }
            val ov = st.timeline.audioOverride
            video.volume = if (ov != null || clip.muted) 0f else clip.volume.coerceAtMost(1f)
            audio.volume = ov?.volume?.coerceAtMost(1f) ?: 0f
            var global = st.playheadMs
            if (video.isPlaying) {
                global = st.timeline.startOf(idx) + (video.currentPosition / clip.speed).toLong()
                vm.onPlayerPosition(global)
            }
            syncTracks(st, global, video.isPlaying)
        }
    }

    AndroidView(
        factory = { PlayerView(it).apply { player = video; useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM } },
        modifier = Modifier.fillMaxSize(),
    )
}

/** Todo lo que cambia cómo se ve la imagen de un clip en la vista previa. */
private data class Look(
    val color: com.primeraapp.vaistudio.core.ColorAdjust = com.primeraapp.vaistudio.core.ColorAdjust(),
    val rotation: Int = 0, val flipH: Boolean = false, val zoom: Float = 1f, val panX: Float = 0f, val panY: Float = 0f,
)
