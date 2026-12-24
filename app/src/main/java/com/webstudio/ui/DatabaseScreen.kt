package com.webstudio.ui

import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.webstudio.runtime.LogLevel
import com.webstudio.runtime.RuntimeRegistry
import com.webstudio.runtime.ServiceState
import com.webstudio.storage.DatabaseStore
import com.webstudio.storage.ProjectStorage
import com.webstudio.ui.theme.WsColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun open(file: File, create: Boolean = false): SQLiteDatabase {
    require(create || file.isFile) { "Database tidak ditemukan." }
    val flags = SQLiteDatabase.OPEN_READWRITE or (if (create) SQLiteDatabase.CREATE_IF_NECESSARY else 0)
    return SQLiteDatabase.openDatabase(file.path, null, flags)
}

/** Menguji koneksi dengan membuka file, memeriksa integritas, dan membaca daftar tabel. */
private fun testConnection(file: File): String = open(file).use { db ->
    val integrity = db.rawQuery("PRAGMA quick_check", null).use { c -> if (c.moveToFirst()) c.getString(0) else "?" }
    check(integrity == "ok") { "Pemeriksaan integritas gagal: $integrity" }
    val tables = db.rawQuery(
        "SELECT name FROM sqlite_master WHERE type='table' AND name NOT IN ('android_metadata','sqlite_sequence')",
        null,
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
    "Koneksi berhasil. ${file.length() / 1024} KB, tabel: ${tables.joinToString().ifEmpty { "belum ada" }}"
}

/** Memindahkan isi file WAL ke database utama sebelum disalin. */
private fun checkpoint(file: File) {
    open(file).use { db -> db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() } }
}

private fun requireStopped(projectId: String) {
    val busy = listOf(RuntimeRegistry.web(projectId), RuntimeRegistry.backend(projectId))
        .any { it.refresh() != ServiceState.STOPPED && it.state != ServiceState.FAILED }
    check(!busy) { "Hentikan frontend dan backend dulu." }
}

private data class Pending(val title: String, val message: String, val action: () -> Unit)

/** Database Manager (Fase 8): buat, uji, backup, pulihkan, dan hapus SQLite. */
@Composable
fun DatabaseScreen(projectId: String, storage: ProjectStorage, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val store = remember(projectId) { DatabaseStore(storage.projectDirectory(projectId)) }
    val logs = remember(projectId) { RuntimeRegistry.logsFor(projectId) }
    var names by remember { mutableStateOf<List<String>>(emptyList()) }
    var active by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pending?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    fun perform(block: () -> String) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(block) }
            failed = result.isFailure
            val text = result.getOrElse { it.message ?: "Operasi gagal." }
            message = text
            logs.add("db", if (failed) LogLevel.ERROR else LogLevel.INFO, text)
            reload += 1
        }
    }

    LaunchedEffect(projectId, reload) {
        val loaded = withContext(Dispatchers.IO) { store.list() to store.active() }
        names = loaded.first
        active = loaded.second
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Kembali") }
            Text("Database", style = MaterialTheme.typography.titleLarge, color = WsColor.TextPrimary)
        }
        Text(
            "Database aktif diteruskan ke backend lewat SQLITE_PATH saat dijalankan.",
            style = MaterialTheme.typography.bodySmall,
            color = WsColor.TextSecondary,
        )
        message?.let { Text(it, color = if (failed) WsColor.Error else WsColor.Success) }
        Button(onClick = { creating = true }) { Text("Buat database") }

        names.forEach { name ->
            WsPanel(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (name == active) "$name (aktif)" else name, color = WsColor.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { perform { testConnection(store.file(name)) } }) { Text("Uji") }
                        OutlinedButton(onClick = {
                            perform {
                                store.setActive(name)
                                "$name dijadikan aktif. Jalankan ulang backend."
                            }
                        }) { Text("Aktifkan") }
                        OutlinedButton(onClick = {
                            perform {
                                requireStopped(projectId)
                                checkpoint(store.file(name))
                                "Backup dibuat: ${store.backup(name).name}"
                            }
                        }) { Text("Backup") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            pending = Pending("Pulihkan $name?", "Isi database diganti dengan backup terbaru.") {
                                perform {
                                    requireStopped(projectId)
                                    val latest = store.backups(name).firstOrNull() ?: error("Belum ada backup.")
                                    store.restore(name, latest)
                                    "$name dipulihkan dari ${latest.name}"
                                }
                            }
                        }) { Text("Pulihkan") }
                        OutlinedButton(onClick = {
                            pending = Pending("Hapus $name?", "Database dihapus. Backup tetap disimpan.") {
                                perform {
                                    requireStopped(projectId)
                                    store.delete(name)
                                    "$name dihapus."
                                }
                            }
                        }) { Text("Hapus") }
                    }
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = "Database baru",
            initial = "app",
            confirmLabel = "Buat",
            label = "Nama database",
            onConfirm = { name ->
                creating = false
                perform {
                    val file = store.file(name)
                    check(!file.exists()) { "Database sudah ada." }
                    open(file, create = true).close()
                    if (store.active() == null) store.setActive(name)
                    "$name dibuat."
                }
            },
            onDismiss = { creating = false },
        )
    }
    pending?.let { p ->
        ConfirmDialog(
            title = p.title,
            message = p.message,
            confirmLabel = "Lanjutkan",
            onConfirm = {
                pending = null
                p.action()
            },
            onDismiss = { pending = null },
        )
    }
}
