package com.webstudio.env

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EnvMaskingTest {

    @Test
    fun secretsAreMaskedUnlessRevealed() {
        val secret = EnvVar("JWT_SECRET", "abcd1234", true)
        assertEquals(EnvMasking.MASK, EnvMasking.display(secret, revealed = false))
        assertEquals("abcd1234", EnvMasking.display(secret, revealed = true))
        assertEquals("http://x", EnvMasking.display(EnvVar("URL", "http://x", false), revealed = false))
    }

    @Test
    fun redactRemovesSecretValuesFromLogs() {
        val out = EnvMasking.redact("login dengan abcd1234 berhasil", listOf("abcd1234"))
        assertFalse(out.contains("abcd1234"))
    }

    @Test
    fun shortValuesAreSkippedToAvoidMangling() {
        assertEquals("a b c", EnvMasking.redact("a b c", listOf("b")))
    }
}
