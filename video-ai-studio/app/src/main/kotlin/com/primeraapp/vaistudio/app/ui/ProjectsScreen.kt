package com.primeraapp.vaistudio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.primeraapp.vaistudio.app.EditorState
import com.primeraapp.vaistudio.app.ProjectViewModel
import com.primeraapp.vaistudio.core.formatDuration
import com.primeraapp.vaistudio.design.VaiColors
import com.primeraapp.vaistudio.projects.ProjectMeta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(state: EditorState, vm: ProjectViewModel, onOpened: () -> Unit, listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState()) {
    var renaming by remember { mutableStateOf<ProjectMeta?>(null) }
    var deleting by remember { mutableStateOf<ProjectMeta?>(null) }
    val fmt = remember { SimpleDateFormat("d MMM yyyy HH:mm", Locale("es")) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Mis proyectos", style = MaterialTheme.typography.headlineMedium)
        Text("Se guardan solos mientras editas. Guardamos la estructura de edición, no copias de tus videos.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Button(onClick = { vm.newProject(); onOpened() }, shape = RoundedCornerShape(16.dp)) { Text("Nuevo proyecto") }
        var query by remember { mutableStateOf("") }
        var filter by remember { mutableStateOf(0) }   // 0 todos, 1 reels, 2 otros
        androidx.compose.material3.OutlinedTextField(query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("Buscar proyecto") })
        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Todos", "Reels", "Otros", "Revisar", "Listos", "Descartados").forEachIndexed { i, l -> androidx.compose.material3.FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(l) }) }
        }
        val shown = state.projects.filter { p ->
            (query.isBlank() || p.name.contains(query.trim(), ignoreCase = true)) && when (filter) {
                1 -> p.name.startsWith("Reel "); 2 -> !p.name.startsWith("Reel ")
                3 -> p.status == "review"; 4 -> p.status == "ready"; 5 -> p.status == "discarded"
                else -> true
            }
        }
        val reelCount = state.projects.count { it.name.startsWith("Reel ") }
        if (reelCount > 0) androidx.compose.material3.OutlinedButton(onClick = { vm.exportAllReels() }, enabled = state.busy == null, shape = RoundedCornerShape(16.dp)) { Text("Exportar todos los reels ($reelCount)") }
        state.busy?.let { b -> Text(b.label, style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary) }
        if (state.batchResults.isNotEmpty()) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var note by remember(state.batchResults) { mutableStateOf<String?>(null) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${state.batchResults.size} reel(s) exportado(s)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedButton(onClick = {
                        note = runCatching { state.batchResults.forEach { com.primeraapp.vaistudio.app.Files.saveToGallery(ctx, it) }; "Guardados en Movies/VideoAIStudio" }.getOrElse { "No pude guardar: ${it.message}" }
                    }) { Text("Guardar todos") }
                    androidx.compose.material3.OutlinedButton(onClick = {
                        runCatching { ctx.startActivity(com.primeraapp.vaistudio.app.Files.shareManyIntent(ctx, state.batchResults)) }.onFailure { note = "No pude compartir: ${it.message}" }
                    }) { Text("Compartir todos") }
                }
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary) }
            }
        }
        state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (state.projects.isEmpty()) Text("Aún no tienes proyectos. Importa un video para crear el primero.", color = VaiColors.TextSecondary)
        else if (shown.isEmpty()) Text("Ningún proyecto coincide con la búsqueda.", color = VaiColors.TextSecondary)
        else Text("${shown.size} de ${state.projects.size} proyecto(s)", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { p ->
                val current = p.id == state.projectId
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (current) VaiColors.GraphiteHigh else VaiColors.Graphite, RoundedCornerShape(16.dp))
                        .clickable { vm.openProject(p.id); onOpened() }.padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name + if (current) "  ·  abierto" else "", maxLines = 1)
                        Text("${statusLabel(p.status)}${p.clipCount} clip(s) · ${p.durationMs.formatDuration()} · ${fmt.format(Date(p.updatedAt))}",
                            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                    }
                    var menu by remember(p.id) { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { menu = true }) { Text("Estado") }
                        androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            listOf("" to "Sin marca", "review" to "Revisar", "ready" to "Listo para publicar", "discarded" to "Descartado").forEach { (k, l) ->
                                androidx.compose.material3.DropdownMenuItem(text = { Text(l) }, onClick = { vm.setProjectStatus(p.id, k); menu = false })
                            }
                        }
                    }
                    IconButton(onClick = { renaming = p }) { Icon(Icons.Filled.Edit, "Renombrar") }
                    IconButton(onClick = { vm.duplicateProject(p.id) }) { Icon(Icons.Filled.ContentCopy, "Duplicar") }
                    IconButton(onClick = { deleting = p }) { Icon(Icons.Filled.Delete, "Eliminar") }
                }
            }
        }
    }

    renaming?.let { p ->
        var name by remember(p.id) { mutableStateOf(p.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Renombrar proyecto") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.renameProject(p.id, name); renaming = null }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancelar") } },
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Eliminar \"${p.name}\"?") },
            text = { Text("Se borra el proyecto y sus audios (limpiados, música y voz). Tus videos originales no se tocan.") },
            confirmButton = { TextButton(onClick = { vm.deleteProject(p.id); deleting = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
}

private fun statusLabel(status: String) = when (status) { "review" -> "🔍 Revisar · "; "ready" -> "✅ Listo · "; "discarded" -> "✖ Descartado · "; else -> "" }
