package com.webstudio.ui

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.webstudio.WebStudioApp
import com.webstudio.importer.ImportResult
import com.webstudio.storage.ProjectMeta
import com.webstudio.storage.ProjectStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class ProjectsUiState(
    val projects: List<ProjectMeta> = emptyList(),
    val storageBytes: Long = 0L,
    val busy: Boolean = false,
    val message: String? = null,
    val messageIsError: Boolean = false,
)

/** Semua operasi project berjalan di Dispatchers.IO; hasilnya dilaporkan lewat [state]. */
class ProjectsViewModel(application: Application) : AndroidViewModel(application) {

    private val storage: ProjectStorage = (application as WebStudioApp).storage
    private val _state = MutableStateFlow(ProjectsUiState())
    val state: StateFlow<ProjectsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { storage.list() to storage.storageUsage() }
            }
            val current = _state.value
            _state.value = result.fold(
                onSuccess = { (projects, usage) ->
                    current.copy(projects = projects, storageBytes = usage)
                },
                onFailure = {
                    current.copy(message = it.message ?: "Gagal memuat project.", messageIsError = true)
                },
            )
        }
    }

    fun createProject(name: String) =
        perform("Project \"${name.trim()}\" dibuat.") { storage.create(name) }

    fun renameProject(meta: ProjectMeta, newName: String) =
        perform("Nama project diubah.") { storage.rename(meta.id, newName) }

    fun deleteProject(meta: ProjectMeta) =
        perform("Project \"${meta.name}\" dihapus.") { storage.delete(meta.id) }

    /**
     * Membuat project baru dari nama file, lalu mengekstrak ZIP ke dalamnya.
     * Jika impor gagal, project kosong yang sudah dibuat ikut dihapus.
     */
    fun importZip(uri: Uri) =
        perform("Impor ZIP selesai.") {
            val resolver = getApplication<Application>().contentResolver
            val fileName = resolver.displayName(uri) ?: "Impor ZIP"
            val meta = storage.create(projectNameFrom(fileName))
            val result = try {
                val input = resolver.openInputStream(uri) ?: throw IOException("Tidak bisa membuka file ZIP.")
                storage.importZip(meta.id, input, fileName)
            } catch (e: Exception) {
                ImportResult.Failure(e.message ?: "Impor gagal.")
            }
            if (result is ImportResult.Failure) {
                storage.delete(meta.id)
                throw IOException(result.message)
            }
        }

    private fun perform(successMessage: String, action: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val failure = withContext(Dispatchers.IO) { runCatching(action).exceptionOrNull() }
            _state.value = _state.value.copy(
                busy = false,
                message = failure?.message ?: successMessage,
                messageIsError = failure != null,
            )
            refresh()
        }
    }
}

private fun ContentResolver.displayName(uri: Uri): String? =
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
