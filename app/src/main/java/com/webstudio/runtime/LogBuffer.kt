package com.webstudio.runtime

enum class LogLevel { INFO, WARN, ERROR }

/** Satu baris log dengan waktu, sumber (kategori), dan level (PRD 5.14). Teks sudah disensor sebelum masuk. */
data class LogEntry(val time: Long, val source: String, val level: LogLevel, val message: String)

/** Buffer log berukuran tetap. Baris terlama dibuang saat penuh agar memori tetap terkendali (PRD 12). */
class LogBuffer(private val capacity: Int = 2000) {
    init {
        require(capacity > 0) { "Kapasitas log harus lebih dari 0." }
    }

    private val entries = ArrayDeque<LogEntry>()

    @Synchronized
    fun add(source: String, level: LogLevel, message: String, now: Long = System.currentTimeMillis()) {
        if (entries.size >= capacity) entries.removeFirst()
        entries.addLast(LogEntry(now, source, level, message))
    }

    @Synchronized
    fun snapshot(): List<LogEntry> = entries.toList()

    @Synchronized
    fun clear() = entries.clear()
}
