package app

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import com.primeraapp.vaistudio.ai.TranscriptionClient
import com.primeraapp.vaistudio.ai.Usage
import com.primeraapp.vaistudio.ai.AssistantAction as A
import com.primeraapp.vaistudio.core.*
import com.primeraapp.vaistudio.projects.ProjectMeta
import com.primeraapp.vaistudio.projects.ProjectStore
import com.primeraapp.vaistudio.projects.TimelineJson
import kotlinx.coroutines.*
import org.json.JSONObject
import java.awt.FileDialog
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class Page(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home), PROJECTS("Proyectos", Icons.Rounded.FolderOpen), EDITOR("Editor", Icons.Rounded.ContentCut),
    LIBRARY("Biblioteca", Icons.Rounded.PermMedia), COMPARE("Comparar", Icons.Rounded.Compare),
    QUEUE("Exportaciones", Icons.Rounded.Download), BATCH("Lote", Icons.Rounded.DynamicFeed),
    AI("Inteligencia artificial", Icons.Rounded.AutoAwesome), SETTINGS("Ajustes", Icons.Rounded.Settings),
}

class QJob(val id: Int, val name: String, val req: ExportRequest) {
    var status by mutableStateOf("En cola")   // En cola · Exportando · Listo · Error · Cancelado
    var progress by mutableStateOf(0f)
    var error by mutableStateOf<String?>(null)
    @Volatile var cancel = false
}
class BatchItem(val name: String) { var status by mutableStateOf("Pendiente") }

class Confirm(val title: String, val text: String, val action: String, val run: () -> Unit)

/** Todo el estado de la aplicación. La línea de tiempo es la misma (inmutable, con deshacer/rehacer) que usa la app de Android. */
class AppState(private val scope: CoroutineScope) {
    var settings by mutableStateOf(Settings.load())
    private val store = ProjectStore(DesktopPaths.projects)

    var page by mutableStateOf(Page.HOME)
    var history by mutableStateOf(History(Timeline()))
    val tl: Timeline get() = history.present
    var projectId by mutableStateOf<String?>(null)
    var projectName by mutableStateOf("Proyecto sin título")
    private var presetKey: String? = null
    var savedTimeline by mutableStateOf(Timeline())
    var savedAt by mutableStateOf(0L)
    val dirty get() = tl != savedTimeline

    var selectedClipId by mutableStateOf<String?>(null)
    var selectedCueId by mutableStateOf<String?>(null)
    var playheadMs by mutableStateOf(0L)

    var projects by mutableStateOf(listOf<ProjectMeta>())
    var toast by mutableStateOf<Pair<String, String>?>(null)
    var confirm by mutableStateOf<Confirm?>(null)
    var busy by mutableStateOf<String?>(null)

    var ffmpeg by mutableStateOf(Ffmpeg.find(settings.ffmpegDir))
    var serviceOk by mutableStateOf<Boolean?>(null)
    var usage by mutableStateOf<Usage?>(null)
    var serviceMessage by mutableStateOf<String?>(null)

    val hasService get() = settings.serviceUrl.isNotBlank() && settings.token.isNotBlank()

    init { refreshProjects() }

    // ---------- avisos ----------
    fun say(text: String, kind: String = "info") { toast = text to kind }

    // ---------- ajustes ----------
    fun updateSettings(s: Settings) { settings = s; runCatching { s.save() }; ffmpeg = Ffmpeg.find(s.ffmpegDir) }

    // ---------- proyectos ----------
    fun refreshProjects() { scope.launch { projects = withContext(Dispatchers.IO) { runCatching { store.list() }.getOrDefault(emptyList()) } } }

    fun newProject(name: String = "Proyecto " + java.text.SimpleDateFormat("d MMM HH:mm").format(java.util.Date())) {
        val id = store.create(name)
        open(id, Timeline(), name, null); page = Page.EDITOR; refreshProjects()
    }

    fun openProject(id: String) {
        val p = store.load(id) ?: run { say("No pude abrir ese proyecto.", "error"); return }
        open(id, p.timeline, p.meta.name, p.presetKey)
        savedAt = p.meta.updatedAt
        if (p.fromBackup) say("El archivo estaba dañado: abrí la copia de seguridad.", "warn")
        page = Page.EDITOR
        if (p.meta.name.startsWith("Reel ")) exportFormat = ExportFormat.VERTICAL
    }

    private fun open(id: String, t: Timeline, name: String, preset: String?) {
        projectId = id; projectName = name; presetKey = preset; history = History(t); savedTimeline = t; savedAt = System.currentTimeMillis()
        selectedClipId = t.clips.firstOrNull()?.id; selectedCueId = null; playheadMs = 0
    }

    fun save(quiet: Boolean = false) {
        if (projectId == null) { projectId = store.create(projectName) }
        runCatching { store.save(projectId!!, projectName, tl, presetKey) }
            .onSuccess { savedTimeline = tl; savedAt = System.currentTimeMillis(); refreshProjects(); saveExtras(); if (!quiet) say("Proyecto guardado.", "ok") }
            .onFailure { say("No pude guardar: ${it.message}", "error") }
    }

    fun rename(name: String) { if (name.isNotBlank()) { projectName = name.trim(); projectId?.let { runCatching { store.save(it, projectName, savedTimeline, presetKey) }; refreshProjects() } } }
    fun deleteProject(id: String) { store.delete(id); if (id == projectId) { projectId = null; history = History(Timeline()); savedTimeline = Timeline() }; refreshProjects() }
    fun duplicateProject(id: String) { store.duplicate(id); refreshProjects(); say("Proyecto duplicado.", "ok") }
    fun setStatus(id: String, status: String) { store.setStatus(id, status); refreshProjects() }

    /** Abre un proyecto compartido desde la app de Android («Compartir proyecto»: solo las ediciones, sin los videos). */
    fun importProjectJson() {
        val f = pickFile("Abrir proyecto de Video AI Studio (.json)", true, listOf("json")) ?: return
        runCatching {
            val o = JSONObject(f.readText())
            val tlJson = o.optJSONObject("timeline") ?: o
            val t = TimelineJson.fromJson(tlJson)
            val name = o.optString("name").ifBlank { f.nameWithoutExtension }
            val id = store.create(name); store.save(id, name, t, o.optString("presetKey").ifBlank { null }); refreshProjects()
            open(id, t, name, null); page = Page.EDITOR
            say("Proyecto «$name» abierto: ${t.clips.size} clips, ${t.subtitles.size} subtítulos. Los videos no viajan con el archivo: usa «Ubicar video» para enlazarlos.", "ok")
        }.onFailure { say("Ese archivo no es un proyecto válido.", "error") }
    }

    fun exportProjectJson() {
        val f = pickFile("Guardar proyecto como…", false, listOf("json"), "$projectName.json") ?: return
        runCatching { f.writeText(TimelineJson.toJson(tl).toString(2)); say("Proyecto guardado en ${f.name}.", "ok") }.onFailure { say("No pude escribir el archivo.", "error") }
    }

