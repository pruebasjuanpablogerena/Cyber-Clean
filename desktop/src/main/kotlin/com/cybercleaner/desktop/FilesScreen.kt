package com.cybercleaner.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date

data class FoundFile(val file: File, val size: Long, val modified: Long)

private val SKIP_DIRS = setOf("AppData", "\$Recycle.Bin", "System Volume Information", "Windows", "Program Files", "Program Files (x86)", "ProgramData", "node_modules", ".git")

private fun walk(root: File, onCount: (Int) -> Unit, check: () -> Unit): List<FoundFile> {
    val out = ArrayList<FoundFile>()
    var n = 0
    root.walkTopDown().onEnter { it == root || it.name !in SKIP_DIRS }.forEach { f ->
        if (f.isFile) {
            out.add(FoundFile(f, f.length(), f.lastModified()))
            if (++n % 500 == 0) { onCount(n); check() }
        }
    }
    onCount(n)
    return out
}

private fun hashOf(f: File, limit: Long = Long.MAX_VALUE): String? = runCatching {
    val md = MessageDigest.getInstance("SHA-256")
    f.inputStream().use { ins ->
        val buf = ByteArray(1 shl 20); var read = 0L
        while (read < limit) {
            val r = ins.read(buf, 0, minOf(buf.size.toLong(), limit - read).toInt())
            if (r <= 0) break
            md.update(buf, 0, r); read += r
        }
    }
    md.digest().joinToString("") { "%02x".format(it) }
}.getOrNull()

private val dateFmt = SimpleDateFormat("dd/MM/yyyy")

@Composable
fun FilesScreen() {
    val scope = rememberCoroutineScope()
    var root by remember { mutableStateOf(userHome) }
    var mode by remember { mutableStateOf(0) }   // 0 = grandes, 1 = duplicados
    var minMb by remember { mutableStateOf(100) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var large by remember { mutableStateOf<List<FoundFile>>(emptyList()) }
    var dups by remember { mutableStateOf<List<List<FoundFile>>>(emptyList()) }
    var scanned by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<File>() }
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun scan() {
        busy = true; scanned = false; message = null; selected.clear(); large = emptyList(); dups = emptyList()
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    coroutineScope {
                        val check = { this@coroutineScope.ensureActive() }
                        val all = walk(root, { progress = "Revisando… $it archivos" }, check)
                        if (mode == 0) {
                            large = all.filter { it.size >= minMb * 1024L * 1024L }.sortedByDescending { it.size }.take(300)
                        } else {
                            val groups = all.filter { it.size >= 100 * 1024L }.groupBy { it.size }.values.filter { it.size > 1 }
                            val result = ArrayList<List<FoundFile>>()
                            var i = 0
                            for (g in groups) {
                                check(); progress = "Comparando ${++i} de ${groups.size} grupos…"
                                val byPartial = g.groupBy { hashOf(it.file, 64 * 1024L) }.filterKeys { it != null }.values.filter { it.size > 1 }
                                for (pg in byPartial) {
                                    val byFull = pg.groupBy { hashOf(it.file) }.filterKeys { it != null }.values.filter { it.size > 1 }
                                    byFull.forEach { result.add(it.sortedBy { f -> f.modified }) }
                                }
                            }
                            dups = result.sortedByDescending { it[0].size * (it.size - 1) }
                            // Por defecto se conserva el más antiguo de cada grupo
                            dups.forEach { grp -> grp.drop(1).forEach { selected.add(it.file) } }
                        }
                    }
                }
            } finally { busy = false; scanned = true; progress = "" }
        }
    }

    val allFiles = if (mode == 0) large else dups.flatten()
    val selectedBytes = allFiles.filter { it.file in selected }.sumOf { it.size }

    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Header("Archivos grandes y duplicados", "Encuentra lo que más espacio ocupa y las copias repetidas")
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Muted("Carpeta: ${root.absolutePath}", Modifier.weight(1f))
                GhostBtn("Elegir carpeta", { pickFolder("Carpeta a analizar", root)?.let { root = it } }, enabled = !busy)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Archivos grandes", mode == 0) { if (!busy) { mode = 0; scanned = false; selected.clear() } }
                Choice("Duplicados", mode == 1) { if (!busy) { mode = 1; scanned = false; selected.clear() } }
            }
            if (mode == 0) ChoiceRow("Tamaño mínimo", listOf(50, 100, 500, 1000), minMb, { if (it >= 1000) "1 GB" else "$it MB" }) { minMb = it }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Btn("Analizar", { scan() }, enabled = !busy)
                if (busy) { CircularProgressIndicator(Modifier.size(22.dp)); Muted(progress) }
                message?.let { Text(it, color = Success) }
            }
        }
        if (scanned && allFiles.isEmpty()) Muted(if (mode == 0) "No hay archivos de ese tamaño." else "No se encontraron duplicados.")
        if (allFiles.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${selected.size} seleccionados · ${formatBytes(selectedBytes)}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Btn("Mover a la papelera", { confirm = true }, enabled = selected.isNotEmpty(), danger = true)
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (mode == 0) {
                items(large) { f -> FileRow(f, f.file in selected) { on -> if (on) selected.add(f.file) else selected.remove(f.file) } }
            } else {
                items(dups) { grp ->
                    Panel(Modifier.fillMaxWidth()) {
                        Text("${grp.size} copias · ${formatBytes(grp[0].size)} cada una", fontWeight = FontWeight.Bold, color = Accent)
                        grp.forEach { f ->
                            FileRow(f, f.file in selected) { on ->
                                if (on) { if (grp.count { it.file in selected } < grp.size - 1) selected.add(f.file) }  // siempre queda una copia
                                else selected.remove(f.file)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirm) ConfirmDialog(
        "¿Mover a la papelera?",
        "Se enviarán ${selected.size} archivos (${formatBytes(selectedBytes)}) a la Papelera de reciclaje. Podrás recuperarlos desde ahí.",
        "Mover",
        onConfirm = {
            confirm = false
            val files = selected.toList()
            scope.launch {
                val ok = withContext(Dispatchers.IO) { files.count { moveToTrash(it) } }
                val done = files.filter { !it.exists() }.toSet()
                large = large.filter { it.file !in done }
                dups = dups.map { g -> g.filter { it.file !in done } }.filter { it.size > 1 }
                selected.removeAll(done)
                message = if (ok == files.size) "Listo: $ok archivos en la papelera" else "Se movieron $ok de ${files.size} (el resto no se pudo)"
            }
        },
        onDismiss = { confirm = false },
    )
}

@Composable
private fun FileRow(f: FoundFile, checked: Boolean, onCheck: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheck)
        Column(Modifier.weight(1f)) {
            Text(f.file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            Muted(f.file.parent ?: "")
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatBytes(f.size), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Muted(dateFmt.format(Date(f.modified)))
        }
        Spacer(Modifier.width(10.dp))
        GhostBtn("Mostrar", { openFolder(f.file) })
    }
}
