package com.cybercleaner.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private fun defaultDir(sub: String) = File(userHome, sub + File.separator + "CyberClean")

@Composable
fun QueuePanel(queue: JobQueue, outDir: File, onPickOutDir: () -> Unit, startLabel: String, onStart: () -> Unit) {
    Panel(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("COLA DE ARCHIVOS", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            GhostBtn("Añadir archivos", { queue.add(pickFiles("Elige uno o varios archivos")) })
            if (queue.tasks.any { it.state != TaskState.QUEUED && it.state != TaskState.RUNNING }) GhostBtn("Limpiar lista", { queue.clearFinished() })
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Muted("Guardar en: ${outDir.absolutePath}", Modifier.weight(1f))
            GhostBtn("Cambiar", onPickOutDir, enabled = !queue.running)
            GhostBtn("Abrir", { outDir.mkdirs(); openFolder(outDir) })
        }
        Spacer(Modifier.height(10.dp))
        if (queue.tasks.isEmpty()) Muted("Añade archivos con el botón de arriba.")
        queue.tasks.toList().forEach { t -> TaskRow(queue, t); Spacer(Modifier.height(8.dp)) }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(startLabel, onStart, enabled = !queue.running && queue.tasks.any { it.state == TaskState.QUEUED })
            if (queue.running) Btn("Cancelar", { queue.cancel() }, danger = true)
        }
    }
}

@Composable
private fun TaskRow(queue: JobQueue, t: TaskItem) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(t.input.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                val status = when (t.state) {
                    TaskState.QUEUED -> "En cola · ${formatBytes(t.inputBytes)}"
                    TaskState.RUNNING -> "Procesando… ${(t.progress * 100).toInt()} %"
                    TaskState.DONE -> "Listo · ${formatBytes(t.inputBytes)} → ${formatBytes(t.output?.length() ?: 0L)}"
                    TaskState.FAILED -> "Error: ${t.error ?: "desconocido"}"
                    TaskState.CANCELLED -> "Cancelado"
                }
                Text(status, fontSize = 12.sp, color = when (t.state) {
                    TaskState.DONE -> Success; TaskState.FAILED -> Danger; else -> androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                })
            }
            t.output?.let { o -> if (t.state == TaskState.DONE) GhostBtn("Mostrar", { openFolder(o) }) }
            if (t.state != TaskState.RUNNING) GhostBtn("Quitar", { queue.remove(t) })
        }
        if (t.state == TaskState.RUNNING) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(progress = { t.progress }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun ConverterScreen(app: AppState) {
    val tabs = listOf("Video", "Audio", "Imagen")
    val kindDir = listOf("Videos", "Music", "Pictures")[app.convTab]
    val outDir = app.convOutDir ?: defaultDir(kindDir)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header("Convertidor", "Video, audio e imágenes con FFmpeg: H.265, MP3 320 kbps, tamaño objetivo…")
        if (!Engine.available) Banner("No se encontró FFmpeg. Instala la versión completa de CyberClean (incluye ffmpeg.exe) o agrega ffmpeg al PATH.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tabs.forEachIndexed { i, n -> Choice(n, app.convTab == i) { app.convTab = i } }
        }
        when (app.convTab) {
            0 -> VideoPanel(app)
            1 -> AudioPanel(app)
            else -> ImagePanel(app)
        }
        QueuePanel(
            app.converterQueue, outDir,
            onPickOutDir = { pickFolder("Carpeta de destino", outDir.takeIf { it.exists() })?.let { app.convOutDir = it } },
            startLabel = "Convertir",
            onStart = {
                val spec = when (app.convTab) { 0 -> Spec.Video(app.videoS); 1 -> Spec.Audio(app.audioS); else -> Spec.Image(app.imageS) }
                app.converterQueue.start(spec, outDir)
            },
        )
    }
}

@Composable
private fun VideoPanel(app: AppState) {
    val s = app.videoS
    fun upd(n: VideoSettings) { app.videoS = n.normalized() }
    Panel(Modifier.fillMaxWidth()) {
        Text("AJUSTES DE VIDEO", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Label("Objetivos rápidos")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostBtn("WhatsApp ≤16 MB", { upd(s.copy(container = VideoContainer.MP4, codec = VideoCodec.H264, rateMode = RateMode.TARGET_SIZE, targetSizeMb = 16, resolution = ResolutionCap.P720, keepAudio = true, audioKbps = 96)) })
            GhostBtn("Correo ≤25 MB", { upd(s.copy(container = VideoContainer.MP4, codec = VideoCodec.H264, rateMode = RateMode.TARGET_SIZE, targetSizeMb = 25, resolution = ResolutionCap.P720, keepAudio = true, audioKbps = 96)) })
            GhostBtn("Archivar (H.265)", { upd(s.copy(container = VideoContainer.MP4, codec = VideoCodec.H265, rateMode = RateMode.QUALITY, quality = QualityPreset.BALANCED, speed = EncodeSpeed.BEST, resolution = ResolutionCap.ORIGINAL)) })
            GhostBtn("Máxima calidad", { upd(s.copy(container = VideoContainer.MP4, codec = VideoCodec.H264, rateMode = RateMode.QUALITY, quality = QualityPreset.HIGH, resolution = ResolutionCap.ORIGINAL)) })
        }
        ChoiceRow("Formato", VideoContainer.entries, s.container, { it.label }) { upd(s.copy(container = it)) }
        ChoiceRow("Códec", VideoCodec.entries, s.codec, { it.label }) { upd(s.copy(codec = it)) }
        ChoiceRow("Resolución máxima", ResolutionCap.entries, s.resolution, { it.label }) { upd(s.copy(resolution = it)) }
        ChoiceRow("Fotogramas por segundo", listOf<Int?>(null) + VideoSettings.FPS_OPTIONS, s.fps, { it?.toString() ?: "Original" }) { upd(s.copy(fps = it)) }
        ChoiceRow("Control de tamaño", RateMode.entries, s.rateMode, { it.label }) { upd(s.copy(rateMode = it)) }
        when (s.rateMode) {
            RateMode.QUALITY -> {
                ChoiceRow("Calidad", QualityPreset.entries, s.quality, { it.label }) { upd(s.copy(quality = it)) }
                ChoiceRow("Velocidad de compresión", EncodeSpeed.entries, s.speed, { it.label }) { upd(s.copy(speed = it)) }
            }
            RateMode.BITRATE -> SliderRow("Bitrate de video", s.videoKbps.toFloat(), 500f..50000f, "${s.videoKbps} kbps") { upd(s.copy(videoKbps = it.toInt())) }
            RateMode.TARGET_SIZE -> SliderRow("Tamaño final aproximado", s.targetSizeMb.toFloat(), 1f..2000f, "${s.targetSizeMb} MB") { upd(s.copy(targetSizeMb = it.toInt())) }
        }
        SwitchRow("Conservar el audio", s.keepAudio) { upd(s.copy(keepAudio = it)) }
        if (s.keepAudio) SliderRow("Calidad del audio", s.audioKbps.toFloat(), 64f..320f, "${s.audioKbps} kbps") { upd(s.copy(audioKbps = it.toInt())) }
    }
}

