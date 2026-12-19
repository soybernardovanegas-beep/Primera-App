package com.primeraapp.vaistudio.app.ui

import android.Manifest
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import com.primeraapp.vaistudio.core.Severity
import com.primeraapp.vaistudio.core.ViewMath
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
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
import com.primeraapp.vaistudio.core.AudioTrack
import com.primeraapp.vaistudio.core.TextOverlay
import com.primeraapp.vaistudio.core.TrackKind
import com.primeraapp.vaistudio.core.formatDuration
import com.primeraapp.vaistudio.design.VaiColors
import com.primeraapp.vaistudio.video.ExportPreset

@Composable
fun EditorScreen(state: EditorState, vm: ProjectViewModel, scroll: androidx.compose.foundation.ScrollState = rememberScrollState()) {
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

    val pickMusic = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && i >= 0) c.getString(i) else null
            } ?: "música"
            vm.addMusic(uri, name)
        }
    }
    val startRecording = {
        if (vm.startVoice() && !playing) control.toggle()
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else vm.showMessage("Sin permiso de micrófono no puedo grabar la voz.")
    }
    val onRecordClick = {
        if (state.recording) { vm.stopVoice(); if (playing) control.toggle() }
        else if (androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            == android.content.pm.PackageManager.PERMISSION_GRANTED) startRecording()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    var showHistory by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
    // Parte fija: aviso de tarea, vista previa y controles de reproducción. Siempre a la vista mientras cambias ajustes abajo.
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        SaveStatus(state)
        EditorDialogs(state, vm)
        state.message?.let {
            Card(colors = CardDefaults.cardColors(containerColor = VaiColors.GraphiteHigh)) {
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.dismissMessage() }) { Text("OK") }
                }
            }
        }

        var grid by remember { mutableStateOf(false) }
        var subMenu by remember { mutableStateOf(false) }
        if (showHistory) HistoryDialog(state, vm) { showHistory = false }
        if (subMenu) AlertDialog(
            onDismissRequest = { subMenu = false },
            title = { Text("Subtítulos: forma y tamaño") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { SubtitleDesignMenu(state.timeline.subtitleStyle) { vm.setSubtitleStyle(it) } } },
            confirmButton = { TextButton(onClick = { subMenu = false }) { Text("Listo") } },
        )
        // ---- Vista previa (con la proporción del formato de exportación) ----
        val ratio = state.preset.width.toFloat() / state.preset.height
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val shape = if (ratio < 1f) Modifier.height(230.dp).aspectRatio(ratio) else Modifier.fillMaxWidth().aspectRatio(ratio)
            BoxWithConstraints(shape.clip(RoundedCornerShape(20.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                if (state.timeline.clips.isEmpty()) Text("Importa un video para previsualizarlo", color = VaiColors.TextSecondary)
                else {
                    PreviewPlayer(state, vm, control) { playing = it }
                    // Pellizcar = zoom a la imagen del clip actual; arrastrar = moverla (solo con zoom > 1).
                    val clipNow = rememberUpdatedState(state.selected)
                    val wPx = constraints.maxWidth.toFloat(); val hPx = constraints.maxHeight.toFloat()
                    Box(Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val c = clipNow.value ?: return@detectTransformGestures
                            val z = (c.zoom * zoom).coerceIn(1f, 4f)
                            val k = (z - 1f).coerceAtLeast(0.05f)
                            vm.setFrame(z, if (z > 1f) c.panX - 2f * pan.x / (wPx * k) else 0f, if (z > 1f) c.panY - 2f * pan.y / (hPx * k) else 0f)
                        }
                    })
                    if (grid) {
                        val gc = Color.White.copy(alpha = 0.55f); val gc2 = Color.White.copy(alpha = 0.25f)
                        listOf(1, 2).forEach { k ->
                            Box(Modifier.offset(x = maxWidth * k / 3).width(1.dp).fillMaxHeight().background(gc))
                            Box(Modifier.offset(y = maxHeight * k / 3).height(1.dp).fillMaxWidth().background(gc))
                        }
                        Box(Modifier.offset(x = maxWidth / 2).width(1.dp).fillMaxHeight().background(gc2))
                        Box(Modifier.offset(y = maxHeight / 2).height(1.dp).fillMaxWidth().background(gc2))
                    }
                    state.timeline.images.filter { state.playheadMs in it.startMs..it.endMs }.forEach { im ->
                        val f = com.primeraapp.vaistudio.core.TextAnimator.frame(im.anim, state.playheadMs, im.startMs, im.endMs)
                        val bmp = remember(im.uri) { runCatching { android.graphics.BitmapFactory.decodeFile(android.net.Uri.parse(im.uri).path, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap() }.getOrNull() }
                        if (bmp != null) {
                            val side = maxWidth * im.widthFraction
                            val sideH = side / im.aspect.coerceIn(0.2f, 6f)
                            androidx.compose.foundation.Image(bmp, null, contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
                                modifier = Modifier.align(Alignment.TopStart)
                                    .offset(x = maxWidth * im.xFraction - side / 2, y = maxHeight * (im.yFraction + f.dy) - sideH / 2)
                                    .size(side, sideH)
                                    .graphicsLayer { alpha = f.alpha; scaleX = f.scale; scaleY = f.scale }
                                    .clip(RoundedCornerShape(8.dp)).border(1.dp, Color.White, RoundedCornerShape(8.dp)))
                        }
                    }
                    state.timeline.subtitles.takeIf { !state.timeline.subtitlesHidden }?.firstOrNull { state.playheadMs >= it.startMs && state.playheadMs < it.endMs }?.let { c ->
                        val st = state.timeline.subtitleStyle
                        val sizeSp = st.sizePx * maxWidth.value / 1080f
                        val sf = com.primeraapp.vaistudio.core.SubtitleAnimator.frame(st.anim, c.text, state.playheadMs, c.startMs, c.endMs)
                        SubtitleSample(c.text, st, maxWidth.value, Modifier.align(Alignment.TopCenter)
                            .offset(y = maxHeight * st.yFraction - (sizeSp * 1.2f * c.text.lines().size / 2).dp),
                            frame = if (st.anim == com.primeraapp.vaistudio.core.SubtitleAnim.NONE) null else sf, heightDp = maxHeight.value)
                    }
                    state.timeline.texts.filter { state.playheadMs in it.startMs..it.endMs }.forEach { o ->
                        val sizeSp = o.sizePx * maxWidth.value / 1080f
                        val lines = maxOf(1, (o.text.length + 21) / 22)
                        val f = com.primeraapp.vaistudio.core.TextAnimator.frame(o.anim, state.playheadMs, o.startMs, o.endMs)
                        Text(
                            o.text, fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.2f).sp,
                            color = Color(o.textColor.toInt()), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.align(Alignment.TopCenter)
                                .offset(y = maxHeight * (o.yFraction + f.dy) - (sizeSp * 1.2f * lines / 2).dp)
                                .graphicsLayer { alpha = f.alpha; scaleX = f.scale; scaleY = f.scale }
                                .background(Color(o.bgColor.toInt())).padding(horizontal = 6.dp),
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = { control.toggle() }, enabled = state.timeline.clips.isNotEmpty()) {
                Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pausa" else "Reproducir")
            }
            Text("${state.playheadMs.formatDuration()} / ${state.timeline.totalMs.formatDuration()}")
            Spacer(Modifier.weight(1f))
            if (state.timeline.subtitles.isNotEmpty()) FilterChip(selected = state.timeline.subtitlesHidden, onClick = { vm.setSubtitlesHidden(!state.timeline.subtitlesHidden) }, label = { Text(if (state.timeline.subtitlesHidden) "Subt. ocultos" else "Ocultar subt.") })
            OutlinedButton(onClick = { subMenu = true }) { Text("Aa") }
            FilterChip(selected = grid, onClick = { grid = !grid }, label = { Text("Cuadrícula") })
        }
    }
    // Parte que se desplaza: línea de tiempo, herramientas y panel de la pestaña elegida.
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Barra de posición: se mueve sola al reproducir; arrástrala para ir a cualquier punto del video.
        if (state.timeline.totalMs > 0) Slider(
            value = state.playheadMs.coerceIn(0, state.timeline.totalMs).toFloat(),
            onValueChange = { vm.tapTimeline(it.toLong()) },
            valueRange = 0f..state.timeline.totalMs.toFloat(),
        )

        // ---- Timeline ----
        TimelineStrip(state, vm)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Zoom", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            Slider(ViewMath.sliderOf(state.dpPerSecond), { vm.setZoom(ViewMath.dpOf(it)) }, valueRange = ViewMath.sliderRange, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
            OutlinedButton(onClick = { vm.fitAll(screenW - 24f) }, enabled = state.timeline.clips.isNotEmpty()) { Text("Ver todo") }
        }

        // ---- Herramientas de clip ----
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tool(Icons.AutoMirrored.Filled.Undo, "Deshacer", state.history.canUndo) { vm.undo() }
            Tool(Icons.AutoMirrored.Filled.Redo, "Rehacer", state.history.canRedo) { vm.redo() }
            Tool(Icons.Filled.History, "Historial", state.history.canUndo || state.history.canRedo) { showHistory = true }
            Tool(Icons.Filled.ContentCut, "Dividir", state.timeline.clips.isNotEmpty()) { vm.split() }
            Tool(Icons.Filled.ContentCopy, "Duplicar", state.selected != null) { vm.duplicate() }
            Tool(Icons.Filled.Delete, "Eliminar", state.selected != null) { vm.remove() }
            val selIdx = state.timeline.clips.indexOfFirst { it.id == state.selectedClipId }
            Tool(Icons.AutoMirrored.Filled.ArrowBack, "Mover ←", selIdx > 0) { vm.moveSelected(-1) }
            Tool(Icons.AutoMirrored.Filled.ArrowForward, "Mover →", selIdx >= 0 && selIdx < state.timeline.clips.lastIndex) { vm.moveSelected(1) }
            Tool(if (state.selected?.muted == true) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                if (state.selected?.muted == true) "Con sonido" else "Silenciar", state.selected != null) { vm.toggleMute() }
        }
        if (state.timeline.clips.size == 1) Text("Las flechas «Mover» cambian el orden entre clips: con un solo clip no hay a dónde moverlo. Divide el clip o agrega otro. Para mover música o voz usa su panel «Música y voz en off».", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        OutlinedButton(onClick = pickVideo, shape = RoundedCornerShape(16.dp)) { Text("Agregar videos") }

        // ---- Pestañas: una sola categoría de ajustes a la vez, en vez de una lista larga ----
        var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
        val tabs = listOf("Clip", "Encuadre", "Imagen", "Texto", "Audio", "Exportar")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tabs.forEachIndexed { i, l -> FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(l) }) }
        }
        val sel = state.selected
        if (sel == null && tab in 1..2) Text("Toca un clip en la línea de tiempo para ajustarlo.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        when (tab) {
            0 -> { ClipOrderPanel(state, vm); sel?.let { ClipPanel(it, state, vm) } }
            1 -> sel?.let { FramePanel(it, vm) }
            2 -> sel?.let { ColorPanel(it, vm); FxPanel(it, vm); StabPanel(it, state, vm) }
            3 -> TextPanel(state, vm)
            4 -> { TracksPanel(state, vm, onPickMusic = { pickMusic.launch(arrayOf("audio/*")) }, onRecord = onRecordClick); AudioPanel(state, vm) { pickAudio.launch(arrayOf("audio/*")) } }
            else -> ExportPanel(state, vm)
        }
    }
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
    val density = LocalDensity.current.density
    // El cabezal está FIJO en el centro: arrastras la línea de tiempo y el video avanza o retrocede (como en CapCut).
    // Solo se dibuja la parte visible, así el zoom no tiene límite ni se cierra la app con videos largos.
    BoxWithConstraints(Modifier.fillMaxWidth().height(112.dp).background(VaiColors.Graphite, RoundedCornerShape(16.dp)).clipToBounds()) {
        val widthDp = maxWidth.value
        val dpPerSecond = state.dpPerSecond.coerceIn(ViewMath.MIN_DP_PER_SEC, ViewMath.MAX_DP_PER_SEC)
        val dpPerMs = dpPerSecond / 1000f
        val viewMs = ViewMath.viewMs(widthDp, dpPerSecond)
        val start = ViewMath.startCentered(state.playheadMs, viewMs)

        val zoomNow = rememberUpdatedState(dpPerSecond)
        val startNow = rememberUpdatedState(start)
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { off -> vm.tapTimeline((startNow.value + off.x / density / (zoomNow.value / 1000f)).toLong()) }
                }
                .pointerInput(Unit) {
                    // Un dedo: mueve el tiempo (a la derecha = hacia atrás, a la izquierda = hacia adelante). Pellizco: zoom.
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (pan.x != 0f) vm.dragTimeline(pan.x / density, zoomNow.value / 1000f)
                        if (zoom != 1f) vm.setZoom((zoomNow.value * zoom).coerceIn(ViewMath.MIN_DP_PER_SEC, ViewMath.MAX_DP_PER_SEC))
                    }
                }
        ) {
            var acc = 0L
            t.clips.forEachIndexed { i, c ->
                val cs = acc; val ce = acc + c.durationMs; acc = ce
                key(c.id) { ClipBlock(c, i, cs, ce, start, viewMs, dpPerMs, zoomNow, c.id == state.selectedClipId, vm) }
            }
            // Regla de tiempo: marcas que se desplazan con el video (se ve el movimiento aunque el clip sea uno solo)
            val stepS = listOf(1, 2, 5, 10, 15, 30, 60, 120, 300, 600, 1800, 3600).firstOrNull { it * dpPerSecond >= 48f } ?: 3600
            val firstTick = ((maxOf(start, 0L) / 1000 + stepS - 1) / stepS) * stepS
            var tk = firstTick
            while (tk * 1000 <= minOf(start + viewMs, t.totalMs)) {
                Box(Modifier.offset(x = ((tk * 1000 - start) * dpPerMs).dp, y = 8.dp).width(1.dp).height(60.dp).background(Color.White.copy(alpha = 0.22f)))
                Text("%d:%02d".format(tk / 60, tk % 60), fontSize = 9.sp, color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.offset(x = ((tk * 1000 - start) * dpPerMs + 3).dp, y = 52.dp))
                tk += stepS
            }
            // Carril de audio: el sonido del video (verde; gris si está silenciado) y las pistas de música / voz en off en su posición
            acc = 0L
            t.clips.forEach { c ->
                val cs = acc; val ce = acc + c.durationMs; acc = ce
                val vis = ViewMath.visible(cs, ce, start, viewMs) ?: return@forEach
                Box(Modifier.offset(x = ((vis.first - start) * dpPerMs).dp, y = 69.dp).width(((vis.last + 1 - vis.first) * dpPerMs).dp).height(10.dp)
                    .background(if (c.muted || t.audioOverride != null) Color(0xFF555566) else Color(0xFF2E7D5B), RoundedCornerShape(4.dp)))
            }
            t.tracks.forEach { tr -> key(tr.id) { TrackBar(tr, start, viewMs, dpPerMs, zoomNow, vm) } }
            Text(buildString { append("audio del video"); if (t.tracks.isNotEmpty()) append(" · ♪ música · 🎤 voz") }, fontSize = 9.sp,
                color = VaiColors.TextSecondary, modifier = Modifier.offset(x = 6.dp, y = 100.dp))
            Box(Modifier.offset(x = (widthDp / 2f).dp).width(2.dp).fillMaxHeight().background(VaiColors.Violet))
        }
    }
}

