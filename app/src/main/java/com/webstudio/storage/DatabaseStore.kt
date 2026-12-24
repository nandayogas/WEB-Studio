package com.webstudio.storage

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * File SQLite per project (PRD 5.12). Disimpan di luar folder source, sehingga tidak ikut dilayani
 * server statis. Backup, pulihkan, dan hapus hanya boleh saat layanan berhenti.
 */
class DatabaseStore(projectDir: File) {
    private val dataDir = File(projectDir, "data")
    private val backupDir = File(projectDir, "backups")
    private val activeFile = File(dataDir, "active.txt")

    /** Lokasi database bernama [name]. Nama dibatasi agar tidak bisa keluar dari folder data. */
    fun file(name: String): File {
        require(NAME.matches(name)) { "Nama hanya boleh huruf, angka, strip, dan garis bawah (maks. 40)." }
        dataDir.mkdirs()
        return File(dataDir, "$name.db")
    }

    fun list(): List<String> = dataDir.listFiles().orEmpty()
        .filter { it.isFile && it.extension == "db" }.map { it.nameWithoutExtension }.sorted()

    fun active(): String? = activeFile.takeIf { it.isFile }?.readText()?.trim()?.takeIf { it in list() }

    fun setActive(name: String) {
        require(file(name).isFile) { "Database tidak ditemukan." }
        activeFile.writeText(name)
    }

    fun backups(name: String): List<File> = backupDir.listFiles().orEmpty()
        .filter { it.name.startsWith("$name@") }.sortedByDescending { it.name }

    fun backup(name: String, now: Long = System.currentTimeMillis()): File {
        val source = file(name)
        require(isSqlite(source)) { "File bukan database SQLite yang valid." }
        backupDir.mkdirs()
        return source.copyTo(File(backupDir, "$name@$now.db"), overwrite = false)
    }

    /** Memulihkan [backup]. Isi saat ini disimpan dulu sebagai backup pengaman. */
    fun restore(name: String, backup: File, now: Long = System.currentTimeMillis()) {
        require(backup in backups(name) && isSqlite(backup)) { "Backup tidak valid." }
        val target = file(name)
        if (isSqlite(target)) backup(name, now)
        val temp = File(dataDir, "$name.tmp")
        backup.copyTo(temp, overwrite = true)
        removeSidecars(target)
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    /** Menghapus database. Backup dibiarkan. */
    fun delete(name: String) {
        val target = file(name)
        removeSidecars(target)
        check(!target.exists() || target.delete()) { "Gagal menghapus database." }
    }

    /** Menambahkan lokasi database aktif. DATABASE_URL ke server lain tidak ditimpa. */
    fun inject(env: Map<String, String>): Map<String, String> {
        val path = active()?.let { file(it).absolutePath } ?: return env
        val out = env.toMutableMap()
        out["SQLITE_PATH"] = path
        val url = env["DATABASE_URL"].orEmpty()
        if (url.isBlank() || url.startsWith("sqlite:")) out["DATABASE_URL"] = "sqlite:$path"
        return out
    }

    private fun removeSidecars(db: File) {
        listOf("-wal", "-shm", "-journal").forEach { File(db.path + it).delete() }
    }

    private fun isSqlite(f: File): Boolean {
        if (!f.isFile || f.length() < 16) return false
        val head = ByteArray(16)
        f.inputStream().use { it.read(head) }
        return String(head, Charsets.ISO_8859_1) == "SQLite format 3\u0000"
    }

    private companion object {
        val NAME = Regex("""[A-Za-z0-9_-]{1,40}""")
    }
}