    // ---------- edición ----------
    fun edit(label: String, f: (Timeline) -> Timeline) { history = history.push(f(tl), label) }
    fun undo() { history = history.undo(); fixSelection() }
    fun redo() { history = history.redo(); fixSelection() }
    private fun fixSelection() { if (tl.clips.none { it.id == selectedClipId }) selectedClipId = tl.clips.firstOrNull()?.id; playheadMs = playheadMs.coerceAtMost(tl.totalMs) }

    val selectedClip get() = tl.clips.firstOrNull { it.id == selectedClipId }
    fun seek(ms: Long) { if (playing) stopPlay(); playheadMs = ms.coerceIn(0, tl.totalMs); tl.locate(playheadMs)?.let { selectedClipId = it.clip.id } }

    fun moveClip(id: String, delta: Int) {
        val i = tl.clips.indexOfFirst { it.id == id }; if (i < 0) return
        edit("Mover clip") { TimelineOps.move(it, id, i + delta) }; selectedClipId = id
    }
    fun removeClip(id: String) {
        val i = tl.clips.indexOfFirst { it.id == id }
        edit("Eliminar clip") { TimelineOps.remove(it, id) }
        selectedClipId = tl.clips.getOrNull(i.coerceAtMost(tl.clips.lastIndex))?.id; playheadMs = playheadMs.coerceAtMost(tl.totalMs)
    }
    fun duplicateClip(id: String) = edit("Duplicar clip") { TimelineOps.duplicate(it, id) }
    fun splitAtPlayhead() { if (tl.clips.isEmpty()) return; edit("Dividir") { TimelineOps.splitAt(it, playheadMs) } }

    // ---------- videos ----------
    fun addVideos() {
        val ff = ffmpeg ?: run { say("Para leer videos hace falta FFmpeg. Ve a Ajustes → FFmpeg.", "warn"); return }
        val files = pickFiles("Agregar videos", listOf("mp4", "mov", "mkv", "avi", "webm", "m4v"))
        if (files.isEmpty()) return
        scope.launch {
            busy = "Leyendo ${files.size} video(s)…"
            val clips = withContext(Dispatchers.IO) { files.mapNotNull { f -> ff.probe(f)?.let { i -> f to i } } }
            clips.forEach { (f, i) ->
                edit("Agregar ${f.name}") { t -> TimelineOps.add(t, TimelineClip(assetId = UUID.randomUUID().toString(), uri = f.toURI().toString(), name = f.name, sourceDurationMs = i.durationMs, rotation = i.rotation)) }
            }
            if (selectedClipId == null) selectedClipId = tl.clips.firstOrNull()?.id
            busy = null
            say(if (clips.size == files.size) "${clips.size} video(s) agregado(s)." else "Agregué ${clips.size} de ${files.size}: los demás no se pudieron leer.", if (clips.isNotEmpty()) "ok" else "error")
        }
    }

    fun clipFile(c: TimelineClip): File? = runCatching {
        if (c.uri.startsWith("file:")) File(java.net.URI(c.uri)) else File(c.uri)
    }.getOrNull()?.takeIf { it.isFile }

    /** Enlaza el video de un clip con un archivo de este equipo (útil con proyectos que vienen del teléfono). Cambia todos los clips del mismo origen. */
    fun relink(c: TimelineClip) {
        val f = pickFile("Ubicar «${c.name}»", true, listOf("mp4", "mov", "mkv", "avi", "webm", "m4v")) ?: return
        edit("Ubicar video") { t -> t.copy(clips = t.clips.map { if (it.uri == c.uri) it.copy(uri = f.toURI().toString()) else it }) }
        say("Video enlazado: ${f.name}.", "ok")
    }

    // ---------- subtítulos ----------
    fun importSrt() {
        val f = pickFile("Importar subtítulos (.srt)", true, listOf("srt")) ?: return
        val cues = runCatching { Srt.parse(f.readText()) }.getOrDefault(emptyList())
        if (cues.isEmpty()) say("No encontré subtítulos válidos en ese archivo.", "error") else { edit("Importar subtítulos") { TimelineOps.setSubtitles(it, cues) }; say("${cues.size} subtítulos importados.", "ok") }
    }
    fun exportSrt() {
        if (tl.subtitles.isEmpty()) { say("No hay subtítulos para exportar.", "warn"); return }
        val f = pickFile("Exportar subtítulos", false, listOf("srt"), "$projectName.srt") ?: return
        runCatching { f.writeText(Srt.format(tl.subtitles)); say("Subtítulos exportados.", "ok") }.onFailure { say("No pude escribir el archivo.", "error") }
    }
    fun addCueAtPlayhead() {
        val s = playheadMs; val e = (s + 2_500).coerceAtMost(maxOf(tl.totalMs, s + 1_000))
        val cue = SubtitleCue(startMs = s, endMs = e, text = "Nuevo subtítulo")
        edit("Agregar subtítulo") { TimelineOps.setSubtitles(it, it.subtitles + cue) }; selectedCueId = cue.id
    }
    fun shiftSubtitles(deltaMs: Long) { if (tl.subtitles.isNotEmpty()) edit("Mover subtítulos") { SubtitleSync.shift(it, deltaMs) } }

    // ---------- servicio de IA ----------
    fun client() = TranscriptionClient(settings.serviceUrl.trim(), settings.token.trim())

    fun testService() {
        if (!hasService) { say("Primero escribe la dirección y el código del servicio en Ajustes.", "warn"); return }
        scope.launch {
            busy = "Conectando con el servicio…"
            val r = withContext(Dispatchers.IO) { runCatching { client().usage() } }
            busy = null
            r.onSuccess { usage = it; serviceOk = true; serviceMessage = null; say("Servicio conectado.", "ok") }
                .onFailure { usage = null; serviceOk = false; serviceMessage = it.message ?: "No pude conectar."; say(serviceMessage!!, "error") }
        }
    }

