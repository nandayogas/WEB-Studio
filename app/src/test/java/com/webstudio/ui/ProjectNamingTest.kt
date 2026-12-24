package com.webstudio.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectNamingTest {

    @Test
    fun removesZipExtensionCaseInsensitively() {
        assertEquals("Toko Saya", projectNameFrom("Toko Saya.zip"))
        assertEquals("Blog", projectNameFrom("Blog.ZIP"))
    }

    @Test
    fun replacesForbiddenCharacters() {
        assertEquals("a_b_c", projectNameFrom("a/b\\c.zip"))
    }

    @Test
    fun fallsBackWhenNameIsEmpty() {
        assertEquals("Impor ZIP", projectNameFrom(".zip"))
        assertEquals("Impor ZIP", projectNameFrom("   "))
    }

    @Test
    fun truncatesLongNames() {
        val long = "x".repeat(200) + ".zip"
        assertEquals(MAX_PROJECT_NAME_LENGTH, projectNameFrom(long).length)
    }
}
