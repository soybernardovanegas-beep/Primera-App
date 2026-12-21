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

enum class Page(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home), PROJECTS("Proyectos", Icons.Rounded.FolderOpen), EDITOR("Editor", Icons.Rounded.ContentCut),
    AI("Inteligencia artificial", Icons.Rounded.AutoAwesome), SETTINGS("Ajustes", Icons.Rounded.Settings),
}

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
            .onSuccess { savedTimeline = tl; savedAt = System.currentTimeMillis(); refreshProjects(); if (!quiet) say("Proyecto guardado.", "ok") }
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
        val noise = (-45 + 20 * sensitivity).toInt()
        var removed = 0L
        val out = mutableListOf<TimelineClip>()
        tl.clips.forEach { c ->
            val file = clipFile(c) ?: error("no encuentro «${c.name}»")
            val sil = ff.silences(file, c.startMs, c.endMs, noise, minMs)
            var cur = c.startMs
            val keeps = mutableListOf<LongRange>()
            sil.sortedBy { it.first }.forEach { s -> val a = maxOf(s.first, c.startMs); val b = minOf(s.last, c.endMs); if (a - cur >= 300) keeps += cur until a; cur = maxOf(cur, b) }
            if (c.endMs - cur >= 300) keeps += cur until c.endMs
            if (keeps.isEmpty() || sil.isEmpty()) { out += c; return@forEach }
            keeps.forEach { k -> out += c.copy(id = UUID.randomUUID().toString(), startMs = k.first, endMs = k.last + 1) }
            removed += ((c.endMs - c.startMs) - keeps.sumOf { it.last + 1 - it.first }) / 1
        }
        if (removed <= 0) return "Silencios: no encontré pausas que cortar"
        edit("Quitar silencios") { it.copy(clips = out) }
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
        val req = ExportRequest(tl, exportFormat, out, { clipFile(it) }, { ff.hasAudio(it) }, draft = true)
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
        val req = ExportRequest(tl, exportFormat, target, { clipFile(it) }, { ff.hasAudio(it) })
        exportCancel = false; exportProgress = 0f
        scope.launch {
            val err = withContext(Dispatchers.IO) { Exporter.runParts(ff, req, File(DesktopPaths.root, "export_partes"), { exportProgress = it }, { exportCancel }, onNote = { say(it, "info") }) }
            exportProgress = null
            if (err == null) { say("Video exportado: ${target.name}", "ok"); exportOpen = false } else say(err.lines().take(6).joinToString("\n"), "error")
        }
    }

    // ---------- archivos ----------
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
