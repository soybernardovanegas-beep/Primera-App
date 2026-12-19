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
import com.primeraapp.vaistudio.ai.AssistantAction
import com.primeraapp.vaistudio.ai.AssistantPlan
import com.primeraapp.vaistudio.ai.GeneratedContent
import com.primeraapp.vaistudio.ai.TranscriptionClient
import com.primeraapp.vaistudio.ai.TranscriptionException
import com.primeraapp.vaistudio.audio.CueAligner
import com.primeraapp.vaistudio.audio.SilenceAnalyzer
import com.primeraapp.vaistudio.video.FaceFramer
import com.primeraapp.vaistudio.audio.SilenceDetector
import com.primeraapp.vaistudio.core.AudioOverride
import com.primeraapp.vaistudio.core.Srt
import com.primeraapp.vaistudio.core.SubtitleCue
import com.primeraapp.vaistudio.core.SubtitleRetime
import com.primeraapp.vaistudio.core.SubtitleShape
import com.primeraapp.vaistudio.core.Fillers
import com.primeraapp.vaistudio.core.SubtitleReuse
import com.primeraapp.vaistudio.core.Glossary
import com.primeraapp.vaistudio.core.SubtitleSplitter
import com.primeraapp.vaistudio.core.SubtitleStyle
import com.primeraapp.vaistudio.core.AudioTrack
import com.primeraapp.vaistudio.core.TextOverlay
import com.primeraapp.vaistudio.core.TrackKind
import com.primeraapp.vaistudio.projects.ProjectMeta
import com.primeraapp.vaistudio.projects.ProjectStore
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.primeraapp.vaistudio.core.AutoEdit
import com.primeraapp.vaistudio.core.FrameSample
import com.primeraapp.vaistudio.core.formatDuration
import com.primeraapp.vaistudio.video.FrameSampler
import com.primeraapp.vaistudio.core.History
import com.primeraapp.vaistudio.core.Timeline
import com.primeraapp.vaistudio.core.TimelineClip
import com.primeraapp.vaistudio.core.TimelineOps
import com.primeraapp.vaistudio.core.ViewMath
import com.primeraapp.vaistudio.core.PodcastMusic
import com.primeraapp.vaistudio.core.MusicTrack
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

