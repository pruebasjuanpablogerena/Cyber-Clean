package com.cybercleaner.app.ui.audio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cybercleaner.app.data.converter.AudioFormat
import com.cybercleaner.app.data.converter.AudioToolMode
import com.cybercleaner.app.data.converter.EnhanceLevel
import com.cybercleaner.app.data.converter.EnhanceProfile
import com.cybercleaner.app.data.converter.SeparationStrength
import com.cybercleaner.app.ui.components.CyberScaffold
import com.cybercleaner.app.ui.components.GradientButton
import com.cybercleaner.app.ui.components.SectionTitle
import com.cybercleaner.app.ui.converter.ChipGroup
import com.cybercleaner.app.ui.converter.SettingsCard
import com.cybercleaner.app.ui.converter.SwitchRow
import com.cybercleaner.app.ui.converter.TaskCard
import com.cybercleaner.app.ui.theme.Accent
import com.cybercleaner.app.ui.theme.PanelBorder
import com.cybercleaner.app.ui.theme.PanelShape
import com.cybercleaner.app.util.formatBytes

private val OUTPUT_FORMATS = listOf(AudioFormat.MP3, AudioFormat.AAC, AudioFormat.FLAC, AudioFormat.WAV)
private val OUTPUT_KBPS = listOf(128, 192, 256, 320)
private val NON_VIDEO_CODECS = setOf("mjpeg", "png", "bmp", "gif")

@Composable
fun AudioStudioScreen(onBack: () -> Unit, vm: AudioStudioViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(ui.message) {
        ui.message?.let { snackbar.showSnackbar(it); vm.dismissMessage() }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> vm.pick(uri) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.start() }

    fun startWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.start()
    }

    val s = ui.settings
    val probe = ui.probe
    val realVideo = probe != null && probe.hasVideo && probe.videoCodec?.lowercase() !in NON_VIDEO_CODECS
    val outputIsVideo = s.mode == AudioToolMode.ENHANCE && realVideo && s.keepVideo
    val isSeparation = s.mode != AudioToolMode.ENHANCE

    CyberScaffold(title = "Estudio de audio", onBack = onBack, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1) Archivo
            item {
                SettingsCard {
                    OutlinedButton(
                        onClick = { picker.launch(arrayOf("audio/*", "video/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.AudioFile, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (ui.input == null) "Elegir canción, audio o video" else "Cambiar archivo")
                    }
                    ui.input?.let { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                if (m.sizeBytes > 0) {
                                    Text(formatBytes(m.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = vm::clearInput) { Icon(Icons.Rounded.Close, "Quitar") }
                        }
                        probe?.let {
                            val dur = if (it.durationMs > 0) " · ${it.durationMs / 60000}:${"%02d".format((it.durationMs / 1000) % 60)} min" else ""
                            val ch = it.channelLayout?.let { l -> " · $l" } ?: ""
                            Text("Análisis: ${it.audioCodec?.uppercase() ?: "sin audio"}$ch$dur",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // 2) Qué hacer
            item { SectionTitle("¿Qué quieres hacer?") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModeCard(Icons.Rounded.MicOff, AudioToolMode.INSTRUMENTAL, s.mode) { vm.updateSettings { st -> st.copy(mode = it) } }
                    ModeCard(Icons.Rounded.Mic, AudioToolMode.VOCALS, s.mode) { vm.updateSettings { st -> st.copy(mode = it) } }
                    ModeCard(Icons.Rounded.AutoAwesome, AudioToolMode.ENHANCE, s.mode) { vm.updateSettings { st -> st.copy(mode = it) } }
                }
            }

            // 3) Ajustes del modo elegido
            item {
                SettingsCard {
                    if (isSeparation) {
                        if (s.mode == AudioToolMode.INSTRUMENTAL) {
                            ChipGroup("Cuánta voz quitar", SeparationStrength.entries, s.strength, { it.label }) { v ->
                                vm.updateSettings { st -> st.copy(strength = v) }
                            }
                        }
                        Text(
                            "Se hace en tu móvil, sin IA ni internet, separando lo que está al centro del estéreo (donde suele ir la voz). " +
                                "Es una aproximación: rinde mejor en canciones estéreo con la voz centrada, puede quedar algo de eco de la voz " +
                                "y no funciona con grabaciones mono. El bajo y el bombo se conservan.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        ChipGroup("Tipo de audio", EnhanceProfile.entries, s.profile, { it.label }) { v ->
                            vm.updateSettings { st -> st.copy(profile = v) }
                        }
                        ChipGroup("Fuerza de la limpieza", EnhanceLevel.entries, s.level, { it.label }) { v ->
                            vm.updateSettings { st -> st.copy(level = v) }
                        }
                        if (realVideo) {
                            SwitchRow("Conservar el video (solo mejora el sonido)", s.keepVideo) { v ->
                                vm.updateSettings { st -> st.copy(keepVideo = v) }
                            }
                        }
                        Text(
                            "Quita ruido de fondo, repara recortes y chasquidos, aclara la voz y deja el volumen parejo. " +
                                "«Fuerte» además devuelve brillo a grabaciones apagadas o de teléfono. " +
                                "No puede reconstruir palabras que ya se perdieron del todo, y con demasiada fuerza la voz puede sonar metálica: " +
                                "prueba primero «Media».",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (!outputIsVideo) {
                        ChipGroup("Formato de salida", OUTPUT_FORMATS, s.format, { it.label }) { v ->
                            vm.updateSettings { st -> st.copy(format = v) }
                        }
                        if (s.format.lossy) {
                            ChipGroup("Calidad", OUTPUT_KBPS, s.kbps, { "$it kbps" }) { v ->
                                vm.updateSettings { st -> st.copy(kbps = v) }
                            }
                        }
                    } else {
                        Text("Se guardará un video MP4 con la imagen original y el audio mejorado.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                GradientButton(
                    text = "Procesar",
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = ui.input != null,
                    onClick = ::startWithPermission,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (tasks.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Cola y resultados", Modifier.weight(1f))
                        TextButton(onClick = vm::cancelAll) { Text("Cancelar") }
                        TextButton(onClick = vm::clearFinished) { Text("Limpiar") }
                    }
                }
                items(tasks.reversed(), key = { it.id }) { task -> TaskCard(task, context) }
                item {
                    Text("Los resultados se guardan en Música › CyberClean (o Películas › CyberClean si es un video).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ModeCard(icon: ImageVector, mode: AudioToolMode, current: AudioToolMode, onSelect: (AudioToolMode) -> Unit) {
    val selected = mode == current
    Card(
        onClick = { onSelect(mode) },
        shape = PanelShape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = if (selected) BorderStroke(1.5.dp, Accent) else PanelBorder,
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Accent.copy(alpha = if (selected) 0.25f else 0.14f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = Accent) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(mode.label, fontWeight = FontWeight.Bold)
                Text(mode.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = Accent)
        }
    }
}
