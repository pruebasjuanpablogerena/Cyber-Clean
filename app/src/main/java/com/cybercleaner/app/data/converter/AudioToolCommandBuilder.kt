package com.cybercleaner.app.data.converter

import java.util.Locale
import kotlin.math.abs

/**
 * Procesado de audio 100 % local con filtros de FFmpeg (sin IA y sin internet).
 *
 *  - Quitar voz / solo voz: separación por el canal central del estéreo. Funciona bien cuando la voz va
 *    centrada (lo habitual en canciones); los graves se conservan aparte para que la pista no quede hueca.
 *  - Mejorar audio: cadena de restauración (rumble, clics, recortes, ruido, ecualización, compresión,
 *    realce de agudos y volumen uniforme).
 */
object AudioToolCommandBuilder {

    private val NON_VIDEO_CODECS = setOf("mjpeg", "png", "bmp", "gif")

    /** ¿Hay imagen en movimiento? (las carátulas incrustadas de un MP3 no cuentan). */
    private fun hasRealVideo(p: MediaProbe) = p.hasVideo && (p.videoCodec?.lowercase() !in NON_VIDEO_CODECS)

    fun outputFor(s: AudioToolSettings, probe: MediaProbe): AudioToolOutput {
        val suffix = when (s.mode) {
            AudioToolMode.INSTRUMENTAL -> "instrumental"
            AudioToolMode.VOCALS -> "voz"
            AudioToolMode.ENHANCE -> "mejorado"
        }
        val withVideo = s.mode == AudioToolMode.ENHANCE && s.keepVideo && hasRealVideo(probe)
        return if (withVideo) AudioToolOutput("mp4", "video/mp4", MediaKind.VIDEO, suffix)
        else AudioToolOutput(s.format.ext, s.format.mime, MediaKind.AUDIO, suffix)
    }

    /** [safe] = cadena mínima de respaldo, por si algún filtro avanzado no estuviera disponible en este dispositivo. */
    fun build(input: String, output: String, s: AudioToolSettings, probe: MediaProbe, safe: Boolean): List<String> {
        val out = outputFor(s, probe)
        val withVideo = out.kind == MediaKind.VIDEO
        val graph = when (s.mode) {
            AudioToolMode.INSTRUMENTAL -> instrumentalGraph(s.strength)
            AudioToolMode.VOCALS -> vocalsGraph()
            AudioToolMode.ENHANCE -> enhanceGraph(s, safe)
        }

        val a = mutableListOf("-y", "-hide_banner", "-nostdin", "-i", input)
        a += listOf("-filter_complex", graph)
        if (withVideo) a += listOf("-map", "0:v:0", "-c:v", "copy") else a += "-vn"
        a += listOf("-map", "[out]")
        if (!withVideo) a += listOf("-map_metadata", "0")

        if (withVideo) {
            a += listOf("-c:a", "aac", "-b:a", "${s.kbps.coerceAtLeast(160)}k", "-movflags", "+faststart")
        } else when (s.format) {
            AudioFormat.MP3 -> a += listOf("-c:a", "libmp3lame", "-b:a", "${s.kbps}k", "-id3v2_version", "3", "-write_id3v1", "1")
            AudioFormat.AAC -> a += listOf("-c:a", "aac", "-b:a", "${s.kbps}k")
            AudioFormat.OGG -> a += listOf("-c:a", "libvorbis", "-b:a", "${s.kbps}k")
            AudioFormat.OPUS -> a += listOf("-c:a", "libopus", "-b:a", "${s.kbps.coerceAtMost(256)}k")
            AudioFormat.FLAC -> a += listOf("-c:a", "flac")
            AudioFormat.WAV -> a += listOf("-c:a", "pcm_s16le")
        }
        a += output
        return a
    }

    // ───────────────────────── Separación ─────────────────────────

