package app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeraapp.vaistudio.core.*

private fun subFamily(id: String): Pair<FontFamily, FontWeight> = when (id) {
    "podcast" -> SegoeFamily to FontWeight.Black
    "condensada" -> FontFamily.SansSerif to FontWeight.Bold
    "elegante" -> FontFamily.Serif to FontWeight.Bold
    else -> SegoeFamily to FontWeight.Medium
}

/** Subtítulo dibujado con el mismo estilo que se exportará (forma, letra, color, palabras clave) y con su animación. [widthDp] = ancho del cuadro de video. */
@Composable
fun SubSample(text: String, st: SubtitleStyle, widthDp: Float, modifier: Modifier = Modifier, frame: SubFrame? = null, heightDp: Float = widthDp * 16f / 9f) {
    val sizeSp = (st.sizePx * widthDp / 1080f).coerceAtLeast(8f)
    val (fam, weight) = subFamily(st.font)
    val keys = if (st.keywords) KeyWords.pick(text) else emptySet()
    val shape = if (st.shape == SubtitleShape.ROUNDED) RoundedCornerShape((sizeSp * 0.32f).dp) else RoundedCornerShape(0.dp)
    val annotated = buildAnnotatedString {
        var idx = 0
        Regex("\\S+|\\s+").findAll(text).forEach { m ->
            if (m.value.isBlank()) append(m.value)
            else {
                val hidden = frame != null && idx >= frame.visibleWords
                val c = when { hidden -> Color.Transparent; idx in keys -> Color(st.keywordColor.toInt()); else -> null }
                if (c != null) withStyle(SpanStyle(color = c)) { append(m.value) } else append(m.value)
                idx++
            }
        }
    }
    val mod = modifier.then(if (frame == null) Modifier else Modifier.graphicsLayer { alpha = frame.alpha; scaleX = frame.scale; scaleY = frame.scale; translationY = frame.dy * heightDp * density })
        .then(if (st.shape == SubtitleShape.NONE) Modifier else Modifier.background(Color(st.bgColor.toInt()), shape)).padding(horizontal = (sizeSp * 0.3f).dp)
    Text(annotated, fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.2f).sp, color = Color(st.textColor.toInt()), fontFamily = fam, fontWeight = weight, textAlign = TextAlign.Center,
        style = androidx.compose.ui.text.TextStyle(shadow = if (st.shape == SubtitleShape.NONE) androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(2f, 2f), sizeSp / 2f) else null),
        modifier = mod)
}

