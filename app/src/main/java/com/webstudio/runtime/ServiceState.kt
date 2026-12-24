package com.webstudio.runtime

/** Status layanan. Hanya berubah berdasarkan kondisi proses yang sebenarnya (PRD 5.11). */
enum class ServiceState(val label: String) {
    STOPPED("Berhenti"),
    STARTING("Memulai"),
    RUNNING("Berjalan"),
    FAILED("Gagal"),
    STOPPING("Menghentikan"),
}
