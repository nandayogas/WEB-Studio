package com.webstudio.runtime

import org.junit.Assert.assertEquals
import org.junit.Test

class BackendLinkTest {
    @Test
    fun apiUrlFollowsBackendPortAndKeepsPath() {
        val out = BackendLink.inject(emptyMap(), mapOf("VITE_API_URL" to "http://localhost:5000/api"), emptySet(), 41000)
        assertEquals("http://127.0.0.1:41000/api", out["VITE_API_URL"])
    }

    @Test
    fun remoteApiIsKept() {
        val env = mapOf("VITE_API_URL" to "https://api.example.com")
        assertEquals(env, BackendLink.inject(env, emptyMap(), emptySet(), 41000))
    }

    @Test
    fun missingValueIsFilled() {
        val out = BackendLink.inject(emptyMap(), emptyMap(), setOf("NEXT_PUBLIC_BACKEND_URL"), 41000)
        assertEquals("http://127.0.0.1:41000", out["NEXT_PUBLIC_BACKEND_URL"])
    }

    @Test
    fun backendSecretsAreDropped() {
        val env = mapOf("JWT_SECRET" to "x", "VITE_KEY" to "y", "APP_NAME" to "z")
        val out = BackendLink.withoutBackendSecrets(env) { name, _ -> "SECRET" in name || "KEY" in name }
        assertEquals(setOf("VITE_KEY", "APP_NAME"), out.keys)
    }
}
