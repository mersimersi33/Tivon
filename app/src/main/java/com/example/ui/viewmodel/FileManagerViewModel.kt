package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.IpTvApplication
import com.example.storage.StorageEntry
import com.example.storage.StorageManagerHelper
import com.example.storage.StorageUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

data class BreadcrumbNode(
    val label: String,
    val filePath: String? = null,
    val safDoc: DocumentFile? = null
)

data class FileManagerUiState(
    val hasAllFilesAccess: Boolean = false,
    val storageUnits: List<StorageUnit> = emptyList(),
    val activeUnit: StorageUnit? = null,
    val breadcrumbs: List<BreadcrumbNode> = emptyList(),
    val entries: List<StorageEntry> = emptyList(),
    val showHiddenFiles: Boolean = false,
    val isLoading: Boolean = false,
    val message: String? = null
)

class FileManagerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as IpTvApplication
    private val settingsDataStore = app.settingsDataStore

    private val _uiState = MutableStateFlow(FileManagerUiState())
    val uiState: StateFlow<FileManagerUiState> = _uiState.asStateFlow()

    private var safUris: Set<String> = emptySet()

    init {
        viewModelScope.launch {
            settingsDataStore.settingsFlow.collectLatest { s ->
                safUris = s.safTreeUris
                _uiState.value = _uiState.value.copy(showHiddenFiles = s.showHiddenFiles)
                refreshStorageUnits()
                reloadCurrentFolder()
            }
        }
    }

    fun refreshStorageUnits() {
        viewModelScope.launch(Dispatchers.IO) {
            val allAccess = StorageManagerHelper.hasAllFilesAccess()
            val units = StorageManagerHelper.discoverStorageUnits(app, safUris)
            _uiState.value = _uiState.value.copy(
                hasAllFilesAccess = allAccess,
                storageUnits = units
            )
        }
    }

    fun openStorageUnit(unit: StorageUnit) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isLoading = true, activeUnit = unit)
            if (unit.filePath != null) {
                val rootNode = BreadcrumbNode(label = unit.label, filePath = unit.filePath)
                val list = StorageManagerHelper.listFileEntries(unit.filePath, _uiState.value.showHiddenFiles)
                _uiState.value = _uiState.value.copy(
                    breadcrumbs = listOf(rootNode),
                    entries = list,
                    isLoading = false
                )
            } else if (unit.safTreeUri != null) {
                val uri = Uri.parse(unit.safTreeUri)
                val rootDoc = DocumentFile.fromTreeUri(app, uri)
                if (rootDoc != null) {
                    val rootNode = BreadcrumbNode(label = unit.label, safDoc = rootDoc)
                    val list = StorageManagerHelper.listSafChildrenFromDocument(rootDoc, _uiState.value.showHiddenFiles)
                    _uiState.value = _uiState.value.copy(
                        breadcrumbs = listOf(rootNode),
                        entries = list,
                        isLoading = false
                    )
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false, message = "Depolama birimi açılamadı.")
                }
            }
        }
    }

    fun openDirectory(entry: StorageEntry) {
        if (!entry.isDirectory) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val currentCrumbs = _uiState.value.breadcrumbs
            if (entry.filePath != null) {
                val nextNode = BreadcrumbNode(label = entry.name, filePath = entry.filePath)
                val list = StorageManagerHelper.listFileEntries(entry.filePath, _uiState.value.showHiddenFiles)
                _uiState.value = _uiState.value.copy(
                    breadcrumbs = currentCrumbs + nextNode,
                    entries = list,
                    isLoading = false
                )
            } else {
                val parentDoc = currentCrumbs.lastOrNull()?.safDoc
                val targetDoc = parentDoc?.findFile(entry.name)
                if (targetDoc != null && targetDoc.isDirectory) {
                    val nextNode = BreadcrumbNode(label = entry.name, safDoc = targetDoc)
                    val list = StorageManagerHelper.listSafChildrenFromDocument(targetDoc, _uiState.value.showHiddenFiles)
                    _uiState.value = _uiState.value.copy(
                        breadcrumbs = currentCrumbs + nextNode,
                        entries = list,
                        isLoading = false
                    )
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false, message = "Klasör açılamadı.")
                }
            }
        }
    }

    fun navigateToBreadcrumb(index: Int) {
        val crumbs = _uiState.value.breadcrumbs
        if (index < 0 || index >= crumbs.size) return
        val sliced = crumbs.take(index + 1)
        val target = sliced.last()
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val list = when {
                target.filePath != null -> StorageManagerHelper.listFileEntries(target.filePath, _uiState.value.showHiddenFiles)
                target.safDoc != null -> StorageManagerHelper.listSafChildrenFromDocument(target.safDoc, _uiState.value.showHiddenFiles)
                else -> emptyList()
            }
            _uiState.value = _uiState.value.copy(
                breadcrumbs = sliced,
                entries = list,
                isLoading = false
            )
        }
    }

    fun navigateBack(): Boolean {
        val crumbs = _uiState.value.breadcrumbs
        return when {
            crumbs.size > 1 -> {
                navigateToBreadcrumb(crumbs.size - 2)
                true
            }
            _uiState.value.activeUnit != null -> {
                _uiState.value = _uiState.value.copy(
                    activeUnit = null,
                    breadcrumbs = emptyList(),
                    entries = emptyList()
                )
                true
            }
            else -> false
        }
    }

    fun reloadCurrentFolder() {
        val target = _uiState.value.breadcrumbs.lastOrNull() ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val list = when {
                target.filePath != null -> StorageManagerHelper.listFileEntries(target.filePath, _uiState.value.showHiddenFiles)
                target.safDoc != null -> StorageManagerHelper.listSafChildrenFromDocument(target.safDoc, _uiState.value.showHiddenFiles)
                else -> emptyList()
            }
            _uiState.value = _uiState.value.copy(entries = list)
        }
    }

    fun toggleHiddenFiles() {
        viewModelScope.launch {
            settingsDataStore.setShowHiddenFiles(!_uiState.value.showHiddenFiles)
        }
    }

    fun registerSafTreeUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                app.contentResolver.takePersistableUriPermission(uri, flags)
            }.onFailure {
                runCatching {
                    app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            settingsDataStore.addSafTreeUri(uri.toString())
            _uiState.value = _uiState.value.copy(message = "Harici depolama erişimi kaydedildi.")
        }
    }

    fun removeSafUnit(unit: StorageUnit) {
        val uri = unit.safTreeUri ?: return
        viewModelScope.launch {
            settingsDataStore.removeSafTreeUri(uri)
            if (_uiState.value.activeUnit?.id == unit.id) {
                _uiState.value = _uiState.value.copy(activeUnit = null, breadcrumbs = emptyList(), entries = emptyList())
            }
        }
    }

    fun renameEntry(entry: StorageEntry, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = StorageManagerHelper.renameEntry(app, entry, newName)
            _uiState.value = _uiState.value.copy(
                message = if (ok) "Yeniden adlandırıldı." else "Yeniden adlandırma başarısız."
            )
            reloadCurrentFolder()
        }
    }

    fun deleteEntry(entry: StorageEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = StorageManagerHelper.deleteEntry(app, entry)
            _uiState.value = _uiState.value.copy(
                message = if (ok) "'${entry.name}' silindi." else "Silme işlemi başarısız."
            )
            reloadCurrentFolder()
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    fun getCurrentPathDisplay(): String {
        val last = _uiState.value.breadcrumbs.lastOrNull()
        return last?.filePath ?: last?.safDoc?.uri?.toString() ?: ""
    }
}
