package com.primeraapp.vaistudio.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.primeraapp.vaistudio.app.EditorState
import com.primeraapp.vaistudio.app.ProjectViewModel
import com.primeraapp.vaistudio.core.Template
import com.primeraapp.vaistudio.core.Templates
import com.primeraapp.vaistudio.core.UserTemplate
import com.primeraapp.vaistudio.design.VaiColors

@Composable
fun TemplatesScreen(state: EditorState, vm: ProjectViewModel, onEditor: () -> Unit, scroll: androidx.compose.foundation.ScrollState = rememberScrollState()) {
    var chosen by remember { mutableStateOf<Template?>(null) }
    var chosenUser by remember { mutableStateOf<UserTemplate?>(null) }
    var saving by remember { mutableStateOf(false) }
    val hasClips = state.timeline.clips.isNotEmpty()
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Plantillas", style = MaterialTheme.typography.headlineMedium)
        Text("Recetas que se aplican a TU video: ponen textos, estilo de subtítulos y formato. No traen videos, música ni textos de ejemplo: los escribes tú.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        if (!hasClips) Text("Importa un video en Inicio para usar una plantilla.", color = VaiColors.TextSecondary)
        Templates.all.forEach { t ->
            Panel(t.name) {
                Text(t.description, style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                Button(onClick = { if (t.fields.isEmpty()) { if (vm.applyTemplate(t.id, emptyMap())) onEditor() } else chosen = t }, enabled = hasClips) { Text("Usar") }
            }
        }
        Panel("Mis plantillas") {
            Text("Guarda los textos (posición, color, tiempos) y el estilo de subtítulos del video que tienes abierto como plantilla, y úsalos en otros videos escribiendo textos nuevos.",
                style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            Button(onClick = { saving = true }, enabled = hasClips) { Text("Guardar el video actual como plantilla") }
            if (state.userTemplates.isEmpty()) Text("Aún no tienes plantillas guardadas.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            state.userTemplates.forEach { u ->
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("${u.name} · ${u.slots.size} texto(s)", Modifier.weight(1f))
                    TextButton(onClick = { if (u.slots.isEmpty()) { if (vm.applyUserTemplate(u, emptyList())) onEditor() } else chosenUser = u }, enabled = hasClips) { Text("Usar") }
                    TextButton(onClick = { vm.deleteUserTemplate(u.id) }) { Text("Borrar") }
                }
            }
        }
    }
    if (saving) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saving = false }, title = { Text("Guardar plantilla") },
            text = { OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nombre") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.saveAsTemplate(name); saving = false }, enabled = name.isNotBlank()) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { saving = false }) { Text("Cancelar") } },
        )
    }
    chosenUser?.let { u ->
        val values = remember(u.id) { mutableStateOf(List(u.slots.size) { "" }) }
        AlertDialog(
            onDismissRequest = { chosenUser = null }, title = { Text(u.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    u.slots.forEachIndexed { i, sl ->
                        OutlinedTextField(values.value[i], { v -> values.value = values.value.toMutableList().also { it[i] = v.take(60) } },
                            label = { Text(if (sl.fromEnd) "Texto del final" else "Texto del inicio") }, placeholder = { Text(sl.label) }, singleLine = true)
                    }
                    Text("Revisa que el precio y las condiciones sean los reales.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                }
            },
            confirmButton = { TextButton(onClick = { if (vm.applyUserTemplate(u, values.value)) { chosenUser = null; onEditor() } },
                enabled = values.value.all { it.isNotBlank() }) { Text("Aplicar") } },
            dismissButton = { TextButton(onClick = { chosenUser = null }) { Text("Cancelar") } },
        )
    }
    chosen?.let { t ->
        val values = remember(t.id) { mutableStateOf(t.fields.associate { it.key to "" }) }
        AlertDialog(
            onDismissRequest = { chosen = null },
            title = { Text(t.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    t.fields.forEach { f ->
                        OutlinedTextField(values.value.getValue(f.key), { v -> values.value = values.value + (f.key to v.take(f.maxLen)) },
                            label = { Text(f.label) }, placeholder = { Text(f.hint) }, singleLine = true)
                    }
                    Text("Revisa que el precio y las condiciones sean los reales.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                }
            },
            confirmButton = { TextButton(onClick = { if (vm.applyTemplate(t.id, values.value)) { chosen = null; onEditor() } },
                enabled = values.value.values.all { it.isNotBlank() }) { Text("Aplicar") } },
            dismissButton = { TextButton(onClick = { chosen = null }) { Text("Cancelar") } },
        )
    }
}
