package com.webstudio.util

import java.util.Locale

/** Mengubah ukuran byte menjadi teks singkat, misalnya 1536 -> "1.5 KB". */
fun formatBytes(bytes: Long): String {
    require(bytes >= 0) { "Ukuran tidak boleh negatif." }
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return String.format(Locale.US, "%.1f %s", value, units[unit])
}
