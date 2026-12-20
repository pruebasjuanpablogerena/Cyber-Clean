package com.cybercleaner.desktop

enum class VideoContainer(val label: String, val ext: String, val mime: String) {
    MP4("MP4", "mp4", "video/mp4"),
    MKV("MKV", "mkv", "video/x-matroska"),
    MOV("MOV", "mov", "video/quicktime"),
    WEBM("WebM", "webm", "video/webm"),
    AVI("AVI", "avi", "video/x-msvideo"),
    GIF("GIF animado", "gif", "image/gif"),
}

enum class VideoCodec(val label: String) {
    H264("H.264 (AVC)"), H265("H.265 (HEVC)"), VP9("VP9"), COPY("Sin recodificar")
}

enum class QualityPreset(val label: String) { HIGH("Alta"), BALANCED("Equilibrada"), SMALL("Más pequeño") }

enum class EncodeSpeed(val label: String, val x26xPreset: String) {
    FAST("Rápido", "veryfast"), BALANCED("Equilibrado", "medium"), BEST("Mejor compresión", "slow")
}

enum class ResolutionCap(val label: String, val height: Int?) {
    ORIGINAL("Original", null), P1080("1080p", 1080), P720("720p", 720), P480("480p", 480), P360("360p", 360)
}

enum class RateMode(val label: String) {
    QUALITY("Calidad (CRF)"), BITRATE("Bitrate fijo"), TARGET_SIZE("Tamaño objetivo")
}

data class VideoSettings(
    val container: VideoContainer = VideoContainer.MP4,
    val codec: VideoCodec = VideoCodec.H264,
    val quality: QualityPreset = QualityPreset.BALANCED,
    val speed: EncodeSpeed = EncodeSpeed.BALANCED,
    val resolution: ResolutionCap = ResolutionCap.ORIGINAL,
    /** null = conservar los fotogramas por segundo del video original; si no, de 15 a 120. */
    val fps: Int? = null,
    val rateMode: RateMode = RateMode.QUALITY,
    /** Bitrate de video fijo (kbps) cuando rateMode = BITRATE. */
    val videoKbps: Int = 4000,
    /** Tamaño final aproximado (MB) cuando rateMode = TARGET_SIZE. */
    val targetSizeMb: Int = 25,
    val keepAudio: Boolean = true,
    val audioKbps: Int = 128,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long? = null,
) {
    /** Corrige combinaciones imposibles contenedor/códec y rangos. */
    fun normalized(): VideoSettings {
        var c = codec
        when (container) {
            VideoContainer.WEBM -> c = VideoCodec.VP9
            VideoContainer.AVI -> if (c == VideoCodec.VP9 || c == VideoCodec.H265) c = VideoCodec.H264
            VideoContainer.MP4, VideoContainer.MOV -> if (c == VideoCodec.VP9) c = VideoCodec.H264
            VideoContainer.MKV, VideoContainer.GIF -> Unit
        }
        return copy(
            codec = c,
            fps = fps?.coerceIn(MIN_FPS, MAX_FPS),
            videoKbps = videoKbps.coerceIn(100, 200_000),
            targetSizeMb = targetSizeMb.coerceIn(1, 4000),
        )
    }

    companion object {
        const val MIN_FPS = 15
        const val MAX_FPS = 120
        val FPS_OPTIONS = listOf(15, 20, 24, 25, 30, 48, 50, 60, 72, 90, 100, 120)
        val BITRATE_PRESETS = listOf(1000, 2000, 4000, 6000, 8000, 12000, 20000, 35000, 50000)

    }
}

enum class AudioFormat(val label: String, val ext: String, val mime: String, val lossy: Boolean) {
    MP3("MP3", "mp3", "audio/mpeg", true),
    AAC("AAC (M4A)", "m4a", "audio/mp4", true),
    OGG("OGG Vorbis", "ogg", "audio/ogg", true),
    OPUS("Opus", "opus", "audio/ogg", true),
    FLAC("FLAC (sin pérdida)", "flac", "audio/flac", false),
    WAV("WAV (sin comprimir)", "wav", "audio/x-wav", false),
}

data class AudioSettings(
    val format: AudioFormat = AudioFormat.MP3,
    val kbps: Int = 320,
    val sampleRateHz: Int? = null,
    val mono: Boolean = false,
    val normalize: Boolean = false,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long? = null,
) {
    companion object {
        val BITRATES = listOf(64, 96, 128, 160, 192, 256, 320)
    }
}

enum class MediaKind { VIDEO, AUDIO, IMAGE }

enum class ImageFormat(val label: String, val ext: String) { JPEG("JPG", "jpg"), PNG("PNG", "png"), WEBP("WebP", "webp") }

data class PcImageSettings(val maxSide: Int? = 1920, val format: ImageFormat = ImageFormat.JPEG, val quality: Int = 85)

data class MediaProbe(
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val videoCodec: String?,
    val videoBitrate: Long,
    val fps: Float,
    val hasVideo: Boolean,
    val hasAudio: Boolean,
    val audioCodec: String?,
    val channelLayout: String? = null,
) {
    val summary: String
        get() = buildList {
            if (hasVideo) add("${width}×${height}")
            videoCodec?.let { add(it.uppercase()) }
            if (fps > 0f) add("${"%.0f".format(fps)} fps")
            if (!hasVideo && hasAudio) add("Solo audio")
        }.joinToString(" · ")
}
