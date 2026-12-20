package com.cybercleaner.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import java.io.File
import javax.swing.UIManager

enum class Screen(val title: String, val subtitle: String, val icon: ImageVector, val accent: Color) {
    DASHBOARD("Panel", "", Icons.Rounded.Home, Accent),
    DEEP("Limpieza profunda", "Basura, caché y temporales de Windows", Icons.Rounded.CleaningServices, Accent),
    FILES("Archivos grandes", "Grandes y duplicados, con papelera", Icons.Rounded.FolderOpen, AccentSoft),
    PHOTOS("Galería inteligente", "Borrosas y repetidas, sin internet", Icons.Rounded.PhotoLibrary, Color(0xFF818CF8)),
    CONVERTER("Convertidor", "H.265, MP3 320 kbps, fotos", Icons.Rounded.Transform, Accent),
    AUDIO("Estudio de audio", "Quita voz, aísla la voz, mejora", Icons.Rounded.GraphicEq, Gold),
    PROCESSES("RAM y programas", "Libera memoria, cierra programas", Icons.Rounded.Memory, Success),
}

@Composable
fun App() {
    val app = remember { AppState() }
    var screen by remember { mutableStateOf(Screen.DASHBOARD) }
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(230.dp).fillMaxHeight().background(Color(0xFF0A111C)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("CYBERCLEAN", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Accent, letterSpacing = 2.sp, modifier = Modifier.padding(10.dp))
            Screen.entries.forEach { s ->
                val sel = s == screen
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (sel) s.accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { screen = s }.padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(s.icon, null, tint = if (sel) s.accent else Color(0xFF94A3B8))
                    Text(s.title, color = if (sel) Color.White else Color(0xFFB6C2D2), fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                }
            }
            Spacer(Modifier.weight(1f))
            Text("Versión PC 1.0", fontSize = 11.sp, color = Color(0xFF64748B), modifier = Modifier.padding(10.dp))
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            when (screen) {
                Screen.DASHBOARD -> DashboardScreen { screen = it }
                Screen.DEEP -> DeepCleanScreen()
                Screen.FILES -> FilesScreen()
                Screen.PHOTOS -> PhotosScreen()
                Screen.CONVERTER -> ConverterScreen(app)
                Screen.AUDIO -> AudioStudioScreen(app)
                Screen.PROCESSES -> ProcessesScreen()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(onNavigate: (Screen) -> Unit) {
    var ram by remember { mutableStateOf(ramInfo()) }
    LaunchedEffect(Unit) { while (true) { ram = ramInfo(); delay(3000) } }
    val disks = remember { File.listRoots().filter { it.totalSpace > 0 } }
    val (total, free) = ram
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Header("CyberClean", "Limpieza inteligente · todo funciona en tu PC, sin internet")
        Panel(Modifier.fillMaxWidth()) {
            Label("Estado del equipo")
            Spacer(Modifier.height(10.dp))
            Text("Memoria RAM · ${formatBytes(total - free)} de ${formatBytes(total)}", fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(progress = { if (total > 0) ((total - free).toFloat() / total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
            disks.forEach { d ->
                val used = d.totalSpace - d.usableSpace
                Spacer(Modifier.height(8.dp))
                Text("Disco ${d.path} · ${formatBytes(used)} usados de ${formatBytes(d.totalSpace)} (libres ${formatBytes(d.usableSpace)})", fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(progress = { (used.toFloat() / d.totalSpace).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Screen.entries.filter { it != Screen.DASHBOARD }.forEach { s ->
                Column(
                    Modifier.width(260.dp).clip(PanelShape).background(s.accent.copy(alpha = 0.07f))
                        .border(1.dp, s.accent.copy(alpha = 0.3f), PanelShape).clickable { onNavigate(s) }.padding(18.dp),
                ) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(s.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(s.icon, null, tint = s.accent)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(s.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Muted(s.subtitle)
                }
            }
        }
    }
}

fun main() {
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "CyberClean",
            state = rememberWindowState(size = DpSize(1240.dp, 800.dp)),
        ) { CyberTheme { App() } }
    }
}
