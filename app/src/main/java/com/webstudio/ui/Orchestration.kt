package com.webstudio.ui

import com.webstudio.runtime.BackendChoice
import com.webstudio.runtime.RuntimeRegistry
import com.webstudio.runtime.ServiceController
import com.webstudio.runtime.ServiceState
import com.webstudio.storage.DatabaseStore
import com.webstudio.storage.ProjectStorage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File

/**
 * Konfigurasi run per project (PRD Fase 9, "Project run configuration"). Perintah frontend dan backend
 * disimpan di run.json di folder project, sehingga Start All memakai perintah terakhir yang dipakai.
 */
internal data class RunConfig(val frontend: String = "", val backend: String = "")

internal object RunConfigStore {
    private const val FILE = "run.json"

    fun load(storage: ProjectStorage, projectId: String): RunConfig = runCatching {
        val file = File(storage.projectDirectory(projectId), FILE)
        if (!file.isFile) return@runCatching RunConfig()
        val obj = Json.parseToJsonElement(file.readText()).jsonObject
        RunConfig(
            frontend = (obj["frontend"] as? JsonPrimitive)?.content.orEmpty(),
            backend = (obj["backend"] as? JsonPrimitive)?.content.orEmpty(),
        )
    }.getOrDefault(RunConfig())

    fun save(storage: ProjectStorage, projectId: String, config: RunConfig) {
        val json = buildJsonObject {
            put("frontend", config.frontend)
            put("backend", config.backend)
        }
        File(storage.projectDirectory(projectId), FILE).writeText(json.toString())
    }
}

private fun isStartable(state: ServiceState): Boolean =
    state == ServiceState.STOPPED || state == ServiceState.FAILED

/** Menunggu layanan RUNNING berdasarkan proses nyata. Mengembalikan false jika gagal atau melewati batas waktu. */
private fun awaitRunning(controller: ServiceController, timeoutMs: Long): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        when (controller.refresh()) {
            ServiceState.RUNNING -> return true
            ServiceState.FAILED, ServiceState.STOPPED -> return false
            else -> Thread.sleep(500)
        }
    }
    return false
}

/**
 * Start All: backend dulu, lalu frontend. Frontend dimulai setelah backend RUNNING supaya URL API ikut terpasang.
 * Layanan yang sudah berjalan atau tidak punya perintah dilewati. Dipanggil dari thread IO.
 */
internal fun startAllServices(
    storage: ProjectStorage,
    projectId: String,
    frontendDir: File?,
    backend: BackendChoice?,
    config: RunConfig,
): String {
    val web = RuntimeRegistry.web(projectId)
    val api = RuntimeRegistry.backend(projectId)
    val notes = mutableListOf<String>()

    if (backend != null && config.backend.isNotBlank() && isStartable(api.refresh())) {
        val (env, secrets) = devEnv(storage, projectId)
        val withDb = DatabaseStore(storage.projectDirectory(projectId)).inject(env)
        api.start(config.backend, backend.dir, withDb, secrets, backend.preferredPort)
        if (awaitRunning(api, timeoutMs = 15_000)) notes += "backend berjalan" else notes += "backend belum RUNNING"
    }

    if (frontendDir != null && config.frontend.isNotBlank() && isStartable(web.refresh())) {
        val (env, secrets) = frontendEnv(storage, projectId, frontendDir)
        web.start(config.frontend, frontendDir, env, secrets)
        notes += "frontend dimulai"
    }

    return if (notes.isEmpty()) "Tidak ada layanan yang dimulai." else notes.joinToString(", ").replaceFirstChar { it.uppercase() } + "."
}

/** Stop All: menghentikan frontend dan backend. Dipanggil dari thread IO. */
internal fun stopAllServices(projectId: String) {
    RuntimeRegistry.web(projectId).stop()
    RuntimeRegistry.backend(projectId).stop()
}
