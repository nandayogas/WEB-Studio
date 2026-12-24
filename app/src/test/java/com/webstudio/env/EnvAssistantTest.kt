package com.webstudio.env

import com.webstudio.detection.EnvReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvAssistantTest {

    @Test
    fun reportsConfiguredAndSensitiveStatus() {
        val refs = listOf(
            EnvReference("JWT_SECRET", "server.js", 2, false),
            EnvReference("VITE_API_URL", "src/main.jsx", 1, true),
        )
        val profile = EnvProfile(
            EnvProfileKind.DEVELOPMENT,
            listOf(
                EnvVar("JWT_SECRET", "", true),
                EnvVar("VITE_API_URL", "http://x", false),
            ),
        )
        val checks = EnvAssistant.check(refs, profile).associateBy { it.name }

        assertFalse(checks.getValue("JWT_SECRET").configured)
        assertTrue(checks.getValue("JWT_SECRET").sensitive)
        assertEquals(listOf("server.js:2"), checks.getValue("JWT_SECRET").sources)

        assertTrue(checks.getValue("VITE_API_URL").configured)
        assertFalse(checks.getValue("VITE_API_URL").sensitive)
    }

    @Test
    fun missingFromProfileIsNotConfigured() {
        val checks = EnvAssistant.check(
            listOf(EnvReference("DATABASE_URL", "app.py", 4, false)),
            EnvProfile(EnvProfileKind.TESTING),
        )
        assertFalse(checks.single().configured)
    }
}
