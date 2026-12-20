package com.cybercleaner.app.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cybercleaner.app.data.repository.AppPermission
import com.cybercleaner.app.domain.model.PhotoAnalysisState
import com.cybercleaner.app.domain.model.ReclaimEntry
import com.cybercleaner.app.domain.model.ScanSummary
import com.cybercleaner.app.ui.components.CircularGauge
import com.cybercleaner.app.ui.components.GradientButton
import com.cybercleaner.app.ui.components.QuickAccessCard
import com.cybercleaner.app.ui.components.SectionTitle
import com.cybercleaner.app.ui.navigation.Routes
import com.cybercleaner.app.ui.permissions.OnResumeEffect
import com.cybercleaner.app.ui.theme.Accent
import com.cybercleaner.app.ui.theme.AccentSoft
import com.cybercleaner.app.ui.theme.Gold
import com.cybercleaner.app.ui.theme.AccentProgressBar
import com.cybercleaner.app.ui.theme.ButtonShape
import com.cybercleaner.app.ui.theme.Indigo
import com.cybercleaner.app.ui.theme.AccentDeep
import com.cybercleaner.app.ui.theme.Orbitron
import com.cybercleaner.app.ui.theme.PanelBorder
import com.cybercleaner.app.ui.theme.PanelShape
import com.cybercleaner.app.ui.theme.RadarSweep
import com.cybercleaner.app.ui.theme.accentGlow
import com.cybercleaner.app.ui.theme.appear
import com.cybercleaner.app.util.formatBytes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.cybercleaner.app.ui.theme.Warning
import com.cybercleaner.app.ui.theme.AccentMid
import androidx.compose.material.icons.rounded.GraphicEq

private data class NextStep(val title: String, val detail: String, val accent: Color, val route: String?, val action: String)

