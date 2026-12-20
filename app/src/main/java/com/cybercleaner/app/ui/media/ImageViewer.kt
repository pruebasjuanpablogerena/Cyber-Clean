package com.cybercleaner.app.ui.media

import android.net.Uri
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch

/**
 * Imagen a pantalla completa con zoom real:
 *  - pellizco con dos dedos: amplía hacia el punto donde están los dedos (hasta [maxScale] ×),
 *  - arrastrar con un dedo cuando está ampliada (con límites: no se sale de la imagen),
 *  - doble toque: acerca a ese punto / vuelve al tamaño original.
 * Con zoom 1× un solo dedo no se consume, así que no estorba a un scroll o paginador que haya encima.
 * Coil carga la imagen hasta 3000 px para que al ampliar se siga viendo nítida sin gastar demasiada RAM.
 */
@Composable
fun ZoomableImage(
    uri: Uri,
    modifier: Modifier = Modifier,
    maxScale: Float = 8f,
    onFailed: () -> Unit = {},
) {
    var scale by remember(uri) { mutableFloatStateOf(1f) }
    var offset by remember(uri) { mutableStateOf(Offset.Zero) }
    var failed by remember(uri) { mutableStateOf(false) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    /** Mantiene el desplazamiento dentro de lo que realmente se puede ver con este zoom. */
    fun clamp(o: Offset, s: Float): Offset {
        val maxX = box.width * (s - 1f) / 2f
        val maxY = box.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    Box(
        modifier
            .onSizeChanged { box = it }
            // Doble toque: alterna entre 1× y 3× centrado en el punto tocado.
            .pointerInput(uri) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        scope.launch {
                            val startScale = scale
                            val startOffset = offset
                            val targetScale = if (startScale > 1.05f) 1f else minOf(3f, maxScale)
                            val cc = Offset(tap.x - box.width / 2f, tap.y - box.height / 2f)
                            val targetOffset =
                                if (targetScale == 1f) Offset.Zero
                                else clamp(cc - (cc - startOffset) * (targetScale / startScale), targetScale)
                            animate(0f, 1f, animationSpec = tween(260)) { f, _ ->
                                scale = startScale + (targetScale - startScale) * f
                                offset = startOffset + (targetOffset - startOffset) * f
                            }
                        }
                    },
                )
            }
            // Pellizco + arrastre.
            .pointerInput(uri) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val multiTouch = event.changes.count { it.pressed } > 1
                        if (multiTouch || scale > 1.01f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                                val centroid = event.calculateCentroid(useCurrent = false)
                                val newScale = (scale * zoom).coerceIn(1f, maxScale)
                                val cc = centroid - Offset(box.width / 2f, box.height / 2f)
                                val raw = cc - (cc - offset) * (newScale / scale) + pan
                                scale = newScale
                                offset = clamp(raw, newScale)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (failed) {
            Text("No se pudo mostrar esta imagen en la app. Puedes abrirla con otra aplicación.")
        } else {
            AsyncImage(
                model = ImageRequest.Builder(context).data(uri).size(3000).build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onError = { failed = true; onFailed() },
                modifier = Modifier.fillMaxSize().graphicsLayer(
                    scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y,
                ),
            )
        }
    }
}
