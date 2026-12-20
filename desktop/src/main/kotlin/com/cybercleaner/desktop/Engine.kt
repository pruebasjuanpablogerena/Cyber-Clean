package com.cybercleaner.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

class RunOutcome(val ok: Boolean, val message: String?)

/** Envoltorio de ffmpeg.exe / ffprobe.exe (incluidos en el instalador; si no, se buscan en el PATH). */
object Engine {
    private val resDir: String? = System.getProperty("compose.application.resources.dir")

    private fun bin(name: String): String {
        val file = File(resDir ?: "", if (isWindows) "$name.exe" else name)
        return if (resDir != null && file.exists()) file.absolutePath else name
    }

    val available: Boolean by lazy {
        runCatching {
            val p = ProcessBuilder(bin("ffmpeg"), "-version").redirectErrorStream(true).start()
            p.inputStream.readBytes(); p.waitFor() == 0
        }.getOrDefault(false)
    }

    private fun parseFps(raw: String?): Float {
        if (raw.isNullOrBlank()) return 0f
        val parts = raw.split("/")
        val n = parts.getOrNull(0)?.toFloatOrNull() ?: return 0f
        val d = parts.getOrNull(1)?.toFloatOrNull() ?: 1f
        return if (d == 0f) 0f else n / d
    }

    fun probe(f: File): MediaProbe {
        val empty = MediaProbe(f.name, f.length(), 0L, 0, 0, null, 0L, 0f, false, false, null)
        return try {
            val p = ProcessBuilder(bin("ffprobe"), "-v", "quiet", "-print_format", "json", "-show_format", "-show_streams", f.absolutePath).start()
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor()
            val j = JSONObject(out)
            val fmt = j.optJSONObject("format")
            val duration = ((fmt?.optString("duration")?.toDoubleOrNull() ?: 0.0) * 1000).toLong()
            val arr = j.optJSONArray("streams")
            val streams = (0 until (arr?.length() ?: 0)).map { arr!!.getJSONObject(it) }
            val video = streams.firstOrNull { it.optString("codec_type") == "video" && it.optString("codec_name") !in setOf("mjpeg", "png") }
                ?: streams.firstOrNull { it.optString("codec_type") == "video" }
            val audio = streams.firstOrNull { it.optString("codec_type") == "audio" }
            MediaProbe(
                name = f.name, sizeBytes = f.length(), durationMs = duration,
                width = video?.optInt("width") ?: 0, height = video?.optInt("height") ?: 0,
                videoCodec = video?.optString("codec_name"),
                videoBitrate = video?.optString("bit_rate")?.toLongOrNull() ?: fmt?.optString("bit_rate")?.toLongOrNull() ?: 0L,
                fps = parseFps(video?.optString("avg_frame_rate")),
                hasVideo = video != null, hasAudio = audio != null,
                audioCodec = audio?.optString("codec_name"), channelLayout = audio?.optString("channel_layout"),
            )
        } catch (e: Throwable) { empty }
    }

    fun run(args: List<String>, totalMs: Long, onProgress: (Float) -> Unit, onProcess: (Process) -> Unit): RunOutcome {
        val cmd = listOf(bin("ffmpeg"), "-progress", "pipe:1", "-nostats") + args
        val proc = try { ProcessBuilder(cmd).start() } catch (e: Exception) {
            return RunOutcome(false, "No se pudo iniciar ffmpeg: ${e.message}")
        }
        onProcess(proc)
        val err = StringBuilder()
        val reader = Thread {
            runCatching {
                proc.errorStream.bufferedReader().forEachLine { line ->
                    synchronized(err) { err.appendLine(line); if (err.length > 6000) err.delete(0, err.length - 4000) }
                }
            }
        }.apply { isDaemon = true; start() }
        proc.inputStream.bufferedReader().forEachLine { line ->
            if ((line.startsWith("out_time_us=") || line.startsWith("out_time_ms=")) && totalMs > 0) {
                val us = line.substringAfter('=').trim().toLongOrNull()
                if (us != null) onProgress(((us / 1000.0) / totalMs).toFloat().coerceIn(0f, 1f))
            }
        }
        val code = proc.waitFor()
        reader.join(1500)
        val tail = synchronized(err) { err.toString().lines().filter { it.isNotBlank() }.takeLast(4).joinToString("\n") }
        return RunOutcome(code == 0, if (code == 0) null else tail.ifBlank { "ffmpeg terminó con código $code" })
    }
}

// ───────────────────────── Cola de tareas ─────────────────────────

enum class TaskState { QUEUED, RUNNING, DONE, FAILED, CANCELLED }

class TaskItem(val input: File) {
    val inputBytes: Long = input.length()
    var state by mutableStateOf(TaskState.QUEUED)
    var progress by mutableStateOf(0f)
    var output: File? by mutableStateOf(null)
    var error: String? by mutableStateOf(null)
    @Volatile var proc: Process? = null
    @Volatile var cancelled = false
}

sealed interface Spec {
    data class Video(val s: VideoSettings) : Spec
    data class Audio(val s: AudioSettings) : Spec
    data class Image(val s: PcImageSettings) : Spec
    data class Tool(val s: AudioToolSettings) : Spec
}

object Processor {
    private fun unique(dir: File, base: String, ext: String): File {
        var f = File(dir, "$base.$ext"); var n = 2
        while (f.exists()) { f = File(dir, "$base ($n).$ext"); n++ }
        return f
    }

