import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.0"
}

group = "com.cybercleaner"
version = "1.0.0"

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
    implementation("org.json:json:20240303")
}

compose.desktop {
    application {
        mainClass = "com.cybercleaner.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "CyberClean"
            packageVersion = "1.0.0"
            description = "Limpieza inteligente, convertidor de medios y estudio de audio"
            vendor = "CyberClean"
            // ffmpeg.exe y ffprobe.exe (los descarga el workflow) viajan dentro del instalador
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))
            modules("java.management", "jdk.management", "java.prefs")

            windows {
                menuGroup = "CyberClean"
                shortcut = true
                iconFile.set(project.file("icon.ico"))
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "d71ec351-c737-4ea0-be99-d87b2b6ba344"
            }
        }
    }
}
