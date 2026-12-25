package com.nayze.studio.secret

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class SecretEntry(val name: String, val looksSecret: Boolean)

/**
 * Penyimpanan variabel per profil. File berisi baris "NAMA=payload", dan payload selalu terenkripsi.
 * Nama variabel tidak dianggap rahasia dan disimpan apa adanya.
 */
class SecretStore(private val file: File, private val cipher: SecretCipher) {

    /** Daftar nama variabel. Nilai tidak didekripsi di sini. */
    fun list(): List<SecretEntry> =
        readRaw().keys.map { SecretEntry(it, SecretMasking.isSecretName(it)) }

    fun put(name: String, value: String) {
        require(NAME.matches(name)) { "Nama variabel tidak valid: $name" }
        val raw = readRaw()
        raw[name] = cipher.encrypt(value)
        writeRaw(raw)
    }

    /**
     * Membuka nilai satu variabel. Hanya dipanggil saat pengguna meminta reveal.
     * Gagal dengan [SecretUnavailableException] jika payload tidak bisa didekripsi.
     */
    fun reveal(name: String): String {
        val payload = readRaw()[name] ?: throw NoSuchElementException("Variabel '$name' tidak ada")
        return try {
            cipher.decrypt(payload)
        } catch (e: Exception) {
            throw SecretUnavailableException(name)
        }
    }

    fun remove(name: String) {
        val raw = readRaw()
        if (raw.remove(name) != null) writeRaw(raw)
    }

    private fun readRaw(): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>()
        if (!file.exists()) return map
        file.forEachLine(StandardCharsets.UTF_8) { line ->
            val idx = line.indexOf('=')
            if (idx > 0) map[line.substring(0, idx)] = line.substring(idx + 1)
        }
        return map
    }

    /** Payload yang tidak bisa dibuka tetap disalin apa adanya saat variabel lain diubah. */
    private fun writeRaw(map: Map<String, String>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        val content = map.entries.joinToString(separator = "") { "${it.key}=${it.value}\n" }
        tmp.writeText(content, StandardCharsets.UTF_8)
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    companion object {
        private val NAME = Regex("^[A-Za-z_][A-Za-z0-9_]*$")
    }
}
