package app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val R4 = RoundedCornerShape(4.dp)
val R8 = RoundedCornerShape(8.dp)
val R12 = RoundedCornerShape(12.dp)

/** Envuelve en un tooltip de Windows (aparece tras medio segundo con el cursor encima). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Tip(text: String?, content: @Composable () -> Unit) {
    if (text == null) { content(); return }
    val f = LocalFl.current
    TooltipArea(tooltip = {
        Box(Modifier.shadow(6.dp, R4).background(f.card, R4).border(1.dp, f.stroke, R4).padding(horizontal = 8.dp, vertical = 4.dp)) { Text(text, style = Ty.caption, color = f.text) }
    }, delayMillis = 500, content = content)
}

/** Interacciones de un control: pasar el cursor, presionar, foco de teclado. */
@Composable
private fun rememberStates(): Triple<MutableInteractionSource, State<Boolean>, State<Boolean>> {
    val src = remember { MutableInteractionSource() }
    return Triple(src, src.collectIsHoveredAsState(), src.collectIsPressedAsState())
}

@Composable
fun FButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, accent: Boolean = false,
    enabled: Boolean = true, tooltip: String? = null, compact: Boolean = false,
) {
    val f = LocalFl.current
    val (src, hover, pressed) = rememberStates()
    val focused by src.collectIsFocusedAsState()
    val base = if (accent) f.accent else f.field
    val bg by animateColorAsState(when { !enabled -> base.copy(alpha = 0.4f); pressed.value -> base.copy(alpha = 0.8f); hover.value -> if (accent) f.accentHover else f.fieldHover; else -> base }, tween(120))
    val fg = if (accent) f.onAccent else f.text
    Tip(tooltip) {
        Row(
            modifier.clip(R4).background(bg, R4)
                .border(if (focused) 2.dp else 1.dp, if (focused) f.text else f.stroke.copy(alpha = if (accent) 0f else 1f), R4)
                .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick).focusable(enabled, src)
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 7.dp).alpha(if (enabled) 1f else 0.55f),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = fg)
            if (text.isNotEmpty()) Text(text, style = Ty.body, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun FIconButton(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true, selected: Boolean = false, size: Dp = 32.dp) {
    val f = LocalFl.current
    val (src, hover, pressed) = rememberStates()
    val focused by src.collectIsFocusedAsState()
    val bg by animateColorAsState(when { selected -> f.accent.copy(alpha = 0.25f); pressed.value -> f.fieldHover; hover.value -> f.field; else -> Color.Transparent }, tween(100))
    Tip(label) {
        Box(
            Modifier.size(size).clip(R4).background(bg, R4).then(if (focused) Modifier.border(2.dp, f.text, R4) else Modifier)
                .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick).focusable(enabled, src),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, Modifier.size(18.dp), tint = f.text.copy(alpha = if (enabled) 1f else 0.35f)) }
    }
}

/** Elemento del menú lateral: icono + etiqueta, con la barrita de selección de Windows 11. */
@Composable
fun NavItem(icon: ImageVector, label: String, selected: Boolean, collapsed: Boolean, onClick: () -> Unit) {
    val f = LocalFl.current
    val (src, hover, pressed) = rememberStates()
    val focused by src.collectIsFocusedAsState()
    val bg by animateColorAsState(when { selected -> f.field; pressed.value -> f.field.copy(alpha = 0.7f); hover.value -> f.field.copy(alpha = 0.55f); else -> Color.Transparent }, tween(120))
    Tip(if (collapsed) label else null) {
        Box(Modifier.padding(horizontal = 6.dp).fillMaxWidth().height(40.dp).clip(R4).background(bg, R4).then(if (focused) Modifier.border(2.dp, f.text, R4) else Modifier)
            .clickable(interactionSource = src, indication = null, onClick = onClick).focusable(true, src)) {
            if (selected) Box(Modifier.align(Alignment.CenterStart).padding(start = 0.dp).width(3.dp).height(18.dp).background(f.accent, CircleShape))
            Row(Modifier.fillMaxSize().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(icon, null, Modifier.size(18.dp), tint = if (selected) f.accent else f.text)
                if (!collapsed) Text(label, style = if (selected) Ty.bodyStrong else Ty.body, color = f.text, maxLines = 1)
            }
        }
    }
}

@Composable
fun FCard(modifier: Modifier = Modifier, title: String? = null, action: (@Composable () -> Unit)? = null, pad: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    val f = LocalFl.current
    Column(modifier.shadow(2.dp, R8).background(f.card, R8).border(1.dp, f.stroke, R8).padding(pad), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Ty.subtitle, color = f.text, modifier = Modifier.weight(1f))
            action?.invoke()
        }
        content()
    }
}

@Composable
fun FChip(text: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    val f = LocalFl.current
    val (src, hover, _) = rememberStates()
    val focused by src.collectIsFocusedAsState()
    val bg by animateColorAsState(when { selected -> f.accent.copy(alpha = 0.28f); hover.value -> f.fieldHover; else -> f.field }, tween(100))
    Box(Modifier.clip(RoundedCornerShape(16.dp)).background(bg).border(if (focused) 2.dp else 1.dp, if (focused) f.text else if (selected) f.accent else f.stroke, RoundedCornerShape(16.dp))
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick).focusable(enabled, src).padding(horizontal = 12.dp, vertical = 5.dp).alpha(if (enabled) 1f else 0.5f)) {
        Text(text, style = Ty.body, color = f.text, maxLines = 1)
    }
}

@Composable
fun Dot(color: Color, selected: Boolean, onClick: () -> Unit) {
    val f = LocalFl.current
    Box(Modifier.size(26.dp).clip(CircleShape).background(color).border(if (selected) 3.dp else 1.dp, if (selected) f.accent else f.stroke, CircleShape).clickable(onClick = onClick))
}

@Composable
fun Dim(text: String, modifier: Modifier = Modifier) = Text(text, style = Ty.caption, color = LocalFl.current.textDim, modifier = modifier)

/** Aviso discreto abajo a la derecha (InfoBar). */
@Composable
fun Toast(text: String?, kind: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val f = LocalFl.current
    if (text == null) return
    val c = when (kind) { "error" -> f.danger; "warn" -> f.warn; "ok" -> f.ok; else -> f.accent }
    Row(modifier.widthIn(max = 460.dp).shadow(10.dp, R8).background(f.card, R8).border(1.dp, c, R8).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(4.dp).height(28.dp).background(c, CircleShape))
        Text(text, style = Ty.body, color = f.text, modifier = Modifier.weight(1f, fill = false))
        FButton("OK", onDismiss, compact = true)
    }
}

/** Ventana modal de confirmación (fondo atenuado + tarjeta centrada). */
@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val f = LocalFl.current
    Box(Modifier.fillMaxSize().background(f.scrim).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onCancel() }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(420.dp).shadow(24.dp, R12).background(f.card, R12).border(1.dp, f.stroke, R12).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = Ty.subtitle, color = f.text)
            Text(text, style = Ty.body, color = f.textDim)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                FButton("Cancelar", onCancel)
                FButton(confirm, onConfirm, accent = true)
            }
        }
    }
}
