package com.webstudio.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeProbeTest {
    @Test
    fun missingToolIsNotAvailable() {
        val info = RuntimeProbe.probe("node") { null }
        assertFalse(info.available)
        assertNull(info.version)
    }

    @Test
    fun presentToolReportsVersion() {
        val fake = mapOf(
            "command -v node" to "/usr/bin/node\n",
            "node --version" to "v20.11.0\n",
        )
        val info = RuntimeProbe.probe("node") { fake[it] }
        assertTrue(info.available)
        assertEquals("v20.11.0", info.version)
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownToolIsRejected() {
        RuntimeProbe.probe("rm -rf /") { "" }
    }

    @Test
    fun parseVersionSkipsBlankLines() {
        assertEquals("Python 3.12.1", RuntimeProbe.parseVersion("\n\nPython 3.12.1\n"))
    }
}
