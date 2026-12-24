package com.webstudio.runtime

import org.junit.Assert.assertEquals
import org.junit.Test

class LogBufferTest {
    @Test
    fun dropsOldestEntriesWhenFull() {
        val logs = LogBuffer(capacity = 2)
        logs.add("web", LogLevel.INFO, "a", now = 1)
        logs.add("web", LogLevel.INFO, "b", now = 2)
        logs.add("web", LogLevel.ERROR, "c", now = 3)
        assertEquals(listOf("b", "c"), logs.snapshot().map { it.message })
    }

    @Test
    fun keepsSourceLevelAndTime() {
        val logs = LogBuffer()
        logs.add("backend", LogLevel.WARN, "peringatan", now = 42)
        val e = logs.snapshot().single()
        assertEquals("backend", e.source)
        assertEquals(LogLevel.WARN, e.level)
        assertEquals(42L, e.time)
    }

    @Test
    fun clearEmptiesBuffer() {
        val logs = LogBuffer()
        logs.add("web", LogLevel.INFO, "x")
        logs.clear()
        assertEquals(0, logs.snapshot().size)
    }
}
