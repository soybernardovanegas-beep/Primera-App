package app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.primeraapp.vaistudio.projects.ProjectMeta

private fun ago(t: Long): String = java.text.SimpleDateFormat("d MMM yyyy, HH:mm").format(java.util.Date(t))
private fun statusLabel(s: String) = when (s) { "review" -> "Por revisar"; "ready" -> "Listo"; "discarded" -> "Descartado"; else -> "Sin marca" }

@Composable
fun HomePage(st: AppState) {
    val f = LocalFl.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Bienvenido a Video AI Studio", style = Ty.title, color = f.text)
        Dim("Versión para Windows · fase 1: abrir, ordenar y revisar proyectos, subtítulos y textos.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FCard(Modifier.weight(1f), "Nuevo proyecto") { Dim("Empieza vacío y agrega tus videos."); FButton("Crear proyecto", { st.newProject() }, icon = Icons.Rounded.Add, accent = true) }
            FCard(Modifier.weight(1f), "Abrir desde el teléfono") { Dim("Importa un proyecto compartido desde la app de Android (archivo .json)."); FButton("Importar proyecto", { st.importProjectJson() }, icon = Icons.Rounded.FileOpen) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FCard(Modifier.weight(1f), "Estado") {
                StatusRow("FFmpeg", if (st.ffmpeg != null) "Encontrado" else "No encontrado (Ajustes)", st.ffmpeg != null)
                StatusRow("Servicio de IA", when (st.serviceOk) { true -> "Conectado"; false -> "Sin conexión"; null -> if (st.hasService) "Configurado, sin probar" else "Sin configurar" }, st.serviceOk == true)
            }
            FCard(Modifier.weight(1f), "Recientes") {
                if (st.projects.isEmpty()) Dim("Aún no hay proyectos.")
                st.projects.take(4).forEach { p -> Row(Modifier.fillMaxWidth().clickable { st.openProject(p.id) }.padding(vertical = 4.dp)) { Text(p.name, style = Ty.body, color = f.text, modifier = Modifier.weight(1f), maxLines = 1); Dim(ago(p.updatedAt)) } }
            }
        }
        FCard(title = "Qué falta") {
            Dim("Voz con IA (texto a voz): el servicio no la ofrece todavía.")
            Dim("Ya puedes exportar a MP4 desde el botón «Exportar» . Los proyectos son compatibles en ambos sentidos.")
        }
    }
}

@Composable
private fun StatusRow(name: String, value: String, ok: Boolean) {
    val f = LocalFl.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).background(if (ok) f.ok else f.warn, androidx.compose.foundation.shape.CircleShape)); Text(name, style = Ty.bodyStrong, color = f.text); Dim(value)
    }
}

@Composable
fun ProjectsPage(st: AppState) {
    val f = LocalFl.current
    var q by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Proyectos", style = Ty.title, color = f.text, modifier = Modifier.weight(1f))
            Box(Modifier.width(260.dp)) { FField(q, { q = it }, placeholder = "Buscar proyecto…") }
            FButton("Nuevo", { st.newProject() }, icon = Icons.Rounded.Add, accent = true)
            FButton("Importar", { st.importProjectJson() }, icon = Icons.Rounded.FileOpen)
            FButton("Exportar todos los reels", { st.exportAllReels() }, icon = Icons.Rounded.Download, enabled = st.projects.any { it.name.startsWith("Reel ") })
        }
        val list = st.projects.filter { it.name.contains(q, true) }
        if (list.isEmpty()) Dim(if (st.projects.isEmpty()) "Aún no hay proyectos. Crea uno o importa uno del teléfono." else "Nada coincide con la búsqueda.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(list, key = { it.id }) { p -> ProjectRow(st, p, menu == p.id, { menu = if (it) p.id else null }) }
        }
    }
}

