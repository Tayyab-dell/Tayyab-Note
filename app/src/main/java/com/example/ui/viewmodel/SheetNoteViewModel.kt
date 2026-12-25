package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.NotebookEntity
import com.example.data.NotebookRepository
import com.example.data.NotebookWithStats
import com.example.data.SheetEntity
import com.example.data.SheetType
import com.example.data.WorkbookTemplate
import com.example.engine.SheetExportPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeFilter(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
    SHEETS("Sheets"),
    NOTES("Notes"),
}

data class HomeUiState(
    val query: String = "",
    val filter: HomeFilter = HomeFilter.ALL,
    val notebooks: List<NotebookWithStats> = emptyList(),
    val totalNotebooksCount: Int = 0,
    val isLoading: Boolean = true,
)

class SheetNoteViewModel(
    private val repository: NotebookRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _filter = MutableStateFlow(HomeFilter.ALL)

    val homeUiState: StateFlow<HomeUiState> = combine(
        repository.allNotebooksWithStats,
        _searchQuery,
        _filter,
    ) { all, query, filter ->
        val trimmed = query.trim()
        val filtered = all.filter { item ->
            val matchesQuery = trimmed.isEmpty() ||
                item.notebook.title.contains(trimmed, ignoreCase = true) ||
                item.notebook.description.contains(trimmed, ignoreCase = true)
            val matchesFilter = when (filter) {
                HomeFilter.ALL -> true
                HomeFilter.PINNED -> item.notebook.isPinned
                HomeFilter.SHEETS -> item.sheetCount > 0
                HomeFilter.NOTES -> item.noteCount > 0
            }
            matchesQuery && matchesFilter
        }
        HomeUiState(
            query = query,
            filter = filter,
            notebooks = filtered,
            totalNotebooksCount = all.size,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(),
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: HomeFilter) {
        _filter.value = filter
    }

    fun observeNotebook(notebookId: Long) = repository.observeNotebook(notebookId)
    fun observeSheets(notebookId: Long) = repository.observeSheetsForNotebook(notebookId)

    fun createNotebook(
        title: String,
        description: String = "",
        accentColorIndex: Int = 0,
        initialType: String = SheetType.SHEET,
        onCreated: (notebookId: Long, sheetId: Long?) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val (nbId, sheetId) = repository.createNotebook(
                title = title,
                description = description,
                accentColorIndex = accentColorIndex,
                createInitialSheet = true,
                initialType = initialType,
            )
            onCreated(nbId, sheetId)
        }
    }

    fun createFromTemplate(
        template: WorkbookTemplate,
        onCreated: (notebookId: Long, sheetId: Long) -> Unit,
    ) {
        viewModelScope.launch {
            val (nbId, sheetId) = repository.createFromTemplate(template)
            onCreated(nbId, sheetId)
        }
    }

    fun createSheetInNotebook(
        notebookId: Long,
        title: String,
        type: String,
        onCreated: (sheetId: Long) -> Unit,
    ) {
        viewModelScope.launch {
            val id = repository.createSheet(notebookId, title, type)
            onCreated(id)
        }
    }

    fun renameNotebook(notebookId: Long, title: String) {
        viewModelScope.launch { repository.renameNotebook(notebookId, title) }
    }

    fun togglePin(notebookId: Long) {
        viewModelScope.launch { repository.togglePin(notebookId) }
    }

    fun deleteNotebook(notebookId: Long) {
        viewModelScope.launch { repository.deleteNotebook(notebookId) }
    }

    fun renameSheet(sheetId: Long, title: String) {
        viewModelScope.launch { repository.renameSheet(sheetId, title) }
    }

    fun duplicateSheet(sheetId: Long) {
        viewModelScope.launch { repository.duplicateSheet(sheetId) }
    }

    fun deleteSheet(sheetId: Long) {
        viewModelScope.launch { repository.deleteSheet(sheetId) }
    }

    fun updateNoteContent(sheetId: Long, content: String) {
        viewModelScope.launch { repository.updateNoteContent(sheetId, content) }
    }

    suspend fun loadNotebookExportData(notebookId: Long): Triple<NotebookEntity?, List<SheetExportPayload>, String> {
        val nb = repository.getNotebook(notebookId)
        val sheets = repository.getSheetsForNotebook(notebookId)
        val payloads = sheets.map { sheet ->
            val cells = if (sheet.type == SheetType.SHEET) {
                repository.getCellsForSheet(sheet.id)
            } else emptyList()
            SheetExportPayload(sheet, cells)
        }
        val subtitle = "${sheets.count { it.type == SheetType.SHEET }} Sheets • ${sheets.count { it.type == SheetType.NOTE }} Notes"
        return Triple(nb, payloads, subtitle)
    }

    suspend fun loadSingleSheetExportData(sheetId: Long): Triple<NotebookEntity?, List<SheetExportPayload>, String> {
        val sheet = repository.getSheet(sheetId) ?: return Triple(null, emptyList(), "")
        val nb = repository.getNotebook(sheet.notebookId)
        val cells = if (sheet.type == SheetType.SHEET) repository.getCellsForSheet(sheetId) else emptyList()
        val subtitle = if (sheet.type == SheetType.SHEET) sheet.title else "${sheet.title} • Note"
        return Triple(nb, listOf(SheetExportPayload(sheet, cells)), subtitle)
    }

    class Factory(private val repository: NotebookRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SheetNoteViewModel(repository) as T
        }
    }
}
