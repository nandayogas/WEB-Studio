package com.webstudio.runtime

import java.io.File

/** Menyambungkan frontend ke backend lokal lewat variabel environment (PRD 5.6 dan Fase 7). */
object BackendLink {
    private val URL_NAME = Regex(
        """(VITE_|NEXT_PUBLIC_|REACT_APP_|VUE_APP_|NUXT_PUBLIC_|PUBLIC_)\w*(API|BACKEND|SERVER)\w*(URL|URI|BASE|ENDPOINT)""",
    )
    private val LOOPBACK = Regex("""^https?://(127\.0\.0\.1|localhost|0\.0\.0\.0)(:\d+)?""")
    private val PUBLIC = listOf("VITE_", "NEXT_PUBLIC_", "REACT_APP_", "VUE_APP_", "NUXT_PUBLIC_", "PUBLIC_")
    private val LINE = Regex("""^\s*(?:export\s+)?([A-Za-z_]\w*)\s*=\s*(.*?)\s*$""")

    /** Nama dan nilai dari file .env milik frontend. Nilai dari .env.example diabaikan. */
    fun fileEnv(dir: File): Map<String, String> {
        val out = linkedMapOf<String, String>()
        for (name in listOf(".env.example", ".env", ".env.development", ".env.local", ".env.development.local")) {
            val file = File(dir, name)
            if (!file.isFile) continue
            file.readLines().forEach { line ->
                val m = LINE.find(line) ?: return@forEach
                val value = if (name == ".env.example") "" else m.groupValues[2].trim('"', '\'')
                out[m.groupValues[1]] = value
            }
        }
        return out
    }

    /** Variabel rahasia tanpa prefix publik tidak diteruskan ke frontend yang terpisah dari backend. */
    fun withoutBackendSecrets(env: Map<String, String>, isSecret: (String, String) -> Boolean): Map<String, String> =
        env.filter { (name, value) -> PUBLIC.any { name.startsWith(it) } || !isSecret(name, value) }

    /**
     * Mengarahkan variabel URL API ke port backend yang sebenarnya. URL ke server lain dibiarkan.
     * Path pada URL lokal (misalnya /api) dipertahankan.
     */
    fun inject(
        env: Map<String, String>,
        fileEnv: Map<String, String>,
        referenced: Set<String>,
        backendPort: Int,
    ): Map<String, String> {
        val base = "http://127.0.0.1:$backendPort"
        val out = env.toMutableMap()
        for (name in env.keys + fileEnv.keys + referenced) {
            if (!URL_NAME.matches(name)) continue
            val current = env[name] ?: fileEnv[name].orEmpty()
            if (current.isBlank()) {
                out[name] = base
            } else {
                val local = LOOPBACK.find(current) ?: continue
                out[name] = base + current.substring(local.range.last + 1)
            }
        }
        return out
    }
}
