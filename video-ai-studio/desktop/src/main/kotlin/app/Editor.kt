package app

import androidx.compose.foundation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.primeraapp.vaistudio.core.*

@Composable
fun EditorPage(st: AppState, wide: Boolean) {
    val f = LocalFl.current
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Clips", "Subtítulos", "Estilo", "Texto", "Anuncio", "Color", "Audio", "Imágenes", "Asistente", "Reels", "Capas", "Info")
    Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FCard(Modifier.weight(1f).fillMaxWidth()) {
                val vertical = st.tl.clips.firstOrNull()?.let { c -> val r = (c.rotation % 180 != 0); r } ?: false
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        PreviewFrame(st, vertical, if (maxWidth / maxHeight > (if (vertical) 9f / 16f else 16f / 9f)) Modifier.fillMaxHeight() else Modifier.fillMaxWidth())
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { FChip("Ver efectos en el cuadro", st.fxPreview, { st.fxPreview = !st.fxPreview }); Dim(if (st.fxPreview) "Color, espejo, zoom, quitar fondo y fundidos" else "Cuadro original") }
                Transport(st)
            }
            TimelineStrip(st)
        }
        FCard(Modifier.width(if (wide) 380.dp else 320.dp).fillMaxHeight(), pad = 10.dp) {
            FlowRowCompat { tabs.forEachIndexed { i, t -> FChip(t, tab == i, { tab = i }) } }
            Box(Modifier.fillMaxSize()) {
                when (tab) { 0 -> ClipsTab(st); 1 -> SubsTab(st); 2 -> StyleTab(st); 3 -> TextTab(st); 4 -> AdTab(st); 5 -> ColorTab(st); 6 -> AudioTab(st); 7 -> ImagesTab(st); 8 -> AssistTab(st); 9 -> ReelsTab(st); 10 -> LayersTab(st); else -> InfoTab(st) }
            }
        }
    }
}

@Composable
private fun Transport(st: AppState) {
    val f = LocalFl.current
    val total = st.tl.totalMs
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        FIconButton(if (st.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (st.playing) "Pausar" else "Reproducir", { st.togglePlay() }, total > 0, selected = st.playing)
        FIconButton(Icons.Rounded.SkipPrevious, "Clip anterior", { val i = st.tl.locate(st.playheadMs)?.index ?: 0; st.seek(st.tl.startOf((i - 1).coerceAtLeast(0))) }, st.tl.clips.isNotEmpty())
        FIconButton(Icons.Rounded.Replay5, "Atrás 5 s", { st.seek(st.playheadMs - 5000) }, total > 0)
        FIconButton(Icons.Rounded.FastRewind, "Atrás 1 s", { st.seek(st.playheadMs - 1000) }, total > 0)
        FIconButton(Icons.Rounded.FastForward, "Adelante 1 s", { st.seek(st.playheadMs + 1000) }, total > 0)
        FIconButton(Icons.Rounded.Forward5, "Adelante 5 s", { st.seek(st.playheadMs + 5000) }, total > 0)
        FIconButton(Icons.Rounded.SkipNext, "Clip siguiente", { val i = (st.tl.locate(st.playheadMs)?.index ?: 0) + 1; if (i < st.tl.clips.size) st.seek(st.tl.startOf(i)) }, st.tl.clips.isNotEmpty())
        Slider(if (total > 0) st.playheadMs.toFloat() / total else 0f, { st.seek((it * total).toLong()) }, Modifier.weight(1f), enabled = total > 0,
            colors = SliderDefaults.colors(thumbColor = f.accent, activeTrackColor = f.accent, inactiveTrackColor = f.field))
        Text("${fmt(st.playheadMs)} / ${fmt(total)}", style = Ty.body, color = f.textDim)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FButton("Ver con audio", { st.preview() }, icon = Icons.Rounded.PlayArrow, enabled = total > 0, tooltip = "Genera una vista previa rápida (media resolución) y la abre en tu reproductor")
        Dim("▶ reproduce con audio dentro de la ventana (imagen a pocos cuadros por segundo, sin efectos de color). «Ver con audio» abre un borrador con todo, a velocidad real.")
    }
}

