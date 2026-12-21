package app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.jetbrains.skia.FontStyle

/** Paleta estilo Windows 11 (Mica oscuro / claro) con el violeta de la marca como color de acento. */
data class Fl(
    val dark: Boolean,
    val mica: Color,        // fondo de la ventana
    val nav: Color,         // panel lateral
    val card: Color,        // tarjetas / paneles
    val cardHover: Color,
    val field: Color,       // campos y botones secundarios
    val fieldHover: Color,
    val stroke: Color,      // bordes finos
    val text: Color,
    val textDim: Color,
    val accent: Color,
    val accentHover: Color,
    val onAccent: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color,
    val scrim: Color,
)

val FlDark = Fl(true, Color(0xFF1C1B22), Color(0xFF202027), Color(0xFF2A2A33), Color(0xFF33333E), Color(0xFF32323C), Color(0xFF3D3D49), Color(0xFF3F3F4B),
    Color(0xFFF4F4F8), Color(0xFFB4B4C0), Color(0xFF8B6CFF), Color(0xFF9D83FF), Color.White, Color(0xFF3DDC97), Color(0xFFFFC857), Color(0xFFFF6B6B), Color(0xAA000000))
val FlLight = Fl(false, Color(0xFFF3F2F8), Color(0xFFEBEAF3), Color(0xFFFFFFFF), Color(0xFFF7F6FC), Color(0xFFF1F0F7), Color(0xFFE6E4F0), Color(0xFFDAD8E6),
    Color(0xFF1B1A22), Color(0xFF5E5C6B), Color(0xFF6D4BE0), Color(0xFF5B3BCF), Color.White, Color(0xFF1B9A5F), Color(0xFFB7791F), Color(0xFFD64545), Color(0x66000000))

val LocalFl = staticCompositionLocalOf { FlDark }

/** Segoe UI Variable (Windows 11) o Segoe UI (Windows 10); en otros sistemas, la letra por defecto. */
val SegoeFamily: FontFamily by lazy {
    runCatching {
        val tf = listOf("Segoe UI Variable Text", "Segoe UI Variable", "Segoe UI").firstNotNullOfOrNull { n -> org.jetbrains.skia.FontMgr.default.matchFamilyStyle(n, FontStyle.NORMAL) }
        if (tf == null) FontFamily.Default else FontFamily(androidx.compose.ui.text.platform.Typeface(tf))
    }.getOrDefault(FontFamily.Default)
}

object Ty {
    val title = TextStyle(fontFamily = SegoeFamily, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
    val subtitle = TextStyle(fontFamily = SegoeFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontFamily = SegoeFamily, fontSize = 13.sp)
    val bodyStrong = TextStyle(fontFamily = SegoeFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    val caption = TextStyle(fontFamily = SegoeFamily, fontSize = 11.sp)
}

@Composable
fun FluentTheme(dark: Boolean, content: @Composable () -> Unit) {
    val f = if (dark) FlDark else FlLight
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = f.accent, onPrimary = f.onAccent, background = f.mica, onBackground = f.text, surface = f.card, onSurface = f.text,
        surfaceVariant = f.field, onSurfaceVariant = f.textDim, outline = f.stroke, secondaryContainer = f.accent.copy(alpha = 0.25f), onSecondaryContainer = f.text,
    )
    CompositionLocalProvider(LocalFl provides f) {
        MaterialTheme(colorScheme = scheme, typography = Typography(
            bodyLarge = Ty.body, bodyMedium = Ty.body, bodySmall = Ty.caption, labelLarge = Ty.bodyStrong, labelMedium = Ty.caption, titleMedium = Ty.subtitle,
        ), content = content)
    }
}
