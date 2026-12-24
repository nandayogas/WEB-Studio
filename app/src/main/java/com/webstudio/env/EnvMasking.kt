package com.webstudio.env

/**
 * Masking nilai rahasia (PRD 5.7). Panjang nilai sengaja tidak ditampilkan agar tidak bocor.
 */
object EnvMasking {
    const val MASK = "••••••"

    /** Nilai yang ditampilkan di UI. Rahasia tetap tersembunyi kecuali [revealed] true. */
    fun display(v: EnvVar, revealed: Boolean): String = if (v.secret && !revealed) MASK else v.value

    /**
     * Mengganti nilai rahasia yang muncul di teks (misalnya log) dengan [MASK].
     * Nilai di bawah 4 karakter dilewati karena terlalu umum dan akan merusak teks lain.
     */
    fun redact(text: String, secretValues: Collection<String>): String {
        var out = text
        secretValues.filter { it.length >= 4 }
            .sortedByDescending { it.length }
            .forEach { out = out.replace(it, MASK) }
        return out
    }
}
