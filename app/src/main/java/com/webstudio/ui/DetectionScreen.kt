package com.webstudio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.webstudio.detection.CompatibilityStatus
import com.webstudio.detection.DetectedProject
import com.webstudio.detection.DetectionReport
import com.webstudio.detection.ProjectDetector
import com.webstudio.detection.ProjectKind
import com.webstudio.storage.ProjectStorage
import com.webstudio.ui.theme.WsColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Laporan deteksi project (Fase 3). Hanya membaca manifest dan source; tidak menjalankan apa pun.
 * "Dikenali" tidak pernah ditampilkan sebagai "berjalan" atau "didukung".
 */
@Composable
fun DetectionScreen(
    projectId: String,
    storage: ProjectStorage,
    onBack: () -> Unit,
) {
    var projectName by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<DetectionReport?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(projectId) {
        projectName = withContext(Dispatchers.IO) {
            runCatching { storage.get(projectId)?.name }.getOrNull()
        } ?: "Project tidak ditemukan"
    }

    LaunchedEffect(projectId, reloadKey) {
        running = true
        error = null
        report = null
        val result = withContext(Dispatchers.IO) {
            runCatching { ProjectDetector().detect(storage.sourceDir(projectId)) }
        }
        result
            .onSuccess { report = it }
            .onFailure { error = it.message ?: "Deteksi gagal." }
        running = false
    }

    val current = report
    val err = error

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Kembali") }
            Text(
                "Deteksi: $projectName",
                style = MaterialTheme.typography.titleLarge,
                color = WsColor.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "Hasil ini hanya analisis manifest dan source. Tidak ada yang dijalankan, jadi tidak ada klaim bahwa project berjalan.",
            style = MaterialTheme.typography.bodySmall,
            color = WsColor.TextSecondary,
        )
        OutlinedButton(
            onClick = { reloadKey += 1 },
            enabled = !running,
            modifier = Modifier.padding(vertical = 8.dp),
        ) { Text("Analisis ulang") }

        when {
            running -> CircularProgressIndicator(modifier = Modifier.padding(top = 16.dp))
            err != null -> Text(err, color = WsColor.Error)
            current == null -> Unit
            else -> Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (current.projects.isEmpty()) {
                    Text("Tidak ada project yang terdeteksi di folder ini.", color = WsColor.TextSecondary)
                }
                current.projects.forEach { ProjectCard(it) }
                EnvSection(current)
            }
        }
    }
}

@Composable
private fun ProjectCard(p: DetectedProject) {
    WsPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                if (p.relativeRoot.isEmpty()) "(root project)" else p.relativeRoot,
                style = MaterialTheme.typography.titleMedium,
                color = WsColor.TextPrimary,
            )
            Text("Jenis: ${kindLabel(p.kind)}", color = WsColor.TextPrimary)
            Text(compatibilityText(p.compatibility), color = compatibilityColor(p.compatibility))
            val fw = if (p.frameworks.isEmpty()) {
                "-"
            } else {
                p.frameworks.joinToString(", ") { f -> f.version?.let { "${f.name} ($it)" } ?: f.name }
            }
            Text("Framework: $fw", color = WsColor.TextSecondary)
            Text("Runtime: ${p.runtime ?: "-"}", color = WsColor.TextSecondary)
            if (p.packageManager != null) {
                Text("Package manager: ${p.packageManager}", color = WsColor.TextSecondary)
                Text(
                    if (p.dependenciesInstalled) "Dependency: terpasang" else "Dependency: belum terpasang",
                    color = WsColor.TextSecondary,
                )
            }
            p.notes.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = WsColor.TextSecondary)
            }
        }
    }
}

@Composable
private fun EnvSection(r: DetectionReport) {
    SectionTitle("Environment")
    val names = r.envReferences.map { it.name }.distinct()
    if (names.isEmpty() && r.declaredEnv.isEmpty()) {
        Text("Tidak ada referensi atau deklarasi environment.", color = WsColor.TextSecondary)
    } else {
        Text(
            "Variabel dipakai di kode: ${names.size}. Dideklarasikan di .env/.env.example: ${r.declaredEnv.size}.",
            color = WsColor.TextSecondary,
        )
    }
    r.missingEnv.forEach { Text("Belum dideklarasikan: $it", color = WsColor.Warning) }
    r.warnings.forEach {
        Text(it, style = MaterialTheme.typography.bodySmall, color = WsColor.Error)
    }
}

private fun kindLabel(kind: ProjectKind): String = when (kind) {
    ProjectKind.STATIC -> "Statis (HTML)"
    ProjectKind.FRONTEND -> "Frontend"
    ProjectKind.BACKEND -> "Backend"
    ProjectKind.FULLSTACK -> "Fullstack"
    ProjectKind.UNKNOWN -> "Tidak dikenali"
}

private fun compatibilityText(status: CompatibilityStatus): String = when (status) {
    CompatibilityStatus.RECOGNIZED_NOT_RUN -> "Dikenali dari manifest, belum dijalankan"
    CompatibilityStatus.NOT_RECOGNIZED -> "Tidak dikenali, tidak diklaim kompatibel"
}

private fun compatibilityColor(status: CompatibilityStatus) = when (status) {
    CompatibilityStatus.RECOGNIZED_NOT_RUN -> WsColor.Warning
    CompatibilityStatus.NOT_RECOGNIZED -> WsColor.Error
}