/**
 * Bloque de un clip en la línea de tiempo. Mantén pulsado y arrastra para cambiarlo de lugar: al soltar cae donde quede su centro
 * (un solo paso en «Deshacer»). Un toque normal sigue seleccionándolo y un arrastre normal sigue moviendo el tiempo.
 */
@Composable
private fun ClipBlock(c: com.primeraapp.vaistudio.core.TimelineClip, i: Int, cs: Long, ce: Long, start: Long, viewMs: Long, dpPerMs: Float,
                       zoomNow: androidx.compose.runtime.State<Float>, selected: Boolean, vm: ProjectViewModel) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    var dragMs by remember(c.id, cs) { mutableStateOf(0L) }
    var dragging by remember(c.id, cs) { mutableStateOf(false) }
    val startNow = rememberUpdatedState(start); val viewNow = rememberUpdatedState(viewMs)
    val vis = ViewMath.visible(cs + dragMs, ce + dragMs, start, viewMs) ?: return
    Box(
        Modifier.offset(x = ((vis.first - start) * dpPerMs).dp, y = 8.dp)
            .width(((vis.last + 1 - vis.first) * dpPerMs).dp).height(60.dp)
            .zIndex(if (dragging) 2f else 0f)
            .graphicsLayer { alpha = if (dragging) 0.8f else 1f }
            .background(if (i % 2 == 0) Color(0xFF4C3A8F) else Color(0xFF2F4A8F), RoundedCornerShape(8.dp))
            .border(if (selected || dragging) BorderStroke(2.dp, VaiColors.TextPrimary) else BorderStroke(0.dp, Color.Transparent), RoundedCornerShape(8.dp))
            .pointerInput(c.id, cs) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragging = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDragEnd = { val d = dragMs; dragging = false; dragMs = 0; vm.dropClip(c.id, d) },
                    onDragCancel = { dragging = false; dragMs = 0 },
                ) { change, drag ->
                    change.consume()
                    // el bloque no puede salirse de la parte visible mientras se arrastra (si no, se perdería el gesto)
                    val lo = minOf(0L, startNow.value - ce + 200); val hi = maxOf(0L, startNow.value + viewNow.value - cs - 200)
                    dragMs = (dragMs + (drag.x / density / (zoomNow.value / 1000f)).toLong()).coerceIn(lo, hi)
                }
            }
    ) {
        ClipThumb(c)
        Column(Modifier.padding(6.dp)) {
            Text(c.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Clip)
            Text(buildString {
                append(c.durationMs.formatDuration())
                if (c.speed != 1f) append(" · ${c.speed}x")
                if (c.muted) append(" · mute")
            }, fontSize = 10.sp, color = VaiColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Clip)
            val flags = clipFlags(c)
            if (flags.isNotEmpty()) Text("⚠ " + flags.joinToString(" · "), fontSize = 9.sp, color = Color(0xFFFFC857), maxLines = 1, overflow = TextOverflow.Clip)
        }
    }
}

