package com.webstudio.storage

import com.webstudio.importer.resolveInside
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class SearchHit(val path: String, val line: Int, val text: String)

/**
 * Operasi file di dalam folder source sebuah project (Fase 2).
 *
 * Semua path bersifat relatif terhadap source dan selalu diperiksa agar tidak keluar dari folder
 * project. Folder source itu sendiri tidak bisa diubah atau dihapus lewat kelas ini.
 */
class ProjectFiles(private val storage: ProjectStorage) {

    /** Membaca file teks UTF-8. Menolak file biner, file bukan UTF-8, dan file di atas [MAX_EDIT_BYTES]. */
    fun readText(projectId: String, relativePath: String): String {
        val file = entry(projectId, relativePath)
        if (!file.isFile) throw IOException("File tidak ditemukan.")
        if (file.length() > MAX_EDIT_BYTES) throw IOException("File terlalu besar untuk diedit (maks 2 MB).")
        val bytes = file.readBytes()
        if (looksBinary(bytes)) throw IOException("File biner tidak bisa dibuka di editor.")
        return decodeUtf8(bytes)
    }

    /**
     * Menyimpan teks ke file yang sudah ada. Penulisan lewat file sementara lalu dipindahkan,
     * sehingga kegagalan di tengah tidak merusak isi file lama.
     */
    fun writeText(projectId: String, relativePath: String, text: String) {
        val file = entry(projectId, relativePath)
        if (!file.isFile) throw IOException("File tidak ditemukan.")
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_EDIT_BYTES) throw IOException("Isi terlalu besar untuk disimpan (maks 2 MB).")

        val tmp = File(file.parentFile, "${file.name}$TMP_MARK${System.nanoTime()}")
        try {
            tmp.writeBytes(bytes)
            try {
                Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            tmp.delete()
        }
    }

    /** Membuat file kosong di [parentPath] ("" berarti root). Mengembalikan path relatif file baru. */
    fun createFile(projectId: String, parentPath: String, name: String): String {
        val parent = folder(projectId, parentPath)
        val safe = validName(name)
        val target = File(parent, safe)
        if (target.exists()) throw IOException("\"$safe\" sudah ada.")
        if (!target.createNewFile()) throw IOException("Tidak bisa membuat file.")
        return join(parentPath, safe)
    }

    /** Membuat folder di [parentPath] ("" berarti root). Mengembalikan path relatif folder baru. */
    fun createFolder(projectId: String, parentPath: String, name: String): String {
        val parent = folder(projectId, parentPath)
        val safe = validName(name)
        val target = File(parent, safe)
        if (target.exists()) throw IOException("\"$safe\" sudah ada.")
        if (!target.mkdir()) throw IOException("Tidak bisa membuat folder.")
        return join(parentPath, safe)
    }

    /** Mengganti nama file atau folder. Mengembalikan path relatif yang baru. */
    fun rename(projectId: String, relativePath: String, newName: String): String {
        val source = entry(projectId, relativePath)
        val safe = validName(newName)
        val parentPath = relativePath.substringBeforeLast('/', "")
        val target = File(source.parentFile, safe)
        if (target.exists()) throw IOException("\"$safe\" sudah ada.")
        Files.move(source.toPath(), target.toPath())
        return join(parentPath, safe)
    }

    /**
     * Menghapus file, atau folder beserta isinya. Pemanggil WAJIB meminta konfirmasi pengguna
     * sebelum memanggil fungsi ini (PRD 5.2). Folder source utama tidak bisa dihapus.
     */
    fun delete(projectId: String, relativePath: String) {
        val target = entry(projectId, relativePath)
        if (!target.exists()) throw IOException("File tidak ditemukan.")
        if (!target.deleteRecursively()) throw IOException("Gagal menghapus.")
    }

    /** Daftar semua file teks di source (path relatif, diurutkan). Dibatasi [MAX_LISTED] entri. */
    fun listFiles(projectId: String): List<String> {
        val root = root(projectId)
        if (!root.isDirectory) return emptyList()
        return root.walkTopDown()
            .filter { it.isFile }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .sorted()
            .take(MAX_LISTED)
            .toList()
    }

    /**
     * Mencari [query] (tidak peka huruf besar-kecil) di semua file teks project.
     * Melewati file biner, file bukan UTF-8, dan file di atas [MAX_EDIT_BYTES]. Berhenti di [limit] hasil.
     */
    fun search(projectId: String, query: String, limit: Int = MAX_HITS): List<SearchHit> {
        if (query.isBlank()) return emptyList()
        val root = root(projectId)
        val hits = mutableListOf<SearchHit>()
        for (rel in listFiles(projectId)) {
            if (hits.size >= limit) break
            val file = resolveInside(root, rel)
            if (file.length() > MAX_EDIT_BYTES) continue
            val bytes = file.readBytes()
            if (looksBinary(bytes)) continue
            val text = runCatching { decodeUtf8(bytes) }.getOrNull() ?: continue
            text.lineSequence().forEachIndexed { index, line ->
                if (hits.size < limit && line.contains(query, ignoreCase = true)) {
                    hits += SearchHit(rel, index + 1, line.trim().take(MAX_PREVIEW_CHARS))
                }
            }
        }
        return hits
    }

    private fun root(projectId: String): File = storage.sourceDir(projectId).canonicalFile

    /** Path file yang sudah dipastikan berada di dalam source dan bukan folder source itu sendiri. */
    private fun entry(projectId: String, relativePath: String): File {
        require(relativePath.isNotEmpty()) { "Path file kosong." }
        val root = root(projectId)
        val target = resolveInside(root, relativePath)
        require(target.canonicalPath != root.canonicalPath) { "Folder utama project tidak bisa dipilih." }
        return target
    }

    /** Folder tujuan. Untuk project yang belum pernah diimpor, folder source dibuat saat dibutuhkan. */
    private fun folder(projectId: String, parentPath: String): File {
        val root = root(projectId)
        root.mkdirs()
        val dir = if (parentPath.isEmpty()) root else resolveInside(root, parentPath)
        if (!dir.isDirectory) throw IOException("Folder tidak ditemukan.")
        return dir
    }

    private fun validName(raw: String): String {
        val name = raw.trim()
        require(name.isNotEmpty()) { "Nama tidak boleh kosong." }
        require(name.length <= MAX_NAME_LENGTH) { "Nama maksimal $MAX_NAME_LENGTH karakter." }
        require(name != "." && name != "..") { "Nama tidak valid." }
        require(name.none { it.isISOControl() || it == '/' || it == '\\' }) {
            "Nama tidak boleh berisi / atau \\."
        }
        return name
    }

    private fun join(parentPath: String, name: String): String =
        if (parentPath.isEmpty()) name else "$parentPath/$name"

    private companion object {
        const val MAX_EDIT_BYTES = 2L * 1024 * 1024
        const val MAX_NAME_LENGTH = 120
        const val MAX_LISTED = 5000
        const val MAX_HITS = 200
        const val MAX_PREVIEW_CHARS = 200
        const val TMP_MARK = ".wstmp-"

        fun looksBinary(bytes: ByteArray): Boolean = bytes.take(8000).any { it == 0.toByte() }

        fun decodeUtf8(bytes: ByteArray): String = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (e: CharacterCodingException) {
            throw IOException("File bukan UTF-8, tidak bisa diedit.", e)
        }
    }
}
