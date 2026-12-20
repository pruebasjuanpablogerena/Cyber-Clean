package com.cybercleaner.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Particle(val x: Float, val cycles: Int, val size: Float, val phase: Float, val tint: Int)

/**
 * Fondo vivo: degradado casi negro, resplandores lentos (turquesa e índigo),
 * partículas que ascienden, una rejilla muy tenue y una línea de escaneo que baja despacio.
 */
@Composable
fun AnimatedBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "backdrop")
    val t by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(30_000, easing = LinearEasing)), label = "t",
    )
    val particles = remember {
        List(36) { i ->
            val r = Random(i * 7919L + 13)
            Particle(r.nextFloat(), 1 + r.nextInt(3), 1.2f + r.nextFloat() * 2.4f, r.nextFloat(), r.nextInt(3))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(BackdropTop, BackdropBottom)))
        val a = t * 2f * PI.toFloat()

        fun glow(color: Color, cx: Float, cy: Float, radius: Float) {
            val c = Offset(cx, cy)
            drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center = c, radius = radius), radius = radius, center = c)
        }
        glow(AccentDeep.copy(alpha = 0.30f), size.width * (0.15f + 0.12f * cos(a)), size.height * (0.12f + 0.05f * sin(a)), size.width * 0.85f)
        glow(Indigo.copy(alpha = 0.32f), size.width * (0.90f - 0.10f * sin(a)), size.height * (0.82f + 0.04f * cos(a)), size.width * 0.9f)
        glow(AccentMid.copy(alpha = 0.14f), size.width * (0.75f + 0.12f * cos(a + 2f)), size.height * (0.42f + 0.06f * sin(a + 1f)), size.width * 0.7f)

        // Rejilla muy tenue
        val step = 64.dp.toPx()
        var gx = 0f
        while (gx < size.width) { drawLine(Color.White.copy(alpha = 0.018f), Offset(gx, 0f), Offset(gx, size.height), 1f); gx += step }
        var gy = 0f
        while (gy < size.height) { drawLine(Color.White.copy(alpha = 0.018f), Offset(0f, gy), Offset(size.width, gy), 1f); gy += step }

        // Línea de escaneo
        val scanY = size.height * ((t * 2f) % 1f)
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Accent.copy(alpha = 0.06f), Color.Transparent), startY = scanY - 90f, endY = scanY + 90f),
            topLeft = Offset(0f, scanY - 90f), size = Size(size.width, 180f),
        )

        // Partículas ascendentes
        for (p in particles) {
            val progress = (t * p.cycles + p.phase) % 1f
            val x = p.x * size.width + sin(progress * 2f * PI.toFloat() + p.phase * 6f) * 18.dp.toPx()
            val y = size.height * (1f - progress)
            val alpha = sin(progress * PI.toFloat()) * 0.40f
            val color = when (p.tint) { 0 -> Color.White; 1 -> Accent; else -> AccentSoft }
            drawCircle(color.copy(alpha = alpha), radius = p.size, center = Offset(x, y))
        }
    }
}

/** Entrada escalonada: aparece desplazándose hacia arriba con fundido. */
fun Modifier.appear(delayMs: Int = 0): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        progress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 48f
    }
}

/** Resplandor suave alrededor de cualquier forma. */
fun Modifier.accentGlow(color: Color, shape: Shape, width: Dp = 1.dp, glow: Dp = 8.dp): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val g = glow.toPx()
    for (i in 3 downTo 1) {
        drawOutline(outline, color.copy(alpha = 0.06f * (4 - i)), style = Stroke(width = width.toPx() + g * i / 3f))
    }
    drawOutline(outline, color.copy(alpha = 0.9f), style = Stroke(width = width.toPx()))
}

@Composable
fun AccentDivider(modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(1.dp).background(
            Brush.horizontalGradient(listOf(Color.Transparent, AccentDeep, Accent, AccentSoft.copy(alpha = 0.8f), Color.Transparent))
        )
    )
}

/** Radar giratorio para los estados de escaneo. */
@Composable
fun RadarSweep(modifier: Modifier = Modifier, diameter: Dp = 88.dp, color: Color = Accent) {
    val transition = rememberInfiniteTransition(label = "radar")
    val angle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "angle")
    Canvas(modifier.size(diameter)) {
        val r = size.minDimension / 2f
        for (k in 1..3) drawCircle(color.copy(alpha = 0.22f), radius = r * k / 3f, style = Stroke(1.5f))
        drawLine(color.copy(alpha = 0.18f), Offset(0f, r), Offset(size.width, r), strokeWidth = 1f)
        drawLine(color.copy(alpha = 0.18f), Offset(r, 0f), Offset(r, size.height), strokeWidth = 1f)
        rotate(angle, pivot = center) {
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, color.copy(alpha = 0.5f)), center = center),
                startAngle = -70f, sweepAngle = 70f, useCenter = true,
            )
            drawLine(color, center, Offset(center.x + r, center.y), strokeWidth = 3f, cap = StrokeCap.Round)
        }
    }
}

/** Barra de progreso con degradado y brillo en movimiento. */
@Composable
fun AccentProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 10.dp, color: Color = Accent, colorStart: Color = AccentDeep) {
    val transition = rememberInfiniteTransition(label = "bar")
    val shimmer by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "shimmer",
    )
    val animated = remember { Animatable(0f) }
    LaunchedEffect(fraction) { animated.animateTo(fraction.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing)) }
    Canvas(modifier.fillMaxWidth().height(height)) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(Color.White.copy(alpha = 0.07f), cornerRadius = radius)
        val w = size.width * animated.value
        if (w > 0f) {
            drawRoundRect(Brush.horizontalGradient(listOf(colorStart, color)), size = Size(w, size.height), cornerRadius = radius)
            val bx = w * shimmer
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent), startX = bx - 40f, endX = bx + 40f),
                size = Size(w, size.height), cornerRadius = radius,
            )
        }
    }
}
