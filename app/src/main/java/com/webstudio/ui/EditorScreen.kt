package com.webstudio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.webstudio.editor.CodeEditorController
import com.webstudio.editor.CodeEditorView
import com.webstudio.storage.ProjectFiles
import com.webstudio.storage.ProjectStorage
import com.webstudio.storage.SearchHit
import com.webstudio.ui.theme.WsColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class OpenTab(val path: String, val dirty: Boolean)

/**
 * Editor kode (Fase 2): beberapa tab, simpan (tombol atau Ctrl/Cmd+S), buka file, cari di file
 * yang aktif, dan cari di seluruh project. Edit yang belum disimpan dijaga lewat dialog konfirmasi
 * saat menutup tab atau keluar dari editor.
 */
@Composable
fun EditorScreen(
    projectId: String,
    storage: ProjectStorage,
    initialPath: String,
    onBack: () -> Unit,
) {
    val files = remember(storage) { ProjectFiles(storage) }
    val controller = remember { CodeEditorController() }
    val scope = rememberCoroutineScope()

    var projectName by remember { mutableStateOf("") }
    var tabs by remember { mutableStateOf(listOf<OpenTab>()) }
    var activePath by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }

    var showFilePicker by remember { mutableStateOf(false) }
    var pickerFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var pendingClose by remember { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }

    fun report(text: String?, isError: Boolean = false) {
        message = text
        messageIsError = isError
    }

    fun hasUnsaved(): Boolean = tabs.any { it.dirty }

    fun markDirty(path: String, dirty: Boolean) {
        tabs = tabs.map { if (it.path == path) it.copy(dirty = dirty) else it }
    }

    fun activateTab(path: String) {
        activePath = path
        controller.activate(path)
    }

    fun openFile(path: String) {
        if (tabs.any { it.path == path }) {
            activateTab(path)
            return
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { files.readText(projectId, path) } }
            result
                .onSuccess { text ->
                    tabs = tabs + OpenTab(path, dirty = false)
                    activePath = path
                    controller.openTab(path, text) // tab baru langsung aktif di sisi JavaScript
                }
                .onFailure { report(it.message ?: "Gagal membuka file.", isError = true) }
        }
    }

    fun closeTab(path: String) {
        val remaining = tabs.filter { it.path != path }
        tabs = remaining
        if (activePath == path) activePath = remaining.lastOrNull()?.path
        controller.close(path) // sisi JavaScript juga memilih tab terakhir sebagai pengganti
    }

    fun requestClose(path: String) {
        if (tabs.any { it.path == path && it.dirty }) pendingClose = path else closeTab(path)
    }

    fun save(path: String) {
        controller.readText(path) { text ->
            if (text == null) {
                report("Editor belum siap.", isError = true)
                return@readText
            }
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { files.writeText(projectId, path, text) }
                }
                result
                    .onSuccess {
                        controller.markSaved(path, text)
                        report("Tersimpan: $path")
                    }
                    .onFailure { report(it.message ?: "Gagal menyimpan.", isError = true) }
            }
        }
    }

    fun openFilePicker() {
        showFilePicker = true
        scope.launch {
            pickerFiles = withContext(Dispatchers.IO) {
                runCatching { files.listFiles(projectId) }.getOrDefault(emptyList())
            }
        }
    }

    fun runSearch() {
        scope.launch {
            searchHits = withContext(Dispatchers.IO) {
                runCatching { files.search(projectId, searchQuery) }.getOrDefault(emptyList())
            }
        }
    }

    fun leave() {
        if (hasUnsaved()) confirmLeave = true else onBack()
    }

    // Dipanggil dari JavaScript (pintasan Ctrl/Cmd+S dan status kotor). Dipasang sekali.
    LaunchedEffect(controller) {
        controller.onDirty = { path, dirty -> markDirty(path, dirty) }
        controller.onSaveRequest = { path -> save(path) }
    }

    LaunchedEffect(projectId) {
        projectName = withContext(Dispatchers.IO) {
            runCatching { storage.get(projectId)?.name }.getOrNull()
        } ?: "Project tidak ditemukan"
    }

    LaunchedEffect(initialPath) {
        if (initialPath.isNotEmpty()) openFile(initialPath)
    }

    BackHandler { leave() }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { leave() }) { Text("Kembali") }
            Text(
                projectName,
                style = MaterialTheme.typography.titleMedium,
                color = WsColor.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { activePath?.let { save(it) } }, enabled = activePath != null) {
                Text("Simpan", color = if (activePath != null) WsColor.Accent else WsColor.TextSecondary)
            }
        }

        Row(
            modifier = Modifier.padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { openFilePicker() }) { Text("Buka file") }
            OutlinedButton(onClick = { showSearch = true }) { Text("Cari di project") }
            OutlinedButton(onClick = { controller.openSearch() }, enabled = activePath != null) {
                Text("Cari di file")
            }
        }

        if (tabs.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(tabs, key = { it.path }) { tab ->
                    val selected = tab.path == activePath
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) WsColor.Panel else WsColor.Secondary)
                            .clickable { activateTab(tab.path) }
                            .padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            (if (tab.dirty) "● " else "") + tab.path.substringAfterLast('/'),
                            color = if (selected) WsColor.Accent else WsColor.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TextButton(onClick = { requestClose(tab.path) }) {
                            Text("×", color = WsColor.TextSecondary)
                        }
                    }
                }
            }
        }

        message?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (messageIsError) WsColor.Error else WsColor.Success,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CodeEditorView(controller = controller, modifier = Modifier.fillMaxSize())
            if (tabs.isEmpty()) {
                Text(
                    "Belum ada file terbuka. Pilih \"Buka file\" atau buka dari Explorer.",
                    color = WsColor.TextSecondary,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                )
            }
        }
    }

    if (showFilePicker) {
        AlertDialog(
            onDismissRequest = { showFilePicker = false },
            title = { Text("Buka file") },
            text = {
                if (pickerFiles.isEmpty()) {
                    Text("Tidak ada file di project ini.", color = WsColor.TextSecondary)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(pickerFiles) { path ->
                            Text(
                                path,
                                color = WsColor.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showFilePicker = false
                                        openFile(path)
                                    }
                                    .padding(vertical = 10.dp),
                            )
                            HorizontalDivider(color = WsColor.Border)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFilePicker = false }) { Text("Tutup") } },
        )
    }

    if (showSearch) {
        AlertDialog(
            onDismissRequest = { showSearch = false },
            title = { Text("Cari di project") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        label = { Text("Teks") },
                    )
                    Button(onClick = { runSearch() }, enabled = searchQuery.isNotBlank()) {
                        Text("Cari")
                    }
                    if (searchHits.isEmpty()) {
                        Text("Belum ada hasil.", color = WsColor.TextSecondary)
                    }
                    searchHits.forEach { hit ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSearch = false
                                    openFile(hit.path)
                                }
                                .padding(vertical = 6.dp),
                        ) {
                            Text("${hit.path}:${hit.line}", color = WsColor.Accent, style = MaterialTheme.typography.bodySmall)
                            Text(hit.text, color = WsColor.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSearch = false }) { Text("Tutup") } },
        )
    }

    pendingClose?.let { path ->
        AlertDialog(
            onDismissRequest = { pendingClose = null },
            title = { Text("Tutup tanpa menyimpan?") },
            text = { Text("Perubahan pada ${path.substringAfterLast('/')} belum disimpan dan akan hilang.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingClose = null
                    closeTab(path)
                }) { Text("Tutup", color = WsColor.Error) }
            },
            dismissButton = { TextButton(onClick = { pendingClose = null }) { Text("Batal") } },
        )
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Keluar dari editor?") },
            text = { Text("Ada file yang belum disimpan. Perubahan itu akan hilang.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    onBack()
                }) { Text("Keluar", color = WsColor.Error) }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Batal") } },
        )
    }
}
