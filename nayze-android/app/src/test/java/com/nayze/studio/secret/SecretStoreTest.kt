package com.nayze.studio.secret

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Base64

/** Cipher tiruan untuk JVM. Bukan enkripsi sungguhan, hanya memastikan format dan alurnya benar. */
class ReverseCipher : SecretCipher {
    override fun encrypt(plain: String): String =
        Base64.getEncoder().encodeToString(plain.reversed().toByteArray(Charsets.UTF_8))

    override fun decrypt(payload: String): String =
        String(Base64.getDecoder().decode(payload), Charsets.UTF_8).reversed()
}

/** Meniru kunci yang sudah hilang: semua dekripsi gagal. */
class BrokenCipher : SecretCipher {
    override fun encrypt(plain: String): String = "x"
    override fun decrypt(payload: String): String = throw IllegalStateException("kunci hilang")
}

class SecretStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun storeFile(): File = File(tmp.root, "dev.env.enc")

    @Test
    fun putThenRevealReturnsValue() {
        val store = SecretStore(storeFile(), ReverseCipher())
        store.put("API_KEY", "sk-test-12345")
        assertEquals("sk-test-12345", store.reveal("API_KEY"))
    }

    @Test
    fun fileDoesNotContainPlaintextValue() {
        val store = SecretStore(storeFile(), ReverseCipher())
        store.put("DB_PASSWORD", "super-secret-value")
        val content = storeFile().readText()
        assertFalse(content.contains("super-secret-value"))
        assertTrue(content.contains("DB_PASSWORD="))
    }

    @Test
    fun listReturnsNamesAndSecretFlag() {
        val store = SecretStore(storeFile(), ReverseCipher())
        store.put("API_BASE_URL", "http://127.0.0.1:4000")
        store.put("JWT_SECRET", "abc")
        val entries = store.list()
        assertEquals(listOf("API_BASE_URL", "JWT_SECRET"), entries.map { it.name })
        assertEquals(listOf(false, true), entries.map { it.looksSecret })
    }

    @Test
    fun updatingOneKeyKeepsOtherPayloadsUnchanged() {
        val store = SecretStore(storeFile(), ReverseCipher())
        store.put("A_KEY", "first-value")
        store.put("B_KEY", "second-value")
        val before = storeFile().readLines().first { it.startsWith("A_KEY=") }
        store.put("B_KEY", "changed-value")
        val after = storeFile().readLines().first { it.startsWith("A_KEY=") }
        assertEquals(before, after)
        assertEquals("changed-value", store.reveal("B_KEY"))
    }

    @Test
    fun removeDeletesEntry() {
        val store = SecretStore(storeFile(), ReverseCipher())
        store.put("TOKEN_X", "value-1")
        store.remove("TOKEN_X")
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun rejectsInvalidName() {
        val store = SecretStore(storeFile(), ReverseCipher())
        try {
            store.put("bad-name", "v")
            fail("nama tidak valid harus ditolak")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun unreadableSecretIsReportedAndPreserved() {
        val file = storeFile()
        SecretStore(file, ReverseCipher()).apply {
            put("KEEP_ME", "hello-world")
            put("LOST_KEY", "gone-soon")
        }
        // Kunci hilang: reveal gagal, tetapi daftar nama tetap tampil.
        val broken = SecretStore(file, BrokenCipher())
        assertEquals(2, broken.list().size)
        try {
            broken.reveal("LOST_KEY")
            fail("harus gagal")
        } catch (e: SecretUnavailableException) {
            assertEquals("LOST_KEY", e.name)
        }
        // Menulis variabel lain tidak boleh merusak payload yang tidak bisa dibuka.
        val payloadBefore = file.readLines().first { it.startsWith("LOST_KEY=") }
        broken.put("NEW_ONE", "fresh")
        val payloadAfter = file.readLines().first { it.startsWith("LOST_KEY=") }
        assertEquals(payloadBefore, payloadAfter)
    }
}
