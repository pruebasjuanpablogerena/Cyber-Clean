package com.cybercleaner.app.data.converter

enum class AudioToolMode(val label: String, val hint: String) {
    INSTRUMENTAL("Quitar la voz", "Deja solo la pista: instrumental / karaoke"),
    VOCALS("Dejar solo la voz", "Aísla la voz y baja los instrumentos"),
    ENHANCE("Mejorar audio", "Quita ruido y realza la voz, como un «enhance»"),
}

/** Cuánta voz central se quita. Más fuerza = menos voz, pero también un poco menos de cuerpo en la música. */
enum class SeparationStrength(val label: String, val k: Double) {
    SOFT("Suave", 0.75), NORMAL("Normal", 0.90), MAX("Máxima", 1.0)
}

enum class EnhanceLevel(val label: String) { LIGHT("Suave"), MEDIUM("Media"), STRONG("Fuerte") }

enum class EnhanceProfile(val label: String) { VOICE("Voz hablada"), GENERAL("Música / general") }

data class AudioToolSettings(
    val mode: AudioToolMode = AudioToolMode.INSTRUMENTAL,
    val strength: SeparationStrength = SeparationStrength.NORMAL,
    val level: EnhanceLevel = EnhanceLevel.MEDIUM,
    val profile: EnhanceProfile = EnhanceProfile.VOICE,
    val format: AudioFormat = AudioFormat.MP3,
    val kbps: Int = 256,
    /** Si el archivo es un video, "Mejorar audio" conserva la imagen y solo cambia el sonido. */
    val keepVideo: Boolean = true,
)

data class AudioToolOutput(val ext: String, val mime: String, val kind: MediaKind, val suffix: String)
