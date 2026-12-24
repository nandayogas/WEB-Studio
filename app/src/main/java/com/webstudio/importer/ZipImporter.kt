package com.webstudio.importer

import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Collections

data class ImportLimits(
    val maxEntries: Int = 20_000,
    val maxDepth: Int = 32,
    val maxFileBytes: Long = 256L * 1024 * 1024,
    val maxTotalBytes: Long = 1024L * 1024 * 1024,
)

sealed class ImportResult {
    data class Success(
        val projectSource: File,
        val fileCount: Int,
        val totalBytes: Long,
        /** Folder pembungkus yang dilewati saat impor, atau null jika file ada langsung di root arsip. */
        val strippedRootFolder: String?,
    ) : ImportResult()

    data class Failure(val message: String) : ImportResult()
}

class ImportException(message: String) : Exception(message)

/**
 * Mengekstrak arsip ZIP ke folder source sebuah project.
 *
 * Tidak pernah menjalankan script dari project. Ekstraksi dilakukan dulu di folder staging,
 * sehingga kegagalan tidak meninggalkan project setengah jadi. Arsip asli tidak diubah.
 */
class ZipImporter(private val limits: ImportLimits = ImportLimits()) {

    fun importInto(archive: File, destination: File): ImportResult {
        if (destination.exists() && (!destination.isDirectory || destination.listFiles()?.isNotEmpty() == true)) {
            return ImportResult.Failure("Folder tujuan sudah berisi file. Impor hanya bisa ke project kosong.")
        }

        val staging = File(destination.absoluteFile.parentFile, ".staging-${System.nanoTime()}")
        try {
            if (!staging.mkdirs()) return ImportResult.Failure("Tidak bisa membuat folder sementara.")

            val stats = extract(archive, staging)
            if (stats.fileCount == 0) return ImportResult.Failure("Arsip tidak berisi file.")

            val root = unwrapSingleFolder(staging)
            if (destination.exists()) destination.delete()
            if (!root.renameTo(destination)) {
                return ImportResult.Failure("Gagal memindahkan hasil ekstraksi ke folder project.")
            }
            return ImportResult.Success(
                projectSource = destination,
                fileCount = stats.fileCount,
                totalBytes = stats.totalBytes,
                strippedRootFolder = if (root != staging) root.name else null,
            )
        } catch (e: ImportException) {
            return ImportResult.Failure(e.message ?: "Arsip tidak valid.")
        } catch (e: IOException) {
            return ImportResult.Failure("Gagal membaca arsip: ${e.message}")
        } finally {
            staging.deleteRecursively()
        }
    }

    private data class Stats(val fileCount: Int, val totalBytes: Long)

    private fun extract(archive: File, staging: File): Stats {
        var fileCount = 0
        var totalBytes = 0L

        // ZipFile membaca central directory, sehingga atribut symlink Unix tersedia.
        ZipFile(archive).use { zip ->
            val entries = Collections.list(zip.entries)
            if (entries.size > limits.maxEntries) {
                throw ImportException("Arsip berisi lebih dari ${limits.maxEntries} entri.")
            }

            for (entry in entries) {
                if (entry.isUnixSymlink) {
                    throw ImportException("Arsip berisi symbolic link (${entry.name}). Entri ini ditolak demi keamanan.")
                }
                val relative = sanitize(entry.name) ?: continue
                val target = try {
                    resolveInside(staging, relative)
                } catch (e: IllegalArgumentException) {
                    throw ImportException("Path tidak aman: ${entry.name}")
                }

                if (entry.isDirectory) {
                    target.mkdirs()
                    continue
                }
                if (entry.size > limits.maxFileBytes) {
                    throw ImportException("File terlalu besar: ${entry.name}")
                }

                target.parentFile?.mkdirs()
                val written = zip.getInputStream(entry).use { input ->
                    target.outputStream().use { output ->
                        copyLimited(input, output, entry.name, totalBytes)
                    }
                }
                totalBytes += written
                fileCount++
            }
        }
        return Stats(fileCount, totalBytes)
    }

    /** Mengembalikan path relatif yang aman, null untuk entri kosong atau ".", dan melempar error untuk path berbahaya. */
    private fun sanitize(rawName: String): String? {
        val name = rawName.replace('\\', '/')
        if (name.startsWith("/") || WINDOWS_DRIVE.containsMatchIn(name)) {
            throw ImportException("Path absolut ditolak: $rawName")
        }
        val parts = name.split('/').filter { it.isNotEmpty() && it != "." }
        if (parts.isEmpty()) return null
        if (parts.any { it == ".." }) throw ImportException("Path traversal ditolak: $rawName")
        if (parts.size > limits.maxDepth) throw ImportException("Struktur folder terlalu dalam: $rawName")
        return parts.joinToString("/")
    }

    private fun copyLimited(input: InputStream, output: OutputStream, name: String, totalSoFar: Long): Long {
        val buffer = ByteArray(64 * 1024)
        var written = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            written += read
            if (written > limits.maxFileBytes) throw ImportException("File terlalu besar: $name")
            if (totalSoFar + written > limits.maxTotalBytes) {
                throw ImportException("Total isi arsip melebihi batas ${limits.maxTotalBytes / (1024 * 1024)} MB.")
            }
            output.write(buffer, 0, read)
        }
        return written
    }

    /** Jika arsip hanya berisi satu folder pembungkus, gunakan isi folder itu sebagai root project. */
    private fun unwrapSingleFolder(staging: File): File {
        var current = staging
        var children = listChildren(current)
        while (children.size == 1 && children[0].isDirectory) {
            current = children[0]
            children = listChildren(current)
        }
        return current
    }

    private fun listChildren(dir: File): List<File> =
        dir.listFiles().orEmpty().filter { it.name != "__MACOSX" }

    private companion object {
        val WINDOWS_DRIVE = Regex("^[A-Za-z]:")
    }
}
