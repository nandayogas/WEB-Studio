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
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.webstudio.storage.ProjectMeta
import com.webstudio.ui.theme.WsColor

@Composable
fun ProjectsScreen(
    state: ProjectsUiState,
    onImport: () -> Unit,
    onCreate: (String) -> Unit,
    onOpen: (ProjectMeta) -> Unit,
    onRename: (ProjectMeta, String) -> Unit,
    onDelete: (ProjectMeta) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ProjectMeta?>(null) }
    var deleting by remember { mutableStateOf<ProjectMeta?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        if (state.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Text("Projects", style = MaterialTheme.typography.headlineSmall, color = WsColor.TextPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            Button(onClick = { creating = true }) { Text("New") }
            OutlinedButton(onClick = onImport) { Text("Import ZIP") }
        }

        state.message?.let {
            Text(
                it,
                modifier = Modifier.padding(bottom = 8.dp),
                color = if (state.messageIsError) WsColor.Error else WsColor.Success,
            )
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (state.projects.isEmpty()) {
                item { Text("Belum ada project.", color = WsColor.TextSecondary) }
            }
            items(state.projects, key = { it.id }) { project ->
                Card(
                    onClick = { onOpen(project) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(project.name, style = MaterialTheme.typography.titleSmall, color = WsColor.TextPrimary)
                        Text(
                            "ID ${project.id.take(8)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WsColor.TextSecondary,
                        )
                        Row {
                            TextButton(onClick = { renaming = project }) { Text("Ganti nama") }
                            TextButton(onClick = { deleting = project }) {
                                Text("Hapus", color = WsColor.Error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = "Project baru",
            initial = "",
            confirmLabel = "Buat",
            onConfirm = {
                onCreate(it)
                creating = false
            },
            onDismiss = { creating = false },
        )
    }

    renaming?.let { project ->
        NameDialog(
            title = "Ganti nama project",
            initial = project.name,
            confirmLabel = "Simpan",
            onConfirm = {
                onRename(project, it)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
    }

    deleting?.let { project ->
        ConfirmDialog(
            title = "Hapus project?",
            message = "Project \"${project.name}\" beserta source dan arsip ZIP asli akan dihapus permanen. " +
                "Tindakan ini tidak bisa dibatalkan.",
            confirmLabel = "Hapus",
            onConfirm = {
                onDelete(project)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}