@Composable
fun DashboardScreen(onNavigate: (String) -> Unit, viewModel: DashboardViewModel = hiltViewModel()) {
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val scan by viewModel.scan.collectAsStateWithLifecycle()
    val photoState by viewModel.photoState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val totalReclaimed by viewModel.totalReclaimed.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()

    OnResumeEffect { viewModel.refreshPermissions() }

    val granted = AppPermission.entries.count { permissions.isGranted(it) }
    val totalPermissions = AppPermission.entries.size
    val summary = (scan as? ScanUiState.Done)?.summary
    val photoBytes = (photoState as? PhotoAnalysisState.Done)?.result?.reclaimableBytes ?: 0L

    val nextStep: NextStep = when {
        granted < totalPermissions -> NextStep(
            "Completa los permisos", "Faltan ${totalPermissions - granted}: sin ellos algunas funciones no pueden analizar tu teléfono.",
            Warning, Routes.PERMISSIONS, "Revisar",
        )
        summary == null -> NextStep(
            "Haz tu primer análisis", "Detecta basura, fotos repetidas y archivos pesados con un solo toque.",
            Accent, null, "Analizar",
        )
        summary.junkBytes >= photoBytes && summary.junkBytes > 50L * 1024 * 1024 -> NextStep(
            "Limpia la basura: ${formatBytes(summary.junkBytes)}", "Es lo que más espacio te libera ahora mismo.",
            Accent, Routes.DEEP_CLEAN, "Limpiar",
        )
        photoBytes > 50L * 1024 * 1024 -> NextStep(
            "Revisa tus fotos: ${formatBytes(photoBytes)}", "Hay fotos repetidas o de mala calidad que puedes borrar con seguridad.",
            AccentSoft, Routes.PHOTOS, "Revisar",
        )
        summary.videoBytes > 0 -> NextStep(
            "Revisa tus videos: ${formatBytes(summary.videoBytes)}", "Previsualízalos y comprime o borra los más pesados.",
            Accent, Routes.MEDIA, "Abrir",
        )
        else -> NextStep("Todo en orden", "No hay nada importante que limpiar ahora.", Accent, null, "Re-analizar")
    }

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Box(Modifier.appear(0)) { Header() } }

            diagnostics?.let { report ->
                item { DiagnosticsCard(report, onDismiss = viewModel::dismissDiagnostics) }
            }

            // Panel principal: medidores + botón de análisis
            item {
                Box(Modifier.appear(80)) {
                    Card(
                        shape = PanelShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = PanelBorder,
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                                val storage = metrics.storage
                                val ram = metrics.ram
                                val diskPct by animateIntAsState(((storage?.usedFraction ?: 0f) * 100).toInt(), tween(1300), label = "diskPct")
                                val ramPct by animateIntAsState(((ram?.usedFraction ?: 0f) * 100).toInt(), tween(1300), label = "ramPct")
                                CircularGauge(
                                    fraction = storage?.usedFraction ?: 0f,
                                    title = "Almacenamiento",
                                    valueLabel = "$diskPct%",
                                    caption = if (storage != null) "${formatBytes(storage.usedBytes)} / ${formatBytes(storage.totalBytes)}" else "Calculando…",
                                    colorA = AccentDeep, colorB = Accent,
                                )
                                CircularGauge(
                                    fraction = ram?.usedFraction ?: 0f,
                                    title = "Memoria RAM",
                                    valueLabel = "$ramPct%",
                                    caption = if (ram != null) "${formatBytes(ram.usedBytes)} / ${formatBytes(ram.totalBytes)}" else "Calculando…",
                                    colorA = AccentDeep, colorB = Accent,
                                )
                            }
                            GradientButton(
                                text = if (scan is ScanUiState.Scanning) "Escaneando…" else "Análisis inteligente · 1 toque",
                                icon = Icons.Rounded.AutoAwesome,
                                enabled = scan !is ScanUiState.Scanning,
                                pulse = scan !is ScanUiState.Scanning,
                                onClick = viewModel::startSmartScan,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item {
                AnimatedContent(targetState = scan, label = "scan", modifier = Modifier.animateContentSize()) { state ->
                    when (state) {
                        ScanUiState.Idle -> Unit
                        is ScanUiState.Scanning -> ScanningCard(state.step)
                        is ScanUiState.Done -> ScanSummaryCard(state.summary, photoState, onNavigate)
                    }
                }
            }

            // Siguiente paso recomendado
            item {
                Box(Modifier.appear(140)) {
                    NextStepCard(nextStep) {
                        val route = nextStep.route
                        if (route != null) onNavigate(route) else viewModel.startSmartScan()
                    }
                }
            }

            item { SectionTitle("Módulos") }
            item {
                Row(Modifier.appear(200), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickAccessCard(Icons.Rounded.CleaningServices, "Limpieza profunda", "Basura, caché y temporales",
                        { onNavigate(Routes.DEEP_CLEAN) }, Modifier.weight(1f), accent = Accent,
                        badge = summary?.takeIf { it.allFilesGranted && it.junkBytes > 0 }?.let { formatBytes(it.junkBytes) })
                    QuickAccessCard(Icons.Rounded.PhotoLibrary, "Galería inteligente", "Borrosas y repetidas, con IA",
                        { onNavigate(Routes.PHOTOS) }, Modifier.weight(1f), accent = AccentSoft,
                        badge = when (photoState) {
                            is PhotoAnalysisState.Running -> "…"
                            is PhotoAnalysisState.Done -> formatBytes(photoBytes)
                            else -> null
                        })
                }
            }
            item {
                Row(Modifier.appear(240), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickAccessCard(Icons.Rounded.AutoFixHigh, "Borrador mágico", "Quita personas u objetos con IA",
                        { onNavigate(Routes.ERASER) }, Modifier.weight(1f), accent = AccentSoft)
                    QuickAccessCard(Icons.Rounded.VideoLibrary, "Videos y archivos", "Previsualiza todo antes de borrar",
                        { onNavigate(Routes.MEDIA) }, Modifier.weight(1f), accent = Accent,
                        badge = summary?.takeIf { it.largeBytes > 0 }?.let { formatBytes(it.largeBytes) })
                }
            }
            item {
                Row(Modifier.appear(280), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickAccessCard(Icons.Rounded.Transform, "Convertidor", "H.265, MP3 320 kbps, fotos",
                        { onNavigate(Routes.CONVERTER) }, Modifier.weight(1f), accent = AccentSoft)
                    QuickAccessCard(Icons.Rounded.GraphicEq, "Estudio de audio", "Quita voz, aísla la voz, mejora",
                        { onNavigate(Routes.AUDIO) }, Modifier.weight(1f), accent = Accent, badge = "NUEVO")
                }
            }
            item {
                Row(Modifier.appear(300), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickAccessCard(Icons.Rounded.Memory, "RAM y apps", "Libera memoria, desinstala",
                        { onNavigate(Routes.RAM) }, Modifier.weight(1f), accent = AccentSoft,
                        badge = metrics.ram?.let { "${(it.usedFraction * 100).toInt()}%" })
                    QuickAccessCard(Icons.Rounded.SmartToy, "Asistente IA", "Tu plan de limpieza",
                        { onNavigate(Routes.ASSISTANT) }, Modifier.weight(1f), accent = Accent)
                }
            }
            item {
                Row(Modifier.appear(320), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickAccessCard(Icons.Rounded.Security, "Permisos", "Revisa y concede accesos",
                        { onNavigate(Routes.PERMISSIONS) }, Modifier.weight(1f), accent = AccentSoft,
                        badge = "$granted/$totalPermissions")
                    Spacer(Modifier.weight(1f))
                }
            }

            item { Box(Modifier.appear(380)) { RankCard(totalReclaimed) } }
            item { Box(Modifier.appear(440)) { ReclaimedHistoryCard(history, totalReclaimed) } }
            item { PrivacyNote() }
        }
    }
}

