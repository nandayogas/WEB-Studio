package com.webstudio.env

import com.webstudio.storage.ProjectStorage
import com.webstudio.storage.EnvStore
import com.webstudio.storage.SecretCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EnvStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    /** Tiruan untuk test JVM. Implementasi Android memakai Android Keystore. */
    private class ReversibleCipher : SecretCipher {
        override fun encrypt(plain: String): String = "enc:" + plain.reversed()
        override fun decrypt(cipher: String): String = cipher.removePrefix("enc:").reversed()
    }

    private lateinit var storage: ProjectStorage
    private lateinit var store: EnvStore
    private lateinit var id: String

    @Before
    fun setUp() {
        storage = ProjectStorage(tmp.root)
        store = EnvStore(storage, ReversibleCipher())
        id = storage.create("demo").id
    }

    @Test
    fun secretIsEncryptedOnDiskButReadableThroughStore() {
        store.upsert(id, EnvProfileKind.DEVELOPMENT, EnvVar("JWT_SECRET", "rahasia-123", true))

        val raw = File(storage.projectDirectory(id), "env.json").readText()
        assertFalse(raw.contains("rahasia-123"))

        val v = store.load(id).getValue(EnvProfileKind.DEVELOPMENT).vars.single()
        assertEquals("rahasia-123", v.value)
        assertTrue(v.secret)
    }

    @Test
    fun importMarksSecretNamesAndKeepsProfilesSeparate() {
        val count = store.importText(id, EnvProfileKind.DEVELOPMENT, "API_URL=http://x\nDB_PASSWORD=pw123\n")
        assertEquals(2, count)

        val dev = store.load(id).getValue(EnvProfileKind.DEVELOPMENT).vars
        assertTrue(dev.first { it.name == "DB_PASSWORD" }.secret)
        assertFalse(dev.first { it.name == "API_URL" }.secret)

        assertTrue(store.load(id).getValue(EnvProfileKind.TESTING).vars.isEmpty())
    }

    @Test
    fun exportDoesNotContainSecretValues() {
        store.upsert(id, EnvProfileKind.DEVELOPMENT, EnvVar("JWT_SECRET", "rahasia-123", true))
        val out = store.exportText(id, EnvProfileKind.DEVELOPMENT)
        assertFalse(out.contains("rahasia-123"))
        assertTrue(out.contains("JWT_SECRET="))
    }

    @Test
    fun removeDeletesVariable() {
        store.upsert(id, EnvProfileKind.TESTING, EnvVar("API_URL", "http://x", false))
        store.remove(id, EnvProfileKind.TESTING, "API_URL")
        assertTrue(store.load(id).getValue(EnvProfileKind.TESTING).vars.isEmpty())
    }


    /** Tiruan yang bisa berpura-pura kuncinya sudah hilang. */
    private class FlakyCipher(var failDecrypt: Boolean = false) : SecretCipher {
        override fun encrypt(plain: String): String = "enc:" + plain.reversed()
        override fun decrypt(cipher: String): String {
            if (failDecrypt) throw java.security.GeneralSecurityException("kunci hilang")
            return cipher.removePrefix("enc:").reversed()
        }
    }

    @Test
    fun lostKeyMarksSecretUnreadableWithoutBreakingProfile() {
        val good = FlakyCipher()
        EnvStore(storage, good).apply {
            upsert(id, EnvProfileKind.DEVELOPMENT, EnvVar("JWT_SECRET", "rahasia-123", true))
            upsert(id, EnvProfileKind.DEVELOPMENT, EnvVar("API_URL", "http://x", false))
        }

        val lost = EnvStore(storage, FlakyCipher(failDecrypt = true))
        val vars = lost.load(id).getValue(EnvProfileKind.DEVELOPMENT).vars
        assertEquals("http://x", vars.first { it.name == "API_URL" }.value)
        val secret = vars.first { it.name == "JWT_SECRET" }
        assertTrue(secret.unreadable)
        assertEquals("", secret.value)
    }

    @Test
    fun unreadableSecretSurvivesEditOfOtherVariables() {
        EnvStore(storage, FlakyCipher()).upsert(id, EnvProfileKind.DEVELOPMENT, EnvVar("JWT_SECRET", "rahasia-123", true))

        val lost = EnvStore(storage, FlakyCipher(failDecrypt = true))
        lost.upsert(id, EnvProfileKind.DEVELOPMENT, EnvVar("API_URL", "http://y", false))

        val back = EnvStore(storage, FlakyCipher()).load(id).getValue(EnvProfileKind.DEVELOPMENT).vars
        val secret = back.first { it.name == "JWT_SECRET" }
        assertEquals("rahasia-123", secret.value)
        assertFalse(secret.unreadable)
    }

    @Test
    fun reenteringUnreadableSecretMakesItReadableAgain() {
        EnvStore(storage, FlakyCipher()).upsert(id, EnvProfileKind.DEVELOPMENT, EnvVar("JWT_SECRET", "lama", true))
        val lost = EnvStore(storage, FlakyCipher(failDecrypt = true))
        lost.upsert(id, EnvProfileKind.DEVELOPMENT, EnvVar("JWT_SECRET", "baru", true))

        val v = EnvStore(storage, FlakyCipher()).load(id).getValue(EnvProfileKind.DEVELOPMENT).vars.single()
        assertEquals("baru", v.value)
        assertFalse(v.unreadable)
    }
}
