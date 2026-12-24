package com.webstudio.env

/** Tiga profil environment dari PRD 5.6. [id] dipakai sebagai kunci di penyimpanan. */
enum class EnvProfileKind(val id: String, val label: String) {
    DEVELOPMENT("development", "Development"),
    TESTING("testing", "Testing"),
    PRODUCTION_PREVIEW("production-preview", "Production Preview"),
}

/**
 * [unreadable] berarti nilai rahasia tidak bisa didekripsi (misalnya kunci Keystore hilang).
 * [cipherText] menyimpan bentuk terenkripsi aslinya agar tidak tertimpa ketika variabel lain diubah.
 */
data class EnvVar(
    val name: String,
    val value: String,
    val secret: Boolean,
    val unreadable: Boolean = false,
    val cipherText: String? = null,
)

data class EnvProfile(val kind: EnvProfileKind, val vars: List<EnvVar> = emptyList())

/** Status satu variabel untuk Environment Assistant (PRD 5.8). Hanya dibuat dari referensi di kode. */
data class EnvCheck(
    val name: String,
    val configured: Boolean,
    val sensitive: Boolean,
    val sources: List<String>,
)

private val SECRET_WORDS = listOf("SECRET", "PASSWORD", "PRIVATE", "ADMIN", "TOKEN", "KEY")

private val ENV_NAME = Regex("""[A-Za-z_][A-Za-z0-9_]*""")

/** Nama terlihat seperti rahasia, sehingga nilainya disembunyikan secara default. */
fun looksSecret(name: String): Boolean {
    val upper = name.uppercase()
    return SECRET_WORDS.any { upper.contains(it) }
}

fun isValidEnvName(name: String): Boolean = ENV_NAME.matches(name)
