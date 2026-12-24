package com.webstudio.preview

import com.webstudio.detection.ProjectKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewPlanTest {

    @Test
    fun staticProjectUsesStaticServer() {
        val c = PreviewPlan.choose(ProjectKind.STATIC, null, listOf("HTML"), emptySet(), hasIndexHtml = true)
        assertEquals(PreviewChoice.Static("index.html"), c)
    }

    @Test
    fun staticProjectWithoutIndexIsUnsupported() {
        val c = PreviewPlan.choose(ProjectKind.STATIC, null, listOf("HTML"), emptySet(), hasIndexHtml = false)
        assertTrue(c is PreviewChoice.Unsupported)
    }

    @Test
    fun backendIsUnsupportedHonestly() {
        val c = PreviewPlan.choose(ProjectKind.BACKEND, "npm", listOf("Express"), setOf("dev"), hasIndexHtml = false)
        assertTrue(c is PreviewChoice.Unsupported)
    }

    @Test
    fun viteProjectGetsPortArgumentSoPortIsRespected() {
        val c = PreviewPlan.choose(ProjectKind.FRONTEND, "npm", listOf("Vite", "React"), setOf("dev"), hasIndexHtml = true)
        assertEquals(PreviewChoice.DevServer("npm run dev -- --port \"\$PORT\" --strictPort"), c)
    }

    @Test
    fun nextProjectWithPnpmUsesPortFlag() {
        val c = PreviewPlan.choose(ProjectKind.FRONTEND, "pnpm", listOf("Next.js"), setOf("dev"), hasIndexHtml = false)
        assertEquals(PreviewChoice.DevServer("pnpm dev -p \"\$PORT\""), c)
    }

    @Test
    fun frontendWithoutDevScriptFallsBackToStaticIfIndexExists() {
        val c = PreviewPlan.choose(ProjectKind.FRONTEND, "npm", listOf("React"), setOf("build"), hasIndexHtml = true)
        assertEquals(PreviewChoice.Static("index.html"), c)
    }

    @Test
    fun frontendWithoutDevScriptOrIndexIsUnsupported() {
        val c = PreviewPlan.choose(ProjectKind.FRONTEND, "npm", listOf("React"), setOf("build"), hasIndexHtml = false)
        assertTrue(c is PreviewChoice.Unsupported)
    }

    @Test
    fun unknownPackageManagerIsUnsupported() {
        val c = PreviewPlan.choose(ProjectKind.FRONTEND, "bun", listOf("React"), setOf("dev"), hasIndexHtml = false)
        assertTrue(c is PreviewChoice.Unsupported)
    }

    @Test
    fun missingPackageManagerDefaultsToNpm() {
        val c = PreviewPlan.choose(ProjectKind.FRONTEND, null, emptyList(), setOf("dev"), hasIndexHtml = false)
        assertEquals(PreviewChoice.DevServer("npm run dev"), c)
    }
}
