package com.webstudio.editor

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream

private const val ASSET_HOST = "appassets.androidplatform.net"
private const val EDITOR_URL = "https://$ASSET_HOST/assets/editor/index.html"

/**
 * Jembatan ke CodeMirror 6 di WebView. Semua perintah dikirim sebagai skrip JavaScript dan
 * diantrekan sampai editor siap. Sumber ada di editor-src/, hasil bundel di assets/editor/editor.js.
 *
 * Semua [tabId] adalah path relatif file di dalam source project, misalnya "src/main.js".
 */
class CodeEditorController {
    private var webView: WebView? = null
    private var ready = false
    private val pending = ArrayDeque<String>()

    /** Dipanggil saat status kotor sebuah tab berubah. Selalu di thread utama. */
    internal var onDirty: (String, Boolean) -> Unit = { _, _ -> }

    /** Dipanggil saat pengguna menekan Ctrl/Cmd+S di editor. Selalu di thread utama. */
    internal var onSaveRequest: (String) -> Unit = {}

    fun openTab(tabId: String, text: String) =
        exec("wsEditor.openTab(${js(tabId)},${js(languageFor(tabId))},${js(text)})")

    fun activate(tabId: String) = exec("wsEditor.activate(${js(tabId)})")

    fun close(tabId: String) = exec("wsEditor.close(${js(tabId)})")

    /** Dipanggil setelah [text] berhasil ditulis ke disk. */
    fun markSaved(tabId: String, text: String) =
        exec("wsEditor.markSaved(${js(tabId)},${js(text)})")

    fun openSearch() = exec("wsEditor.openSearch()")

    /** Mengambil isi tab. [onResult] menerima null jika editor belum siap atau tab tidak ada. */
    fun readText(tabId: String, onResult: (String?) -> Unit) {
        val view = webView
        if (!ready || view == null) {
            onResult(null)
            return
        }
        view.evaluateJavascript("wsEditor.getText(${js(tabId)})") { raw ->
            onResult(runCatching { Json.parseToJsonElement(raw).jsonPrimitive.contentOrNull }.getOrNull())
        }
    }

    internal fun attach(view: WebView) {
        webView = view
    }

    internal fun markReady() {
        ready = true
        val view = webView ?: return
        while (pending.isNotEmpty()) view.evaluateJavascript(pending.removeFirst(), null)
    }

    internal fun release() {
        webView?.destroy()
        webView = null
        ready = false
        pending.clear()
    }

    private fun exec(script: String) {
        val view = webView
        if (ready && view != null) view.evaluateJavascript(script, null) else pending.addLast(script)
    }
}

/** Menyisipkan string ke skrip sebagai literal JavaScript yang aman (string JSON juga valid JS). */
private fun js(value: String): String = Json.encodeToString(String.serializer(), value)

/**
 * Objek yang dilihat JavaScript sebagai `window.Android`. Dipanggil dari thread WebView,
 * jadi setiap aksi dikirim ulang ke thread utama.
 */
private class EditorBridge(private val controller: CodeEditorController) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onReady() {
        main.post { controller.markReady() }
    }

    @JavascriptInterface
    fun onDirty(tabId: String, dirty: Boolean) {
        main.post { controller.onDirty(tabId, dirty) }
    }

    @JavascriptInterface
    fun onSaveRequest(tabId: String) {
        main.post { controller.onSaveRequest(tabId) }
    }
}

/**
 * Menampilkan editor. Pemanggilnya membuat [CodeEditorController] lalu meneruskannya ke sini.
 * Konten dimuat dari aset aplikasi lewat WebViewAssetLoader; permintaan ke host lain diblokir.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodeEditorView(
    controller: CodeEditorController,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val loader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
                .build()

            WebView(context).apply {
                setBackgroundColor(AndroidColor.parseColor("#080B12"))
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest,
                    ): WebResourceResponse? {
                        if (request.url.host == ASSET_HOST) {
                            return loader.shouldInterceptRequest(request.url)
                        }
                        // Editor offline: semua permintaan lain dijawab kosong.
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                }
                addJavascriptInterface(EditorBridge(controller), "Android")
                controller.attach(this)
                loadUrl(EDITOR_URL)
            }
        },
    )
}
