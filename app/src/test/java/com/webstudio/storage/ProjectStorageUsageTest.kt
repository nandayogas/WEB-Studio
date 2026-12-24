package com.webstudio.storage

import com.webstudio.importer.ImportResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ProjectStorageUsageTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun zipOf(name: String, data: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            z.putNextEntry(ZipEntry(name))
            z.write(data)
            z.closeEntry()
        }
        return bos.toByteArray()
    }

    @Test
    fun usageGrowsWithImportAndReturnsToZeroAfterDelete() {
        val s = ProjectStorage(tmp.newFolder("base"))
        val before = s.storageUsage()

        val p = s.create("Usage")
        val result = s.importZip(
            p.id,
            ByteArrayInputStream(zipOf("app.js", ByteArray(4096) { 1 })),
            "app.zip",
        )

        assertTrue(result is ImportResult.Success)
        assertTrue(s.storageUsage() > before + 4096)

        s.delete(p.id)
        assertEquals(before, s.storageUsage())
    }
}