@Composable
private fun ProjectRow(st: AppState, p: ProjectMeta, open: Boolean, setMenu: (Boolean) -> Unit) {
    val f = LocalFl.current
    Row(Modifier.fillMaxWidth().background(f.card, R8).border(1.dp, f.stroke, R8).clickable { st.openProject(p.id) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(p.name, style = Ty.bodyStrong, color = f.text, maxLines = 1)
            Dim("${p.clipCount} clip(s) · ${fmt(p.durationMs)} · ${ago(p.updatedAt)} · ${statusLabel(p.status)}")
        }
        FButton("Abrir", { st.openProject(p.id) }, compact = true)
        Box {
            FIconButton(Icons.Rounded.MoreHoriz, "Más opciones", { setMenu(true) })
            androidx.compose.material3.DropdownMenu(open, { setMenu(false) }) {
                listOf("Duplicar" to { st.duplicateProject(p.id) }, "Marcar: por revisar" to { st.setStatus(p.id, "review") }, "Marcar: listo" to { st.setStatus(p.id, "ready") }, "Quitar marca" to { st.setStatus(p.id, "") },
                    "Eliminar" to { st.confirm = Confirm("Eliminar proyecto", "¿Eliminar «${p.name}»? Los videos originales no se borran.", "Eliminar") { st.deleteProject(p.id) } }).forEach { (t, a) ->
                    androidx.compose.material3.DropdownMenuItem(text = { Text(t, style = Ty.body) }, onClick = { setMenu(false); a() })
                }
            }
        }
    }
}

@Composable
fun AiPage(st: AppState) {
    val f = LocalFl.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Inteligencia artificial", style = Ty.title, color = f.text)
        FCard(title = "Servicio", action = { FButton("Probar conexión", { st.testService() }, accent = true, compact = true) }) {
            StatusRow("Conexión", when (st.serviceOk) { true -> "Conectado"; false -> st.serviceMessage ?: "Sin conexión"; null -> if (st.hasService) "Configurado, sin probar" else "Falta configurar en Ajustes" }, st.serviceOk == true)
            Dim("Las claves de Gemini y Groq viven solo en el servidor (Render); esta app nunca las ve.")
        }
        st.usage?.let { u ->
            FCard(title = "Uso de hoy") {
                u.items.forEach { i -> Row { Text(i.label, style = Ty.body, color = f.text, modifier = Modifier.weight(1f)); Dim(if (i.limit == null) "${i.used} (sin límite)" else "${i.used} de ${i.limit}") }
                    if (i.limit != null && i.limit > 0) Box(Modifier.fillMaxWidth().height(6.dp).background(f.field, R4)) { Box(Modifier.fillMaxWidth((i.used.toFloat() / i.limit).coerceIn(0f, 1f)).fillMaxHeight().background(if (com.primeraapp.vaistudio.ai.Usage.isNearLimit(i.used, i.limit)) f.warn else f.accent, R4)) } }
                u.warnings().forEach { Text("⚠ $it", style = Ty.body, color = f.warn) }
            }
        }
        FCard(title = "Funciones de IA") {
            Dim("En el editor: Subtítulos («Generar con IA»), Imágenes, Asistente y Reels. Todas usan este servicio y solo envían lo mínimo (audio para subtítulos, texto para lo demás).")
        }
    }
}

