package com.webstudio.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.webstudio.detection.ProjectDetector
import com.webstudio.detection.ProjectKind
import com.webstudio.preview.PreviewChoice
import com.webstudio.preview.PreviewDevice
import com.webstudio.preview.PreviewPlan
import com.webstudio.preview.StaticServer
import com.webstudio.runtime.LogLevel
import com.webstudio.runtime.RuntimeRegistry
import com.webstudio.runtime.ServiceState
import com.webstudio.runtime.ShellRunner
import com.webstudio.storage.ProjectStorage
import com.webstudio.ui.theme.WsColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File

private data class PreviewProject(
    val name: String,
    val dir: File,
    val choice: PreviewChoice,
    val devTool: String?,
)

/** Nama script dari package.json. Kalau file-nya rusak, dianggap tidak punya script. */
internal fun readScripts(dir: File): Set<String> = runCatching {
    val pkg = File(dir, "package.json")
    if (!pkg.isFile) return@runCatching emptySet<String>()
    val root = Json.parseToJsonElement(pkg.readText()).jsonObject
    (root["scripts"] as? JsonObject)?.keys.orEmpty()
}.getOrDefault(emptySet())

private fun loadPreviewProject(storage: ProjectStorage, projectId: String): PreviewProject {
    val name = storage.get(projectId)?.name ?: throw IllegalStateException("Project tidak ditemukan.")
    val src = storage.sourceDir(projectId)
    val report = ProjectDetector().detect(src)
    val detected = report.projects.firstOrNull {
        it.kind == ProjectKind.FRONTEND || it.kind == ProjectKind.FULLSTACK || it.kind == ProjectKind.STATIC
    } ?: report.projects.firstOrNull() ?: throw IllegalStateException("Tidak ada project yang terdeteksi.")
    val dir = File(src, detected.relativeRoot).takeIf { it.isDirectory } ?: src
    val choice = PreviewPlan.choose(
        kind = detected.kind,
        packageManager = detected.packageManager,
        frameworks = detected.frameworks.map { it.name },
        scripts = readScripts(dir),
        hasIndexHtml = File(dir, "index.html").isFile,
    )
    val devTool = if (choice is PreviewChoice.DevServer) detected.packageManager ?: "npm" else null
    return PreviewProject(name, dir, choice, devTool)
}

private fun isLoopback(host: String?): Boolean = host == "127.0.0.1" || host == "localhost"

/** WebView yang hanya memuat loopback. Tautan ke situs lain dibuka di browser luar. */
private fun createWebView(
    context: Context,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onError: (String) -> Unit,
    onExternal: (String) -> Unit,
): WebView = WebView(context).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (isLoopback(request.url.host)) return false
            onExternal(request.url.toString())
            return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) = onStart()

        override fun onPageFinished(view: WebView?, url: String?) = onFinish()

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) onError("${error.description} (${request.url})")
        }
    }
}

/**
 * Live Preview (Fase 6). Static project memakai StaticServer. Frontend dengan script dev memakai dev server
 * lewat Runtime Manager, dan WebView hanya memuat halaman setelah statusnya RUNNING dari proses nyata.
 */
