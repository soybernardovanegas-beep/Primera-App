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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.File

/** Biblioteca de recursos: archivos que usas seguido, a un clic de la línea de tiempo. */
@Composable
fun LibraryPage(st: AppState) {
    val f = LocalFl.current
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Biblioteca", style = Ty.title, color = f.text, modifier = Modifier.weight(1f))
            Box(Modifier.width(260.dp)) { FField(q, { q = it }, placeholder = "Buscar por nombre…") }
            FButton("Agregar archivos", { st.libImport() }, icon = Icons.Rounded.Add, accent = true)
        }
        Dim("Guarda aquí tus clips, imágenes, música y locuciones. Los archivos NO se copian: la biblioteca solo recuerda dónde están. Usa solo música y material que puedas usar comercialmente.")
        val shown = st.library.filter { q.isBlank() || it.name.contains(q, true) }
        if (shown.isEmpty()) Dim("La biblioteca está vacía.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown, key = { it.absolutePath }) { file ->
                val kind = st.libKind(file)
                var thumb by remember(file) { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(file, st.ffmpeg) {
                    thumb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        when (kind) {
                            "video" -> st.ffmpeg?.frame(file, 500, 240)
                            "imagen" -> runCatching { org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap() }.getOrNull()
                            else -> null
                        }
                    }
                }
                FCard(pad = 8.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(88.dp, 50.dp).background(f.field, R4), contentAlignment = Alignment.Center) {
                            thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                                ?: Text(when (kind) { "audio" -> "♪"; "video" -> "▶"; else -> "▣" }, style = Ty.title, color = f.textDim)
                        }
                        Column(Modifier.weight(1f)) { Text(file.name, style = Ty.body, color = f.text, maxLines = 1); Dim("$kind · ${file.parent}") }
                        FButton("Agregar a la línea de tiempo", { st.libAddToTimeline(file) }, compact = true, enabled = st.page != Page.LIBRARY || true)
                        FButton("Quitar", { st.libRemove(file) }, compact = true)
                    }
                }
            }
        }
    }
}

/** Comparar dos proyectos (versiones) lado a lado con un deslizador común. */
@Composable
fun ComparePage(st: AppState) {
    val f = LocalFl.current
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Comparar versiones", style = Ty.title, color = f.text)
        Dim("Elige dos proyectos (por ejemplo, el original y su copia) y mira el mismo instante de los dos a la vez.")
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(0, 1).forEach { slot ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (slot == 0) "Versión A" else "Versión B", style = Ty.body, color = f.text)
                    FlowRowPublic { st.projects.forEach { p -> FChip(p.name, (if (slot == 0) st.cmpA else st.cmpB)?.first == p.name, { st.loadCompare(slot, p.id) }) } }
                    val tl = (if (slot == 0) st.cmpA else st.cmpB)?.second
                    if (tl != null) {
                        val vertical = tl.clips.firstOrNull()?.let { c -> c.rotation % 180 != 0 } ?: false
                        PreviewFrame(st, vertical, Modifier.fillMaxWidth().heightIn(max = 380.dp), timeline = tl, atMs = st.cmpMs.coerceAtMost(tl.totalMs))
                        Dim("Duración ${tl.totalMs / 1000} s · ${tl.clips.size} clips · ${tl.texts.size} textos")
                    } else Dim("Elige un proyecto.")
                }
            }
        }
        val maxMs = maxOf(st.cmpA?.second?.totalMs ?: 0L, st.cmpB?.second?.totalMs ?: 0L, 1L)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.Slider(st.cmpMs.toFloat() / maxMs, { st.cmpMs = (it * maxMs).toLong() }, Modifier.weight(1f))
            Dim("${st.cmpMs / 1000} s")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FChip("Audio de A", st.cmpAudioA, { st.cmpAudioA = true }); FChip("Audio de B", !st.cmpAudioA, { st.cmpAudioA = false })
            FButton("Ver lado a lado con audio", { st.compareWithAudio() }, icon = Icons.Rounded.CompareArrows, enabled = st.cmpA != null && st.cmpB != null)
        }
        Dim("La vista previa no lleva el video superpuesto en detalle; el video lado a lado se genera con FFmpeg y se abre en tu reproductor.")
    }
}