/** Valores del clip que cambian cómo se ve y que conviene notar sin abrir paneles (zoom, imagen movida, velocidad). */
internal fun clipFlags(c: com.primeraapp.vaistudio.core.TimelineClip): List<String> = buildList {
    if (c.zoom > 1.01f) add("zoom ${(c.zoom * 100).toInt()} %")
    if (c.zoom > 1.01f && (kotlin.math.abs(c.panX) > 0.02f || kotlin.math.abs(c.panY) > 0.02f)) add("imagen movida")
    if (c.speed != 1f) add("${c.speed}x")
    if (c.fitAmount > 0.05f) add("cuadro ${(c.fitAmount * 100).toInt()} %")
}

/** Un fotograma (el primero del tramo) para reconocer el clip de un vistazo. Se guarda en memoria para no leer el video cada vez. */
private val thumbCache = object : android.util.LruCache<String, android.graphics.Bitmap>(80) {}

@Composable
private fun ClipThumb(c: com.primeraapp.vaistudio.core.TimelineClip) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val key = c.uri + "@" + c.startMs
    val bmp by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(thumbCache.get(key), key) {
        if (value == null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val r = android.media.MediaMetadataRetriever()
                try {
                    r.setDataSource(ctx, android.net.Uri.parse(c.uri))
                    r.getScaledFrameAtTime(c.startMs * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 160, 90)?.also { thumbCache.put(key, it) }
                } finally { r.release() }
            }.getOrNull()
        }
    }
    bmp?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, alpha = 0.4f, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))) }
}