@Composable
private fun TimelineStrip(st: AppState) {
    val f = LocalFl.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val total = st.tl.totalMs.coerceAtLeast(1)
    LaunchedEffect(st.tl.clips, st.ffmpeg) { st.tl.clips.forEach { st.ensureMedia(it) } }
    // arrastre en curso: (id del clip, modo 0=mover 1=borde izq 2=borde der, desplazamiento en px)
    var drag by remember { mutableStateOf<Triple<String, Int, Float>?>(null) }
    FCard(Modifier.fillMaxWidth().height(206.dp), title = "Línea de tiempo", pad = 10.dp,
        action = { Dim("Arrastra un clip para reordenarlo y sus bordes para recortarlo") }) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).pointerInput(total) { detectTapGestures { o -> st.seek((o.x / size.width * total).toLong()) } }) {
            val w = maxWidth; val wPx = with(density) { w.toPx() }
            fun xOf(ms: Long) = w * (ms.toFloat() / total)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().height(56.dp)) {
                    if (st.tl.clips.isEmpty()) Box(Modifier.fillMaxSize().background(f.field, R4), contentAlignment = Alignment.Center) { Dim("Sin clips: usa «Agregar videos».") }
                    st.tl.clips.forEachIndexed { i, c ->
                        val sel = c.id == st.selectedClipId
                        val d = drag?.takeIf { it.first == c.id }
                        val dxMs = if (d != null) (d.third / wPx * total).toLong() else 0L
                        val x0 = xOf(st.tl.startOf(i)); val bw = xOf(c.durationMs)
                        val edge = 10.dp
                        val (offX, width) = when (d?.second) {
                            0 -> (x0 + with(density) { d.third.toDp() }) to bw
                            1 -> (x0 + with(density) { d.third.toDp() }) to (bw - with(density) { d.third.toDp() }).coerceAtLeast(12.dp)
                            2 -> x0 to (bw + with(density) { d.third.toDp() }).coerceAtLeast(12.dp)
                            else -> x0 to bw
                        }
                        val thumb = st.thumbs[st.clipKey(c)]
                        Box(Modifier.offset(x = offX).width(width).fillMaxHeight().clip(R4).background(if (sel) f.accent.copy(alpha = 0.45f) else f.field)
                            .border(if (d != null) 2.dp else 1.dp, if (sel || d != null) f.accent else f.stroke, R4)
                            .pointerInput(c.id) { detectTapGestures { o -> st.selectedClipId = c.id; st.seek(st.tl.startOf(st.tl.clips.indexOfFirst { it.id == c.id }) + (o.x / size.width * c.durationMs).toLong()) } }
                            .pointerInput(c.id, total) {
                                var mode = 0
                                detectDragGestures(
                                    onDragStart = { o -> val e = edge.toPx(); mode = if (o.x < e) 1 else if (o.x > size.width - e) 2 else 0; st.selectedClipId = c.id; drag = Triple(c.id, mode, 0f) },
                                    onDrag = { ch, amt -> ch.consume(); drag = drag?.let { Triple(it.first, it.second, it.third + amt.x) } },
                                    onDragEnd = {
                                        val dd = drag; drag = null
                                        if (dd != null) {
                                            val ms = (dd.third / wPx * total).toLong()
                                            val cur = st.tl.clips.firstOrNull { it.id == c.id } ?: return@detectDragGestures
                                            when (dd.second) {
                                                1 -> st.edit("Recortar inicio") { TimelineOps.trim(it, c.id, cur.startMs + (ms * cur.speed).toLong(), cur.endMs) }
                                                2 -> st.edit("Recortar final") { TimelineOps.trim(it, c.id, cur.startMs, cur.endMs + (ms * cur.speed).toLong()) }
                                                else -> { val idx = TimelineOps.indexForDrop(st.tl, c.id, ms); if (idx != st.tl.clips.indexOfFirst { it.id == c.id }) st.edit("Mover clip") { TimelineOps.move(it, c.id, idx) } }
                                            }
                                        }
                                    },
                                    onDragCancel = { drag = null },
                                )
                            }) {
                            thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alpha = 0.55f) }
                            Text("${i + 1}. ${c.name}", style = Ty.caption, color = Color.White, maxLines = 1, modifier = Modifier.padding(4.dp).background(Color(0x99000000), R4).padding(horizontal = 3.dp))
                            Box(Modifier.align(Alignment.CenterStart).width(4.dp).fillMaxHeight().background(f.accent.copy(alpha = 0.7f)))
                            Box(Modifier.align(Alignment.CenterEnd).width(4.dp).fillMaxHeight().background(f.accent.copy(alpha = 0.7f)))
                        }
                    }
                }
                // onda de audio
                Box(Modifier.fillMaxWidth().height(36.dp).background(f.field.copy(alpha = 0.4f), R4)) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val color = f.ok.copy(alpha = 0.75f)
                        st.tl.clips.forEachIndexed { i, c ->
                            val pk = st.waves[st.clipKey(c)] ?: return@forEachIndexed
                            if (pk.isEmpty()) return@forEachIndexed
                            val x0 = size.width * st.tl.startOf(i).toFloat() / total; val bw = size.width * c.durationMs.toFloat() / total
                            val cols = bw.toInt().coerceAtLeast(1)
                            for (px in 0 until cols step 2) {
                                val v = pk[((px.toFloat() / cols) * pk.size).toInt().coerceIn(0, pk.size - 1)]
                                val hh = (v * size.height).coerceAtLeast(1f)
                                drawLine(color, androidx.compose.ui.geometry.Offset(x0 + px, (size.height - hh) / 2), androidx.compose.ui.geometry.Offset(x0 + px, (size.height + hh) / 2), 1.5f)
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(22.dp).background(f.field.copy(alpha = 0.5f), R4)) {
                    st.tl.subtitles.forEach { c -> Box(Modifier.offset(x = xOf(c.startMs)).width((xOf(c.endMs - c.startMs)).coerceAtLeast(2.dp)).fillMaxHeight().background(if (c.id == st.selectedCueId) f.accent else f.warn.copy(alpha = 0.6f), R4)) }
                }
                Dim("Clips · onda de audio · subtítulos (${st.tl.subtitles.size})")
            }
            st.tl.markers.forEach { m -> Box(Modifier.offset(x = xOf(m.ms)).width(2.dp).fillMaxHeight().background(f.warn)) }
            Box(Modifier.offset(x = xOf(st.playheadMs)).width(2.dp).fillMaxHeight().background(f.danger))
        }
    }
}

