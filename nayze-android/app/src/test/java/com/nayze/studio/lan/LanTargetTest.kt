package com.nayze.studio.lan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanTargetTest {

    private fun ok(raw: String): LanTarget {
        val result = LanTarget.parse(raw)
        assertTrue("harus berhasil: $raw", result is ParseResult.Ok)
        return (result as ParseResult.Ok).target
    }

    private fun error(raw: String): ParseError {
        val result = LanTarget.parse(raw)
        assertTrue("harus gagal: $raw", result is ParseResult.Error)
        return (result as ParseResult.Error).reason
    }

    @Test
    fun parsesHostAndPortWithDefaultHttp() {
        val t = ok("192.168.1.5:3000")
        assertEquals("http", t.scheme)
        assertEquals("192.168.1.5", t.host)
        assertEquals(3000, t.port)
        assertEquals("http://192.168.1.5:3000/", t.url())
    }

    @Test
    fun acceptsSchemeAndTrailingSlash() {
        val t = ok("http://192.168.1.5:3000/")
        assertEquals("http://192.168.1.5:3000/", t.url())
    }

    @Test
    fun keepsHttpsScheme() {
        val t = ok("https://localhost:8443")
        assertEquals("https", t.scheme)
        assertEquals("https://localhost:8443/", t.url())
    }

    @Test
    fun parsesBracketedIpv6AndBracketsItInUrl() {
        val t = ok("[fe80::1]:3000")
        assertEquals("fe80::1", t.host)
        assertEquals("http://[fe80::1]:3000/", t.url())
    }

    @Test
    fun matchesUriHostForIpv6WithBrackets() {
        val t = ok("[fe80::1]:3000")
        assertTrue(t.matchesHost("[fe80::1]"))
        assertFalse(t.matchesHost("example.com"))
        assertFalse(t.matchesHost(null))
    }

    @Test
    fun rejectsEmptyInput() {
        assertEquals(ParseError.EMPTY, error("   "))
    }

    @Test
    fun rejectsMissingPort() {
        assertEquals(ParseError.PORT_MISSING, error("192.168.1.5"))
    }

    @Test
    fun rejectsPathAfterHost() {
        assertEquals(ParseError.HAS_PATH, error("192.168.1.5:3000/app"))
    }

    @Test
    fun rejectsPortOutOfRange() {
        assertEquals(ParseError.INVALID_PORT, error("192.168.1.5:0"))
        assertEquals(ParseError.INVALID_PORT, error("192.168.1.5:70000"))
        assertEquals(ParseError.INVALID_PORT, error("192.168.1.5:abc"))
    }

    @Test
    fun rejectsInvalidIpv4Octet() {
        assertEquals(ParseError.INVALID_HOST, error("256.1.1.1:3000"))
    }

    @Test
    fun rejectsInvalidHostname() {
        assertEquals(ParseError.INVALID_HOST, error("bad_host!:80"))
        assertEquals(ParseError.INVALID_HOST, error(":3000"))
    }

    @Test
    fun acceptsValidHostname() {
        assertEquals("laptop.local", ok("laptop.local:3000").host)
    }

    @Test
    fun detectsLanHosts() {
        assertTrue(ok("192.168.1.5:3000").isLanHost)
        assertTrue(ok("10.0.0.7:3000").isLanHost)
        assertTrue(ok("172.20.1.1:3000").isLanHost)
        assertTrue(ok("localhost:3000").isLanHost)
        assertTrue(ok("laptop.local:3000").isLanHost)
    }

    @Test
    fun flagsPublicHosts() {
        assertFalse(ok("8.8.8.8:3000").isLanHost)
        assertFalse(ok("172.32.0.1:3000").isLanHost)
        assertFalse(ok("example.com:3000").isLanHost)
    }
}
