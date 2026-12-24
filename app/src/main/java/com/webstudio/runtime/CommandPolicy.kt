package com.webstudio.runtime

/**
 * Menentukan perintah yang perlu konfirmasi pengguna sebelum dijalankan (PRD 5.5).
 * Daftar ini sengaja konservatif. Perintah yang tidak cocok tetap bisa dijalankan, tetapi pengguna tetap diberi tahu di log.
 */
object CommandPolicy {
    private val RISKY = listOf(
        Regex("""(^|[;&|\s])rm\s"""),
        Regex("""\bsudo\b"""),
        Regex("""\bchmod\b"""),
        Regex("""\bchown\b"""),
        Regex("""\bmv\b"""),
        Regex("""\bdd\b"""),
        Regex("""\bmkfs"""),
        Regex("""\b(shutdown|reboot)\b"""),
        Regex("""\b(curl|wget)\b[^|]*\|\s*(sh|bash)\b"""),
        Regex("""(^|\s)>{1,2}\s*/"""),
    )

    fun isRisky(command: String): Boolean = RISKY.any { it.containsMatchIn(command) }
}
