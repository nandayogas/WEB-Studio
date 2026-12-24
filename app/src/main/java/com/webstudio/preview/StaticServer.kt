package com.webstudio.preview

import com.webstudio.importer.resolveInside
import com.webstudio.runtime.PortManager
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Server HTTP statis di 127.0.0.1 untuk project HTML/CSS/JS tanpa dev server (PRD 5.13).
 *
 * Keamanan:
 * - Hanya loopback, tidak pernah terbuka ke jaringan.
 * - File di luar folder project ditolak (symlink dan ".." ikut diperiksa).
 * - File dan folder yang namanya diawali titik (misalnya .env, .git) tidak pernah dilayani.
 * - Hanya GET dan HEAD. Tidak ada daftar isi folder.
 */
class StaticServer(private val root: File, preferredPort: Int? = null) : Closeable {
    private val loopback: InetAddress = InetAddress.getByName("127.0.0.1")
    private val server: ServerSocket
    private val pool: ExecutorService = Executors.newCachedThreadPool { r ->
        Thread(r, "static-server").apply { isDaemon = true }
    }

    val port: Int

    @Volatile
    private var running = true

    init {
        require(root.isDirectory) { "Folder preview tidak ditemukan." }
        val chosen = PortManager.pickFree(preferredPort)
        server = ServerSocket(chosen, 50, loopback)
        port = server.localPort
        Thread({ acceptLoop() }, "static-accept").apply { isDaemon = true }.start()
    }

    private fun acceptLoop() {
        while (running) {
            val socket = try {
                server.accept()
            } catch (e: IOException) {
                break
            }
            pool.execute {
                socket.use { s ->
                    s.soTimeout = 5_000
                    try {
                        handle(s.getInputStream(), s.getOutputStream())
                    } catch (e: IOException) {
                        // Koneksi terputus di tengah. Tidak perlu dicatat.
                    }
                }
            }
        }
    }

    internal fun handle(input: java.io.InputStream, output: OutputStream) {
        val reader = BufferedReader(InputStreamReader(BufferedInputStream(input), Charsets.ISO_8859_1))
        val requestLine = reader.readLine() ?: return
        var headerLines = 0
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            if (++headerLines > MAX_HEADERS) {
                respond(output, 431, "Header terlalu banyak", "text/plain; charset=utf-8", ByteArray(0), head = false)
                return
            }
        }

        val parts = requestLine.split(' ')
        if (parts.size != 3) {
            respond(output, 400, "Permintaan tidak valid", "text/plain; charset=utf-8", ByteArray(0), head = false)
            return
        }
        val method = parts[0]
        if (method != "GET" && method != "HEAD") {
            respond(output, 405, "Metode tidak diizinkan", "text/plain; charset=utf-8", ByteArray(0), head = false)
            return
        }
        val head = method == "HEAD"
        val file = resolve(parts[1])
        if (file == null) {
            respond(output, 404, "Tidak ditemukan", "text/plain; charset=utf-8", ByteArray(0), head)
            return
        }
        respond(output, 200, "OK", mimeTypeOf(file), file.readBytes(), head)
    }

    /** Mengubah target URL menjadi file di dalam root, atau null jika tidak boleh/tidak ada. */
    internal fun resolve(target: String): File? {
        val rawPath = target.substringBefore('?').substringBefore('#')
        if (!rawPath.startsWith("/")) return null
        val decoded = try {
            java.net.URLDecoder.decode(rawPath.replace("+", "%2B"), "UTF-8")
        } catch (e: IllegalArgumentException) {
            return null
        }
        val relative = decoded.trimStart('/')
        if (relative.split('/').any { it.startsWith(".") }) return null

        val candidate = try {
            resolveInside(root, relative)
        } catch (e: IllegalArgumentException) {
            return null
        }
        return when {
            candidate.isFile -> candidate
            candidate.isDirectory -> File(candidate, "index.html").takeIf { it.isFile }
            else -> null
        }
    }

    private fun respond(out: OutputStream, status: Int, reason: String, type: String, body: ByteArray, head: Boolean) {
        val header = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: $type\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.ISO_8859_1))
        if (!head) out.write(body)
        out.flush()
    }

    override fun close() {
        running = false
        server.close()
        pool.shutdownNow()
    }

    companion object {
        private const val MAX_HEADERS = 100

        private val MIME = mapOf(
            "html" to "text/html; charset=utf-8",
            "htm" to "text/html; charset=utf-8",
            "css" to "text/css; charset=utf-8",
            "js" to "text/javascript; charset=utf-8",
            "mjs" to "text/javascript; charset=utf-8",
            "json" to "application/json; charset=utf-8",
            "map" to "application/json; charset=utf-8",
            "txt" to "text/plain; charset=utf-8",
            "xml" to "application/xml; charset=utf-8",
            "svg" to "image/svg+xml",
            "png" to "image/png",
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "gif" to "image/gif",
            "webp" to "image/webp",
            "ico" to "image/x-icon",
            "woff" to "font/woff",
            "woff2" to "font/woff2",
            "ttf" to "font/ttf",
            "wasm" to "application/wasm",
        )

        fun mimeTypeOf(file: File): String =
            MIME[file.extension.lowercase()] ?: "application/octet-stream"
    }
}
