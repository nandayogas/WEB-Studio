package com.webstudio.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.webstudio.detection.EnvReference
import com.webstudio.detection.ProjectDetector
import com.webstudio.env.EnvAssistant
import com.webstudio.env.EnvCheck
import com.webstudio.env.EnvMasking
import com.webstudio.env.EnvProfile
import com.webstudio.env.EnvProfileKind
import com.webstudio.env.EnvVar
import com.webstudio.env.isValidEnvName
import com.webstudio.env.looksSecret
import com.webstudio.security.AndroidKeystoreCipher
import com.webstudio.storage.EnvStore
import com.webstudio.storage.ProjectStorage
import com.webstudio.ui.theme.WsColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_ENV_FILE_BYTES = 256 * 1024

/**
 * Environment Manager (Fase 4): tiga profil, tambah/ubah/hapus variabel, impor dan ekspor .env,
 * dan Environment Assistant. Nilai rahasia disembunyikan dan hanya tampil saat pengguna menekan "Lihat".
 */
@Composable
fun EnvScreen(
    projectId: String,
    storage: ProjectStorage,
    onBack: () -> Unit,
) {
    val store = remember(storage) { EnvStore(storage, AndroidKeystoreCipher()) }
    val scope = rememberCoroutineScope()

    var projectName by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(EnvProfileKind.DEVELOPMENT) }
    var profiles by remember { mutableStateOf<Map<EnvProfileKind, EnvProfile>?>(null) }
    var references by remember { mutableStateOf<List<EnvReference>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(setOf<String>()) }
    var showEditor by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<EnvVar?>(null) }
    var deleting by remember { mutableStateOf<EnvVar?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var exportText by remember { mutableStateOf<String?>(null) }

    fun perform(success: String, block: () -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(block) }
            result
                .onSuccess {
                    message = success
                    error = null
                    reloadKey += 1
                }
                .onFailure {
                    error = it.message ?: "Operasi gagal."
                    message = null
                }
        }
    }

    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            perform("Variabel diimpor ke ${kind.label}.") {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("File .env tidak bisa dibuka.")
                require(bytes.size <= MAX_ENV_FILE_BYTES) { "File .env terlalu besar (maks 256 KB)." }
                store.importText(projectId, kind, bytes.toString(Charsets.UTF_8))
            }
        }
    }

    fun requestExport() {
        scope.launch {
            exportText = withContext(Dispatchers.IO) {
                runCatching { store.exportText(projectId, kind) }
                    .getOrElse { "Gagal mengekspor: ${it.message}" }
            }
        }
    }

    LaunchedEffect(projectId) {
        projectName = withContext(Dispatchers.IO) {
            runCatching { storage.get(projectId)?.name }.getOrNull()
        } ?: "Project tidak ditemukan"
    }

    LaunchedEffect(projectId, reloadKey) {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                store.load(projectId) to ProjectDetector().detect(storage.sourceDir(projectId)).envReferences
            }
        }
        result
            .onSuccess { (loaded, refs) ->
                profiles = loaded
                references = refs
                error = null
            }
            .onFailure { error = it.message ?: "Gagal membaca environment." }
    }

    val vars = profiles?.get(kind)?.vars.orEmpty()
    val checks: List<EnvCheck> = remember(profiles, kind, references) {
        profiles?.get(kind)?.let { EnvAssistant.check(references, it) }.orEmpty()
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Kembali") }
            Text(
                "Environment: $projectName",
                style = MaterialTheme.typography.titleLarge,
                color = WsColor.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "Nilai rahasia disimpan terenkripsi dengan Android Keystore. Variabel ber-prefix publik " +
                "(NEXT_PUBLIC_, VITE_, dan lainnya) tetap masuk bundle browser, jadi jangan isi rahasia di sana.",
            style = MaterialTheme.typography.bodySmall,
            color = WsColor.TextSecondary,
        )

        Text(
            "Profil aktif: ${kind.label}",
            style = MaterialTheme.typography.bodySmall,
            color = WsColor.Success,
            modifier = Modifier.padding(top = 4.dp),
        )

        Row(
            modifier = Modifier.padding(vertical = 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EnvProfileKind.entries.forEach { k ->
                if (k == kind) {
                    Button(onClick = { kind = k }) { Text(k.label) }
                } else {
                    OutlinedButton(onClick = { kind = k }) { Text(k.label) }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = {
                editTarget = null
                showEditor = true
            }) { Text("+ Variabel") }
            OutlinedButton(onClick = { showImport = true }) { Text("Impor .env") }
            OutlinedButton(onClick = { requestExport() }) { Text("Ekspor") }
        }

        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = WsColor.Success, modifier = Modifier.padding(top = 4.dp))
        }
        error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = WsColor.Error, modifier = Modifier.padding(top = 4.dp))
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (profiles == null && error == null) {
                CircularProgressIndicator(modifier = Modifier.padding(top = 16.dp))
            }
            if (profiles != null && vars.isEmpty()) {
                Text("Belum ada variabel di profil ${kind.label}.", color = WsColor.TextSecondary)
            }

            val renderVar: @Composable (EnvVar) -> Unit = { v ->
                val isRevealed = v.name in revealed
                WsPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(v.name, style = MaterialTheme.typography.titleSmall, color = WsColor.TextPrimary)
                        Text(
                            if (v.secret) "Rahasia" else "Biasa",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (v.secret) WsColor.Warning else WsColor.TextSecondary,
                        )
                        Text(
                            EnvMasking.display(v, revealed = isRevealed).ifEmpty { "(kosong)" },
                            color = WsColor.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (v.unreadable) {
                            Text(
                                "Tidak bisa dibuka: kunci Keystore sudah tidak cocok. Isi ulang nilainya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WsColor.Error,
                            )
                        }
                        Row {
                            if (v.secret) {
                                TextButton(onClick = {
                                    revealed = if (isRevealed) revealed - v.name else revealed + v.name
                                }) { Text(if (isRevealed) "Sembunyikan" else "Lihat") }
                            }
                            TextButton(onClick = {
                                editTarget = v
                                showEditor = true
                            }) { Text("Ubah") }
                            TextButton(onClick = { deleting = v }) { Text("Hapus", color = WsColor.Error) }
                        }
                    }
                }
            }

            val (secretVars, plainVars) = vars.partition { it.secret }
            plainVars.forEach { renderVar(it) }
            if (secretVars.isNotEmpty()) {
                SectionTitle("Secrets")
                secretVars.forEach { renderVar(it) }
            }

            if (checks.isNotEmpty()) {
                SectionTitle("Environment Assistant")
                checks.forEach { c ->
                    Text(
                        "${c.name}: ${if (c.configured) "terisi" else "BELUM TERISI"} · " +
                            "${if (c.sensitive) "rahasia" else "biasa"} · ${c.sources.joinToString()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (c.configured) WsColor.Success else WsColor.Warning,
                    )
                }
            }
        }
    }

    if (showEditor) {
        VarDialog(
            initial = editTarget,
            onSave = { v ->
                showEditor = false
                perform("Variabel disimpan.") { store.upsert(projectId, kind, v) }
            },
            onDismiss = { showEditor = false },
        )
    }

    if (showImport) {
        ImportDialog(
            onImport = { text ->
                showImport = false
                perform("Variabel diimpor ke ${kind.label}.") { store.importText(projectId, kind, text) }
            },
            onPickFile = {
                showImport = false
                filePicker.launch(arrayOf("*/*"))
            },
            onDismiss = { showImport = false },
        )
    }

    exportText?.let { text ->
        ExportDialog(text = text, onDismiss = { exportText = null })
    }

    deleting?.let { v ->
        ConfirmDialog(
            title = "Hapus ${v.name}?",
            message = "Variabel akan dihapus dari profil ${kind.label}.",
            confirmLabel = "Hapus",
            onConfirm = {
                deleting = null
                perform("Variabel dihapus.") { store.remove(projectId, kind, v.name) }
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun VarDialog(initial: EnvVar?, onSave: (EnvVar) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var value by remember { mutableStateOf(initial?.value.orEmpty()) }
    var secret by remember { mutableStateOf(initial?.secret ?: false) }
    val nameError = name.isNotEmpty() && !isValidEnvName(name)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Variabel baru" else "Ubah variabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    enabled = initial == null,
                    isError = nameError,
                    label = { Text("Nama") },
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    label = { Text("Nilai") },
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                )
                TextButton(onClick = { secret = !secret }) {
                    Text(if (secret) "Rahasia: ya" else "Rahasia: tidak")
                }
                if (nameError) {
                    Text("Nama hanya boleh huruf, angka, dan garis bawah.", color = WsColor.Error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && !nameError,
                onClick = { onSave(EnvVar(name.trim(), value, secret)) },
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun ImportDialog(onImport: (String) -> Unit, onPickFile: () -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Impor .env") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPickFile) { Text("Pilih file .env dari perangkat") }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 6,
                    label = { Text("Atau tempel isi file .env") },
                )
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onImport(text) }) { Text("Impor") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun ExportDialog(text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ekspor .env") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text.ifBlank { "(kosong)" },
                    color = WsColor.TextPrimary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Nilai rahasia tidak ikut diekspor. Isi secara manual.",
                    color = WsColor.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}
