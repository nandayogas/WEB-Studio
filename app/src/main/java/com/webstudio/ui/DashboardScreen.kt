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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.webstudio.storage.ProjectMeta
import com.webstudio.ui.theme.WsColor
import com.webstudio.util.formatBytes

@Composable
fun DashboardScreen(
    state: ProjectsUiState,
    onImport: () -> Unit,
    onCreate: (String) -> Unit,
    onOpenProjects: () -> Unit,
    onOpenProject: (ProjectMeta) -> Unit,
) {
    var creating by remember { mutableStateOf(false) }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        if (state.busy) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }
        item {
            Text("WEB STUDIO", style = MaterialTheme.typography.headlineMedium, color = WsColor.TextPrimary)
        }
        item {
            Text("BUILD. TEST. PERFECT.", style = MaterialTheme.typography.labelMedium, color = WsColor.Accent)
        }

        item { SectionTitle("Ringkasan") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard("Total project", state.projects.size.toString(), Modifier.weight(1f))
                StatCard("Storage", formatBytes(state.storageBytes), Modifier.weight(1f))
                // Belum ada runtime di Fase 1, sehingga tidak ada layanan yang bisa berjalan.
                StatCard("Layanan berjalan", "0", Modifier.weight(1f))
            }
        }

        item { SectionTitle("Aksi cepat") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onImport) { Text("Import ZIP") }
                OutlinedButton(onClick = { creating = true }) { Text("New Project") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenProjects) { Text("Open Project") }
                OutlinedButton(onClick = {}, enabled = false) { Text("Terminal (Fase 5)") }
            }
        }

        item { SectionTitle("Project terbaru") }
        if (state.projects.isEmpty()) {
            item {
                Text(
                    "Belum ada project. Impor ZIP atau buat project baru.",
                    color = WsColor.TextSecondary,
                )
            }
        }
        items(state.projects.take(5), key = { it.id }) { project ->
            Card(
                onClick = { onOpenProject(project) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(project.name, style = MaterialTheme.typography.titleSmall, color = WsColor.TextPrimary)
                    project.importedFrom?.let {
                        Text(
                            "Diimpor dari $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = WsColor.TextSecondary,
                        )
                    }
                }
            }
        }

        state.message?.let { msg ->
            item {
                Text(
                    msg,
                    modifier = Modifier.padding(top = 12.dp),
                    color = if (state.messageIsError) WsColor.Error else WsColor.Success,
                )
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
}
