package com.webstudio.runtime

import java.util.concurrent.ConcurrentHashMap

/**
 * Menyimpan layanan dan log per project selama aplikasi hidup, sehingga pindah layar tidak mematikan proses.
 * Setiap project punya satu layanan utama ("web") dan satu proses instalasi ("install").
 */
object RuntimeRegistry {
    private val logMap = ConcurrentHashMap<String, LogBuffer>()
    private val webMap = ConcurrentHashMap<String, ServiceController>()
    private val backendMap = ConcurrentHashMap<String, ServiceController>()
    private val installMap = ConcurrentHashMap<String, ServiceController>()

    fun logsFor(projectId: String): LogBuffer = logMap.getOrPut(projectId) { LogBuffer() }

    fun web(projectId: String): ServiceController =
        webMap.getOrPut(projectId) { ServiceController("web", logsFor(projectId)) }

    fun backend(projectId: String): ServiceController =
        backendMap.getOrPut(projectId) { ServiceController("backend", logsFor(projectId)) }

    fun installer(projectId: String): ServiceController =
        installMap.getOrPut(projectId) { ServiceController("install", logsFor(projectId)) }
}
