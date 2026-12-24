package com.webstudio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.webstudio.detection.DetectedProject
import com.webstudio.detection.ProjectDetector
import com.webstudio.detection.ProjectKind
import com.webstudio.env.EnvProfileKind
import com.webstudio.env.EnvVar
import com.webstudio.runtime.BackendChoice
import com.webstudio.runtime.CommandPolicy
import com.webstudio.runtime.DependencyPlan
import com.webstudio.runtime.LogEntry
import com.webstudio.runtime.LogLevel
import com.webstudio.runtime.RuntimeInfo
import com.webstudio.runtime.RuntimeProbe
import com.webstudio.runtime.RuntimeRegistry
import com.webstudio.runtime.ServiceState
import com.webstudio.runtime.ShellRunner
import com.webstudio.security.AndroidKeystoreCipher
import com.webstudio.storage.DatabaseStore
import com.webstudio.storage.EnvStore
import com.webstudio.storage.ProjectStorage
import com.webstudio.ui.theme.WsColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val LOG_SHOWN = 300

private data class ProjectRuntime(
    val name: String,
    val dir: File,
    val packageManager: String?,
    val hasRequirements: Boolean,
    val backend: BackendChoice?,
    val backendInstall: String?,
)

private data class ConfirmAction(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit,
)

private val TIME_FORMAT = SimpleDateFormat("HH:mm:ss", Locale.US)

/** Env profil Development dan daftar nilai rahasia untuk disensor. Variabel yang tidak terbaca dilewati. */
internal fun devEnv(storage: ProjectStorage, projectId: String): Pair<Map<String, String>, List<String>> {
    val profile = EnvStore(storage, AndroidKeystoreCipher()).load(projectId).getValue(EnvProfileKind.DEVELOPMENT)
    val readable: List<EnvVar> = profile.vars.filterNot { it.unreadable }
    val env = readable.associate { it.name to it.value }
    val secrets = readable.filter { it.secret }.map { it.value }.filter { it.isNotEmpty() }
    return env to secrets
}

/**
 * Runtime dan layanan (Fase 5): memeriksa runtime yang tersedia, menjalankan perintah sebagai proses nyata,
 * menampilkan status dan port dari proses sebenarnya, serta memasang dependency dengan konfirmasi.
 */
