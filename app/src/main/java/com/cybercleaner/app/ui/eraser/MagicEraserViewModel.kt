package com.cybercleaner.app.ui.eraser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cybercleaner.app.data.converter.MediaKind
import com.cybercleaner.app.data.converter.MediaSaver
import com.cybercleaner.app.data.eraser.EraserGeometry
import com.cybercleaner.app.data.eraser.MiGanInpainter
import com.cybercleaner.app.data.eraser.PersonMap
import com.cybercleaner.app.data.eraser.PersonSegmenter
import com.cybercleaner.app.data.ml.BitmapLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Trazo del usuario. Puntos y radio normalizados (0..1 y fracción del lado mayor) para no depender de la resolución. */
data class EraserStroke(val points: List<Offset>, val radiusFrac: Float, val erase: Boolean)

enum class EraserTool { BRUSH, ERASE_STROKE, PICK_PERSON }

data class EraserUiState(
    val current: Bitmap? = null,
    val previous: Bitmap? = null,
    val editsCount: Int = 0,
    val strokes: List<EraserStroke> = emptyList(),
    val brushFrac: Float = 0.03f,
    val dilationFrac: Float = 0.004f,
    val tool: EraserTool = EraserTool.BRUSH,
    val persons: PersonMap? = null,
    val selectedPersons: Set<Int> = emptySet(),
    val busy: String? = null,
    val progress: Float? = null,
    val message: String? = null,
    val savedUri: Uri? = null,
    val loading: Boolean = false,
) {
    val hasSelection: Boolean get() = strokes.any { !it.erase } || selectedPersons.isNotEmpty()
}

