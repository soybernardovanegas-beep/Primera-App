package com.primeraapp.vaistudio.app

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.primeraapp.vaistudio.audio.AudioCleaner
import com.primeraapp.vaistudio.audio.PcmDecoder
import com.primeraapp.vaistudio.core.AudioOverride
import com.primeraapp.vaistudio.core.History
import com.primeraapp.vaistudio.core.Timeline
import com.primeraapp.vaistudio.core.TimelineClip
import com.primeraapp.vaistudio.core.TimelineOps
import com.primeraapp.vaistudio.media.MediaImporter
import com.primeraapp.vaistudio.video.ExportPreset
import com.primeraapp.vaistudio.video.TimelineExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/** Tarea larga en curso (exportar, limpiar audio...). */
data class Busy(val label: String, val progress: Float = -1f)

data class EditorState(
    val history: History<Timeline> = History(Timeline()),
    val selectedClipId: String? = null,
    val playheadMs: Long = 0,
    val seekNonce: Int = 0,
    val importing: Boolean = false,
    val busy: Busy? = null,
    val message: String? = null,
    val result: ResultFile? = null,
    val preset: ExportPreset = ExportPreset.Vertical1080,
    val dpPerSecond: Float = 60f,
) {
    val timeline get() = history.present
    val selected: TimelineClip? get() = timeline.clips.firstOrNull { it.id == selectedClipId }
}

class ProjectViewModel(private val app: Application) : AndroidViewModel(app) {
    private val importer = MediaImporter(app)
    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private var exporter: TimelineExporter? = null
    private var job: Job? = null

