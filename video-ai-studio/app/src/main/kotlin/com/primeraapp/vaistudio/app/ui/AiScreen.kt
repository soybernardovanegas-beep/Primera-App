@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.primeraapp.vaistudio.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.primeraapp.vaistudio.app.AutoPlan
import com.primeraapp.vaistudio.app.EditorState
import com.primeraapp.vaistudio.app.ProjectViewModel
import com.primeraapp.vaistudio.core.SubtitleCue
import com.primeraapp.vaistudio.core.formatDuration
import com.primeraapp.vaistudio.design.VaiColors

@Composable
fun AiScreen(state: EditorState, vm: ProjectViewModel, onEditor: () -> Unit, scroll: androidx.compose.foundation.ScrollState = rememberScrollState()) {
    val hasClips = state.timeline.clips.isNotEmpty()
    val idle = state.busy == null
    Column(
        Modifier.fillMaxWidth().verticalScroll(scroll).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Herramientas IA", style = MaterialTheme.typography.headlineMedium)

        state.busy?.let { b ->
            Card(colors = CardDefaults.cardColors(containerColor = VaiColors.GraphiteHigh)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(b.label)
                    if (b.progress in 0f..1f) LinearProgressIndicator(progress = { b.progress }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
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
        if (!hasClips) Text("Importa un video en Inicio para usar estas herramientas.", color = VaiColors.TextSecondary)

        var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
        val tabs = listOf("Reels", "Subtítulos", "Audio", "Creativo", "Soporte")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tabs.forEachIndexed { i, l -> FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(l) }) }
        }
        when (tab) {
            0 -> { ReelRoute(state, onEditor); AutoPanel(state, vm, hasClips && idle, onEditor); PodcastPanel(state, vm, hasClips && idle, onEditor); ImagesPanel(state, vm, hasClips && idle, onEditor) }
            1 -> { SubtitlesPanel(state, vm, hasClips && idle); CalloutsPanel(state, vm, hasClips && idle, onEditor); SilencePanel(state, vm, hasClips && idle, onEditor) }
            2 -> MusicPanel(state, vm, idle)
            3 -> { AssistantPanel(state, vm, hasClips && idle); GeneratorPanel(state, vm, idle) }
            else -> {
                SupportPanel(state, vm)
                Panel("Aún no disponible") {
                    Text("Subtítulos animados palabra por palabra y mejora de video (estabilización, resolución) llegan después. No hay botones falsos aquí.",
                        style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun PodcastPanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean, onEditor: () -> Unit) {
    var musicMode by remember { mutableStateOf("ai") }
    var fillers by remember { mutableStateOf(false) }
    var showConsent by remember { mutableStateOf(false) }
    var lang by remember { mutableStateOf("es") }
    val configured = state.transcribeUrl.isNotBlank() && state.transcribeToken.isNotBlank()
    Panel("Podcast largo: edición automática") {
        Text("Para el video grande de un podcast: quita las pausas, genera los subtítulos con estilo podcast y pone música de tu biblioteca al empezar (intro) y al terminar (salida). Todo se puede deshacer desde «Historial» en el Editor.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Música de intro y salida", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ai" to "Elegida por IA", "order" to "En orden", "none" to "Sin música").forEach { (k, n) ->
                FilterChip(selected = musicMode == k, onClick = { musicMode = k }, label = { Text(n) })
            }
        }
        Text(when (musicMode) {
            "ai" -> "La IA lee cómo empieza y cómo termina el episodio y elige dos canciones distintas de tu biblioteca (solo recibe nombres, estilos, la energía y el ritmo que tu teléfono midió al escuchar cada canción, y ese texto; nunca el audio)."
            "order" -> "Usa las dos primeras canciones de tu biblioteca, sin consultar a la IA."
            else -> "No agrega música."
        }, style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Tu biblioteca: ${state.music.size} canción(es)" + if (state.music.isEmpty() && musicMode != "none") " — súbelas en «Mi música» más abajo." else "",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        FilterChip(selected = fillers, onClick = { fillers = !fillers }, label = { Text("Quitar muletillas (eh, mmm…)") })
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { if (configured) showConsent = true else vm.showMessage("Primero configura el servicio de transcripción: Subtítulos → «Servicio».") },
                enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Editar podcast completo") }
            OutlinedButton(onClick = { vm.podcastMusicOnly(musicMode); onEditor() }, enabled = enabled && musicMode != "none") { Text("Solo música de intro y salida") }
        }
        Text("Usa solo música que puedas usar comercialmente: revisa la licencia de cada canción. La intro suena 8 s al empezar y la salida 20 s al final, con entrada y salida suaves; la salida baja cuando hablan.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
    }
    if (showConsent) AlertDialog(
        onDismissRequest = { showConsent = false },
        title = { Text("Enviar audio a internet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Para transcribir, el AUDIO de tu video (no las imágenes) se envía cifrado a tu servicio de transcripción:\n${state.transcribeUrl}\n\nEse servicio usa un modelo de Google. Si eliges música «por IA», también se envían los nombres de tus canciones y un fragmento de texto del inicio y del final. En un podcast largo tarda varios minutos. ¿Continuar?")
                Text("Idioma del audio", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("es" to "Español", "en" to "Inglés", "pt" to "Portugués", "fr" to "Francés", "auto" to "Detectar").forEach { (k, n) ->
                        FilterChip(selected = lang == k, onClick = { lang = k }, label = { Text(n) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showConsent = false; vm.podcastFull(lang, musicMode, fillers); onEditor() }) { Text("Enviar y editar") } },
        dismissButton = { TextButton(onClick = { showConsent = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun CalloutsPanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean, onEditor: () -> Unit) {
    var count by remember { mutableStateOf(5) }
    var showConsent by remember { mutableStateOf(false) }
    val configured = state.transcribeUrl.isNotBlank() && state.transcribeToken.isNotBlank()
    Panel("Textos animados según lo que se dice") {
        Text("Pone en pantalla, con una animación corta, las cifras y las ideas clave cuando se dicen. Necesita los subtítulos. Todo se puede cambiar o deshacer.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Cuántos como máximo", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3, 5, 8, 12).forEach { n -> FilterChip(selected = count == n, onClick = { count = n }, label = { Text("$n") }) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.addCalloutsFromNumbers(count); onEditor() }, enabled = enabled) { Text("Resaltar cifras (sin IA)") }
            Button(onClick = { if (configured) showConsent = true else vm.showMessage("Primero configura el servicio de transcripción: Subtítulos → «Servicio».") },
                enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Ideas clave con IA") }
        }
        Text("Las cifras salen solo de lo que se dice (precios, porcentajes, «10 mil»). La IA solo puede resaltar lo que está en tu video: no inventa datos.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
    }
    if (showConsent) AlertDialog(
        onDismissRequest = { showConsent = false },
        title = { Text("Enviar texto a internet") },
        text = { Text("Se envía el TEXTO de tus subtítulos (no el audio ni el video) cifrado a tu servicio:\n${state.transcribeUrl}\n\nUsa un modelo de Google para elegir qué resaltar. ¿Continuar?") },
        confirmButton = { TextButton(onClick = { showConsent = false; vm.addCalloutsAi(count); onEditor() }) { Text("Enviar y resaltar") } },
        dismissButton = { TextButton(onClick = { showConsent = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun ImagesPanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean, onEditor: () -> Unit) {
    var count by remember { mutableStateOf(3) }
    var showConsent by remember { mutableStateOf(false) }
    val configured = state.transcribeUrl.isNotBlank() && state.transcribeToken.isNotBlank()
    Panel("Imágenes con IA (para reels)") {
        Text("La IA elige momentos donde una imagen ayuda a entender lo que se dice, la crea con Gemini y la pone en pantalla con animación. Necesita los subtítulos. Úsalo sobre todo en los reels (proyectos cortos).",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Cuántas como máximo", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 3, 4, 6).forEach { n -> FilterChip(selected = count == n, onClick = { count = n }, label = { Text("$n") }) }
        }
        Text("Cuesta dinero: cada imagen ≈ US$0,03–0,07 en tu cuenta de Gemini (precio de Google, puede cambiar). Con $count serían ≈ US$${"%.2f".format(count * 0.03)}–${"%.2f".format(count * 0.07)}.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Button(onClick = { if (configured) showConsent = true else vm.showMessage("Primero configura el servicio de transcripción: Subtítulos → «Servicio».") },
            enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Crear imágenes con IA") }
        val imgs = state.timeline.images
        if (imgs.isNotEmpty()) {
            Text("En este proyecto (${imgs.size})", style = MaterialTheme.typography.bodySmall)
            imgs.forEach { im ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${im.startMs.formatDuration()}–${im.endMs.formatDuration()} · ${im.prompt.take(50)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.removeImage(im.id) }) { Text("Quitar") }
                }
            }
            TextButton(onClick = { vm.removeAllImages() }) { Text("Quitar todas") }
        }
        Text("Las imágenes son ilustraciones sin texto, marcas ni personas reales. No las uses como «prueba» de resultados de tu producto: son solo apoyo visual.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
    }
    if (showConsent) AlertDialog(
        onDismissRequest = { showConsent = false },
        title = { Text("Crear imágenes (cuesta dinero)") },
        text = { Text("Se envía a tu servicio el TEXTO de tus subtítulos (no el audio ni el video) y las descripciones de las imágenes, que se crean con Gemini.\n\nCrearé hasta $count imágenes: ≈ US$${"%.2f".format(count * 0.03)}–${"%.2f".format(count * 0.07)} de tu saldo de Gemini. ¿Continuar?") },
        confirmButton = { TextButton(onClick = { showConsent = false; vm.addAiImages(count); onEditor() }) { Text("Crear imágenes") } },
        dismissButton = { TextButton(onClick = { showConsent = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun SilencePanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean, onEditor: () -> Unit) {
    var sens by remember { mutableFloatStateOf(0.5f) }
    var minMs by remember { mutableStateOf(600L) }
    val plan = state.silencePlan
    Panel("Eliminar silencios") {
        Text("Detecta pausas largas en el audio de tus clips. Todo se calcula en tu teléfono. Primero ves cuánto quitaría y tú decides.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Sensibilidad ${(sens * 100).toInt()} %  (más alta = corta más)", style = MaterialTheme.typography.bodySmall)
        Slider(sens, { sens = it })
        Text("Pausa mínima a cortar", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(400L to "0,4 s", 600L to "0,6 s", 1000L to "1 s", 1500L to "1,5 s").forEach { (v, l) ->
                FilterChip(selected = minMs == v, onClick = { minMs = v }, label = { Text(l) })
            }
        }
        Button(onClick = { vm.analyzeSilence(sens, minMs) }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Analizar silencios") }
        if (plan != null) {
            val bring = remember { BringIntoViewRequester() }
            LaunchedEffect(plan) { bring.bringIntoView() }
            Card(Modifier.bringIntoViewRequester(bring), colors = CardDefaults.cardColors(containerColor = VaiColors.GraphiteHigh)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (plan.cuts == 0) Text("No encontré pausas que cortar con estos ajustes.")
                    else Text("Quitaría ${plan.cuts} pausa(s): ${"%.1f".format(plan.removedMs / 1000.0)} s de ${plan.forTimeline.totalMs.formatDuration()}.")
                    if (plan.unreliableClips > 0) Text("${plan.unreliableClips} clip(s) no tienen una voz clara frente al fondo (música o ruido parejo) y no se tocaron.",
                        style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (plan.cuts > 0) Button(onClick = { vm.applySilencePlan(); onEditor() }) { Text("Aplicar") }
                        OutlinedButton(onClick = { vm.discardSilencePlan() }) { Text(if (plan.cuts > 0) "Descartar" else "Cerrar") }
                    }
                    if (plan.cuts > 0) Text("Después puedes deshacer desde el Editor.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun SubtitlesPanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean) {
    var showConfig by remember { mutableStateOf(false) }
    var showConsent by remember { mutableStateOf(false) }
    var oneStep by remember { mutableStateOf(false) }
    var showGlossary by remember { mutableStateOf(false) }
    var lang by remember { mutableStateOf("es") }
    var editing by remember { mutableStateOf<SubtitleCue?>(null) }
    var adding by remember { mutableStateOf(false) }
    val pickSrt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> if (uri != null) vm.importSrt(uri) }
    val cues = state.timeline.subtitles
    val st = state.timeline.subtitleStyle

    Panel("Subtítulos") {
        Text("Se queman en el video al exportar (salvo que los ocultes; ocultarlos no los borra). Puedes generarlos con IA, importar un .srt o escribirlos tú.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (state.transcribeUrl.isBlank() || state.transcribeToken.isBlank()) showConfig = true else showConsent = true
            }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Generar con IA") }
            OutlinedButton(onClick = { showConfig = true }) { Text("Servicio") }
            OutlinedButton(onClick = {
                if (state.transcribeUrl.isBlank() || state.transcribeToken.isBlank()) showConfig = true else { oneStep = true; showConsent = true }
            }, enabled = enabled) { Text("Podcast en 1 paso") }
            OutlinedButton(onClick = { showGlossary = true }) { Text("Diccionario") }
            FilterChip(selected = state.verbatim, onClick = { vm.setVerbatim(!state.verbatim) }, label = { Text("Incluir muletillas") })
        }
        if (state.verbatim) Text("La próxima transcripción conservará los \"eh\", \"mmm\", \"este\"… como subtítulos cortos para poder quitarlos. El modelo no siempre los conserva.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pickSrt.launch(arrayOf("*/*")) }, enabled = enabled) { Text("Importar SRT") }
            OutlinedButton(onClick = { vm.exportSrt() }, enabled = cues.isNotEmpty()) { Text("Exportar SRT") }
            OutlinedButton(onClick = { adding = true }, enabled = enabled) { Text("Agregar en el cabezal") }
            if (cues.isNotEmpty()) OutlinedButton(onClick = { vm.shortenSubtitles() }) { Text("Acortar líneas") }
            if (cues.isNotEmpty()) {   // ajuste fino de sincronía: mueve todos los subtítulos juntos
                OutlinedButton(onClick = { vm.shiftSubtitles(-500) }) { Text("Antes 0,5 s") }
                OutlinedButton(onClick = { vm.shiftSubtitles(-100) }) { Text("Antes 0,1 s") }
                OutlinedButton(onClick = { vm.shiftSubtitles(100) }) { Text("Después 0,1 s") }
                OutlinedButton(onClick = { vm.shiftSubtitles(500) }) { Text("Después 0,5 s") }
            }
            if (cues.isNotEmpty()) OutlinedButton(onClick = { vm.analyzeFillers() }) { Text("Quitar muletillas") }
            if (cues.isNotEmpty()) FilterChip(selected = state.timeline.subtitlesHidden, onClick = { vm.setSubtitlesHidden(!state.timeline.subtitlesHidden) }, label = { Text(if (state.timeline.subtitlesHidden) "Subtítulos ocultos (tocar para mostrar)" else "Ocultar subtítulos") })
            if (cues.isNotEmpty()) TextButton(onClick = { vm.clearSubtitles() }) { Text("Borrar todos") }
        }
        state.result?.takeIf { !it.isVideo && !it.isAudio }?.let { ResultActions(it) }

        if (cues.isNotEmpty()) {
            var showDesign by remember { mutableStateOf(false) }
            var showList by remember { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showDesign = !showDesign }) { Text(if (showDesign) "Ocultar forma y tamaño" else "Forma y tamaño") }
                OutlinedButton(onClick = { showList = !showList }) { Text(if (showList) "Ocultar lista" else "Ver lista (${cues.size})") }
            }
            if (showDesign) SubtitleDesignMenu(st) { vm.setSubtitleStyle(it) }
            if (showList) {
                Text("${cues.size} subtítulo(s). Toca uno para editarlo.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    cues.forEach { c ->
                        Row(Modifier.fillMaxWidth().clickable { editing = c }, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.text.replace("\n", " "), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${c.startMs.formatDuration()} → ${c.endMs.formatDuration()}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                            }
                            IconButton(onClick = { vm.removeSubtitle(c.id) }) { Icon(Icons.Filled.Delete, "Quitar") }
                        }
                    }
                }
            } else Text("${cues.size} subtítulo(s) generados. La lista está oculta para no alargar la pantalla.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        }
    }

    if (showConsent) AlertDialog(
        onDismissRequest = { showConsent = false },
        title = { Text("Enviar audio a internet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Para transcribir, el AUDIO de tu video (no las imágenes) se envía cifrado a tu servicio de transcripción:\n${state.transcribeUrl}\n\nese servicio usa un modelo de Google para convertirlo en texto. ¿Continuar?")
                Text("Idioma del audio", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("es" to "Español", "en" to "Inglés", "pt" to "Portugués", "fr" to "Francés", "auto" to "Detectar").forEach { (k, n) ->
                        FilterChip(selected = lang == k, onClick = { lang = k }, label = { Text(n) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { showConsent = false; if (oneStep) vm.podcastOneStep(lang) else vm.transcribe(lang); oneStep = false }) { Text("Enviar y transcribir") } },
        dismissButton = { TextButton(onClick = { showConsent = false; oneStep = false }) { Text("Cancelar") } },
    )
    if (showGlossary) {
        var text by remember { mutableStateOf(state.glossary) }
        AlertDialog(
            onDismissRequest = { showGlossary = false },
            title = { Text("Diccionario de correcciones") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Una regla por línea: «mal=bien». Ejemplo: dropy=Dropi. Se aplica sola al generar subtítulos y puedes aplicarla a los que ya tienes. Cambia palabras completas, sin importar mayúsculas.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(text, { text = it }, minLines = 4, maxLines = 8, label = { Text("Reglas") })
                }
            },
            confirmButton = { TextButton(onClick = { vm.setGlossary(text); showGlossary = false }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { vm.setGlossary(text); vm.applyGlossary(); showGlossary = false }) { Text("Guardar y aplicar") } },
        )
    }
    if (showConfig) ConfigDialog(state, onSave = { u, t -> vm.saveTranscribeConfig(u, t); showConfig = false }, onDismiss = { showConfig = false })
    if (adding) CueDialog(null, defaultStart = state.playheadMs, onSave = { vm.addSubtitleAtPlayhead(it.text) ; adding = false }, onDismiss = { adding = false })
    editing?.let { c -> CueDialog(c, defaultStart = c.startMs, onSave = { vm.updateSubtitle(it); editing = null }, onDismiss = { editing = null }) }
}

@Composable
private fun ConfigDialog(state: EditorState, onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
    var url by remember { mutableStateOf(state.transcribeUrl) }
    var token by remember { mutableStateOf(state.transcribeToken) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Servicio de transcripción") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("La app no lleva ninguna clave de IA. Necesitas desplegar el servicio de la carpeta backend/ (ver su README) y poner aquí su dirección https y su código.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(url, { url = it }, label = { Text("Dirección (https://...)") }, singleLine = true)
                OutlinedTextField(token, { token = it }, label = { Text("Código (APP_TOKEN)") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(url, token) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun CueDialog(cue: SubtitleCue?, defaultStart: Long, onSave: (SubtitleCue) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(cue?.text ?: "") }
    var start by remember { mutableStateOf("%.2f".format((cue?.startMs ?: defaultStart) / 1000.0)) }
    var end by remember { mutableStateOf("%.2f".format((cue?.endMs ?: (defaultStart + 2500)) / 1000.0)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (cue == null) "Nuevo subtítulo" else "Editar subtítulo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it }, label = { Text("Texto") }, maxLines = 3)
                if (cue != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(start, { start = it }, label = { Text("Inicio (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(end, { end = it }, label = { Text("Fin (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = {
                val s = ((start.replace(',', '.').toDoubleOrNull() ?: 0.0) * 1000).toLong().coerceAtLeast(0)
                val e = ((end.replace(',', '.').toDoubleOrNull() ?: 0.0) * 1000).toLong()
                onSave((cue ?: SubtitleCue(startMs = s, endMs = e, text = text)).copy(text = text.trim(), startMs = s, endMs = e))
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun AssistantPanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean) {
    var text by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    val configured = state.transcribeUrl.isNotBlank() && state.transcribeToken.isNotBlank()
    Panel("Asistente por instrucciones") {
        Text("Escribe qué quieres (ej. \"quita los silencios, ponle subtítulos amarillos y déjalo en 30 s\"). Solo se envía tu texto y la duración del video; el asistente propone un plan y tú lo apruebas antes de que se haga algo.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        if (!configured) Text("Configura el servicio en Subtítulos (botón de servicio) para usarlo.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        OutlinedTextField(text, { text = it.take(600) }, label = { Text("Instrucción") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
        Button(onClick = { vm.requestAssistantPlan(text) }, enabled = enabled && configured && text.isNotBlank()) { Text("Proponer plan") }
        state.assistantPlan?.let { plan ->
            if (plan.actions.isNotEmpty()) {
                Text("Plan propuesto (quita lo que no quieras):", style = MaterialTheme.typography.titleSmall)
                plan.actions.forEachIndexed { i, a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}. ${a.describe()}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { vm.removeAssistantAction(i) }) { Icon(Icons.Filled.Delete, contentDescription = "Quitar del plan") }
                    }
                }
            }
            if (plan.unsupported.isNotEmpty()) {
                Text("No puedo hacer esto todavía:", style = MaterialTheme.typography.titleSmall)
                plan.unsupported.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (plan.actions.isNotEmpty()) Button(onClick = { if (plan.sendsAudio) consent = true else vm.applyAssistantPlan() }, enabled = enabled) { Text("Aplicar plan") }
                OutlinedButton(onClick = { vm.discardAssistantPlan() }) { Text(if (plan.actions.isNotEmpty()) "Descartar" else "Cerrar") }
            }
        }
    }
    if (consent) AlertDialog(
        onDismissRequest = { consent = false },
        title = { Text("Este plan envía el audio") },
        text = { Text("Para generar subtítulos, el AUDIO de tu video (no el video) se enviará a tu servicio de transcripción en internet. Si tu video tiene datos privados, no continúes.") },
        confirmButton = { TextButton(onClick = { consent = false; vm.applyAssistantPlan() }) { Text("Entiendo, aplicar") } },
        dismissButton = { TextButton(onClick = { consent = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun GeneratorPanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean) {
    var idea by remember { mutableStateOf("") }
    val configured = state.transcribeUrl.isNotBlank() && state.transcribeToken.isNotBlank()
    val clip = LocalClipboardManager.current
    Panel("Generador de contenido") {
        Text("Describe tu video o producto y recibe ganchos, guion, llamados a la acción, textos en pantalla, títulos y hashtags. Solo se envía tu texto.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        OutlinedTextField(idea, { idea = it.take(600) }, label = { Text("Producto o idea del video") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
        Button(onClick = { vm.generateContent(idea) }, enabled = enabled && configured && idea.isNotBlank()) { Text("Generar") }
        if (!configured) Text("Configura el servicio en Subtítulos para usarlo.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        state.generated?.let { g ->
            Text("Revisa todo antes de usarlo: la IA puede inventar o exagerar datos (precios, ciudades, garantías).", style = MaterialTheme.typography.bodySmall, color = VaiColors.Violet)
            @Composable fun block(title: String, items: List<String>) {
                if (items.isEmpty()) return
                Text(title, style = MaterialTheme.typography.titleSmall)
                items.forEach { line ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(line, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { clip.setText(AnnotatedString(line)); vm.showMessage("Copiado.") }) { Text("Copiar") }
                    }
                }
            }
            block("Ganchos", g.hooks)
            block("Guion", listOfNotNull(g.script.takeIf { it.isNotBlank() }))
            block("Llamados a la acción", g.ctas)
            block("Textos en pantalla", g.onScreenTexts)
            block("Títulos", g.titles)
            block("Descripción", listOfNotNull(g.description.takeIf { it.isNotBlank() }))
            block("Hashtags", listOfNotNull(g.hashtags.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#$it" }))
            TextButton(onClick = { vm.clearGenerated() }) { Text("Cerrar resultados") }
        }
    }
}

@Composable
private fun MusicPanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean) {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        vm.importMusicLibrary(uris.map { u ->
            val name = ctx.contentResolver.query(u, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && i >= 0) c.getString(i) else null
            } ?: "cancion"
            u to name
        })
    }
    var open by remember { mutableStateOf(false) }
    Panel("Mi música") {
        Text("Sube aquí las canciones que quieras usar y márcales el estilo. La app no descarga música por su cuenta: usa solo música que puedas usar comercialmente (revisa la licencia de donde la bajes) y, si exige dar crédito, ponlo en tu publicación. La IA elige entre estas canciones para cada reel.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // además de "audio/*" se aceptan archivos de tipo desconocido: algunos MP3 pasados desde el PC o descargados llegan sin tipo y el selector los oculta
            Button(onClick = { pick.launch(arrayOf("audio/*", "application/ogg", "application/octet-stream")) }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Subir canciones") }
            OutlinedButton(onClick = { pick.launch(arrayOf("*/*")) }, enabled = enabled) { Text("Ver todos los archivos") }
            if (state.music.isNotEmpty()) OutlinedButton(onClick = { open = !open }) { Text(if (open) "Ocultar lista" else "Ver lista (${state.music.size})") }
        }
        Text("Si el selector sale vacío («Recientes: sin elementos»), no es que no tengas canciones: abre el menú ☰ del selector, entra a «Almacenamiento interno» y busca la carpeta donde las guardaste (Descargas, Música, Documents…). Si siguen sin salir, toca «Ver todos los archivos».",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        state.musicReport?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (state.music.isEmpty()) Text("Aún no hay canciones.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        else if (!open) Text("${state.music.size} canción(es) en la biblioteca.", style = MaterialTheme.typography.bodySmall)
        if (open) Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.music.forEach { m ->
                Card(colors = CardDefaults.cardColors(containerColor = VaiColors.GraphiteHigh)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${m.name} · ${m.durationMs / 60000}:${"%02d".format(m.durationMs / 1000 % 60)}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { vm.removeMusicTrack(m.id) }) { Text("Quitar") }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            com.primeraapp.vaistudio.core.MusicMoods.ALL.forEach { tag ->
                                val on = tag in m.tags
                                FilterChip(selected = on, onClick = { vm.setMusicTags(m.id, if (on) m.tags - tag else m.tags + tag) }, label = { Text(tag) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoPanel(state: EditorState, vm: ProjectViewModel, enabled: Boolean, onEditor: () -> Unit) {
    var target by remember { mutableStateOf(30) }
    var reelSec by remember { mutableStateOf(30) }
    var reelCount by remember { mutableStateOf(3) }
    var musicMode by remember { mutableStateOf("none") }
    var hook by remember { mutableStateOf(true) }
    val plan = state.autoPlan
    Panel("Edición automática") {
        Text("Todo se calcula en tu teléfono, sin enviar nada. NO es inteligencia artificial: mira cambios de imagen, movimiento, volumen y brillo, así que no entiende qué pasa en el video. Siempre ves la propuesta antes de aplicarla. Tarda unos segundos por cada minuto de video.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Button(onClick = { vm.analyzeScenes() }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Dividir por escenas") }
        Button(onClick = { vm.analyzeReframe() }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Reencuadrar a vertical (sigue la cara)") }
        Text("Para videos horizontales: centra el recorte vertical en la persona que habla. Usa el detector de caras de Android (caras de frente) o, si no hay, el movimiento. Posición fija por clip.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Resumen de mejores momentos (duración objetivo)", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 45, 60).forEach { v -> FilterChip(selected = target == v, onClick = { target = v }, label = { Text("$v s") }) }
        }
        Button(onClick = { vm.analyzeHighlights(target) }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Buscar mejores momentos") }
        Text("Reels de los mejores momentos", style = MaterialTheme.typography.titleSmall)
        Text("Saca varios reels del mismo video: cada uno es un tramo continuo de los más activos. Se guardan como proyectos nuevos y el video actual no cambia.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 3, 5).forEach { v -> FilterChip(selected = reelCount == v, onClick = { reelCount = v }, label = { Text("$v reels") }) }
            listOf(15, 30, 45, 60).forEach { v -> FilterChip(selected = reelSec == v, onClick = { reelSec = v }, label = { Text("de $v s") }) }
        }
        FilterChip(selected = hook, onClick = { hook = !hook }, label = { Text("Título como texto de gancho (3 s)") })
        Text("Paquetes de estilo", style = MaterialTheme.typography.titleSmall)
        Text("Guarda el estilo de subtítulos, el encuadre, el formato, el gancho y la música que tienes ahora como un paquete, y úsalo luego con un toque. Al usarlo cambia el estilo de subtítulos del video abierto.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        var packName by remember { mutableStateOf("") }
        var savingPack by remember { mutableStateOf(false) }
        state.reelPacks.forEach { p ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(p.name + " · " + (if (p.hook) "gancho" else "sin gancho") + " · " + when (p.musicMode) { "ai" -> "música IA"; "order" -> "música en orden"; else -> "sin música" }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { vm.applyReelPack(p); hook = p.hook; musicMode = p.musicMode }) { Text("Usar") }
                TextButton(onClick = { vm.deleteReelPack(p.id) }) { Text("Borrar") }
            }
        }
        OutlinedButton(onClick = { savingPack = true }) { Text("Guardar estilo actual como paquete") }
        if (savingPack) AlertDialog(
            onDismissRequest = { savingPack = false },
            title = { Text("Nombre del paquete") },
            text = { OutlinedTextField(packName, { packName = it }, singleLine = true, label = { Text("Por ejemplo: Podcast vertical") }) },
            confirmButton = { TextButton(onClick = { vm.saveReelPack(packName, hook, musicMode); savingPack = false; packName = "" }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { savingPack = false }) { Text("Cancelar") } },
        )
        Text("Encuadre de los reels (si el video es horizontal)", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0f to "Llenar (recorta)", 0.5f to "Medio", 1f to "Todo el cuadro").forEach { (v, l) ->
                FilterChip(selected = kotlin.math.abs(state.reelFit - v) < 0.05f, onClick = { vm.setReelFit(v) }, label = { Text(l) })
            }
        }
        Text("Música de fondo", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = musicMode == "none", onClick = { musicMode = "none" }, label = { Text("Sin música") })
            FilterChip(selected = musicMode == "ai", onClick = { musicMode = "ai" }, label = { Text("Elegida por IA") })
            FilterChip(selected = musicMode == "order", onClick = { musicMode = "order" }, label = { Text("En orden") })
        }
        if (musicMode != "none" && state.music.isEmpty()) Text("Tu biblioteca está vacía: sube canciones en el panel \"Mi música\".", style = MaterialTheme.typography.bodySmall, color = VaiColors.Violet)
        Button(onClick = { vm.analyzeReelsAi(reelCount, reelSec, musicMode, hook) }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Crear reels con IA") }
        Text("La IA lee el texto de los subtítulos (si faltan, los genera ella primero) y elige tramos con gancho e idea completa. Solo se envía el texto a tu servicio, no el video ni el audio.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        OutlinedButton(onClick = { vm.analyzeReels(reelCount, reelSec, musicMode) }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Crear reels sin IA (movimiento y volumen)") }
        Text("Reels de tramos que yo elijo", style = MaterialTheme.typography.titleSmall)
        Text("Tú decides qué partes del video: en «Editor» mueve el cabezal al inicio, vuelve aquí y toca «Marcar inicio»; luego mueve el cabezal al final y toca «Agregar tramo». Se usan la música y el gancho de arriba.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Cabezal en ${state.playheadMs.formatDuration()}" + (state.reelMarkMs?.let { " · inicio marcado en ${it.formatDuration()}" } ?: ""), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.markReelStart() }, enabled = enabled) { Text("Marcar inicio") }
            OutlinedButton(onClick = { vm.addReelRange() }, enabled = enabled && state.reelMarkMs != null) { Text("Agregar tramo") }
            if (state.reelRanges.isNotEmpty()) TextButton(onClick = { vm.clearReelRanges() }) { Text("Borrar tramos") }
        }
        state.reelRanges.forEachIndexed { i, r ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${i + 1}) ${r.first.formatDuration()}–${(r.last + 1).formatDuration()} (${((r.last + 1 - r.first) / 1000)} s)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.removeReelRange(i) }) { Text("Quitar") }
            }
        }
        if (state.reelRanges.isNotEmpty()) Button(onClick = { vm.planManualReels(musicMode, hook) }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Crear reels de estos ${state.reelRanges.size} tramos") }
        Button(onClick = { vm.analyzeAutoColor() }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Mejorar color automáticamente") }
        Button(onClick = { vm.analyzeVolume() }, enabled = enabled, shape = RoundedCornerShape(16.dp)) { Text("Nivelar volumen de la voz entre clips") }
        if (plan != null) {
            val bring = remember { BringIntoViewRequester() }
            LaunchedEffect(plan) { bring.bringIntoView() }
            Card(Modifier.bringIntoViewRequester(bring), colors = CardDefaults.cardColors(containerColor = VaiColors.GraphiteHigh)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (plan.isEmpty) "No encontré nada que cambiar con este video." else plan.summary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!plan.isEmpty) Button(onClick = { vm.applyAutoPlan(); if (plan !is AutoPlan.Reels) onEditor() }) { Text(if (plan is AutoPlan.Reels) "Crear ${plan.windows.size} proyecto(s)" else "Aplicar") }
                        OutlinedButton(onClick = { vm.discardAutoPlan() }) { Text(if (plan.isEmpty) "Cerrar" else "Descartar") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupportPanel(state: EditorState, vm: ProjectViewModel) {
    val ctx = LocalContext.current
    var log by remember { mutableStateOf<String?>(null) }
    Panel("Soporte") {
        Text("Tu uso diario del servicio de IA y el registro de fallos de la app. Nada se envía solo: tú decides si compartes el registro.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        OutlinedButton(onClick = { vm.refreshUsage() }) { Text("Ver mi uso de hoy") }
        state.usageText?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        OutlinedButton(onClick = { vm.loadTeamUsage() }) { Text("Uso del equipo (administrador)") }
        state.teamUsage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        var diag by remember { mutableStateOf<String?>(null) }
        OutlinedButton(onClick = { diag = vm.diagnosticsReport() }) { Text("Diagnóstico (qué tarda y qué falla)") }
        diag?.let { d ->
            Text(d, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_SUBJECT, "Diagnóstico de Video AI Studio").putExtra(android.content.Intent.EXTRA_TEXT, d)
                    ctx.startActivity(android.content.Intent.createChooser(i, "Compartir diagnóstico"))
                }) { Text("Compartir") }
                OutlinedButton(onClick = { vm.clearDiagnostics(); diag = vm.diagnosticsReport() }) { Text("Borrar") }
            }
        }
        OutlinedButton(onClick = { log = vm.crashLog() }) { Text("Ver registro de fallos") }
        log?.let { l ->
            if (l.isBlank()) Text("No hay fallos registrados.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            else {
                Text("${l.length} caracteres. Puede mencionar nombres de archivos de tu teléfono: revísalo antes de compartir.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_SUBJECT, "Fallos de Video AI Studio").putExtra(android.content.Intent.EXTRA_TEXT, l.takeLast(20_000))
                        ctx.startActivity(android.content.Intent.createChooser(i, "Compartir registro"))
                    }) { Text("Compartir") }
                    OutlinedButton(onClick = { vm.clearCrashLog(); log = "" }) { Text("Borrar") }
                }
            }
        }
    }
}

/** Ruta para sacar reels, paso por paso: lo que ya está hecho y cuál sigue. Solo orienta; cada paso se hace en su panel. */
@Composable
private fun ReelRoute(state: EditorState, onEditor: () -> Unit) {
    val steps = listOf(
        Triple("Importa tu video", state.timeline.clips.isNotEmpty(), "En Inicio o Editor, importa el video largo."),
        Triple("Genera los subtítulos", state.timeline.subtitles.isNotEmpty(), "Panel «Subtítulos» más abajo: transcribe con IA."),
        Triple("Elige la música (opcional)", state.timeline.tracks.any { it.kind == com.primeraapp.vaistudio.core.TrackKind.MUSIC } || state.projects.any { it.name.startsWith("Reel ") }, "Se puede agregar al crear los reels o después en el Editor."),
        Triple("Crea los reels", state.projects.any { it.name.startsWith("Reel ") }, "Panel «Edición automática»: «Crear reels con IA» o con los tramos que tú elijas."),
        Triple("Revisa y exporta", false, "En Proyectos: abre un reel, revísalo y usa «Exportar todos los reels»."),
    )
    val next = steps.indexOfFirst { !it.second }
    Card(colors = CardDefaults.cardColors(containerColor = VaiColors.GraphiteHigh)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Ruta para crear reels", style = MaterialTheme.typography.titleSmall)
            steps.forEachIndexed { i, (name, done, hint) ->
                val mark = if (done) "✓" else if (i == next) "▶" else "○"
                Text("$mark  ${i + 1}. $name", color = if (i == next) VaiColors.Violet else if (done) VaiColors.TextSecondary else VaiColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium)
                if (i == next) Text(hint, style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            }
            if (next == 0) TextButton(onClick = onEditor) { Text("Ir al Editor") }
        }
    }
}
