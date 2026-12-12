package com.primeraapp.vaistudio.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object VaiColors {
    val Charcoal = Color(0xFF0D0D11)
    val Graphite = Color(0xFF1A1A22)
    val GraphiteHigh = Color(0xFF262631)
    val Violet = Color(0xFF8B5CF6)
    val ElectricBlue = Color(0xFF3B82F6)
    val TextPrimary = Color(0xFFF4F4F8)
    val TextSecondary = Color(0xFF9A9AAD)
}

private val Scheme = darkColorScheme(
    primary = VaiColors.Violet,
    secondary = VaiColors.ElectricBlue,
    background = VaiColors.Charcoal,
    surface = VaiColors.Graphite,
    surfaceVariant = VaiColors.GraphiteHigh,
    onPrimary = Color.White,
    onBackground = VaiColors.TextPrimary,
    onSurface = VaiColors.TextPrimary,
    onSurfaceVariant = VaiColors.TextSecondary,
)

private val VaiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun VaiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, shapes = VaiShapes, content = content)
}
