package com.primeraapp.vaistudio.app

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.primeraapp.vaistudio.audio.AudioCleaner
import com.primeraapp.vaistudio.audio.PcmDecoder
import android.media.MediaRecorder
import android.os.Build
import com.primeraapp.vaistudio.ai.TranscriptionClient
import com.primeraapp.vaistudio.audio.CueAligner
import com.primeraapp.vaistudio.audio.SilenceAnalyzer
import com.primeraapp.vaistudio.audio.SilenceDetector
import com.primeraapp.vaistudio.core.AudioOverride
import com.primeraapp.vaistudio.core.Srt
import com.primeraapp.vaistudio.core.SubtitleCue
import com.primeraapp.vaistudio.core.SubtitleSplitter
import com.primeraapp.vaistudio.core.SubtitleStyle
import com.primeraapp.vaistudio.core.AudioTrack
import com.primeraapp.vaistudio.core.TextOverlay
import com.primeraapp.vaistudio.core.TrackKind
import com.primeraapp.vaistudio.projects.ProjectMeta
import com.primeraapp.vaistudio.projects.ProjectStore
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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

/** Propuesta de recorte de silencios: se muestra al usuario y solo se aplica si la aprueba. */
data class SilencePlan(
    val forTimeline: Timeline,
    val keepByClip: Map<String, List<LongRange>>,   // en tiempo de la FUENTE
    val cuts: Int,
    val removedMs: Long,                             // en tiempo de la línea de tiempo
    val unreliableClips: Int,
)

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
    val projectId: String? = null,
    val projectName: String = "",
    val projects: List<ProjectMeta> = emptyList(),
    val recording: Boolean = false,
    val silencePlan: SilencePlan? = null,
    val transcribeUrl: String = "",
    val transcribeToken: String = "",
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
    private val store = ProjectStore(File(app.filesDir, "projects"))
    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null
    private var recordStartMs = 0L
    private val prefs = app.getSharedPreferences("vai", android.content.Context.MODE_PRIVATE)

    init {
        _state.update { it.copy(transcribeUrl = prefs.getString("tUrl", "") ?: "", transcribeToken = prefs.getString("tToken", "") ?: "") }
    }

    init {
        // Recuperar sesión: abre el proyecto más reciente y guarda automáticamente los cambios.
        viewModelScope.launch {
            val recent = withContext(Dispatchers.IO) { store.list() }
            _state.update { it.copy(projects = recent) }
            recent.firstOrNull()?.let { openProject(it.id) }
            @OptIn(FlowPreview::class)
            _state.map { Triple(it.projectId, it.timeline, it.preset.label) }
                .distinctUntilChanged().debounce(800).collect { (id, t, preset) ->
                    if (id != null) withContext(Dispatchers.IO) {
                        runCatching { store.save(id, _state.value.projectName.ifBlank { "Proyecto" }, t, preset) }
                    }
                    refreshProjects()
                }
        }
    }

    // ---------- Proyectos ----------
    private suspend fun refreshProjects() {
        val l = withContext(Dispatchers.IO) { store.list() }
        _state.update { it.copy(projects = l) }
    }

    private fun ensureProject() {
        if (_state.value.projectId != null) return
        val name = "Proyecto " + java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("es")).format(java.util.Date())
        val id = store.create(name)
        _state.update { it.copy(projectId = id, projectName = name) }
    }

    fun newProject() {
        if (_state.value.busy != null) return
        _state.update { EditorState(projects = it.projects, preset = it.preset) }
    }

    fun openProject(id: String) {
        val p = store.load(id) ?: run { _state.update { it.copy(message = "No pude abrir ese proyecto.") }; return }
        _state.update {
            it.copy(
                history = History(p.timeline), selectedClipId = p.timeline.clips.firstOrNull()?.id, playheadMs = 0,
                seekNonce = it.seekNonce + 1, projectId = id, projectName = p.meta.name, result = null,
                preset = ExportPreset.all.firstOrNull { x -> x.label == p.presetKey } ?: it.preset,
            )
        }
    }

    fun renameProject(id: String, name: String) {
        if (name.isBlank()) return
        store.rename(id, name.trim())
        _state.update { if (it.projectId == id) it.copy(projectName = name.trim()) else it }
        viewModelScope.launch { refreshProjects() }
    }

    fun duplicateProject(id: String) { store.duplicate(id); viewModelScope.launch { refreshProjects() } }

    /** Borra el proyecto y los audios propios (limpiados, música, voz) que ningún otro proyecto use. */
    fun deleteProject(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val mine = store.load(id)?.timeline?.ownedFiles(app).orEmpty()
            store.delete(id)
            val others = store.list().mapNotNull { store.load(it.id)?.timeline?.ownedFiles(app) }.flatten().toSet()
            (mine - others).forEach { it.delete() }
            withContext(Dispatchers.Main) {
                if (_state.value.projectId == id) newProject()
                refreshProjects()
            }
        }
    }

    private fun Timeline.ownedFiles(app: Application): Set<File> {
        val dir = Files.audioDir(app).canonicalPath
        return (listOfNotNull(audioOverride?.uri) + tracks.map { it.uri }).mapNotNull {
            runCatching { Uri.parse(it).path?.let(::File) }.getOrNull()
        }.filter { runCatching { it.canonicalPath.startsWith(dir) }.getOrDefault(false) }.toSet()
    }

    // ---------- Importar ----------
    fun importVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true, message = null) }
            ensureProject()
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
    fun showMessage(m: String) = _state.update { it.copy(message = m) }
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

    // ---------- Texto ----------
    fun addText(o: TextOverlay) = edit { TimelineOps.addText(it, o) }
    fun updateText(o: TextOverlay) = edit { TimelineOps.updateText(it, o) }
    fun removeText(id: String) = edit { TimelineOps.removeText(it, id) }

    // ---------- Pistas de audio ----------
    fun removeTrack(id: String) = edit { TimelineOps.removeTrack(it, id) }
    fun setTrackVolume(id: String, v: Float) = edit { TimelineOps.setTrackVolume(it, id, v) }
    fun setTrackStart(id: String, ms: Long) = edit { TimelineOps.setTrackStart(it, id, ms) }

    fun addMusic(uri: Uri, name: String) {
        runTask {
            _state.update { it.copy(busy = Busy("Importando música…")) }
            val file = withContext(Dispatchers.IO) { Files.copyToApp(app, uri, name.replace('/', '_')) }
            val dur = withContext(Dispatchers.IO) { durationOf(file) }
            if (dur == null) { file.delete(); error("No pude leer ese archivo de audio.") }
            ensureProject()
            edit { TimelineOps.addTrack(it, AudioTrack(kind = TrackKind.MUSIC, uri = Uri.fromFile(file).toString(), name = name, durationMs = dur, volume = 0.4f)) }
        }
    }

    private fun durationOf(file: File): Long? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (e: Exception) { null } finally { r.release() }
    }

    /** Graba la voz en off desde el cabezal actual. El permiso de micrófono lo pide la pantalla. */
    fun startVoice(): Boolean {
        if (_state.value.recording || _state.value.busy != null) return false
        ensureProject()
        val file = File(Files.audioDir(app), "voz_${System.currentTimeMillis()}.m4a")
        return try {
            @Suppress("DEPRECATION")
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(app) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(128_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.absolutePath)
            r.prepare(); r.start()
            recorder = r; recordFile = file; recordStartMs = _state.value.playheadMs
            _state.update { it.copy(recording = true, message = null) }
            true
        } catch (e: Exception) {
            file.delete()
            _state.update { it.copy(message = "No pude iniciar la grabación: ${e.message}") }
            false
        }
    }

    fun stopVoice() {
        val r = recorder ?: return
        val f = recordFile
        recorder = null
        val ok = runCatching { r.stop() }.isSuccess // falla si se grabó casi nada
        r.release()
        _state.update { it.copy(recording = false) }
        val dur = f?.let { durationOf(it) }
        if (!ok || f == null || dur == null || dur < 300) {
            f?.delete()
            _state.update { it.copy(message = "La grabación quedó vacía. Intenta de nuevo.") }
            return
        }
        edit { TimelineOps.addTrack(it, AudioTrack(kind = TrackKind.VOICE, uri = Uri.fromFile(f).toString(), name = "Voz en off", durationMs = dur, startMs = recordStartMs)) }
    }

    override fun onCleared() {
        runCatching { recorder?.stop() }; recorder?.release()
        super.onCleared()
    }

    // ---------- IA: silencios ----------
    fun analyzeSilence(sensitivity: Float, minSilenceMs: Long) {
        if (!requireClips()) return
        val t = _state.value.timeline
        runTask {
            _state.update { it.copy(busy = Busy("Analizando silencios…"), silencePlan = null) }
            val levelsByUri = HashMap<String, FloatArray>()
            val uris = t.clips.map { it.uri }.distinct()
            val params = SilenceDetector.Params(sensitivity, minSilenceMs)
            val keepBy = LinkedHashMap<String, List<LongRange>>()
            var cuts = 0; var removed = 0L; var unreliable = 0
            withContext(Dispatchers.Default) {
                for ((n, uri) in uris.withIndex()) {
                    levelsByUri[uri] = try {
                        SilenceAnalyzer.levels(app, Uri.parse(uri), { !job!!.isActive }) { p ->
                            _state.update { s -> s.copy(busy = s.busy?.copy(progress = (n + p) / uris.size)) }
                        }
                    } catch (e: PcmDecoder.NoAudioException) { FloatArray(0) }
                }
            }
            for (c in t.clips) {
                val lv = SilenceAnalyzer.slice(levelsByUri[c.uri] ?: FloatArray(0), c.startMs, c.endMs)
                val r = SilenceDetector.analyze(lv, SilenceAnalyzer.WINDOW_MS, params)
                if (!r.reliable) { unreliable++; continue }
                if (r.cuts.isEmpty()) continue
                keepBy[c.id] = r.keep.map { (c.startMs + it.first)..(c.startMs + it.last) }
                cuts += r.cuts.size
                removed += (r.removedMs / c.speed).toLong()
            }
            _state.update { it.copy(silencePlan = SilencePlan(t, keepBy, cuts, removed, unreliable)) }
        }
    }

    fun applySilencePlan() {
        val plan = _state.value.silencePlan ?: return
        if (_state.value.timeline != plan.forTimeline) {
            _state.update { it.copy(silencePlan = null, message = "Cambiaste el video después de analizar. Analiza de nuevo.") }
            return
        }
        edit { t0 -> plan.keepByClip.entries.fold(t0) { t, (id, keep) -> TimelineOps.keepRanges(t, id, keep) } }
        _state.update { it.copy(silencePlan = null, selectedClipId = it.timeline.clips.firstOrNull()?.id, seekNonce = it.seekNonce + 1,
            playheadMs = it.playheadMs.coerceAtMost(it.timeline.totalMs),
            message = "Listo: quité ${"%.1f".format(plan.removedMs / 1000.0)} s de pausas. Puedes deshacer.") }
    }

    fun discardSilencePlan() = _state.update { it.copy(silencePlan = null) }

    // ---------- IA: subtítulos ----------
    fun saveTranscribeConfig(url: String, token: String) {
        prefs.edit().putString("tUrl", url.trim()).putString("tToken", token.trim()).apply()
        _state.update { it.copy(transcribeUrl = url.trim(), transcribeToken = token.trim()) }
    }

    /** Envía el AUDIO (no el video) al servicio configurado. La pantalla pide consentimiento antes de llamar. */
    fun transcribe(lang: String = "es") {
        if (!requireClips()) return
        val s0 = _state.value
        if (s0.transcribeUrl.isBlank() || s0.transcribeToken.isBlank()) { showMessage("Primero configura el servicio de transcripción."); return }
        runTask {
            val m4a = extractM4a()
            try {
                val total = _state.value.timeline.totalMs
                _state.update { it.copy(busy = Busy("Transcribiendo…")) }
                val raw = withContext(Dispatchers.IO) {
                    TranscriptionClient(s0.transcribeUrl, s0.transcribeToken).transcribe(m4a, "audio/mp4", lang, total)
                }
                _state.update { it.copy(busy = Busy("Ajustando tiempos a la voz…")) }
                val aligned = withContext(Dispatchers.Default) {
                    val lv = runCatching { SilenceAnalyzer.levels(app, Uri.fromFile(m4a)) }.getOrDefault(FloatArray(0))
                    val snapped = CueAligner.snap(raw.map { CueAligner.Span(it.startMs, it.endMs) }, lv, SilenceAnalyzer.WINDOW_MS)
                    raw.mapIndexed { i, c -> c.copy(startMs = snapped[i].startMs, endMs = snapped[i].endMs) }
                }
                val cues = aligned.flatMap { c ->
                    if (c.endMs - c.startMs > 6_000 || c.text.length > 64) SubtitleSplitter.split(c.text, c.startMs, c.endMs) else listOf(c)
                }
                if (cues.isEmpty()) error("No se detectó voz para transcribir.")
                edit { TimelineOps.setSubtitles(it, cues) }
                _state.update { it.copy(message = "${cues.size} subtítulos generados. Revísalos: la transcripción automática puede equivocarse.") }
            } finally { m4a.delete() }
        }
    }

    fun updateSubtitle(c: SubtitleCue) = edit { TimelineOps.updateSubtitle(it, c) }
    fun removeSubtitle(id: String) = edit { TimelineOps.removeSubtitle(it, id) }
    fun clearSubtitles() = edit { TimelineOps.setSubtitles(it, emptyList()) }
    fun setSubtitleStyle(st: SubtitleStyle) = edit { TimelineOps.setSubtitleStyle(it, st) }
    fun addSubtitleAtPlayhead(text: String) {
        val s = _state.value.playheadMs
        val e = (s + 2_500).coerceAtMost(_state.value.timeline.totalMs)
        if (text.isBlank() || e <= s) return
        edit { t -> TimelineOps.setSubtitles(t, t.subtitles + SubtitleCue(startMs = s, endMs = e, text = text.trim())) }
    }

    fun importSrt(uri: Uri) {
        viewModelScope.launch {
            val cues = withContext(Dispatchers.IO) {
                runCatching { app.contentResolver.openInputStream(uri)!!.use { String(it.readBytes(), Charsets.UTF_8) } }.map { Srt.parse(it) }.getOrNull()
            }
            if (cues.isNullOrEmpty()) showMessage("No encontré subtítulos válidos en ese archivo.")
            else { edit { TimelineOps.setSubtitles(it, cues) }; showMessage("${cues.size} subtítulos importados.") }
        }
    }

    fun exportSrt() {
        val t = _state.value.timeline
        if (t.subtitles.isEmpty()) { showMessage("No hay subtítulos para exportar."); return }
        val f = File(app.cacheDir, "subtitulos_${System.currentTimeMillis()}.srt").apply { writeText(Srt.format(t.subtitles)) }
        _state.update { it.copy(result = ResultFile(f, "application/x-subrip", "Subtítulos (SRT)")) }
    }
}
