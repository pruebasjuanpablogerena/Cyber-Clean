package com.cybercleaner.desktop

import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.Locale
import javax.swing.JFileChooser

val isWindows: Boolean = System.getProperty("os.name").lowercase().contains("win")
val userHome: File = File(System.getProperty("user.home"))

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble(); var i = 0
    while (v >= 1024.0 && i < units.lastIndex) { v /= 1024.0; i++ }
    return if (i == 0) "$bytes B" else String.format(Locale.getDefault(), "%.1f %s", v, units[i])
}

fun pickFiles(title: String): List<File> {
    val dlg = FileDialog(null as Frame?, title, FileDialog.LOAD)
    dlg.isMultipleMode = true
    dlg.isVisible = true
    return dlg.files?.toList().orEmpty()
}

fun pickFolder(title: String, start: File? = null): File? {
    val c = JFileChooser(start)
    c.dialogTitle = title
    c.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    return if (c.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) c.selectedFile else null
}

fun openFolder(f: File) {
    runCatching {
        if (isWindows && f.isFile) ProcessBuilder("explorer.exe", "/select,", f.absolutePath).start()
        else Desktop.getDesktop().open(if (f.isDirectory) f else f.parentFile)
    }
}

/** Manda el archivo a la Papelera de reciclaje (recuperable). Si el sistema no lo permite, no borra nada. */
fun moveToTrash(f: File): Boolean = runCatching {
    Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MOVE_TO_TRASH) &&
        Desktop.getDesktop().moveToTrash(f)
}.getOrDefault(false)

fun runPowerShell(script: String, timeoutSec: Long = 90): String? = runCatching {
    val p = ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", script)
        .redirectErrorStream(true).start()
    val out = p.inputStream.bufferedReader().readText()
    p.waitFor(timeoutSec, java.util.concurrent.TimeUnit.SECONDS)
    out
}.getOrNull()