    // ---------- Importar ----------
    fun importVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true, message = null) }
            for (uri in uris) {
                importer.import(uri)
                    .onSuccess { a ->
                        val clip = TimelineClip(
                            assetId = a.id, uri = a.uri, name = a.displayName, sourceDurationMs = a.durationMs,
                        )
                        edit { TimelineOps.add(it, clip) }
                        _state.update { s -> if (s.selectedClipId == null) s.copy(selectedClipId = clip.id) else s }
                    }
                    .onFailure { e -> _state.update { it.copy(message = e.message ?: "No se pudo importar el video") } }
            }
            _state.update { it.copy(importing = false) }
        }
    }

    // ---------- Edición ----------
    private fun edit(f: (Timeline) -> Timeline) = _state.update { s ->
        val h = s.history.push(f(s.history.present))
        s.copy(history = h, result = if (h === s.history) s.result else null)
    }

    private fun withSelected(f: (Timeline, String) -> Timeline) {
        val id = _state.value.selectedClipId ?: return
        edit { f(it, id) }
    }

    fun select(id: String) = _state.update { it.copy(selectedClipId = id) }

    /** Toque en la timeline: mueve el cabezal y selecciona el clip que está debajo. */
    fun tapTimeline(ms: Long) = _state.update { s ->
        val loc = s.timeline.locate(ms.coerceIn(0, s.timeline.totalMs))
        s.copy(playheadMs = ms.coerceIn(0, s.timeline.totalMs), seekNonce = s.seekNonce + 1,
            selectedClipId = loc?.clip?.id ?: s.selectedClipId)
    }

    fun onPlayerPosition(ms: Long) = _state.update { s ->
        val loc = s.timeline.locate(ms)
        s.copy(playheadMs = ms, selectedClipId = loc?.clip?.id ?: s.selectedClipId)
    }

    fun split() { val p = _state.value.playheadMs; edit { TimelineOps.splitAt(it, p) } }
    fun duplicate() = withSelected { t, id -> TimelineOps.duplicate(t, id) }
    fun remove() {
        val s = _state.value
        val id = s.selectedClipId ?: return
        val idx = s.timeline.clips.indexOfFirst { it.id == id }
        edit { TimelineOps.remove(it, id) }
        _state.update { st ->
            val c = st.timeline.clips
            st.copy(selectedClipId = c.getOrNull(idx.coerceAtMost(c.lastIndex))?.id,
                playheadMs = st.playheadMs.coerceAtMost(st.timeline.totalMs), seekNonce = st.seekNonce + 1)
        }
    }
    fun moveSelected(delta: Int) {
        val s = _state.value
        val id = s.selectedClipId ?: return
        val i = s.timeline.clips.indexOfFirst { it.id == id }
        if (i >= 0) edit { TimelineOps.move(it, id, i + delta) }
    }
    fun setSpeed(v: Float) = withSelected { t, id -> TimelineOps.setSpeed(t, id, v) }
    fun setVolume(v: Float) = withSelected { t, id -> TimelineOps.setVolume(t, id, v) }
    fun toggleMute() { val c = _state.value.selected ?: return; withSelected { t, id -> TimelineOps.setMuted(t, id, !c.muted) } }
    fun trim(startMs: Long, endMs: Long) = withSelected { t, id -> TimelineOps.trim(t, id, startMs, endMs) }
    fun undo() = _state.update { it.copy(history = it.history.undo(), seekNonce = it.seekNonce + 1) }
    fun redo() = _state.update { it.copy(history = it.history.redo(), seekNonce = it.seekNonce + 1) }
    fun setZoom(dp: Float) = _state.update { it.copy(dpPerSecond = dp) }
    fun setPreset(p: ExportPreset) = _state.update { it.copy(preset = p) }
    fun dismissMessage() = _state.update { it.copy(message = null) }
    fun setOverrideVolume(v: Float) = edit { TimelineOps.setOverrideVolume(it, v) }
    fun removeOverride() = edit { TimelineOps.setAudioOverride(it, null) }

    // ---------- Tareas largas ----------
    fun cancelTask() {
        exporter?.cancel()
        job?.cancel()
    }

    private fun outFile(name: String) = File(app.cacheDir, name)

    private fun freeBytes() = app.cacheDir.usableSpace

    /** Extrae el audio del timeline (con velocidad/volumen aplicados) como M4A. */
    private suspend fun extractM4a(): File {
        val out = outFile("audio_${System.currentTimeMillis()}.m4a")
        val ex = TimelineExporter(app).also { exporter = it }
        return runExporter(ex, "Extrayendo audio…") { cb -> ex.exportAudio(_state.value.timeline, out, cb) }
    }

    private suspend fun runExporter(
        ex: TimelineExporter, label: String, start: (TimelineExporter.Callback) -> Unit,
    ): File = suspendCancellableCoroutine { cont ->
        _state.update { it.copy(busy = Busy(label)) }
        val poll = viewModelScope.launch {
            while (isActive) { delay(250); _state.update { s -> s.copy(busy = s.busy?.copy(progress = ex.progress())) } }
        }
        cont.invokeOnCancellation { ex.cancel(); poll.cancel() }
        start(object : TimelineExporter.Callback {
            override fun onDone(file: File) { poll.cancel(); if (cont.isActive) cont.resume(file) }
            override fun onError(message: String) { poll.cancel(); if (cont.isActive) cont.resumeWith(Result.failure(Exception(message))) }
        })
    }

    private fun runTask(f: suspend () -> Unit) {
        if (_state.value.busy != null) return
        job = viewModelScope.launch {
            try { f() }
            catch (e: CancellationException) { _state.update { it.copy(message = "Cancelado.") } }
            catch (e: AudioCleaner.Cancelled) { _state.update { it.copy(message = "Cancelado.") } }
            catch (e: Throwable) { _state.update { it.copy(message = e.message ?: "Algo salió mal.") } }
            finally { _state.update { it.copy(busy = null) }; exporter = null }
        }
    }

    private fun requireClips(): Boolean {
        if (_state.value.timeline.clips.isEmpty()) { _state.update { it.copy(message = "Primero importa un video.") }; return false }
        return true
    }

    fun exportVideo() {
        if (!requireClips()) return
        val s = _state.value
        val need = s.preset.estimateBytes(s.timeline.totalMs)
        if (freeBytes() < need * 2) {
            _state.update { it.copy(message = "Poco espacio: necesito ~${need * 2 / 1_048_576} MB libres y hay ${freeBytes() / 1_048_576} MB.") }
            return
        }
        runTask {
            val out = outFile("video_${System.currentTimeMillis()}.mp4")
            val ex = TimelineExporter(app).also { exporter = it }
            val f = runExporter(ex, "Exportando video…") { cb -> ex.exportVideo(s.timeline, s.preset, out, cb) }
            _state.update { it.copy(result = ResultFile(f, "video/mp4", "Video exportado")) }
        }
    }

    fun extractAudio(wav: Boolean) {
        if (!requireClips()) return
        runTask {
            val m4a = extractM4a()
            if (!wav) {
                _state.update { it.copy(result = ResultFile(m4a, "audio/mp4", "Audio extraído (M4A)")) }
                return@runTask
            }
            val out = outFile("audio_${System.currentTimeMillis()}.wav")
            _state.update { it.copy(busy = Busy("Convirtiendo a WAV…")) }
            withContext(Dispatchers.Default) {
                AudioCleaner.clean(app, Uri.fromFile(m4a), out,
                    AudioCleaner.Options(denoise = false, highPass = false, normalize = false),
                    isCancelled = { !job!!.isActive }, onProgress = { p -> _state.update { it.copy(busy = it.busy?.copy(progress = p)) } })
            }
            m4a.delete()
            _state.update { it.copy(result = ResultFile(out, "audio/x-wav", "Audio extraído (WAV)")) }
        }
    }

    /** Extrae el audio, lo limpia en el teléfono y lo pone como audio del video. */
    fun cleanAudio(strength: Float) {
        if (!requireClips()) return
        runTask {
            val m4a = extractM4a()
            val out = File(Files.audioDir(app), "limpio_${System.currentTimeMillis()}.wav")
            _state.update { it.copy(busy = Busy("Limpiando audio…")) }
            val report = withContext(Dispatchers.Default) {
                AudioCleaner.clean(app, Uri.fromFile(m4a), out, AudioCleaner.Options(strength = strength),
                    isCancelled = { !job!!.isActive }, onProgress = { p -> _state.update { it.copy(busy = it.busy?.copy(progress = p)) } })
            }
            m4a.delete()
            edit { TimelineOps.setAudioOverride(it, AudioOverride(Uri.fromFile(out).toString(), "Audio limpio", report.durationMs)) }
            _state.update { it.copy(message = "Audio limpio aplicado (ganancia ${"%+.1f".format(report.gainDb)} dB). Dale play para escucharlo.") }
        }
    }

    /** Usa un audio mejorado fuera de la app (p. ej. Adobe Podcast) como audio del video. */
    fun useExternalAudio(uri: Uri, name: String) {
        runTask {
            _state.update { it.copy(busy = Busy("Importando audio…")) }
            val file = withContext(Dispatchers.IO) { Files.copyToApp(app, uri, name.replace('/', '_')) }
            val dur = withContext(Dispatchers.IO) {
                val r = MediaMetadataRetriever()
                try {
                    r.setDataSource(file.absolutePath)
                    r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                } catch (e: Exception) { null } finally { r.release() }
            }
            if (dur == null) { file.delete(); error("No pude leer ese archivo de audio.") }
            val total = _state.value.timeline.totalMs
            edit { TimelineOps.setAudioOverride(it, AudioOverride(Uri.fromFile(file).toString(), name, dur)) }
            val diff = (dur - total) / 1000.0
            _state.update {
                it.copy(message = if (kotlin.math.abs(diff) > 1.0)
                    "Ojo: el audio dura ${"%.1f".format(kotlin.math.abs(diff))} s ${if (diff > 0) "más" else "menos"} que el video. Debe ser el audio extraído de este mismo video para que quede sincronizado."
                else "Audio aplicado.")
            }
        }
    }
}
