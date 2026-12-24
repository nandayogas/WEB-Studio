package com.webstudio.ui

const val MAX_PROJECT_NAME_LENGTH = 80

/**
 * Membuat nama project dari nama file ZIP. Menghapus akhiran .zip, mengganti karakter
 * yang tidak boleh ada di nama (/, \ dan kontrol), dan memberi nama cadangan jika kosong.
 */
internal fun projectNameFrom(fileName: String): String {
    val withoutExtension = if (fileName.endsWith(".zip", ignoreCase = true)) fileName.dropLast(4) else fileName
    val safe = withoutExtension
        .map { if (it.isISOControl() || it == '/' || it == '\\') '_' else it }
        .joinToString("")
        .trim()
    return safe.ifEmpty { "Impor ZIP" }.take(MAX_PROJECT_NAME_LENGTH)
}