/** Propuesta de edición automática: se muestra al usuario y solo se aplica si la aprueba. */
sealed interface AutoPlan {
    val forTimeline: Timeline
    val summary: String
    val isEmpty: Boolean
    data class Scenes(override val forTimeline: Timeline, val cuts: List<Long>) : AutoPlan {
        override val summary get() = "Encontré ${cuts.size} cambio(s) de escena. Dividiría el video en ${cuts.size + forTimeline.clips.size} clips."
        override val isEmpty get() = cuts.isEmpty()
    }
    data class Highlights(override val forTimeline: Timeline, val keepByClip: Map<String, List<LongRange>>, val keptMs: Long, val moments: List<Long> = emptyList()) : AutoPlan {
        override val summary get() = "Dejaría ${"%.1f".format(keptMs / 1000.0)} s de ${forTimeline.totalMs.formatDuration()} en ${moments.size} tramo(s), los de más movimiento y sonido. Empiezan en: " +
            moments.take(12).joinToString(", ") { it.formatDuration() } + if (moments.size > 12) "…" else "."
        override val isEmpty get() = moments.isEmpty()
    }
    data class Reels(override val forTimeline: Timeline, val windows: List<LongRange>, val reelSec: Int,
                     val titles: List<String> = emptyList(), val reasons: List<String> = emptyList(),
                     val music: List<com.primeraapp.vaistudio.core.MusicTrack?> = emptyList(), val musicWhy: List<String> = emptyList(), val musicNote: String? = null,
                     val hook: Boolean = false) : AutoPlan {
        override val summary get() = "Crearía ${windows.size} reel(s) de ~$reelSec s como proyectos nuevos (el video actual no cambia):\n" +
            windows.mapIndexed { i, r ->
                "${i + 1}) ${r.first.formatDuration()}–${(r.last + 1).formatDuration()}" + titles.getOrNull(i)?.let { " · $it" }.orEmpty() +
                    reasons.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { "\n   $it" }.orEmpty() +
                    music.getOrNull(i)?.let { "\n   ♪ ${it.name}" + (if (it.hookMs > 0) " (desde ${it.hookMs.formatDuration()})" else "") + musicWhy.getOrNull(i)?.takeIf { w -> w.isNotBlank() }?.let { w -> " ($w)" }.orEmpty() }.orEmpty()
            }.joinToString("\n") + (musicNote?.let { "\n$it" } ?: "") +
            "\nCada uno lleva los subtítulos de su tramo. No incluye música ni voz en off."
        override val isEmpty get() = windows.isEmpty()
    }
    data class Fillers(override val forTimeline: Timeline, val cuts: List<LongRange>) : AutoPlan {
        override val summary get() = "Quitaría ${cuts.size} muletilla(s) (${"%.1f".format(cuts.sumOf { it.last - it.first + 1 } / 1000.0)} s en total). Solo corta subtítulos que son puro relleno (eh, mmm, este, o sea…); no toca palabras sueltas dentro de una frase."
        override val isEmpty get() = cuts.isEmpty()
    }
    data class Reframe(override val forTimeline: Timeline, val byClip: Map<String, Float>, val byFaces: Int) : AutoPlan {
        override val summary get() = "Centraría la imagen en la persona en ${byClip.size} clip(s) (${byFaces} por cara detectada, ${byClip.size - byFaces} por movimiento). Es una posición fija por clip: si la persona se mueve mucho, no la sigue. Puedes deshacer."
        override val isEmpty get() = byClip.isEmpty()
    }
    data class Volume(override val forTimeline: Timeline, val gainByClip: Map<String, Float>, val measured: Int) : AutoPlan {
        override val summary get() = "Medí la voz de $measured clip(s). Cambiaría el volumen de ${gainByClip.size}: " +
            gainByClip.entries.take(8).joinToString(", ") { (id, g) -> "#${forTimeline.clips.indexOfFirst { it.id == id } + 1} ×${"%.2f".format(g)}" } + (if (gainByClip.size > 8) "…" else "") +
            ". Los clips sin voz clara no se tocan. Puedes deshacer."
        override val isEmpty get() = gainByClip.isEmpty()
    }
    data class Color(override val forTimeline: Timeline, val byClip: Map<String, com.primeraapp.vaistudio.core.ColorAdjust>) : AutoPlan {
        override val summary get() = "Ajustaría el color de ${byClip.size} clip(s) (brillo/contraste suaves)."
        override val isEmpty get() = byClip.isEmpty()
    }
}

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
    val assistantPlan: AssistantPlan? = null,
    val autoPlan: AutoPlan? = null,
    val usageText: String? = null,
    val userTemplates: List<com.primeraapp.vaistudio.core.UserTemplate> = emptyList(),
    val reelPacks: List<com.primeraapp.vaistudio.core.ReelPack> = emptyList(),
    val generated: GeneratedContent? = null,
    val transcribeUrl: String = "",
    val glossary: String = "",
    val transcribeToken: String = "",
    val music: List<com.primeraapp.vaistudio.core.MusicTrack> = emptyList(),
    val verbatim: Boolean = false,                    // transcripción literal (conserva muletillas)
    val batchResults: List<ResultFile> = emptyList(), // reels exportados de una vez
    val teamUsage: String? = null,
    val musicReport: String? = null,                  // resultado de la última importación de canciones (se muestra dentro de «Mi música»)
    val savedTimeline: Timeline? = null,              // lo último que quedó escrito en disco (para el indicador de guardado)
    val savedAtMs: Long? = null,
    val saveError: String? = null,
    val duplicateImports: List<TimelineClip> = emptyList(), // videos que ya estaban en el proyecto: esperan tu decisión
    val exportReview: List<com.primeraapp.vaistudio.core.ReviewIssue>? = null, // avisos antes de exportar
    val reelFit: Float = 0.5f,                        // reels: cuánto del cuadro se ve (0 = llena la pantalla recortando, 1 = todo el cuadro)
    val reelMarkMs: Long? = null,                     // reels manuales: inicio marcado
    val reelRanges: List<LongRange> = emptyList(),    // reels manuales: tramos elegidos por la persona
) {
    /**
     * Estado de un proyecto nuevo: se vacía todo lo del proyecto, pero se CONSERVAN los ajustes de la app (dirección y código del servicio,
     * diccionario, música, plantillas, formato, etc.). Antes se perdían y había que escribir el código en cada proyecto nuevo.
     */
    fun forNewProject() = EditorState(
        projects = projects, preset = preset, dpPerSecond = dpPerSecond, userTemplates = userTemplates, reelPacks = reelPacks,
        transcribeUrl = transcribeUrl, transcribeToken = transcribeToken, glossary = glossary, music = music, verbatim = verbatim, reelFit = reelFit,
    )

    /** Hay cambios que todavía no se escribieron en disco. */
    val unsaved get() = projectId != null && savedTimeline != timeline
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
    // Los almacenes van ANTES de cualquier bloque init: un init que los usara antes de crearlos daba NullPointerException al abrir la app.
    private val musicStore by lazy { com.primeraapp.vaistudio.projects.MusicLibraryStore(File(app.filesDir, "musica")) }
    private val transcribeCache by lazy { com.primeraapp.vaistudio.projects.TranscribeCache(File(app.filesDir, "transcripcion_en_curso.json")) }
    private val reelPackStore by lazy { com.primeraapp.vaistudio.projects.ReelPackStore(File(app.filesDir, "paquetes_reel.json")) }
    private val templateStore by lazy { com.primeraapp.vaistudio.projects.TemplateStore(File(app.filesDir, "plantillas.json")) }

    init {
        _state.update { it.copy(transcribeUrl = prefs.getString("tUrl", "") ?: "", transcribeToken = prefs.getString("tToken", "") ?: "", glossary = prefs.getString("glossary", "") ?: "") }
    }

    init { loadUserTemplates(); loadReelPacks(); loadMusic() }

    init {
        // Mientras haya una tarea larga, servicio en primer plano (no se congela con otra app/pantalla bloqueada).
        viewModelScope.launch {
            _state.map { st -> st.busy?.let { Busy(it.label, if (it.progress < 0f) -1f else Math.round(it.progress * 20) / 20f) } }
                .distinctUntilChanged().collect { TaskService.sync(app, it) }
        }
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
                    if (id != null) {
                        val err = withContext(Dispatchers.IO) {
                            runCatching { store.save(id, _state.value.projectName.ifBlank { "Proyecto" }, t, preset) }.exceptionOrNull()
                        }
                        _state.update { if (it.projectId != id) it else if (err == null) it.copy(savedTimeline = t, savedAtMs = System.currentTimeMillis(), saveError = null) else it.copy(saveError = err.message ?: "error al guardar") }
                    }
                    refreshProjects()
                }
        }
    }

    /** Escribe ya lo pendiente (se llama al salir de la app, para no perder lo de los últimos instantes). */
    fun saveNow() {
        val s = _state.value
        val id = s.projectId ?: return
        if (!s.unsaved) return
        runCatching { store.save(id, s.projectName.ifBlank { "Proyecto" }, s.timeline, s.preset.label) }
            .onSuccess { _state.update { st -> if (st.projectId == id) st.copy(savedTimeline = s.timeline, savedAtMs = System.currentTimeMillis(), saveError = null) else st } }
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
        _state.update { it.forNewProject() }
    }

    fun openProject(id: String) {
        val p = store.load(id) ?: run { _state.update { it.copy(message = "No pude abrir ese proyecto.") }; return }
        _state.update {
            it.copy(
                history = History(p.timeline), selectedClipId = p.timeline.clips.firstOrNull()?.id, playheadMs = 0,
                seekNonce = it.seekNonce + 1, projectId = id, projectName = p.meta.name, result = null,
                preset = (ExportPreset.all.firstOrNull { x -> x.label == p.presetKey } ?: it.preset).let { pr -> if (isReelName(p.meta.name)) reelPresetFor(pr) else pr },
                savedTimeline = p.timeline, savedAtMs = p.meta.updatedAt, saveError = null,
                message = if (p.fromBackup) "El archivo del proyecto estaba dañado: abrí la copia de seguridad (puede faltar lo último que hiciste)." else it.message,
            )
        }
    }

    /** Marca un proyecto ("review", "ready", "discarded" o "" para quitarla). */
    fun setProjectStatus(id: String, status: String) {
        viewModelScope.launch { withContext(Dispatchers.IO) { store.setStatus(id, status) }; refreshProjects() }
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
        return (listOfNotNull(audioOverride?.uri) + tracks.map { it.uri } + images.map { it.uri }).mapNotNull {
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
                        val st = _state.value
                        val repeated = TimelineOps.hasSource(st.timeline, a.uri, a.displayName, a.durationMs) ||
                            st.duplicateImports.any { it.uri == a.uri || (it.name == a.displayName && it.sourceDurationMs == a.durationMs) }
                        if (repeated) _state.update { it.copy(duplicateImports = it.duplicateImports + clip) }
                        else {
                            edit("Agregar video") { TimelineOps.add(it, clip) }
                            _state.update { s -> if (s.selectedClipId == null) s.copy(selectedClipId = clip.id) else s }
                        }
                    }
                    .onFailure { e -> _state.update { it.copy(message = e.message ?: "No se pudo importar el video") } }
            }
            _state.update { it.copy(importing = false) }
        }
    }

    /** Respuesta al aviso de video repetido: agregarlo otra vez o descartarlo. */
    fun resolveDuplicateImports(add: Boolean) {
        val pending = _state.value.duplicateImports
        _state.update { it.copy(duplicateImports = emptyList()) }
        if (add) pending.forEach { c -> edit("Agregar video repetido") { TimelineOps.add(it, c) } }
        else showMessage("No agregué ${pending.size} video(s) que ya estaban en el proyecto.")
    }

    // ---------- Edición ----------
    private fun edit(label: String = "", f: (Timeline) -> Timeline) = _state.update { s ->
        val old = s.history.present
        var new = f(old)
        // los subtítulos siguen a lo que se dice cuando se corta, borra, mueve, recorta o cambia la velocidad
        if (old.subtitles.isNotEmpty() && new.subtitles == old.subtitles && SubtitleRetime.clipsChanged(old, new))
            new = new.copy(subtitles = SubtitleRetime.retime(old, new))
        val h = s.history.push(new, label)
        s.copy(history = h, result = if (h === s.history) s.result else null)
    }

    private fun withSelected(label: String = "", f: (Timeline, String) -> Timeline) {
        val id = _state.value.selectedClipId ?: return
        edit(label) { f(it, id) }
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

    fun split() { val p = _state.value.playheadMs; edit("Dividir") { TimelineOps.splitAt(it, p) } }
    fun duplicate() = withSelected("Duplicar clip") { t, id -> TimelineOps.duplicate(t, id) }
    fun remove() {
        val s = _state.value
        val id = s.selectedClipId ?: return
        val idx = s.timeline.clips.indexOfFirst { it.id == id }
        edit("Eliminar clip") { TimelineOps.remove(it, id) }
        _state.update { st ->
            val c = st.timeline.clips
            st.copy(selectedClipId = c.getOrNull(idx.coerceAtMost(c.lastIndex))?.id,
                playheadMs = st.playheadMs.coerceAtMost(st.timeline.totalMs), seekNonce = st.seekNonce + 1)
        }
    }
    /** Mueve un clip concreto una posición (-1 antes, +1 después) y lo deja seleccionado. */
    fun moveClip(id: String, delta: Int) {
        val i = _state.value.timeline.clips.indexOfFirst { it.id == id }
        if (i < 0) return
        edit("Mover clip") { TimelineOps.move(it, id, i + delta) }
        select(id)
    }

    /** Dónde cae un clip en la línea de tiempo (ms), como rango [inicio, fin). */
    private fun clipWindow(id: String): LongRange? {
        var acc = 0L
        for (c in _state.value.timeline.clips) { if (c.id == id) return acc..(acc + c.durationMs - 1); acc += c.durationMs }
        return null
    }

    /** Crea un proyecto de reel (vertical, con sus subtítulos) con solo este clip. No cambia el video actual. */
    fun clipToReelProject(id: String) {
        val s = _state.value; val c = s.timeline.clips.firstOrNull { it.id == id } ?: return; val w = clipWindow(id) ?: return
        val n = s.projects.count { it.name.startsWith("Reel ") } + 1
        createReelProjects(AutoPlan.Reels(s.timeline, listOf(w), (c.durationMs / 1000).toInt(), titles = listOf(c.name.substringBeforeLast('.'))), n)
    }

    /** Exporta de una vez este clip como reel vertical (MP4), sin crear proyecto. */
    fun exportClipAsReel(id: String) {
        if (_state.value.busy != null) return
        val s = _state.value; val c = s.timeline.clips.firstOrNull { it.id == id } ?: return; val w = clipWindow(id) ?: return
        val preset = reelPresetFor(s.preset)
        val need = preset.estimateBytes(c.durationMs)
        if (freeBytes() < need * 2) { _state.update { it.copy(message = "Poco espacio: necesito ~${need * 2 / 1_048_576} MB libres y hay ${freeBytes() / 1_048_576} MB.") }; return }
        runTask {
            val dst = presetAspect(preset)
            var tl = TimelineOps.reel(s.timeline, w.first, w.last + 1).let { x -> TimelineOps.setFitAll(x, s.reelFit) }
            if (c.rotation % 180 == 0) {
                _state.update { it.copy(busy = Busy("Buscando a la persona para centrarla…")) }
                val r = withContext(Dispatchers.IO) { runCatching { FaceFramer.analyze(app, Uri.parse(c.uri), c.startMs, c.endMs) }.getOrNull() }
                if (r != null && r.aspect > dst * 1.05f && kotlin.math.abs(r.x) > 0.05f) tl = tl.clips.fold(tl) { t, cl -> if (cl.reframeX == 0f) TimelineOps.setReframe(t, cl.id, r.x) else t }
            }
            val (f, _) = exportWithRetries(tl, preset, outFile("reel_clip_${System.currentTimeMillis()}.mp4"), "")
            _state.update { it.copy(result = ResultFile(f, "video/mp4", "Reel exportado (${fmtMs(tl.totalMs)})")) }
        }
    }

    fun moveSelected(delta: Int) {
        val s = _state.value
        val id = s.selectedClipId ?: return
        val i = s.timeline.clips.indexOfFirst { it.id == id }
        if (i >= 0) edit("Mover clip") { TimelineOps.move(it, id, i + delta) }
    }
    /** Soltar un clip tras arrastrarlo [deltaMs] en la línea de tiempo: lo coloca donde cae y lo deja seleccionado. */
    fun dropClip(id: String, deltaMs: Long) {
        val t = _state.value.timeline
        val from = t.clips.indexOfFirst { it.id == id }
        if (from < 0) return
        val to = TimelineOps.indexForDrop(t, id, deltaMs)
        if (to != from) edit("Reordenar clip") { TimelineOps.move(it, id, to) }
        _state.update { s -> s.copy(selectedClipId = id, playheadMs = s.timeline.startOf(s.timeline.clips.indexOfFirst { it.id == id }.coerceAtLeast(0)), seekNonce = s.seekNonce + 1) }
    }

    /** «Ver todo»: ajusta el zoom para que quepa el video entero y centra el cabezal. */
    fun fitAll(widthDp: Float) = _state.update { s ->
        val total = s.timeline.totalMs
        s.copy(dpPerSecond = ViewMath.fitDp(widthDp, total), playheadMs = total / 2, seekNonce = s.seekNonce + 1)
    }

    /** Vuelve (o avanza) a un punto del historial; [offset] viene de [com.primeraapp.vaistudio.core.HistoryEntry]. */
    fun jumpHistory(offset: Int) = _state.update { s ->
        val h = s.history.jump(offset)
        val t = h.present
        s.copy(history = h, seekNonce = s.seekNonce + 1, result = null,
            selectedClipId = if (t.clips.any { it.id == s.selectedClipId }) s.selectedClipId else t.clips.firstOrNull()?.id,
            playheadMs = s.playheadMs.coerceAtMost(t.totalMs))
    }

    fun setSpeed(v: Float) = withSelected("Velocidad") { t, id -> TimelineOps.setSpeed(t, id, v) }
    fun setSpeedAll(v: Float) = edit("Velocidad a todos") { TimelineOps.setSpeedAll(it, v) }
    fun setVolume(v: Float) = withSelected("Volumen") { t, id -> TimelineOps.setVolume(t, id, v) }
    fun toggleMute() { val c = _state.value.selected ?: return; withSelected("Silenciar / sonido") { t, id -> TimelineOps.setMuted(t, id, !c.muted) } }
    fun trim(startMs: Long, endMs: Long) = withSelected("Recortar") { t, id -> TimelineOps.trim(t, id, startMs, endMs) }
    fun undo() = _state.update { it.copy(history = it.history.undo(), seekNonce = it.seekNonce + 1) }
    fun redo() = _state.update { it.copy(history = it.history.redo(), seekNonce = it.seekNonce + 1) }
    fun setZoom(dp: Float) = _state.update { it.copy(dpPerSecond = dp) }
    fun setPreset(p: ExportPreset) = _state.update { it.copy(preset = p) }
    fun showMessage(m: String) = _state.update { it.copy(message = m) }
    fun dismissMessage() = _state.update { it.copy(message = null) }
    fun setOverrideVolume(v: Float) = edit("Volumen del audio") { TimelineOps.setOverrideVolume(it, v) }
    fun removeOverride() = edit("Quitar audio") { TimelineOps.setAudioOverride(it, null) }

    // ---------- Tareas largas ----------
    fun cancelTask() {
        exporter?.cancel()
        job?.cancel()
    }

    private fun outFile(name: String) = File(app.cacheDir, name)

    private fun freeBytes() = app.cacheDir.usableSpace

    /** Extrae el audio del timeline (con velocidad/volumen aplicados) como M4A. */
    private suspend fun extractM4a(t: Timeline = _state.value.timeline, label: String = "Extrayendo audio…", forUpload: Boolean = false): File {
        val out = outFile("audio_${System.currentTimeMillis()}.m4a")
        val ex = TimelineExporter(app).also { exporter = it }
        return runExporter(ex, label) { cb -> ex.exportAudio(t, out, cb, forSpeechUpload = forUpload) }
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
            val t0 = System.currentTimeMillis(); var outcome = "OK"
            try { f() }
            catch (e: CancellationException) { outcome = "cancelado"; _state.update { it.copy(message = "Cancelado.") } }
            catch (e: AudioCleaner.Cancelled) { outcome = "cancelado"; _state.update { it.copy(message = "Cancelado.") } }
            catch (e: Throwable) { outcome = "ERROR: ${e.message ?: e.javaClass.simpleName}"; _state.update { it.copy(message = e.message ?: "Algo salió mal.") } }
            finally {
                val label = _state.value.busy?.label ?: "tarea"
                val elapsed = System.currentTimeMillis() - t0
                Diag.record(app, label, elapsed, outcome)
                if (elapsed > 10_000 && outcome != "cancelado") TaskService.notifyDone(app, outcome == "OK", _state.value.message?.takeIf { it.isNotBlank() } ?: _state.value.result?.label ?: label)   // solo avisa si la app no está a la vista
                _state.update { it.copy(busy = null) }; exporter = null
            }
        }
    }

    private fun requireClips(): Boolean {
        if (_state.value.timeline.clips.isEmpty()) { _state.update { it.copy(message = "Primero importa un video.") }; return false }
        return true
    }

    /**
     * Exporta una línea de tiempo. Los videos largos (> 6 min con varios clips) se exportan por partes que se guardan en el teléfono y se unen al final:
     * si algo falla, las partes ya hechas se conservan y al volver a exportar se continúa desde la primera pendiente.
     */
    private suspend fun exportWithRetries(tl: Timeline, preset: ExportPreset, out: File, prefix: String): Pair<File, Int> {
        val duck = if (tl.duckMusic && tl.tracks.any { it.kind == TrackKind.MUSIC }) duckEnvelope(tl) else null
        val parts = com.primeraapp.vaistudio.core.ExportParts.split(tl)
        if (parts.size < 2) return exportSingle(tl, preset, out, prefix, duck)

        val key = java.security.MessageDigest.getInstance("SHA-256")
            .digest((com.primeraapp.vaistudio.projects.TimelineJson.toJson(tl).toString() + "|" + preset.label + "|" + (duck?.size ?: -1)).toByteArray())
            .joinToString("") { "%02x".format(it) }.take(24)
        val root = File(app.cacheDir, "export_parts")
        val dir = File(root, key).apply { mkdirs() }
        root.listFiles()?.filter { it.isDirectory && it.name != key }?.forEach { it.deleteRecursively() }   // restos de otros videos: ya no se pueden reanudar
        var lite = 0; var reused = 0
        val files = ArrayList<File>()
        for ((i, p) in parts.withIndex()) {
            val file = File(dir, "parte_$i.mp4"); val ok = File(dir, "parte_$i.ok")
            files += file
            if (file.exists() && ok.exists()) { reused++; continue }
            try {
                val (_, l) = exportSingle(p.timeline, preset, file, prefix + "Parte ${i + 1} de ${parts.size}: ", com.primeraapp.vaistudio.core.ExportParts.duckFor(duck, p))
                lite = maxOf(lite, l)
                ok.writeText("1")
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                val saved = parts.indices.count { File(dir, "parte_$it.ok").exists() }
                throw IllegalStateException("${e.message ?: "falló"} — Guardé el avance ($saved de ${parts.size} partes): al volver a exportar continúa desde ahí.", e)
            }
        }
        _state.update { it.copy(busy = Busy("Uniendo las ${parts.size} partes…", 0f)) }
        val offsets = parts.map { it.fromMs * 1000 }
        try {
            withContext(Dispatchers.IO) {
                com.primeraapp.vaistudio.video.Mp4Joiner.join(files, offsets, out, { !isActive }) { pr -> _state.update { s -> s.copy(busy = s.busy?.copy(progress = pr)) } }
            }
        } catch (e: CancellationException) { out.delete(); throw e
        } catch (e: Exception) {
            out.delete()
            throw IllegalStateException("No pude unir las partes (${e.message ?: e.javaClass.simpleName}). Las ${parts.size} partes siguen guardadas: vuelve a exportar para intentar unirlas de nuevo.", e)
        }
        dir.deleteRecursively()
        if (reused > 0) _state.update { it.copy(message = "Retomé $reused de ${parts.size} partes que ya estaban exportadas.") }
        return out to lite
    }

    /** Una exportación completa de [tl]. Si el procesamiento de imagen falla, reintenta con menos adornos y devuelve el nivel usado (0 = completo). */
    private suspend fun exportSingle(tl: Timeline, preset: ExportPreset, out: File, prefix: String, duck: FloatArray?): Pair<File, Int> {
        val ex = TimelineExporter(app).also { exporter = it }
        var lite = 0
        while (true) {
            try {
                val f = runExporter(ex, prefix + if (lite == 0) "Exportando video…" else "Reintentando en modo simple…") { cb -> ex.exportVideo(tl, preset, out, cb, duck, lite) }
                return f to lite
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (e.message?.contains("FRAME_PROCESSING") != true || lite >= 3) throw e
                CrashLog.append(app, "Exportación falló (nivel $lite): ${e.message}")
                lite++
            }
        }
    }

    /** Exporta de una vez todos los proyectos cuyo nombre empieza con "Reel " (los que crea "Crear reels"). */
    fun exportAllReels() {
        val reels = _state.value.projects.filter { it.name.startsWith("Reel ") }
        if (reels.isEmpty()) { showMessage("No hay proyectos de reels. Créalos en IA → Edición automática."); return }
        runTask {
            _state.update { it.copy(batchResults = emptyList(), result = null) }
            val done = mutableListOf<ResultFile>(); val failed = mutableListOf<String>()
            for ((i, meta) in reels.withIndex()) {
                val p = withContext(Dispatchers.IO) { store.load(meta.id) }
                if (p == null || p.timeline.clips.isEmpty()) { failed += "${meta.name}: no se pudo abrir"; continue }
                val need = ExportPreset.all.firstOrNull { it.label == p.presetKey }?.let { it.estimateBytes(p.timeline.totalMs) } ?: 0L
                if (need > 0 && freeBytes() < need * 2) { failed += "${meta.name}: poco espacio"; break }
                val preset = reelPresetFor(ExportPreset.all.firstOrNull { it.label == p.presetKey } ?: ExportPreset.Vertical1080)
                try {
                    val (f, lite) = exportWithRetries(p.timeline, preset, outFile("reel_${i + 1}_${System.currentTimeMillis()}.mp4"), "Reel ${i + 1} de ${reels.size}: ")
                    done += ResultFile(f, "video/mp4", meta.name + if (lite > 0) " (modo simple)" else "")
                    _state.update { it.copy(batchResults = done.toList()) }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { failed += "${meta.name}: ${e.message}"; CrashLog.append(app, "Reel ${meta.name} falló: ${e.message}") }
            }
            _state.update { it.copy(batchResults = done, message = "Exporté ${done.size} de ${reels.size} reel(s)." + if (failed.isNotEmpty()) " Fallaron: " + failed.joinToString("; ") else " Guárdalos o compártelos abajo.") }
        }
    }

    /** Cierra el aviso de revisión; con [export] = true exporta de todos modos. */
    fun resolveExportReview(export: Boolean) {
        _state.update { it.copy(exportReview = null) }
        if (export) exportVideo(reviewed = true)
    }

    fun exportVideo(reviewed: Boolean = false) {
        if (!requireClips()) return
        if (!reviewed) {
            val issues = com.primeraapp.vaistudio.core.ExportCheck.review(_state.value.timeline)
            if (com.primeraapp.vaistudio.core.ExportCheck.hasWarnings(issues)) { _state.update { it.copy(exportReview = issues) }; return }
        }
        val s = _state.value
        val need = s.preset.estimateBytes(s.timeline.totalMs)
        if (freeBytes() < need * 2) {
            _state.update { it.copy(message = "Poco espacio: necesito ~${need * 2 / 1_048_576} MB libres y hay ${freeBytes() / 1_048_576} MB.") }
            return
        }
        runTask {
            val (f, lite) = exportWithRetries(s.timeline, s.preset, outFile("video_${System.currentTimeMillis()}.mp4"), "")
            if (lite > 0) _state.update { it.copy(message = when (lite) {
                1 -> "La exportación falló con el estilo completo de subtítulos, así que exporté con el método simple de subtítulos (rectángulo, sin sombra, sin letra especial)."
                2 -> "Exporté SIN subtítulos ni textos en pantalla: el teléfono falló al dibujarlos."
                else -> "Exporté en modo básico: sin subtítulos, color, zoom, giro ni estabilización. El teléfono falló al procesar esos efectos."
            }) }
            // Verificación: la duración real del archivo contra la de la línea de tiempo (un video "cortado" se avisa con números)
            val real = withContext(Dispatchers.IO) {
                try {
                    val r = android.media.MediaMetadataRetriever()
                    try { r.setDataSource(f.absolutePath); r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() } finally { r.release() }
                } catch (e: Exception) { null }
            }
            val expected = s.timeline.totalMs
            val title = if (real != null && kotlin.math.abs(real - expected) > maxOf(2_000L, expected / 50))
                "Video exportado, pero dura ${fmtMs(real)} y la línea de tiempo tenía ${fmtMs(expected)}. Avísame con esos números."
            else "Video exportado (${fmtMs(real ?: expected)})"
            _state.update { it.copy(result = ResultFile(f, "video/mp4", title)) }
        }
    }

    private fun fmtMs(ms: Long): String { val t = ms / 1000; return "%d:%02d".format(t / 60, t % 60) }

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
            edit("Limpiar audio") { TimelineOps.setAudioOverride(it, AudioOverride(Uri.fromFile(out).toString(), "Audio limpio", report.durationMs)) }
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
            edit("Audio externo") { TimelineOps.setAudioOverride(it, AudioOverride(Uri.fromFile(file).toString(), name, dur)) }
            val diff = (dur - total) / 1000.0
            _state.update {
                it.copy(message = if (kotlin.math.abs(diff) > 1.0)
                    "Ojo: el audio dura ${"%.1f".format(kotlin.math.abs(diff))} s ${if (diff > 0) "más" else "menos"} que el video. Debe ser el audio extraído de este mismo video para que quede sincronizado."
                else "Audio aplicado.")
            }
        }
    }

    // ---------- Texto ----------
    fun addText(o: TextOverlay) = edit("Agregar texto") { TimelineOps.addText(it, o) }
    fun updateText(o: TextOverlay) = edit("Editar texto") { TimelineOps.updateText(it, o) }
    fun removeText(id: String) = edit("Quitar texto") { TimelineOps.removeText(it, id) }

    // ---------- Pistas de audio ----------
    fun removeTrack(id: String) = edit("Quitar música o voz") { TimelineOps.removeTrack(it, id) }
    fun setTrackVolume(id: String, v: Float) = edit("Volumen de música o voz") { TimelineOps.setTrackVolume(it, id, v) }
    fun setTrackStart(id: String, ms: Long) = edit("Mover música o voz") { TimelineOps.setTrackStart(it, id, ms) }

    fun addMusic(uri: Uri, name: String) {
        runTask {
            _state.update { it.copy(busy = Busy("Importando música…")) }
            val file = withContext(Dispatchers.IO) { Files.copyToApp(app, uri, name.replace('/', '_')) }
            val dur = withContext(Dispatchers.IO) { durationOf(file) }
            if (dur == null) { file.delete(); error("No pude leer ese archivo de audio.") }
            ensureProject()
            edit("Agregar música") { TimelineOps.addTrack(it, AudioTrack(kind = TrackKind.MUSIC, uri = Uri.fromFile(file).toString(), name = name, durationMs = dur, volume = 0.4f)) }
        }
    }

    private fun durationOf(file: File): Long? {
        val r = MediaMetadataRetriever()
        val viaRetriever = try {
            r.setDataSource(file.absolutePath)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (e: Exception) { null } finally { r.release() }
        if (viaRetriever != null && viaRetriever > 0) return viaRetriever
        // algunos formatos (ogg, opus, flac…) no los lee el primero: se prueba con el extractor del sistema
        val ex = android.media.MediaExtractor()
        return try {
            ex.setDataSource(file.absolutePath)
            (0 until ex.trackCount).map { ex.getTrackFormat(it) }
                .firstOrNull { (it.getString(android.media.MediaFormat.KEY_MIME) ?: "").startsWith("audio/") && it.containsKey(android.media.MediaFormat.KEY_DURATION) }
                ?.let { it.getLong(android.media.MediaFormat.KEY_DURATION) / 1000 }
        } catch (e: Exception) { null } finally { ex.release() }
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
        edit("Voz en off") { TimelineOps.addTrack(it, AudioTrack(kind = TrackKind.VOICE, uri = Uri.fromFile(f).toString(), name = "Voz en off", durationMs = dur, startMs = recordStartMs)) }
    }

    override fun onCleared() {
        runCatching { recorder?.stop() }; recorder?.release()
        TaskService.sync(app, null)
        super.onCleared()
    }

    // ---------- IA: silencios ----------
    fun analyzeSilence(sensitivity: Float, minSilenceMs: Long) {
        if (!requireClips()) return
        val t = _state.value.timeline
        runTask {
            _state.update { it.copy(busy = Busy("Analizando silencios…"), silencePlan = null) }
            val plan = computeSilencePlan(t, sensitivity, minSilenceMs)
            _state.update { it.copy(silencePlan = plan) }
        }
    }

    /** Analiza el audio de cada clip y arma el plan de cortes. Debe llamarse dentro de [runTask]. */
    private suspend fun computeSilencePlan(t: Timeline, sensitivity: Float, minSilenceMs: Long): SilencePlan {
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
            val r = SilenceDetector.analyze(lv, SilenceAnalyzer.WINDOW_MS, params, reference = levelsByUri[c.uri] ?: lv)   // umbral medido en TODO el archivo, no en el trozo
            if (!r.reliable) { unreliable++; continue }
            if (r.cuts.isEmpty()) continue
            keepBy[c.id] = r.keep.map { (c.startMs + it.first)..(c.startMs + it.last) }
            cuts += r.cuts.size
            removed += (r.removedMs / c.speed).toLong()
        }
        return SilencePlan(t, keepBy, cuts, removed, unreliable)
    }

    private fun applyKeepRanges(plan: SilencePlan) =
        edit("Quitar silencios") { t0 -> plan.keepByClip.entries.fold(t0) { t, (id, keep) -> TimelineOps.keepRanges(t, id, keep) } }

    fun applySilencePlan() {
        val plan = _state.value.silencePlan ?: return
        if (_state.value.timeline != plan.forTimeline) {
            _state.update { it.copy(silencePlan = null, message = "Cambiaste el video después de analizar. Analiza de nuevo.") }
            return
        }
        applyKeepRanges(plan)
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
        runTask {
            val cues = Glossary.applyAll(transcribeToCues(lang), Glossary.parse(_state.value.glossary))
            edit("Subtítulos") { t -> TimelineOps.setSubtitles(t, cues).let { r -> if (t.subtitleStyle.isLegacyDefault) r.copy(subtitleStyle = SubtitleStyle()) else r } }
            _state.update { it.copy(message = "${cues.size} subtítulos generados. Revísalos: la transcripción automática puede equivocarse.") }
        }
    }

    /** Parte los subtítulos largos en bloques de máximo 2 líneas (~44 letras) repartiendo su tiempo. */
    fun shortenSubtitles() {
        edit("Acortar subtítulos") { t -> TimelineOps.setSubtitles(t, t.subtitles.flatMap { c ->
            if (c.endMs - c.startMs > 5_000 || c.text.length > 44) SubtitleSplitter.split(c.text, c.startMs, c.endMs, maxChars = 22) else listOf(c)
        }) }
        showMessage("Subtítulos acortados a 2 líneas como máximo.")
    }

    fun setGlossary(text: String) { prefs.edit().putString("glossary", text).apply(); _state.update { it.copy(glossary = text) } }
    fun applyGlossary() {
        val rules = Glossary.parse(_state.value.glossary)
        if (rules.isEmpty()) { showMessage("Escribe reglas del tipo «mal=bien», una por línea."); return }
        edit("Glosario") { t -> t.copy(subtitles = Glossary.applyAll(t.subtitles, rules)) }
        showMessage("Diccionario aplicado a los subtítulos.")
    }

    /** Silencios + subtítulos + estilo podcast, en un solo paso. El audio se envía a internet: la pantalla pide consentimiento antes. */
    fun podcastOneStep(lang: String) {
        if (!requireClips()) return
        runTask {
            val before = _state.value.timeline.totalMs
            _state.update { it.copy(busy = Busy("Analizando silencios…"), silencePlan = null) }
            val plan = computeSilencePlan(_state.value.timeline, 0.5f, 600)
            if (plan.cuts > 0) applyKeepRanges(plan)
            val cues = Glossary.applyAll(transcribeToCues(lang), Glossary.parse(_state.value.glossary))
            edit("Subtítulos estilo podcast") { t -> TimelineOps.setSubtitleStyle(TimelineOps.setSubtitles(t, cues), t.subtitleStyle.copy(font = "podcast", shape = SubtitleShape.ROUNDED, textColor = 0xFFFFFFFF, bgColor = 0xB3000000, sizePx = podcastSlots().subtitleSize, yFraction = podcastSlots().subtitleY)) }
            _state.update { it.copy(seekNonce = it.seekNonce + 1, playheadMs = it.playheadMs.coerceAtMost(it.timeline.totalMs),
                message = "Listo: quité ${"%.1f".format((before - it.timeline.totalMs) / 1000.0)} s de pausas y generé ${cues.size} subtítulos. Revísalos antes de exportar.") }
        }
    }

    /** Copia la canción de la biblioteca a la carpeta de audio del proyecto (nombre estable: varios proyectos comparten el archivo). */
    private suspend fun stageMusic(m: com.primeraapp.vaistudio.core.MusicTrack): String? = withContext(Dispatchers.IO) {
        val src = musicStore.file(m)
        if (!src.exists()) return@withContext null
        val dst = File(Files.audioDir(app), "lib_${m.id.take(8)}_${m.fileName}")
        if (!dst.exists()) src.copyTo(dst)
        Uri.fromFile(dst).toString()
    }

    /**
     * Elige la música de intro y de salida de un podcast. [mode]: "ai" (la IA lee cómo empieza y cómo termina el episodio),
     * "order" (las dos primeras canciones de tu biblioteca) o "none". Si la IA falla o faltan subtítulos, cae a "order" y lo dice.
     */
    /**
     * Canciones de la biblioteca con su perfil de audio (energía, ritmo, volumen medio). Las que aún no lo tienen
     * (subidas antes de esta función) se analizan una sola vez en el teléfono y se guardan; el audio nunca sale del teléfono.
     */
    private suspend fun libraryWithProfiles(): List<MusicTrack> {
        val all = withContext(Dispatchers.IO) { musicStore.list() }
        val missing = all.count { it.needsAnalysis }
        if (missing == 0) return all
        var n = 0
        try {
            withContext(Dispatchers.IO) {
                for (m in all) {
                    if (!m.needsAnalysis) continue
                    this.ensureActive()
                    _state.update { it.copy(busy = Busy("Escuchando tus canciones (solo esta vez; queda guardado) (${++n} de $missing)…", (n - 1f) / missing)) }
                    // Cada canción se guarda apenas se escucha: si cancelas o se corta, lo hecho no se pierde ni se repite.
                    val p = runCatching {
                        val lv = SilenceAnalyzer.levels(app, Uri.fromFile(musicStore.file(m)), { false })
                        com.primeraapp.vaistudio.core.MusicFeatures.analyze(lv, SilenceAnalyzer.WINDOW_MS)
                    }.getOrNull()
                    if (p != null && p.energy >= 0f) musicStore.setProfile(m.id, p, com.primeraapp.vaistudio.core.MusicFeatures.suggestMoods(p))
                    else musicStore.setProfile(m.id, com.primeraapp.vaistudio.core.MusicProfile(-2f, 0, 0f), emptyList())   // no analizable: no insistir
                }
            }
        } finally {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { _state.update { it.copy(music = musicStore.list()) } }
        }
        return musicStore.list()
    }

    private suspend fun pickPodcastMusic(mode: String, t: Timeline): Triple<Pair<MusicTrack?, MusicTrack?>, List<String>, String?> {
        val none = Triple(null to null, emptyList<String>(), null as String?)
        if (mode == "none") return none
        val lib = libraryWithProfiles()
        if (lib.isEmpty()) return Triple(null to null, emptyList(), "Tu biblioteca de música está vacía: el podcast queda sin intro ni salida musical. Sube canciones en IA → Mi música.")
        val order = com.primeraapp.vaistudio.core.MusicPicker.inOrder(lib, listOf(PodcastMusic.INTRO_MS, PodcastMusic.OUTRO_MS))
        val byOrder = Triple(order[0] to order[1], emptyList<String>(), null as String?)
        if (mode != "ai") return byOrder
        if (t.subtitles.size < 3) return byOrder.copy(third = "Sin subtítulos no puedo elegir por el tema; usé tu biblioteca en orden.")
        return try {
            val picks = withContext(Dispatchers.IO) {
                client().music(listOf(
                    Triple("Intro del podcast", "Abre el episodio: debe invitar a escuchar y marcar el tono del tema", PodcastMusic.spokenAtStart(t)),
                    Triple("Salida del podcast", "Cierra el episodio: despedida y agradecimiento; más calmada o inspiradora que la intro", PodcastMusic.spokenAtEnd(t)),
                ), lib)
            }
            val by = picks.associateBy { it.reelIndex }
            fun pick(i: Int) = by[i]?.let { p -> lib.firstOrNull { it.id == p.trackId } } ?: order[i]
            Triple(pick(0) to pick(1), listOf(by[0]?.why.orEmpty(), by[1]?.why.orEmpty()), if (picks.size < 2) "La IA no eligió las dos; completé con tu biblioteca en orden." else null)
        } catch (e: Exception) {
            byOrder.copy(third = "No pude consultar a la IA para la música (${e.message}); usé tu biblioteca en orden.")
        }
    }

    /** Pone la música de intro y salida en el proyecto actual. Devuelve el texto que se le cuenta al usuario. */
    private suspend fun addPodcastMusic(mode: String): String {
        val t = _state.value.timeline
        if (t.totalMs < PodcastMusic.MIN_TOTAL_MS) return "El video dura menos de 45 s: no agregué intro ni salida musical."
        _state.update { it.copy(busy = Busy("Eligiendo música de intro y salida…")) }
        val (picks, why, note) = pickPodcastMusic(mode, t)
        val (intro, outro) = picks
        if (intro == null && outro == null) return note ?: "Sin música, como pediste."
        val iu = intro?.let { stageMusic(it) }; val ou = outro?.let { stageMusic(it) }
        if (iu == null && ou == null) return "No encontré los archivos de esas canciones en tu biblioteca. Vuelve a subirlas en IA → Mi música."
        edit("Música de intro y salida") { PodcastMusic.apply(it, intro?.let { m -> iu?.let { u -> m to u } }, outro?.let { m -> ou?.let { u -> m to u } }) }
        fun why(i: Int) = why.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        return "Música: intro «${intro?.name ?: "-"}»${why(0)}, salida «${outro?.name ?: "-"}»${why(1)}." + (note?.let { " $it" } ?: "")
    }

    /** Podcast largo, todo en uno: quita pausas (y muletillas si se pide), subtítulos estilo podcast, y música de intro y salida de tu biblioteca. */
    fun podcastFull(lang: String, musicMode: String, removeFillers: Boolean) {
        if (!requireClips()) return
        runTask {
            val before = _state.value.timeline.totalMs
            _state.update { it.copy(busy = Busy("Analizando silencios…"), silencePlan = null) }
            val plan = computeSilencePlan(_state.value.timeline, 0.5f, 600)
            if (plan.cuts > 0) applyKeepRanges(plan)
            // Si el video no cambió por el corte de silencios y ya tiene subtítulos que cubren todo, no se vuelve a extraer ni a transcribir.
            // Con "Quitar muletillas" sí se transcribe de nuevo: los subtítulos normales casi nunca conservan las muletillas.
            val reuse = plan.cuts == 0 && !removeFillers && SubtitleReuse.covers(_state.value.timeline)
            val prevVerbatim = _state.value.verbatim
            if (removeFillers) _state.update { it.copy(verbatim = true) }
            val cues = if (reuse) _state.value.timeline.subtitles
                else try { Glossary.applyAll(transcribeToCues(lang), Glossary.parse(_state.value.glossary)) }
                finally { _state.update { it.copy(verbatim = prevVerbatim) } }
            edit("Subtítulos estilo podcast") { t -> TimelineOps.setSubtitleStyle(TimelineOps.setSubtitles(t, cues), t.subtitleStyle.copy(font = "podcast", shape = SubtitleShape.ROUNDED, textColor = 0xFFFFFFFF, bgColor = 0xB3000000, sizePx = podcastSlots().subtitleSize, yFraction = podcastSlots().subtitleY)) }
            var fillerNote = ""
            if (removeFillers) {
                val ranges = Fillers.ranges(_state.value.timeline.subtitles)
                if (ranges.isNotEmpty()) {
                    edit("Quitar muletillas") { TimelineOps.removeTimeRanges(it, ranges) }
                    fillerNote = " Quité ${ranges.size} muletilla(s)."
                } else fillerNote = " No encontré muletillas sueltas (el modelo no siempre las conserva)."
            }
            val music = addPodcastMusic(musicMode)
            _state.update { it.copy(seekNonce = it.seekNonce + 1, playheadMs = it.playheadMs.coerceAtMost(it.timeline.totalMs),
                message = "Listo: de ${fmtMs(before)} quedó en ${fmtMs(it.timeline.totalMs)} (${"%.1f".format((before - it.timeline.totalMs) / 1000.0)} s menos), ${cues.size} subtítulos${if (reuse) " (usé los que ya tenías, sin volver a transcribir)" else ""}.$fillerNote $music Revisa todo y deshaz lo que no te guste desde «Historial».") }
        }
    }

    // ---------- imágenes de apoyo con IA ----------
    /**
     * La IA propone qué ilustrar (solo recibe el TEXTO de los subtítulos) y genera hasta [max] imágenes con Gemini
     * (cada imagen cuesta dinero: ≈ US$0,03–0,07; el servicio tiene además un tope diario). Cada una se guarda apenas llega.
     */
    fun addAiImages(max: Int) {
        if (!requireClips()) return
        val t = _state.value.timeline
        if (t.subtitles.size < 3) { showMessage("Primero genera los subtítulos (hacen falta al menos 3 frases): de ahí sale qué ilustrar."); return }
        val aspect = presetAspect(_state.value.preset)
        runTask {
            val cl = client()
            _state.update { it.copy(busy = Busy("La IA decide qué imágenes poner…")) }
            val plans = retryWhenBusy("Buscando imágenes") { withContext(Dispatchers.IO) { cl.visuals(t.subtitles, max, t.totalMs) } }
            if (plans.isEmpty()) { _state.update { it.copy(message = "La IA no encontró momentos donde una imagen ayude.") }; return@runTask }
            val made = mutableListOf<com.primeraapp.vaistudio.core.ImageOverlay>()
            var lastError: String? = null
            try {
                plans.forEachIndexed { i, p ->
                    _state.update { it.copy(busy = Busy("Creando imagen ${i + 1} de ${plans.size}… (puede tardar unos segundos cada una)", i.toFloat() / plans.size)) }
                    try {
                        val slot = com.primeraapp.vaistudio.core.Visuals.slot(aspect, i)
                        val bytes = retryWhenBusy("Creando imagen ${i + 1}") { withContext(Dispatchers.IO) { cl.image(p.prompt, slot.request) } }
                        val f = File(Files.audioDir(app), "img_${System.currentTimeMillis()}_$i.png")
                        withContext(Dispatchers.IO) { cropToShape(bytes, slot.aspect, f) }
                        made += com.primeraapp.vaistudio.core.Visuals.toOverlay(p, Uri.fromFile(f).toString(), aspect, i)
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e
                    } catch (e: Exception) { lastError = reasonOf(e) }
                }
            } finally {   // lo ya creado (y pagado) no se pierde aunque canceles o falle una
                if (made.isNotEmpty()) withContext(kotlinx.coroutines.NonCancellable) {
                    edit("Imágenes con IA") { tl -> made.fold(tl) { acc, o -> TimelineOps.addImage(acc, o) } }
                }
            }
            _state.update { it.copy(message = when {
                made.isEmpty() -> "No se pudo crear ninguna imagen. ${lastError.orEmpty()}"
                lastError != null -> "Agregué ${made.size} de ${plans.size} imágenes; las demás fallaron: $lastError"
                else -> "Agregué ${made.size} imagen(es) con animación. Puedes quitarlas en IA → Imágenes o deshacer desde «Historial»."
            }) }
        }
    }

    /** Guarda la imagen recortada (al centro) a la forma exacta del recuadro; si no se puede decodificar, guarda los bytes tal cual. */
    private fun cropToShape(bytes: ByteArray, aspect: Float, out: File) {
        val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        if (bmp == null) { out.writeBytes(bytes); return }
        val r = com.primeraapp.vaistudio.core.Visuals.centerCrop(bmp.width, bmp.height, aspect)
        val cut = android.graphics.Bitmap.createBitmap(bmp, r[0], r[1], r[2], r[3])
        out.outputStream().use { cut.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        if (cut !== bmp) cut.recycle(); bmp.recycle()
    }

    fun removeImage(id: String) = edit("Quitar imagen") { TimelineOps.removeImage(it, id) }
    fun removeAllImages() = edit("Quitar imágenes") { t -> t.copy(images = emptyList()) }

    // ---------- textos animados según lo que se dice ----------
    /** Resalta las cifras que se dicen (precios, porcentajes, "10 mil"…). Todo en el teléfono, sin IA. */
    fun addCalloutsFromNumbers(max: Int) {
        if (!requireClips()) return
        val t = _state.value.timeline
        if (t.subtitles.isEmpty()) { showMessage("Primero genera los subtítulos: de ahí salen las cifras."); return }
        val found = com.primeraapp.vaistudio.core.Callouts.fromNumbers(t.subtitles, max)
        if (found.isEmpty()) { showMessage("No encontré cifras (precios, porcentajes, «10 mil»…) en los subtítulos."); return }
        applyCallouts(found, "las cifras")
    }

    /** La IA elige qué ideas resaltar. Solo se envía el TEXTO de los subtítulos. */
    fun addCalloutsAi(max: Int) {
        if (!requireClips()) return
        val t = _state.value.timeline
        if (t.subtitles.size < 3) { showMessage("Primero genera los subtítulos (hacen falta al menos 3 frases)."); return }
        runTask {
            _state.update { it.copy(busy = Busy("La IA busca qué resaltar…")) }
            val cl = client()
            val items = retryWhenBusy("Buscando textos") { withContext(Dispatchers.IO) { cl.callouts(t.subtitles, max, t.totalMs) } }
            if (items.isEmpty()) _state.update { it.copy(message = "La IA no encontró momentos claros para resaltar.") } else applyCallouts(items, "las ideas")
        }
    }

    private fun applyCallouts(items: List<com.primeraapp.vaistudio.core.Callout>, what: String) {
        val overlays = com.primeraapp.vaistudio.core.Callouts.toOverlays(_state.value.timeline, items, presetAspect(_state.value.preset))
        if (overlays.isEmpty()) { showMessage("No hay lugar libre para $what (chocan con otros textos o con el final del video)."); return }
        edit("Textos animados") { tl -> overlays.fold(tl) { acc, o -> TimelineOps.addText(acc, o) } }
        showMessage("Agregué ${overlays.size} texto(s) animado(s). Edítalos o quítalos en «Texto», o deshaz desde «Historial».")
    }

    /** Música con IA para el proyecto abierto (p. ej. un reel): la IA elige UNA canción de tu biblioteca según lo que se dice. Solo se envía el texto de los subtítulos y los datos de tus canciones. */
    fun addAiMusic() {
        if (!requireClips()) return
        val t = _state.value.timeline
        val total = t.totalMs
        runTask {
            _state.update { it.copy(busy = Busy("La IA está eligiendo la música…")) }
            val name = _state.value.projectName.ifBlank { "Video" }
            val (picked, why, note) = pickMusic("ai", t, listOf(0L..(total - 1)), listOf(name), emptyList())
            val m = picked.firstOrNull()
            if (m == null) { _state.update { it.copy(message = note ?: "No encontré música para agregar. Sube canciones en IA → Mi música.") }; return@runTask }
            val src = musicStore.file(m)
            if (!src.exists()) error("No encuentro el archivo de la canción «${m.name}».")
            val dst = File(Files.audioDir(app), "lib_${m.id.take(8)}_${m.fileName}")
            withContext(Dispatchers.IO) { if (!dst.exists()) src.copyTo(dst) }
            val trim = if (m.hookMs > 0 && m.durationMs - m.hookMs >= total) m.hookMs else 0L
            edit("Música con IA") { tl ->
                TimelineOps.addTrack(tl, AudioTrack(kind = TrackKind.MUSIC, uri = Uri.fromFile(dst).toString(), name = m.name, durationMs = m.durationMs - trim,
                    volume = com.primeraapp.vaistudio.core.MusicFeatures.volumeFor(m, 0.25f), trimStartMs = trim)).copy(duckMusic = tl.subtitles.isNotEmpty())
            }
            val reason = why.firstOrNull()?.takeIf { it.isNotBlank() }?.let { " Motivo: $it" }.orEmpty()
            _state.update { it.copy(message = "Agregué «${m.name}».$reason" + (note?.let { n -> " ($n)" } ?: "") + " Ajusta volumen o posición en «Música y voz en off»; deshaz desde «Historial».") }
        }
    }

    /** Solo la música de intro y salida (el podcast ya está editado). Con "ai" solo se envía texto de los subtítulos. */
    fun podcastMusicOnly(musicMode: String) {
        if (!requireClips()) return
        runTask { val msg = addPodcastMusic(musicMode); _state.update { it.copy(message = msg) } }
    }

    /** Exporta solo 10 s desde el cabezal (con subtítulos, color y efectos) para comprobar el resultado sin exportar todo. No incluye música ni voz en off. */
    fun previewExport() {
        if (!requireClips()) return
        val s = _state.value
        val from = s.playheadMs.coerceIn(0, s.timeline.totalMs)
        val to = minOf(s.timeline.totalMs, from + 10_000)
        if (to - from < 500) { showMessage("Mueve el cabezal antes del final para probar."); return }
        val len = to - from
        val part = TimelineOps.slice(s.timeline, from, to).copy(
            subtitleStyle = s.timeline.subtitleStyle, subtitlesHidden = s.timeline.subtitlesHidden,
            subtitles = s.timeline.subtitles.filter { it.endMs > from && it.startMs < to }
                .map { it.copy(startMs = (it.startMs - from).coerceAtLeast(0), endMs = minOf(it.endMs - from, len)) },
            texts = s.timeline.texts.filter { it.endMs > from && it.startMs < to }
                .map { it.copy(startMs = (it.startMs - from).coerceAtLeast(0), endMs = minOf(it.endMs - from, len)) },
            images = s.timeline.images.filter { it.endMs > from && it.startMs < to }
                .map { it.copy(startMs = (it.startMs - from).coerceAtLeast(0), endMs = minOf(it.endMs - from, len)) },
        )
        runTask {
            val out = outFile("prueba_${System.currentTimeMillis()}.mp4")
            val ex = TimelineExporter(app).also { exporter = it }
            val f = runExporter(ex, "Exportando 10 s de prueba…") { cb -> ex.exportVideo(part, s.preset, out, cb) }
            _state.update { it.copy(result = ResultFile(f, "video/mp4", "Prueba de 10 s desde ${fmtMs(from)} (sin música ni voz en off)")) }
        }
    }

    /** Guarda las ediciones (cortes, ajustes, subtítulos) como archivo para compartir o revisar. No incluye los videos ni se puede importar todavía. */
    fun shareProject() {
        val t = _state.value.timeline
        if (t.clips.isEmpty()) { showMessage("No hay nada que guardar."); return }
        val f = outFile("proyecto_${System.currentTimeMillis()}.json").apply { writeText(com.primeraapp.vaistudio.projects.TimelineJson.toJson(t).toString(2)) }
        _state.update { it.copy(result = ResultFile(f, "application/json", "Proyecto (solo las ediciones, sin los videos)")) }
    }

    private fun client(): TranscriptionClient {
        val s = _state.value
        if (s.transcribeUrl.isBlank() || s.transcribeToken.isBlank()) error("Primero configura el servicio (dirección y código).")
        return TranscriptionClient(s.transcribeUrl, s.transcribeToken)
    }

    /** Extrae el audio de la línea de tiempo, lo transcribe y ajusta los tiempos a la voz real. Dentro de [runTask]. */
    /** Si Gemini está saturado un momento (502/503/504), espera y reintenta hasta 2 veces antes de rendirse; así una parte de un podcast largo no tira todo el trabajo. */
    /** Motivo corto y real del fallo (antes se decía siempre "Gemini saturado", aunque fuera otro error). */
    private fun reasonOf(e: Exception): String = (e.message ?: "sin detalle").replace(Regex("\\s*Es pasajero.*$"), "").take(160)

    private suspend fun <T> retryWhenBusy(label: String, f: suspend () -> T): T {
        var attempt = 0
        while (true) {
            try { return f() }
            catch (e: TranscriptionException) {
                if (!e.busy || attempt >= 2) throw e
                attempt++
                val wait = 15 * attempt
                for (s in wait downTo 1) { _state.update { it.copy(busy = Busy("$label: reintento en $s s ($attempt de 2). Motivo: ${reasonOf(e)}")) }; kotlinx.coroutines.delay(1000) }
            }
        }
    }

    private suspend fun transcribeToCues(lang: String): List<SubtitleCue> {
        val cl = client()
        val timeline = _state.value.timeline
        val total = timeline.totalMs
        // Los videos largos se transcriben por partes de 5 min (el servicio acepta ~14 MB por envío); los tiempos se corrigen con el inicio de cada parte.
        val parts = (0 until ((total + CHUNK_MS - 1) / CHUNK_MS).toInt()).map { it * CHUNK_MS to minOf(total, (it + 1) * CHUNK_MS) }
        val all = mutableListOf<SubtitleCue>()
        val cacheKey = com.primeraapp.vaistudio.projects.TranscribeCache.key(timeline, lang, _state.value.verbatim, CHUNK_MS)
        val saved = withContext(Dispatchers.IO) { transcribeCache.load(cacheKey) }
        var resumed = 0
        try {
        for ((i, part) in parts.withIndex()) {
            val (from, to) = part
            val tag = if (parts.size > 1) " (parte ${i + 1} de ${parts.size})" else ""
            val back = saved[i]
            if (back != null) { back.forEach { all += it.copy(startMs = it.startMs + from, endMs = it.endMs + from) }; resumed++; continue }
            val m4a = extractM4a(if (parts.size > 1) TimelineOps.slice(timeline, from, to) else timeline, "Extrayendo audio$tag…", forUpload = true)
            try {
                _state.update { it.copy(busy = Busy("Transcribiendo$tag…")) }
                val raw = retryWhenBusy("Transcribiendo$tag") { withContext(Dispatchers.IO) { cl.transcribe(m4a, "audio/mp4", lang, to - from, _state.value.verbatim) } }
                _state.update { it.copy(busy = Busy("Ajustando tiempos a la voz$tag…")) }
                val aligned = withContext(Dispatchers.Default) {
                    val lv = runCatching { SilenceAnalyzer.levels(app, Uri.fromFile(m4a)) }.getOrDefault(FloatArray(0))
                    // si el audio medido dura distinto de la línea de tiempo (empalmes de muchos cortes), se estiran los tiempos para que coincidan
                    val k = com.primeraapp.vaistudio.core.SubtitleSync.stretchFactor(to - from, lv.size.toLong() * SilenceAnalyzer.WINDOW_MS)
                    val stretched = com.primeraapp.vaistudio.core.SubtitleSync.stretch(raw, k)
                    val snapped = CueAligner.snap(stretched.map { CueAligner.Span(it.startMs, it.endMs) }, lv, SilenceAnalyzer.WINDOW_MS)
                    stretched.mapIndexed { j, c -> c.copy(startMs = snapped[j].startMs, endMs = snapped[j].endMs) }
                }
                val done = aligned.flatMap { c ->
                    if (c.endMs - c.startMs > 5_000 || c.text.length > 44) SubtitleSplitter.split(c.text, c.startMs, c.endMs, maxChars = 22) else listOf(c)
                }
                withContext(Dispatchers.IO) { runCatching { transcribeCache.put(cacheKey, i, done) } }   // la parte queda guardada ya: si algo falla después no se repite
                done.forEach { all += it.copy(startMs = it.startMs + from, endMs = it.endMs + from) }
            } finally { m4a.delete() }
        }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e
        } catch (e: Exception) {
            val n = withContext(kotlinx.coroutines.NonCancellable) { withContext(Dispatchers.IO) { transcribeCache.load(cacheKey).size } }
            if (n > 0 && parts.size > 1) throw IllegalStateException("${e.message ?: "falló"} — Guardé el avance ($n de ${parts.size} partes): al volver a pulsar «Generar con IA» continúa desde ahí.", e)
            throw e
        }
        if (all.isEmpty()) error("No se detectó voz para transcribir.")
        withContext(Dispatchers.IO) { transcribeCache.clear() }
        if (resumed > 0) _state.update { it.copy(message = "Retomé ${resumed} de ${parts.size} partes que ya estaban listas.") }
        return all
    }

    /** Adelanta o atrasa TODOS los subtítulos (ajuste fino de sincronía). */
    fun shiftSubtitles(deltaMs: Long) {
        if (_state.value.timeline.subtitles.isEmpty()) return
        edit("Mover subtítulos ${if (deltaMs > 0) "+" else ""}${"%.1f".format(deltaMs / 1000.0)} s") { com.primeraapp.vaistudio.core.SubtitleSync.shift(it, deltaMs) }
    }

    fun updateSubtitle(c: SubtitleCue) = edit("Editar subtítulo") { TimelineOps.updateSubtitle(it, c) }
    fun removeSubtitle(id: String) = edit("Quitar subtítulo") { TimelineOps.removeSubtitle(it, id) }
    fun clearSubtitles() = edit("Borrar subtítulos") { TimelineOps.setSubtitles(it, emptyList()) }
    fun setSubtitleStyle(st: SubtitleStyle) = edit("Estilo de subtítulos") { TimelineOps.setSubtitleStyle(it, st) }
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
            else { edit("Importar subtítulos") { TimelineOps.setSubtitles(it, cues) }; showMessage("${cues.size} subtítulos importados.") }
        }
    }

    fun exportSrt() {
        val t = _state.value.timeline
        if (t.subtitles.isEmpty()) { showMessage("No hay subtítulos para exportar."); return }
        val f = File(app.cacheDir, "subtitulos_${System.currentTimeMillis()}.srt").apply { writeText(Srt.format(t.subtitles)) }
        _state.update { it.copy(result = ResultFile(f, "application/x-subrip", "Subtítulos (SRT)")) }
    }

    // ---------- IA: asistente por instrucciones y generador ----------
    /** Orden de ejecución: primero lo que cambia la duración, al final lo que depende de ella. */
    private fun priority(a: AssistantAction) = when (a) {
        is AssistantAction.RemoveSilences -> 0; is AssistantAction.TrimToDuration -> 1; is AssistantAction.SetSpeed -> 2
        is AssistantAction.SetVolume, AssistantAction.MuteOriginal -> 3; is AssistantAction.SetFormat -> 4
        AssistantAction.AddSubtitles -> 5; is AssistantAction.SubtitleStyleChange -> 6; is AssistantAction.AddText -> 7
    }

    /** Solo viaja el texto de la instrucción y metadatos (duración, nº de clips). Ningún video ni audio. */
    fun requestAssistantPlan(instruction: String) {
        if (!requireClips()) return
        val text = instruction.trim()
        if (text.isEmpty()) { showMessage("Escribe qué quieres hacer."); return }
        runTask {
            val cl = client()
            val t = _state.value.timeline
            _state.update { it.copy(busy = Busy("Pensando el plan…"), assistantPlan = null) }
            val raw = withContext(Dispatchers.IO) { cl.assistant(text.take(600), t.totalMs, t.clips.size, t.subtitles.isNotEmpty()) }
            val plan = raw.copy(actions = raw.actions.sortedBy(::priority))
            _state.update { it.copy(assistantPlan = plan,
                message = if (plan.actions.isEmpty() && plan.unsupported.isEmpty()) "No encontré nada que pueda hacer con esa instrucción." else null) }
        }
    }

    fun removeAssistantAction(index: Int) = _state.update { s ->
        val p = s.assistantPlan ?: return@update s
        s.copy(assistantPlan = p.copy(actions = p.actions.filterIndexed { i, _ -> i != index }))
    }
    fun discardAssistantPlan() = _state.update { it.copy(assistantPlan = null) }

    /** Ejecuta, una por una, las acciones que el usuario aprobó. Cada paso queda en el historial (deshacer). */
    fun applyAssistantPlan() {
        val plan = _state.value.assistantPlan ?: return
        if (plan.actions.isEmpty()) { discardAssistantPlan(); return }
        if (!requireClips()) return
        runTask {
            _state.update { it.copy(assistantPlan = null) }
            val done = mutableListOf<String>(); val failed = mutableListOf<String>()
            for (a in plan.actions) {
                _state.update { it.copy(busy = Busy(a.describe().take(60) + "…")) }
                try { done += runAssistantAction(a) }
                catch (e: CancellationException) { throw e }
                catch (e: AudioCleaner.Cancelled) { throw e }
                catch (e: Exception) { failed += "${a.describe()}: ${e.message ?: "falló"}" }
            }
            _state.update { it.copy(selectedClipId = it.timeline.clips.firstOrNull()?.id, seekNonce = it.seekNonce + 1,
                playheadMs = it.playheadMs.coerceAtMost(it.timeline.totalMs),
                message = buildString {
                    append("Hecho: ${done.size} de ${plan.actions.size}. Puedes deshacer paso a paso.")
                    done.forEach { append("\n• ").append(it) }
                    failed.forEach { append("\n✗ ").append(it) }
                }) }
        }
    }

    private suspend fun runAssistantAction(a: AssistantAction): String {
        return when (a) {
            is AssistantAction.RemoveSilences -> {
                val plan = computeSilencePlan(_state.value.timeline, a.sensitivity, a.minSilenceMs)
                if (plan.cuts == 0) "Silencios: no encontré pausas que cortar" else { applyKeepRanges(plan); "Quité ${"%.1f".format(plan.removedMs / 1000.0)} s de pausas" }
            }
            is AssistantAction.TrimToDuration -> { edit("Asistente: duración") { TimelineOps.trimToDuration(it, a.seconds * 1000L) }; "Duración limitada a ${a.seconds} s" }
            is AssistantAction.SetSpeed -> { edit("Asistente: velocidad") { t -> t.clips.fold(t) { acc, c -> TimelineOps.setSpeed(acc, c.id, a.speed) } }; "Velocidad ${a.speed}x" }
            is AssistantAction.SetVolume -> { edit("Asistente: volumen") { t -> t.clips.fold(t) { acc, c -> TimelineOps.setVolume(acc, c.id, a.volume) } }; "Volumen ${(a.volume * 100).toInt()} %" }
            AssistantAction.MuteOriginal -> { edit("Asistente: silenciar") { t -> t.clips.fold(t) { acc, c -> TimelineOps.setMuted(acc, c.id, true) } }; "Audio original silenciado" }
            is AssistantAction.SetFormat -> {
                _state.update { it.copy(preset = when (a.format) { "vertical_720" -> ExportPreset.Vertical720; "horizontal_1080" -> ExportPreset.Horizontal1080; else -> ExportPreset.Vertical1080 }) }
                a.describe()
            }
            AssistantAction.AddSubtitles -> { val cues = transcribeToCues("es"); edit("Asistente: subtítulos") { TimelineOps.setSubtitles(it, cues) }; "${cues.size} subtítulos (revísalos)" }
            is AssistantAction.SubtitleStyleChange -> {
                edit("Asistente: estilo de subtítulos") { t ->
                    val st = t.subtitleStyle
                    val (fg, bg) = when (a.style) { "rojo" -> 0xFFFFFFFFL to 0xFFE53935L; "negro" -> 0xFFFFFFFFL to 0xFF000000L; "blanco" -> 0xFF000000L to 0xFFFFFFFFL
                        "amarillo" -> 0xFF000000L to 0xFFFFD400L; else -> st.textColor to st.bgColor }
                    val px = when (a.size) { "pequeño" -> 48; "medio" -> 60; "grande" -> 76; else -> st.sizePx }
                    TimelineOps.setSubtitleStyle(t, st.copy(textColor = fg, bgColor = bg, sizePx = px))
                }
                a.describe()
            }
            is AssistantAction.AddText -> {
                val total = _state.value.timeline.totalMs
                val start = (a.startSec * 1000).toLong()
                if (start >= total) error("el video dura ${"%.1f".format(total / 1000.0)} s; el texto empieza después")
                val sl = com.primeraapp.vaistudio.core.TextLayout.forAspect(presetAspect(_state.value.preset))
                val y = when (a.position) { "top" -> sl.hookY; "bottom" -> sl.subtitleY - 0.1f; else -> 0.4f }
                edit("Asistente: texto") { TimelineOps.addText(it, TextOverlay(text = a.text, startMs = start, endMs = minOf((a.endSec * 1000).toLong(), total), yFraction = y)) }
                "Texto \"${a.text}\""
            }
        }
    }

    fun generateContent(idea: String) {
        val text = idea.trim()
        if (text.isEmpty()) { showMessage("Escribe de qué trata tu video."); return }
        runTask {
            val cl = client()
            _state.update { it.copy(busy = Busy("Generando ideas…"), generated = null) }
            val c = withContext(Dispatchers.IO) { cl.generate(text.take(600)) }
            _state.update { it.copy(generated = c) }
        }
    }
    fun setVerbatim(on: Boolean) = _state.update { it.copy(verbatim = on) }
    fun clearGenerated() = _state.update { it.copy(generated = null) }

    // ---------- Fase 4: color y plantillas ----------
    fun setColor(c: com.primeraapp.vaistudio.core.ColorAdjust) = withSelected("Color") { t, id -> TimelineOps.setColor(t, id, c) }
    fun setColorAll(c: com.primeraapp.vaistudio.core.ColorAdjust) = edit("Color a todos") { TimelineOps.setColorAll(it, c) }

    fun applyTemplate(id: String, inputs: Map<String, String>): Boolean {
        val tpl = com.primeraapp.vaistudio.core.Templates.byId(id) ?: return false
        return try {
            val r = com.primeraapp.vaistudio.core.Templates.apply(_state.value.timeline, tpl, inputs)
            edit("Plantilla") { r.timeline }
            _state.update { it.copy(preset = when (r.format) { "vertical_720" -> ExportPreset.Vertical720; "horizontal_1080" -> ExportPreset.Horizontal1080; else -> ExportPreset.Vertical1080 },
                message = "Plantilla \"${tpl.name}\" aplicada. Revisa los textos en el Editor; puedes deshacer.") }
            true
        } catch (e: IllegalArgumentException) { showMessage(e.message ?: "No se pudo aplicar."); false }
    }

    fun setFx(fx: com.primeraapp.vaistudio.core.ClipFx) = withSelected("Efectos") { t, id -> TimelineOps.setFx(t, id, fx) }

    // ---------- Edición automática (sin IA en la nube, todo en el teléfono) ----------
    private fun samplesFor(c: TimelineClip, idx: Int, n: Int): List<FrameSample> =
        FrameSampler.sample(app, Uri.parse(c.uri), c.startMs, c.endMs, cancelled = { !job!!.isActive },
            progress = { p -> _state.update { s -> s.copy(busy = s.busy?.copy(progress = (idx + p) / n)) } })

    private fun autoTask(label: String, f: suspend (Timeline) -> AutoPlan) {
        if (!requireClips()) return
        val t = _state.value.timeline
        runTask {
            _state.update { it.copy(busy = Busy(label), autoPlan = null) }
            val plan = withContext(Dispatchers.Default) { f(t) }
            _state.update { it.copy(autoPlan = plan) }
        }
    }

    fun analyzeScenes() = autoTask("Buscando cambios de escena…") { t ->
        val byClip = HashMap<String, List<Long>>()
        t.clips.forEachIndexed { i, c ->
            val cuts = AutoEdit.sceneCuts(samplesFor(c, i, t.clips.size), c.startMs, c.endMs)
            if (cuts.isNotEmpty()) byClip[c.id] = cuts
        }
        AutoPlan.Scenes(t, AutoEdit.cutsToTimeline(t, byClip))
    }

    /** Mide la voz de cada clip y propone volúmenes para que se oigan parejos. Se mide por archivo de origen y tramo de cada clip. */
    fun analyzeVolume() = autoTask("Midiendo el volumen de la voz…") { t ->
        val levels = HashMap<String, FloatArray>()
        val measured = t.clips.mapIndexed { i, c ->
            val lv = levels.getOrPut(c.uri) {
                try { SilenceAnalyzer.levels(app, Uri.parse(c.uri), { !job!!.isActive }) } catch (e: PcmDecoder.NoAudioException) { FloatArray(0) }
            }
            _state.update { s -> s.copy(busy = s.busy?.copy(progress = (i + 1f) / t.clips.size)) }
            if (c.muted) null else com.primeraapp.vaistudio.core.VolumeLeveler.speechLevelDb(SilenceAnalyzer.slice(lv, c.startMs, c.endMs))
        }
        val gains = com.primeraapp.vaistudio.core.VolumeLeveler.gains(measured)
        val out = LinkedHashMap<String, Float>()
        t.clips.forEachIndexed { i, c ->
            if (gains[i] != 1f) {
                val v = (c.volume * gains[i]).coerceIn(0f, 2f)
                if (kotlin.math.abs(v - c.volume) > 0.02f) out[c.id] = v / c.volume.coerceAtLeast(0.01f)
            }
        }
        AutoPlan.Volume(t, out, measured.count { it != null })
    }

    fun analyzeAutoColor() = autoTask("Analizando color…") { t ->
        val out = LinkedHashMap<String, com.primeraapp.vaistudio.core.ColorAdjust>()
        t.clips.forEachIndexed { i, c ->
            val sug = AutoEdit.suggestColor(samplesFor(c, i, t.clips.size))
            if (!sug.isNeutral && sug != c.color) out[c.id] = sug
        }
        AutoPlan.Color(t, out)
    }

    /** Mejores momentos: elige los tramos más activos de TODO el video hasta [targetSec]; los cortes que no entran se quitan. */
    fun analyzeHighlights(targetSec: Int) = autoTask("Buscando mejores momentos…") { t ->
        if (t.totalMs <= targetSec * 1000L) return@autoTask AutoPlan.Highlights(t, emptyMap(), t.totalMs, emptyList())
        val levels = HashMap<String, FloatArray>()
        val motion = ArrayList<FloatArray>(); val audio = ArrayList<FloatArray>()
        t.clips.forEachIndexed { i, c ->
            val span = c.endMs - c.startMs
            val samples = samplesFor(c, i, t.clips.size)
            val lv = levels.getOrPut(c.uri) {
                try { SilenceAnalyzer.levels(app, Uri.parse(c.uri), { !job!!.isActive }) } catch (e: PcmDecoder.NoAudioException) { FloatArray(0) }
            }
            audio += AutoEdit.audioBins(SilenceAnalyzer.slice(lv, c.startMs, c.endMs), SilenceAnalyzer.WINDOW_MS)
            motion += AutoEdit.motionBins(samples, c.startMs, span)
        }
        val per = AutoEdit.highlightsAcross(motion, audio, t.clips.map { it.endMs - it.startMs }, t.clips.map { it.speed }, targetSec * 1000L)
        val keep = LinkedHashMap<String, List<LongRange>>()
        val moments = ArrayList<Long>()
        var kept = 0L
        t.clips.forEachIndexed { i, c ->
            val ranges = per[i]
            keep[c.id] = ranges.map { (c.startMs + it.first)..(c.startMs + it.last) }
            for (r in ranges) { moments += t.startOf(i) + (r.first / c.speed).toLong(); kept += ((r.last - r.first + 1) / c.speed).toLong() }
        }
        AutoPlan.Highlights(t, keep, kept, moments)
    }

    // ---------- Biblioteca de música (canciones que sube el usuario; la app no descarga música por su cuenta) ----------

    fun loadMusic() { viewModelScope.launch { val l = withContext(Dispatchers.IO) { musicStore.list() }; _state.update { it.copy(music = l) } } }

    fun importMusicLibrary(items: List<Pair<Uri, String>>) {
        if (items.isEmpty()) { _state.update { it.copy(musicReport = "No se eligió ningún archivo. En el selector marca las canciones (mantén pulsada una y toca las demás) y confirma con «Abrir» o «Listo».") }; return }
        if (_state.value.busy != null) { _state.update { it.copy(musicReport = "Hay otra tarea en curso: espera a que termine y vuelve a subir las canciones.") }; return }
        runTask {
            _state.update { it.copy(busy = Busy("Importando música…"), musicReport = null) }
            val added = mutableListOf<String>(); val failed = mutableListOf<String>()
            withContext(Dispatchers.IO) {
                items.forEachIndexed { n, (uri, name) ->
                    _state.update { it.copy(busy = Busy("Importando música (${n + 1} de ${items.size})…", n.toFloat() / items.size)) }
                    val id = java.util.UUID.randomUUID().toString()
                    val safe = name.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_").take(80).ifBlank { "cancion" }
                    val file = File(musicStore.dir.apply { mkdirs() }, "${id.take(8)}_$safe")
                    try {
                        val input = app.contentResolver.openInputStream(uri) ?: throw java.io.IOException("el selector no dejó abrir el archivo")
                        input.use { i -> file.outputStream().use { o -> i.copyTo(o) } }
                        val dur = durationOf(file)
                        when {
                            dur == null -> { file.delete(); failed += "$name: no pude leer la duración (¿es un audio válido? prueba con MP3 o M4A)" }
                            dur < 5_000 -> { file.delete(); failed += "$name: dura menos de 5 s" }
                            else -> {
                                val lv = runCatching { SilenceAnalyzer.levels(app, Uri.fromFile(file), { false }) }.getOrDefault(FloatArray(0))
                                val hook = runCatching { com.primeraapp.vaistudio.core.MusicPicker.hookStartMs(lv, SilenceAnalyzer.WINDOW_MS, dur, 15_000) }.getOrDefault(0L)
                                val prof = com.primeraapp.vaistudio.core.MusicFeatures.analyze(lv, SilenceAnalyzer.WINDOW_MS)
                                musicStore.add(com.primeraapp.vaistudio.core.MusicTrack(id, safe.substringBeforeLast('.'), file.name, dur, com.primeraapp.vaistudio.core.MusicFeatures.suggestMoods(prof), hook, prof.energy, prof.bpm, prof.loudDb)); added += name
                            }
                        }
                    } catch (e: Throwable) {
                        file.delete(); failed += "$name: ${e.message ?: e.javaClass.simpleName}"
                        CrashLog.append(app, "Importar canción '$name' falló: ${e.javaClass.simpleName}: ${e.message}")
                    }
                }
            }
            val l = withContext(Dispatchers.IO) { musicStore.list() }
            val report = buildString {
                append("Subí ${added.size} de ${items.size} canción(es).")
                if (failed.isNotEmpty()) append("\nNo entraron:\n").append(failed.joinToString("\n") { "• $it" })
            }
            _state.update { it.copy(music = l, musicReport = report, message = "Música importada: ${added.size}." + if (failed.isNotEmpty()) " No pude leer ${failed.size} archivo(s): mira el detalle en «Mi música»." else "") }
        }
    }

    fun setMusicTags(id: String, tags: List<String>) {
        viewModelScope.launch { withContext(Dispatchers.IO) { musicStore.setTags(id, tags) }; loadMusic() }
    }

    fun removeMusicTrack(id: String) {
        viewModelScope.launch { withContext(Dispatchers.IO) { musicStore.remove(id) }; loadMusic() }
    }

    /** Música de cada reel: [mode] "ai" (la IA elige por lo que se dice), "order" (reparte en orden) o "none". Si la IA falla, cae a "order" y lo dice. */
    private suspend fun pickMusic(mode: String, t: Timeline, windows: List<LongRange>, titles: List<String>, reasons: List<String>):
        Triple<List<com.primeraapp.vaistudio.core.MusicTrack?>, List<String>, String?> {
        val none = Triple(windows.map { null }, emptyList<String>(), null as String?)
        if (mode == "none") return none
        val lib = libraryWithProfiles()
        if (lib.isEmpty()) return Triple(windows.map { null }, emptyList(), "Tu biblioteca de música está vacía: los reels quedan sin música. Sube canciones en IA → Mi música.")
        val order = com.primeraapp.vaistudio.core.MusicPicker.inOrder(lib, windows.map { it.last - it.first + 1 })
        if (mode != "ai") return Triple(order, emptyList(), null)
        return try {
            val cl = client()
            val reels = windows.mapIndexed { i, r ->
                val text = t.subtitles.filter { it.endMs > r.first && it.startMs <= r.last }.joinToString(" ") { it.text }
                Triple(titles.getOrNull(i) ?: "Reel ${i + 1}", reasons.getOrNull(i).orEmpty(), text)
            }
            val picks = withContext(Dispatchers.IO) { cl.music(reels, lib) }
            val byReel = picks.associateBy { it.reelIndex }
            val chosen = windows.indices.map { i -> byReel[i]?.let { p -> lib.firstOrNull { it.id == p.trackId } } ?: order[i] }
            Triple(chosen, windows.indices.map { byReel[it]?.why.orEmpty() }, if (picks.size < windows.size) "La IA no eligió música para todos; completé con tu biblioteca en orden." else null)
        } catch (e: Exception) {
            Triple(order, emptyList(), "No pude consultar a la IA para la música (${e.message}); la repartí en orden desde tu biblioteca.")
        }
    }

    /** Reels: los [count] mejores tramos continuos de [reelSec] s de todo el video, para guardarlos como proyectos aparte. */
    fun analyzeReels(count: Int, reelSec: Int, musicMode: String = "none") = autoTask("Buscando mejores momentos para reels…") { t ->
        val levels = HashMap<String, FloatArray>()
        val mo = ArrayList<Float>(); val au = ArrayList<Float>()
        t.clips.forEachIndexed { i, c ->
            val span = c.endMs - c.startMs
            val samples = samplesFor(c, i, t.clips.size)
            val lv = levels.getOrPut(c.uri) {
                try { SilenceAnalyzer.levels(app, Uri.parse(c.uri), { !job!!.isActive }) } catch (e: PcmDecoder.NoAudioException) { FloatArray(0) }
            }
            val a = AutoEdit.audioBins(SilenceAnalyzer.slice(lv, c.startMs, c.endMs), SilenceAnalyzer.WINDOW_MS)
            val m = AutoEdit.motionBins(samples, c.startMs, span)
            val nb = ((c.durationMs + 999) / 1000).toInt()
            for (j in 0 until nb) {   // pasa de segundos de la fuente a segundos de la línea de tiempo (velocidad)
                val k = (j * c.speed).toInt()
                mo += m.getOrElse(k) { 0f }; au += a.getOrElse(k) { 0f }
            }
        }
        val raw = AutoEdit.reelWindows(mo.toFloatArray(), au.toFloatArray(), t.totalMs, reelSec * 1000L, count)
        val windows = raw.map { AutoEdit.snapToCues(it, t.subtitles, t.totalMs) }
        val (music, why, note) = pickMusic(musicMode, t, windows, emptyList(), emptyList())
        AutoPlan.Reels(t, windows, reelSec, music = music, musicWhy = why, musicNote = note)
    }

    /** Reels elegidos por IA a partir del texto de los subtítulos (hay que generarlos antes). Solo se envía texto. */
    fun analyzeReelsAi(count: Int, reelSec: Int, musicMode: String = "none", hook: Boolean = false) {
        if (!requireClips()) return
        val t = _state.value.timeline
        runTask {
            val cl = client()
            var t = t
            if (t.subtitles.size < 3) {   // la IA elige por lo que se dice: si faltan los subtítulos, se generan ahora
                val cues = Glossary.applyAll(transcribeToCues("es"), Glossary.parse(_state.value.glossary))
                edit("Subtítulos") { tl -> TimelineOps.setSubtitles(tl, cues).let { r -> if (tl.subtitleStyle.isLegacyDefault) r.copy(subtitleStyle = SubtitleStyle()) else r } }
                t = _state.value.timeline
                if (t.subtitles.size < 3) error("No pude generar subtítulos suficientes (¿hay voz en el video?).")
            }
            _state.update { it.copy(busy = Busy("La IA está eligiendo los reels…"), autoPlan = null) }
            val picks = retryWhenBusy("Eligiendo reels") { withContext(Dispatchers.IO) { cl.reels(t.subtitles, count, reelSec, t.totalMs) } }
            val windows = picks.map { p -> p.startMs..(p.endMs - 1) }
            val (music, why, note) = pickMusic(musicMode, t, windows, picks.map { p -> p.title }, picks.map { p -> p.reason })
            _state.update { it.copy(autoPlan = AutoPlan.Reels(t, windows, reelSec, picks.map { p -> p.title }, picks.map { p -> p.reason }, music, why, note, hook)) }
        }
    }

    // ---------- reels de tramos que elige la persona ----------
    fun markReelStart() { _state.update { it.copy(reelMarkMs = it.playheadMs) }; showMessage("Inicio marcado en ${_state.value.playheadMs.formatDuration()}. Mueve el cabezal al final del tramo y toca «Agregar tramo».") }

    fun addReelRange() {
        val s = _state.value
        val a = s.reelMarkMs ?: run { showMessage("Primero toca «Marcar inicio» con el cabezal donde empieza el tramo."); return }
        val b = s.playheadMs
        val total = s.timeline.totalMs
        val r = minOf(a, b)..(maxOf(a, b) - 1)
        val len = r.last + 1 - r.first
        when {
            len < 3_000 -> showMessage("El tramo es muy corto (mínimo 3 s). Mueve el cabezal más lejos del inicio.")
            len > 180_000 -> showMessage("El tramo dura más de 3 minutos; para un reel elige uno más corto.")
            r.last + 1 > total -> showMessage("El tramo se sale del video.")
            s.reelRanges.any { it == r } -> showMessage("Ese tramo ya está en la lista.")
            else -> _state.update { it.copy(reelRanges = (it.reelRanges + listOf(r)).sortedBy { x -> x.first }, reelMarkMs = null) }
        }
    }

    fun removeReelRange(index: Int) = _state.update { it.copy(reelRanges = it.reelRanges.filterIndexed { i, _ -> i != index }) }
    fun clearReelRanges() = _state.update { it.copy(reelRanges = emptyList(), reelMarkMs = null) }

    /** Arma la propuesta de reels con los tramos elegidos (se ve y se confirma antes de crear los proyectos). */
    fun planManualReels(musicMode: String, hook: Boolean) {
        if (!requireClips()) return
        val s = _state.value
        if (s.reelRanges.isEmpty()) { showMessage("Elige al menos un tramo: marca el inicio, mueve el cabezal al final y toca «Agregar tramo»."); return }
        val t = s.timeline
        val windows = s.reelRanges.filter { it.last + 1 <= t.totalMs }
        if (windows.isEmpty()) { showMessage("Los tramos ya no caben en el video (cambiaste su duración). Bórralos y elígelos de nuevo."); return }
        runTask {
            _state.update { it.copy(busy = Busy("Preparando los reels…"), autoPlan = null) }
            // título = primeras palabras que se dicen en el tramo (si hay subtítulos); si no, sin título
            val titles = windows.map { r -> t.subtitles.firstOrNull { c -> c.endMs > r.first && c.startMs <= r.last }?.text?.trim()?.take(60).orEmpty() }
            val (music, why, note) = pickMusic(musicMode, t, windows, titles, windows.map { "" })
            val avg = (windows.sumOf { it.last + 1 - it.first } / windows.size / 1000).toInt()
            _state.update { it.copy(autoPlan = AutoPlan.Reels(t, windows, avg, titles, emptyList(), music, why, note, hook)) }
        }
    }

    /** Un reel es vertical: si el proyecto de origen está en horizontal, se usa 1080p vertical. */
    private fun reelPresetFor(p: ExportPreset): ExportPreset = if (p.height > p.width) p else ExportPreset.Vertical1080
    private fun isReelName(name: String) = name.startsWith("Reel ")

    private fun presetAspect(p: ExportPreset) = p.width.toFloat() / p.height
    private fun podcastSlots() = com.primeraapp.vaistudio.core.TextLayout.forAspect(presetAspect(_state.value.preset))

    private fun createReelProjects(plan: AutoPlan.Reels, firstNumber: Int = 1) {
        if (_state.value.busy != null) return
        val base = _state.value.projectName.ifBlank { "Video" }
        val reelPreset = reelPresetFor(_state.value.preset)   // los reels son SIEMPRE verticales, aunque el video de origen esté en horizontal
        val preset = reelPreset.label
        val slots = com.primeraapp.vaistudio.core.TextLayout.forAspect(presetAspect(reelPreset))
        val fit = _state.value.reelFit
        val dst = presetAspect(reelPreset)
        viewModelScope.launch {
            _state.update { it.copy(busy = Busy("Buscando a la persona para centrarla en cada reel…")) }
            withContext(Dispatchers.IO) {
                // Posición de la persona por video de origen (una sola vez por archivo): sin esto el recorte vertical queda en el centro y la persona sale ladeada.
                val personX = HashMap<String, Float>()
                plan.forTimeline.clips.groupBy { it.uri }.forEach { (uri, cs) ->
                    if (cs.first().rotation % 180 != 0) return@forEach
                    val r = runCatching { FaceFramer.analyze(app, Uri.parse(uri), cs.minOf { it.startMs }, cs.maxOf { it.endMs }) }.getOrNull()
                    if (r != null && r.aspect > dst * 1.05f && kotlin.math.abs(r.x) > 0.05f) personX[uri] = r.x
                }
                plan.windows.forEachIndexed { i, r ->
                    val name = "Reel ${firstNumber + i} – " + (plan.titles.getOrNull(i)?.takeIf { it.isNotBlank() } ?: base)
                    val id = store.create(name)
                    var tl = TimelineOps.reel(plan.forTimeline, r.first, r.last + 1).let { x -> TimelineOps.setFitAll(x, fit) }   // encuadre elegido para los reels
                    tl = tl.clips.fold(tl) { t, c -> personX[c.uri]?.takeIf { c.reframeX == 0f }?.let { x -> TimelineOps.setReframe(t, c.id, x) } ?: t }
                    plan.music.getOrNull(i)?.let { m ->
                        val src = musicStore.file(m)
                        val dst = File(Files.audioDir(app), "lib_${m.id.take(8)}_${m.fileName}")   // nombre estable: varios reels comparten el archivo
                        if (src.exists()) {
                            if (!dst.exists()) src.copyTo(dst)
                            val reelMs = tl.totalMs
                            val trim = if (m.hookMs > 0 && m.durationMs - m.hookMs >= reelMs) m.hookMs else 0L   // salta la intro si queda canción suficiente
                            tl = TimelineOps.addTrack(tl, AudioTrack(kind = TrackKind.MUSIC, uri = Uri.fromFile(dst).toString(), name = m.name, durationMs = m.durationMs - trim, volume = com.primeraapp.vaistudio.core.MusicFeatures.volumeFor(m, 0.25f), trimStartMs = trim))
                                .copy(duckMusic = tl.subtitles.isNotEmpty())   // baja la música cuando hay voz
                        }
                    }
                    val title = plan.titles.getOrNull(i)?.trim().orEmpty()
                    if (plan.hook && title.isNotEmpty() && tl.totalMs > 1_500) {   // título del reel como texto de gancho los primeros 3 s
                        tl = TimelineOps.addText(tl, TextOverlay(text = title.take(60), startMs = 0, endMs = minOf(3_000L, tl.totalMs), sizePx = slots.hookSize, yFraction = slots.hookY))
                    }
                    store.save(id, name, tl, preset)
                }
            }
            refreshProjects()
            _state.update { it.copy(busy = null, autoPlan = null, message = "Creé ${plan.windows.size} reel(s). Ábrelos en Proyectos, revísalos y expórtalos.") }
        }
    }

    /** Quita los subtítulos que son solo relleno (eh, mmm, este, o sea…) junto con su tramo de video. */
    fun analyzeFillers() {
        if (!requireClips()) return
        val t = _state.value.timeline
        if (t.subtitles.isEmpty()) { showMessage("Primero genera los subtítulos (con \"Incluir muletillas\" activado)."); return }
        _state.update { it.copy(autoPlan = AutoPlan.Fillers(t, Fillers.ranges(t.subtitles))) }
    }

    /** Reencuadre a vertical: busca a la persona (caras; si no, movimiento) y centra el recorte en ella. Solo videos horizontales. */
    fun analyzeReframe() = autoTask("Buscando a la persona en el video…") { t ->
        val preset = _state.value.preset
        val dst = preset.width.toFloat() / preset.height
        val byClip = LinkedHashMap<String, Float>(); var byFaces = 0
        t.clips.forEachIndexed { i, c ->
            if (c.rotation % 180 != 0) return@forEachIndexed
            val r = FaceFramer.analyze(app, Uri.parse(c.uri), c.startMs, c.endMs, { !job!!.isActive },
                { p -> _state.update { s -> s.copy(busy = s.busy?.copy(progress = (i + p) / t.clips.size)) } })
            if (r != null && r.aspect > dst * 1.05f && kotlin.math.abs(r.x) > 0.05f) { byClip[c.id] = r.x; if (r.byFaces) byFaces++ }
        }
        AutoPlan.Reframe(t, byClip, byFaces)
    }

    fun loadTeamUsage() {
        runTask {
            _state.update { it.copy(busy = Busy("Consultando el uso del equipo…")) }
            val txt = withContext(Dispatchers.IO) { client().teamUsage() }
            _state.update { it.copy(teamUsage = txt) }
        }
    }
    fun diagnosticsReport(): String = Diag.report(app)
    fun clearDiagnostics() = Diag.clear(app)

    fun applyAutoPlan() {
        val plan = _state.value.autoPlan ?: return
        if (_state.value.timeline != plan.forTimeline) {
            _state.update { it.copy(autoPlan = null, message = "Cambiaste el video después de analizar. Analiza de nuevo.") }
            return
        }
        if (plan is AutoPlan.Reels) { createReelProjects(plan); return }
        when (plan) {
            is AutoPlan.Scenes -> edit("Dividir por escenas") { t -> plan.cuts.fold(t) { acc, ms -> TimelineOps.splitAt(acc, ms) } }
            is AutoPlan.Highlights -> edit("Mejores momentos") { t0 -> plan.keepByClip.entries.fold(t0) { t, (id, k) -> TimelineOps.keepRanges(t, id, k) } }
            is AutoPlan.Reels -> Unit
            is AutoPlan.Fillers -> edit("Quitar muletillas") { t0 -> TimelineOps.removeTimeRanges(t0, plan.cuts) }
            is AutoPlan.Reframe -> edit("Reencuadrar") { t0 -> plan.byClip.entries.fold(t0) { t, (id, x) -> TimelineOps.setReframe(t, id, x) } }
            is AutoPlan.Volume -> edit("Nivelar volumen") { t0 -> plan.gainByClip.entries.fold(t0) { t, (id, g) ->
                t.clips.firstOrNull { it.id == id }?.let { c -> TimelineOps.setVolume(t, id, c.volume * g) } ?: t } }
            is AutoPlan.Color -> edit("Ajuste de color") { t0 -> plan.byClip.entries.fold(t0) { t, (id, c) -> TimelineOps.setColor(t, id, c) } }
        }
        _state.update { it.copy(autoPlan = null, selectedClipId = it.timeline.clips.firstOrNull()?.id, seekNonce = it.seekNonce + 1,
            playheadMs = it.playheadMs.coerceAtMost(it.timeline.totalMs), message = "Listo. Revisa el resultado en el Editor; puedes deshacer.") }
    }
    fun discardAutoPlan() = _state.update { it.copy(autoPlan = null) }

    // ---------- plantillas del usuario ----------

    fun loadReelPacks() { viewModelScope.launch { val l = withContext(Dispatchers.IO) { reelPackStore.list() }; _state.update { it.copy(reelPacks = l) } } }

    /** Guarda el estilo actual (subtítulos, encuadre de reels, formato) más gancho y música como paquete reutilizable. */
    fun saveReelPack(name: String, hook: Boolean, musicMode: String) {
        if (name.isBlank()) { showMessage("Ponle un nombre al paquete."); return }
        val s = _state.value
        val p = com.primeraapp.vaistudio.core.ReelPack(name = name.trim().take(40), style = s.timeline.subtitleStyle, fit = s.reelFit, hook = hook, musicMode = musicMode, presetLabel = s.preset.label)
        viewModelScope.launch { withContext(Dispatchers.IO) { reelPackStore.save(p) }; loadReelPacks(); showMessage("Paquete \"${p.name}\" guardado.") }
    }

    fun deleteReelPack(id: String) { viewModelScope.launch { withContext(Dispatchers.IO) { reelPackStore.delete(id) }; loadReelPacks() } }

    /** Aplica el paquete: estilo de subtítulos del video abierto, encuadre de reels y formato. Gancho y música los pone la pantalla. */
    fun applyReelPack(p: com.primeraapp.vaistudio.core.ReelPack) {
        setSubtitleStyle(p.style)
        setReelFit(p.fit)
        ExportPreset.all.firstOrNull { it.label == p.presetLabel }?.let { setPreset(it) }
        showMessage("Paquete \"${p.name}\" aplicado: estilo de subtítulos del video abierto, encuadre y formato.")
    }

    fun loadUserTemplates() { viewModelScope.launch { val l = withContext(Dispatchers.IO) { templateStore.list() }; _state.update { it.copy(userTemplates = l) } } }

    fun saveAsTemplate(name: String) {
        if (!requireClips()) return
        try {
            val s = _state.value
            val fmt = when (s.preset) { ExportPreset.Vertical720 -> "vertical_720"; ExportPreset.Horizontal1080 -> "horizontal_1080"; else -> "vertical_1080" }
            val u = com.primeraapp.vaistudio.core.Templates.capture(s.timeline, name, fmt)
            viewModelScope.launch {
                withContext(Dispatchers.IO) { templateStore.save(u) }
                _state.update { it.copy(message = "Plantilla \"${u.name}\" guardada (${u.slots.size} texto(s) editables).") }
                loadUserTemplates()
            }
        } catch (e: IllegalArgumentException) { showMessage(e.message ?: "No se pudo guardar.") }
    }

    fun deleteUserTemplate(id: String) { viewModelScope.launch { withContext(Dispatchers.IO) { templateStore.delete(id) }; loadUserTemplates() } }

    fun applyUserTemplate(u: com.primeraapp.vaistudio.core.UserTemplate, texts: List<String>): Boolean = try {
        val r = com.primeraapp.vaistudio.core.Templates.applyUser(_state.value.timeline, u, texts)
        edit("Plantilla propia") { r.timeline }
        _state.update { it.copy(preset = when (r.format) { "vertical_720" -> ExportPreset.Vertical720; "horizontal_1080" -> ExportPreset.Horizontal1080; else -> ExportPreset.Vertical1080 },
            message = "Plantilla \"${u.name}\" aplicada. Revisa los textos en el Editor; puedes deshacer.") }
        true
    } catch (e: IllegalArgumentException) { showMessage(e.message ?: "No se pudo aplicar."); false }

    // ---------- soporte ----------
    fun refreshUsage() {
        val s = _state.value
        if (s.transcribeUrl.isBlank() || s.transcribeToken.isBlank()) { showMessage("Primero configura el servicio (dirección y código)."); return }
        viewModelScope.launch {
            val text = try { withContext(Dispatchers.IO) { TranscriptionClient(s.transcribeUrl, s.transcribeToken).usage().let { u -> "${u.name.ifBlank { "Tu uso" }} hoy:\n${u.describe()}" + u.warnings().takeIf { it.isNotEmpty() }?.joinToString("\n", prefix = "\n\n") } } }
            catch (e: Exception) { e.message ?: "No pude consultar el uso." }
            _state.update { it.copy(usageText = text) }
        }
    }
    fun crashLog(): String = CrashLog.read(app)
    fun clearCrashLog() = CrashLog.clear(app)

    fun rotateSelected() = withSelected("Girar") { t, id -> TimelineOps.rotate(t, id) }
    fun flipSelected() = withSelected("Espejo") { t, id -> TimelineOps.toggleFlip(t, id) }

    fun setFit(amount: Float) = withSelected("Ver más del cuadro") { t, id -> TimelineOps.setFit(t, id, amount) }
    fun setFitAll(amount: Float) = edit("Ver más del cuadro (todos)") { TimelineOps.setFitAll(it, amount) }
    fun setReelFit(amount: Float) = _state.update { it.copy(reelFit = amount) }

    /** Dónde está la persona en el video horizontal (-1 izquierda … 1 derecha): el recorte vertical se centra ahí. */
    fun setReframeSelected(x: Float) = withSelected("Centrar persona") { t, id -> TimelineOps.setReframe(t, id, x) }
    fun setReframeAll(x: Float) = edit("Centrar persona en todos") { t -> t.clips.fold(t) { acc, c -> TimelineOps.setReframe(acc, c.id, x) } }
    fun setFrame(zoom: Float, panX: Float, panY: Float) = withSelected("Encuadre") { t, id -> TimelineOps.setFrame(t, id, zoom, panX, panY) }
    /** Mover el cabezal arrastrando la línea de tiempo (no cambia la selección). */
    fun dragTimeline(deltaDp: Float, dpPerMs: Float) = _state.update { s ->
        val ms = com.primeraapp.vaistudio.core.ViewMath.dragPlayhead(s.playheadMs, deltaDp, dpPerMs, s.timeline.totalMs)
        val loc = s.timeline.locate(ms)
        s.copy(playheadMs = ms, seekNonce = s.seekNonce + 1, selectedClipId = loc?.clip?.id ?: s.selectedClipId)
    }

    // ---------- Estabilización ----------
    /** Analiza el clip seleccionado (máx. 90 s) a 10 cuadros/s y guarda la corrección. Solo se aplica al exportar. */
    fun stabilizeSelected() {
        val c = _state.value.selected ?: run { showMessage("Selecciona un clip."); return }
        if (c.sourceLengthMs > MAX_STAB_MS) { showMessage("Para estabilizar, el clip debe durar máximo 90 s. Divídelo en tramos."); return }
        runTask {
            _state.update { it.copy(busy = Busy("Analizando movimiento…")) }
            val track = withContext(Dispatchers.Default) {
                val frames = FrameSampler.sample(app, Uri.parse(c.uri), c.startMs, c.endMs, cancelled = { !job!!.isActive },
                    progress = { p -> _state.update { s -> s.copy(busy = s.busy?.copy(progress = p)) } }, fixedStepMs = 100, width = STAB_W, height = STAB_H)
                if (frames.size < 5) null else {
                    val lumas = frames.map { it.luma }
                    val tr = com.primeraapp.vaistudio.core.Stabilizer.plan(lumas, STAB_W, STAB_H, frames.first().timeMs, 100)
                    tr?.let { it to com.primeraapp.vaistudio.core.Stabilizer.jitterReduction(lumas, STAB_W, STAB_H) }
                }
            }
            if (track == null) error("No pude leer suficientes cuadros de este video para analizarlo.")
            edit("Estabilizar") { TimelineOps.setStab(it, c.id, track.first) }
            _state.update { it.copy(message = "Listo: reduje ≈${(track.second * 100).toInt()} % de la agitación estimada (acercamiento ${(track.first.zoom * 100 - 100).toInt()} % para esconder bordes). Se ve al exportar.") }
        }
    }
    fun clearStab() = withSelected("Quitar estabilización") { t, id -> TimelineOps.setStab(t, id, null) }

    private companion object {
        const val MAX_STAB_MS = 90_000L
        const val CHUNK_MS = 2 * 60_000L   // envíos chicos (~0,7 MB): con poca señal se cortan menos y un corte solo repite 2 min
        const val STAB_W = 96
        const val STAB_H = 54
    }

    fun setSubtitlesHidden(hidden: Boolean) = edit(if (hidden) "Ocultar subtítulos" else "Mostrar subtítulos") { TimelineOps.setSubtitlesHidden(it, hidden) }

    fun setDuckMusic(on: Boolean) = edit("Bajar música con voz") { TimelineOps.setDuckMusic(it, on) }

    /** Mide dónde hay voz en la línea de tiempo y arma la curva que baja la música. Dentro de [runTask]. */
    private suspend fun duckEnvelope(t: Timeline): FloatArray {
        _state.update { it.copy(busy = Busy("Buscando dónde hay voz…")) }
        val cache = HashMap<String, FloatArray>()
        val uris = (t.clips.map { it.uri } + listOfNotNull(t.audioOverride?.uri) + t.tracks.filter { it.kind == TrackKind.VOICE }.map { it.uri }).distinct()
        withContext(Dispatchers.Default) {
            for ((n, u) in uris.withIndex()) cache[u] = try {
                SilenceAnalyzer.levels(app, Uri.parse(u), { !job!!.isActive }) { p -> _state.update { s -> s.copy(busy = s.busy?.copy(progress = (n + p) / uris.size)) } }
            } catch (e: PcmDecoder.NoAudioException) { FloatArray(0) }
        }
        return com.primeraapp.vaistudio.core.Ducking.envelope(com.primeraapp.vaistudio.core.Ducking.voiceMask(com.primeraapp.vaistudio.core.Ducking.voiceLevels(t) { cache[it] ?: FloatArray(0) }))
    }
}
