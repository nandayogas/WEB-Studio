package com.webstudio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.webstudio.storage.FileNode
import com.webstudio.storage.ProjectFiles
import com.webstudio.storage.ProjectStorage
import com.webstudio.ui.theme.WsColor
import com.webstudio.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class NewItemKind { FILE, FOLDER }

/**
 * Penjelajah file project (Fase 2): telusuri folder, buka file di editor, serta buat, ganti nama,
 * dan hapus file atau folder. Hapus selalu meminta konfirmasi (PRD 5.2).
 */
@Composable
fun ExplorerScreen(
    projectId: String,
    storage: ProjectStorage,
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit,
    onDetect: () -> Unit,
    onEnv: () -> Unit,
    onServices: () -> Unit,
    onPreview: () -> Unit,
    onDatabase: () -> Unit,
) {
    val files = remember(storage) { ProjectFiles(storage) }
    val scope = rememberCoroutineScope()

    var projectName by remember { mutableStateOf("") }
    var path by rememberSaveable { mutableStateOf("") }
    var nodes by remember { mutableStateOf<List<FileNode>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf<NewItemKind?>(null) }
    var renaming by remember { mutableStateOf<FileNode?>(null) }
    var deleting by remember { mutableStateOf<FileNode?>(null) }

    fun report(text: String?, isError: Boolean = false) {
        message = text
        messageIsError = isError
    }

    /** Menjalankan operasi file di IO, lalu memuat ulang daftar bila berhasil. */
    fun runFileOp(success: String, block: () -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(block) }
            result
                .onSuccess {
                    report(success)
                    reloadKey += 1
                }
                .onFailure { report(it.message ?: "Operasi gagal.", isError = true) }
        }
    }

    LaunchedEffect(projectId) {
        projectName = withContext(Dispatchers.IO) {
            runCatching { storage.get(projectId)?.name }.getOrNull()
        } ?: "Project tidak ditemukan"
    }

    LaunchedEffect(projectId, path, reloadKey) {
        nodes = null
        error = null
        withContext(Dispatchers.IO) { runCatching { storage.listFiles(projectId, path) } }
            .onSuccess { nodes = it }
            .onFailure { error = it.message ?: "Gagal membaca folder." }
    }

    BackHandler(enabled = path.isNotEmpty()) {
        path = path.substringBeforeLast('/', "")
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                if (path.isEmpty()) onBack() else path = path.substringBeforeLast('/', "")
            }) {
                Text(if (path.isEmpty()) "Kembali" else "Naik")
            }
            Text(
                projectName,
                style = MaterialTheme.typography.titleLarge,
                color = WsColor.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("/$path", style = MaterialTheme.typography.bodySmall, color = WsColor.Accent)

        Row(
            modifier = Modifier.padding(vertical = 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = { creating = NewItemKind.FILE }) { Text("+ File") }
            OutlinedButton(onClick = { creating = NewItemKind.FOLDER }) { Text("+ Folder") }
            OutlinedButton(onClick = { reloadKey += 1 }) { Text("Muat ulang") }
            OutlinedButton(onClick = {}, enabled = false) { Text("Expand all (belum tersedia)") }
            OutlinedButton(onClick = {}, enabled = false) { Text("Collapse all (belum tersedia)") }
            OutlinedButton(onClick = onDetect) { Text("Deteksi") }
            OutlinedButton(onClick = onEnv) { Text("Env") }
            OutlinedButton(onClick = onServices) { Text("Layanan") }
            OutlinedButton(onClick = onPreview) { Text("Pratinjau") }
            OutlinedButton(onClick = onDatabase) { Text("Database") }
        }

        message?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (messageIsError) WsColor.Error else WsColor.Success,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        error?.let { Text(it, color = WsColor.Error) }

        val list = nodes
        when {
            error != null -> Unit
            list == null -> CircularProgressIndicator(modifier = Modifier.padding(top = 16.dp))
            list.isEmpty() -> Text("Folder kosong.", color = WsColor.TextSecondary)
            else -> LazyColumn(modifier = Modifier.weight(1f)) {
                items(list, key = { it.relativePath }) { node ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (node.isDirectory) path = node.relativePath else onOpenFile(node.relativePath)
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (node.isDirectory) "${node.name}/" else node.name,
                                color = if (node.isDirectory) WsColor.Accent else WsColor.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!node.isDirectory) {
                                Text(formatBytes(node.size), style = MaterialTheme.typography.bodySmall, color = WsColor.TextSecondary)
                            }
                        }
                        Box {
                            TextButton(onClick = { menuFor = node.relativePath }) {
                                Text("Opsi", color = WsColor.TextSecondary)
                            }
                            DropdownMenu(
                                expanded = menuFor == node.relativePath,
                                onDismissRequest = { menuFor = null },
                            ) {
                                if (!node.isDirectory) {
                                    DropdownMenuItem(
                                        text = { Text("Buka") },
                                        onClick = {
                                            menuFor = null
                                            onOpenFile(node.relativePath)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Ganti nama") },
                                    onClick = {
                                        menuFor = null
                                        renaming = node
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Hapus", color = WsColor.Error) },
                                    onClick = {
                                        menuFor = null
                                        deleting = node
                                    },
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = WsColor.Border)
                }
            }
        }
    }

    creating?.let { kind ->
        NameDialog(
            title = if (kind == NewItemKind.FILE) "File baru" else "Folder baru",
            initial = "",
            confirmLabel = "Buat",
            label = "Nama",
            onConfirm = { name ->
                creating = null
                runFileOp(if (kind == NewItemKind.FILE) "File dibuat." else "Folder dibuat.") {
                    if (kind == NewItemKind.FILE) files.createFile(projectId, path, name)
                    else files.createFolder(projectId, path, name)
                }
            },
            onDismiss = { creating = null },
        )
    }

    renaming?.let { node ->
        NameDialog(
            title = "Ganti nama",
            initial = node.name,
            confirmLabel = "Simpan",
            label = "Nama",
            onConfirm = { name ->
                renaming = null
                runFileOp("Nama diubah.") { files.rename(projectId, node.relativePath, name) }
            },
            onDismiss = { renaming = null },
        )
    }

    deleting?.let { node ->
        ConfirmDialog(
            title = "Hapus ${node.name}?",
            message = if (node.isDirectory) {
                "Folder beserta seluruh isinya akan dihapus permanen."
            } else {
                "File akan dihapus permanen."
            },
            confirmLabel = "Hapus",
            onConfirm = {
                deleting = null
                runFileOp("\"${node.name}\" dihapus.") { files.delete(projectId, node.relativePath) }
            },
            onDismiss = { deleting = null },
        )
    }
}
