package app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/** Campo de texto estilo Windows 11 (borde fino; línea de acento al enfocar). */
@Composable
fun FField(value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "", password: Boolean = false, singleLine: Boolean = true, onEnter: (() -> Unit)? = null) {
    val f = LocalFl.current
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    BasicTextField(
        value, onValue, modifier.onPreviewKeyEvent { e -> if (onEnter != null && e.type == KeyEventType.KeyDown && e.key == Key.Enter) { onEnter(); true } else false },
        singleLine = singleLine, textStyle = Ty.body.copy(color = f.text), cursorBrush = SolidColor(f.accent), interactionSource = src,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onEnter?.invoke() }),
        decorationBox = { inner ->
            Box(Modifier.background(f.field, R4).border(1.dp, f.stroke, R4).padding(horizontal = 10.dp, vertical = 7.dp)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = Ty.body, color = f.textDim)
                inner()
                if (focused) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).offset(y = 7.dp).background(f.accent))
            }
        },
    )
}

/** Campo que solo guarda el cambio al terminar (Enter o al salir del campo): así no se llena el historial con cada tecla. */
@Composable
fun CommitField(value: String, onCommit: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "", singleLine: Boolean = true) {
    var text by remember(value) { mutableStateOf(value) }
    var hadFocus by remember { mutableStateOf(false) }
    Box(modifier.onFocusChanged { s -> if (hadFocus && !s.hasFocus && text != value) onCommit(text); hadFocus = s.hasFocus }) {
        FField(text, { text = it }, Modifier.fillMaxWidth(), placeholder, singleLine = singleLine, onEnter = { if (text != value) onCommit(text) })
    }
}

fun parseTime(s: String): Long? {
    val t = s.trim().replace(',', '.'); if (t.isEmpty()) return null
    val parts = t.split(":")
    return runCatching {
        when (parts.size) { 1 -> (parts[0].toDouble() * 1000).toLong(); 2 -> ((parts[0].toInt() * 60 + parts[1].toDouble()) * 1000).toLong(); else -> null }
    }.getOrNull()?.takeIf { it >= 0 }
}

fun fmt(ms: Long): String { val t = ms.coerceAtLeast(0); return "%d:%02d.%d".format(t / 60000, (t / 1000) % 60, (t % 1000) / 100) }
