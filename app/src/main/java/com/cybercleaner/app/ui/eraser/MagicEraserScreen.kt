package com.cybercleaner.app.ui.eraser

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cybercleaner.app.data.eraser.PersonMap
import com.cybercleaner.app.ui.components.CyberScaffold
import com.cybercleaner.app.ui.components.GradientButton
import com.cybercleaner.app.ui.components.ProgressCard
import com.cybercleaner.app.ui.theme.Accent
import com.cybercleaner.app.ui.theme.Gold
import com.cybercleaner.app.ui.theme.ButtonShape
import com.cybercleaner.app.ui.theme.PanelBorder
import com.cybercleaner.app.ui.theme.PanelShape
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import com.cybercleaner.app.ui.theme.MaskColor

@Composable
fun MagicEraserScreen(onBack: () -> Unit, vm: MagicEraserViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.loadImage(uri)
    }
    fun pick() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    LaunchedEffect(ui.message) {
        ui.message?.let { snackbar.showSnackbar(it); vm.dismissMessage() }
    }

    CyberScaffold(
        title = "Borrador mágico",
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        actions = {
            if (ui.current != null) IconButton(onClick = { vm.newPhoto(); pick() }) {
                Icon(Icons.Rounded.Image, "Elegir otra foto", tint = Accent)
            }
        },
    ) { padding ->
        val current = ui.current
        if (current == null) {
            Intro(loading = ui.loading, onPick = ::pick, modifier = Modifier.padding(padding))
        } else {
            Editor(ui, vm, context, modifier = Modifier.padding(padding))
        }
    }
}

