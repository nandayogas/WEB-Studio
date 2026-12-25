package com.nayze.studio.preview

import android.content.ActivityNotFoundException
import android.content.Intent
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nayze.studio.lan.LanTarget
import com.nayze.studio.lan.ParseResult
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PreviewScreen() {
    var input by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var target by remember { mutableStateOf<LanTarget?>(null) }
    var viewportIndex by rememberSaveable { mutableStateOf(1) }
    var zoom by rememberSaveable { mutableStateOf(1f) }
    var reloadKey by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    val log = remember { PreviewLog() }

    fun connect() {
        when (val result = LanTarget.parse(input)) {
            is ParseResult.Ok -> {
                error = null
                if (target != result.target) log.clear()
                target = result.target
                reloadKey++
            }
            is ParseResult.Error -> error = result.reason.message
        }
    }

    val viewport = Viewport.PRESETS[viewportIndex]
    val current = target

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    error = null
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Host:port") },
                placeholder = { Text("192.168.1.5:3000") },
                isError = error != null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { connect() }),
            )
            Button(onClick = { connect() }) { Text("Buka") }
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        current?.let { t ->
            Text("Alamat: ${t.url()}", style = MaterialTheme.typography.bodySmall)
            if (!t.isLanHost) {
                Text(
                    "Peringatan: host ini bukan alamat LAN. HTTP tidak terenkripsi.",
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Viewport.PRESETS.forEachIndexed { index, vp ->
                FilterChip(
                    selected = index == viewportIndex,
                    onClick = { viewportIndex = index },
                    label = { Text("${vp.name} ${vp.widthDp}×${vp.heightDp}") },
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { zoom = ZoomRange.clamp(zoom - ZoomRange.STEP) }) { Text("−") }
            Text("${(zoom * 100).roundToInt()}%")
            OutlinedButton(onClick = { zoom = ZoomRange.clamp(zoom + ZoomRange.STEP) }) { Text("+") }
            Spacer(Modifier.weight(1f))
            if (loading) Text("Memuat…", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = { reloadKey++ },
                enabled = current != null,
            ) { Text("Muat ulang") }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (current == null) {
                Text(
                    "Masukkan host:port laptop di LAN, lalu tekan Buka.",
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                // Ukuran yang muat di area, dikalikan zoom. Konten tetap dirender pada ukuran viewport asli.
                val fit = min(1f, min(maxWidth.value / viewport.widthDp, maxHeight.value / viewport.heightDp))
                val scale = fit * zoom
                Box(
                    modifier = Modifier
                        .size(
                            width = (viewport.widthDp * scale).dp,
                            height = (viewport.heightDp * scale).dp,
                        )
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .requiredSize(viewport.widthDp.dp, viewport.heightDp.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0f, 0f)
                            },
                    ) {
                        LanWebView(
                            target = current,
                            reloadKey = reloadKey,
                            log = log,
                            onLoading = { loading = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Console", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { log.clear() }) { Text("Hapus") }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            items(log.lines) { line ->
                Text(
                    text = "[${line.level}] ${line.text}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = colorFor(line.level),
                )
            }
        }
    }
}

@Composable
private fun LanWebView(
    target: LanTarget,
    reloadKey: Int,
    log: PreviewLog,
    onLoading: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val url = target.url()
    // Simpan referensi WebView agar bisa dihancurkan saat URL berubah atau layar ditutup.
    val webViewRef = remember(url, reloadKey) { arrayOfNulls<WebView>(1) }

    DisposableEffect(url, reloadKey) {
        onDispose {
            webViewRef[0]?.let {
                it.stopLoading()
                it.destroy()
            }
            webViewRef[0] = null
        }
    }

    key(url, reloadKey) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val uri = request?.url ?: return true
                            val scheme = uri.scheme?.lowercase()
                            if (scheme != "http" && scheme != "https") {
                                log.add(LogLevel.WARN, "Diblokir: $uri")
                                return true
                            }
                            if (target.matchesHost(uri.host)) return false
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            } catch (_: ActivityNotFoundException) {
                                log.add(LogLevel.ERROR, "Tidak ada aplikasi untuk membuka $uri")
                            }
                            return true
                        }

                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                            val req = request ?: return null
                            val method = req.method
                            val requestUrl = req.url.toString()
                            view?.post { log.add(LogLevel.LOG, "$method $requestUrl") }
                            return null
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            onLoading(true)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            onLoading(false)
                            log.add(LogLevel.INFO, "Halaman dimuat: $url")
                        }

                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                            if (request?.isForMainFrame == true) {
                                onLoading(false)
                                log.add(LogLevel.ERROR, "Gagal memuat: ${error?.description}")
                            }
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                            val msg = message ?: return false
                            val level = when (msg.messageLevel()) {
                                ConsoleMessage.MessageLevel.ERROR -> LogLevel.ERROR
                                ConsoleMessage.MessageLevel.WARNING -> LogLevel.WARN
                                ConsoleMessage.MessageLevel.TIP -> LogLevel.INFO
                                else -> LogLevel.LOG
                            }
                            log.add(level, "${msg.message()} (${msg.sourceId()}:${msg.lineNumber()})")
                            return true
                        }
                    }

                    webViewRef[0] = this
                    loadUrl(url)
                }
            },
        )
    }
}

private fun colorFor(level: LogLevel): Color = when (level) {
    LogLevel.ERROR -> Color(0xFFFF465C)
    LogLevel.WARN -> Color(0xFFF5B942)
    LogLevel.INFO -> Color(0xFF168BFF)
    LogLevel.LOG -> Color.Unspecified
}
