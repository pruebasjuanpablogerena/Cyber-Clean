package com.cybercleaner.app.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cybercleaner.app.ui.theme.Accent
import com.cybercleaner.app.ui.theme.AccentDivider
import com.cybercleaner.app.ui.theme.AccentSoft
import com.cybercleaner.app.ui.theme.AccentProgressBar
import com.cybercleaner.app.ui.theme.ButtonShape
import com.cybercleaner.app.ui.theme.AccentDeep
import com.cybercleaner.app.ui.theme.Orbitron
import com.cybercleaner.app.ui.theme.PanelBorder
import com.cybercleaner.app.ui.theme.PanelShape
import com.cybercleaner.app.ui.theme.accentGlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.cybercleaner.app.ui.theme.AccentMid

/** Medidor circular: arco con resplandor, marcas de escala, anillo giratorio y cifra grande. */
@Composable
fun CircularGauge(
    fraction: Float,
    title: String,
    valueLabel: String,
    caption: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 132.dp,
    strokeWidth: Dp = 11.dp,
    colorA: Color = AccentDeep,
    colorB: Color = Accent,
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(1300, easing = FastOutSlowInEasing),
        label = "gauge",
    )
    val transition = rememberInfiniteTransition(label = "gaugeSpin")
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "spin")
    val track = Color.White.copy(alpha = 0.07f)

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(diameter)) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = strokeWidth.toPx()
                val inset = stroke * 1.9f
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)

                rotate(spin, pivot = center) {
                    drawCircle(
                        colorB.copy(alpha = 0.30f), radius = size.minDimension / 2f - 2f,
                        style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 14f))),
                    )
                }
                rotate(135f, pivot = center) {
                    val ticks = 28
                    for (i in 0..ticks) {
                        val a = Math.toRadians(270.0 * i / ticks)
                        val r1 = size.minDimension / 2f - stroke * 0.9f
                        val r2 = r1 - (if (i % 7 == 0) 9f else 5f)
                        val active = i.toFloat() / ticks <= animated
                        drawLine(
                            if (active) colorB.copy(alpha = 0.9f) else track,
                            Offset(center.x + (r1 * Math.cos(a)).toFloat(), center.y + (r1 * Math.sin(a)).toFloat()),
                            Offset(center.x + (r2 * Math.cos(a)).toFloat(), center.y + (r2 * Math.sin(a)).toFloat()),
                            strokeWidth = if (i % 7 == 0) 3f else 1.5f,
                        )
                    }
                }
                drawArc(track, 135f, 270f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                rotate(135f, pivot = center) {
                    val brush = Brush.sweepGradient(0f to colorA, 0.75f to colorB, 1f to colorB, center = center)
                    drawArc(brush, 0f, 270f * animated, false, topLeft, arcSize, alpha = 0.22f, style = Stroke(stroke * 2.2f, cap = StrokeCap.Round))
                    drawArc(brush, 0f, 270f * animated, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(valueLabel, style = MaterialTheme.typography.titleLarge.copy(fontFamily = Orbitron, fontWeight = FontWeight.Bold), color = Color.White)
                Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = colorB)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Tarjeta de módulo: panel de cristal con acento propio, icono que "respira", insignia de estado y efecto de pulsación. */
@Composable
fun QuickAccessCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Accent,
    badge: String? = null,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(120), label = "press")
    val haptic = LocalHapticFeedback.current
    val breathe = rememberInfiniteTransition(label = "breathe")
    val pulse by breathe.animateFloat(1f, 1.07f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")

    Box(
        modifier
            .scale(scale)
            .clip(PanelShape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.10f), MaterialTheme.colorScheme.surfaceVariant)))
            .accentGlow(accent.copy(alpha = 0.35f), PanelShape, width = 1.dp, glow = 5.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
                )
            },
    ) {
        Column(Modifier.padding(16.dp)) {
            Box(
                Modifier.size(46.dp).scale(pulse).clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = accent) }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (badge != null) {
            Text(
                badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/** Botón principal: degradado turquesa, destello que lo recorre y (opcional) pulso suave. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    pulse: Boolean = false,
) {
    val transition = rememberInfiniteTransition(label = "btn")
    val sweep by transition.animateFloat(-0.4f, 1.4f, infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart), label = "sweep")
    val beat by transition.animateFloat(1f, if (pulse) 1.02f else 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "beat")
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (pressed) 0.96f else 1f, tween(100), label = "pressBtn")

    val brush = if (enabled) Brush.horizontalGradient(listOf(AccentDeep, AccentMid)) else SolidColor(Color.White.copy(alpha = 0.08f))
    Box(
        modifier
            .scale(beat * press)
            .then(if (enabled) Modifier.accentGlow(Accent, ButtonShape, 1.dp, 10.dp) else Modifier)
            .clip(ButtonShape)
            .background(brush)
            .pointerInput(enabled) {
                if (enabled) detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
                )
            }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) {
            Canvas(Modifier.matchParentSize()) {
                val x = size.width * sweep
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                        start = Offset(x - 120f, 0f), end = Offset(x + 20f, size.height),
                    )
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (icon != null) Icon(icon, null, tint = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text.uppercase(),
                color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CyberScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(title.uppercase(), style = MaterialTheme.typography.titleLarge, color = Color.White) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", tint = Accent) }
                    },
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
                AccentDivider()
            }
        },
        snackbarHost = snackbarHost,
        bottomBar = bottomBar,
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(2.dp)).background(Brush.verticalGradient(listOf(Accent, AccentDeep))))
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ProgressCard(title: String, detail: String, progress: Float?, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxWidth(),
        shape = PanelShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = PanelBorder,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title.uppercase(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            if (progress == null) {
                val transition = rememberInfiniteTransition(label = "indet")
                val t by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "indetT")
                Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                    drawRoundRect(Color.White.copy(alpha = 0.07f), cornerRadius = CornerRadius(8f, 8f))
                    val w = size.width * 0.35f
                    val x = (size.width + w) * t - w
                    val left = x.coerceAtLeast(0f)
                    drawRoundRect(
                        Brush.horizontalGradient(listOf(AccentDeep, Accent), startX = x, endX = x + w),
                        topLeft = Offset(left, 0f), size = Size((x + w).coerceAtMost(size.width) - left, size.height),
                        cornerRadius = CornerRadius(8f, 8f),
                    )
                }
            } else AccentProgressBar(progress, Modifier.fillMaxWidth())
        }
    }
}

/** Barra inferior con acción destructiva cuando hay elementos seleccionados. */
@Composable
fun SelectionBar(label: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), color = Color(0xEB070B12)) {
        Column {
            AccentDivider()
            GradientButton(
                text = label, onClick = onAction,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = PanelShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title.uppercase(), style = MaterialTheme.typography.titleLarge) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel.uppercase(), color = Accent, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCELAR", color = MaterialTheme.colorScheme.onSurfaceVariant) } },
    )
}

/** Miniatura de un video/imagen/audio de MediaStore (API 29+). */
@Composable
fun MediaThumbnail(uri: Uri, modifier: Modifier = Modifier, fallbackIcon: ImageVector = Icons.Rounded.VideoLibrary) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(uri, android.util.Size(320, 200), null) }.getOrNull()
        }
    }
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center,
    ) {
        val b = bitmap
        if (b != null) {
            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(fallbackIcon, null, tint = Accent.copy(alpha = 0.8f))
        }
    }
}