    // ---------- subtítulos con IA ----------
    var aiSubsBusy by mutableStateOf(false)
    var aiLang by mutableStateOf("es")
    var aiVerbatim by mutableStateOf(false)
    private val transcribeCache = com.primeraapp.vaistudio.projects.TranscribeCache(File(DesktopPaths.root, "transcripcion_en_curso.json"))
    fun generateSubtitles() {
        val ff = ffmpeg ?: run { say("Para sacar el audio hace falta FFmpeg (Ajustes).", "warn"); return }
        if (!hasService) { say("Primero configura la dirección y el código del servicio en Ajustes.", "warn"); return }
        if (tl.clips.isEmpty()) { say("Agrega un video primero.", "warn"); return }
        tl.clips.firstOrNull { clipFile(it) == null }?.let { say("No encuentro «${it.name}». Usa «Ubicar video».", "error"); return }
        val snapshot = tl; val cl = client()
        aiSubsBusy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching {
                AiSubs.run(ff, snapshot, aiLang, aiVerbatim, transcribeCache, { clipFile(it) }, { f, d -> cl.transcribe(f, "audio/mp4", aiLang, d, aiVerbatim) }, { busy = it })
            } }
            busy = null; aiSubsBusy = false
            r.onSuccess { cues -> edit("Subtítulos con IA") { TimelineOps.setSubtitles(it, cues) }; say("${cues.size} subtítulos generados. Revísalos y corrige lo que haga falta.", "ok") }
                .onFailure { say(it.message ?: "No pude generar los subtítulos.", "error") }
        }
    }

    // ---------- reproducción ----------
    var playing by mutableStateOf(false)
    private val audio = AudioPlayer()
    private var playJob: Job? = null
    fun togglePlay() {
        if (playing) { stopPlay(); return }
        if (tl.clips.isEmpty()) return
        val ff = ffmpeg ?: run { say("Para reproducir hace falta FFmpeg (Ajustes).", "warn"); return }
        if (tl.clips.any { clipFile(it) == null }) { say("Falta algún video: usa «Ubicar video».", "error"); return }
        if (playheadMs >= tl.totalMs - 100) playheadMs = 0
        playing = true
        audio.start(ff, tl, playheadMs) { clipFile(it) }
        val t0 = System.nanoTime(); val p0 = playheadMs
        playJob = scope.launch {
            var warned = false
            while (playing) {
                delay(100)
                val next = p0 + (System.nanoTime() - t0) / 1_000_000
                if (next >= tl.totalMs) { playheadMs = tl.totalMs; break }
                playheadMs = next; tl.locate(next)?.let { selectedClipId = it.clip.id }
                if (!warned && audio.failed != null) { warned = true; say(audio.failed!!, "warn") }
            }
            stopPlay()
        }
    }
    fun stopPlay() { playing = false; playJob?.cancel(); audio.stop() }

    // ---------- audio (música / voz) ----------
    fun addTrack(kind: TrackKind) {
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        val f = pickFile(if (kind == TrackKind.MUSIC) "Elegir música (tuya o de uso comercial)" else "Elegir grabación de voz", true, listOf("mp3", "m4a", "wav", "aac", "ogg", "flac", "mp4")) ?: return
        val d = ff.probeAudioMs(f) ?: run { say("No pude leer ese audio.", "error"); return }
        edit("Agregar ${if (kind == TrackKind.MUSIC) "música" else "voz"}") { TimelineOps.addTrack(it, AudioTrack(kind = kind, uri = f.toURI().toString(), name = f.name, durationMs = d, volume = if (kind == TrackKind.MUSIC) 0.25f else 1f, startMs = playheadMs.takeIf { kind == TrackKind.VOICE } ?: 0L)) }
        say("Agregado: ${f.name}. Usa música que puedas usar comercialmente.", "ok")
    }

    // ---------- imágenes IA ----------
    var imgBusy by mutableStateOf(false)
    fun generateImage(prompt: String, aspect: String) {
        if (!hasService) { say("Configura el servicio en Ajustes.", "warn"); return }
        if (prompt.isBlank()) { say("Describe la imagen.", "warn"); return }
        val cl = client(); val start = playheadMs
        imgBusy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching {
                val bytes = cl.image(prompt.trim().take(400), aspect)
                val dir = File(DesktopPaths.root, "imagenes").also { it.mkdirs() }
                File(dir, "img_${System.currentTimeMillis()}.png").also { it.writeBytes(bytes) }
            } }
            imgBusy = false
            r.onSuccess { f ->
                val ratio = when (aspect) { "16:9" -> 16f / 9f; "21:9" -> 21f / 9f; else -> 1f }
                edit("Imagen IA") { it.copy(images = it.images + ImageOverlay(uri = f.toURI().toString(), startMs = start, endMs = minOf(start + 4000, maxOf(it.totalMs, start + 1000)), widthFraction = 0.72f, yFraction = 0.74f, prompt = prompt.trim(), aspect = ratio)) }
                say("Imagen agregada en la posición actual. Puedes moverla y cambiar sus tiempos.", "ok")
            }.onFailure { say(it.message ?: "No pude generar la imagen.", "error") }
        }
    }

    // ---------- asistente ----------
    var plan by mutableStateOf<com.primeraapp.vaistudio.ai.AssistantPlan?>(null)
    var assistBusy by mutableStateOf(false)
    fun askAssistant(text: String) {
        if (!hasService) { say("Configura el servicio en Ajustes.", "warn"); return }
        if (text.isBlank() || tl.clips.isEmpty()) { say("Escribe qué quieres y agrega un video.", "warn"); return }
        val cl = client(); val t = tl
        assistBusy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { cl.assistant(text.take(600), t.totalMs, t.clips.size, t.subtitles.isNotEmpty()) } }
            assistBusy = false
            r.onSuccess { plan = it }.onFailure { say(it.message ?: "No pude consultar al asistente.", "error") }
        }
    }
    fun applyPlan() {
        val p = plan ?: return; plan = null
        scope.launch {
            val done = mutableListOf<String>(); val failed = mutableListOf<String>()
            for (a in p.actions) {
                busy = a.describe().take(60) + "…"
                try { done += withContext(Dispatchers.IO) { runAction(a) } } catch (e: Exception) { failed += "${a.describe()}: ${e.message ?: "falló"}" }
            }
            busy = null; playheadMs = playheadMs.coerceAtMost(tl.totalMs)
            say(buildString { append("Hecho ${done.size} de ${p.actions.size}. Puedes deshacer paso a paso."); failed.forEach { append("\n✗ ").append(it) } }, if (failed.isEmpty()) "ok" else "warn")
        }
    }
    private suspend fun runAction(a: com.primeraapp.vaistudio.ai.AssistantAction): String {
        return when (a) {
            is A.RemoveSilences -> removeSilences(a.sensitivity, a.minSilenceMs)
            is A.TrimToDuration -> { edit("Asistente: duración") { TimelineOps.trimToDuration(it, a.seconds * 1000L) }; "Duración limitada a ${a.seconds} s" }
            is A.SetSpeed -> { edit("Asistente: velocidad") { t -> t.clips.fold(t) { acc, c -> TimelineOps.setSpeed(acc, c.id, a.speed) } }; "Velocidad ${a.speed}x" }
            is A.SetVolume -> { edit("Asistente: volumen") { t -> t.clips.fold(t) { acc, c -> TimelineOps.setVolume(acc, c.id, a.volume) } }; "Volumen ${(a.volume * 100).toInt()} %" }
            A.MuteOriginal -> { edit("Asistente: silenciar") { t -> t.clips.fold(t) { acc, c -> TimelineOps.setMuted(acc, c.id, true) } }; "Audio original silenciado" }
            is A.SetFormat -> { exportFormat = if (a.format == "horizontal_1080") ExportFormat.HORIZONTAL else ExportFormat.VERTICAL; a.describe() }
            A.AddSubtitles -> { generateSubtitles(); "Subtítulos: se generan en segundo plano (revisa la pestaña Subtítulos)" }
            is A.SubtitleStyleChange -> {
                edit("Asistente: estilo de subtítulos") { t ->
                    val st = t.subtitleStyle
                    val (fg, bg) = when (a.style) { "rojo" -> 0xFFFFFFFFL to 0xFFE53935L; "negro" -> 0xFFFFFFFFL to 0xFF000000L; "blanco" -> 0xFF000000L to 0xFFFFFFFFL; "amarillo" -> 0xFF000000L to 0xFFFFD400L; else -> st.textColor to st.bgColor }
                    val px = when (a.size) { "pequeño" -> 48; "medio" -> 60; "grande" -> 76; else -> st.sizePx }
                    t.copy(subtitleStyle = st.copy(textColor = fg, bgColor = bg, sizePx = px))
                }; a.describe()
            }
            is A.AddText -> {
                val total = tl.totalMs; val start = (a.startSec * 1000).toLong()
                if (start >= total) error("el video dura ${"%.1f".format(total / 1000.0)} s; el texto empieza después")
                val y = when (a.position) { "top" -> 0.16f; "bottom" -> 0.62f; else -> 0.4f }
                edit("Asistente: texto") { it.copy(texts = it.texts + TextOverlay(text = a.text, startMs = start, endMs = minOf((a.endSec * 1000).toLong(), total), yFraction = y)) }
                "Texto \"${a.text}\""
            }
        }
    }

    /** Quita las pausas: FFmpeg detecta silencios en cada clip y el clip se parte en los tramos con voz. */
    fun removeSilences(sensitivity: Float, minMs: Long): String {
        val ff = ffmpeg ?: error("hace falta FFmpeg")
        val (n, removed) = cutSilences(ff, tl, { clipFile(it) }, sensitivity, minMs)
        if (removed <= 0) return "Silencios: no encontré pausas que cortar"
        edit("Quitar silencios") { n }
        selectedClipId = tl.clips.firstOrNull()?.id
        return "Quité ${"%.1f".format(removed / 1000.0)} s de pausas (los subtítulos ya hechos pueden quedar desfasados: genéralos después)"
    }

    // ---------- reels ----------
    var reelPicks by mutableStateOf<List<com.primeraapp.vaistudio.ai.ReelPick>>(emptyList())
    var reelSelected by mutableStateOf(setOf<Int>())
    var reelCount by mutableStateOf(5)
    var reelSec by mutableStateOf(45)
    var reelHook by mutableStateOf(true)
    var reelsBusy by mutableStateOf(false)

    fun findReels() {
        if (!hasService) { say("Primero configura el servicio en Ajustes.", "warn"); return }
        if (tl.subtitles.isEmpty()) { say("Primero genera o importa los subtítulos: la IA elige los reels por lo que se dice.", "warn"); return }
        val snap = tl; val cl = client()
        reelsBusy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { cl.reels(snap.subtitles, reelCount, reelSec, snap.totalMs, aiLang) } }
            reelsBusy = false
            r.onSuccess { reelPicks = it; reelSelected = it.indices.toSet(); say(if (it.isEmpty()) "La IA no encontró tramos buenos. Prueba con otra duración." else "${it.size} reels propuestos. Elige y crea los proyectos.", if (it.isEmpty()) "warn" else "ok") }
                .onFailure { say(it.message ?: "No pude pedir los reels.", "error") }
        }
    }

    /** Crea un proyecto vertical por tramo. Los tramos son de la línea de tiempo actual (con sus subtítulos y estilo). */
    fun createReelProjects(windows: List<Triple<Long, Long, String>>) {
        if (windows.isEmpty()) return
        val base = projectName.ifBlank { "Video" }
        val n0 = projects.count { it.name.startsWith("Reel ") }
        windows.forEachIndexed { i, (from, to, title) ->
            val name = "Reel ${n0 + i + 1} – " + title.ifBlank { base }
            val id = store.create(name)
            var t = TimelineOps.setFitAll(TimelineOps.reel(tl, from, to), 0f)
            if (reelHook && title.isNotBlank() && t.totalMs > 1_500) t = TimelineOps.addText(t, TextOverlay(text = title.take(60), startMs = 0, endMs = minOf(3_000L, t.totalMs), yFraction = 0.2f))
            store.save(id, name, t, "Vertical1080")
        }
        refreshProjects(); say("${windows.size} reel(s) creados en Proyectos (verticales).", "ok")
    }
    fun clipToReel(c: TimelineClip) {
        val start = tl.startOf(tl.clips.indexOf(c))
        createReelProjects(listOf(Triple(start, start + c.durationMs, c.name.substringBeforeLast('.'))))
    }

    // ---------- exportación ----------
    var exportOpen by mutableStateOf(false)
    var exportFormat by mutableStateOf(ExportFormat.VERTICAL)
    var exportProgress by mutableStateOf<Float?>(null)
    private var exportCancel = false
    fun preview() {
        val ff = ffmpeg ?: run { say("Para la vista previa hace falta FFmpeg (Ajustes).", "warn"); return }
        if (tl.clips.isEmpty()) { say("Agrega un video primero.", "warn"); return }
        tl.clips.firstOrNull { clipFile(it) == null }?.let { say("No encuentro «${it.name}». Usa «Ubicar video».", "error"); return }
        val out = File(System.getProperty("java.io.tmpdir"), "vais_vista_previa.mp4")
        val req = ExportRequest(tl, exportFormat, out, { clipFile(it) }, { ff.hasAudio(it) }, draft = true, blurFit = settings.blurFit)
        exportCancel = false; exportProgress = 0f; exportOpen = true
        scope.launch {
            val err = withContext(Dispatchers.IO) { Exporter.run(ff, req, { exportProgress = it }, { exportCancel }) }
            exportProgress = null; exportOpen = false
            if (err == null) runCatching { java.awt.Desktop.getDesktop().open(out) }.onFailure { say("Listo, pero no pude abrirlo: $out", "warn") } else say(err.lines().take(6).joinToString("\n"), "error")
        }
    }
    fun cancelExport() { exportCancel = true }
    fun startExport() {
        val ff = ffmpeg ?: run { say("Para exportar hace falta FFmpeg (Ajustes).", "warn"); return }
        if (tl.clips.isEmpty()) { say("Agrega al menos un video para exportar.", "warn"); return }
        val missing = tl.clips.firstOrNull { clipFile(it) == null }
        if (missing != null) { say("No encuentro «${missing.name}». Usa «Ubicar video» en el panel de clips.", "error"); return }
        val out = pickFile("Guardar video", false, listOf("mp4"), "$projectName.mp4") ?: return
        val target = if (out.name.lowercase().endsWith(".mp4")) out else File(out.parentFile, out.name + ".mp4")
        enqueue(projectName, tl, exportFormat, target)
        exportOpen = false; say("«$projectName» está en la cola de exportación. Puedes seguir editando.", "ok")
    }

    // ---------- cola de exportación ----------
    val queue = mutableStateListOf<QJob>()
    private var qSeq = 0
    private var qWorker: Job? = null
    fun enqueue(name: String, t: Timeline, format: ExportFormat, target: File) {
        val ff = ffmpeg ?: return
        val req = ExportRequest(t, format, target, { clipFile(it) }, { ff.hasAudio(it) }, blurFit = settings.blurFit, logo = logoSpec())
        queue += QJob(++qSeq, name, req)
        if (qWorker?.isActive != true) qWorker = scope.launch {
            while (true) {
                val j = queue.firstOrNull { it.status == "En cola" } ?: break
                j.status = "Exportando"
                val err = withContext(Dispatchers.IO) { Exporter.runParts(ff, j.req, File(DesktopPaths.root, "export_partes"), { j.progress = it }, { j.cancel }) }
                when { err == null -> { j.status = "Listo"; j.progress = 1f; settings.copyDir.takeIf { it.isNotBlank() }?.let { d -> runCatching { File(d).mkdirs(); j.req.out.copyTo(File(d, j.req.out.name), true) } } }; j.cancel -> j.status = "Cancelado"; else -> { j.status = "Error"; j.error = err } }
            }
        }
    }
    fun cancelJob(j: QJob) { if (j.status == "En cola") j.status = "Cancelado" else if (j.status == "Exportando") j.cancel = true }
    fun clearFinishedJobs() { queue.removeAll { it.status in setOf("Listo", "Error", "Cancelado") } }

    /** Exporta todos los proyectos «Reel …» a una carpeta (verticales, con nombre ordenado). */
    fun exportAllReels() {
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        val reels = projects.filter { it.name.startsWith("Reel ") && it.status != "discarded" }
        if (reels.isEmpty()) { say("No hay proyectos «Reel …» para exportar.", "warn"); return }
        val dir = pickFolder("Carpeta donde guardar los reels") ?: return
        var n = 0; val skipped = mutableListOf<String>()
        reels.sortedBy { it.name }.forEach { m ->
            val lp = store.load(m.id) ?: return@forEach
            val miss = lp.timeline.clips.firstOrNull { clipFile(it) == null }
            if (miss != null) { skipped += "${m.name} (falta «${miss.name}»)"; return@forEach }
            val file = File(dir, m.name.replace(Regex("[^\\p{L}\\p{N} _.-]"), "_").take(80) + ".mp4")
            enqueue(m.name, lp.timeline, ExportFormat.VERTICAL, file); n++
        }
        page = Page.QUEUE
        say("$n reel(s) en la cola.${if (skipped.isNotEmpty()) " No se pudieron: " + skipped.joinToString("; ") else ""}", if (skipped.isEmpty()) "ok" else "warn")
    }

    // ---------- lote ----------
    val batch = mutableStateListOf<BatchItem>()
    var batchRunning by mutableStateOf(false)
    var batchSubs by mutableStateOf(true)
    var batchSilence by mutableStateOf(false)
    var batchStyle by mutableStateOf(true)
    fun runBatch() {
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        if (batchSubs && !hasService) { say("Para subtítulos con IA configura el servicio en Ajustes.", "warn"); return }
        val files = pickFiles("Elegir los videos del lote", listOf("mp4", "mov", "mkv", "avi", "webm", "m4v")); if (files.isEmpty()) return
        val outDir = pickFolder("Carpeta donde guardar los videos terminados") ?: return
        val style = tl.subtitleStyle; val cl = if (hasService) client() else null
        batch.clear(); files.forEach { batch += BatchItem(it.name) }; batchRunning = true
        scope.launch {
            files.forEachIndexed { i, f ->
                val it = batch[i]
                try {
                    it.status = "Leyendo…"
                    val info = withContext(Dispatchers.IO) { ff.probe(f) } ?: error("no se pudo leer")
                    var t = Timeline(clips = listOf(TimelineClip(assetId = UUID.randomUUID().toString(), uri = f.toURI().toString(), name = f.name, sourceDurationMs = info.durationMs, rotation = info.rotation)))
                    if (batchStyle) t = t.copy(subtitleStyle = style)
                    if (batchSilence) { it.status = "Quitando silencios…"; t = withContext(Dispatchers.IO) { cutSilences(ff, t, { clipFile(it) }, 0.5f, 600).first } }
                    if (batchSubs) {
                        it.status = "Subtítulos con IA…"
                        val snap = t
                        val cues = withContext(Dispatchers.IO) { AiSubs.run(ff, snap, aiLang, aiVerbatim, com.primeraapp.vaistudio.projects.TranscribeCache(File(DesktopPaths.root, "transcripcion_lote.json")), { clipFile(it) }, { a, d -> cl!!.transcribe(a, "audio/mp4", aiLang, d, aiVerbatim) }, { m -> it.status = m }) }
                        t = TimelineOps.setSubtitles(t, cues)
                    }
                    enqueue(f.nameWithoutExtension, t, exportFormat, File(outDir, f.nameWithoutExtension + "-listo.mp4"))
                    it.status = "En la cola de exportación"
                } catch (e: Exception) { it.status = "Error: ${e.message ?: "falló"}" }
            }
            batchRunning = false; say("Lote preparado. Mira el avance en Exportaciones.", "ok")
        }
    }

    // ---------- plantillas de anuncio ----------
    var safeZones by mutableStateOf(true)
    fun applyAd(hook: String, offer: String, cta: String) {
        if (hook.isBlank() && offer.isBlank() && cta.isBlank()) { say("Escribe al menos un texto (gancho, oferta o llamado).", "warn"); return }
        edit("Plantilla de anuncio") { AdTemplate.apply(it, hook, offer, cta) }; say("Textos colocados en las zonas seguras.", "ok")
    }

    // ---------- Fase 5 ----------
    // selección múltiple
    var multi by mutableStateOf(false)
    var selectedIds by mutableStateOf(setOf<String>())
    fun toggleSel(id: String) { selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id }
    fun groupIds(): Set<String> = if (multi && selectedIds.isNotEmpty()) selectedIds else setOfNotNull(selectedClipId)
    fun groupDelete() { val ids = groupIds(); if (ids.isEmpty()) return; confirm = Confirm("Eliminar clips", "¿Quitar ${ids.size} clip(s) de la línea de tiempo? Puedes deshacerlo con Ctrl+Z.", "Eliminar") { edit("Eliminar clips") { GroupOps.delete(it, ids) }; selectedIds = emptySet() } }
    fun groupSpeed(v: Float) = edit("Velocidad de grupo") { GroupOps.speed(it, groupIds(), v) }
    fun groupVolume(v: Float) = edit("Volumen de grupo") { GroupOps.volume(it, groupIds(), v) }
    fun groupMute(m: Boolean) = edit("Silenciar grupo") { GroupOps.muted(it, groupIds(), m) }
    fun groupMove(toStart: Boolean) = edit("Mover grupo") { GroupOps.moveToEdge(it, groupIds(), toStart) }

    // marcadores
    fun addMarker(name: String = "") { if (tl.clips.isEmpty()) return; edit("Marcador") { MarkerOps.add(it, playheadMs, name) } }
    fun removeMarker(id: String) = edit("Quitar marcador") { MarkerOps.remove(it, id) }
    fun splitAtMarkers() { if (tl.markers.isEmpty()) return; edit("Cortar en marcadores") { MarkerOps.splitAtMarkers(it) }; say("Cortado en ${tl.markers.size} marcador(es).", "ok") }

    // copiar / pegar estilo, rampa de velocidad
    var styleClip by mutableStateOf<ClipStyle?>(null)
    fun copyStyle(c: TimelineClip) { styleClip = StyleOps.copy(c); say("Estilo copiado de «${c.name}».", "ok") }
    fun pasteStyle(all: Boolean) { val s = styleClip ?: return; val ids = if (all) tl.clips.map { it.id }.toSet() else groupIds(); edit("Pegar estilo") { StyleOps.paste(it, s, ids) }; say("Estilo pegado en ${ids.size} clip(s).", "ok") }
    fun rampSpeed(c: TimelineClip, from: Float, to: Float) {
        val before = tl.clips.size; edit("Rampa de velocidad") { RampOps.ramp(it, c.id, from, to) }
        if (tl.clips.size == before) say("El clip es muy corto para una rampa.", "warn") else { selectedClipId = tl.clips.firstOrNull { x -> x.uri == c.uri }?.id; say("Rampa aplicada: el clip quedó en ${tl.clips.size - before + 1} tramos.", "ok") }
    }

    // anuncio completo
    var adWarnings by mutableStateOf(listOf<String>())
    fun buildAd(spec: AdSpec) { val r = AdBuilder.build(tl, spec); adWarnings = r.warnings; if (r.timeline !== tl) { edit("Armar anuncio") { r.timeline }; say("Anuncio armado con tus datos. Revisa los textos en la pestaña Texto.", "ok") } else say(r.warnings.firstOrNull() ?: "Nada que armar.", "warn") }

    // variantes A/B
    fun exportVariants(angle: String, hooks: List<String>, reorder: Boolean) {
        if (ffmpeg == null) { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        val vs = Variants.make(tl, angle, hooks, reorder)
        if (vs.isEmpty()) { say("Escribe al menos un gancho (uno por línea).", "warn"); return }
        val dir = pickFolder("Carpeta donde guardar las variantes") ?: return
        vs.forEach { enqueue(it.name, it.timeline, exportFormat, File(dir, it.name + ".mp4")) }
        say("${vs.size} variantes en la cola de exportación (página «Exportaciones»).", "ok")
    }

    // revisión a fondo
    var reviewing by mutableStateOf(false)
    var review by mutableStateOf<List<Review.Finding>?>(null)
    fun runReview() {
        val ff = ffmpeg; val t = tl
        reviewing = true; review = null
        scope.launch {
            val mean = mutableMapOf<String, Double>(); val peak = mutableMapOf<String, Double>()
            withContext(Dispatchers.IO) { if (ff != null) t.clips.forEach { c -> if (!c.muted) clipFile(c)?.let { f -> ff.loudness(f, c.startMs, c.endMs)?.let { (m, p) -> mean[c.id] = m; peak[c.id] = p } } } }
            review = Review.check(t, { clipFile(it) == null }, mean, peak); reviewing = false
        }
    }

    // vista previa: copias livianas y efectos
    var fxPreview by mutableStateOf(true)
    val proxies = mutableStateMapOf<String, File>()
    private val proxyTried = mutableSetOf<String>()
    private val proxyQueue = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "proxy").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
    fun proxyFile(src: File) = File(DesktopPaths.root, "proxy/" + java.security.MessageDigest.getInstance("SHA-1").digest("${src.absolutePath}|${src.length()}|${src.lastModified()}".toByteArray()).joinToString("") { "%02x".format(it) }.take(20) + ".mp4")
    /** Archivo que se usa para el cuadro de la ventana: la copia liviana si existe; si no, el original (y se crea la copia en segundo plano). */
    fun previewSource(src: File): File {
        if (!settings.proxyOn) return src
        proxies[src.absolutePath]?.let { return it }
        val p = proxyFile(src)
        if (p.isFile) { proxies[src.absolutePath] = p; return p }
        val ff = ffmpeg ?: return src
        if (proxyTried.add(src.absolutePath)) proxyQueue.execute { if (ff.proxy(src, p)) scope.launch { proxies[src.absolutePath] = p } }
        return src
    }

    // hoja de contacto de lo exportado
    fun contactSheet() {
        val ff = ffmpeg ?: return
        val done = queue.filter { it.status == "Listo" && it.req.out.isFile }
        if (done.isEmpty()) { say("No hay exportaciones terminadas.", "warn"); return }
        val out = File(done.first().req.out.parentFile, "hoja-de-contacto.png")
        scope.launch {
            busy = "Armando la hoja de contacto…"
            val ok = withContext(Dispatchers.IO) { ff.contactSheet(done.map { it.req.out }, out) }
            busy = null
            if (ok) { say("Hoja de contacto guardada: ${out.name}", "ok"); runCatching { java.awt.Desktop.getDesktop().open(out) } } else say("No pude armar la hoja de contacto.", "error")
        }
    }

    // ---------- miniaturas y ondas ----------
    val thumbs = mutableStateMapOf<String, androidx.compose.ui.graphics.ImageBitmap?>()
    val waves = mutableStateMapOf<String, FloatArray>()
    fun clipKey(c: TimelineClip) = "${c.uri}|${c.startMs}|${c.endMs}"
    fun ensureMedia(c: TimelineClip) {
        val ff = ffmpeg ?: return; val file = clipFile(c) ?: return; val k = clipKey(c)
        if (!thumbs.containsKey(k)) { thumbs[k] = null; scope.launch { thumbs[k] = withContext(Dispatchers.IO) { ff.frame(file, c.startMs + (c.endMs - c.startMs) / 3, 240) } } }
        if (!waves.containsKey(k)) { waves[k] = FloatArray(0); scope.launch { waves[k] = withContext(Dispatchers.IO) { ff.waveform(file, c.startMs, c.endMs) } } }
    }
    /** Pico de volumen en un instante de la línea de tiempo (0 si aún no se calculó). */
    fun peakAt(tMs: Long): Float {
        val loc = tl.locate(tMs) ?: return 0f
        val w = waves[clipKey(loc.clip)] ?: return 0f
        val i = ((loc.offsetMs * loc.clip.speed) / 50).toInt()
        return w.getOrNull(i) ?: 0f
    }

    // ---------- mejora automática ----------
    fun autoEnhance(all: Boolean) {
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        val targets = if (all) tl.clips else listOfNotNull(selectedClip); if (targets.isEmpty()) return
        scope.launch {
            busy = "Analizando la imagen…"
            val res = withContext(Dispatchers.IO) { targets.associate { c -> c.id to clipFile(c)?.let { f -> ff.stats(f, c.startMs, c.endMs) }?.let { Enhance.suggest(it) } } }
            busy = null
            if (res.values.all { it == null }) { say("No pude analizar el video.", "error"); return@launch }
            edit("Mejorar iluminación") { t -> t.copy(clips = t.clips.map { c -> res[c.id]?.let { c.copy(color = it) } ?: c }) }
            say("Iluminación ajustada (brillo, contraste y color). Puedes afinarla en Color o deshacer con Ctrl+Z.", "ok")
        }
    }

    // ---------- versiones, copias y recuperación ----------
    fun saveExtras() {
        val id = projectId ?: return
        Versions.snapshot(id, projectName, tl); Versions.clearRecovery(id)
        if (settings.backupDir.isNotBlank()) Versions.backupTo(settings.backupDir, id, projectName, tl)
    }
    fun restoreVersion(f: File) { Versions.read(f)?.let { t -> edit("Restaurar versión") { t }; say("Versión restaurada: ${Versions.label(f)}. Puedes deshacer.", "ok") } ?: say("No pude leer esa versión.", "error") }
    fun checkRecovery() {
        val p = Versions.pendingRecoveries().firstOrNull { (id, _, t) -> store.load(id)?.timeline?.let { it != t } == true } ?: return
        confirm = Confirm("Recuperar cambios", "El programa se cerró sin guardar «${p.second}». ¿Recuperar esos cambios?", "Recuperar") { openProject(p.first); edit("Recuperar cambios") { p.third } }
        Versions.pendingRecoveries().filter { it.first != p.first }.forEach { Versions.clearRecovery(it.first) }
    }

    /** Tecla I (recortar el inicio del clip hasta aquí) / O (recortar su final desde aquí). */
    fun trimSelectedAtPlayhead(start: Boolean) {
        val loc = tl.locate(playheadMs) ?: return; val c = loc.clip
        val src = c.startMs + (loc.offsetMs * c.speed).toLong()
        edit(if (start) "Recortar inicio" else "Recortar final") { if (start) TimelineOps.trim(it, c.id, src, c.endMs) else TimelineOps.trim(it, c.id, c.startMs, src) }
        playheadMs = playheadMs.coerceAtMost(tl.totalMs)
    }

    // ---------- logo, plataformas y copia extra ----------
    var platform by mutableStateOf(Platform.META_REELS)
    fun logoSpec(): LogoSpec? = settings.logoPath.takeIf { settings.logoOn && it.isNotBlank() }?.let { File(it) }?.takeIf { it.isFile }?.let { LogoSpec(it, settings.logoCorner, settings.logoSize, settings.logoOpacity) }
    fun pickLogo() { pickFile("Elegir tu logo (PNG con fondo transparente)", true, listOf("png", "jpg", "jpeg", "webp"))?.let { updateSettings(settings.copy(logoPath = it.absolutePath, logoOn = true)); say("Logo elegido. Se pondrá al exportar.", "ok") } }

    // ---------- transiciones (fundidos entre clips, sin cambiar la duración) ----------
    fun setTransition(clipId: String, kind: String, ms: Long) {
        val i = tl.clips.indexOfFirst { it.id == clipId }; if (i < 0 || i >= tl.clips.lastIndex) return
        val nextId = tl.clips[i + 1].id
        edit("Transición") { t -> t.copy(clips = t.clips.map { c -> when (c.id) {
            clipId -> c.copy(fx = c.fx.copy(fadeOutMs = if (kind == "none") 0 else ms, zoomEnd = if (kind == "zoom") 1.15f else 1f).clamped())
            nextId -> c.copy(fx = c.fx.copy(fadeInMs = if (kind == "none") 0 else ms).clamped())
            else -> c } }) }
    }

    // ---------- video superpuesto ----------
    fun addPip() {
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        val f = pickFile("Elegir el video que va encima", true, listOf("mp4", "mov", "mkv", "avi", "webm", "m4v")) ?: return
        addPipFile(f, ff)
    }
    fun addPipFile(f: File, ff: Ffmpeg? = ffmpeg) {
        val info = ff?.probe(f) ?: run { say("No pude leer ese video.", "error"); return }
        val at = playheadMs
        edit("Video superpuesto") { it.copy(pips = it.pips + PipClip(uri = f.toURI().toString(), name = f.name, sourceDurationMs = info.durationMs, endMs = minOf(info.durationMs, maxOf(it.totalMs - at, 1000L)), atMs = at)) }
        say("Video superpuesto agregado en la posición actual. Muévelo y cambia su tamaño en la pestaña Capas.", "ok")
    }

    // ---------- quitar fondo (pantalla verde) y centrar ----------
    fun autoCenter(c: TimelineClip) {
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        val file = clipFile(c) ?: run { say("No encuentro «${c.name}».", "error"); return }
        scope.launch {
            busy = "Buscando dónde está la persona…"
            val x = withContext(Dispatchers.IO) { Skin.centroid(ff.rawFrames(file, c.startMs, c.endMs, 96, 54, 1), 96, 54) }
            busy = null
            if (x == null) say("No pude ubicar a la persona (casi no hay tono de piel). Ajusta a mano «Persona a la izquierda ↔ derecha».", "warn")
            else { edit("Centrar persona") { t -> t.copy(clips = t.clips.map { if (it.id == c.id) it.copy(reframeX = x) else it }) }; say("Encuadre ajustado (aproximado por color de piel, no es detección de caras): revísalo.", "ok") }
        }
    }

    // ---------- biblioteca de recursos ----------
    private val libFile = File(DesktopPaths.root, "biblioteca.json")
    val library = mutableStateListOf<File>().also { l -> runCatching { org.json.JSONArray(libFile.readText()).let { a -> (0 until a.length()).map { File(a.getString(it)) } } }.getOrDefault(emptyList()).filter { it.isFile }.forEach { l += it } }
    private fun saveLibrary() { runCatching { libFile.writeText(org.json.JSONArray(library.map { it.absolutePath }).toString()) } }
    fun libKind(f: File) = when (f.extension.lowercase()) { "mp4", "mov", "mkv", "avi", "webm", "m4v" -> "video"; "mp3", "m4a", "wav", "aac", "ogg", "flac" -> "audio"; "png", "jpg", "jpeg", "webp" -> "imagen"; else -> "otro" }
    fun libImport() { pickFiles("Agregar a la biblioteca", listOf("mp4", "mov", "mkv", "avi", "webm", "m4v", "mp3", "m4a", "wav", "aac", "ogg", "flac", "png", "jpg", "jpeg", "webp")).forEach { if (library.none { x -> x == it }) library += it }; saveLibrary() }
    fun libRemove(f: File) { library.remove(f); saveLibrary() }
    fun libAddToTimeline(f: File) {
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        when (libKind(f)) {
            "video" -> { val i = ff.probe(f) ?: run { say("No pude leer ese video.", "error"); return }
                edit("Agregar ${f.name}") { TimelineOps.add(it, TimelineClip(assetId = UUID.randomUUID().toString(), uri = f.toURI().toString(), name = f.name, sourceDurationMs = i.durationMs, rotation = i.rotation)) }
                if (selectedClipId == null) selectedClipId = tl.clips.firstOrNull()?.id; say("Video agregado al final.", "ok") }
            "audio" -> { val d = ff.probeAudioMs(f) ?: run { say("No pude leer ese audio.", "error"); return }
                edit("Agregar audio") { TimelineOps.addTrack(it, AudioTrack(kind = TrackKind.MUSIC, uri = f.toURI().toString(), name = f.name, durationMs = d, volume = 0.25f)) }; say("Audio agregado como música.", "ok") }
            "imagen" -> { val at = playheadMs
                edit("Agregar imagen") { it.copy(images = it.images + ImageOverlay(uri = f.toURI().toString(), startMs = at, endMs = at + 4000, widthFraction = 0.5f, yFraction = 0.6f, prompt = f.name)) }; say("Imagen agregada en la posición actual.", "ok") }
        }
    }

    // ---------- paquetes de estilo ----------
    private val packStore = com.primeraapp.vaistudio.projects.ReelPackStore(File(DesktopPaths.root, "paquetes_estilo.json"))
    var packs by mutableStateOf(runCatching { packStore.list() }.getOrDefault(emptyList()))
    fun savePack(name: String) {
        if (name.isBlank()) { say("Ponle un nombre al paquete.", "warn"); return }
        val fit = tl.clips.firstOrNull()?.fitAmount ?: 0f
        packStore.save(ReelPack(name = name.trim(), style = tl.subtitleStyle, fit = fit, hook = reelHook, musicMode = "none", presetLabel = exportFormat.name)); packs = packStore.list(); say("Paquete «${name.trim()}» guardado (estilo de subtítulos y encuadre).", "ok")
    }
    fun applyPack(p: ReelPack) { edit("Aplicar paquete «${p.name}»") { t -> TimelineOps.setFitAll(t.copy(subtitleStyle = p.style), p.fit) }; reelHook = p.hook; runCatching { exportFormat = ExportFormat.valueOf(p.presetLabel) }; say("Paquete aplicado.", "ok") }
    fun deletePack(p: ReelPack) { packStore.delete(p.id); packs = packStore.list() }

    // ---------- grabar voz ----------
    private val recorder = VoiceRecorder()
    var recCount by mutableStateOf(0)          // cuenta regresiva (3,2,1); 0 = nada
    var recording by mutableStateOf(false)
    var recPlayAlong by mutableStateOf(true)
    private var recFile: File? = null; private var recStartMs = 0L
    fun toggleRecord() {
        if (recording) { stopRecording(); return }
        if (recCount > 0) return
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        scope.launch {
            for (n in 3 downTo 1) { recCount = n; delay(1000) }
            recCount = 0
            val dir = File(DesktopPaths.root, "grabaciones").also { it.mkdirs() }
            recFile = File(dir, "voz_${System.currentTimeMillis()}.wav"); recStartMs = playheadMs
            if (!recorder.start(recFile!!)) { say(recorder.error ?: "No pude abrir el micrófono.", "error"); return@launch }
            recording = true
            if (recPlayAlong && tl.clips.isNotEmpty() && !playing) togglePlay()
        }
    }
    private fun stopRecording() {
        val ff = ffmpeg; recording = false; if (playing) stopPlay(); recorder.stop()
        val wav = recFile ?: return; val at = recStartMs
        scope.launch {
            busy = "Limpiando el ruido de la grabación…"
            val clean = File(wav.parentFile, wav.nameWithoutExtension + ".m4a")
            val ok = withContext(Dispatchers.IO) { ff?.denoise(wav, clean) == true }
            val file = if (ok) clean else wav
            val d = withContext(Dispatchers.IO) { ff?.probeAudioMs(file) } ?: 0L
            busy = null
            if (d < 300) { say("La grabación quedó vacía. Revisa el micrófono.", "error"); return@launch }
            edit("Grabar voz") { TimelineOps.addTrack(it, AudioTrack(kind = TrackKind.VOICE, uri = file.toURI().toString(), name = "Voz grabada", durationMs = d, startMs = at, volume = 1f)) }
            say(if (ok) "Voz grabada y limpiada. Quedó como pista de voz." else "Voz grabada (no pude limpiar el ruido).", "ok")
        }
    }

    // ---------- comparar versiones ----------
    var cmpA by mutableStateOf<Pair<String, Timeline>?>(null)
    var cmpB by mutableStateOf<Pair<String, Timeline>?>(null)
    var cmpMs by mutableStateOf(0L)
    var cmpAudioA by mutableStateOf(true)
    fun loadCompare(slot: Int, id: String) { val lp = store.load(id) ?: return; val v = lp.meta.name to lp.timeline; if (slot == 0) cmpA = v else cmpB = v; cmpMs = 0 }
    fun compareWithAudio() {
        val ff = ffmpeg ?: run { say("Hace falta FFmpeg (Ajustes).", "warn"); return }
        val a = cmpA ?: return; val b = cmpB ?: return
        if ((a.second.clips + b.second.clips).any { clipFile(it) == null }) { say("Falta algún video en una de las versiones: usa «Ubicar video».", "error"); return }
        busy = "Preparando la comparación…"
        scope.launch {
            val tmp = java.nio.file.Files.createTempDirectory("vais_cmp").toFile()
            val fa = File(tmp, "a.mp4"); val fb = File(tmp, "b.mp4"); val out = File(System.getProperty("java.io.tmpdir"), "vais_comparacion.mp4")
            val err = withContext(Dispatchers.IO) {
                Exporter.run(ff, ExportRequest(a.second, ExportFormat.HORIZONTAL, fa, { clipFile(it) }, { ff.hasAudio(it) }, draft = true), {}, { false })
                    ?: Exporter.run(ff, ExportRequest(b.second, ExportFormat.HORIZONTAL, fb, { clipFile(it) }, { ff.hasAudio(it) }, draft = true), {}, { false })
                    ?: run {
                        val ia = if (cmpAudioA) 0 else 1
                        val q = ProcessBuilder(ff.ffmpegPath, "-y", "-hide_banner", "-loglevel", "error", "-i", fa.absolutePath, "-i", fb.absolutePath, "-filter_complex", "[0:v]scale=-2:540[l];[1:v]scale=-2:540[r];[l][r]hstack=inputs=2:shortest=1[v]", "-map", "[v]", "-map", "$ia:a", "-shortest", "-c:v", "libx264", "-preset", "ultrafast", "-crf", "28", "-c:a", "aac", out.absolutePath).redirectErrorStream(true).start()
                        val log = q.inputStream.bufferedReader().readText(); q.waitFor(10, TimeUnit.MINUTES); if (q.exitValue() == 0) null else log.take(300)
                    }
            }
            busy = null
            if (err == null) runCatching { java.awt.Desktop.getDesktop().open(out) }.onFailure { say("Listo: $out", "warn") } else say(err, "error")
        }
    }

    // ---------- archivos ----------
    fun pickFolder(title: String): File? {
        val c = javax.swing.JFileChooser(); c.dialogTitle = title; c.fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
        return if (c.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) c.selectedFile else null
    }
    fun pickFile(title: String, load: Boolean, ext: List<String>, suggested: String? = null): File? {
        val d = FileDialog(null as java.awt.Frame?, title, if (load) FileDialog.LOAD else FileDialog.SAVE)
        if (suggested != null) d.file = suggested
        d.setFilenameFilter { _, n -> ext.any { n.lowercase().endsWith(".$it") } }
        d.isVisible = true
        val n = d.file ?: return null
        return File(d.directory, n)
    }
    fun pickFiles(title: String, ext: List<String>): List<File> {
        val d = FileDialog(null as java.awt.Frame?, title, FileDialog.LOAD); d.isMultipleMode = true
        d.setFilenameFilter { _, n -> ext.any { n.lowercase().endsWith(".$it") } }
        d.isVisible = true
        return d.files.toList()
    }
}
