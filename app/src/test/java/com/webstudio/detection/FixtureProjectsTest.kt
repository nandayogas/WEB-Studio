package com.webstudio.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Menjalankan detektor pada project test nyata di ../test-projects (PRD bagian 11).
 * Gradle menjalankan unit test dengan folder kerja app/, jadi ../test-projects adalah folder repo.
 */
class FixtureProjectsTest {

    private val fixtures = File("../test-projects").canonicalFile
    private val detector = ProjectDetector()

    private fun single(name: String): DetectedProject =
        detector.detect(File(fixtures, name)).projects.single()

    @Test
    fun fixturesFolderExists() {
        assertTrue("Folder test-projects tidak ditemukan di ${fixtures.path}", fixtures.isDirectory)
    }

    @Test
    fun staticHtml() {
        val p = single("html-static")
        assertEquals(ProjectKind.STATIC, p.kind)
        assertEquals(CompatibilityStatus.RECOGNIZED_NOT_RUN, p.compatibility)
    }

    @Test
    fun viteReactPnpm() {
        val report = detector.detect(File(fixtures, "vite-react-pnpm"))
        val p = report.projects.single()
        assertEquals(ProjectKind.FRONTEND, p.kind)
        assertEquals("pnpm", p.packageManager)
        assertTrue(report.missingEnv.isEmpty())
        assertTrue(report.warnings.isEmpty())
    }

    @Test
    fun nextFirebase() {
        val report = detector.detect(File(fixtures, "next-firebase"))
        val p = report.projects.single()
        assertEquals(ProjectKind.FRONTEND, p.kind)
        assertEquals("npm", p.packageManager)
        assertTrue(p.notes.any { it.contains("firebase.json") })
        assertTrue(report.missingEnv.isEmpty())
    }

    @Test
    fun expressApi() {
        val report = detector.detect(File(fixtures, "express-api"))
        val p = report.projects.single()
        assertEquals(ProjectKind.BACKEND, p.kind)
        assertEquals("node", p.runtime)
        assertTrue(report.missingEnv.isEmpty())
    }

    @Test
    fun monorepoHasSeparateFrontendAndBackend() {
        val projects = detector.detect(File(fixtures, "monorepo-vite-flask")).projects
        assertEquals(listOf("backend", "frontend"), projects.map { it.relativeRoot })
        assertEquals(ProjectKind.BACKEND, projects[0].kind)
        assertEquals(ProjectKind.FRONTEND, projects[1].kind)
    }

    @Test
    fun unsupportedIsReportedHonestly() {
        val p = single("unsupported-lodash")
        assertEquals(CompatibilityStatus.NOT_RECOGNIZED, p.compatibility)
        assertEquals(ProjectKind.UNKNOWN, p.kind)
    }
}