@Composable
private fun ClipsTab(st: AppState) {
    val f = LocalFl.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FButton("Agregar videos", { st.addVideos() }, icon = Icons.Rounded.Add, accent = true)
            FButton("Dividir aquí", { st.splitAtPlayhead() }, icon = Icons.Rounded.ContentCut, enabled = st.tl.clips.isNotEmpty(), tooltip = "Corta el clip en la posición actual")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FChip("Selección múltiple", st.multi, { st.multi = !st.multi; st.selectedIds = emptySet() })
            FButton("Marcador aquí (M)", { st.addMarker() }, compact = true, enabled = st.tl.clips.isNotEmpty())
        }
        if (st.tl.markers.isNotEmpty()) {
            FlowRowCompat { st.tl.markers.forEach { m -> FChip("${m.name} · ${fmt(m.ms)}", false, { st.seek(m.ms) }) } }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FButton("Cortar en los marcadores", { st.splitAtMarkers() }, compact = true)
                FButton("Borrar marcadores", { st.tl.markers.toList().forEach { st.removeMarker(it.id) } }, compact = true)
            }
        }
        if (st.multi) {
            Dim("${st.selectedIds.size} clip(s) elegidos. Marca las casillas de la lista.")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FButton("Todos", { st.selectedIds = st.tl.clips.map { it.id }.toSet() }, compact = true)
                FButton("x0.75", { st.groupSpeed(0.75f) }, compact = true, enabled = st.selectedIds.isNotEmpty()); FButton("x1", { st.groupSpeed(1f) }, compact = true, enabled = st.selectedIds.isNotEmpty()); FButton("x1.25", { st.groupSpeed(1.25f) }, compact = true, enabled = st.selectedIds.isNotEmpty()); FButton("x1.5", { st.groupSpeed(1.5f) }, compact = true, enabled = st.selectedIds.isNotEmpty())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FButton("Silenciar", { st.groupMute(true) }, compact = true, enabled = st.selectedIds.isNotEmpty()); FButton("Con sonido", { st.groupMute(false) }, compact = true, enabled = st.selectedIds.isNotEmpty())
                FButton("Al inicio", { st.groupMove(true) }, compact = true, enabled = st.selectedIds.isNotEmpty()); FButton("Al final", { st.groupMove(false) }, compact = true, enabled = st.selectedIds.isNotEmpty())
                FButton("Eliminar", { st.groupDelete() }, compact = true, enabled = st.selectedIds.isNotEmpty())
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(st.tl.clips, key = { it.id }) { c ->
                val sel = c.id == st.selectedClipId
                val missing = st.clipFile(c) == null
                Column(Modifier.fillMaxWidth().background(if (sel) f.accent.copy(alpha = 0.18f) else f.field, R8).border(1.dp, if (sel) f.accent else f.stroke, R8)
                    .clickable { st.selectedClipId = c.id; st.seek(st.tl.startOf(st.tl.clips.indexOf(c))) }.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (st.multi) FChip(if (c.id in st.selectedIds) "☑" else "☐", c.id in st.selectedIds, { st.toggleSel(c.id) })
                        Column(Modifier.weight(1f)) {
                            Text("${st.tl.clips.indexOf(c) + 1}. ${c.name}", style = Ty.bodyStrong, color = f.text, maxLines = 1)
                            Dim("${fmt(c.durationMs)} · x${"%.2f".format(c.speed)}${if (c.muted) " · sin audio" else ""}")
                        }
                        FIconButton(Icons.Rounded.KeyboardArrowUp, "Subir", { st.moveClip(c.id, -1) }, st.tl.clips.first() != c, size = 28.dp)
                        FIconButton(Icons.Rounded.KeyboardArrowDown, "Bajar", { st.moveClip(c.id, 1) }, st.tl.clips.last() != c, size = 28.dp)
                        FIconButton(Icons.Rounded.Smartphone, "Crear reel con este clip (proyecto vertical)", { st.clipToReel(c) }, size = 28.dp)
                        FIconButton(Icons.Rounded.ContentCopy, "Duplicar", { st.duplicateClip(c.id) }, size = 28.dp)
                        FIconButton(Icons.Rounded.Delete, "Eliminar", { st.confirm = Confirm("Eliminar clip", "¿Quitar «${c.name}» de la línea de tiempo? Puedes deshacerlo con Ctrl+Z.", "Eliminar") { st.removeClip(c.id) } }, size = 28.dp)
                    }
                    if (missing) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Archivo no encontrado en este equipo", style = Ty.caption, color = f.warn, modifier = Modifier.weight(1f))
                        FButton("Ubicar video", { st.relink(c) }, compact = true)
                    }
                    if (sel) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Dim("Velocidad", Modifier.width(70.dp)); Slider(c.speed, { v -> st.edit("Velocidad") { TimelineOps.setSpeed(it, c.id, (Math.round(v * 20) / 20f)) } }, Modifier.weight(1f), valueRange = 0.5f..2f) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Dim("Volumen", Modifier.width(70.dp)); Slider(c.volume, { v -> st.edit("Volumen") { TimelineOps.setVolume(it, c.id, v) } }, Modifier.weight(1f), valueRange = 0f..2f)
                            FChip(if (c.muted) "Silenciado" else "Sonido", c.muted, { st.edit("Silenciar") { TimelineOps.setMuted(it, c.id, !c.muted) } }) }
                        Dim("Rampa de velocidad (divide el clip en tramos)")
                        FlowRowCompat {
                            FButton("Lento → rápido", { st.rampSpeed(c, 0.5f, 2f) }, compact = true)
                            FButton("Rápido → lento", { st.rampSpeed(c, 2f, 0.5f) }, compact = true)
                        }
                        if (st.tl.clips.last() != c) {
                            Dim("Transición hacia el siguiente clip")
                            FlowRowCompat {
                                FChip("Ninguna", false, { st.setTransition(c.id, "none", 0) })
                                listOf(300L, 600L, 1000L).forEach { ms -> FChip("Fundido a negro ${ms / 1000.0} s", false, { st.setTransition(c.id, "negro", ms) }) }
                                FChip("Zoom 0.6 s", false, { st.setTransition(c.id, "zoom", 600) })
                            }
                            Dim("No son fundidos cruzados: cada clip entra/sale por separado (negro o zoom), sin cambiar la duración total.")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubsTab(st: AppState) {
    val f = LocalFl.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FButton("Agregar aquí", { st.addCueAtPlayhead() }, icon = Icons.Rounded.Add, accent = true)
            FButton("Importar SRT", { st.importSrt() })
            FButton("Exportar SRT", { st.exportSrt() })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FChip(if (st.tl.subtitlesHidden) "Subtítulos ocultos" else "Subtítulos visibles", st.tl.subtitlesHidden, { st.edit("Ocultar subtítulos") { TimelineOps.setSubtitlesHidden(it, !it.subtitlesHidden) } })
            FButton("−0,5 s", { st.shiftSubtitles(-500) }, compact = true, enabled = st.tl.subtitles.isNotEmpty())
            FButton("+0,5 s", { st.shiftSubtitles(500) }, compact = true, enabled = st.tl.subtitles.isNotEmpty())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FButton("Generar con IA", { if (st.tl.subtitles.isEmpty()) st.generateSubtitles() else st.confirm = Confirm("Reemplazar subtítulos", "Ya hay ${st.tl.subtitles.size} subtítulos. Generar con IA los reemplaza (puedes deshacer con Ctrl+Z).", "Generar") { st.generateSubtitles() } }, icon = Icons.Rounded.AutoAwesome, enabled = !st.aiSubsBusy && st.tl.clips.isNotEmpty(), tooltip = "Saca el audio y lo transcribe con el servicio")
            FChip("Español", st.aiLang == "es", { st.aiLang = "es" }); FChip("English", st.aiLang == "en", { st.aiLang = "en" })
            FChip("Literal", st.aiVerbatim, { st.aiVerbatim = !st.aiVerbatim })
        }
        Dim("Solo se envía el audio al servicio (no el video). Los tiempos son los que devuelve la IA: revísalos y usa ±0,5 s si hace falta.")
        if (st.tl.subtitles.isEmpty()) Dim("Aún no hay subtítulos. Importa un .srt o agrégalos a mano.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(st.tl.subtitles, key = { it.id }) { c ->
                val sel = c.id == st.selectedCueId
                Column(Modifier.fillMaxWidth().background(if (sel) f.accent.copy(alpha = 0.18f) else f.field, R8).border(1.dp, if (sel) f.accent else f.stroke, R8).clickable { st.selectedCueId = c.id; st.seek(c.startMs) }.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.width(78.dp)) { CommitField(fmt(c.startMs), { v -> parseTime(v)?.let { s -> st.edit("Tiempo inicial") { TimelineOps.updateSubtitle(it, c.copy(startMs = s, endMs = maxOf(c.endMs, s + 200))) } } }) }
                        Box(Modifier.width(78.dp)) { CommitField(fmt(c.endMs), { v -> parseTime(v)?.let { e -> st.edit("Tiempo final") { TimelineOps.updateSubtitle(it, c.copy(endMs = maxOf(e, c.startMs + 200))) } } }) }
                        Spacer(Modifier.weight(1f))
                        FIconButton(Icons.Rounded.Delete, "Eliminar subtítulo", { st.edit("Eliminar subtítulo") { TimelineOps.setSubtitles(it, it.subtitles.filterNot { s -> s.id == c.id }) } }, size = 28.dp)
                    }
                    if (sel) CueWave(st, c)
                    CommitField(c.text, { v -> st.edit("Editar subtítulo") { TimelineOps.updateSubtitle(it, c.copy(text = v)) } }, singleLine = false)
                }
            }
        }
    }
}

