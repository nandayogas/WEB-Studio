package com.webstudio.preview

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.Socket
import java.nio.file.Files

class StaticServerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var site: File
    private lateinit var server: StaticServer

    @Before
    fun setUp() {
        site = tmp.newFolder("site")
        File(site, "index.html").writeText("<h1>hai</h1>")
        File(site, "css").mkdirs()
        File(site, "css/app.css").writeText("body{color:red}")
        File(site, ".env").writeText("JWT_SECRET=rahasia-env")
        File(site, "emptydir").mkdirs()
        File(tmp.root, "rahasia.txt").writeText("rahasia-luar")
        server = StaticServer(site)
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun raw(request: String): String {
        Socket("127.0.0.1", server.port).use { s ->
            s.getOutputStream().write(request.toByteArray(Charsets.ISO_8859_1))
            s.getOutputStream().flush()
            return s.getInputStream().readBytes().toString(Charsets.ISO_8859_1)
        }
    }

    private fun get(path: String) = raw("GET $path HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")

    @Test
    fun servesIndexAtRoot() {
        val res = get("/")
        assertTrue(res.startsWith("HTTP/1.1 200 OK"))
        assertTrue(res.contains("<h1>hai</h1>"))
    }

    @Test
    fun servesCssWithCorrectType() {
        val res = get("/css/app.css")
        assertTrue(res.contains("200 OK"))
        assertTrue(res.contains("Content-Type: text/css"))
        assertTrue(res.contains("body{color:red}"))
    }

    @Test
    fun neverServesDotFiles() {
        val res = get("/.env")
        assertTrue(res.startsWith("HTTP/1.1 404"))
        assertFalse(res.contains("rahasia-env"))
    }

    @Test
    fun rejectsParentTraversal() {
        val res = get("/../rahasia.txt")
        assertTrue(res.startsWith("HTTP/1.1 404"))
        assertFalse(res.contains("rahasia-luar"))
    }

    @Test
    fun rejectsEncodedTraversal() {
        val res = get("/%2e%2e/rahasia.txt")
        assertTrue(res.startsWith("HTTP/1.1 404"))
        assertFalse(res.contains("rahasia-luar"))
    }

    @Test
    fun rejectsSymlinkThatEscapesRoot() {
        Files.createSymbolicLink(File(site, "bocor.txt").toPath(), File(tmp.root, "rahasia.txt").toPath())
        val res = get("/bocor.txt")
        assertTrue(res.startsWith("HTTP/1.1 404"))
        assertFalse(res.contains("rahasia-luar"))
    }

    @Test
    fun folderWithoutIndexGivesNoListing() {
        val res = get("/emptydir/")
        assertTrue(res.startsWith("HTTP/1.1 404"))
    }

    @Test
    fun postIsNotAllowed() {
        val res = raw("POST / HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Length: 0\r\n\r\n")
        assertTrue(res.startsWith("HTTP/1.1 405"))
    }

    @Test
    fun headReturnsHeadersWithoutBody() {
        val res = raw("HEAD / HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n")
        assertTrue(res.startsWith("HTTP/1.1 200 OK"))
        assertFalse(res.contains("<h1>hai</h1>"))
    }
}
