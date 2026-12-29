package co.finanzasia.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Background = Color(0xFF0B1220)
val Surface = Color(0xFF172235)
val Green = Color(0xFF16C784)
val Blue = Color(0xFF3985CF)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFA0AEC0)
val Red = Color(0xFFF05252)
val Amber = Color(0xFFF6B44B)

private val Colors = darkColorScheme(
    primary = Green, onPrimary = Background,
    primaryContainer = Color(0xFF12483A), onPrimaryContainer = TextPrimary,
    secondary = Blue, onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF1E3A5F), onSecondaryContainer = TextPrimary,
    background = Background, onBackground = TextPrimary,
    surface = Background, onSurface = TextPrimary, onSurfaceVariant = TextSecondary,
    surfaceContainer = Surface, surfaceContainerLow = Surface, surfaceContainerLowest = Surface,
    surfaceContainerHigh = Surface, surfaceContainerHighest = Color(0xFF1F2D45),
    outline = Color(0xFF3A4A66), outlineVariant = Color(0xFF26344D),
    error = Red,
)

/** Solo modo oscuro por ahora: es el diseño principal. */
@Composable
fun FinanzasTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, content = content)
