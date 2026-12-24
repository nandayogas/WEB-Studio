package com.webstudio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.webstudio.R
import com.webstudio.storage.ProjectMeta
import com.webstudio.ui.theme.WsColor
import com.webstudio.util.formatBytes

/**
 * Dashboard gaya workspace gelap (mengikuti referensi desain). Layout dibuat untuk layar ponsel:
 * panel disusun vertikal, dan elemen yang belum punya kode ditandai "belum tersedia".
 */
@Composable
fun DashboardScreen(
    state: ProjectsUiState,
    onImport: () -> Unit,
    onCreate: (String) -> Unit,
    onOpenProjects: () -> Unit,
    onOpenProject: (ProjectMeta) -> Unit,
    onMenu: () -> Unit = {},
) {
    var creating by remember { mutableStateOf(false) }
    val latest = state.projects.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(WsColor.Background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.busy) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = WsColor.Accent) }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Image(painterResource(R.drawable.ws_logo), contentDescription = null, Modifier.size(52.dp))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(
                        "WEB STUDIO",
                        style = MaterialTheme.typography.headlineSmall,
                        color = WsColor.TextPrimary,
                    )
                    Text(
                        "Build • Test • Perfect",
                        style = MaterialTheme.typography.bodySmall,
                        color = WsColor.TextSecondary,
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onMenu) {
                    Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = WsColor.TextPrimary)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard("Total project", state.projects.size.toString(), Modifier.weight(1f))
                StatCard("Storage", formatBytes(state.storageBytes), Modifier.weight(1f))
                // Belum ada runtime aktif di dashboard, jadi angka ini tetap 0 sampai ada layanan yang berjalan.
                StatCard("Layanan berjalan", "0", Modifier.weight(1f))
            }
        }

        item { SectionTitle("Project aktif") }
        item {
            if (latest == null) {
                WsPanel(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Belum ada project. Impor ZIP atau buat project baru.",
                        color = WsColor.TextSecondary,
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(WsColor.Accent),
                    )
                    WsPanel(
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenProject(latest) },
                    ) {
                        Column {
                            Text(
                                latest.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = WsColor.TextPrimary,
                            )
                            Text(
                                latest.importedFrom?.let { "Diimpor dari $it" } ?: "Project buatan sendiri",
                                style = MaterialTheme.typography.bodySmall,
                                color = WsColor.TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle("Aksi cepat") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ActionTile("Import ZIP", enabled = true, modifier = Modifier.weight(1f), onClick = onImport)
                ActionTile("New Project", enabled = true, modifier = Modifier.weight(1f)) { creating = true }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ActionTile("Open Project", enabled = true, modifier = Modifier.weight(1f), onClick = onOpenProjects)
                ActionTile("Terminal", enabled = false, modifier = Modifier.weight(1f)) {}
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ActionTile("Start All", enabled = false, modifier = Modifier.weight(1f)) {}
                ActionTile("Stop All", enabled = false, modifier = Modifier.weight(1f)) {}
                ActionTile("Restart All", enabled = false, modifier = Modifier.weight(1f)) {}
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ActionTile("Export Project", enabled = false, modifier = Modifier.weight(1f)) {}
                ActionTile("Settings", enabled = false, modifier = Modifier.weight(1f)) {}
            }
        }
        item {
            Text(
                "Terminal, Start All, Stop All, Restart All, Export Project, dan Settings belum tersedia. " +
                    "Start, Stop, dan Restart per project ada di layar Layanan.",
                style = MaterialTheme.typography.bodySmall,
                color = WsColor.TextSecondary,
            )
        }

        item { SectionTitle("Project terbaru") }
        if (state.projects.isEmpty()) {
            item {
                Text("Belum ada project.", color = WsColor.TextSecondary)
            }
        }
        items(state.projects.take(5), key = { it.id }) { project ->
            WsPanel(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenProject(project) },
            ) {
                Column {
                    Text(project.name, style = MaterialTheme.typography.titleSmall, color = WsColor.TextPrimary)
                    project.importedFrom?.let {
                        Text("Diimpor dari $it", style = MaterialTheme.typography.bodySmall, color = WsColor.TextSecondary)
                    }
                }
            }
        }

        state.message?.let { msg ->
            item {
                Text(
                    msg,
                    modifier = Modifier.padding(top = 8.dp),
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

/** Tombol aksi berbentuk panel. Saat [enabled] false, tampil redup dan tidak bisa ditekan. */
@Composable
private fun ActionTile(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    WsPanel(
        modifier = modifier,
        onClick = if (enabled) onClick else null,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) WsColor.Accent else WsColor.TextSecondary.copy(alpha = 0.5f),
            )
            if (!enabled) {
                Text(
                    "belum tersedia",
                    style = MaterialTheme.typography.bodySmall,
                    color = WsColor.TextSecondary.copy(alpha = 0.5f),
                )
            }
        }
    }
}
