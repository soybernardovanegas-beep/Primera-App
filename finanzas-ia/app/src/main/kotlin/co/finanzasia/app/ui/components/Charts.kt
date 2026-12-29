package co.finanzasia.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import co.finanzasia.app.ui.theme.*
import co.finanzasia.domain.Money

data class BarGroup(val label: String, val income: Long, val expense: Long)

/** Barras de ingresos y gastos; al tocar un tramo se muestran sus cifras. */
@Composable
fun IncomeExpenseChart(groups: List<BarGroup>) {
    var selected by remember(groups) { mutableStateOf<Int?>(null) }
    val max = groups.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0
    if (max == 0L) {
        Hint("Sin movimientos confirmados en este periodo.")
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Legend("Ingresos", Green)
        Legend("Gastos", Red)
    }
    val description = groups.joinToString { "${it.label}: ingresos ${Money.format(it.income)}, gastos ${Money.format(it.expense)}" }
    Canvas(
        Modifier.fillMaxWidth().height(140.dp)
            .semantics { contentDescription = description }
            .pointerInput(groups) {
                detectTapGestures { selected = (it.x / size.width * groups.size).toInt().coerceIn(0, groups.lastIndex) }
            },
    ) {
        val slot = size.width / groups.size
        val bar = (slot * 0.36f).coerceAtMost(22.dp.toPx())
        groups.forEachIndexed { i, g ->
            val center = slot * i + slot / 2
            fun draw(value: Long, x: Float, color: Color) {
                if (value <= 0) return
                val h = (size.height * (value.toFloat() / max)).coerceAtLeast(2.dp.toPx())
                drawRoundRect(
                    color.copy(alpha = if (selected == null || selected == i) 1f else 0.4f),
                    Offset(x, size.height - h), Size(bar, h), CornerRadius(3.dp.toPx()),
                )
            }
            draw(g.income, center - bar - 1.dp.toPx(), Green)
            draw(g.expense, center + 1.dp.toPx(), Red)
        }
    }
    AxisLabels(groups.map { it.label })
    selected?.let { groups.getOrNull(it) }?.let {
        Text(
            "${it.label}: ingresos ${Money.format(it.income)} · gastos ${Money.format(it.expense)}",
            style = MaterialTheme.typography.bodySmall,
        )
    } ?: Hint("Toca una barra para ver las cifras.")
}

/** Línea de evolución; admite valores negativos y marca el cero. */
@Composable
fun LineChart(points: List<Pair<String, Long>>, color: Color = Blue) {
    if (points.isEmpty() || points.all { it.second == 0L }) {
        Hint("Aún no hay datos para este periodo.")
        return
    }
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val max = maxOf(0L, points.maxOf { it.second })
    val min = minOf(0L, points.minOf { it.second })
    val range = (max - min).coerceAtLeast(1).toFloat()
    val description = points.joinToString { "${it.first}: ${Money.format(it.second)}" }
    Canvas(
        Modifier.fillMaxWidth().height(110.dp).padding(vertical = 4.dp)
            .semantics { contentDescription = description }
            .pointerInput(points) {
                detectTapGestures { selected = (it.x / size.width * points.size).toInt().coerceIn(0, points.lastIndex) }
            },
    ) {
        fun x(i: Int) = size.width * (i + 0.5f) / points.size
        fun y(v: Long) = size.height - size.height * ((v - min) / range)
        drawLine(Color(0xFF3A4A66), Offset(0f, y(0)), Offset(size.width, y(0)), 1.dp.toPx())
        val path = Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.second)) else path.lineTo(x(i), y(p.second)) }
        drawPath(path, color, style = Stroke(2.dp.toPx()))
        points.forEachIndexed { i, p ->
            drawCircle(color, (if (selected == i) 6 else 3).dp.toPx(), Offset(x(i), y(p.second)))
        }
    }
    AxisLabels(points.map { it.first })
    val shown = points.getOrNull(selected ?: points.lastIndex) ?: return
    Text("${shown.first}: ${Money.format(shown.second)}", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun AxisLabels(labels: List<String>) {
    val step = (labels.size + 5) / 6
    Row(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            Text(
                if (i % step == 0) label else "", Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, softWrap = false,
            )
        }
    }
}

@Composable
private fun Legend(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(text, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}

/** Fila con barra proporcional: se usa para categorías y presupuestos. */
@Composable
fun ProportionRow(label: String, value: String, fraction: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val radius = CornerRadius(3.dp.toPx())
            drawRoundRect(Color(0xFF26344D), size = size, cornerRadius = radius)
            drawRoundRect(color, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height), cornerRadius = radius)
        }
    }
}
