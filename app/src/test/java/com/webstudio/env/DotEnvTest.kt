package com.webstudio.env

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DotEnvTest {

    @Test
    fun parsesCommentsQuotesAndExportKeyword() {
        val text = "# komentar\nexport API_URL=http://127.0.0.1:4000\nNAME=\"Web Studio\"\nTOKEN='abc def'\nEMPTY=\nTRAIL=value # catatan\n"
        val map = DotEnv.parse(text).toMap()
        assertEquals("http://127.0.0.1:4000", map["API_URL"])
        assertEquals("Web Studio", map["NAME"])
        assertEquals("abc def", map["TOKEN"])
        assertEquals("", map["EMPTY"])
        assertEquals("value", map["TRAIL"])
    }

    @Test
    fun exportHidesSecretValues() {
        val out = DotEnv.format(listOf(
            EnvVar("API_URL", "http://x", false),
            EnvVar("JWT_SECRET", "rahasia-banget", true),
        ))
        assertFalse(out.contains("rahasia-banget"))
        assertTrue(out.contains("API_URL=http://x"))
        assertTrue(out.contains("JWT_SECRET="))
    }

    @Test
    fun formatThenParseKeepsValuesWithSpaces() {
        val out = DotEnv.format(listOf(EnvVar("NAME", "Web Studio", false)))
        assertEquals("Web Studio", DotEnv.parse(out).toMap()["NAME"])
    }


    @Test
    fun quotedValueFollowedByCommentParsesCleanly() {
        val map = DotEnv.parse("A=\"abc\" # catatan\nB='x y' # lain\n").toMap()
        assertEquals("abc", map["A"])
        assertEquals("x y", map["B"])
    }
}