@Composable
fun SettingsPage(st: AppState) {
    val f = LocalFl.current
    var url by remember { mutableStateOf(st.settings.serviceUrl) }
    var token by remember { mutableStateOf(st.settings.token) }
    var ff by remember { mutableStateOf(st.settings.ffmpegDir) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ajustes", style = Ty.title, color = f.text)
        FCard(title = "Apariencia") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FChip("Oscuro", st.settings.dark, { st.updateSettings(st.settings.copy(dark = true)) }); FChip("Claro", !st.settings.dark, { st.updateSettings(st.settings.copy(dark = false)) }) }
        }
        FCard(title = "Servicio de IA") {
            Dim("Dirección del servicio"); FField(url, { url = it }, Modifier.fillMaxWidth(), "https://…")
            Dim("Código de acceso (se guarda solo en este equipo y no se muestra)"); FField(token, { token = it }, Modifier.fillMaxWidth(), password = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FButton("Guardar", { st.updateSettings(st.settings.copy(serviceUrl = url.trim(), token = token.trim())); st.say("Ajustes guardados.", "ok") }, accent = true)
                FButton("Guardar y probar", { st.updateSettings(st.settings.copy(serviceUrl = url.trim(), token = token.trim())); st.testService() })
            }
        }
        FCard(title = "FFmpeg") {
            StatusRow("Estado", if (st.ffmpeg != null) "Encontrado" else "No encontrado", st.ffmpeg != null)
            Dim("Se busca en la carpeta de abajo, en %APPDATA%\\VideoAIStudio\\ffmpeg y en el PATH. Descárgalo tú de ffmpeg.org (la app no descarga nada).")
            FField(ff, { ff = it }, Modifier.fillMaxWidth(), "Carpeta que contiene ffmpeg.exe y ffprobe.exe")
            FButton("Guardar y buscar", { st.updateSettings(st.settings.copy(ffmpegDir = ff.trim())); st.say(if (st.ffmpeg != null) "FFmpeg encontrado." else "No encontré ffmpeg ahí.", if (st.ffmpeg != null) "ok" else "warn") })
        }
        FCard(title = "Vista previa") {
            FChip("Usar copias livianas para que la vista previa responda rápido", st.settings.proxyOn, { st.updateSettings(st.settings.copy(proxyOn = !st.settings.proxyOn)) })
            Dim("Se crean en segundo plano, una por video (360 p, sin audio), dentro de ${DesktopPaths.root.absolutePath}\\proxy. La exportación siempre usa el video original.")
        }
        FCard(title = "Exportación") {
            FChip("Fondo difuminado en lugar de barras negras (videos horizontales en reels)", st.settings.blurFit, { st.updateSettings(st.settings.copy(blurFit = !st.settings.blurFit)) })
        }
        FCard(title = "Logo / marca de agua") {
            Dim("Se pone sobre todos tus videos al exportar. Usa un PNG con fondo transparente.")
            Dim(if (st.settings.logoPath.isBlank()) "Sin logo elegido." else st.settings.logoPath)
            FlowRowPublic {
                FButton("Elegir logo…", { st.pickLogo() }, compact = true)
                FChip("Poner el logo al exportar", st.settings.logoOn, { st.updateSettings(st.settings.copy(logoOn = !st.settings.logoOn)) }, enabled = st.settings.logoPath.isNotBlank())
            }
            Dim("Esquina"); FlowRowPublic { listOf("Arriba izquierda", "Arriba derecha", "Abajo izquierda", "Abajo derecha").forEachIndexed { i, n -> FChip(n, st.settings.logoCorner == i, { st.updateSettings(st.settings.copy(logoCorner = i)) }) } }
            Dim("Tamaño: ${(st.settings.logoSize * 100).toInt()} % del ancho"); androidx.compose.material3.Slider(st.settings.logoSize, { st.updateSettings(st.settings.copy(logoSize = it)) }, valueRange = 0.05f..0.4f)
            Dim("Opacidad: ${(st.settings.logoOpacity * 100).toInt()} %"); androidx.compose.material3.Slider(st.settings.logoOpacity, { st.updateSettings(st.settings.copy(logoOpacity = it)) }, valueRange = 0.2f..1f)
            Dim("En Instagram/TikTok evita ponerlo en las zonas que tapa la interfaz (arriba y abajo).")
        }
        FCard(title = "Copiar también los videos exportados a") {
            var cd by remember { mutableStateOf(st.settings.copyDir) }
            Dim("Opcional: una carpeta de Google Drive, un disco externo, etc.")
            FField(cd, { cd = it }, Modifier.fillMaxWidth(), "Carpeta (vacío = no copiar)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FButton("Elegir carpeta…", { st.pickFolder("Carpeta de copia de exportaciones")?.let { cd = it.absolutePath; st.updateSettings(st.settings.copy(copyDir = cd)) } })
                FButton("Guardar", { st.updateSettings(st.settings.copy(copyDir = cd.trim())); st.say("Ajustes guardados.", "ok") }, accent = true)
            }
        }
        FCard(title = "Copia de seguridad") {
            Dim("Cada vez que guardas, una copia del proyecto (.json) va a esta carpeta, por ejemplo una carpeta de Google Drive o un disco externo. Además se guardan las últimas 20 versiones de cada proyecto dentro del programa.")
            var bk by remember { mutableStateOf(st.settings.backupDir) }
            FField(bk, { bk = it }, Modifier.fillMaxWidth(), "Carpeta de copias (vacío = solo versiones internas)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FButton("Elegir carpeta…", { st.pickFolder("Carpeta de copias de seguridad")?.let { bk = it.absolutePath; st.updateSettings(st.settings.copy(backupDir = bk)) } })
                FButton("Guardar", { st.updateSettings(st.settings.copy(backupDir = bk.trim())); st.say("Ajustes guardados.", "ok") }, accent = true)
            }
        }
        FCard(title = "Datos") { Dim("Proyectos y ajustes: ${DesktopPaths.root.absolutePath}") }
    }
}

