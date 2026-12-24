package com.webstudio.runtime

import java.io.File

/** Shell sistem Android, atau /bin/sh saat dijalankan di JVM (unit test). */
fun defaultShell(): String = if (File("/system/bin/sh").exists()) "/system/bin/sh" else "/bin/sh"

/**
 * Menjalankan satu perintah shell dan mengembalikan outputnya.
 * Mengembalikan null jika perintah gagal, habis waktu, atau tidak ditemukan.
 */
class ShellRunner(private val shell: String = defaultShell()) {
    fun run(command: String, workDir: File? = null, timeoutMs: Long = 10_000): String? {
        return try {
            val builder = ProcessBuilder(shell, "-c", command).redirectErrorStream(true)
            workDir?.let { builder.directory(it) }
            val process = builder.start()
            if (!process.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                return null
            }
            val out = process.inputStream.bufferedReader().readText()
            if (process.exitValue() == 0) out else null
        } catch (e: Exception) {
            null
        }
    }
}
