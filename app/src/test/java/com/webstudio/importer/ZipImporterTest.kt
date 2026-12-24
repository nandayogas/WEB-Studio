package com.webstudio.importer

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ZipImporterTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val html = "<h1>halo</h1>".toByteArray()

    private fun archive(
        vararg entries: Pair<String, ByteArray>,
        unixModes: Map<String, Int> = emptyMap(),
    ): File {
        val file = File(tmp.newFolder(), "arsip.zip")
        ZipArchiveOutputStream(file).use { zos ->
            for ((name, data) in entries) {
                val entry = ZipArchiveEntry(name)
                unixModes[name]?.let { entry.unixMode = it }
                zos.putArchiveEntry(entry)
                zos.write(data)
                zos.closeArchiveEntry()
            }
        }
        return file
    }

    private fun destination(): File = File(tmp.newFolder(), "source")

    private fun ImportResult.asSuccess(): ImportResult.Success =
        this as? ImportResult.Success ?: throw AssertionError("Harus berhasil, hasil: $this")

    private fun ImportResult.asFailure(): ImportResult.Failure =
        this as? ImportResult.Failure ?: throw AssertionError("Harus gagal, hasil: $this")

    @Test
    fun extractsFlatArchive() {
        val dest = destination()
        val result = ZipImporter().importInto(
            archive("index.html" to html, "css/app.css" to "body{}".toByteArray()),
            dest,
        ).asSuccess()

        assertTrue(File(dest, "index.html").isFile)
        assertTrue(File(dest, "css/app.css").isFile)
        assertEquals(2, result.fileCount)
        assertNull(result.strippedRootFolder)
    }

    @Test
    fun stripsSingleWrapperFolder() {
        val dest = destination()
        val result = ZipImporter().importInto(
            archive("my-site/index.html" to html, "my-site/src/main.js" to ByteArray(1)),
            dest,
        ).asSuccess()

        assertEquals("my-site", result.strippedRootFolder)
        assertTrue(File(dest, "index.html").isFile)
        assertFalse(File(dest, "my-site").exists())
    }

    @Test
    fun rejectsParentTraversalAndLeavesNoTrace() {
        val dest = destination()
        val result = ZipImporter().importInto(
            archive("index.html" to html, "../evil.txt" to html),
            dest,
        ).asFailure()

        assertTrue(result.message.contains("traversal"))
        assertFalse(File(dest.parentFile, "evil.txt").exists())
        assertFalse(dest.exists())
        assertTrue(dest.parentFile.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun rejectsAbsolutePath() {
        val result = ZipImporter().importInto(archive("/etc/passwd" to html), destination()).asFailure()
        assertTrue(result.message.contains("absolut"))
    }

    @Test
    fun rejectsSymbolicLinks() {
        val result = ZipImporter().importInto(
            archive(
                "index.html" to html,
                "link" to "index.html".toByteArray(),
                unixModes = mapOf("link" to SYMLINK_MODE),
            ),
            destination(),
        ).asFailure()

        assertTrue(result.message.contains("symbolic link"))
    }

    @Test
    fun rejectsOversizedFile() {
        val result = ZipImporter(ImportLimits(maxFileBytes = 10)).importInto(
            archive("big.bin" to ByteArray(11)),
            destination(),
        ).asFailure()

        assertTrue(result.message.contains("terlalu besar"))
    }

    @Test
    fun rejectsTooManyEntries() {
        val result = ZipImporter(ImportLimits(maxEntries = 2)).importInto(
            archive("a.txt" to html, "b.txt" to html, "c.txt" to html),
            destination(),
        ).asFailure()

        assertTrue(result.message.contains("entri"))
    }

    @Test
    fun rejectsEmptyArchive() {
        val result = ZipImporter().importInto(archive(), destination()).asFailure()
        assertTrue(result.message.contains("tidak berisi file"))
    }

    @Test
    fun refusesNonEmptyDestinationWithoutTouchingIt() {
        val dest = destination()
        dest.mkdirs()
        val existing = File(dest, "keep.txt").apply { writeText("penting") }

        val result = ZipImporter().importInto(archive("index.html" to html), dest).asFailure()

        assertTrue(result.message.contains("sudah berisi"))
        assertEquals("penting", existing.readText())
    }

    private companion object {
        const val SYMLINK_MODE = 0xA1FF // S_IFLNK | 0777
    }
}
