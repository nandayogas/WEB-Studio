package com.nayze.studio.secret

object SecretMasking {
    const val MASK = "••••••"

    /** Nilai lebih pendek dari ini tidak disamarkan, supaya teks biasa tidak rusak. */
    const val MIN_VALUE_LENGTH = 4

    private val SECRET_NAME = Regex("(?i)(^|_)(KEY|SECRET|TOKEN|PASSWORD)$")

    /** True jika nama variabel terlihat seperti secret. Dipakai untuk menandai variabel. */
    fun isSecretName(name: String): Boolean = SECRET_NAME.containsMatchIn(name)

    /** Mengganti setiap kemunculan nilai secret dalam teks dengan [MASK]. */
    fun redact(text: String, secretValues: Collection<String>): String {
        var out = text
        secretValues
            .filter { it.length >= MIN_VALUE_LENGTH }
            .distinct()
            .sortedByDescending { it.length }
            .forEach { out = out.replace(it, MASK) }
        return out
    }
}