/** «Guardado hace 5 s» / «Guardando…» / error. El proyecto se guarda solo; esto solo lo hace visible. */
@Composable
private fun SaveStatus(state: EditorState) {
    if (state.projectId == null) return
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(5_000); now = System.currentTimeMillis() } }
    val (text, color) = when {
        state.saveError != null -> "No pude guardar: ${state.saveError}. No cierres la app y avísame." to MaterialTheme.colorScheme.error
        state.unsaved -> "Guardando…" to VaiColors.TextSecondary
        state.savedAtMs != null -> {
            val sec = ((now - state.savedAtMs) / 1000).coerceAtLeast(0)
            ("Guardado " + when { sec < 10 -> "ahora"; sec < 60 -> "hace $sec s"; sec < 3600 -> "hace ${sec / 60} min"; else -> "hace ${sec / 3600} h" }) to VaiColors.TextSecondary
        }
        else -> return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(state.projectName.ifBlank { "Proyecto" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

/** Avisos que esperan una decisión: video repetido al importar y revisión antes de exportar. */
@Composable
private fun EditorDialogs(state: EditorState, vm: ProjectViewModel) {
    if (state.duplicateImports.isNotEmpty()) AlertDialog(
        onDismissRequest = { vm.resolveDuplicateImports(false) },
        title = { Text("Ese video ya está en el proyecto") },
        text = { Text(state.duplicateImports.joinToString("\n") { "• ${it.name} (${it.sourceDurationMs.formatDuration()})" } +
            "\n\nSi lo agregas otra vez, el video durará más. ¿Quieres agregarlo de todos modos?") },
        confirmButton = { TextButton(onClick = { vm.resolveDuplicateImports(true) }) { Text("Agregar otra vez") } },
        dismissButton = { TextButton(onClick = { vm.resolveDuplicateImports(false) }) { Text("No agregar") } },
    )
    state.exportReview?.let { issues ->
        AlertDialog(
            onDismissRequest = { vm.resolveExportReview(false) },
            title = { Text("Revisa antes de exportar") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    issues.forEach { Text((if (it.severity == Severity.WARN) "⚠ " else "ℹ ") + it.text, style = MaterialTheme.typography.bodyMedium) }
                    Text("Duración total: ${state.timeline.totalMs.formatDuration()}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                }
            },
            confirmButton = { TextButton(onClick = { vm.resolveExportReview(true) }) { Text("Exportar igual") } },
            dismissButton = { TextButton(onClick = { vm.resolveExportReview(false) }) { Text("Volver a editar") } },
        )
    }
}

/** Lista de las últimas acciones (lo más nuevo arriba); tocar una vuelve a ese punto. Lo gris se puede rehacer. */
@Composable
private fun HistoryDialog(state: EditorState, vm: ProjectViewModel, onClose: () -> Unit) {
    val entries = state.history.entries()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Historial de cambios") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Toca una línea para volver a ese punto. Si haces un cambio nuevo, lo gris se pierde.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                entries.take(40).forEach { e ->
                    Row(Modifier.fillMaxWidth().clickable(enabled = e.offset != 0) { vm.jumpHistory(e.offset); onClose() }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(if (e.offset == 0) "●" else "○", color = if (e.offset == 0) VaiColors.Violet else VaiColors.TextSecondary)
                        Spacer(Modifier.width(10.dp))
                        Text(e.label + if (e.offset == 0) "  (ahora)" else "", Modifier.weight(1f),
                            color = if (e.offset > 0) VaiColors.TextSecondary else VaiColors.TextPrimary,
                            fontWeight = if (e.offset == 0) androidx.compose.ui.text.font.FontWeight.Bold else null)
                    }
                }
                if (entries.size > 40) Text("Solo se muestran los 40 más recientes.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
    )
}

/** Barra de música / voz en la línea de tiempo: se arrastra con el dedo; el cambio se guarda al soltar (un solo paso en «Deshacer»). */
@Composable
private fun TrackBar(tr: AudioTrack, start: Long, viewMs: Long, dpPerMs: Float, zoomNow: androidx.compose.runtime.State<Float>, vm: ProjectViewModel) {
    val density = LocalDensity.current.density
    var dragMs by remember(tr.id, tr.startMs) { mutableStateOf(0L) }
    val s0 = (tr.startMs + dragMs).coerceAtLeast(0)
    val vis = ViewMath.visible(s0, s0 + tr.durationMs, start, viewMs) ?: return
    val color = if (tr.kind == TrackKind.MUSIC) Color(0xFFD9822B) else Color(0xFFC2415C)
    Box(
        Modifier.offset(x = ((vis.first - start) * dpPerMs).dp, y = 80.dp)
            .width(((vis.last + 1 - vis.first) * dpPerMs).dp.coerceAtLeast(24.dp)).height(24.dp)
            .pointerInput(tr.id, tr.startMs) {
                detectDragGestures(
                    onDragEnd = { vm.setTrackStart(tr.id, (tr.startMs + dragMs).coerceAtLeast(0)) },
                    onDragCancel = { dragMs = 0 },
                ) { change, drag ->
                    change.consume()
                    dragMs += (drag.x / density / (zoomNow.value / 1000f)).toLong()
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(14.dp).background(color, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp)) {
            Text((if (tr.kind == TrackKind.MUSIC) "♪ " else "🎤 ") + tr.name, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Clip, color = Color.White)
        }
    }
}

@Composable
internal fun Panel(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = VaiColors.Graphite), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** Lista de clips en orden: subir/bajar cada uno y sacar un clip como reel (proyecto nuevo o MP4 directo). */
@Composable
private fun ClipOrderPanel(state: EditorState, vm: ProjectViewModel) {
    val clips = state.timeline.clips
    if (clips.isEmpty()) return
    Panel("Orden de los clips y reels (${clips.size})") {
        Text("Cambia el orden con ↑ ↓ (también puedes arrastrar un clip en la línea de tiempo). Toca un clip para sacarlo como reel.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        val selIdx = clips.indexOfFirst { it.id == state.selectedClipId }.coerceAtLeast(0)
        val from = (selIdx - 15).coerceAtLeast(0); val to = (from + 30).coerceAtMost(clips.size)
        if (from > 0) Text("… ${from} clips antes (selecciona uno de la línea de tiempo para ver más)", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        var start = clips.take(from).sumOf { it.durationMs }
        for (i in from until to) {
            val c = clips[i]; val chosen = c.id == state.selectedClipId; val st = start; start += c.durationMs
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (chosen) VaiColors.Violet.copy(alpha = 0.18f) else Color.Transparent).clickable { vm.select(c.id) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                        Text("${st.formatDuration()} – ${(st + c.durationMs).formatDuration()} · dura ${c.durationMs.formatDuration()}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                    }
                    IconButton(onClick = { vm.moveClip(c.id, -1) }, enabled = i > 0) { Icon(Icons.Filled.ArrowUpward, "Subir") }
                    IconButton(onClick = { vm.moveClip(c.id, 1) }, enabled = i < clips.lastIndex) { Icon(Icons.Filled.ArrowDownward, "Bajar") }
                }
                if (chosen) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.clipToReelProject(c.id) }, enabled = state.busy == null) { Text("Crear reel (proyecto)") }
                    Button(onClick = { vm.exportClipAsReel(c.id) }, enabled = state.busy == null) { Text("Exportar como reel") }
                }
            }
        }
        if (to < clips.size) Text("… ${clips.size - to} clips después", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
    }
}

@Composable
private fun ClipPanel(clip: com.primeraapp.vaistudio.core.TimelineClip, state: EditorState, vm: ProjectViewModel) {
    Panel("Clip: ${clip.name}") {
        Text("Velocidad (solo este corte; usa el botón de abajo para todos)", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.5f, 0.75f, 1f, 1.2f, 1.5f, 2f, 3f).forEach { v ->
                FilterChip(selected = clip.speed == v, onClick = { vm.setSpeed(v) }, label = { Text("${v}x") })
            }
        }
        if (state.timeline.clips.size > 1) OutlinedButton(onClick = { vm.setSpeedAll(clip.speed) }) {
            Text("Aplicar ${clip.speed}x a los ${state.timeline.clips.size} cortes")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { vm.rotateSelected() }) { Text("Girar 90° (${clip.rotation}°)") }
            FilterChip(selected = clip.flipH, onClick = { vm.flipSelected() }, label = { Text("Espejo") })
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
        state.result?.takeIf { it.isAudio }?.let { ResultActions(it) }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.previewExport() }, enabled = state.timeline.clips.isNotEmpty() && state.busy == null) { Text("Probar 10 s desde aquí") }
            OutlinedButton(onClick = { vm.shareProject() }, enabled = state.timeline.clips.isNotEmpty()) { Text("Compartir proyecto") }
        }
        state.result?.let { ResultActions(it) }
    }
}

