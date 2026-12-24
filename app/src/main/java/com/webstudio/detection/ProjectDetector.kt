package com.webstudio.detection

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File

/**
 * Deteksi project (Fase 3). Murni JVM tanpa dependency Android, sehingga bisa diuji dengan unit test.
 *
 * Aturan kejujuran (PRD 5.3 dan 11):
 *  - Framework "dikenali" hanya dari manifest. Itu BUKAN bukti bahwa project berjalan.
 *  - Tidak ada status "supported". Status tertinggi adalah RECOGNIZED_NOT_RUN sampai project benar-benar dijalankan (Fase 5+).
 *  - Nilai di file .env tidak pernah masuk ke laporan; hanya nama variabel.
 */

enum class ProjectKind { STATIC, FRONTEND, BACKEND, FULLSTACK, UNKNOWN }

enum class CompatibilityStatus {
    /** Framework dikenali dari manifest, tetapi project belum pernah dijalankan. Bukan jaminan kompatibilitas. */
    RECOGNIZED_NOT_RUN,

    /** Tidak ada framework yang dikenali. Laporan tidak mengklaim apa pun. */
    NOT_RECOGNIZED,
}

data class DetectedFramework(
    val name: String,
    val version: String?,
    val source: String,
    val backend: Boolean,
)

data class DetectedProject(
    /** Path relatif terhadap folder source. Kosong berarti root project. */
    val relativeRoot: String,
    val kind: ProjectKind,
    val frameworks: List<DetectedFramework>,
    val runtime: String?,
    val packageManager: String?,
    val dependenciesInstalled: Boolean,
    val compatibility: CompatibilityStatus,
    val notes: List<String>,
)

data class EnvReference(
    val name: String,
    val file: String,
    val line: Int,
    /** True jika prefix framework membuat nilainya ikut masuk bundle browser. */
    val exposedToBrowser: Boolean,
)

data class DeclaredEnv(val name: String, val file: String)

data class DetectionReport(
    val projects: List<DetectedProject>,
    /** Referensi dari seluruh source. Belum dikaitkan ke project tertentu. */
    val envReferences: List<EnvReference>,
    val declaredEnv: List<DeclaredEnv>,
    /** Variabel yang dipakai di kode tetapi tidak ada di .env atau .env.example. */
    val missingEnv: List<String>,
    val warnings: List<String>,
)

class ProjectDetector {

    fun detect(sourceRoot: File): DetectionReport {
        val root = sourceRoot.canonicalFile
        if (!root.isDirectory) {
            return DetectionReport(emptyList(), emptyList(), emptyList(), emptyList(), listOf("Folder source belum ada. Impor ZIP dulu."))
        }

        val files = walk(root)

        val manifestDirs: Set<File> = files
            .filter { isManifest(it) }
            .map { if (isSupabaseConfig(it)) it.parentFile.parentFile else it.parentFile }
            .toSet()

        // index.html hanya membuat project statis jika tidak berada di dalam project yang sudah punya framework
        // (misalnya public/index.html milik proyek Vite).
        val htmlDirs = files
            .filter { it.name == "index.html" }
            .map { it.parentFile }
            .filter { d ->
                manifestDirs.none { m -> covers(m, d) && readManifests(m).frameworks.isNotEmpty() }
            }

        val projects = (manifestDirs + htmlDirs)
            .distinct()
            .sortedBy { rel(root, it) }
            .map { analyze(root, it) }

        val env = scanEnv(root, files)
        val warnings = env.refs
            .filter { it.exposedToBrowser && SECRET_WORDS.any { w -> it.name.contains(w) } }
            .distinctBy { it.name }
            .map {
                "${it.name} (${it.file}) memakai prefix publik sehingga nilainya ikut masuk bundle browser. Pastikan ini bukan secret."
            }

        return DetectionReport(
            projects = projects,
            envReferences = env.refs,
            declaredEnv = env.declared,
            missingEnv = env.refs.map { it.name }.distinct()
                .filter { name -> env.declared.none { it.name == name } && name !in BUILTIN_ENV }
                .sorted(),
            warnings = warnings,
        )
    }

    // ---------- analisis per folder ----------