// ───────────────────────── Cabecera ─────────────────────────

@Composable
private fun Header() {
    val transition = rememberInfiniteTransition(label = "header")
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin")
    val shift by transition.animateFloat(0f, 500f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse), label = "shift")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 3.dp.toPx()
                val inset = stroke
                val arc = Size(size.width - inset * 2, size.height - inset * 2)
                rotate(spin, pivot = center) {
                    drawArc(Accent, 0f, 95f, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(AccentSoft, 180f, 95f, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(AccentDeep, Accent))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Security, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                "CYBERCLEAN",
                style = TextStyle(
                    fontFamily = Orbitron, fontWeight = FontWeight.Black, fontSize = 24.sp, letterSpacing = 2.sp,
                    brush = Brush.linearGradient(
                        listOf(Color.White, Accent, Color.White, AccentSoft),
                        start = Offset(shift, 0f), end = Offset(shift + 420f, 0f), tileMode = TileMode.Mirror,
                    ),
                ),
            )
            Text("LIMPIEZA INTELIGENTE · IA OFFLINE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ───────────────────────── Siguiente paso ─────────────────────────

@Composable
private fun NextStepCard(step: NextStep, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = PanelShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = PanelBorder,
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 4.dp, height = 44.dp).clip(RoundedCornerShape(2.dp)).background(step.accent))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("SIGUIENTE PASO", style = MaterialTheme.typography.labelSmall, color = step.accent)
                Text(step.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(step.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = step.accent)
                Text(step.action.uppercase(), style = MaterialTheme.typography.labelSmall, color = step.accent)
            }
        }
    }
}

// ───────────────────────── Rango ─────────────────────────

private data class Rank(val level: Int, val name: String, val from: Long, val to: Long?)

