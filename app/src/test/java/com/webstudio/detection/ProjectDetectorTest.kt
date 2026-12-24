package com.webstudio.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProjectDetectorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val detector = ProjectDetector()

    private fun write(rel: String, text: String) {
        val f = File(tmp.root, rel)
        f.parentFile.mkdirs()
        f.writeText(text)
    }

    @Test
    fun emptyFolderHasNoProjects() {
        assertTrue(detector.detect(tmp.root).projects.isEmpty())
    }

    @Test
    fun staticHtmlIsRecognizedButNotRun() {
        write("index.html", "<html></html>")
        val p = detector.detect(tmp.root).projects.single()
        assertEquals(ProjectKind.STATIC, p.kind)
        assertEquals("static", p.runtime)
        assertEquals(CompatibilityStatus.RECOGNIZED_NOT_RUN, p.compatibility)
    }

    @Test
    fun viteReactWithPnpmIsFrontend() {
        write("package.json", """{"dependencies":{"react":"^18.3.1"},"devDependencies":{"vite":"^5.4.0"}}""")
        write("pnpm-lock.yaml", "lockfileVersion: '9.0'")
        write("src/main.jsx", "const url = import.meta.env.VITE_API_URL")
        write(".env.example", "VITE_API_URL=\nDB_PASSWORD=\n")

        val report = detector.detect(tmp.root)
        val p = report.projects.single()
        assertEquals(ProjectKind.FRONTEND, p.kind)
        assertEquals("pnpm", p.packageManager)
        assertEquals(setOf("React", "Vite"), p.frameworks.map { it.name }.toSet())

        val ref = report.envReferences.single()
        assertEquals("VITE_API_URL", ref.name)
        assertTrue(ref.exposedToBrowser)
        assertTrue(report.missingEnv.isEmpty())
        assertTrue(report.warnings.isEmpty())
    }

    @Test
    fun nextFirebaseWarnsAboutSecretBehindPublicPrefix() {
        write("package.json", """{"dependencies":{"next":"14.2.5","react":"18.3.1"}}""")
        write("package-lock.json", "{}")
        write("firebase.json", "{}")
        write("app/page.js", "const k = process.env.NEXT_PUBLIC_FIREBASE_API_KEY\nconst s = process.env.NEXT_PUBLIC_ADMIN_SECRET")
        write(".env.example", "NEXT_PUBLIC_FIREBASE_API_KEY=\n")

        val report = detector.detect(tmp.root)
        val p = report.projects.single()
        assertEquals(ProjectKind.FRONTEND, p.kind)
        assertEquals("npm", p.packageManager)
        assertTrue(p.notes.any { it.contains("firebase.json") })
        assertEquals(listOf("NEXT_PUBLIC_ADMIN_SECRET"), report.missingEnv)
        assertTrue(report.warnings.any { it.contains("NEXT_PUBLIC_ADMIN_SECRET") })
    }

    @Test
    fun expressBackendUsesNpmAndIsBackend() {
        write("package.json", """{"dependencies":{"express":"^4.19.2"}}""")
        write("package-lock.json", "{}")
        write("server.js", "const s = process.env.JWT_SECRET")

        val report = detector.detect(tmp.root)
        val p = report.projects.single()
        assertEquals(ProjectKind.BACKEND, p.kind)
        assertEquals("npm", p.packageManager)
        assertEquals("node", p.runtime)
        assertTrue(report.warnings.isEmpty()) // JWT_SECRET tidak memakai prefix publik
        assertEquals(listOf("JWT_SECRET"), report.missingEnv)
    }

    @Test
    fun nestedFrontendAndPythonBackendAreSeparateProjects() {
        write("frontend/package.json", """{"devDependencies":{"vite":"^5.4.0","react":"^18.3.1"}}""")
        write("backend/requirements.txt", "flask==3.0.3\nrequests\n")

        val projects = detector.detect(tmp.root).projects
        assertEquals(listOf("backend", "frontend"), projects.map { it.relativeRoot })

        val backend = projects[0]
        assertEquals(ProjectKind.BACKEND, backend.kind)
        assertEquals("python", backend.runtime)
        assertEquals("pip", backend.packageManager)
        assertEquals(listOf("Flask"), backend.frameworks.map { it.name })

        assertEquals(ProjectKind.FRONTEND, projects[1].kind)
    }

    @Test
    fun unrecognizedDependenciesAreNotClaimedCompatible() {
        write("package.json", """{"dependencies":{"lodash":"^4.17.21"}}""")

        val p = detector.detect(tmp.root).projects.single()
        assertEquals(CompatibilityStatus.NOT_RECOGNIZED, p.compatibility)
        assertEquals(ProjectKind.UNKNOWN, p.kind)
        assertTrue(p.frameworks.isEmpty())
    }

    @Test
    fun malformedPackageJsonIsReportedNotThrown() {
        write("package.json", "{ tidak valid")

        val p = detector.detect(tmp.root).projects.single()
        assertEquals(CompatibilityStatus.NOT_RECOGNIZED, p.compatibility)
        assertTrue(p.notes.any { it.contains("tidak bisa dibaca") })
    }

    @Test
    fun ignoresNodeModulesAndPublicIndexInsideFrameworkProject() {
        write("package.json", """{"devDependencies":{"vite":"^5.4.0"}}""")
        write("public/index.html", "<html></html>")
        write("node_modules/react/package.json", """{"name":"react"}""")
        write("node_modules/react/index.js", "process.env.HIDDEN_VALUE")

        val report = detector.detect(tmp.root)
        assertEquals(1, report.projects.size)
        val p = report.projects.single()
        assertEquals(ProjectKind.FRONTEND, p.kind)
        assertTrue(report.envReferences.isEmpty())
        assertTrue(p.dependenciesInstalled) // node_modules memang ada
    }

    @Test
    fun envValuesAreNeverReported() {
        write("index.html", "<html></html>")
        write(".env", "API_KEY=hunter2-rahasia\n")

        val report = detector.detect(tmp.root)
        assertEquals(listOf("API_KEY"), report.declaredEnv.map { it.name })
        assertFalse(report.toString().contains("hunter2-rahasia"))
    }
}
