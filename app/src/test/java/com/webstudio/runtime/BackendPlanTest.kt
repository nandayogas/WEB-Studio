package com.webstudio.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BackendPlanTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun write(path: String, text: String) = File(tmp.root, path).apply { parentFile?.mkdirs() }.writeText(text)

    @Test
    fun expressKeepsFixedPort() {
        write("server.js", "app.listen(4000)")
        val c = BackendPlan.choose(tmp.root, listOf("Express"), emptySet(), false)!!
        assertEquals("exec node server.js", c.command)
        assertEquals(4000, c.preferredPort)
    }

    @Test
    fun fullstackDoesNotReuseFrontendDevScript() {
        assertNull(BackendPlan.choose(tmp.root, listOf("Express"), setOf("dev"), true))
    }

    @Test
    fun flaskUsesModuleAndVariable() {
        write("app.py", "from flask import Flask\napi = Flask(__name__)\n")
        val c = BackendPlan.choose(tmp.root, listOf("Flask"), emptySet(), false)!!
        assertTrue(c.command.contains("--app app:api"))
    }

    @Test
    fun phpPrefersPublicFolder() {
        write("public/index.php", "<?php")
        assertTrue(BackendPlan.php(tmp.root)!!.command.endsWith("-t public"))
    }
}
