package com.webstudio.runtime

import com.webstudio.env.EnvMasking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.net.InetAddress
import java.net.ServerSocket

/** Menjalankan proses sungguhan di JVM (memakai /bin/sh). */
class ServiceControllerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun waitUntil(timeoutMs: Long = 5_000, cond: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (cond()) return true
            Thread.sleep(50)
        }
        return cond()
    }

    @Test
    fun becomesRunningOnlyWhenPortAcceptsConnections() {
        val logs = LogBuffer()
        val c = ServiceController("web", logs)
        val port = c.start("sleep 30", tmp.root)
        assertEquals(ServiceState.STARTING, c.refresh())

        ServerSocket(port, 0, InetAddress.getByName("127.0.0.1")).use {
            assertTrue(waitUntil { c.refresh() == ServiceState.RUNNING })
        }
        c.stop()
        assertEquals(ServiceState.STOPPED, c.state)
    }

    @Test
    fun nonZeroExitBecomesFailedAndIsLogged() {
        val logs = LogBuffer()
        val c = ServiceController("backend", logs)
        c.start("echo boom; exit 3", tmp.root)
        assertTrue(waitUntil { c.refresh() == ServiceState.FAILED })
        assertTrue(waitUntil { logs.snapshot().any { it.message == "boom" } })
        assertTrue(logs.snapshot().any { it.message.contains("kode 3") })
    }

    @Test
    fun zeroExitBecomesStopped() {
        val logs = LogBuffer()
        val c = ServiceController("job", logs)
        c.start("echo selesai", tmp.root)
        assertTrue(waitUntil { c.refresh() == ServiceState.STOPPED })
        assertTrue(waitUntil { logs.snapshot().any { it.message == "selesai" } })
    }

    @Test
    fun secretValuesNeverReachLogs() {
        val logs = LogBuffer()
        val c = ServiceController("web", logs)
        c.start("echo token=rahasia-123", tmp.root, secrets = listOf("rahasia-123"))
        assertTrue(waitUntil { c.refresh() == ServiceState.STOPPED })
        assertTrue(waitUntil { logs.snapshot().any { it.message.contains(EnvMasking.MASK) } })
        assertFalse(logs.snapshot().any { it.message.contains("rahasia-123") })
    }

    @Test
    fun envAndPortAreInjected() {
        val logs = LogBuffer()
        val c = ServiceController("web", logs)
        val port = c.start("echo \$APP_MODE:\$PORT", tmp.root, env = mapOf("APP_MODE" to "dev"))
        val expected = "dev:$port"
        assertTrue(waitUntil { logs.snapshot().any { it.message == expected } })
    }

    @Test
    fun cannotStartWhileRunning() {
        val c = ServiceController("web", LogBuffer())
        c.start("sleep 30", tmp.root)
        try {
            c.start("sleep 30", tmp.root)
            fail("Seharusnya menolak start kedua")
        } catch (e: IllegalStateException) {
            // diharapkan
        } finally {
            c.stop()
        }
    }
}