@Composable
internal fun ResultActions(r: com.primeraapp.vaistudio.app.ResultFile) {
    val context = LocalContext.current
    var note by remember(r) { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("${r.label} · ${"%.1f".format(r.sizeMb)} MB", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                note = runCatching { Files.saveToGallery(context, r); "Guardado en ${if (r.isVideo) "Movies" else if (r.isAudio) "Music" else "Descargas"}/VideoAIStudio" }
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

internal val textStyles = listOf(
    Triple("Amarillo", 0xFF000000L, 0xFFFFD400L),
    Triple("Rojo", 0xFFFFFFFFL, 0xFFE53935L),
    Triple("Negro", 0xFFFFFFFFL, 0xFF000000L),
    Triple("Blanco", 0xFF000000L, 0xFFFFFFFFL),
)

@Composable
private fun TextPanel(state: EditorState, vm: ProjectViewModel) {
    var editing by remember { mutableStateOf<TextOverlay?>(null) }
    var creating by remember { mutableStateOf(false) }
    Panel("Texto en pantalla") {
        Text("Máx. ~6 palabras por texto; se mantiene dentro de la zona segura de Reels/TikTok.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        state.timeline.texts.forEach { o ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable { editing = o }) {
                    Text(o.text.replace("\n", " "), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${o.startMs.formatDuration()} → ${o.endMs.formatDuration()}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                }
                IconButton(onClick = { vm.removeText(o.id) }) { Icon(Icons.Filled.Delete, "Quitar texto") }
            }
        }
        OutlinedButton(onClick = { creating = true }, enabled = state.timeline.clips.isNotEmpty()) { Text("Agregar texto en el cabezal") }
    }
    if (creating || editing != null) {
        val base = editing ?: TextOverlay(
            text = "", startMs = state.playheadMs,
            endMs = (state.playheadMs + 3000).coerceAtMost(state.timeline.totalMs),
        )
        TextDialog(base, isNew = editing == null, yRange = com.primeraapp.vaistudio.core.TextLayout.forAspect(state.preset.width.toFloat() / state.preset.height).let { it.minY..it.maxY },
            onSave = { if (editing == null) vm.addText(it) else vm.updateText(it); editing = null; creating = false },
            onDismiss = { editing = null; creating = false })
    }
}

@Composable
private fun TextDialog(initial: TextOverlay, isNew: Boolean, yRange: ClosedFloatingPointRange<Float>, onSave: (TextOverlay) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial.text) }
    var start by remember { mutableStateOf("%.1f".format(initial.startMs / 1000.0)) }
    var end by remember { mutableStateOf("%.1f".format(initial.endMs / 1000.0)) }
    var size by remember { mutableStateOf(initial.sizePx) }
    var y by remember { mutableFloatStateOf(initial.yFraction) }
    var anim by remember { mutableStateOf(initial.anim) }
    var style by remember { mutableStateOf(textStyles.firstOrNull { it.second == initial.textColor && it.third == initial.bgColor } ?: textStyles[0]) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Nuevo texto" else "Editar texto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it }, label = { Text("Texto") }, maxLines = 3)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(start, { start = it }, label = { Text("Inicio (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(end, { end = it }, label = { Text("Fin (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Pequeño" to 48, "Medio" to 64, "Grande" to 88).forEach { (n, v) ->
                        FilterChip(selected = size == v, onClick = { size = v }, label = { Text(n) })
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    textStyles.forEach { st -> FilterChip(selected = style == st, onClick = { style = st }, label = { Text(st.first) }) }
                }
                Text("Animación", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.primeraapp.vaistudio.core.TextAnim.values().forEach { a -> FilterChip(selected = anim == a, onClick = { anim = a }, label = { Text(a.label) }) }
                }
                Text("Posición vertical", style = MaterialTheme.typography.bodySmall)
                Slider(y.coerceIn(yRange.start, yRange.endInclusive), { y = it }, valueRange = yRange)
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = {
                val s = ((start.replace(',', '.').toDoubleOrNull() ?: 0.0) * 1000).toLong().coerceAtLeast(0)
                val e = ((end.replace(',', '.').toDoubleOrNull() ?: 3.0) * 1000).toLong()
                onSave(initial.copy(text = text.trim(), startMs = s, endMs = e, sizePx = size, yFraction = y,
                    textColor = style.second, bgColor = style.third, anim = anim))
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun TracksPanel(state: EditorState, vm: ProjectViewModel, onPickMusic: () -> Unit, onRecord: () -> Unit) {
    Panel("Música y voz en off") {
        state.timeline.tracks.forEach { t -> TrackRow(t, state.playheadMs, vm) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPickMusic, enabled = state.busy == null && !state.recording) { Text("Agregar música") }
            Button(onClick = onRecord, enabled = state.timeline.clips.isNotEmpty() && state.busy == null,
                shape = RoundedCornerShape(16.dp)) { Text(if (state.recording) "Detener grabación" else "Grabar voz en off") }
        }
        var askAi by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { if (state.transcribeUrl.isBlank() || state.transcribeToken.isBlank()) vm.showMessage("Primero configura el servicio: IA → Subtítulos → «Servicio».") else askAi = true },
            enabled = state.timeline.clips.isNotEmpty() && state.busy == null && !state.recording) { Text("Música con IA (de tu biblioteca)") }
        if (askAi) AlertDialog(
            onDismissRequest = { askAi = false },
            title = { Text("Música con IA") },
            text = { Text("La IA elige una canción de TU biblioteca según lo que se dice en este video. Se envía a tu servicio solo el texto de los subtítulos (si hay) y el nombre, ritmo y etiquetas de tus canciones; no se sube el video ni el audio. Si no hay subtítulos, elige solo por las características de las canciones.") },
            confirmButton = { TextButton(onClick = { askAi = false; vm.addAiMusic() }) { Text("Elegir y agregar") } },
            dismissButton = { TextButton(onClick = { askAi = false }) { Text("Cancelar") } },
        )
        if (state.timeline.tracks.any { it.kind == com.primeraapp.vaistudio.core.TrackKind.MUSIC }) {
            FilterChip(selected = state.timeline.duckMusic, onClick = { vm.setDuckMusic(!state.timeline.duckMusic) }, label = { Text("Bajar la música cuando hay voz") })
            if (state.timeline.duckMusic) Text("Al exportar, la música baja (≈ -12 dB) mientras se oye voz del video o de tu voz en off, y sube al terminar. Solo se oye en el video exportado; si la voz no se distingue bien del fondo, no baja.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        }
        Text("La voz se graba desde el cabezal mientras se reproduce el video: usa audífonos para que el micrófono no capte el sonido del video. La música es solo la que tú importes; no incluimos música comercial.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
    }
}

@Composable
private fun TrackRow(t: AudioTrack, playheadMs: Long, vm: ProjectViewModel) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text((if (t.kind == TrackKind.MUSIC) "♪ " else "🎤 ") + t.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("empieza en ${t.startMs.formatDuration()} · dura ${t.durationMs.formatDuration()} · volumen ${(t.volume * 100).toInt()} %",
                    style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            }
            IconButton(onClick = { vm.removeTrack(t.id) }) { Icon(Icons.Filled.Delete, "Quitar pista") }
        }
        Slider(t.volume, { vm.setTrackVolume(t.id, it) }, valueRange = 0f..1.5f)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.setTrackStart(t.id, t.startMs - 1000) }, enabled = t.startMs > 0) { Text("← 1 s") }
            OutlinedButton(onClick = { vm.setTrackStart(t.id, t.startMs - 100) }, enabled = t.startMs > 0) { Text("← 0,1 s") }
            OutlinedButton(onClick = { vm.setTrackStart(t.id, t.startMs + 100) }) { Text("0,1 s →") }
            OutlinedButton(onClick = { vm.setTrackStart(t.id, t.startMs + 1000) }) { Text("1 s →") }
            OutlinedButton(onClick = { vm.setTrackStart(t.id, playheadMs) }) { Text("Empezar en el cabezal") }
        }
    }
}

