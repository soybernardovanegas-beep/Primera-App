package com.primeraapp.vaistudio.app.ui

import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeraapp.vaistudio.core.SubtitleFonts
import com.primeraapp.vaistudio.core.SubtitleShape
import com.primeraapp.vaistudio.core.SubtitleStyle
import com.primeraapp.vaistudio.design.VaiColors

/** Misma tipografía en la vista previa y en el video exportado. */
internal fun subtitleFamily(st: SubtitleStyle): FontFamily = SubtitleFonts.of(st.font).let { f ->
    FontFamily(Typeface.create(f.family, if (f.bold) Typeface.BOLD else Typeface.NORMAL))
}

/** Texto de subtítulo dibujado como se verá (forma, letra, color, sombra). [widthDp]: ancho del cuadro de video donde se dibuja. */
@Composable
internal fun SubtitleSample(text: String, st: SubtitleStyle, widthDp: Float, modifier: Modifier = Modifier, frame: com.primeraapp.vaistudio.core.SubFrame? = null, heightDp: Float = widthDp * 16f / 9f) {
    val sizeSp = st.sizePx * widthDp / 1080f
    val bg = Color(st.bgColor.toInt())
    val shape = if (st.shape == SubtitleShape.ROUNDED) RoundedCornerShape((sizeSp * 0.32f).dp) else RoundedCornerShape(0.dp)
    val keys = if (st.keywords) com.primeraapp.vaistudio.core.KeyWords.pick(text) else emptySet()
    val annotated = androidx.compose.ui.text.buildAnnotatedString {
        var idx = 0
        Regex("\\S+|\\s+").findAll(text).forEach { m ->
            if (m.value.isBlank()) append(m.value)
            else if (frame != null && idx >= frame.visibleWords) { pushStyle(androidx.compose.ui.text.SpanStyle(color = Color.Transparent)); append(m.value); pop(); idx++ }
            else { if (idx in keys) { pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(st.keywordColor.toInt()))); append(m.value); pop() } else append(m.value); idx++ }
        }
    }
    Text(
        annotated, fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.2f).sp, color = Color(st.textColor.toInt()),
        fontFamily = subtitleFamily(st), textAlign = TextAlign.Center,
        style = TextStyle(shadow = if (st.shape == SubtitleShape.NONE) androidx.compose.ui.graphics.Shadow(Color.Black, Offset(2f, 2f), sizeSp / 2f) else null),
        modifier = modifier.then(if (frame == null) Modifier else Modifier.graphicsLayer { alpha = frame.alpha; scaleX = frame.scale; scaleY = frame.scale; translationY = frame.dy * heightDp * density })
            .then(if (st.shape == SubtitleShape.NONE) Modifier else Modifier.background(bg, shape)).padding(horizontal = (sizeSp * 0.3f).dp),
    )
}

private val textColors = listOf(0xFFFFFFFFL, 0xFF000000L, 0xFFFFD400L, 0xFFE53935L, 0xFF3DDC97L, 0xFF4FC3F7L)
private val bgColors = listOf(0xB3000000L, 0xFF000000L, 0xFFFFFFFFL, 0xFFFFD400L, 0xFFE53935L, 0xFF3A2C7AL)

@Composable
private fun ColorDots(label: String, colors: List<Long>, selected: Long, onPick: (Long) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEach { c ->
            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c.toInt()))
                .border(BorderStroke(if (c == selected) 3.dp else 1.dp, if (c == selected) VaiColors.Violet else Color.Gray), CircleShape)
                .clickable { onPick(c) })
        }
    }
}

/** Menú para cambiar forma, tamaño, letra, colores y posición de los subtítulos, con una muestra en vivo. */
@Composable
internal fun SubtitleDesignMenu(st: SubtitleStyle, onChange: (SubtitleStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF55606E)), contentAlignment = Alignment.Center) {
            SubtitleSample("Así se verán tus subtítulos", st, widthDp = 300f)
        }
        Text("Tamaño: ${st.sizePx} px", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Slider(st.sizePx.toFloat(), { onChange(st.copy(sizePx = it.toInt())) }, valueRange = SubtitleStyle.MIN_SIZE.toFloat()..SubtitleStyle.MAX_SIZE.toFloat())

        Text("Forma del fondo", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleShape.values().forEach { sh -> FilterChip(selected = st.shape == sh, onClick = { onChange(st.copy(shape = sh)) }, label = { Text(sh.label) }) }
        }
        Text("Tipo de letra", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubtitleFonts.all.forEach { f -> FilterChip(selected = st.font == f.id, onClick = { onChange(st.copy(font = f.id)) }, label = { Text(f.label) }) }
        }
        ColorDots("Color del texto", textColors, st.textColor) { onChange(st.copy(textColor = it)) }
        if (st.shape != SubtitleShape.NONE) ColorDots("Color del fondo", bgColors, st.bgColor) { onChange(st.copy(bgColor = it)) }
        Text("Animación de entrada", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.primeraapp.vaistudio.core.SubtitleAnim.values().forEach { a -> FilterChip(selected = st.anim == a, onClick = { onChange(st.copy(anim = a)) }, label = { Text(a.label) }) }
        }
        Text("Posición vertical", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Slider(st.yFraction, { onChange(st.copy(yFraction = it)) }, valueRange = 0.06f..0.92f)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = st.highlight, onClick = { onChange(st.copy(highlight = !st.highlight)) }, label = { Text("Resaltar palabra (aproximado)") })
            FilterChip(selected = st.keywords, onClick = { onChange(st.copy(keywords = !st.keywords)) }, label = { Text("Palabras clave en color") })
            OutlinedButton(onClick = { onChange(st.copy(shape = SubtitleShape.ROUNDED, keywords = true, anim = com.primeraapp.vaistudio.core.SubtitleAnim.POP, textColor = 0xFFFFFFFF, bgColor = 0xB3000000)) }) { Text("Estilo premium") }
            OutlinedButton(onClick = { onChange(st.copy(font = "podcast", shape = SubtitleShape.ROUNDED, textColor = 0xFFFFFFFF, bgColor = 0xB3000000, sizePx = 56, yFraction = 0.80f)) }) { Text("Estilo podcast") }
        }
        if (st.keywords) ColorDots("Color de las palabras clave", textColors, st.keywordColor) { onChange(st.copy(keywordColor = it)) }
        Text("Palabras clave: la app marca solo 1 o 2 por subtítulo (cifras primero, luego las palabras más largas); no usa IA. Si una no te sirve, desactívalo.", style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
        Text("Se ve en la vista previa y queda grabado al exportar. Redondeado y centrado por líneas se comprueban al exportar; en la vista previa el fondo redondeado cubre todo el bloque.",
            style = MaterialTheme.typography.bodySmall, color = VaiColors.TextSecondary)
    }
}