@Composable
fun ServicesScreen(
    projectId: String,
    storage: ProjectStorage,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val web = remember(projectId) { RuntimeRegistry.web(projectId) }
    val api = remember(projectId) { RuntimeRegistry.backend(projectId) }
    val installer = remember(projectId) { RuntimeRegistry.installer(projectId) }
    val logs = remember(projectId) { RuntimeRegistry.logsFor(projectId) }

    var info by remember { mutableStateOf<ProjectRuntime?>(null) }
    var runtimes by remember { mutableStateOf<List<RuntimeInfo>>(emptyList()) }
    var command by remember { mutableStateOf("") }
    var apiCommand by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<LogEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<ConfirmAction?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    fun perform(success: String? = null, block: () -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(block) }
            result
                .onSuccess {
                    error = null
                    message = success
                }
                .onFailure {
                    error = it.message ?: "Operasi gagal."
                    message = null
                }
            tick += 1
        }
    }

    LaunchedEffect(projectId) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val name = storage.get(projectId)?.name ?: throw IllegalStateException("Project tidak ditemukan.")
                val src = storage.sourceDir(projectId)
                val report = ProjectDetector().detect(src)
                val detected: DetectedProject? =
                    report.projects.firstOrNull { it.kind == ProjectKind.FRONTEND || it.kind == ProjectKind.FULLSTACK }
                        ?: report.projects.firstOrNull { it.packageManager != null }
                        ?: report.projects.firstOrNull()
                val dir = detected?.let { File(src, it.relativeRoot) }?.takeIf { it.isDirectory } ?: src
                val backend = findBackend(src, report)
                // Dependency backend hanya ditawarkan terpisah jika foldernya berbeda dari frontend.
                val backendInstall = backend?.takeIf { it.dir.canonicalFile != dir.canonicalFile }?.let { b ->
                    val pm = report.projects
                        .firstOrNull { File(src, it.relativeRoot).canonicalFile == b.dir.canonicalFile }?.packageManager
                    DependencyPlan.commandFor(pm, File(b.dir, "requirements.txt").isFile)
                }
                ProjectRuntime(
                    name, dir, detected?.packageManager, File(dir, "requirements.txt").isFile, backend, backendInstall,
                )
            }
        }
        loaded
            .onSuccess {
                info = it
                apiCommand = it.backend?.command.orEmpty()
            }
            .onFailure { error = it.message ?: "Gagal memuat project." }
        runtimes = withContext(Dispatchers.IO) {
            RuntimeProbe.probeAll { cmd -> ShellRunner().run(cmd, timeoutMs = 5_000) }
        }
    }

    // Perintah terakhir yang tersimpan di run.json menggantikan nilai default setelah info project dimuat.
    LaunchedEffect(info) {
        if (info == null) return@LaunchedEffect
        val saved = withContext(Dispatchers.IO) { RunConfigStore.load(storage, projectId) }
        if (saved.frontend.isNotBlank()) command = saved.frontend
        if (saved.backend.isNotBlank()) apiCommand = saved.backend
    }

    // Status diperbarui dari proses nyata setiap detik. Log yang tampil ikut diperbarui.
    LaunchedEffect(projectId) {
        while (isActive) {
            entries = withContext(Dispatchers.IO) {
                web.refresh()
                api.refresh()
                installer.refresh()
                logs.snapshot().takeLast(LOG_SHOWN)
            }
            tick += 1
            delay(1_000)
        }
    }

    // Memaksa pembacaan ulang state layanan setiap kali tick berubah.
    @Suppress("UNUSED_VARIABLE")
    val refreshed = tick

    val webState: ServiceState = web.state
    val installState: ServiceState = installer.state
    val cwd = info?.dir
    val installCmd = info?.let { DependencyPlan.commandFor(it.packageManager, it.hasRequirements) }
    val canStart = cwd != null && command.isNotBlank() && (webState == ServiceState.STOPPED || webState == ServiceState.FAILED)
    val canStop = webState == ServiceState.STARTING || webState == ServiceState.RUNNING

    fun runOrchestration(block: () -> String) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(block) }
            result
                .onSuccess {
                    error = null
                    message = it
                }
                .onFailure {
                    error = it.message ?: "Operasi gagal."
                    message = null
                }
            tick += 1
        }
    }

    fun requestStartAll() {
        val frontendCmd = command.trim()
        val backendCmd = apiCommand.trim()
        val config = RunConfig(frontend = frontendCmd, backend = backendCmd)
        val dir = cwd
        val backendChoice = info?.backend
        val launch: () -> Unit = {
            runOrchestration {
                RunConfigStore.save(storage, projectId, config)
                startAllServices(storage, projectId, dir, backendChoice, config)
            }
        }
        val risky = listOf(frontendCmd, backendCmd).filter { it.isNotBlank() && CommandPolicy.isRisky(it) }
        if (risky.isNotEmpty()) {
            confirm = ConfirmAction(
                title = "Perintah berisiko",
                message = "Perintah: ${risky.joinToString()}\nPerintah ini bisa menghapus atau mengubah file.",
                confirmLabel = "Jalankan",
                onConfirm = launch,
            )
        } else {
            launch()
        }
    }

    fun requestRun() {
        val dir = cwd ?: return
        val cmd = command.trim()
        val launch: () -> Unit = {
            perform("Perintah dijalankan.") {
                val (env, secrets) = frontendEnv(storage, projectId, dir)
                web.start(cmd, dir, env, secrets)
            }
        }
        if (CommandPolicy.isRisky(cmd)) {
            confirm = ConfirmAction(
                title = "Perintah berisiko",
                message = "Perintah: $cmd\nFolder: ${dir.name}\nPerintah ini bisa menghapus atau mengubah file.",
                confirmLabel = "Jalankan",
                onConfirm = launch,
            )
        } else {
            launch()
        }
    }

    fun requestBackend() {
        val choice = info?.backend ?: return
        val cmd = apiCommand.trim()
        val launch: () -> Unit = {
            perform("Backend dijalankan.") {
                val (env, secrets) = devEnv(storage, projectId)
                val withDb = DatabaseStore(storage.projectDirectory(projectId)).inject(env)
                api.start(cmd, choice.dir, withDb, secrets, choice.preferredPort)
            }
        }
        if (CommandPolicy.isRisky(cmd)) {
            confirm = ConfirmAction(
                title = "Perintah berisiko",
                message = "Perintah: $cmd\nPerintah ini bisa menghapus atau mengubah file.",
                confirmLabel = "Jalankan",
                onConfirm = launch,
            )
        } else {
            launch()
        }
    }

    fun requestInstall(cmd: String?, dir: File?) {
        if (cmd == null || dir == null) return
        val tool = cmd.substringBefore(' ')
        if (runtimes.firstOrNull { it.tool == tool }?.available != true) {
            error = "$tool tidak ditemukan di perangkat. Instalasi tidak dijalankan."
            return
        }
        confirm = ConfirmAction(
            title = "Pasang dependency?",
            message = "Perintah: $cmd\nFolder: ${dir.name}\nPaket akan diunduh dari internet.",
            confirmLabel = "Pasang",
            onConfirm = {
                perform("Instalasi dimulai.") {
                    val (env, secrets) = devEnv(storage, projectId)
                    installer.start(cmd, dir, env, secrets)
                }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Kembali") }
            Text(
                "Layanan: ${info?.name ?: "..."}",
                style = MaterialTheme.typography.titleLarge,
                color = WsColor.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WsColor.Success) }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WsColor.Error) }

        val anyActive = web.state == ServiceState.RUNNING || web.state == ServiceState.STARTING ||
            api.state == ServiceState.RUNNING || api.state == ServiceState.STARTING
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
            Button(enabled = info != null && !anyActive, onClick = { requestStartAll() }) { Text("Start All") }
            OutlinedButton(enabled = anyActive, onClick = {
                runOrchestration {
                    stopAllServices(projectId)
                    "Semua layanan dihentikan."
                }
            }) { Text("Stop All") }
            OutlinedButton(enabled = anyActive, onClick = {
                runOrchestration {
                    stopAllServices(projectId)
                    val dir = cwd
                    val config = RunConfig(frontend = command.trim(), backend = apiCommand.trim())
                    startAllServices(storage, projectId, dir, info?.backend, config)
                }
            }) { Text("Restart All") }
        }
        Text(
            "Start All menyimpan perintah yang sedang diisi ke run.json.",
            style = MaterialTheme.typography.bodySmall,
            color = WsColor.TextSecondary,
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                SectionTitle("Runtime di perangkat")
                if (runtimes.isEmpty()) {
                    Text("Memeriksa...", color = WsColor.TextSecondary)
                }
                runtimes.forEach { r ->
                    Text(
                        if (r.available) "${r.tool}: ${r.version ?: "terpasang"}" else "${r.tool}: tidak tersedia",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (r.available) WsColor.Success else WsColor.TextSecondary,
                    )
                }
            }

            item {
                SectionTitle("Proses")
                WsPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Status: ${webState.label}", color = statusColor(webState))
                        Text("Port: ${web.port ?: "-"}", color = WsColor.TextSecondary)
                        Text("Folder: ${cwd?.name ?: "-"}", color = WsColor.TextSecondary)
                        if (info?.backend != null) {
                            Text(
                                "Jalankan backend dulu. URL API dipasang saat frontend dimulai.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WsColor.TextSecondary,
                            )
                        }
                        OutlinedTextField(
                            value = command,
                            onValueChange = { command = it },
                            singleLine = true,
                            label = { Text("Perintah, misalnya npm run dev") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(enabled = canStart, onClick = { requestRun() }) { Text("Jalankan") }
                            OutlinedButton(enabled = canStop, onClick = {
                                scope.launch { withContext(Dispatchers.IO) { web.stop() } }
                            }) { Text("Hentikan") }
                        }
                    }
                }
            }

            item {
                SectionTitle("Backend")
                WsPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val choice = info?.backend
                        if (choice == null) {
                            Text("Tidak ada backend yang bisa dijalankan.", color = WsColor.TextSecondary)
                        } else {
                            val state = api.state
                            Text("${choice.label}: ${state.label}", color = statusColor(state))
                            Text("URL: ${api.port?.let { "http://127.0.0.1:$it" } ?: "-"}", color = WsColor.TextSecondary)
                            OutlinedTextField(
                                value = apiCommand,
                                onValueChange = { apiCommand = it },
                                singleLine = true,
                                label = { Text("Perintah backend") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    enabled = apiCommand.isNotBlank() &&
                                        (state == ServiceState.STOPPED || state == ServiceState.FAILED),
                                    onClick = { requestBackend() },
                                ) { Text("Jalankan backend") }
                                OutlinedButton(
                                    enabled = state == ServiceState.STARTING || state == ServiceState.RUNNING,
                                    onClick = { scope.launch { withContext(Dispatchers.IO) { api.stop() } } },
                                ) { Text("Hentikan") }
                            }
                        }
                    }
                }
            }

            item {
                SectionTitle("Dependency")
                WsPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Instalasi: ${installState.label}",
                            color = statusColor(installState),
                        )
                        Text(
                            installCmd?.let { "Perintah: $it" } ?: "Tidak ada perintah instalasi untuk project ini.",
                            color = WsColor.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(
                            enabled = installCmd != null && cwd != null && installState != ServiceState.STARTING &&
                                installState != ServiceState.RUNNING,
                            onClick = { requestInstall(installCmd, cwd) },
                        ) { Text("Pasang dependency") }
                        info?.backendInstall?.let { apiInstall ->
                            OutlinedButton(
                                enabled = installState != ServiceState.STARTING && installState != ServiceState.RUNNING,
                                onClick = { requestInstall(apiInstall, info?.backend?.dir) },
                            ) { Text("Pasang dependency backend") }
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()) {
                    SectionTitle("Log")
                    TextButton(onClick = { perform { logs.clear() } }) { Text("Bersihkan") }
                }
            }

            items(entries) { e ->
                Text(
                    "${TIME_FORMAT.format(Date(e.time))} [${e.source}] ${e.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = levelColor(e.level),
                )
            }
        }
    }

    confirm?.let { c ->
        ConfirmDialog(
            title = c.title,
            message = c.message,
            confirmLabel = c.confirmLabel,
            onConfirm = {
                confirm = null
                c.onConfirm()
            },
            onDismiss = { confirm = null },
        )
    }
}

private fun statusColor(state: ServiceState): Color = when (state) {
    ServiceState.RUNNING -> WsColor.Success
    ServiceState.FAILED -> WsColor.Error
    ServiceState.STARTING, ServiceState.STOPPING -> WsColor.Warning
    ServiceState.STOPPED -> WsColor.TextSecondary
}

private fun levelColor(level: LogLevel): Color = when (level) {
    LogLevel.ERROR -> WsColor.Error
    LogLevel.WARN -> WsColor.Warning
    LogLevel.INFO -> WsColor.TextSecondary
}
