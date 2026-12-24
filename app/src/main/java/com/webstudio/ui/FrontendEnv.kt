package com.webstudio.ui

import com.webstudio.detection.ProjectDetector
import com.webstudio.env.looksSecret
import com.webstudio.runtime.BackendLink
import com.webstudio.runtime.RuntimeRegistry
import com.webstudio.runtime.ServiceState
import com.webstudio.storage.DatabaseStore
import com.webstudio.storage.ProjectStorage
import java.io.File

/** Env untuk frontend: tanpa rahasia backend, dan URL API diarahkan ke backend yang sedang berjalan. */
internal fun frontendEnv(
    storage: ProjectStorage,
    projectId: String,
    dir: File,
): Pair<Map<String, String>, List<String>> {
    val (all, secrets) = devEnv(storage, projectId)
    val src = storage.sourceDir(projectId)
    val report = ProjectDetector().detect(src)
    val backend = findBackend(src, report) ?: return all to secrets

    var env = all
    if (backend.dir.canonicalFile == dir.canonicalFile) {
        env = DatabaseStore(storage.projectDirectory(projectId)).inject(env)
    } else {
        env = BackendLink.withoutBackendSecrets(env) { name, value -> looksSecret(name) || value in secrets }
    }
    val api = RuntimeRegistry.backend(projectId)
    val port = api.port
    if (api.refresh() == ServiceState.RUNNING && port != null) {
        val prefix = dir.relativeTo(src.canonicalFile.takeIf { dir.startsWith(it) } ?: src).invariantSeparatorsPath
        val referenced = report.envReferences
            .filter { prefix.isEmpty() || it.file.startsWith("$prefix/") }
            .map { it.name }.toSet()
        env = BackendLink.inject(env, BackendLink.fileEnv(dir), referenced, port)
    }
    return env to secrets
}
