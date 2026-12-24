package com.webstudio.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProjectFilesTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var storage: ProjectStorage
    private lateinit var files: ProjectFiles
    private lateinit var projectId: String

    @Before
    fun setUp() {
        storage = ProjectStorage(tmp.root)
        files = ProjectFiles(storage)
        projectId = storage.create("demo").id
        storage.sourceDir(projectId).mkdirs()
    }

    private fun write(rel: String, content: String) {
        val f = File(storage.sourceDir(projectId), rel)
        f.parentFile?.mkdirs()
        f.writeText(content)
    }

    @Test
    fun readsAndWritesUtf8Text() {
        write("index.html", "<p>halo</p>")
        assertEquals("<p>halo</p>", files.readText(projectId, "index.html"))

        files.writeText(projectId, "index.html", "<p>baru</p>")
        assertEquals("<p>baru</p>", files.readText(projectId, "index.html"))
    }

    @Test
    fun rejectsPathTraversalOutsideSource() {
        write("a.txt", "x")
        assertThrows(IllegalArgumentException::class.java) {
            files.readText(projectId, "../../project.json")
        }
        assertThrows(IllegalArgumentException::class.java) {
            files.writeText(projectId, "../project.json", "hack")
        }
    }

    @Test
    fun cannotDeleteSourceRoot() {
        write("a.txt", "x")
        assertThrows(IllegalArgumentException::class.java) { files.delete(projectId, ".") }
        assertTrue(File(storage.sourceDir(projectId), "a.txt").exists())
    }

    @Test
    fun createsRenamesAndDeletesFiles() {
        val created = files.createFile(projectId, "", "app.js")
        assertEquals("app.js", created)

        write("src/x.txt", "x")
        val renamed = files.rename(projectId, "src/x.txt", "y.txt")
        assertEquals("src/y.txt", renamed)
        assertTrue(File(storage.sourceDir(projectId), "src/y.txt").exists())

        files.delete(projectId, "src")
        assertFalse(File(storage.sourceDir(projectId), "src").exists())
    }

    @Test
    fun refusesToOverwriteExistingNames() {
        write("a.txt", "1")
        write("b.txt", "2")
        assertThrows(java.io.IOException::class.java) { files.createFile(projectId, "", "a.txt") }
        assertThrows(java.io.IOException::class.java) { files.rename(projectId, "a.txt", "b.txt") }
    }

    @Test
    fun rejectsInvalidNames() {
        assertThrows(IllegalArgumentException::class.java) { files.createFile(projectId, "", "../evil") }
        assertThrows(IllegalArgumentException::class.java) { files.createFile(projectId, "", "..") }
        assertThrows(IllegalArgumentException::class.java) { files.createFolder(projectId, "", "  ") }
    }

    @Test
    fun rejectsBinaryFiles() {
        File(storage.sourceDir(projectId).apply { mkdirs() }, "img.bin").writeBytes(byteArrayOf(1, 0, 2))
        assertThrows(java.io.IOException::class.java) { files.readText(projectId, "img.bin") }
    }

    @Test
    fun searchFindsMatchesAcrossFilesAndSkipsBinary() {
        write("index.html", "<h1>Hello</h1>\n<p>world</p>")
        write("js/app.js", "console.log('hello');")
        File(storage.sourceDir(projectId), "data.bin").writeBytes(byteArrayOf(0, 1, 2, 3))

        val hits = files.search(projectId, "hello")
        assertEquals(listOf("index.html", "js/app.js"), hits.map { it.path }.sorted())
        assertEquals(1, hits.first { it.path == "index.html" }.line)
    }

    @Test
    fun listsFilesRelativeToSource() {
        write("a.txt", "1")
        write("dir/b.txt", "2")
        assertEquals(listOf("a.txt", "dir/b.txt"), files.listFiles(projectId))
    }
}
