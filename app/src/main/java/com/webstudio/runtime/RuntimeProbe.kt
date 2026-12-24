package com.webstudio.runtime

data class RuntimeInfo(val tool: String, val available: Boolean, val version: String?)

/**
 * Memeriksa apakah tool runtime tersedia di perangkat (PRD 5.10).
 * Hanya nama dari daftar putih yang boleh diperiksa, agar tidak ada injeksi perintah.
 */
object RuntimeProbe {
    val TOOLS = listOf("node", "npm", "pnpm", "yarn", "python3", "pip", "php", "composer")

    fun probe(tool: String, run: (String) -> String?): RuntimeInfo {
        require(tool in TOOLS) { "Tool tidak dikenal: $tool" }
        val path = run("command -v $tool")?.trim().orEmpty()
        if (path.isEmpty()) return RuntimeInfo(tool, false, null)
        return RuntimeInfo(tool, true, parseVersion(run("$tool --version")))
    }

    fun parseVersion(output: String?): String? =
        output?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }

    fun probeAll(run: (String) -> String?): List<RuntimeInfo> = TOOLS.map { probe(it, run) }
}