    private fun analyze(root: File, dir: File): DetectedProject {
        val info = readManifests(dir)
        val notes = info.notes.toMutableList()

        val isStatic = info.frameworks.isEmpty() && File(dir, "index.html").isFile
        val frameworks = if (isStatic) listOf(DetectedFramework("HTML", null, "index.html", false)) else info.frameworks

        val hasFrontend = frameworks.any { !it.backend }
        val hasBackend = frameworks.any { it.backend }
        val kind = when {
            isStatic -> ProjectKind.STATIC
            hasFrontend && hasBackend -> ProjectKind.FULLSTACK
            hasBackend -> ProjectKind.BACKEND
            hasFrontend -> ProjectKind.FRONTEND
            else -> ProjectKind.UNKNOWN
        }

        val compatibility = if (frameworks.isEmpty()) CompatibilityStatus.NOT_RECOGNIZED else CompatibilityStatus.RECOGNIZED_NOT_RUN
        notes += when (compatibility) {
            CompatibilityStatus.NOT_RECOGNIZED -> "Tidak ada framework yang dikenali dari manifest. Project ini tidak diklaim kompatibel."
            CompatibilityStatus.RECOGNIZED_NOT_RUN -> "Dikenali dari manifest. Belum pernah dijalankan, jadi belum diklaim kompatibel."
        }

        if (File(dir, "firebase.json").isFile) notes += "firebase.json terdeteksi: konfigurasi Firebase ada di project ini."
        if (File(dir, "supabase/config.toml").isFile) notes += "supabase/config.toml terdeteksi: konfigurasi Supabase ada di project ini."

        val installed = listOf("node_modules", ".venv", "venv", "vendor").any { File(dir, it).isDirectory }

        return DetectedProject(
            relativeRoot = rel(root, dir),
            kind = kind,
            frameworks = frameworks,
            runtime = if (isStatic) "static" else info.runtimes.distinct().joinToString(" + ").ifEmpty { null },
            packageManager = if (isStatic) null else info.packageManager,
            dependenciesInstalled = installed,
            compatibility = compatibility,
            notes = notes,
        )
    }

    private class ManifestInfo(
        val frameworks: List<DetectedFramework> = emptyList(),
        val runtimes: List<String> = emptyList(),
        val packageManager: String? = null,
        val notes: List<String> = emptyList(),
    )

    private fun readManifests(dir: File): ManifestInfo {
        val frameworks = mutableListOf<DetectedFramework>()
        val runtimes = mutableListOf<String>()
        val notes = mutableListOf<String>()
        var pm: String? = null

        // Node.js: package.json
        val pkg = File(dir, "package.json")
        if (pkg.isFile) {
            runtimes += "node"
            val deps = readNpmDeps(pkg, notes)
            NPM_FRAMEWORKS.forEach { (dep, label, backend) ->
                val spec = deps[dep] ?: return@forEach
                frameworks += DetectedFramework(label, spec.ifBlank { null }, "package.json", backend)
            }
            pm = when {
                File(dir, "pnpm-lock.yaml").isFile -> "pnpm"
                File(dir, "yarn.lock").isFile -> "yarn"
                File(dir, "package-lock.json").isFile -> "npm"
                else -> {
                    notes += "Lockfile tidak ditemukan; npm dipakai sebagai asumsi."
                    "npm"
                }
            }
            if (File(dir, "bun.lockb").isFile) notes += "bun.lockb terdeteksi; bun belum menjadi target PRD."
        }

        // Python: requirements.txt atau pyproject.toml
        val req = File(dir, "requirements.txt")
        val pyproject = File(dir, "pyproject.toml")
        if (req.isFile || pyproject.isFile) {
            runtimes += "python"
            val text = listOf(req, pyproject).filter { it.isFile }.joinToString("\n") { readSmallText(it) ?: "" }
            PY_FRAMEWORKS.forEach { (token, label) ->
                if (Regex("""(^|[\s"',])$token(?!\w)""", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                    frameworks += DetectedFramework(label, null, if (req.isFile) "requirements.txt" else "pyproject.toml", true)
                }
            }
            pm = pm ?: if (req.isFile) "pip" else "pip (pyproject.toml)"
        }

        // PHP: composer.json
        val composer = File(dir, "composer.json")
        if (composer.isFile) {
            runtimes += "php"
            val root = readJsonObject(composer)
            val phpSpec = (root?.get("require") as? JsonObject)?.get("php").str()
            frameworks += DetectedFramework("PHP", phpSpec, "composer.json", true)
            pm = pm ?: "composer"
        }

        return ManifestInfo(frameworks, runtimes, pm, notes)
    }

    private fun readNpmDeps(pkg: File, notes: MutableList<String>): Map<String, String> {
        val root = readJsonObject(pkg)
        if (root == null) {
            notes += "package.json tidak bisa dibaca sebagai JSON."
            return emptyMap()
        }
        val deps = linkedMapOf<String, String>()
        for (section in listOf("dependencies", "devDependencies")) {
            (root[section] as? JsonObject)?.forEach { (name, spec) ->
                deps.putIfAbsent(name, spec.str() ?: "")
            }
        }
        return deps
    }

    // ---------- env ----------

    private class EnvScan(val refs: List<EnvReference>, val declared: List<DeclaredEnv>)

    private fun scanEnv(root: File, files: List<File>): EnvScan {
        val refs = mutableListOf<EnvReference>()
        val declared = linkedMapOf<String, String>()

        for (f in files) {
            val rel = rel(root, f)
            if (f.name == ".env" || f.name.startsWith(".env.")) {
                // Hanya nama variabel yang diambil. Nilainya tidak pernah dibaca ke laporan.
                readSmallText(f)?.lineSequence()?.forEach { line ->
                    ENV_DECL.find(line)?.let { declared.putIfAbsent(it.groupValues[1], rel) }
                }
                continue
            }
            if (f.extension.lowercase() !in CODE_EXTS) continue
            val text = readSmallText(f, MAX_SCAN_BYTES) ?: continue
            text.lineSequence().forEachIndexed { index, line ->
                for (pattern in ENV_PATTERNS) {
                    for (m in pattern.findAll(line)) {
                        val name = m.groupValues[1]
                        refs += EnvReference(
                            name = name,
                            file = rel,
                            line = index + 1,
                            exposedToBrowser = PUBLIC_PREFIXES.any { name.startsWith(it) },
                        )
                    }
                }
            }
        }
        return EnvScan(refs, declared.map { DeclaredEnv(it.key, it.value) })
    }

    // ---------- util ----------

    private fun walk(root: File): List<File> {
        val out = mutableListOf<File>()
        val stack = ArrayDeque<File>()
        stack.addLast(root)
        while (stack.isNotEmpty() && out.size < MAX_FILES) {
            val dir = stack.removeLast()
            for (child in dir.listFiles().orEmpty().sortedBy { it.name }) {
                if (child.isDirectory) {
                    if (child.name !in IGNORED_DIRS) stack.addLast(child)
                } else if (child.isFile) {
                    out += child
                    if (out.size >= MAX_FILES) break
                }
            }
        }
        return out
    }

    private fun isManifest(f: File): Boolean =
        f.name in MANIFEST_NAMES || f.name == "firebase.json" || isSupabaseConfig(f)

    private fun isSupabaseConfig(f: File): Boolean =
        f.name == "config.toml" && f.parentFile?.name == "supabase"

    private fun covers(parent: File, child: File): Boolean =
        child == parent || child.path.startsWith(parent.path + File.separator)

    private fun rel(root: File, f: File): String = f.relativeTo(root).invariantSeparatorsPath

    private fun readSmallText(f: File, limit: Long = MAX_TEXT_BYTES): String? {
        if (!f.isFile || f.length() > limit) return null
        val bytes = f.readBytes()
        if (bytes.take(8000).any { it == 0.toByte() }) return null
        return String(bytes, Charsets.UTF_8)
    }

    private fun readJsonObject(f: File): JsonObject? {
        val text = readSmallText(f) ?: return null
        return runCatching { JSON.parseToJsonElement(text) as? JsonObject }.getOrNull()
    }

    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.contentOrNull

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true }