private val palette = listOf(0xFFFFFFFFL, 0xFF000000L, 0xFFFFD400L, 0xFFE53935L, 0xFF43A047L, 0xFF1E88E5L, 0xFF8B6CFFL)

@Composable
private fun StyleTab(st: AppState) {
    val s = st.tl.subtitleStyle
    fun set(label: String, n: SubtitleStyle) = st.edit(label) { it.copy(subtitleStyle = n) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        var t by remember { mutableStateOf(0L) }
        LaunchedEffect(s.anim) { while (true) { kotlinx.coroutines.delay(33); t = (t + 33) % 3200 } }
        Box(Modifier.fillMaxWidth().height(120.dp).background(Color(0xFF111111), R8), contentAlignment = Alignment.Center) {
            SubSample("Así se ve tu subtítulo importante", s, 300f, frame = if (s.anim == SubtitleAnim.NONE) null else SubtitleAnimator.frame(s.anim, "Así se ve tu subtítulo importante", t, 0, 3200), heightDp = 120f)
        }
        Dim("Tamaño: ${s.sizePx}")
        Slider(s.sizePx.toFloat(), { set("Tamaño", s.copy(sizePx = it.toInt())) }, valueRange = SubtitleStyle.MIN_SIZE.toFloat()..SubtitleStyle.MAX_SIZE.toFloat())
        Dim("Posición vertical")
        Slider(s.yFraction, { set("Posición", s.copy(yFraction = it)) }, valueRange = 0.1f..0.9f)
        Dim("Tipografía"); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { SubtitleFonts.all.forEach { FChip(it.label.substringBefore(" ("), s.font == it.id, { set("Tipografía", s.copy(font = it.id)) }) } }
        Dim("Fondo"); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { SubtitleShape.entries.forEach { sh -> FChip(sh.label.substringBefore(" ("), s.shape == sh, { set("Forma", s.copy(shape = sh)) }) } }
        Dim("Animación"); FlowRowCompat { SubtitleAnim.entries.forEach { a -> FChip(a.label, s.anim == a, { set("Animación", s.copy(anim = a)) }) } }
        Dim("Color del texto"); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { palette.forEach { c -> Dot(Color(c.toInt()), s.textColor == c) { set("Color de texto", s.copy(textColor = c)) } } }
        Dim("Color del fondo"); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { palette.forEach { c -> val v = (c and 0xFFFFFFL) or 0xB3000000L; Dot(Color(v.toInt()), s.bgColor == v) { set("Color de fondo", s.copy(bgColor = v)) } } }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FChip("Palabras clave", s.keywords, { set("Palabras clave", s.copy(keywords = !s.keywords)) })
            FChip("Resaltar palabra", s.highlight, { set("Resaltar", s.copy(highlight = !s.highlight)) })
        }
        if (s.keywords) { Dim("Color de palabras clave"); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { palette.forEach { c -> Dot(Color(c.toInt()), s.keywordColor == c) { set("Color clave", s.copy(keywordColor = c)) } } } }
        Dim("El resaltado palabra por palabra se ve en la exportación (fase 2).")
        Spacer(Modifier.height(6.dp)); Text("Paquetes de estilo", style = Ty.bodyStrong, color = LocalFl.current.text)
        var pn by remember { mutableStateOf("") }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { FField(pn, { pn = it }, placeholder = "Nombre del paquete") }
            FButton("Guardar actual", { if (pn.isNotBlank()) { st.savePack(pn); pn = "" } }, compact = true, enabled = pn.isNotBlank())
        }
        if (st.packs.isEmpty()) Dim("Aún no hay paquetes. Guarda aquí tu estilo de subtítulos y encuadre para reusarlo en otros proyectos.")
        st.packs.forEach { p -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(p.name, style = Ty.body, color = LocalFl.current.text, modifier = Modifier.weight(1f), maxLines = 1)
            FButton("Aplicar", { st.applyPack(p) }, compact = true); FIconButton(Icons.Rounded.Delete, "Borrar paquete", { st.deletePack(p) }, size = 28.dp) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(content: @Composable () -> Unit) = androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }

@Composable
private fun TextTab(st: AppState) {
    val f = LocalFl.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FButton("Agregar texto aquí", { val s = st.playheadMs; st.edit("Agregar texto") { it.copy(texts = it.texts + TextOverlay(text = "Texto nuevo", startMs = s, endMs = s + 3000)) } }, icon = Icons.Rounded.Add, accent = true)
        if (st.tl.texts.isEmpty()) Dim("Los textos grandes (ganchos, precio, llamado) aparecen sobre el video.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(st.tl.texts, key = { it.id }) { o ->
                Column(Modifier.fillMaxWidth().background(f.field, R8).border(1.dp, f.stroke, R8).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CommitField(o.text, { v -> st.edit("Editar texto") { it.copy(texts = it.texts.map { x -> if (x.id == o.id) x.copy(text = v) else x }) } })
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.width(78.dp)) { CommitField(fmt(o.startMs), { v -> parseTime(v)?.let { s -> st.edit("Inicio del texto") { it.copy(texts = it.texts.map { x -> if (x.id == o.id) x.copy(startMs = s, endMs = maxOf(x.endMs, s + 200)) else x }) } } }) }
                        Box(Modifier.width(78.dp)) { CommitField(fmt(o.endMs), { v -> parseTime(v)?.let { e -> st.edit("Fin del texto") { it.copy(texts = it.texts.map { x -> if (x.id == o.id) x.copy(endMs = maxOf(e, x.startMs + 200)) else x }) } } }) }
                        Spacer(Modifier.weight(1f))
                        FIconButton(Icons.Rounded.Delete, "Eliminar texto", { st.edit("Eliminar texto") { it.copy(texts = it.texts.filterNot { x -> x.id == o.id }) } }, size = 28.dp)
                    }
                    Dim("Posición vertical"); Slider(o.yFraction, { v -> st.edit("Posición del texto") { it.copy(texts = it.texts.map { x -> if (x.id == o.id) x.copy(yFraction = v) else x }) } }, valueRange = 0.05f..0.95f)
                    Dim("Animación"); FlowRowCompat { TextAnim.entries.forEach { a -> FChip(a.label, o.anim == a, { st.edit("Animación del texto") { it.copy(texts = it.texts.map { x -> if (x.id == o.id) x.copy(anim = a) else x }) } }) } }
                }
            }
        }
    }
}

