package com.webstudio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.webstudio.storage.FileNode
import com.webstudio.storage.ProjectStorage
import com.webstudio.ui.theme.WsColor
import com.webstudio.util.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Penjelajah file read-only untuk folder source project. Membuka isi file menjadi tugas Fase 2. */
@Composable
fun ExplorerScreen(projectId: String, storage: ProjectStorage, onBack: () -> Unit) {
    var projectName by remember { mutableStateOf("") }
    var path by rememberSaveable { mutableStateOf("") }
    var nodes by remember { mutableStateOf<List<FileNode>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(projectId) {
        projectName = withContext(Dispatchers.IO) {
            runCatching { storage.get(projectId)?.name }.getOrNull()
        } ?: "Project tidak ditemukan"
    }

    LaunchedEffect(projectId, path) {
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
            Text(projectName, style = MaterialTheme.typography.titleLarge, color = WsColor.TextPrimary)
        }
        Text("/$path", style = MaterialTheme.typography.bodySmall, color = WsColor.Accent)
        Text(
            "Membuka isi file akan tersedia di Fase 2 (Editor).",
            style = MaterialTheme.typography.bodySmall,
            color = WsColor.TextSecondary,
            modifier = Modifier.padding(vertical = 8.dp),
        )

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
                            .clickable(enabled = node.isDirectory) { path = node.relativePath }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            if (node.isDirectory) "${node.name}/" else node.name,
                            color = if (node.isDirectory) WsColor.Accent else WsColor.TextPrimary,
                        )
                        if (!node.isDirectory) {
                            Text(formatBytes(node.size), color = WsColor.TextSecondary)
                        }
                    }
                    HorizontalDivider(color = WsColor.Border)
                }
            }
        }
    }
}