@Composable
private fun AudioPanel(app: AppState) {
    val s = app.audioS
    Panel(Modifier.fillMaxWidth()) {
        Text("AJUSTES DE AUDIO", fontWeight = FontWeight.Bold)
        Muted("Sirve para extraer el sonido de un video o convertir entre formatos.")
        ChoiceRow("Formato", AudioFormat.entries, s.format, { it.label }) { app.audioS = s.copy(format = it) }
        if (s.format.lossy) ChoiceRow("Calidad", AudioSettings.BITRATES, s.kbps, { "$it kbps" }) { app.audioS = s.copy(kbps = it) }
        ChoiceRow("Frecuencia", listOf<Int?>(null, 44100, 48000), s.sampleRateHz, { it?.let { h -> "$h Hz" } ?: "Original" }) { app.audioS = s.copy(sampleRateHz = it) }
        SwitchRow("Mono", s.mono) { app.audioS = s.copy(mono = it) }
        SwitchRow("Normalizar volumen", s.normalize) { app.audioS = s.copy(normalize = it) }
    }
}

@Composable
private fun ImagePanel(app: AppState) {
    val s = app.imageS
    Panel(Modifier.fillMaxWidth()) {
        Text("AJUSTES DE IMAGEN", fontWeight = FontWeight.Bold)
        Muted("Al guardar se eliminan los metadatos (incluida la ubicación GPS).")
        ChoiceRow("Formato", ImageFormat.entries, s.format, { it.label }) { app.imageS = s.copy(format = it) }
        ChoiceRow("Lado mayor", listOf<Int?>(null, 3840, 2560, 1920, 1280, 1080, 720), s.maxSide, { it?.let { p -> "$p px" } ?: "Original" }) { app.imageS = s.copy(maxSide = it) }
        if (s.format != ImageFormat.PNG) SliderRow("Calidad", s.quality.toFloat(), 30f..100f, "${s.quality} %") { app.imageS = s.copy(quality = it.toInt()) }
    }
}

// ───────────────────────── Estudio de audio ─────────────────────────

@Composable
fun AudioStudioScreen(app: AppState) {
    val s = app.toolS
    val outDir = app.toolOutDir ?: defaultDir("Music")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Header("Estudio de audio", "Quita la voz, aísla la voz o mejora el audio de canciones, videos y grabaciones")
        if (!Engine.available) Banner("No se encontró FFmpeg. Instala la versión completa de CyberClean (incluye ffmpeg.exe).")
        Panel(Modifier.fillMaxWidth()) {
            ChoiceRow("Modo", AudioToolMode.entries, s.mode, { it.label }) { app.toolS = s.copy(mode = it) }
            Muted(s.mode.hint)
            when (s.mode) {
                AudioToolMode.INSTRUMENTAL -> ChoiceRow("Fuerza", SeparationStrength.entries, s.strength, { it.label }) { app.toolS = s.copy(strength = it) }
                AudioToolMode.VOCALS -> Unit
                AudioToolMode.ENHANCE -> {
                    ChoiceRow("Tipo de audio", EnhanceProfile.entries, s.profile, { it.label }) { app.toolS = s.copy(profile = it) }
                    ChoiceRow("Intensidad", EnhanceLevel.entries, s.level, { it.label }) { app.toolS = s.copy(level = it) }
                    SwitchRow("Si es un video, conservar la imagen", s.keepVideo) { app.toolS = s.copy(keepVideo = it) }
                }
            }
            ChoiceRow("Formato de salida", AudioFormat.entries, s.format, { it.label }) { app.toolS = s.copy(format = it) }
            if (s.format.lossy) ChoiceRow("Calidad", AudioSettings.BITRATES, s.kbps, { "$it kbps" }) { app.toolS = s.copy(kbps = it) }
        }
        QueuePanel(
            app.audioQueue, outDir,
            onPickOutDir = { pickFolder("Carpeta de destino", outDir.takeIf { it.exists() })?.let { app.toolOutDir = it } },
            startLabel = "Procesar",
            onStart = { app.audioQueue.start(Spec.Tool(app.toolS), outDir) },
        )
    }
}