@Composable
private fun InfoTab(st: AppState) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Proyecto: ${st.projectName}", style = Ty.bodyStrong, color = LocalFl.current.text)
        Dim("Clips: ${st.tl.clips.size} · duración ${fmt(st.tl.totalMs)}")
        Dim("Subtítulos: ${st.tl.subtitles.size} · textos: ${st.tl.texts.size} · imágenes: ${st.tl.images.size} · pistas de audio: ${st.tl.tracks.size}")
        Dim("Los cambios se pueden deshacer (Ctrl+Z) y rehacer (Ctrl+Y). Última acción: ${st.history.presentLabel.ifBlank { "—" }}")
        Spacer(Modifier.height(6.dp))
        val id = st.projectId
        if (id != null) {
            Spacer(Modifier.height(6.dp)); Text("Versiones guardadas", style = Ty.bodyStrong, color = LocalFl.current.text)
            val vs = remember(st.savedAt, id) { Versions.list(id) }
            if (vs.isEmpty()) Dim("Se crea una cada vez que guardas (se conservan las últimas 20).")
            vs.take(8).forEach { v -> Row(verticalAlignment = Alignment.CenterVertically) { Dim(Versions.label(v), Modifier.weight(1f)); FButton("Restaurar", { st.restoreVersion(v) }, compact = true) } }
        }
        Spacer(Modifier.height(6.dp))
        Dim("Este proyecto es el mismo formato que la app de Android: lo que no se edita aquí (música, efectos, color, imágenes IA) se conserva intacto al guardar.")
    }
}

@Composable
private fun ReelsTab(st: AppState) {
    val f = LocalFl.current
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Dim("La IA lee el texto de tus subtítulos (no el audio ni el video) y propone los mejores tramos. Cada reel se crea como proyecto vertical que puedes editar y exportar.")
        Dim("Cantidad"); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf(3, 5, 8).forEach { FChip("$it", st.reelCount == it, { st.reelCount = it }) } }
        Dim("Duración aproximada"); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf(30, 45, 60).forEach { FChip("$it s", st.reelSec == it, { st.reelSec = it }) } }
        FChip("Título como gancho (primeros 3 s)", st.reelHook, { st.reelHook = !st.reelHook })
        FButton(if (st.reelsBusy) "Buscando…" else "Buscar reels con IA", { st.findReels() }, icon = Icons.Rounded.AutoAwesome, accent = true, enabled = !st.reelsBusy)
        st.reelPicks.forEachIndexed { i, r ->
            val on = i in st.reelSelected
            Column(Modifier.fillMaxWidth().background(if (on) f.accent.copy(alpha = 0.18f) else f.field, R8).border(1.dp, if (on) f.accent else f.stroke, R8).clickable { st.reelSelected = if (on) st.reelSelected - i else st.reelSelected + i }.padding(8.dp)) {
                Text("${if (on) "☑" else "☐"} ${r.title}", style = Ty.bodyStrong, color = f.text)
                Dim("${fmt(r.startMs)} → ${fmt(r.endMs)} (${(r.endMs - r.startMs) / 1000} s)")
                if (r.reason.isNotBlank()) Dim(r.reason)
            }
        }
        if (st.reelPicks.isNotEmpty()) FButton("Crear ${st.reelSelected.size} proyecto(s) de reel", { st.createReelProjects(st.reelSelected.sorted().map { st.reelPicks[it].let { r -> Triple(r.startMs, r.endMs, r.title) } }) }, enabled = st.reelSelected.isNotEmpty(), accent = true)
    }
}