@Composable
private fun ColorPanel(clip: com.primeraapp.vaistudio.core.TimelineClip, vm: ProjectViewModel) {
    val c = clip.color
    Panel("Color") {
        Text("Brillo ${(c.brightness * 100).toInt()}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Slider(c.brightness, { vm.setColor(c.copy(brightness = it)) }, valueRange = -0.4f..0.4f)
        Text("Contraste ${(c.contrast * 100).toInt()}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Slider(c.contrast, { vm.setColor(c.copy(contrast = it)) }, valueRange = -0.5f..0.5f)
        Text("Saturación ${(c.saturation * 100).toInt()}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Slider(c.saturation, { vm.setColor(c.copy(saturation = it)) }, valueRange = -1f..1f)
        Text("Temperatura ${if (c.temperature > 0) "cálida" else if (c.temperature < 0) "fría" else ""} ${(c.temperature * 100).toInt()}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Slider(c.temperature, { vm.setColor(c.copy(temperature = it)) }, valueRange = -1f..1f)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.primeraapp.vaistudio.core.ColorFilter.values().forEach { f ->
                FilterChip(selected = c.filter == f, onClick = { vm.setColor(c.copy(filter = f)) }, label = { Text(f.label) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.setColorAll(c) }) { Text("Aplicar a todos los clips") }
            if (!c.isNeutral) TextButton(onClick = { vm.setColor(com.primeraapp.vaistudio.core.ColorAdjust()) }) { Text("Restablecer") }
        }
    }
}

@Composable
private fun FxPanel(clip: com.primeraapp.vaistudio.core.TimelineClip, vm: ProjectViewModel) {
    val f = clip.fx
    Panel("Entrada, salida y zoom") {
        Text("Se ven y se oyen solo en el video exportado (no en la vista previa). Los fundidos también bajan/suben el audio del clip.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Aparecer desde negro", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0L, 300L, 600L, 1000L).forEach { v -> FilterChip(selected = f.fadeInMs == v, onClick = { vm.setFx(f.copy(fadeInMs = v)) }, label = { Text(if (v == 0L) "No" else "${v / 1000.0} s") }) }
        }
        Text("Desaparecer a negro", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0L, 300L, 600L, 1000L).forEach { v -> FilterChip(selected = f.fadeOutMs == v, onClick = { vm.setFx(f.copy(fadeOutMs = v)) }, label = { Text(if (v == 0L) "No" else "${v / 1000.0} s") }) }
        }
        Text("Zoom lento hasta", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1f, 1.1f, 1.2f, 1.35f).forEach { v -> FilterChip(selected = f.zoomEnd == v, onClick = { vm.setFx(f.copy(zoomEnd = v)) }, label = { Text(if (v == 1f) "No" else "${(v * 100).toInt()} %") }) }
        }
    }
}

