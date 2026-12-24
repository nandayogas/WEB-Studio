package com.webstudio.storage

import com.webstudio.importer.ImportResult
import com.webstudio.importer.ZipImporter
import com.webstudio.importer.resolveInside
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/** Metadata project, disimpan sebagai project.json di folder project. */
@Serializable
data class ProjectMeta(
    val id: String,
    val name: String,
    val createdAt: Long,
    val importedFrom: String? = null,
)

data class FileNode(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val size: Long,
)

/**
 * Penyimpanan project lokal. Tata letak:
 *
 *   <baseDir>/projects/<id>/project.json
 *   <baseDir>/projects/<id>/original/archive.zip   (arsip asli hasil impor)
 *   <baseDir>/projects/<id>/source/...             (source code)
 *
 * Folder dinamai dengan ID, bukan nama, sehingga rename tidak memindahkan file.
 */
class ProjectStorage(
    baseDir: File,
    private val importer: ZipImporter = ZipImporter(),
) {
    private val projectsDir = File(baseDir, "projects").apply { mkdirs() }
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun create(name: String, now: Long = System.currentTimeMillis()): ProjectMeta {
        val meta = ProjectMeta(UUID.randomUUID().toString(), validateName(name), now)
        val dir = projectDir(meta.id)
        if (!dir.mkdirs()) throw IOException("Tidak bisa membuat folder project.")
        writeMeta(dir, meta)
        return meta
    }

    fun list(): List<ProjectMeta> = projectsDir.listFiles().orEmpty()
        .filter { it.isDirectory }
        .mapNotNull { readMeta(it) }
        .sortedByDescending { it.createdAt }

    fun get(id: String): ProjectMeta? = readMeta(projectDir(id))

    fun rename(id: String, newName: String): ProjectMeta {
        val dir = projectDir(id)
        val current = readMeta(dir) ?: throw IOException("Project tidak ditemukan.")
        val updated = current.copy(name = validateName(newName))
        writeMeta(dir, updated)
        return updated
    }

    /**
     * Menghapus seluruh folder project, termasuk source dan arsip asli.
     * Pemanggil WAJIB meminta konfirmasi pengguna sebelum memanggil fungsi ini.
     */
    fun delete(id: String) {
        val dir = projectDir(id)
        if (!dir.deleteRecursively()) throw IOException("Gagal menghapus project.")
    }

    fun sourceDir(id: String): File = File(projectDir(id), SOURCE)

    /** Folder metadata project (project.json, env.json). Dipakai modul lain yang menyimpan data per project. */
    fun projectDirectory(id: String): File = projectDir(id)

    /** Total ukuran seluruh file di dalam folder project (termasuk arsip asli dan metadata). */
    fun storageUsage(): Long = projectsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    /**
     * Menyimpan salinan arsip asli lalu mengekstrak isinya ke source.
     * Hanya berhasil untuk project yang source-nya belum berisi file.
     */
    fun importZip(id: String, archive: InputStream, originalName: String): ImportResult {
        val dir = projectDir(id)
        val meta = readMeta(dir) ?: return ImportResult.Failure("Project tidak ditemukan.")

        val originalDir = File(dir, ORIGINAL).apply { mkdirs() }
        val savedArchive = File(originalDir, "archive.zip")
        archive.use { input -> savedArchive.outputStream().use { input.copyTo(it) } }

        val result = importer.importInto(savedArchive, sourceDir(id))
        if (result is ImportResult.Success) {
            writeMeta(dir, meta.copy(importedFrom = originalName))
        }
        return result
    }

    /** Daftar isi folder di dalam source. [relativePath] kosong berarti root project. */
    fun listFiles(id: String, relativePath: String = ""): List<FileNode> {
        val root = sourceDir(id).canonicalFile
        if (!root.isDirectory) return emptyList()
        val dir = resolveInside(root, relativePath)
        return dir.listFiles().orEmpty()
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
            .map { child ->
                FileNode(
                    name = child.name,
                    relativePath = if (relativePath.isEmpty()) child.name else "$relativePath/${child.name}",
                    isDirectory = child.isDirectory,
                    size = if (child.isFile) child.length() else 0L,
                )
            }
    }

    private fun projectDir(id: String): File {
        require(ID_PATTERN.matches(id)) { "ID project tidak valid." }
        return File(projectsDir, id)
    }

    private fun readMeta(dir: File): ProjectMeta? {
        val file = File(dir, META)
        if (!file.isFile) return null
        return try {
            json.decodeFromString(ProjectMeta.serializer(), file.readText())
        } catch (e: SerializationException) {
            throw IOException("project.json rusak di ${dir.name}", e)
        }
    }

    private fun writeMeta(dir: File, meta: ProjectMeta) {
        File(dir, META).writeText(json.encodeToString(ProjectMeta.serializer(), meta))
    }

    private fun validateName(raw: String): String {
        val name = raw.trim()
        require(name.isNotEmpty()) { "Nama project tidak boleh kosong." }
        require(name.length <= MAX_NAME_LENGTH) { "Nama project maksimal $MAX_NAME_LENGTH karakter." }
        require(name.none { it.isISOControl() || it == '/' || it == '\\' }) {
            "Nama project tidak boleh berisi / atau \\."
        }
        return name
    }

    private companion object {
        const val SOURCE = "source"
        const val ORIGINAL = "original"
        const val META = "project.json"
        const val MAX_NAME_LENGTH = 80
        val ID_PATTERN = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    }
}