@Composable
private fun ColorTab(st: AppState) {
    val c = st.selectedClip
    if (c == null) { Dim("Selecciona un clip en la pestaña Clips."); return }
    var all by remember { mutableStateOf(false) }
    fun upd(label: String, f: (TimelineClip) -> TimelineClip) = st.edit(label) { t -> t.copy(clips = t.clips.map { if (all || it.id == c.id) f(it) else it }) }
    fun col(label: String, n: ColorAdjust) = upd(label) { it.copy(color = n.clamped()) }
    @Composable fun slider(name: String, v: Float, r: ClosedFloatingPointRange<Float>, set: (Float) -> Unit) { Dim("$name: ${"%.2f".format(v)}"); Slider(v, set, valueRange = r) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(c.name, style = Ty.bodyStrong, color = LocalFl.current.text, maxLines = 1)
        FChip(if (all) "Aplicar a todos los clips" else "Solo este clip", all, { all = !all })
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FButton("Copiar estilo", { st.copyStyle(c) }, compact = true, tooltip = "Copia color, encuadre, zoom y efectos de este clip")
            FButton("Pegar en elegidos", { st.pasteStyle(false) }, compact = true, enabled = st.styleClip != null, tooltip = "Pega en los clips elegidos (activa «Selección múltiple» en Clips) o en el clip actual")
            FButton("Pegar en todos", { st.pasteStyle(true) }, compact = true, enabled = st.styleClip != null)
        }
        FButton("Mejorar iluminación automáticamente", { st.autoEnhance(all) }, icon = Icons.Rounded.AutoFixHigh, accent = true, tooltip = "Mide el brillo y el contraste del video y los corrige")
        Dim("Se ve en «Ver con audio» y al exportar; el cuadro de esta ventana aún no lo refleja.")
        slider("Brillo", c.color.brightness, -0.4f..0.4f) { col("Brillo", c.color.copy(brightness = it)) }
        slider("Contraste", c.color.contrast, -0.5f..0.5f) { col("Contraste", c.color.copy(contrast = it)) }
        slider("Saturación", c.color.saturation, -1f..1f) { col("Saturación", c.color.copy(saturation = it)) }
        slider("Temperatura (frío ↔ cálido)", c.color.temperature, -1f..1f) { col("Temperatura", c.color.copy(temperature = it)) }
        Dim("Filtro"); FlowRowCompat { ColorFilter.entries.forEach { fl -> FChip(fl.label, c.color.filter == fl, { col("Filtro", c.color.copy(filter = fl)) }) } }
        FButton("Quitar color", { col("Quitar color", ColorAdjust()) }, compact = true, enabled = !c.color.isNeutral)
        Spacer(Modifier.height(6.dp)); Text("Encuadre y movimiento", style = Ty.bodyStrong, color = LocalFl.current.text)
        slider("Zoom fijo", c.zoom, 1f..4f) { v -> upd("Zoom") { it.copy(zoom = v) } }
        if (c.zoom > 1f) { slider("Mover horizontal", c.panX, -1f..1f) { v -> upd("Mover") { it.copy(panX = v) } }; slider("Mover vertical", c.panY, -1f..1f) { v -> upd("Mover") { it.copy(panY = v) } } }
        slider("Persona a la izquierda ↔ derecha (reels)", c.reframeX, -1f..1f) { v -> upd("Reencuadre") { it.copy(reframeX = v) } }
        slider("Ver todo el cuadro (barras)", c.fitAmount, 0f..1f) { v -> upd("Ajuste") { it.copy(fitAmount = v) } }
        slider("Zoom lento hasta", c.fx.zoomEnd, 1f..1.5f) { v -> upd("Zoom lento") { it.copy(fx = it.fx.copy(zoomEnd = v).clamped()) } }
        slider("Entrada suave (s)", c.fx.fadeInMs / 1000f, 0f..2f) { v -> upd("Entrada suave") { it.copy(fx = it.fx.copy(fadeInMs = (v * 1000).toLong()).clamped()) } }
        slider("Salida suave (s)", c.fx.fadeOutMs / 1000f, 0f..2f) { v -> upd("Salida suave") { it.copy(fx = it.fx.copy(fadeOutMs = (v * 1000).toLong()).clamped()) } }
        FButton("Centrar a la persona (aproximado)", { st.autoCenter(c) }, compact = true, tooltip = "Busca zonas de color piel; no es detección de rostros y puede fallar")
        Spacer(Modifier.height(6.dp)); Text("Quitar fondo de color (pantalla verde)", style = Ty.bodyStrong, color = LocalFl.current.text)
        FChip(if (c.fx.keyColor != 0L) "Quitar fondo: activado" else "Quitar fondo: apagado", c.fx.keyColor != 0L, { upd("Quitar fondo") { it.copy(fx = it.fx.copy(keyColor = if (it.fx.keyColor != 0L) 0L else 0xFF00B140).clamped()) } })
        if (c.fx.keyColor != 0L) {
            Dim("Color a quitar"); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(0xFF00B140L, 0xFF00FF00L, 0xFF0047BBL, 0xFFFFFFFFL, 0xFF000000L).forEach { k -> Dot(Color(k.toInt()), c.fx.keyColor == k) { upd("Color a quitar") { it.copy(fx = it.fx.copy(keyColor = k)) } } } }
            slider("Tolerancia", c.fx.keySim, 0.05f..0.6f) { v -> upd("Tolerancia") { it.copy(fx = it.fx.copy(keySim = v).clamped()) } }
            Dim("Fondo nuevo"); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { palette.forEach { k -> Dot(Color(k.toInt()), c.fx.keyBg == k) { upd("Fondo nuevo") { it.copy(fx = it.fx.copy(keyBg = k)) } } } }
            Dim("Se aplica al exportar y en «Ver con audio»; el cuadro de esta ventana no lo muestra.")
        }
        FlowRowCompat {
            FButton("Girar 90°", { upd("Girar") { x -> x.copy(rotation = (x.rotation + 90) % 360) } }, compact = true)
            FChip("Estabilizar al exportar", c.stab != null, { upd("Estabilizar") { it.copy(stab = if (it.stab == null) StabTrack(-1, 0, FloatArray(0), FloatArray(0), 1.08f) else null) } })
            FChip("Espejo", c.flipH, { upd("Espejo") { it.copy(flipH = !it.flipH) } })
        }
    }
}

@Composable
private fun AudioTab(st: AppState) {
    val f = LocalFl.current
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FButton("Agregar música", { st.addTrack(TrackKind.MUSIC) }, icon = Icons.Rounded.MusicNote, accent = true)
            FButton("Agregar voz", { st.addTrack(TrackKind.VOICE) }, icon = Icons.Rounded.Mic)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FButton(when { st.recording -> "■ Detener grabación"; st.recCount > 0 -> "${st.recCount}…"; else -> "Grabar voz (micrófono)" }, { st.toggleRecord() }, icon = Icons.Rounded.FiberManualRecord, accent = !st.recording, enabled = st.recCount == 0)
            FChip("Reproducir el video mientras grabo", st.recPlayAlong, { st.recPlayAlong = !st.recPlayAlong }, enabled = !st.recording)
        }
        Dim("Usa audífonos si reproduces el video, o el micrófono captará el sonido del parlante. La grabación se limpia (ruido y volumen) y queda como pista de voz desde donde estás.")
        Dim("La app no descarga música: usa tus archivos y asegúrate de que puedas usarlos comercialmente.")
        FChip("Bajar la música cuando hay voz", st.tl.duckMusic, { st.edit("Bajar música") { TimelineOps.setDuckMusic(it, !it.duckMusic) } })
        if (st.tl.tracks.isEmpty()) Dim("Sin pistas de audio.")
        st.tl.tracks.forEach { t ->
            fun upd(label: String, g: (AudioTrack) -> AudioTrack) = st.edit(label) { x -> x.copy(tracks = x.tracks.map { if (it.id == t.id) g(it) else it }) }
            Column(Modifier.fillMaxWidth().background(f.field, R8).border(1.dp, f.stroke, R8).padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${if (t.kind == TrackKind.MUSIC) "♪" else "🎤"} ${t.name}", style = Ty.bodyStrong, color = f.text, maxLines = 1, modifier = Modifier.weight(1f))
                    FIconButton(Icons.Rounded.Delete, "Quitar pista", { st.edit("Quitar pista") { TimelineOps.removeTrack(it, t.id) } }, size = 28.dp)
                }
                Dim("Dura ${fmt(t.durationMs)} · empieza en ${fmt(t.startMs)}")
                Dim("Volumen: ${(t.volume * 100).toInt()} %"); Slider(t.volume, { v -> upd("Volumen de pista") { it.copy(volume = v) } }, valueRange = 0f..2f)
                Dim("Empieza en (s)"); Slider(t.startMs / 1000f, { v -> upd("Inicio de pista") { it.copy(startMs = (v * 1000).toLong()) } }, valueRange = 0f..maxOf(st.tl.totalMs / 1000f, 1f))
                if (t.kind == TrackKind.MUSIC) FChip("Bajar con voz", t.duck, { upd("Bajar con voz") { it.copy(duck = !it.duck) } })
            }
        }
    }
}

