package com.cybercleaner.app.util

/** Lógica pura (sin Android) para decidir qué fotos pertenecen a las carpetas elegidas. */
object FolderFilter {

    /** Normaliza una ruta relativa de MediaStore: sin "/" inicial y con "/" final (p. ej. "DCIM/Camera/"). */
    fun normalize(path: String): String {
        val trimmed = path.trim().trimStart('/')
        return if (trimmed.isEmpty() || trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    /**
     * @param relativePath RELATIVE_PATH de la foto (p. ej. "DCIM/Camera/")
     * @param folders carpetas elegidas (vacío = todas)
     */
    fun matches(relativePath: String?, folders: Collection<String>, includeSubfolders: Boolean): Boolean {
        if (folders.isEmpty()) return true
        val p = relativePath ?: return false
        return folders.any { f -> if (includeSubfolders) p.startsWith(f) else p == f }
    }

    /** Convierte el id de un árbol del selector de carpetas ("primary:Pictures/Fotos") en ruta relativa, o null si es la raíz. */
    fun fromTreeDocumentId(documentId: String): String? =
        normalize(documentId.substringAfter(':', "")).takeIf { it.isNotEmpty() }
}