/** Cuadro de video con el cuadro actual (vía FFmpeg), los subtítulos y los textos encima. */
@Composable
fun PreviewFrame(st: AppState, vertical: Boolean, modifier: Modifier = Modifier, timeline: Timeline? = null, atMs: Long? = null) {
    val f = LocalFl.current
    val tlx = timeline ?: st.tl; val msx = atMs ?: st.playheadMs
    val loc = tlx.locate(msx)
    val clip = loc?.clip
    val file = clip?.let { st.clipFile(it) }
    val srcMs = if (clip != null && loc != null) clip.startMs + (loc.offsetMs * clip.speed).toLong() else 0L
    var img by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val ff = st.ffmpeg
    val useFx = st.fxPreview && clip != null && (!clip.color.isNeutral || clip.flipH || clip.zoom > 1.001f || clip.fx.keyColor != 0L)
    val fxKey = if (useFx && clip != null) listOf(clip.color, clip.flipH, clip.zoom, clip.panX, clip.panY, clip.fx.keyColor, clip.fx.keySim, clip.fx.keyBg) else null
    LaunchedEffect(file, srcMs / 200, ff, fxKey, st.settings.proxyOn) {
        if (file == null || ff == null) { img = null; return@LaunchedEffect }
        kotlinx.coroutines.delay(120)
        val src = st.previewSource(file)
        img = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { (if (useFx && clip != null) ff.frameFx(src, srcMs, clip) else ff.frame(src, srcMs)) } ?: img
    }
    BoxWithConstraints(modifier.aspectRatio(if (vertical) 9f / 16f else 16f / 9f).clip(RoundedCornerShape(8.dp)).background(Color.Black).clipToBounds(), contentAlignment = Alignment.Center) {
        val w = maxWidth; val h = maxHeight
        val image = img
        when {
            image != null && file != null -> Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            clip == null -> Msg("Agrega un video para ver la vista previa.")
            file == null -> Msg("No encuentro el video «${clip.name}» en este equipo.\nUsa «Ubicar video» en el panel de clips.")
            ff == null -> Msg("Instala FFmpeg para ver los cuadros (Ajustes → FFmpeg).")
            else -> Msg("Cargando cuadro…")
        }
        if (clip != null && loc != null && (clip.fx.fadeInMs > 0 || clip.fx.fadeOutMs > 0)) {
            val a = maxOf(if (clip.fx.fadeInMs > 0 && loc.offsetMs < clip.fx.fadeInMs) 1f - loc.offsetMs.toFloat() / clip.fx.fadeInMs else 0f,
                if (clip.fx.fadeOutMs > 0 && clip.durationMs - loc.offsetMs < clip.fx.fadeOutMs) 1f - (clip.durationMs - loc.offsetMs).toFloat() / clip.fx.fadeOutMs else 0f)
            if (a > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = a.coerceIn(0f, 1f))))
        }
        if (st.safeZones && vertical) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(h * AdTemplate.SAFE_TOP).background(Color(0x55E53935)))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(h * (1 - AdTemplate.SAFE_BOTTOM)).background(Color(0x55E53935)))
        }
        val ms = msx
        tlx.pips.filter { ms in it.atMs..it.atEndMs }.forEach { pp ->
            Box(Modifier.align(Alignment.TopStart).offset(x = w * pp.xFraction - w * pp.widthFraction / 2, y = h * pp.yFraction - w * pp.widthFraction * 0.28f).width(w * pp.widthFraction).aspectRatio(16f / 9f).background(Color(0x66000000), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) { Text("▣ ${pp.name}", style = Ty.caption, color = Color.White, maxLines = 1) }
        }
        tlx.images.filter { ms in it.startMs..it.endMs }.forEach { im ->
            val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, im.uri) { value = runCatching { java.io.File(java.net.URI(im.uri)).readBytes().let { org.jetbrains.skia.Image.makeFromEncoded(it).toComposeImageBitmap() } }.getOrNull() }
            bmp?.let { b -> Image(b, null, Modifier.align(Alignment.TopCenter).offset(y = h * im.yFraction - (w * im.widthFraction / im.aspect) / 2).width(w * im.widthFraction).aspectRatio(im.aspect).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop) }
        }
        val sub = tlx.subtitles.takeIf { !tlx.subtitlesHidden }?.firstOrNull { ms >= it.startMs && ms < it.endMs }
        tlx.texts.filter { ms in it.startMs..it.endMs }.forEach { o ->
            val sizeSp = (o.sizePx * w.value / 1080f).coerceAtLeast(8f)
            val fr = TextAnimator.frame(o.anim, ms, o.startMs, o.endMs)
            Text(o.text, fontSize = sizeSp.sp, color = Color(o.textColor.toInt()), fontFamily = SegoeFamily, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter).offset(y = h * (o.yFraction + fr.dy) - (sizeSp * 0.8f).dp).graphicsLayer { alpha = fr.alpha; scaleX = fr.scale; scaleY = fr.scale }
                    .background(Color(o.bgColor.toInt()), RoundedCornerShape(4.dp)).padding(horizontal = (sizeSp * 0.3f).dp))
        }
        if (sub != null) {
            val sizeSp = tlx.subtitleStyle.sizePx * w.value / 1080f
            SubSample(sub.text, tlx.subtitleStyle, w.value, Modifier.align(Alignment.TopCenter).widthIn(max = w * 0.9f)
                .offset(y = h * tlx.subtitleStyle.yFraction - (sizeSp * 1.2f * sub.text.lines().size / 2).dp),
                frame = if (tlx.subtitleStyle.anim == SubtitleAnim.NONE) null else SubtitleAnimator.frame(tlx.subtitleStyle.anim, sub.text, ms, sub.startMs, sub.endMs), heightDp = h.value)
        }
    }
}

@Composable
private fun Msg(t: String) = Text(t, style = Ty.body, color = Color(0xFFB4B4C0), textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp))