@Composable
fun PreviewScreen(
    projectId: String,
    storage: ProjectStorage,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val web = remember(projectId) { RuntimeRegistry.web(projectId) }
    val logs = remember(projectId) { RuntimeRegistry.logsFor(projectId) }

    var project by remember { mutableStateOf<PreviewProject?>(null) }
    var device by remember { mutableStateOf(PreviewDevice.DESKTOP) }
    var staticUrl by remember { mutableStateOf<String?>(null) }
    var staticServer by remember { mutableStateOf<StaticServer?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(false) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    DisposableEffect(projectId) {
        onDispose { staticServer?.close() }
    }

    LaunchedEffect(projectId) {
        withContext(Dispatchers.IO) { runCatching { loadPreviewProject(storage, projectId) } }
            .onSuccess { project = it }
            .onFailure { error = it.message ?: "Gagal memuat project." }
    }

    // Mulai layanan sesuai pilihan preview. Dev server dicek dulu apakah tool-nya ada di perangkat.
    LaunchedEffect(project) {
        val p = project ?: return@LaunchedEffect
        when (val choice = p.choice) {
            is PreviewChoice.Static -> {
                val server = withContext(Dispatchers.IO) { runCatching { StaticServer(p.dir) } }
                server.onSuccess {
                    staticServer = it
                    staticUrl = "http://127.0.0.1:${it.port}/"
                }.onFailure { error = it.message ?: "Server statis gagal dijalankan." }
            }
            is PreviewChoice.DevServer -> {
                val tool = p.devTool ?: "npm"
                val available = withContext(Dispatchers.IO) {
                    ShellRunner().run("command -v $tool", timeoutMs = 5_000)?.isNotBlank() == true
                }
                if (!available) {
                    error = "$tool tidak ditemukan di perangkat. Dev server tidak bisa dijalankan."
                } else {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val (env, secrets) = frontendEnv(storage, projectId, p.dir)
                            web.start(choice.command, p.dir, env, secrets)
                        }
                    }.onFailure { error = it.message ?: "Dev server gagal dijalankan." }
                }
            }
            is PreviewChoice.Unsupported -> error = choice.reason
        }
    }

    // Status dev server dibaca dari proses nyata setiap detik.
    LaunchedEffect(projectId) {
        while (isActive) {
            withContext(Dispatchers.IO) { web.refresh() }
            tick += 1
            delay(1_000)
        }
    }

    val refreshed = tick
    val choice = project?.choice
    val target: String? = when (choice) {
        is PreviewChoice.Static -> staticUrl
        is PreviewChoice.DevServer ->
            if (web.state == ServiceState.RUNNING) web.port?.let { "http://127.0.0.1:$it/" } else null
        else -> null
    }
    val recentErrors = logs.snapshot().filter { it.level == LogLevel.ERROR }.takeLast(3)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Kembali") }
            Text(
                "Pratinjau: ${project?.name ?: "..."}",
                style = MaterialTheme.typography.titleLarge,
                color = WsColor.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PreviewDevice.entries.forEach { d ->
                if (d == device) {
                    Button(onClick = { device = d }) { Text(d.label) }
                } else {
                    OutlinedButton(onClick = { device = d }) { Text(d.label) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
            OutlinedButton(enabled = target != null, onClick = { webView?.reload() }) { Text("Muat ulang") }
            OutlinedButton(enabled = target != null, onClick = {
                target?.let { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
            }) { Text("Buka di browser") }
            OutlinedButton(onClick = {}, enabled = false) { Text("Layar penuh (belum tersedia)") }
            if (choice is PreviewChoice.DevServer) {
                OutlinedButton(
                    enabled = web.state == ServiceState.RUNNING || web.state == ServiceState.STARTING,
                    onClick = { scope.launch { withContext(Dispatchers.IO) { web.stop() } } },
                ) { Text("Hentikan") }
            }
        }

        Text(
            "Alamat: ${target ?: "belum ada halaman"}",
            style = MaterialTheme.typography.bodySmall,
            color = WsColor.Accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )

        val statusLine = when (choice) {
            is PreviewChoice.Static -> "Server statis: ${if (target != null) "berjalan" else "memulai"}"
            is PreviewChoice.DevServer -> "Dev server: ${web.state.label}${web.port?.let { ", port $it" } ?: ""}"
            is PreviewChoice.Unsupported, null -> null
        }
        statusLine?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WsColor.TextSecondary, modifier = Modifier.padding(top = 6.dp)) }
        if (choice is PreviewChoice.DevServer && web.state == ServiceState.STARTING) {
            Text(
                "Menunggu port aktif. Pastikan dev server membaca variabel PORT.",
                style = MaterialTheme.typography.bodySmall,
                color = WsColor.Warning,
            )
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WsColor.Error) }
        pageError?.let { Text("Halaman gagal dimuat: $it", style = MaterialTheme.typography.bodySmall, color = WsColor.Error) }
        if (recentErrors.isNotEmpty()) {
            Text("Error terbaru dari runtime:", style = MaterialTheme.typography.bodySmall, color = WsColor.Error)
            recentErrors.forEach { e ->
                Text("[${e.source}] ${e.message}", style = MaterialTheme.typography.bodySmall, color = WsColor.Error, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))

        Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
            if (target != null) {
                AndroidView(
                    modifier = (device.widthDp?.let { Modifier.width(it.dp) } ?: Modifier.fillMaxWidth()).fillMaxHeight(),
                    factory = {
                        createWebView(
                            context = it,
                            onStart = { loading = true; pageError = null },
                            onFinish = { loading = false },
                            onError = { msg -> loading = false; pageError = msg },
                            onExternal = { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
                        ).also { view -> webView = view }
                    },
                    update = { view ->
                        if (view.tag != target) {
                            view.tag = target
                            view.loadUrl(target)
                        }
                    },
                )
            } else if (choice != null) {
                Text(
                    if (choice is PreviewChoice.Unsupported) choice.reason else "Menunggu halaman siap...",
                    color = WsColor.TextSecondary,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
        // refreshed dibaca agar komposisi ikut diperbarui saat status berubah
        @Suppress("UNUSED_EXPRESSION")
        refreshed
    }
}