@Composable
fun QueuePage(st: AppState) {
    val f = LocalFl.current
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Exportaciones", style = Ty.title, color = f.text, modifier = Modifier.weight(1f))
            FButton("Hoja de contacto", { st.contactSheet() }, enabled = st.queue.any { it.status == "Listo" }); Spacer(Modifier.width(6.dp))
            FButton("Quitar terminadas", { st.clearFinishedJobs() }, enabled = st.queue.any { it.status in setOf("Listo", "Error", "Cancelado") })
        }
        Dim("Se exportan de a uno, en segundo plano. Puedes seguir editando; los videos largos se hacen por partes y retoman si algo falla.")
        if (st.queue.isEmpty()) Dim("No hay exportaciones. Usa «Exportar» en el editor, «Exportar todos los reels» en Proyectos o el Lote.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(st.queue.toList(), key = { it.id }) { j ->
                Column(Modifier.fillMaxWidth().background(f.card, R8).border(1.dp, f.stroke, R8).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) { Text(j.name, style = Ty.bodyStrong, color = f.text, maxLines = 1); Dim("${j.req.format.label.substringBefore(" (")} → ${j.req.out.name}") }
                        Text(j.status, style = Ty.body, color = when (j.status) { "Listo" -> f.ok; "Error" -> f.danger; "Exportando" -> f.accent; else -> f.textDim })
                        if (j.status == "Listo") FButton("Abrir carpeta", { runCatching { java.awt.Desktop.getDesktop().open(j.req.out.parentFile) } }, compact = true)
                        if (j.status == "En cola" || j.status == "Exportando") FButton("Cancelar", { st.cancelJob(j) }, compact = true)
                    }
                    if (j.status == "Exportando") Box(Modifier.fillMaxWidth().height(6.dp).background(f.field, R4)) { Box(Modifier.fillMaxWidth(j.progress.coerceIn(0f, 1f)).fillMaxHeight().background(f.accent, R4)) }
                    j.error?.let { Text(it.lines().take(4).joinToString("\n"), style = Ty.caption, color = f.danger) }
                }
            }
        }
    }
}

@Composable
fun BatchPage(st: AppState) {
    val f = LocalFl.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Lote de videos", style = Ty.title, color = f.text)
        Dim("Elige varios videos y se procesan todos igual, uno por uno, y se mandan a la cola de exportación.")
        FCard(title = "Qué hacer con cada video") {
            FChip("Generar subtítulos con IA (envía solo el audio al servicio)", st.batchSubs, { st.batchSubs = !st.batchSubs }, enabled = !st.batchRunning)
            FChip("Quitar silencios", st.batchSilence, { st.batchSilence = !st.batchSilence }, enabled = !st.batchRunning)
            FChip("Usar el estilo de subtítulos del proyecto abierto", st.batchStyle, { st.batchStyle = !st.batchStyle }, enabled = !st.batchRunning)
            Dim("Formato"); FlowRowPublic { ExportFormat.entries.forEach { e -> FChip(e.label, st.exportFormat == e, { st.exportFormat = e }, enabled = !st.batchRunning) } }
            FButton(if (st.batchRunning) "Procesando…" else "Elegir videos y carpeta de salida", { st.runBatch() }, icon = Icons.Rounded.DynamicFeed, accent = true, enabled = !st.batchRunning)
        }
        if (st.batch.isNotEmpty()) FCard(title = "Avance") { st.batch.forEach { b -> Row { Text(b.name, style = Ty.body, color = f.text, modifier = Modifier.weight(1f), maxLines = 1); Dim(b.status) } } }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FlowRowPublic(content: @Composable () -> Unit) = androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
