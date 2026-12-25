package com.nayze.studio.secret

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretMaskingTest {

    @Test
    fun detectsSecretLikeNames() {
        assertTrue(SecretMasking.isSecretName("API_KEY"))
        assertTrue(SecretMasking.isSecretName("KEY"))
        assertTrue(SecretMasking.isSecretName("JWT_SECRET"))
        assertTrue(SecretMasking.isSecretName("github_token"))
        assertTrue(SecretMasking.isSecretName("DB_PASSWORD"))
    }

    @Test
    fun ignoresNormalNames() {
        assertFalse(SecretMasking.isSecretName("KEYBOARD"))
        assertFalse(SecretMasking.isSecretName("MY_KEY_NAME"))
        assertFalse(SecretMasking.isSecretName("PUBLIC_URL"))
        assertFalse(SecretMasking.isSecretName("SECRETARY_NAME"))
    }

    @Test
    fun redactReplacesSecretValues() {
        val text = "GET /api?key=abcd1234 failed, token abcd1234 rejected"
        val out = SecretMasking.redact(text, listOf("abcd1234"))
        assertEquals("GET /api?key=${SecretMasking.MASK} failed, token ${SecretMasking.MASK} rejected", out)
    }

    @Test
    fun redactSkipsShortValues() {
        val text = "port 80 ok"
        assertEquals(text, SecretMasking.redact(text, listOf("80")))
    }

    @Test
    fun redactHandlesOverlappingValuesLongestFirst() {
        val text = "value secretlong here"
        val out = SecretMasking.redact(text, listOf("secret", "secretlong"))
        assertEquals("value ${SecretMasking.MASK} here", out)
    }
}
