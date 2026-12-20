package com.cybercleaner.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CleanCategory(
    val id: String,
    val name: String,
    val desc: String,
    val needsAdmin: Boolean = false,
    val defaultChecked: Boolean = true,
    val dirs: () -> List<File> = { emptyList() },
    val match: (File) -> Boolean = { true },
    val deleteDirs: Boolean = true,
    val isRecycleBin: Boolean = false,
)

private fun env(n: String): File? = System.getenv(n)?.takeIf { it.isNotBlank() }?.let { File(it) }

private fun chromiumCaches(userData: File?): List<File> {
    if (userData == null || !userData.isDirectory) return emptyList()
    val profiles = userData.listFiles { f -> f.isDirectory && (f.name == "Default" || f.name.startsWith("Profile ")) }.orEmpty()
    return profiles.flatMap { p -> listOf("Cache", "Code Cache", "GPUCache").map { File(p, it) } }
}

val cleanCategories: List<CleanCategory> = listOf(
    CleanCategory("tmp", "Archivos temporales del usuario", "Carpeta TEMP de tu cuenta: restos de instalaciones y programas",
        dirs = { listOfNotNull(env("TEMP")) }),
    CleanCategory("wtmp", "Temporales de Windows", "C:\\Windows\\Temp (necesita ejecutar como administrador)", needsAdmin = true,
        dirs = { listOfNotNull(env("SystemRoot")?.let { File(it, "Temp") }) }),
    CleanCategory("chrome", "Caché de Google Chrome", "Páginas e imágenes guardadas (cierra Chrome para limpiarla del todo)",
        dirs = { chromiumCaches(env("LOCALAPPDATA")?.let { File(it, "Google\\Chrome\\User Data") }) }),
    CleanCategory("edge", "Caché de Microsoft Edge", "Páginas e imágenes guardadas (cierra Edge para limpiarla del todo)",
        dirs = { chromiumCaches(env("LOCALAPPDATA")?.let { File(it, "Microsoft\\Edge\\User Data") }) }),
    CleanCategory("firefox", "Caché de Firefox", "Archivos temporales de navegación",
        dirs = { env("LOCALAPPDATA")?.let { File(it, "Mozilla\\Firefox\\Profiles") }?.listFiles()?.map { File(it, "cache2") }.orEmpty() }),
    CleanCategory("thumbs", "Miniaturas de Windows", "Se regeneran solas al abrir las carpetas",
        dirs = { listOfNotNull(env("LOCALAPPDATA")?.let { File(it, "Microsoft\\Windows\\Explorer") }) },
        match = { it.name.startsWith("thumbcache_") || it.name.startsWith("iconcache_") }, deleteDirs = false),
    CleanCategory("wer", "Informes de errores y volcados", "Reportes de fallos de Windows y CrashDumps",
        dirs = { listOfNotNull(env("LOCALAPPDATA")?.let { File(it, "Microsoft\\Windows\\WER") }, env("LOCALAPPDATA")?.let { File(it, "CrashDumps") }) }),
    CleanCategory("wupdate", "Descargas de Windows Update", "Instaladores ya aplicados (necesita ejecutar como administrador)", needsAdmin = true, defaultChecked = false,
        dirs = { listOfNotNull(env("SystemRoot")?.let { File(it, "SoftwareDistribution\\Download") }) }),
    CleanCategory("bin", "Papelera de reciclaje", "Vacía la papelera de todas las unidades (no se puede deshacer)", defaultChecked = false, isRecycleBin = true),
)

private fun sizeOf(c: CleanCategory): Long {
    if (c.isRecycleBin) {
        if (!isWindows) return 0L
        val out = runPowerShell("(New-Object -ComObject Shell.Application).NameSpace(10).Items() | ForEach-Object { \$_.Size } | Measure-Object -Sum | ForEach-Object { [int64]\$_.Sum }", 60)
        return out?.trim()?.lines()?.lastOrNull()?.trim()?.toLongOrNull() ?: 0L
    }
    return c.dirs().filter { it.exists() }.sumOf { d -> d.walkTopDown().filter { it.isFile && c.match(it) }.sumOf { f -> runCatching { f.length() }.getOrDefault(0L) } }
}

private fun clean(c: CleanCategory): Long {
    if (c.isRecycleBin) {
        val before = sizeOf(c)
        runPowerShell("Clear-RecycleBin -Force -ErrorAction SilentlyContinue", 120)
        return before
    }
    var freed = 0L
    for (dir in c.dirs()) {
        if (!dir.exists()) continue
        dir.walkBottomUp().forEach { f ->
            runCatching {
                if (f.isFile) { if (c.match(f)) { val len = f.length(); if (f.delete()) freed += len } }
                else if (c.deleteDirs && f != dir) f.delete()   // solo borra carpetas ya vacías
            }
        }
    }
    return freed
}

@Composable
fun DeepCleanScreen() {
    val scope = rememberCoroutineScope()
    val sizes = remember { mutableStateMapOf<String, Long>() }
    val checked = remember { mutableStateMapOf<String, Boolean>().apply { cleanCategories.forEach { put(it.id, it.defaultChecked) } } }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }

    fun scan() {
        busy = true; status = null
        scope.launch {
            withContext(Dispatchers.IO) { cleanCategories.forEach { sizes[it.id] = sizeOf(it) } }
            busy = false
        }
    }
    LaunchedEffect(Unit) { scan() }

    val total = cleanCategories.filter { checked[it.id] == true }.sumOf { sizes[it.id] ?: 0L }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header("Limpieza profunda", "Basura, caché y temporales de Windows")
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label("Recuperable con lo seleccionado")
                    Text(formatBytes(total), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Accent)
                    status?.let { Text(it, color = Success) }
                }
                if (busy) CircularProgressIndicator(Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                GhostBtn("Volver a analizar", { scan() }, enabled = !busy)
                Spacer(Modifier.width(10.dp))
                Btn("Limpiar", { confirm = true }, enabled = !busy && total > 0)
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            cleanCategories.forEach { c ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = checked[c.id] == true, onCheckedChange = { checked[c.id] = it })
                    Column(Modifier.weight(1f)) {
                        Text(c.name, fontWeight = FontWeight.SemiBold)
                        Muted(c.desc)
                    }
                    Text(if (sizes.containsKey(c.id)) formatBytes(sizes[c.id] ?: 0L) else "…", fontWeight = FontWeight.Bold)
                }
            }
        }
        Muted("Solo se borran archivos de estas carpetas conocidas. Los que estén en uso por otro programa se omiten sin causar problemas.")
    }

    if (confirm) ConfirmDialog(
        "¿Limpiar ahora?",
        "Se borrarán los archivos de las categorías marcadas (${formatBytes(total)}). Esta acción no se puede deshacer.",
        "Limpiar",
        onConfirm = {
            confirm = false; busy = true
            scope.launch {
                val freed = withContext(Dispatchers.IO) { cleanCategories.filter { checked[it.id] == true }.sumOf { clean(it) } }
                status = "Se liberaron ${formatBytes(freed)}"
                busy = false
                scan()
                status = "Se liberaron ${formatBytes(freed)}"
            }
        },
        onDismiss = { confirm = false },
    )
}
