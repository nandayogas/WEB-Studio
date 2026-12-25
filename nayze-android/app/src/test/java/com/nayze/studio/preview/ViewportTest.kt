package com.nayze.studio.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewportTest {

    @Test
    fun presetsHavePositiveSizes() {
        assertTrue(Viewport.PRESETS.isNotEmpty())
        Viewport.PRESETS.forEach {
            assertTrue(it.widthDp > 0 && it.heightDp > 0)
        }
    }

    @Test
    fun zoomIsClampedToRange() {
        assertEquals(ZoomRange.MIN, ZoomRange.clamp(0.1f), 0.0001f)
        assertEquals(ZoomRange.MAX, ZoomRange.clamp(5f), 0.0001f)
        assertEquals(1f, ZoomRange.clamp(1f), 0.0001f)
    }
}