    private fun imageArgs(inp: String, out: String, s: PcImageSettings): List<String> {
        val a = mutableListOf("-y", "-hide_banner", "-nostdin", "-i", inp, "-frames:v", "1", "-map_metadata", "-1")
        s.maxSide?.let { m ->
            a += listOf("-vf", "scale='if(gt(iw,ih),min($m,iw),-2)':'if(gt(iw,ih),-2,min($m,ih))'")
        }
        when (s.format) {
            ImageFormat.JPEG -> a += listOf("-q:v", (31 - s.quality * 0.29).toInt().coerceIn(2, 31).toString())
            ImageFormat.WEBP -> a += listOf("-c:v", "libwebp", "-quality", s.quality.toString())
            ImageFormat.PNG -> a += listOf("-compression_level", "9")
        }
        a += out
        return a
    }

    fun process(t: TaskItem, spec: Spec, outDir: File) {
        if (t.cancelled) { t.state = TaskState.CANCELLED; return }
        t.state = TaskState.RUNNING; t.progress = 0f; t.error = null
        var out: File? = null
        try {
            outDir.mkdirs()
            val inp = t.input.absolutePath
            val base = t.input.nameWithoutExtension
            val probe = Engine.probe(t.input)
            var total = probe.durationMs
            val attempts: List<List<String>>
            when (spec) {
                is Spec.Video -> {
                    if (!probe.hasVideo) { t.state = TaskState.FAILED; t.error = "El archivo no tiene video."; return }
                    val s = spec.s.normalized()
                    out = unique(outDir, "${base}_cyberclean", s.container.ext)
                    total = FfmpegCommandBuilder.effectiveDurationMs(s.trimStartMs, s.trimEndMs, probe.durationMs)
                    attempts = listOf(FfmpegCommandBuilder.video(inp, out.absolutePath, s, probe))
                }
                is Spec.Audio -> {
                    if (!probe.hasAudio) { t.state = TaskState.FAILED; t.error = "El archivo no tiene audio."; return }
                    out = unique(outDir, "${base}_cyberclean", spec.s.format.ext)
                    total = FfmpegCommandBuilder.effectiveDurationMs(spec.s.trimStartMs, spec.s.trimEndMs, probe.durationMs)
                    attempts = listOf(FfmpegCommandBuilder.audio(inp, out.absolutePath, spec.s))
                }
                is Spec.Image -> {
                    out = unique(outDir, "${base}_cyberclean", spec.s.format.ext)
                    attempts = listOf(imageArgs(inp, out.absolutePath, spec.s))
                }
                is Spec.Tool -> {
                    if (!probe.hasAudio) { t.state = TaskState.FAILED; t.error = "El archivo no tiene audio."; return }
                    val o = AudioToolCommandBuilder.outputFor(spec.s, probe)
                    val target = unique(outDir, "${base}_${o.suffix}", o.ext)
                    out = target
                    attempts = listOf(false, true).map { safe -> AudioToolCommandBuilder.build(inp, target.absolutePath, spec.s, probe, safe) }
                }
            }
            val target: File = out ?: return
            var outcome = RunOutcome(false, null)
            for (args in attempts) {
                outcome = Engine.run(args, total, { t.progress = it }) { t.proc = it }
                if (outcome.ok || t.cancelled) break
            }
            when {
                t.cancelled -> { t.state = TaskState.CANCELLED; target.delete() }
                outcome.ok -> { t.output = target; t.progress = 1f; t.state = TaskState.DONE }
                else -> { t.state = TaskState.FAILED; t.error = outcome.message; target.delete() }
            }
        } catch (e: Throwable) {
            t.state = TaskState.FAILED; t.error = e.message ?: e.toString(); out?.delete()
        } finally { t.proc = null }
    }
}

class JobQueue {
    val tasks = mutableStateListOf<TaskItem>()
    var running by mutableStateOf(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun add(files: List<File>) {
        files.filter { it.isFile }.forEach { f ->
            if (tasks.none { it.input == f && (it.state == TaskState.QUEUED || it.state == TaskState.RUNNING) }) tasks.add(TaskItem(f))
        }
    }

    fun start(spec: Spec, outDir: File) {
        if (running) return
        running = true
        scope.launch {
            try {
                for (t in tasks.toList()) if (t.state == TaskState.QUEUED) Processor.process(t, spec, outDir)
            } finally { running = false }
        }
    }

    fun cancel() {
        tasks.forEach { t ->
            t.cancelled = true
            if (t.state == TaskState.QUEUED) t.state = TaskState.CANCELLED
            t.proc?.destroy()
        }
    }

    fun remove(t: TaskItem) { if (t.state != TaskState.RUNNING) tasks.remove(t) }
    fun clearFinished() { tasks.removeAll { it.state != TaskState.RUNNING && it.state != TaskState.QUEUED } }
}

class AppState {
    val converterQueue = JobQueue()
    val audioQueue = JobQueue()
    var convTab by mutableStateOf(0)
    var videoS by mutableStateOf(VideoSettings())
    var audioS by mutableStateOf(AudioSettings())
    var imageS by mutableStateOf(PcImageSettings())
    var toolS by mutableStateOf(AudioToolSettings())
    var convOutDir: File? by mutableStateOf(null)
    var toolOutDir: File? by mutableStateOf(null)
}