private const val GB = 1024L * 1024 * 1024
private val RANKS = listOf(
    Rank(1, "Recluta", 0, GB / 2),
    Rank(2, "Limpiador", GB / 2, 2 * GB),
    Rank(3, "Cazador de basura", 2 * GB, 10 * GB),
    Rank(4, "Maestro del espacio", 10 * GB, 30 * GB),
    Rank(5, "Guardián cibernético", 30 * GB, 100 * GB),
    Rank(6, "Leyenda", 100 * GB, null),
)

/** Sistema de rangos: cada byte liberado es XP. */
@Composable
private fun RankCard(totalBytes: Long) {
    val rank = RANKS.last { totalBytes >= it.from }
    val next = RANKS.firstOrNull { it.level == rank.level + 1 }
    val progress = if (rank.to == null) 1f else ((totalBytes - rank.from).toFloat() / (rank.to - rank.from)).coerceIn(0f, 1f)
    Card(
        shape = PanelShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = PanelBorder,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(54.dp).accentGlow(Gold, RoundedCornerShape(16.dp), 1.dp, 8.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(AccentDeep.copy(alpha = 0.7f), Indigo.copy(alpha = 0.7f)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("NIV", style = MaterialTheme.typography.labelSmall, color = Gold)
                        Text("${rank.level}", style = MaterialTheme.typography.titleLarge.copy(fontFamily = Orbitron), fontWeight = FontWeight.Black)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(rank.name.uppercase(), style = MaterialTheme.typography.titleLarge, color = Gold)
                    Text(
                        "XP  ${formatBytes(totalBytes)}" + (rank.to?.let { " / ${formatBytes(it)}" } ?: "  ·  RANGO MÁXIMO"),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AccentProgressBar(progress, Modifier.fillMaxWidth(), color = Gold, colorStart = Gold.copy(alpha = 0.55f))
            if (next != null) {
                Text(
                    "Libera ${formatBytes(rank.to!! - totalBytes)} más para ascender a «${next.name}»",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text("Has alcanzado la cima. Eres una leyenda.", style = MaterialTheme.typography.bodySmall, color = Gold)
            }
        }
    }
}

// ───────────────────────── Escaneo y resumen ─────────────────────────

@Composable
private fun ScanningCard(step: String) {
    Card(
        shape = PanelShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = PanelBorder,
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            RadarSweep()
            Spacer(Modifier.width(16.dp))
            Column {
                Text("ESCANEANDO SISTEMA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Accent)
                Text(step, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ScanSummaryCard(summary: ScanSummary, photoState: PhotoAnalysisState, onNavigate: (String) -> Unit) {
    val photoBytes = (photoState as? PhotoAnalysisState.Done)?.result?.reclaimableBytes ?: 0L
    val total = summary.junkBytes + photoBytes
    val animatedTotal by animateFloatAsState(total.toFloat(), tween(1200), label = "total")
    Card(
        shape = PanelShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = PanelBorder,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("RECUPERABLE AHORA", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                formatBytes(animatedTotal.toLong()),
                style = TextStyle(
                    fontFamily = Orbitron, fontWeight = FontWeight.Black, fontSize = 34.sp,
                    brush = Brush.horizontalGradient(listOf(Accent, AccentSoft)),
                ),
            )

            SummaryRow(Icons.Rounded.CleaningServices, "Basura y temporales",
                if (summary.allFilesGranted) "${summary.junkCount} elementos" else "Requiere acceso a todos los archivos",
                formatBytes(summary.junkBytes), Accent) { onNavigate(Routes.DEEP_CLEAN) }

            val photoDetail: String
            val photoValue: String
            when (photoState) {
                is PhotoAnalysisState.Running -> {
                    photoDetail = if (photoState.total > 0) "${photoState.phase} · ${photoState.done}/${photoState.total}" else photoState.phase
                    photoValue = "…"
                }
                is PhotoAnalysisState.Done -> {
                    photoDetail = "${photoState.result.groups.size} grupos repetidos · ${photoState.result.blurryPhotos.size} de mala calidad"
                    photoValue = formatBytes(photoState.result.reclaimableBytes)
                }
                is PhotoAnalysisState.Error -> { photoDetail = "Error: ${photoState.message}"; photoValue = "—" }
                PhotoAnalysisState.Idle -> { photoDetail = "Elige carpetas en Galería inteligente"; photoValue = "—" }
            }
            SummaryRow(Icons.Rounded.PhotoLibrary, "Fotos (IA local)", photoDetail, photoValue, AccentSoft) { onNavigate(Routes.PHOTOS) }

            SummaryRow(Icons.Rounded.VideoLibrary, "Videos", "${summary.videoCount} videos", formatBytes(summary.videoBytes), Accent) { onNavigate(Routes.MEDIA) }
            SummaryRow(Icons.Rounded.Storage, "Archivos de más de 50 MB", "${summary.largeCount} archivos", formatBytes(summary.largeBytes), AccentSoft) { onNavigate(Routes.MEDIA) }
            SummaryRow(Icons.Rounded.Description, "Documentos y descargas", "${summary.docCount} archivos", formatBytes(summary.docBytes), Accent) { onNavigate(Routes.MEDIA) }
        }
    }
}

@Composable
private fun SummaryRow(icon: ImageVector, title: String, detail: String, value: String, accent: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(ButtonShape).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
    }
}

// ───────────────────────── Historial ─────────────────────────

@Composable
private fun ReclaimedHistoryCard(entries: List<ReclaimEntry>, total: Long) {
    Card(
        shape = PanelShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = PanelBorder,
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, null, tint = Accent)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("ESPACIO RECUPERADO", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Total acumulado: ${formatBytes(total)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            ReclaimedChart(entries)
        }
    }
}

@Composable
private fun ReclaimedChart(entries: List<ReclaimEntry>) {
    val days = remember(entries) {
        val cal = Calendar.getInstance()
        val formatter = SimpleDateFormat("EEE", Locale.getDefault())
        (6 downTo 0).map { back ->
            val start = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -back)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val from = start.timeInMillis
            val to = from + 24L * 3600 * 1000
            formatter.format(Date(from)).take(3).uppercase() to entries.filter { it.timestamp in from until to }.sumOf { it.bytes }
        }
    }
    val max = (days.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)

    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val progress by animateFloatAsState(if (started) 1f else 0f, tween(1000), label = "bars")
    val barBrush = Brush.verticalGradient(listOf(Accent, AccentDeep))

    Column {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            for (i in 1..3) {
                val y = size.height * i / 4f
                drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            val slot = size.width / days.size
            val barWidth = slot * 0.5f
            days.forEachIndexed { i, (_, bytes) ->
                val x = i * slot + (slot - barWidth) / 2
                drawRoundRect(Color.White.copy(alpha = 0.05f), Offset(x, 0f), Size(barWidth, size.height), CornerRadius(8f, 8f))
                val h = size.height * (bytes.toFloat() / max) * progress
                if (h > 0f) {
                    drawRoundRect(Accent.copy(alpha = 0.22f), Offset(x - 3f, size.height - h - 3f), Size(barWidth + 6f, h + 6f), CornerRadius(10f, 10f))
                    drawRoundRect(barBrush, Offset(x, size.height - h), Size(barWidth, h), CornerRadius(8f, 8f))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            days.forEach { (label, _) ->
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PrivacyNote() {
    Text(
        "Todo el análisis (IA incluida) ocurre en tu dispositivo. CyberClean no sube tus fotos ni archivos a ningún servidor.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DiagnosticsCard(report: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Card(
        shape = PanelShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = PanelBorder,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("LA APP SE CERRÓ INESPERADAMENTE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer)
            Text(report.take(900), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("CyberClean diagnóstico", report))
                }) { Text("COPIAR") }
                TextButton(onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                        .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, report)
                    context.startActivity(android.content.Intent.createChooser(send, "Compartir diagnóstico")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("COMPARTIR") }
                TextButton(onClick = onDismiss) { Text("DESCARTAR") }
            }
        }
    }
}