        const val MAX_FILES = 20_000
        const val MAX_TEXT_BYTES = 1L * 1024 * 1024
        const val MAX_SCAN_BYTES = 512L * 1024

        val IGNORED_DIRS = setOf(
            "node_modules", ".git", "dist", "build", ".next", "out", "vendor",
            "__pycache__", ".venv", "venv", ".gradle",
        )

        val MANIFEST_NAMES = setOf("package.json", "requirements.txt", "pyproject.toml", "composer.json")

        /** Dependency npm -> nama tampilan, dan apakah itu sisi backend. */
        val NPM_FRAMEWORKS = listOf(
            Triple("next", "Next.js", false),
            Triple("vite", "Vite", false),
            Triple("react", "React", false),
            Triple("vue", "Vue", false),
            Triple("@angular/core", "Angular", false),
            Triple("svelte", "Svelte", false),
            Triple("express", "Express", true),
        )

        val PY_FRAMEWORKS = listOf("flask" to "Flask", "fastapi" to "FastAPI")

        val CODE_EXTS = setOf("js", "jsx", "ts", "tsx", "mjs", "cjs", "vue", "svelte", "py", "php", "html", "htm")

        val ENV_PATTERNS = listOf(
            Regex("""process\.env\.([A-Za-z_][A-Za-z0-9_]*)"""),
            Regex("""import\.meta\.env\.([A-Za-z_][A-Za-z0-9_]*)"""),
            Regex("""os\.(?:environ\.get|getenv)\(\s*["']([A-Za-z_][A-Za-z0-9_]*)["']"""),
            Regex("""os\.environ\[\s*["']([A-Za-z_][A-Za-z0-9_]*)["']\s*]"""),
            Regex("""getenv\(\s*["']([A-Za-z_][A-Za-z0-9_]*)["']"""),
            Regex("""${'$'}_ENV\[\s*["']([A-Za-z_][A-Za-z0-9_]*)["']\s*]"""),
        )

        val ENV_DECL = Regex("""^\s*(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=""")

        /** Prefix yang membuat variabel ikut masuk bundle browser. */
        val PUBLIC_PREFIXES = listOf("NEXT_PUBLIC_", "VITE_", "REACT_APP_", "VUE_APP_", "NUXT_PUBLIC_", "EXPO_PUBLIC_", "PUBLIC_")

        val SECRET_WORDS = listOf("SECRET", "PASSWORD", "PRIVATE", "ADMIN", "TOKEN")

        /** Variabel bawaan tooling yang tidak perlu dideklarasikan pengguna. */
        val BUILTIN_ENV = setOf("NODE_ENV", "MODE", "PROD", "DEV", "BASE_URL")
    }
}