@HiltViewModel
class MagicEraserViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val inpainter: MiGanInpainter,
    private val segmenter: PersonSegmenter,
    private val saver: MediaSaver,
) : ViewModel() {

    private val _ui = MutableStateFlow(EraserUiState())
    val ui: StateFlow<EraserUiState> = _ui.asStateFlow()

    /** Versiones anteriores (para "Deshacer borrado"). Se limitan para no gastar memoria. */
    private val history = ArrayDeque<Bitmap>()

    fun loadImage(uri: Uri) {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, message = null) }
            val bmp = withContext(Dispatchers.IO) { BitmapLoader.decode(context, uri, MAX_SIDE) }
            history.clear()
            if (bmp == null) {
                _ui.update { it.copy(loading = false, message = "No se pudo abrir esa imagen.") }
            } else {
                _ui.value = EraserUiState(current = bmp)
            }
        }
    }

    fun newPhoto() {
        history.clear()
        inpainter.release()
        _ui.value = EraserUiState()
    }

    fun dismissMessage() = _ui.update { it.copy(message = null) }
    fun setTool(tool: EraserTool) = _ui.update { it.copy(tool = tool) }
    fun setBrush(frac: Float) = _ui.update { it.copy(brushFrac = frac) }
    fun setDilation(frac: Float) = _ui.update { it.copy(dilationFrac = frac) }

    fun addStroke(points: List<Offset>) {
        if (points.isEmpty()) return
        val s = _ui.value
        val erase = s.tool == EraserTool.ERASE_STROKE
        _ui.update { it.copy(strokes = it.strokes + EraserStroke(points, s.brushFrac, erase), savedUri = null) }
    }

    fun undoStroke() = _ui.update { it.copy(strokes = it.strokes.dropLast(1)) }

    fun clearSelection() = _ui.update { it.copy(strokes = emptyList(), selectedPersons = emptySet()) }

    // ───────── Personas ─────────

    fun detectPersons() {
        val bmp = _ui.value.current ?: return
        if (_ui.value.busy != null) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = "Buscando personas…", progress = null) }
            val map = runCatching { segmenter.detect(bmp) }.getOrNull()
            _ui.update {
                if (map == null) it.copy(busy = null, message = "No se detectaron personas. Marca el objeto con el pincel.")
                else it.copy(busy = null, persons = map, selectedPersons = emptySet(), tool = EraserTool.PICK_PERSON,
                    message = "Toca a la persona que quieres quitar (o usa «Todas»).")
            }
        }
    }

    fun selectAllPersons() {
        val map = _ui.value.persons ?: return
        _ui.update { it.copy(selectedPersons = (1..map.count).toSet()) }
    }

    fun pickPerson(norm: Offset) {
        val map = _ui.value.persons ?: return
        val gx = (norm.x * map.w).toInt().coerceIn(0, map.w - 1)
        val gy = (norm.y * map.h).toInt().coerceIn(0, map.h - 1)
        var label = map.labels[gy * map.w + gx]
        if (label == 0) { // busca la persona más cercana al toque (dedo impreciso)
            var best = Int.MAX_VALUE
            for (r in 1..8) {
                for (dy in -r..r) for (dx in -r..r) {
                    val x = gx + dx; val y = gy + dy
                    if (x !in 0 until map.w || y !in 0 until map.h) continue
                    val l = map.labels[y * map.w + x]
                    val d = dx * dx + dy * dy
                    if (l != 0 && d < best) { best = d; label = l }
                }
                if (label != 0) break
            }
        }
        if (label == 0) { _ui.update { it.copy(message = "No hay una persona detectada ahí.") }; return }
        _ui.update {
            it.copy(selectedPersons = if (label in it.selectedPersons) it.selectedPersons - label else it.selectedPersons + label)
        }
    }

    // ───────── Borrado ─────────

    fun erase() {
        val cur = _ui.value.current ?: return
        if (_ui.value.busy != null) return
        val state = _ui.value
        viewModelScope.launch {
            _ui.update { it.copy(busy = "Preparando…", progress = 0f, message = null) }
            val result = runCatching {
                val mask = withContext(Dispatchers.Default) { buildMask(cur.width, cur.height, state) }
                check(EraserGeometry.count(mask) > 0) { "Pinta primero lo que quieres borrar." }
                val dilatePx = max(2, (max(cur.width, cur.height) * state.dilationFrac).roundToInt())
                inpainter.inpaint(cur, mask, dilatePx) { p, msg -> _ui.update { it.copy(progress = p, busy = msg) } }
            }
            result.fold(
                onSuccess = { bmp ->
                    history.addLast(cur)
                    while (history.size > MAX_HISTORY) history.removeFirst()
                    _ui.update {
                        it.copy(
                            current = bmp, previous = cur, editsCount = it.editsCount + 1,
                            strokes = emptyList(), persons = null, selectedPersons = emptySet(),
                            busy = null, progress = null, savedUri = null, tool = EraserTool.BRUSH,
                        )
                    }
                },
                onFailure = { e ->
                    _ui.update { it.copy(busy = null, progress = null, message = e.message ?: "No se pudo borrar. Inténtalo de nuevo.") }
                },
            )
        }
    }

    fun undoEdit() {
        val prev = history.removeLastOrNull() ?: return
        _ui.update {
            it.copy(
                current = prev, previous = history.lastOrNull(), editsCount = max(0, it.editsCount - 1),
                strokes = emptyList(), persons = null, selectedPersons = emptySet(), savedUri = null,
            )
        }
    }

    fun save() {
        val bmp = _ui.value.current ?: return
        if (_ui.value.busy != null) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = "Guardando…", progress = null) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val tmp = File(context.cacheDir, "eraser_${System.nanoTime()}.jpg")
                    try {
                        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                        saver.save(tmp, "foto_sin_objeto_${System.currentTimeMillis()}.jpg", "image/jpeg", MediaKind.IMAGE)
                    } finally {
                        tmp.delete()
                    }
                }
            }
            _ui.update {
                result.fold(
                    onSuccess = { uri -> it.copy(busy = null, savedUri = uri, message = "Guardada en Imágenes/CyberClean") },
                    onFailure = { e -> it.copy(busy = null, message = "No se pudo guardar: ${e.message}") },
                )
            }
        }
    }

    /** Dibuja los trazos y las personas elegidas en una máscara 0/1 del tamaño de la imagen. */
    private fun buildMask(w: Int, h: Int, s: EraserUiState): ByteArray {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        val canvas = Canvas(bitmap)

        // Personas elegidas (la rejilla de etiquetas se amplía suavemente)
        val persons = s.persons
        if (persons != null && s.selectedPersons.isNotEmpty()) {
            val grid = IntArray(persons.w * persons.h) {
                if (persons.labels[it] in s.selectedPersons) 0xFF000000.toInt() else 0
            }
            val small = Bitmap.createBitmap(grid, persons.w, persons.h, Bitmap.Config.ARGB_8888)
            canvas.drawBitmap(small, null, android.graphics.Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
            small.recycle()
        }

        val maxSide = max(w, h).toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK; style = Paint.Style.FILL }
        val clear = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        for (stroke in s.strokes) {
            val radius = stroke.radiusFrac * maxSide
            paint.strokeWidth = radius * 2f
            val mode = if (stroke.erase) clear else null
            paint.xfermode = mode
            fill.xfermode = mode
            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                canvas.drawCircle(p.x * w, p.y * h, radius, fill)
            } else {
                val path = Path()
                stroke.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x * w, p.y * h) else path.lineTo(p.x * w, p.y * h) }
                canvas.drawPath(path, paint)
            }
        }

        val rowBytes = bitmap.rowBytes
        val buffer = ByteBuffer.allocate(rowBytes * h)
        bitmap.copyPixelsToBuffer(buffer)
        val raw = buffer.array()
        val mask = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) if ((raw[y * rowBytes + x].toInt() and 0xFF) > 127) mask[y * w + x] = 1
        bitmap.recycle()
        return mask
    }

    override fun onCleared() {
        inpainter.release()
        super.onCleared()
    }

    private companion object {
        const val MAX_SIDE = 3072
        const val MAX_HISTORY = 3
    }
}
