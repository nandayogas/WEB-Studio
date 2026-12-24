package com.webstudio.ui

import com.webstudio.detection.DetectionReport
import com.webstudio.runtime.BackendChoice
import com.webstudio.runtime.BackendPlan
import java.io.File

/** Backend pertama yang bisa dijalankan. PHP tanpa composer.json dicari lewat index.php. */
internal fun findBackend(src: File, report: DetectionReport): BackendChoice? =
    report.projects.filter { p -> p.frameworks.any { it.backend } }.firstNotNullOfOrNull { p ->
        val dir = File(src, p.relativeRoot)
        BackendPlan.choose(
            dir = dir,
            frameworks = p.frameworks.filter { it.backend }.map { it.name },
            scripts = readScripts(dir),
            hasFrontend = p.frameworks.any { !it.backend },
        )
    } ?: listOf(src, File(src, "backend"), File(src, "api")).firstNotNullOfOrNull { BackendPlan.php(it) }
