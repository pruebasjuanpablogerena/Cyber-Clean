package com.cybercleaner.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.management.ManagementFactory

data class ProcGroup(val name: String, val memBytes: Long, val pids: List<Int>)

private val PROTECTED = setOf(
    "system", "system idle process", "registry", "memory compression", "smss.exe", "csrss.exe", "wininit.exe", "winlogon.exe",
    "services.exe", "lsass.exe", "svchost.exe", "dwm.exe", "explorer.exe", "fontdrvhost.exe", "sihost.exe", "taskhostw.exe",
    "ctfmon.exe", "searchhost.exe", "startmenuexperiencehost.exe", "shellexperiencehost.exe", "runtimebroker.exe",
    "securityhealthservice.exe", "msmpeng.exe", "cyberclean.exe", "java.exe", "javaw.exe", "conhost.exe", "tasklist.exe",
)

fun ramInfo(): Pair<Long, Long> = runCatching {
    val os = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
    os.totalMemorySize to os.freeMemorySize
}.getOrDefault(0L to 0L)

private fun listProcesses(): List<ProcGroup> {
    if (!isWindows) return emptyList()
    return runCatching {
        val p = ProcessBuilder("tasklist", "/FO", "CSV", "/NH").redirectErrorStream(true).start()
        val text = p.inputStream.readBytes().toString(java.nio.charset.Charset.forName(System.getProperty("sun.jnu.encoding") ?: "UTF-8"))
        p.waitFor()
        val rx = Regex("\"([^\"]*)\"")
        text.lines().mapNotNull { line ->
            val f = rx.findAll(line).map { it.groupValues[1] }.toList()
            if (f.size < 5) null else Triple(f[0], f[1].toIntOrNull() ?: return@mapNotNull null, f[4].filter { it.isDigit() }.toLongOrNull()?.times(1024) ?: 0L)
        }.groupBy { it.first }.map { (n, v) -> ProcGroup(n, v.sumOf { it.third }, v.map { it.second }) }.sortedByDescending { it.memBytes }
    }.getOrDefault(emptyList())
}

@Composable
fun ProcessesScreen() {
    val scope = rememberCoroutineScope()
    var procs by remember { mutableStateOf<List<ProcGroup>>(emptyList()) }
    var ram by remember { mutableStateOf(ramInfo()) }
    var target by remember { mutableStateOf<ProcGroup?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        val (p, r) = withContext(Dispatchers.IO) { listProcesses() to ramInfo() }
        procs = p; ram = r
    }
    LaunchedEffect(Unit) { while (true) { refresh(); delay(5000) } }

    val (total, free) = ram
    val used = total - free

    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Header("RAM y programas", "Ve qué consume memoria y cierra lo que no necesites")
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label("Memoria en uso")
                    Text("${formatBytes(used)} de ${formatBytes(total)}", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Accent)
                    message?.let { Text(it, color = Success) }
                }
                GhostBtn("Actualizar", { scope.launch { refresh() } })
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(progress = { if (total > 0) (used.toFloat() / total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth())
        }
        if (!isWindows) Banner("La lista de programas solo está disponible en Windows.")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(procs.take(80)) { g ->
                Panel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(g.name, fontWeight = FontWeight.SemiBold)
                            Muted(if (g.pids.size > 1) "${g.pids.size} procesos" else "1 proceso")
                        }
                        Text(formatBytes(g.memBytes), fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 14.dp))
                        if (g.name.lowercase() in PROTECTED) Muted("Del sistema") else GhostBtn("Cerrar", { target = g })
                    }
                }
            }
        }
    }

    target?.let { g ->
        ConfirmDialog(
            "¿Cerrar ${g.name}?",
            "Se cerrará el programa y podrías perder lo que no hayas guardado en él.",
            "Cerrar",
            onConfirm = {
                target = null
                scope.launch {
                    withContext(Dispatchers.IO) { g.pids.forEach { runCatching { ProcessBuilder("taskkill", "/F", "/PID", it.toString()).start().waitFor() } } }
                    message = "Se cerró ${g.name}"
                    delay(800); refresh()
                }
            },
            onDismiss = { target = null },
        )
    }
}
