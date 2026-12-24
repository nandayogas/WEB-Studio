package com.webstudio.editor

/**
 * Menentukan nama bahasa editor dari nama file. Nilainya harus cocok dengan case di editor-src/src/main.js.
 * File tanpa ekstensi yang dikenal memakai "plain" (teks biasa tanpa highlighting).
 */
internal fun languageFor(path: String): String {
    val name = path.substringAfterLast('/')
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "html", "htm" -> "html"
        "css" -> "css"
        "js", "mjs", "cjs" -> "javascript"
        "jsx" -> "jsx"
        "ts", "mts", "cts" -> "typescript"
        "tsx" -> "tsx"
        "json" -> "json"
        "md", "markdown" -> "markdown"
        else -> "plain"
    }
}
