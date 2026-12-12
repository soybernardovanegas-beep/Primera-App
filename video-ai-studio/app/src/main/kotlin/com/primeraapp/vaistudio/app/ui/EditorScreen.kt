package com.primeraapp.vaistudio.app.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeraapp.vaistudio.app.EditorState
import com.primeraapp.vaistudio.app.Files
import com.primeraapp.vaistudio.app.ProjectViewModel
import com.primeraapp.vaistudio.core.formatDuration
import com.primeraapp.vaistudio.design.VaiColors
import com.primeraapp.vaistudio.video.ExportPreset

@Composable
fun EditorScreen(state: EditorState, vm: ProjectViewModel) {
    val context = LocalContext.current
    val pickVideo = rememberVideoPicker(vm)
    val control = remember { PlayerControl() }
    var playing by remember { mutableStateOf(false) }

    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && i >= 0) c.getString(i) else null
            } ?: "audio"
            vm.useExternalAudio(uri, name)
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.busy?.let { b ->
            Card(colors = CardDefaults.cardColors(containerColor = VaiColors.GraphiteHigh)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(b.label)
                    if (b.progress in 0f..1f) LinearProgressIndicator(progress = { b.progress }, Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                    TextButton(onClick = { vm.cancelTask() }) { Text("Cancelar") }
                }
            }
        }
        state.message?.let {
            Card(colors = CardDefaults.cardColors(containerColor = VaiColors.GraphiteHigh)) {
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.dismissMessage() }) { Text("OK") }
                }
            }
        }

        // ---- Vista previa ----
        Box(
            Modifier.fillMaxWidth().height(300.dp).background(Color.Black, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (state.timeline.clips.isEmpty()) Text("Importa un video para previsualizarlo", color = VaiColors.TextSecondary)
            else PreviewPlayer(state, vm, control) { playing = it }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = { control.toggle() }, enabled = state.timeline.clips.isNotEmpty()) {
                Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pausa" else "Reproducir")
            }
            Text("${state.playheadMs.formatDuration()} / ${state.timeline.totalMs.formatDuration()}")
        }

        // ---- Timeline ----
        TimelineStrip(state, vm)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Zoom", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            Slider(state.dpPerSecond, { vm.setZoom(it) }, valueRange = 20f..200f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        }

        // ---- Herramientas de clip ----
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tool(Icons.AutoMirrored.Filled.Undo, "Deshacer", state.history.canUndo) { vm.undo() }
            Tool(Icons.AutoMirrored.Filled.Redo, "Rehacer", state.history.canRedo) { vm.redo() }
            Tool(Icons.Filled.ContentCut, "Dividir", state.timeline.clips.isNotEmpty()) { vm.split() }
            Tool(Icons.Filled.ContentCopy, "Duplicar", state.selected != null) { vm.duplicate() }
            Tool(Icons.Filled.Delete, "Eliminar", state.selected != null) { vm.remove() }
            Tool(Icons.AutoMirrored.Filled.ArrowBack, "Mover ←", state.selected != null) { vm.moveSelected(-1) }
            Tool(Icons.AutoMirrored.Filled.ArrowForward, "Mover →", state.selected != null) { vm.moveSelected(1) }
            Tool(if (state.selected?.muted == true) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                if (state.selected?.muted == true) "Con sonido" else "Silenciar", state.selected != null) { vm.toggleMute() }
        }
        OutlinedButton(onClick = pickVideo, shape = RoundedCornerShape(16.dp)) { Text("Agregar videos") }

        state.selected?.let { ClipPanel(it, vm) }
        AudioPanel(state, vm) { pickAudio.launch(arrayOf("audio/*")) }
        ExportPanel(state, vm)
    }
}

@Composable
private fun Tool(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, enabled = enabled) { Icon(icon, label) }
        Text(label, fontSize = 11.sp, color = if (enabled) VaiColors.TextSecondary else VaiColors.GraphiteHigh)
    }
}