@Composable
private fun ImagesTab(st: AppState) {
    val f = LocalFl.current
    var prompt by remember { mutableStateOf("") }
    var aspect by remember { mutableStateOf("16:9") }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Dim("Describe una imagen de apoyo; la IA la genera y se coloca en la posición actual (4 s). Solo viaja el texto que escribes.")
        FField(prompt, { prompt = it }, Modifier.fillMaxWidth(), "Ej.: taladro cortando una teja de zinc, foto realista", singleLine = false)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf("1:1", "16:9", "21:9").forEach { FChip(it, aspect == it, { aspect = it }) } }
        FButton(if (st.imgBusy) "Generando…" else "Generar imagen con IA", { st.generateImage(prompt, aspect) }, icon = Icons.Rounded.AutoAwesome, accent = true, enabled = !st.imgBusy)
        st.tl.images.forEach { im ->
            fun upd(label: String, g: (ImageOverlay) -> ImageOverlay) = st.edit(label) { x -> x.copy(images = x.images.map { if (it.id == im.id) g(it) else it }) }
            Column(Modifier.fillMaxWidth().background(f.field, R8).border(1.dp, f.stroke, R8).padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(im.prompt.ifBlank { "Imagen" }, style = Ty.bodyStrong, color = f.text, maxLines = 1, modifier = Modifier.weight(1f))
                    FIconButton(Icons.Rounded.Delete, "Quitar imagen", { st.edit("Quitar imagen") { x -> x.copy(images = x.images.filterNot { it.id == im.id }) } }, size = 28.dp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.width(78.dp)) { CommitField(fmt(im.startMs), { v -> parseTime(v)?.let { s -> upd("Inicio de imagen") { it.copy(startMs = s, endMs = maxOf(it.endMs, s + 500)) } } }) }
                    Box(Modifier.width(78.dp)) { CommitField(fmt(im.endMs), { v -> parseTime(v)?.let { e -> upd("Fin de imagen") { it.copy(endMs = maxOf(e, it.startMs + 500)) } } }) }
                }
                Dim("Altura en pantalla"); Slider(im.yFraction, { v -> upd("Mover imagen") { it.copy(yFraction = v) } }, valueRange = 0.1f..0.9f)
                Dim("Tamaño"); Slider(im.widthFraction, { v -> upd("Tamaño de imagen") { it.copy(widthFraction = v) } }, valueRange = 0.2f..1f)
            }
        }
    }
}

@Composable
private fun AssistTab(st: AppState) {
    val f = LocalFl.current
    var text by remember { mutableStateOf("") }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Dim("Escribe qué quieres en tus palabras (ej.: «quita los silencios, déjalo en 30 s y subtítulos amarillos»). Solo viaja el texto y la duración, no el video.")
        FField(text, { text = it }, Modifier.fillMaxWidth(), "Qué quieres hacer…", singleLine = false)
        FButton(if (st.assistBusy) "Pensando…" else "Proponer plan", { st.askAssistant(text) }, icon = Icons.Rounded.AutoAwesome, accent = true, enabled = !st.assistBusy)
        st.plan?.let { p ->
            FCard(title = "Plan propuesto") {
                if (p.actions.isEmpty()) Dim("No hay acciones que pueda hacer con eso.")
                p.actions.forEach { Text("• ${it.describe()}", style = Ty.body, color = f.text) }
                p.unsupported.forEach { Text("✗ $it", style = Ty.caption, color = f.warn) }
                if (p.sendsAudio) Dim("Incluye generar subtítulos: el audio se envía a tu servicio.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FButton("Aplicar", { st.applyPlan() }, accent = true, enabled = p.actions.isNotEmpty()); FButton("Descartar", { st.plan = null }) }
            }
        }
    }
}

/** Onda de audio alrededor de un subtítulo: arrastra el inicio o el fin para ajustar la sincronía; toca para ir a ese punto. */
@Composable
private fun CueWave(st: AppState, c: SubtitleCue) {
    val f = LocalFl.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val from = (c.startMs - 1500).coerceAtLeast(0); val to = minOf(st.tl.totalMs, c.endMs + 1500); val span = (to - from).coerceAtLeast(1)
    var s by remember(c.id, c.startMs) { mutableStateOf(c.startMs) }
    var e by remember(c.id, c.endMs) { mutableStateOf(c.endMs) }
    val sRef by rememberUpdatedState(s); val eRef by rememberUpdatedState(e)
    BoxWithConstraints(Modifier.fillMaxWidth().height(64.dp).background(Color(0xFF111111), R4).pointerInput(c.id) { detectTapGestures { o -> st.seek(from + (o.x / size.width * span).toLong()) } }) {
        val wPx = with(density) { maxWidth.toPx() }
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val bars = (size.width / 3).toInt()
            for (i in 0 until bars) {
                val t = from + (i.toFloat() / bars * span).toLong()
                val v = st.peakAt(t); val hh = (v * size.height).coerceAtLeast(1f)
                val inside = t in s..e
                drawLine(if (inside) f.accent else Color(0xFF666677), androidx.compose.ui.geometry.Offset(i * 3f, (size.height - hh) / 2), androidx.compose.ui.geometry.Offset(i * 3f, (size.height + hh) / 2), 2f)
            }
        }
        fun handle(isStart: Boolean) = Modifier.offset(x = maxWidth * (((if (isStart) s else e) - from).toFloat() / span) - 6.dp).width(12.dp).fillMaxHeight().background(f.warn.copy(alpha = 0.85f), R4)
            .pointerInput(c.id, isStart) {
                detectDragGestures(onDragEnd = { st.edit(if (isStart) "Ajustar inicio" else "Ajustar fin") { TimelineOps.updateSubtitle(it, c.copy(startMs = sRef, endMs = eRef)) } }) { ch, amt ->
                    ch.consume(); val dms = (amt.x / wPx * span).toLong()
                    if (isStart) s = (s + dms).coerceIn(from, e - 200) else e = (e + dms).coerceIn(s + 200, to)
                }
            }
        Box(handle(true)); Box(handle(false))
    }
    Dim("Arrastra los bordes amarillos: inicio ${fmt(s)} · fin ${fmt(e)}")
}

