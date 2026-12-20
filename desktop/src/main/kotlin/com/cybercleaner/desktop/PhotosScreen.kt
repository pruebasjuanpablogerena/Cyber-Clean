package com.cybercleaner.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

data class PhotoInfo(val file: File, val sharp: Double, val hash: Long, val size: Long, val modified: Long)

object PhotoAnalysis {
    val EXTS = setOf("jpg", "jpeg", "png", "bmp", "gif")

    /** Lee la imagen reducida (rápido incluso con fotos de 50 MP). */
    fun loadSmall(f: File, target: Int): BufferedImage? = runCatching {
        ImageIO.createImageInputStream(f)?.use { iis ->
            val readers = ImageIO.getImageReaders(iis)
            if (!readers.hasNext()) return@use null
            val r = readers.next()
            try {
                r.setInput(iis, true, true)
                val ss = maxOf(1, maxOf(r.getWidth(0), r.getHeight(0)) / target)
                val p = r.defaultReadParam
                p.setSourceSubsampling(ss, ss, 0, 0)
                r.read(0, p)
            } finally { r.dispose() }
        }
    }.getOrNull()

    private fun gray(img: BufferedImage): FloatArray {
        val w = img.width; val h = img.height
        val px = IntArray(w * h); img.getRGB(0, 0, w, h, px, 0, w)
        return FloatArray(w * h) { i ->
            val p = px[i]
            0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
        }
    }

    /** Varianza del Laplaciano: baja = borrosa. */
    private fun sharpness(g: FloatArray, w: Int, h: Int): Double {
        if (w < 3 || h < 3) return 0.0
        var sum = 0.0; var sum2 = 0.0; var n = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val l = 4 * g[i] - g[i - 1] - g[i + 1] - g[i - w] - g[i + w]
            sum += l; sum2 += l.toDouble() * l; n++
        }
        val mean = sum / n
        return sum2 / n - mean * mean
    }

    private fun cellAvg(g: FloatArray, w: Int, x0: Int, x1: Int, y0: Int, y1: Int): Float {
        var s = 0f; var c = 0
        for (y in y0 until y1) for (x in x0 until x1) { s += g[y * w + x]; c++ }
        return if (c == 0) 0f else s / c
    }

    private fun dHash(g: FloatArray, w: Int, h: Int): Long {
        val cells = Array(8) { y -> FloatArray(9) { x ->
            val x0 = x * w / 9; val y0 = y * h / 8
            cellAvg(g, w, x0, maxOf(x0 + 1, (x + 1) * w / 9).coerceAtMost(w), y0, maxOf(y0 + 1, (y + 1) * h / 8).coerceAtMost(h))
        } }
        var bits = 0L; var i = 0
        for (y in 0 until 8) for (x in 0 until 8) { if (cells[y][x] > cells[y][x + 1]) bits = bits or (1L shl i); i++ }
        return bits
    }

    fun analyze(f: File): PhotoInfo? {
        val img = loadSmall(f, 512) ?: return null
        val g = gray(img)
        return PhotoInfo(f, sharpness(g, img.width, img.height), dHash(g, img.width, img.height), f.length(), f.lastModified())
    }

    /** Agrupa fotos casi idénticas (distancia de Hamming ≤ 6 entre hashes). */
    fun groupSimilar(items: List<PhotoInfo>): List<List<PhotoInfo>> {
        val parent = IntArray(items.size) { it }
        fun find(x: Int): Int { var r = x; while (parent[r] != r) r = parent[r]; var c = x; while (parent[c] != r) { val n = parent[c]; parent[c] = r; c = n }; return r }
        for (i in items.indices) for (j in i + 1 until items.size) {
            if (java.lang.Long.bitCount(items[i].hash xor items[j].hash) <= 6) parent[find(i)] = find(j)
        }
        return items.indices.groupBy { find(it) }.values.filter { it.size > 1 }
            .map { idx -> idx.map { items[it] }.sortedByDescending { it.sharp } }   // la primera es la mejor
    }
}