    /**
     * Pista sin voz. Por encima de 120 Hz se resta el canal central (donde suele ir la voz) y se deja el
     * resultado en los dos lados igual (así suena bien también en un altavoz mono). Por debajo de 120 Hz se
     * conserva el original: bombo y bajo suelen ir centrados y, si no, la pista queda sin cuerpo.
     *
     * Con k = fuerza: canal0 = (1 − k/2)·L − (k/2)·R ;  canal1 = (k/2)·L + (1 − 3k/2)·R.
     * Para una señal central (L = R) queda (1 − k) en ambos canales: con k = 1 desaparece por completo.
     */
    private fun instrumentalGraph(strength: SeparationStrength): String {
        val k = strength.k
        val c0 = mix(1.0 - k / 2.0, -k / 2.0)
        val c1 = mix(k / 2.0, 1.0 - 1.5 * k)
        return "[0:a:0]aformat=sample_fmts=fltp:channel_layouts=stereo,asplit=2[lo_in][hi_in];" +
            "[lo_in]lowpass=f=120[lo];" +
            "[hi_in]highpass=f=120,pan=stereo|c0=$c0|c1=$c1[hi];" +
            "[lo][hi]amix=inputs=2:duration=longest:normalize=0," +
            "loudnorm=I=-14:TP=-1.0:LRA=11,aresample=44100[out]"
    }

    /**
     * Solo voz (aproximada): se toma el canal central, se quitan graves y agudos extremos donde casi no hay voz,
     * se realza la zona de inteligibilidad y se iguala el volumen. Puede quedar algo de caja/charles central.
     */
    private fun vocalsGraph(): String =
        "[0:a:0]aformat=sample_fmts=fltp:channel_layouts=stereo,pan=mono|c0=0.5*c0+0.5*c1," +
            "highpass=f=160,lowpass=f=9000," +
            "equalizer=f=2500:t=q:w=1:g=2," +
            "acompressor=threshold=0.1:ratio=3:attack=10:release=200:makeup=1.5," +
            "loudnorm=I=-16:TP=-1.5:LRA=11,aresample=44100," +
            "pan=stereo|c0=c0|c1=c0[out]"

    // ───────────────────────── Mejora ─────────────────────────

    private fun enhanceGraph(s: AudioToolSettings, safe: Boolean): String {
        val voice = s.profile == EnhanceProfile.VOICE
        val nr = when (s.level) {
            EnhanceLevel.LIGHT -> if (voice) 10 else 6
            EnhanceLevel.MEDIUM -> if (voice) 20 else 12
            EnhanceLevel.STRONG -> if (voice) 32 else 20
        }
        val nf = when (s.level) { EnhanceLevel.LIGHT -> -48; EnhanceLevel.MEDIUM -> -42; EnhanceLevel.STRONG -> -36 }

        if (safe) {
            return "[0:a:0]highpass=f=${if (voice) 80 else 25},afftdn=nr=$nr:nf=$nf," +
                "loudnorm=I=${if (voice) -16 else -14}:TP=-1.5:LRA=11,aresample=48000[out]"
        }

        val f = mutableListOf<String>()
        f += "aformat=sample_fmts=fltp"
        f += "highpass=f=${if (voice) (if (s.level == EnhanceLevel.LIGHT) 70 else 90) else 25}"
        if (s.level == EnhanceLevel.STRONG) {
            f += "adeclip"      // repara picos recortados (voz saturada / grabada «al rojo»)
            f += "adeclick"     // quita chasquidos
        }
        f += "afftdn=nr=$nr:nf=$nf:tn=1"   // reducción de ruido espectral con seguimiento del ruido
        if (voice) {
            f += "equalizer=f=180:t=q:w=1.2:g=-2"      // menos «caja»/retumbo
            f += "equalizer=f=3000:t=q:w=1:g=3"        // presencia: voz más clara
            f += "deesser=i=0.3"                        // suaviza las eses duras
            f += "acompressor=threshold=0.089:ratio=3:attack=15:release=250:makeup=1.8"
            f += "speechnorm=e=6:r=0.001"              // sube las partes muy bajas de la voz
        }
        if (s.level != EnhanceLevel.LIGHT) {
            // Devuelve brillo a grabaciones apagadas o «de teléfono»: genera armónicos agudos a partir de 4–6 kHz
            f += "aresample=48000"
            val (freq, amount) = if (s.level == EnhanceLevel.STRONG) 4500 to 2.0 else 6000 to 1.2
            f += "aexciter=amount=${"%.1f".format(Locale.US, amount)}:drive=8.5:blend=0:freq=$freq:ceil=16000"
        }
        f += "loudnorm=I=${if (voice) -16 else -14}:TP=-1.5:LRA=11"
        f += "aresample=48000"
        return "[0:a:0]" + f.joinToString(",") + "[out]"
    }

    // ───────────────────────── utilidades ─────────────────────────

    /** "x*c0+y*c1" con signos correctos y punto decimal. */
    private fun mix(x: Double, y: Double): String =
        String.format(Locale.US, "%.3f*c0%s%.3f*c1", x, if (y < 0) "-" else "+", abs(y))
}