@Composable
private fun TimelineStrip(state: EditorState, vm: ProjectViewModel) {
    val t = state.timeline
    val dpPerMs = state.dpPerSecond / 1000f
    val density = LocalDensity.current
    val contentWidth = (t.totalMs * dpPerMs).dp + 24.dp
    Box(
        Modifier.fillMaxWidth().height(84.dp).background(VaiColors.Graphite, RoundedCornerShape(16.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        Box(
            Modifier.width(contentWidth).fillMaxHeight().padding(vertical = 8.dp)
                .pointerInput(dpPerMs) {
                    detectTapGestures { off -> vm.tapTimeline((off.x / density.density / dpPerMs).toLong()) }
                }
        ) {
            Row {
                t.clips.forEachIndexed { i, c ->
                    val sel = c.id == state.selectedClipId
                    Box(
                        Modifier.width((c.durationMs * dpPerMs).dp).fillMaxHeight()
                            .background(if (i % 2 == 0) Color(0xFF4C3A8F) else Color(0xFF2F4A8F), RoundedCornerShape(8.dp))
                            .border(if (sel) BorderStroke(2.dp, VaiColors.TextPrimary) else BorderStroke(0.dp, Color.Transparent), RoundedCornerShape(8.dp))
                            .padding(6.dp)
                    ) {
                        Column {
                            Text(c.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Clip)
                            Text(buildString {
                                append(c.durationMs.formatDuration())
                                if (c.speed != 1f) append(" · ${c.speed}x")
                                if (c.muted) append(" · mute")
                            }, fontSize = 10.sp, color = VaiColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Clip)
                        }
                    }
                }
            }
            Box(Modifier.offset(x = (state.playheadMs * dpPerMs).dp).width(2.dp).fillMaxHeight().background(VaiColors.Violet))
        }
    }
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = VaiColors.Graphite), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ClipPanel(clip: com.primeraapp.vaistudio.core.TimelineClip, vm: ProjectViewModel) {
    Panel("Clip: ${clip.name}") {
        Text("Velocidad", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.5f, 0.75f, 1f, 1.5f, 2f, 3f).forEach { v ->
                FilterChip(selected = clip.speed == v, onClick = { vm.setSpeed(v) }, label = { Text("${v}x") })
            }
        }
        Text("Volumen ${(clip.volume * 100).toInt()} %", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Slider(clip.volume, { vm.setVolume(it) }, valueRange = 0f..2f)

        var range by remember(clip.id, clip.startMs, clip.endMs) {
            mutableStateOf(clip.startMs.toFloat()..clip.endMs.toFloat())
        }
        Text("Recorte: ${range.start.toLong().formatDuration()} → ${range.endInclusive.toLong().formatDuration()}",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        RangeSlider(
            value = range, onValueChange = { range = it },
            valueRange = 0f..clip.sourceDurationMs.toFloat(),
            onValueChangeFinished = { vm.trim(range.start.toLong(), range.endInclusive.toLong()) },
        )
    }
}

@Composable
private fun AudioPanel(state: EditorState, vm: ProjectViewModel, onPickAudio: () -> Unit) {
    var strength by remember { mutableFloatStateOf(0.6f) }
    val enabled = state.timeline.clips.isNotEmpty() && state.busy == null
    val ov = state.timeline.audioOverride
    Panel("Audio") {
        Text(
            "Extrae el audio para mejorarlo fuera de la app (p. ej. Adobe Podcast) y vuelve a subirlo, o límpialo aquí mismo.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.extractAudio(wav = false) }, enabled = enabled) { Text("Extraer M4A") }
            OutlinedButton(onClick = { vm.extractAudio(wav = true) }, enabled = enabled) { Text("Extraer WAV") }
        }
        Text("Limpiar audio aquí (reduce ruido de fondo constante, quita retumbo y nivela la voz)",
            style = MaterialTheme.typography.bodySmall)
        Text("Intensidad ${(strength * 100).toInt()} %", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Slider(strength, { strength = it }, valueRange = 0.2f..1f)
        Button(onClick = { vm.cleanAudio(strength) }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Limpiar audio") }
        Button(onClick = onPickAudio, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Usar audio mejorado (subir archivo)") }
        if (ov != null) {
            Text("Audio del video: ${ov.name} (${ov.durationMs.formatDuration()})")
            Text("Volumen ${(ov.volume * 100).toInt()} %", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            Slider(ov.volume, { vm.setOverrideVolume(it) }, valueRange = 0f..1.5f)
            TextButton(onClick = { vm.removeOverride() }) { Text("Volver al audio original") }
        }
        state.result?.takeIf { !it.isVideo }?.let { ResultActions(it) }
    }
}

@Composable
private fun ExportPanel(state: EditorState, vm: ProjectViewModel) {
    val est = state.preset.estimateBytes(state.timeline.totalMs) / 1_048_576
    Panel("Exportar video") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportPreset.all.forEach { p ->
                FilterChip(selected = state.preset == p, onClick = { vm.setPreset(p) }, label = { Text(p.label) })
            }
        }
        Text("MP4 H.264 · 30 fps · tamaño estimado ~$est MB", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Button(onClick = { vm.exportVideo() }, enabled = state.timeline.clips.isNotEmpty() && state.busy == null,
            shape = RoundedCornerShape(16.dp)) { Text("Exportar MP4") }
        state.result?.takeIf { it.isVideo }?.let { ResultActions(it) }
    }
}

@Composable
private fun ResultActions(r: com.primeraapp.vaistudio.app.ResultFile) {
    val context = LocalContext.current
    var note by remember(r) { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${r.label} · ${"%.1f".format(r.sizeMb)} MB", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                note = runCatching { Files.saveToGallery(context, r); "Guardado en ${if (r.isVideo) "Movies" else "Music"}/VideoAIStudio" }
                    .getOrElse { "No pude guardar: ${it.message}" }
            }) { Text("Guardar") }
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Files.shareIntent(context, r)) }
                    .onFailure { note = "No pude compartir: ${it.message}" }
            }) { Text("Compartir") }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary) }
    }
}
