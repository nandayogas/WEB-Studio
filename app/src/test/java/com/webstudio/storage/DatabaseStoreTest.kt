package com.webstudio.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DatabaseStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val header = "SQLite format 3\u0000"

    @Test
    fun restoreBringsBackBackupAndKeepsSafetyCopy() {
        val store = DatabaseStore(tmp.root)
        store.file("app").writeText(header + "lama")
        val backup = store.backup("app", 1)
        store.file("app").writeText(header + "baru")
        store.restore("app", backup, 2)
        assertEquals(header + "lama", store.file("app").readText())
        assertEquals(2, store.backups("app").size)
    }

    @Test
    fun remoteDatabaseUrlIsKept() {
        val store = DatabaseStore(tmp.root)
        store.file("app").writeText(header)
        store.setActive("app")
        val out = store.inject(mapOf("DATABASE_URL" to "postgres://host/db"))
        assertEquals("postgres://host/db", out["DATABASE_URL"])
        assertTrue(out.getValue("SQLITE_PATH").endsWith("app.db"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pathTraversalNameIsRejected() {
        DatabaseStore(tmp.root).file("../x")
    }
}
