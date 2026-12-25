package com.nayze.studio.preview

import androidx.compose.runtime.mutableStateListOf

enum class LogLevel { INFO, LOG, WARN, ERROR }

data class LogLine(val level: LogLevel, val text: String)

/**
 * Buffer log untuk panel console. Hanya boleh diubah dari main thread,
 * karena list ini dibaca oleh Compose.
 */
class PreviewLog(private val capacity: Int = MAX_LINES) {
    val lines = mutableStateListOf<LogLine>()

    fun add(level: LogLevel, text: String) {
        lines.add(LogLine(level, text))
        while (lines.size > capacity) lines.removeAt(0)
    }

    fun clear() = lines.clear()

    companion object {
        const val MAX_LINES = 500
    }
}
