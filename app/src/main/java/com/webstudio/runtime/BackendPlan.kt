package com.webstudio.runtime

import java.io.File

/** Cara menjalankan backend. [preferredPort] diisi jika kode menulis port tetap. */
data class BackendChoice(val dir: File, val command: String, val label: String, val preferredPort: Int? = null)

/** Memilih perintah backend (PRD Fase 7). Mengembalikan null jika tidak ada perintah yang jelas. */
object BackendPlan {
    private val NODE_ENTRIES = listOf("server.js", "index.js", "app.js", "src/server.js", "src/index.js")
    private val FIXED_PORT = Regex("""\.listen\(\s*(\d{2,5})\b""")

    fun choose(dir: File, frameworks: List<String>, scripts: Set<String>, hasFrontend: Boolean): BackendChoice? = when {
        "Express" in frameworks -> node(dir, scripts, hasFrontend)
        "Flask" in frameworks -> flask(dir)
        "FastAPI" in frameworks -> fastApi(dir)
        "PHP" in frameworks -> php(dir)
        else -> null
    }

    private fun node(dir: File, scripts: Set<String>, hasFrontend: Boolean): BackendChoice? {
        val entry = NODE_ENTRIES.map { File(dir, it) }.firstOrNull { it.isFile }
        val port = entry?.let { FIXED_PORT.find(it.readText())?.groupValues?.get(1)?.toInt() }
        // Jika satu package juga berisi frontend, "dev" dan "start" biasanya milik frontend.
        val wanted = if (hasFrontend) listOf("server", "start:server", "api") else listOf("dev", "start")
        val script = wanted.firstOrNull { it in scripts }
        val command = when {
            script != null -> "npm run $script"
            entry != null -> "exec node ${entry.relativeTo(dir).invariantSeparatorsPath}"
            else -> return null
        }
        return BackendChoice(dir, command, "Node (Express)", port)
    }

    /** File Python pertama yang cocok dengan [pattern], sebagai nama modul dan hasil cocoknya. */
    private fun pythonApp(dir: File, pattern: Regex): Pair<String, MatchResult>? {
        for (path in listOf("app.py", "main.py", "server.py", "app/main.py", "src/main.py")) {
            val file = File(dir, path)
            if (!file.isFile) continue
            val match = pattern.find(file.readText()) ?: continue
            return path.removeSuffix(".py").replace('/', '.') to match
        }
        return null
    }

    private fun flask(dir: File): BackendChoice? {
        val (module, match) = pythonApp(dir, Regex("""(?m)^(\w+)\s*=\s*Flask\(""")) ?: return null
        val command = "exec python3 -m flask --app $module:${match.groupValues[1]} run --host 127.0.0.1 --port \"\$PORT\""
        return BackendChoice(dir, command, "Python (Flask)")
    }

    private fun fastApi(dir: File): BackendChoice? {
        val (module, match) = pythonApp(dir, Regex("""(?m)^(\w+)\s*=\s*FastAPI\(""")) ?: return null
        val command = "exec python3 -m uvicorn $module:${match.groupValues[1]} --host 127.0.0.1 --port \"\$PORT\""
        return BackendChoice(dir, command, "Python (FastAPI)")
    }

    fun php(dir: File): BackendChoice? {
        val root = when {
            File(dir, "public/index.php").isFile -> "public"
            File(dir, "index.php").isFile -> "."
            else -> return null
        }
        return BackendChoice(dir, "exec php -S 127.0.0.1:\"\$PORT\" -t $root", "PHP")
    }
}