@Composable
private fun AdTab(st: AppState) {
    var hook by remember { mutableStateOf("") }
    var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }; var p3 by remember { mutableStateOf("") }
    var ship by remember { mutableStateOf(false) }; var cod by remember { mutableStateOf(false) }; var guar by remember { mutableStateOf("") }; var cta by remember { mutableStateOf("") }
    var angle by remember { mutableStateOf("") }; var hooks by remember { mutableStateOf("") }; var reorder by remember { mutableStateOf(true) }
    fun num(s: String) = s.filter { it.isDigit() }.toLongOrNull()
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Dim("Arma el anuncio con tus datos REALES: gancho (0–3 s), precios y combos (últimos 6 s) y cierre (últimos 3 s), dentro de las zonas seguras. El ahorro se calcula solo, y lo que dejes vacío no aparece. No se inventan precios «antes», testimonios ni urgencia.")
        FChip("Mostrar zonas seguras en la vista previa", st.safeZones, { st.safeZones = !st.safeZones })
        Dim("Gancho"); FField(hook, { hook = it }, Modifier.fillMaxWidth(), "Ej.: ¿Sigues cortando lámina con tijera?")
        Dim("Precio de 1 unidad (solo números)"); FField(p1, { p1 = it }, Modifier.fillMaxWidth(), "Ej.: 94900")
        Dim("Precio total del combo de 2 (opcional)"); FField(p2, { p2 = it }, Modifier.fillMaxWidth(), "Ej.: 149900")
        Dim("Precio total del combo de 3 (opcional)"); FField(p3, { p3 = it }, Modifier.fillMaxWidth(), "Ej.: 199900")
        FlowRowCompat { FChip("Envío gratis", ship, { ship = !ship }); FChip("Pagas al recibir", cod, { cod = !cod }) }
        Dim("Días de garantía (vacío = no mostrar)"); FField(guar, { guar = it }, Modifier.fillMaxWidth(), "Ej.: 10")
        Dim("Llamado final"); FField(cta, { cta = it }, Modifier.fillMaxWidth(), "Ej.: Escríbenos por WhatsApp")
        FButton("Armar anuncio", { st.buildAd(AdSpec(hook, num(p1), num(p2), num(p3), ship, cod, num(guar)?.toInt() ?: 0, cta)) }, icon = Icons.Rounded.Campaign, accent = true, enabled = st.tl.totalMs >= 8000)
        st.adWarnings.forEach { Text("⚠ $it", style = Ty.caption, color = LocalFl.current.warn) }
        Dim("Necesita un video de al menos 8 s. Si lo repites, reemplaza los textos del anuncio anterior. Verifica la cuenta en pantalla antes de pautar.")
        Spacer(Modifier.height(8.dp)); Text("Variantes para probar (A/B)", style = Ty.bodyStrong, color = LocalFl.current.text)
        Dim("Un gancho por línea. Se crea una variante por gancho y se pone en la cola de exportación con nombre AD1-ángulo-gancho."); 
        Dim("Ángulo (ej.: comparación, dolor, ahorro)"); FField(angle, { angle = it }, Modifier.fillMaxWidth(), "comparación")
        Dim("Ganchos"); FField(hooks, { hooks = it }, Modifier.fillMaxWidth().heightIn(min = 80.dp), "¿Sigues con la pulidora?\nTu taladro ya lo hace", singleLine = false)
        FChip("Cambiar también el orden de las escenas (el primer clip se queda)", reorder, { reorder = !reorder })
        FButton("Exportar variantes", { st.exportVariants(angle.ifBlank { "variante" }, hooks.lines(), reorder) }, icon = Icons.Rounded.IosShare, enabled = st.tl.clips.isNotEmpty())
    }
}

@Composable
private fun LayersTab(st: AppState) {
    val f = LocalFl.current
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FButton("Agregar video encima", { st.addPip() }, icon = Icons.Rounded.Add, accent = true)
        Dim("Pon un video pequeño sobre el principal (por ejemplo, una persona hablando o un detalle del producto). En esta ventana se ve como un recuadro; el video real aparece al exportar.")
        if (st.tl.pips.isEmpty()) Dim("Sin capas.")
        st.tl.pips.forEach { p ->
            fun upd(label: String, g: (PipClip) -> PipClip) = st.edit(label) { t -> t.copy(pips = t.pips.map { if (it.id == p.id) g(it) else it }) }
            Column(Modifier.fillMaxWidth().background(f.field, R8).border(1.dp, f.stroke, R8).padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, style = Ty.bodyStrong, color = f.text, maxLines = 1, modifier = Modifier.weight(1f))
                    FIconButton(Icons.Rounded.Delete, "Quitar capa", { st.edit("Quitar capa") { t -> t.copy(pips = t.pips.filter { it.id != p.id }) } }, size = 28.dp)
                }
                Dim("Dura ${fmt(p.durationMs)} · aparece en ${fmt(p.atMs)}")
                Dim("Aparece en (s)"); Slider(p.atMs / 1000f, { v -> upd("Inicio de capa") { it.copy(atMs = (v * 1000).toLong()) } }, valueRange = 0f..maxOf(st.tl.totalMs / 1000f, 1f))
                Dim("Tamaño"); Slider(p.widthFraction, { v -> upd("Tamaño de capa") { it.copy(widthFraction = v) } }, valueRange = 0.15f..0.9f)
                Dim("Horizontal"); Slider(p.xFraction, { v -> upd("Posición de capa") { it.copy(xFraction = v) } }, valueRange = 0.1f..0.9f)
                Dim("Vertical"); Slider(p.yFraction, { v -> upd("Posición de capa") { it.copy(yFraction = v) } }, valueRange = 0.1f..0.9f)
                Dim("Volumen: ${(p.volume * 100).toInt()} %"); Slider(p.volume, { v -> upd("Volumen de capa") { it.copy(volume = v) } }, valueRange = 0f..1.5f)
                FChip("Esquinas redondeadas", p.rounded, { upd("Esquinas") { it.copy(rounded = !it.rounded) } })
            }
        }
    }
}
