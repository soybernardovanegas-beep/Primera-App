package app

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay

fun main() = application {
    val scope = rememberCoroutineScope()
    val st = remember { AppState(scope).also { it.refreshProjects() } }
    Window(onCloseRequest = {
        if (st.dirty) st.confirm = Confirm("Cambios sin guardar", "Hay cambios sin guardar. ¿Guardar antes de salir?", "Guardar y salir") { st.save(true); exitApplication() } else exitApplication()
    }, title = "Video AI Studio", state = rememberWindowState(size = DpSize(1366.dp, 800.dp)),
        onPreviewKeyEvent = { e -> shortcuts(st, e) }) {
        window.minimumSize = java.awt.Dimension(900, 600)
        FluentTheme(st.settings.dark) { Shell(st) }
    }
}

private fun shortcuts(st: AppState, e: KeyEvent): Boolean {
    if (e.type != KeyEventType.KeyDown || !e.isCtrlPressed) return false
    return when (e.key) {
        Key.S -> { st.save(); true }
        Key.Z -> { st.undo(); true }
        Key.Y -> { st.redo(); true }
        Key.O -> { st.page = Page.PROJECTS; true }
        Key.N -> { st.newProject(); true }
        Key.B -> { st.updateSettings(st.settings.copy(navCollapsed = !st.settings.navCollapsed)); true }
        else -> false
    }
}

@Composable
fun Shell(st: AppState) {
    val f = LocalFl.current
    LaunchedEffect(st.toast) { if (st.toast != null) { delay(5000); st.toast = null } }
    // Guardado automático cada 60 s si hay cambios.
    LaunchedEffect(Unit) { st.checkRecovery() }
    LaunchedEffect(Unit) { var n = 0; while (true) { delay(20_000); n++; val id = st.projectId; if (st.dirty && id != null) { Versions.writeRecovery(id, st.projectName, st.tl); if (n % 3 == 0) st.save(true) } } }
    BoxWithConstraints(Modifier.fillMaxSize().background(f.mica)) {
        val collapsed = st.settings.navCollapsed || maxWidth < 1000.dp
        val wide = maxWidth >= 1500.dp
        Column(Modifier.fillMaxSize()) {
            TopBar(st)
            Row(Modifier.weight(1f).fillMaxWidth()) {
                NavPane(st, collapsed)
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when (st.page) {
                        Page.HOME -> HomePage(st); Page.PROJECTS -> ProjectsPage(st)
                        Page.EDITOR -> if (st.projectId == null && st.tl.clips.isEmpty()) NoProject(st) else EditorPage(st, wide)
                        Page.QUEUE -> QueuePage(st); Page.BATCH -> BatchPage(st)
                        Page.AI -> AiPage(st); Page.SETTINGS -> SettingsPage(st)
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { Toast(st.toast?.first, st.toast?.second ?: "info", { st.toast = null }) }
        st.busy?.let { b -> Box(Modifier.fillMaxSize().background(f.scrim), contentAlignment = Alignment.Center) { FCard { Text(b, style = Ty.body, color = f.text) } } }
        if (st.exportOpen) ExportDialog(st)
        st.confirm?.let { c -> ConfirmDialog(c.title, c.text, c.action, { val r = c.run; st.confirm = null; r() }, { st.confirm = null }) }
    }
}

@Composable
private fun ExportDialog(st: AppState) {
    val f = LocalFl.current
    Box(Modifier.fillMaxSize().background(f.scrim), contentAlignment = Alignment.Center) {
        FCard(Modifier.width(480.dp), title = "Exportar video") {
            val p = st.exportProgress
            Dim("Duración: ${fmt(st.tl.totalMs)} · ${st.tl.clips.size} clip(s) · ${st.tl.subtitles.size} subtítulos · ${st.tl.texts.size} textos · ${st.tl.tracks.size} pista(s) de audio")
            ExportFormat.entries.forEach { e -> FChip(e.label, st.exportFormat == e, { st.exportFormat = e }, enabled = p == null) }
            if (com.primeraapp.vaistudio.core.ExportParts.split(st.tl).size > 1) Dim("Video largo: se exporta por partes (cortes entre clips) y se unen al final; si algo falla, al volver a exportar continúa desde donde quedó.")
            Dim("MP4 (H.264 + AAC). Incluye velocidad, volumen, recorte, fundidos, subtítulos animados, textos y música. Aún no incluye: imágenes IA, estabilización ni bajar la música cuando hay voz (solo desde Android).")
            FChip("Fondo difuminado en lugar de barras negras", st.settings.blurFit, { st.updateSettings(st.settings.copy(blurFit = !st.settings.blurFit)) }, enabled = p == null)
            if (p != null) { Box(Modifier.fillMaxWidth().height(8.dp).background(f.field, R4)) { Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(f.accent, R4)) }; Dim("Exportando… ${(p * 100).toInt()} %") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (p == null) { FButton("Cerrar", { st.exportOpen = false }); FButton("Elegir archivo y poner en cola", { st.startExport() }, accent = true) }
                else FButton("Cancelar", { st.cancelExport() })
            }
        }
    }
}

@Composable
private fun NoProject(st: AppState) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("No hay proyecto abierto", style = Ty.subtitle, color = LocalFl.current.text)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FButton("Nuevo proyecto", { st.newProject() }, accent = true); FButton("Abrir proyecto", { st.page = Page.PROJECTS }) }
    }
}

