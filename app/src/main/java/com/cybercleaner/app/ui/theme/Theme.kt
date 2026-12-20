package com.cybercleaner.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cybercleaner.app.R

// ───────── Paleta "Medianoche + turquesa" ─────────
// Un único color de acento (turquesa) con tonos vecinos (celeste y turquesa profundo) para que todo se vea
// de la misma familia. Verde, ámbar y rojo se reservan SOLO para su significado: éxito, aviso y error/borrar.
val Accent = Color(0xFF2DD4BF)        // turquesa: iconos, trazos, textos de acento
val AccentSoft = Color(0xFF7DD3FC)    // celeste suave: finales de degradado y detalles
val AccentMid = Color(0xFF0891B2)     // cian medio: botones (buen contraste con texto blanco)
val AccentDeep = Color(0xFF0F766E)    // turquesa profundo: inicio de degradados y resplandores
val Indigo = Color(0xFF3730A3)        // índigo: solo para el resplandor lejano del fondo
val Gold = Color(0xFFF5C451)          // dorado: solo "Mejor foto" y rangos (recompensas)

val Success = Color(0xFF4ADE80)
val Warning = Color(0xFFFBBF24)
val Danger = Color(0xFFF87171)

/** Color de la máscara del Borrador mágico: debe destacar sobre cualquier foto. */
val MaskColor = Color(0xFFFF4D8D)

val BackdropTop = Color(0xFF070B12)
val BackdropBottom = Color(0xFF0B1220)

private val CyberScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF0B2F33),
    onPrimaryContainer = Color(0xFFC9F7F1),
    secondary = AccentSoft,
    onSecondary = Color(0xFF05202E),
    secondaryContainer = Color(0xFF12304A),
    onSecondaryContainer = Color(0xFFD6EEFF),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF0E0F3A),
    tertiaryContainer = Color(0xFF1E1B4B),
    onTertiaryContainer = Color(0xFFE0E3FF),
    background = BackdropTop,
    onBackground = Color(0xFFE6EDF5),
    surface = Color(0xFF0D1420),
    onSurface = Color(0xFFE6EDF5),
    surfaceVariant = Color(0xE0121C2C),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF27344B),
    error = Danger,
    errorContainer = Color(0xFF3B1219),
    onErrorContainer = Color(0xFFFFD9D9),
)

// ───────── Tipografía futurista (Exo 2 + Orbitron, licencia OFL, incluidas en la app) ─────────
@OptIn(ExperimentalTextApi::class)
private fun variable(resId: Int, weight: FontWeight) =
    Font(resId, weight = weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Exo2 = FontFamily(
    variable(R.font.exo2_variable, FontWeight.Light),
    variable(R.font.exo2_variable, FontWeight.Normal),
    variable(R.font.exo2_variable, FontWeight.Medium),
    variable(R.font.exo2_variable, FontWeight.SemiBold),
    variable(R.font.exo2_variable, FontWeight.Bold),
    variable(R.font.exo2_variable, FontWeight.Black),
)

/** Solo para el logotipo y cifras grandes. */
val Orbitron = FontFamily(
    variable(R.font.orbitron_variable, FontWeight.Medium),
    variable(R.font.orbitron_variable, FontWeight.Bold),
    variable(R.font.orbitron_variable, FontWeight.Black),
)

/** Antiguo nombre usado en varias pantallas: ahora apunta a la fuente futurista. */
val HudFont: FontFamily = Exo2

private fun TextStyle.exo(weight: FontWeight? = null, spacing: Float? = null) = copy(
    fontFamily = Exo2,
    fontWeight = weight ?: fontWeight,
    letterSpacing = spacing?.sp ?: letterSpacing,
)

private val CyberTypography = Typography().let { b ->
    Typography(
        displayLarge = b.displayLarge.exo(FontWeight.Bold, 1f),
        displayMedium = b.displayMedium.exo(FontWeight.Bold, 1f),
        displaySmall = b.displaySmall.exo(FontWeight.Bold, 0.8f),
        headlineLarge = b.headlineLarge.exo(FontWeight.Bold, 0.8f),
        headlineMedium = b.headlineMedium.exo(FontWeight.Bold, 0.8f),
        headlineSmall = b.headlineSmall.exo(FontWeight.SemiBold, 0.6f),
        titleLarge = b.titleLarge.exo(FontWeight.SemiBold, 0.8f),
        titleMedium = b.titleMedium.exo(FontWeight.SemiBold, 0.6f),
        titleSmall = b.titleSmall.exo(FontWeight.SemiBold, 0.5f),
        bodyLarge = b.bodyLarge.exo(FontWeight.Normal, 0.2f),
        bodyMedium = b.bodyMedium.exo(FontWeight.Normal, 0.2f),
        bodySmall = b.bodySmall.exo(FontWeight.Normal, 0.2f),
        labelLarge = b.labelLarge.exo(FontWeight.SemiBold, 0.8f),
        labelMedium = b.labelMedium.exo(FontWeight.Medium, 0.6f),
        labelSmall = b.labelSmall.exo(FontWeight.Medium, 0.6f),
    )
}

// ───────── Formas y bordes: paneles limpios de cristal, sin muescas ─────────
val PanelShape = RoundedCornerShape(22.dp)
val ButtonShape = RoundedCornerShape(16.dp)

/** Borde fino con brillo suave: turquesa arriba-izquierda, celeste abajo-derecha. */
val PanelBorder = BorderStroke(
    1.dp,
    Brush.linearGradient(listOf(Accent.copy(alpha = 0.40f), Color.White.copy(alpha = 0.06f), AccentSoft.copy(alpha = 0.28f))),
)

val AccentGradient: Brush get() = Brush.horizontalGradient(listOf(AccentDeep, AccentMid))

/** La app usa siempre este tema oscuro. */
@Composable
fun CyberCleanTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CyberScheme, typography = CyberTypography) {
        // Los fondos son degradados/transparentes, así que ningún Surface fija el color del texto:
        // sin esto, todo Text sin color explícito salía en negro sobre fondo oscuro.
        CompositionLocalProvider(LocalContentColor provides CyberScheme.onSurface, content = content)
    }
}