@Composable
private fun FramePanel(clip: com.primeraapp.vaistudio.core.TimelineClip, vm: ProjectViewModel) {
    val flags = clipFlags(clip)
    var advanced by remember(clip.id) { mutableStateOf(clip.zoom > 1.01f || clip.reframeX != 0f) }
    Panel("Encuadre") {
        Text("Cuánto del cuadro se ve", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0f to "Llenar pantalla", 0.5f to "Medio", 1f to "Todo el cuadro").forEach { (v, l) ->
                FilterChip(selected = kotlin.math.abs(clip.fitAmount - v) < 0.05f, onClick = { vm.setFit(v) }, label = { Text(l) })
            }
        }
        Text("Un video horizontal en pantalla vertical se recorta y solo se ve la parte central. «Todo el cuadro» muestra la imagen completa con barras arriba y abajo (ahí caben los textos); «Medio» es un punto intermedio. En videos que ya son verticales no cambia nada.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        OutlinedButton(onClick = { vm.setFitAll(clip.fitAmount) }) { Text("Aplicar a todos los clips") }
        if (clip.zoom > 1.01f || kotlin.math.abs(clip.panX) > 0.02f || kotlin.math.abs(clip.panY) > 0.02f) {
            Text("Este clip tiene ${flags.filter { it.startsWith("zoom") || it.startsWith("imagen") }.joinToString(" y ")}. Si la imagen se ve corrida al exportar, restablécela.",
                style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFC857))
            OutlinedButton(onClick = { vm.setFrame(1f, 0f, 0f) }) { Text("Restablecer zoom y posición") }
        }
        TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Ocultar ajustes avanzados" else "Ajustes avanzados (zoom, posición, persona)") }
        if (advanced) {
            Text("Zoom: también puedes pellizcar sobre la vista previa y arrastrar con un dedo para moverla. Se ve en la vista previa y en el video exportado.",
                style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            Text("Centrar a la persona (video horizontal)", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            Slider(clip.reframeX, { vm.setReframeSelected(it) }, valueRange = -1f..1f)
            Text("Mueve hacia donde está la persona en el video original (derecha = +). Se ve en la vista previa y al exportar.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            OutlinedButton(onClick = { vm.setReframeAll(clip.reframeX) }) { Text("Aplicar a todos los clips") }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var info by androidx.compose.runtime.remember(clip.uri) { androidx.compose.runtime.mutableStateOf("") }
            androidx.compose.runtime.LaunchedEffect(clip.uri) {
                info = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val r = android.media.MediaMetadataRetriever()
                        try {
                            r.setDataSource(ctx, android.net.Uri.parse(clip.uri))
                            fun m(k: Int) = r.extractMetadata(k) ?: "?"
                            "Original: ${m(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)}×${m(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)}, giro ${m(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)}°, " +
                                "${m(android.media.MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)} fps, ${m(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE)}"
                        } finally { r.release() }
                    }.getOrDefault("")
                }
            }
            if (info.isNotEmpty()) Text("$info · persona ${"%.2f".format(clip.reframeX)} · ajuste ${"%.2f".format(clip.fitAmount)}", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            Text("Acercamiento ${(clip.zoom * 100).toInt()} %", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
            Slider(clip.zoom, { vm.setFrame(it, clip.panX, clip.panY) }, valueRange = 1f..4f)
            if (clip.zoom > 1f) {
                Text("Posición horizontal", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                Slider(clip.panX, { vm.setFrame(clip.zoom, it, clip.panY) }, valueRange = -1f..1f)
                Text("Posición vertical", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
                Slider(clip.panY, { vm.setFrame(clip.zoom, clip.panX, it) }, valueRange = -1f..1f)
            }
        }
    }
}

@Composable
private fun StabPanel(clip: com.primeraapp.vaistudio.core.TimelineClip, state: EditorState, vm: ProjectViewModel) {
    Panel("Estabilizar") {
        Text("Analiza el movimiento de cámara del clip (máx. 90 s) y suaviza el temblor lento de mano, acercando un poco la imagen para esconder bordes. No corrige vibración rápida ni deformaciones. El análisis ocurre en tu teléfono y tarda; el resultado se ve solo en el video exportado.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { vm.stabilizeSelected() }, enabled = state.busy == null) { Text(if (clip.stab == null) "Estabilizar" else "Volver a analizar") }
            if (clip.stab != null) {
                Text("Aplicada (zoom ${(clip.stab!!.zoom * 100 - 100).toInt()} %)", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { vm.clearStab() }) { Text("Quitar") }
            }
        }
    }
}