@Composable
private fun TopBar(st: AppState) {
    val f = LocalFl.current
    Row(Modifier.fillMaxWidth().height(48.dp).background(f.nav).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Rounded.MovieCreation, null, tint = f.accent, modifier = Modifier.size(22.dp))
        Text("Video AI Studio", style = Ty.bodyStrong, color = f.text)
        Spacer(Modifier.width(12.dp))
        if (st.page == Page.EDITOR && (st.projectId != null || st.tl.clips.isNotEmpty())) {
            Box(Modifier.width(260.dp)) { CommitField(st.projectName, { st.rename(it) }) }
            Dim(if (st.dirty) "● Cambios sin guardar" else "✓ Guardado")
        }
        Spacer(Modifier.weight(1f))
        Dim(if (st.ffmpeg != null) "FFmpeg ✓" else "FFmpeg ✗"); Spacer(Modifier.width(6.dp))
        Dim(when (st.serviceOk) { true -> "IA ✓"; false -> "IA ✗"; null -> "IA —" })
        Spacer(Modifier.width(8.dp))
        FIconButton(Icons.Rounded.Undo, "Deshacer (Ctrl+Z)", { st.undo() }, st.history.canUndo)
        FIconButton(Icons.Rounded.Redo, "Rehacer (Ctrl+Y)", { st.redo() }, st.history.canRedo)
        FIconButton(Icons.Rounded.Save, "Guardar (Ctrl+S)", { st.save() }, st.dirty || st.projectId == null)
        FIconButton(if (st.settings.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "Cambiar tema", { st.updateSettings(st.settings.copy(dark = !st.settings.dark)) })
        FButton("Exportar", { st.exportOpen = true }, icon = Icons.Rounded.IosShare, accent = true, enabled = st.tl.clips.isNotEmpty(), compact = true)
    }
}

@Composable
private fun NavPane(st: AppState, collapsed: Boolean) {
    val f = LocalFl.current
    Column(Modifier.width(if (collapsed) 56.dp else 220.dp).fillMaxHeight().background(f.nav).animateContentSize().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FIconButton(Icons.Rounded.Menu, "Contraer/expandir menú (Ctrl+B)", { st.updateSettings(st.settings.copy(navCollapsed = !st.settings.navCollapsed)) }, size = 40.dp)
        Page.entries.forEach { p -> NavItem(p.icon, p.label, st.page == p, collapsed) { st.page = p } }
    }
}
