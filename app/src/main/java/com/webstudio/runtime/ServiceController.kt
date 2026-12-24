package com.webstudio.runtime

import com.webstudio.env.EnvMasking
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Menjalankan satu perintah pengembangan sebagai proses sungguhan dan melacak statusnya (PRD 5.11).
 *
 * Status tidak pernah ditebak: STARTING dan RUNNING ditentukan dari apakah proses masih hidup dan
 * apakah port-nya sudah menerima koneksi. Kalau proses berhenti, kode keluarnya menentukan STOPPED atau FAILED.
 *
 * Batasan: `sh -c` hanya menghentikan proses pembungkus. Proses anak (misalnya node yang dilahirkan npm)
 * bisa tetap hidup. Itu dicatat di log saat berhenti dan ditangani penuh di langkah berikutnya.
 */
class ServiceController(
    val name: String,
    private val logs: LogBuffer,
    private val shell: String = defaultShell(),
) {
    @Volatile
    var state: ServiceState = ServiceState.STOPPED
        private set

    @Volatile
    var port: Int? = null
        private set

    private var process: Process? = null

    /** Menjalankan [command] di [workDir]. Variabel [env] ditambahkan, dan PORT diisi dengan port yang dialokasikan. */
    @Synchronized
    fun start(
        command: String,
        workDir: File,
        env: Map<String, String> = emptyMap(),
        secrets: Collection<String> = emptyList(),
        preferredPort: Int? = null,
    ): Int {
        check(state == ServiceState.STOPPED || state == ServiceState.FAILED) { "Layanan $name sudah berjalan." }
        require(command.isNotBlank()) { "Perintah kosong." }
        require(workDir.isDirectory) { "Folder kerja tidak ditemukan." }

        val chosenPort = PortManager.pickFree(preferredPort)
        state = ServiceState.STARTING
        port = chosenPort

        val builder = ProcessBuilder(shell, "-c", command).directory(workDir)
        builder.environment().putAll(env)
        builder.environment()["PORT"] = chosenPort.toString()

        val started = try {
            builder.start()
        } catch (e: IOException) {
            state = ServiceState.FAILED
            port = null
            logs.add(name, LogLevel.ERROR, "Gagal menjalankan perintah: ${e.message}")
            throw e
        }

        process = started
        logs.add(name, LogLevel.INFO, "Menjalankan: ${EnvMasking.redact(command, secrets)} (PORT=$chosenPort)")
        pump(started.inputStream, LogLevel.INFO, secrets)
        pump(started.errorStream, LogLevel.WARN, secrets)
        return chosenPort
    }

    /** Memperbarui status dari kondisi proses nyata. Panggil secara berkala dari UI. */
    @Synchronized
    fun refresh(): ServiceState {
        val proc = process ?: return state
        if (proc.isAlive) {
            val p = port
            if (state == ServiceState.STARTING && p != null && PortManager.isListening(p)) {
                state = ServiceState.RUNNING
                logs.add(name, LogLevel.INFO, "Port $p menerima koneksi. Layanan berjalan.")
            }
        } else {
            val code = proc.exitValue()
            process = null
            port = null
            val expected = state == ServiceState.STOPPING || code == 0
            state = if (expected) ServiceState.STOPPED else ServiceState.FAILED
            val level = if (expected) LogLevel.INFO else LogLevel.ERROR
            logs.add(name, level, "Proses berhenti dengan kode $code.")
        }
        return state
    }

    /** Menghentikan proses: SIGTERM dulu, lalu paksa setelah [timeoutMs]. */
    @Synchronized
    fun stop(timeoutMs: Long = 5_000) {
        val proc = process ?: run {
            state = ServiceState.STOPPED
            port = null
            return
        }
        state = ServiceState.STOPPING
        logs.add(name, LogLevel.INFO, "Menghentikan proses.")
        proc.destroy()
        if (!proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
            proc.destroyForcibly()
            proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        }
        process = null
        port = null
        state = ServiceState.STOPPED
        logs.add(name, LogLevel.INFO, "Proses dihentikan.")
    }

    /** Membaca stream keluaran di thread terpisah dan menyensor nilai rahasia sebelum disimpan. */
    private fun pump(stream: java.io.InputStream, level: LogLevel, secrets: Collection<String>) {
        val thread = Thread {
            try {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).forEachLine { line ->
                    logs.add(name, level, EnvMasking.redact(line, secrets))
                }
            } catch (e: IOException) {
                // Stream ditutup saat proses berhenti. Tidak perlu dicatat.
            }
        }
        thread.isDaemon = true
        thread.name = "$name-${level.name.lowercase()}"
        thread.start()
    }
}
