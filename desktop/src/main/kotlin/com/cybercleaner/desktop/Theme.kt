package com.cybercleaner.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Accent = Color(0xFF2DD4BF)
val AccentSoft = Color(0xFF7DD3FC)
val AccentMid = Color(0xFF0891B2)
val AccentDeep = Color(0xFF0F766E)
val Gold = Color(0xFFF5C451)
val Success = Color(0xFF4ADE80)
val Warning = Color(0xFFFBBF24)
val Danger = Color(0xFFF87171)
val BackdropTop = Color(0xFF070B12)
val BackdropBottom = Color(0xFF0B1220)
val Glass = Color(0xFF121C2C)

val PanelShape = RoundedCornerShape(20.dp)
val ButtonShape = RoundedCornerShape(14.dp)

private val CyberScheme = darkColorScheme(
    primary = Accent, onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF0B2F33), onPrimaryContainer = Color(0xFFC9F7F1),
    secondary = AccentSoft, onSecondary = Color(0xFF05202E),
    background = BackdropTop, onBackground = Color(0xFFE6EDF5),
    surface = Color(0xFF0D1420), onSurface = Color(0xFFE6EDF5),
    surfaceVariant = Glass, onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF27344B), error = Danger,
)

@Composable
fun CyberTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CyberScheme, typography = Typography()) {
        // Color de texto claro por defecto (lección del APK: sin esto el texto sale negro sobre fondo oscuro)
        CompositionLocalProvider(LocalContentColor provides CyberScheme.onSurface) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BackdropTop, BackdropBottom)))) {
                content()
            }
        }
    }
}
