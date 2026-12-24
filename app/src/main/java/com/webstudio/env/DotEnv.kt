package com.webstudio.env

/**
 * Parser dan penulis format .env. Komentar (#) dan baris kosong diabaikan.
 * Format export tidak pernah menulis nilai rahasia.
 */
object DotEnv {
    private val LINE = Regex("""^\s*(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$""")

    /** Mengembalikan pasangan (nama, nilai) berurutan. Jika nama muncul dua kali, nilai terakhir yang dipakai. */
    fun parse(text: String): List<Pair<String, String>> {
        val out = linkedMapOf<String, String>()
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val m = LINE.find(raw) ?: return@forEach
            out[m.groupValues[1]] = unquote(m.groupValues[2].trim())
        }
        return out.toList()
    }

    /** Variabel rahasia hanya ditulis namanya dengan nilai kosong, dan diberi catatan untuk diisi manual. */
    fun format(vars: List<EnvVar>): String = buildString {
        vars.forEach { v ->
            if (v.secret) {
                append("# rahasia: isi nilai secara manual\n")
                append(v.name).append("=\n")
            } else {
                append(v.name).append('=').append(quote(v.value)).append('\n')
            }
        }
    }

    private fun unquote(raw: String): String {
        if (raw.length >= 2) {
            val q = raw.first()
            if (q == '"' || q == '\'') {
                val close = raw.indexOf(q, startIndex = 1)
                if (close > 0) return raw.substring(1, close)
            }
        }
        return raw.substringBefore(" #").trim()
    }

    private fun quote(value: String): String {
        if (value.none { it.isWhitespace() || it == '#' }) return value
        return if ('"' in value) "'$value'" else "\"$value\""
    }
}
