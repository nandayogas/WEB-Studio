package com.webstudio.runtime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket

class PortManagerTest {
    private val loopback = InetAddress.getByName("127.0.0.1")

    @Test
    fun pickedPortIsFree() {
        val p = PortManager.pickFree()
        assertTrue(PortManager.isFree(p))
    }

    @Test
    fun busyPortIsReportedAsListening() {
        ServerSocket(0, 0, loopback).use { server ->
            assertFalse(PortManager.isFree(server.localPort))
            assertTrue(PortManager.isListening(server.localPort))
        }
    }

    @Test
    fun fallsBackWhenPreferredPortIsBusy() {
        ServerSocket(0, 0, loopback).use { server ->
            val p = PortManager.pickFree(server.localPort)
            assertNotEquals(server.localPort, p)
        }
    }

    @Test
    fun invalidPortIsNotFree() {
        assertFalse(PortManager.isFree(0))
        assertFalse(PortManager.isFree(70000))
    }
}
