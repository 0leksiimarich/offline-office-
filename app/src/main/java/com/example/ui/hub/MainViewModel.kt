package com.example.ui.hub

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.OfficeDocumentEntity
import com.example.data.model.DocumentType
import com.example.data.model.OfficeFont
import com.example.data.settings.OfficeSettings
import com.example.data.settings.SettingsRepository
import com.example.data.storage.ExportFormat
import com.example.data.storage.OfficeRepository
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FileSortOrder(val labelUk: String) {
    DATE_DESC("Спочатку нові"),
    NAME_ASC("За назвою (А-Я)")
}

class MainViewModel(
    private val repository: OfficeRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<OfficeSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OfficeSettings())

    val recentDocuments: StateFlow<List<OfficeDocumentEntity>> = repository.recentDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTypeFilter = MutableStateFlow<DocumentType?>(null)
    val selectedTypeFilter: StateFlow<DocumentType?> = _selectedTypeFilter.asStateFlow()

    private val _sortOrder = MutableStateFlow(FileSortOrder.DATE_DESC)
    val sortOrder: StateFlow<FileSortOrder> = _sortOrder.asStateFlow()

    val filteredFiles: StateFlow<List<OfficeDocumentEntity>> = combine(
        repository.allDocuments,
        _selectedTypeFilter,
        _sortOrder
    ) { docs, typeFilter, sort ->
        val filtered = if (typeFilter == null) docs else docs.filter { it.type == typeFilter }
        when (sort) {
            FileSortOrder.DATE_DESC -> filtered.sortedWith(
                compareByDescending<OfficeDocumentEntity> { it.isPinned }.thenByDescending { it.updatedAt }
            )
            FileSortOrder.NAME_ASC -> filtered.sortedWith(
                compareByDescending<OfficeDocumentEntity> { it.isPinned }.thenBy { it.title.lowercase() }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchTypeFilter = MutableStateFlow<DocumentType?>(null)
    val searchTypeFilter: StateFlow<DocumentType?> = _searchTypeFilter.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchResults: StateFlow<List<OfficeDocumentEntity>> = combine(
        _searchQuery.flatMapLatest { q ->
            if (q.isBlank()) repository.allDocuments else repository.searchDocuments(q.trim())
        },
        _searchTypeFilter
    ) { docs, type ->
        if (type == null) docs else docs.filter { it.type == type }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun setTypeFilter(type: DocumentType?) {
        _selectedTypeFilter.value = type
    }

    fun setSortOrder(order: FileSortOrder) {
        _sortOrder.value = order
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchTypeFilter(type: DocumentType?) {
        _searchTypeFilter.value = type
    }

    fun createNewDocument(type: DocumentType, title: String, onCreated: (String, DocumentType) -> Unit) {
        viewModelScope.launch {
            val cleanTitle = title.trim().ifEmpty {
                when (type) {
                    DocumentType.WRITER -> "Новий документ"
                    DocumentType.SHEETS -> "Нова таблиця"
                    DocumentType.SLIDES -> "Нова презентація"
                }
            }
            val currentSettings = settings.value
            val id = when (type) {
                DocumentType.WRITER -> repository.createWriterDocument(
                    title = cleanTitle,
                    defaultFont = currentSettings.defaultFont,
                    showPageNumbers = currentSettings.showPageNumbersByDefault
                )
                DocumentType.SHEETS -> repository.createSheetsDocument(cleanTitle)
                DocumentType.SLIDES -> repository.createSlidesDocument(cleanTitle)
            }
            onCreated(id, type)
        }
    }

    fun renameDocument(id: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameDocument(id, newTitle)
            _statusMessage.value = "Файл перейменовано"
        }
    }

    fun duplicateDocument(id: String) {
        viewModelScope.launch {
            val copyId = repository.duplicateDocument(id)
            _statusMessage.value = if (copyId != null) "Копію створено" else "Не вдалося скопіювати файл"
        }
    }

    fun togglePin(id: String) {
        viewModelScope.launch { repository.togglePin(id) }
    }

    fun deleteDocument(id: String) {
        viewModelScope.launch {
            repository.deleteDocument(id)
            _statusMessage.value = "Файл видалено"
        }
    }

    fun importExternalFile(uri: Uri, onImported: (String, DocumentType) -> Unit) {
        viewModelScope.launch {
            val res = repository.importExternalUri(uri)
            res.onSuccess { (id, type) ->
                _statusMessage.value = "Файл успішно імпортовано"
                onImported(id, type)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Помилка імпорту файлу"
            }
        }
    }

    fun exportDocument(id: String, format: ExportFormat, destUri: Uri) {
        viewModelScope.launch {
            val ok = repository.exportDocumentToUri(id, format, destUri)
            _statusMessage.value = if (ok) {
                "Експортовано у формат ${format.extension.uppercase()}"
            } else {
                "Помилка експорту файлу"
            }
        }
    }

    fun exportBackup(destUri: Uri) {
        viewModelScope.launch {
            val ok = repository.exportFullBackup(destUri)
            _statusMessage.value = if (ok) {
                "Резервну копію збережено на пристрій"
            } else {
                "Не вдалося створити резервну копію"
            }
        }
    }

    fun restoreBackup(srcUri: Uri) {
        viewModelScope.launch {
            repository.restoreFullBackup(srcUri)
                .onSuccess { count ->
                    _statusMessage.value = "Відновлено документів: $count"
                }
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "Помилка відновлення копії"
                }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun toggleQuickTheme() {
        val next = when (settings.value.themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
        }
        setThemeMode(next)
    }

    fun setAutoSaveEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoSaveEnabled(enabled) }
    }

    fun setAutoSaveInterval(seconds: Int) {
        viewModelScope.launch { settingsRepository.setAutoSaveIntervalSec(seconds) }
    }

    fun setDefaultFont(font: OfficeFont) {
        viewModelScope.launch { settingsRepository.setDefaultFont(font) }
    }

    fun setShowPageNumbersByDefault(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowPageNumbersByDefault(show) }
    }

    class Factory(
        private val repository: OfficeRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, settingsRepository) as T
        }
    }
}