@Composable
private fun Intro(loading: Boolean, onPick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(84.dp), tint = Accent)
        Text("Borra personas u objetos de tus fotos", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            "Pinta con el dedo lo que sobra y la IA rellena el fondo como si nunca hubiera estado. " +
                "Todo ocurre en tu teléfono, sin Internet.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Card(
            shape = PanelShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            border = PanelBorder,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("PARA UN BUEN RESULTADO", style = MaterialTheme.typography.labelLarge, color = Accent)
                Text("• Cubre todo el objeto, incluida su sombra.", style = MaterialTheme.typography.bodySmall)
                Text("• Funciona mejor con objetos pequeños o medianos sobre fondos simples o con textura (cielo, pared, pasto, arena).", style = MaterialTheme.typography.bodySmall)
                Text("• Si el objeto es grande o el fondo muy complejo, bórralo por partes y repite. Puede inventar detalles: compara con el botón «Comparar».", style = MaterialTheme.typography.bodySmall)
                Text("• «Detectar personas» las encuentra y las selecciona con un toque.", style = MaterialTheme.typography.bodySmall)
            }
        }
        GradientButton(
            text = if (loading) "Abriendo…" else "Elegir foto",
            icon = Icons.Rounded.Image, enabled = !loading, pulse = true, onClick = onPick,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "La foto original no se modifica: el resultado se guarda como una copia nueva. " +
                "Se trabaja a un máximo de 3072 px en el lado mayor.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Editor(ui: EraserUiState, vm: MagicEraserViewModel, context: Context, modifier: Modifier = Modifier) {
    var comparing by remember { mutableStateOf(false) }
    val shown: Bitmap = if (comparing) (ui.previous ?: ui.current!!) else ui.current!!
    val overlay = remember(ui.persons, ui.selectedPersons) { ui.persons?.let { personOverlay(it, ui.selectedPersons) } }

    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            EraserCanvas(
                bitmap = shown,
                strokes = if (comparing) emptyList() else ui.strokes,
                brushFrac = ui.brushFrac,
                tool = ui.tool,
                personOverlay = if (comparing) null else overlay,
                onStroke = vm::addStroke,
                onTap = vm::pickPerson,
                modifier = Modifier.fillMaxSize(),
            )
            if (comparing) {
                Text(
                    "ANTES", style = MaterialTheme.typography.labelLarge, color = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(8.dp))
                        .background(Color(0xAA000000)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            val busy = ui.busy
            if (busy != null) {
                Box(Modifier.fillMaxSize().background(Color(0xCC070B12)).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.Center) {
                    ProgressCard("La IA está trabajando", busy, ui.progress, Modifier.padding(24.dp))
                }
            }
        }

        // ── Panel de herramientas ──
        Card(
            shape = PanelShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = PanelBorder,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Column(
                Modifier.padding(12.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(ui.tool == EraserTool.BRUSH, { vm.setTool(EraserTool.BRUSH) }, label = { Text("Pincel") })
                    FilterChip(ui.tool == EraserTool.ERASE_STROKE, { vm.setTool(EraserTool.ERASE_STROKE) }, label = { Text("Quitar trazo") })
                    FilterChip(
                        ui.tool == EraserTool.PICK_PERSON,
                        { if (ui.persons == null) vm.detectPersons() else vm.setTool(EraserTool.PICK_PERSON) },
                        label = { Text(if (ui.persons == null) "Detectar personas" else "Tocar persona") },
                    )
                }
                LabeledSlider("Tamaño del pincel", ui.brushFrac, 0.006f..0.09f, vm::setBrush)
                LabeledSlider("Margen alrededor (sombras y bordes)", ui.dilationFrac, 0f..0.02f, vm::setDilation)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = vm::undoStroke, enabled = ui.strokes.isNotEmpty()) { Text("Deshacer trazo") }
                    OutlinedButton(onClick = vm::clearSelection, enabled = ui.hasSelection) { Text("Limpiar") }
                    if (ui.persons != null) OutlinedButton(onClick = vm::selectAllPersons) { Text("Todas las personas") }
                }
                GradientButton(
                    text = "Borrar selección", icon = Icons.Rounded.AutoFixHigh,
                    enabled = ui.hasSelection && ui.busy == null, onClick = vm::erase,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (ui.editsCount > 0) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HoldToCompare { comparing = it }
                        OutlinedButton(onClick = vm::undoEdit, enabled = ui.busy == null) { Text("Deshacer borrado") }
                        OutlinedButton(onClick = vm::save, enabled = ui.busy == null) { Text("Guardar copia") }
                        ui.savedUri?.let { uri -> OutlinedButton(onClick = { share(context, uri) }) { Text("Compartir") } }
                    }
                }
                Text(
                    "Pinta lo que quieres quitar. Dos dedos: acercar y mover. Mantén «Comparar» para ver el antes.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun HoldToCompare(onHold: (Boolean) -> Unit) {
    Box(
        Modifier.clip(ButtonShape).border(1.dp, Accent, ButtonShape)
            .pointerInput(Unit) { detectTapGestures(onPress = { onHold(true); tryAwaitRelease(); onHold(false) }) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text("Mantén: comparar", color = Accent, fontWeight = FontWeight.SemiBold) }
}

private fun share(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun personOverlay(map: PersonMap, selected: Set<Int>): ImageBitmap {
    val px = IntArray(map.w * map.h) { i ->
        val l = map.labels[i]
        when {
            l == 0 -> 0
            l in selected -> 0xFFFF4D8D.toInt()
            else -> 0x882DD4BF.toInt()
        }
    }
    return Bitmap.createBitmap(px, map.w, map.h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * Lienzo: foto ajustada a la pantalla con zoom (pellizco) y desplazamiento (dos dedos). Un dedo pinta la selección.
 * Los puntos se guardan normalizados (0..1) respecto a la imagen, así no dependen del zoom ni de la resolución.
 */
@Composable
private fun EraserCanvas(
    bitmap: Bitmap,
    strokes: List<EraserStroke>,
    brushFrac: Float,
    tool: EraserTool,
    personOverlay: ImageBitmap?,
    onStroke: (List<Offset>) -> Unit,
    onTap: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var live by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val iw = bitmap.width
    val ih = bitmap.height

    fun fit(): Float = if (size.width == 0 || size.height == 0) 1f else min(size.width / iw.toFloat(), size.height / ih.toFloat())

    fun rect(): Rect {
        val dw = iw * fit() * zoom
        val dh = ih * fit() * zoom
        val left = (size.width - dw) / 2f + pan.x
        val top = (size.height - dh) / 2f + pan.y
        return Rect(left, top, left + dw, top + dh)
    }

    fun toNorm(p: Offset): Offset {
        val r = rect()
        return Offset(((p.x - r.left) / r.width).coerceIn(0f, 1f), ((p.y - r.top) / r.height).coerceIn(0f, 1f))
    }

    fun applyTransform(zoomChange: Float, panChange: Offset, centroid: Offset) {
        val newZoom = (zoom * zoomChange).coerceIn(1f, 8f)
        val k = newZoom / zoom
        val center = Offset(size.width / 2f, size.height / 2f)
        var np = (centroid - center) * (1f - k) + pan * k + panChange
        if (newZoom <= 1.001f) np = Offset.Zero
        else {
            val maxX = iw * fit() * newZoom / 2f
            val maxY = ih * fit() * newZoom / 2f
            np = Offset(np.x.coerceIn(-maxX, maxX), np.y.coerceIn(-maxY, maxY))
        }
        zoom = newZoom
        pan = np
    }

    Box(
        modifier
            .onSizeChanged { size = it }
            .pointerInput(tool) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    val pts = ArrayList<Offset>()
                    var multi = false
                    var moved = false
                    if (tool != EraserTool.PICK_PERSON) { pts += toNorm(first.position); live = pts.toList() }
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) {
                            multi = true
                            live = emptyList()
                            val c = event.calculateCentroid(useCurrent = true)
                            if (c.isSpecified) applyTransform(event.calculateZoom(), event.calculatePan(), c)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (!multi && pressed == 1) {
                            val ch = event.changes.first { it.pressed }
                            if ((ch.position - first.position).getDistance() > slop) moved = true
                            if (tool != EraserTool.PICK_PERSON) {
                                val n = toNorm(ch.position)
                                if (pts.isEmpty() || (n - pts.last()).getDistance() > 0.0012f) { pts += n; live = pts.toList() }
                            }
                            ch.consume()
                        }
                    } while (event.changes.any { it.pressed })
                    if (!multi) {
                        if (tool == EraserTool.PICK_PERSON) { if (!moved) onTap(toNorm(first.position)) }
                        else if (pts.isNotEmpty()) onStroke(pts.toList())
                    }
                    live = emptyList()
                }
            },
    ) {
        // Capa 1: la foto
        Canvas(Modifier.fillMaxSize()) {
            val r = rect()
            drawImage(
                image,
                dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
                dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
                filterQuality = FilterQuality.Medium,
            )
        }
        // Capa 2: selección (en una capa aparte para poder "quitar trazo" sin borrar la foto)
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen, alpha = 0.55f)) {
            val r = rect()
            val k = r.width / iw
            val maxSide = max(iw, ih).toFloat()
            personOverlay?.let {
                drawImage(
                    it,
                    dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
                    dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
                    filterQuality = FilterQuality.Low,
                )
            }
            fun map(p: Offset) = Offset(r.left + p.x * r.width, r.top + p.y * r.height)
            fun paint(points: List<Offset>, radiusFrac: Float, erase: Boolean) {
                if (points.isEmpty()) return
                val width = radiusFrac * maxSide * 2f * k
                val blend = if (erase) BlendMode.Clear else BlendMode.SrcOver
                if (points.size == 1) {
                    drawCircle(MaskColor.copy(alpha = 0.75f), radius = width / 2f, center = map(points[0]), blendMode = blend)
                } else {
                    val path = Path().apply {
                        moveTo(map(points[0]).x, map(points[0]).y)
                        for (i in 1 until points.size) lineTo(map(points[i]).x, map(points[i]).y)
                    }
                    drawPath(path, MaskColor.copy(alpha = 0.75f), style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = blend)
                }
            }
            strokes.forEach { paint(it.points, it.radiusFrac, it.erase) }
            paint(live, brushFrac, tool == EraserTool.ERASE_STROKE)
        }
        if (zoom > 1.01f) {
            IconButton(
                onClick = { zoom = 1f; pan = Offset.Zero },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xAA000000)),
            ) { Icon(Icons.Rounded.FitScreen, "Restablecer vista", tint = Color.White) }
        }
    }
}
