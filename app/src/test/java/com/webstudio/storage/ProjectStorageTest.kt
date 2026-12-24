package com.webstudio.storage

import com.webstudio.importer.ImportResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ProjectStorageTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun storage() = ProjectStorage(tmp.newFolder("base"))

    @Test
    fun createRenameAndDelete() {
        val s = storage()
        val p = s.create("  Toko Saya  ")
        assertEquals("Toko Saya", p.name)
        assertEquals(listOf(p.id), s.list().map { it.id })

        s.rename(p.id, "Blog")
        assertEquals("Blog", s.get(p.id)?.name)

        s.delete(p.id)
        assertTrue(s.list().isEmpty())
    }

    @Test
    fun rejectsInvalidNamesAndIds() {
        val s = storage()
        assertThrows(IllegalArgumentException::class.java) { s.create("   ") }
        assertThrows(IllegalArgumentException::class.java) { s.create("a/b") }
        assertThrows(IllegalArgumentException::class.java) { s.get("../../etc") }
    }

    @Test
    fun importZipKeepsOriginalAndExtractsSource() {
        val s = storage()
        val p = s.create("Web")

        val zip = ByteArrayOutputStream().also { bos ->
            ZipOutputStream(bos).use { z ->
                z.putNextEntry(ZipEntry("index.html"))
                z.write("<p>x</p>".toByteArray())
                z.closeEntry()
            }
        }.toByteArray()

        val result = s.importZip(p.id, ByteArrayInputStream(zip), "web.zip")

        assertTrue(result is ImportResult.Success)
        assertEquals("web.zip", s.get(p.id)?.importedFrom)
        assertEquals(listOf("index.html"), s.listFiles(p.id).map { it.name })
        assertTrue(File(s.sourceDir(p.id).parentFile, "original/archive.zip").isFile)
    }
}