@Composable
fun Thumb(file: File, size: Dp) {
    val img by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { PhotoAnalysis.loadSmall(file, 240)?.toComposeImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.05f))) {
        img?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
fun PhotosScreen() {
    val scope = rememberCoroutineScope()
    var root by remember { mutableStateOf(File(userHome, "Pictures")) }
    var tab by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var infos by remember { mutableStateOf<List<PhotoInfo>>(emptyList()) }
    var groups by remember { mutableStateOf<List<List<PhotoInfo>>>(emptyList()) }
    var threshold by remember { mutableStateOf(70f) }
    var scanned by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<File>() }
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun scan() {
        busy = true; scanned = false; message = null; selected.clear(); infos = emptyList(); groups = emptyList()
        scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    val files = root.walkTopDown().filter { it.isFile && it.extension.lowercase() in PhotoAnalysis.EXTS }.toList()
                    val out = ArrayList<PhotoInfo>()
                    files.chunked(64).forEachIndexed { i, chunk ->
                        progress = "Analizando ${minOf((i + 1) * 64, files.size)} de ${files.size} fotos…"
                        coroutineScope { chunk.map { f -> async { PhotoAnalysis.analyze(f) } }.awaitAll() }.filterNotNull().let { out.addAll(it) }
                    }
                    out
                }
                infos = result
                progress = "Buscando repetidas…"
                groups = withContext(Dispatchers.Default) { PhotoAnalysis.groupSimilar(result) }.sortedByDescending { it.size }
            } finally { busy = false; scanned = true; progress = "" }
        }
    }

    val blurry = infos.filter { it.sharp < threshold }.sortedBy { it.sharp }

    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Header("Galería inteligente", "Detecta fotos borrosas y repetidas, todo en tu PC (sin internet)")
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Muted("Carpeta: ${root.absolutePath}", Modifier.weight(1f))
                GhostBtn("Elegir carpeta", { pickFolder("Carpeta de fotos", root.takeIf { it.exists() })?.let { root = it } }, enabled = !busy)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Btn("Analizar fotos", { scan() }, enabled = !busy)
                if (busy) { CircularProgressIndicator(Modifier.size(22.dp)); Muted(progress) }
                message?.let { Text(it, color = Success) }
            }
            Muted("Formatos: JPG, PNG, BMP y GIF. Subcarpetas incluidas.", Modifier.padding(top = 6.dp))
        }
        if (scanned) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Choice("Borrosas (${blurry.size})", tab == 0) { tab = 0 }
                Choice("Repetidas (${groups.size} grupos)", tab == 1) { tab = 1 }
                Spacer(Modifier.weight(1f))
                Text("${selected.size} seleccionadas", fontWeight = FontWeight.Bold)
                Btn("Mover a la papelera", { confirm = true }, enabled = selected.isNotEmpty(), danger = true)
            }
            if (tab == 0) SliderRow("Sensibilidad (más alto = más fotos marcadas como borrosas)", threshold, 20f..200f, "${threshold.toInt()}") { threshold = it }
        }
        if (scanned && tab == 0) {
            if (blurry.isEmpty()) Muted("No hay fotos borrosas con esta sensibilidad.")
            LazyVerticalGrid(GridCells.Adaptive(170.dp), Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(blurry) { p ->
                    Column {
                        Box { Thumb(p.file, 170.dp); Checkbox(checked = p.file in selected, onCheckedChange = { if (it) selected.add(p.file) else selected.remove(p.file) }, modifier = Modifier.align(Alignment.TopEnd)) }
                        Text(p.file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                        Muted("Nitidez ${p.sharp.toInt()} · ${formatBytes(p.size)}")
                    }
                }
            }
        }
        if (scanned && tab == 1) {
            if (groups.isEmpty()) Muted("No se encontraron fotos repetidas.")
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(groups) { grp ->
                    Panel(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            grp.forEachIndexed { i, p ->
                                Column(Modifier.width(150.dp)) {
                                    Box { Thumb(p.file, 150.dp)
                                        Checkbox(checked = p.file in selected, onCheckedChange = { on ->
                                            if (on) { if (grp.count { it.file in selected } < grp.size - 1) selected.add(p.file) } else selected.remove(p.file)
                                        }, modifier = Modifier.align(Alignment.TopEnd)) }
                                    if (i == 0) Text("★ MEJOR FOTO", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(p.file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                    Muted(formatBytes(p.size))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Al cambiar de pestaña la selección anterior deja de tener sentido
    LaunchedEffect(tab) { selected.clear() }

    if (confirm) ConfirmDialog(
        "¿Mover a la papelera?",
        "Se enviarán ${selected.size} fotos a la Papelera de reciclaje. Podrás recuperarlas desde ahí.",
        "Mover",
        onConfirm = {
            confirm = false
            val files = selected.toList()
            scope.launch {
                val ok = withContext(Dispatchers.IO) { files.count { moveToTrash(it) } }
                val gone = files.filter { !it.exists() }.toSet()
                infos = infos.filter { it.file !in gone }
                groups = groups.map { g -> g.filter { it.file !in gone } }.filter { it.size > 1 }
                selected.removeAll(gone)
                message = if (ok == files.size) "Listo: $ok fotos en la papelera" else "Se movieron $ok de ${files.size}"
            }
        },
        onDismiss = { confirm = false },
    )
}
