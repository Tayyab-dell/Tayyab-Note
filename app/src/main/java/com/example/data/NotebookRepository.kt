package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class NotebookRepository(
    private val notebookDao: NotebookDao,
    private val sheetDao: SheetDao,
    private val cellDao: CellDao,
) {
    val allNotebooksWithStats: Flow<List<NotebookWithStats>> = combine(
        notebookDao.observeAll(),
        sheetDao.observeAll(),
    ) { notebooks, sheets ->
        val grouped = sheets.groupBy { it.notebookId }
        notebooks.map { nb ->
            val nbSheets = grouped[nb.id].orEmpty()
            NotebookWithStats(
                notebook = nb,
                sheetCount = nbSheets.count { it.type == SheetType.SHEET },
                noteCount = nbSheets.count { it.type == SheetType.NOTE },
            )
        }
    }

    fun observeNotebook(notebookId: Long): Flow<NotebookEntity?> =
        notebookDao.observeById(notebookId)

    fun observeSheetsForNotebook(notebookId: Long): Flow<List<SheetEntity>> =
        sheetDao.observeForNotebook(notebookId)

    fun observeSheet(sheetId: Long): Flow<SheetEntity?> =
        sheetDao.observeById(sheetId)

    fun observeCells(sheetId: Long): Flow<List<CellEntity>> =
        cellDao.observeForSheet(sheetId)

    suspend fun getNotebook(notebookId: Long): NotebookEntity? = notebookDao.getById(notebookId)
    suspend fun getSheet(sheetId: Long): SheetEntity? = sheetDao.getById(sheetId)
    suspend fun getSheetsForNotebook(notebookId: Long): List<SheetEntity> =
        sheetDao.getForNotebook(notebookId)
    suspend fun getCellsForSheet(sheetId: Long): List<CellEntity> = cellDao.getForSheet(sheetId)

    suspend fun createNotebook(
        title: String,
        description: String = "",
        accentColorIndex: Int = 0,
        createInitialSheet: Boolean = true,
        initialType: String = SheetType.SHEET,
    ): Pair<Long, Long?> {
        val now = System.currentTimeMillis()
        val notebookId = notebookDao.insert(
            NotebookEntity(
                title = title.trim().ifEmpty { "Untitled Notebook" },
                description = description.trim(),
                accentColorIndex = accentColorIndex,
                createdAt = now,
                updatedAt = now,
            )
        )
        val sheetId = if (createInitialSheet) {
            createSheet(
                notebookId = notebookId,
                title = if (initialType == SheetType.SHEET) "Sheet 1" else "Note 1",
                type = initialType,
            )
        } else null
        return notebookId to sheetId
    }

    suspend fun createFromTemplate(template: WorkbookTemplate): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val notebookId = notebookDao.insert(
            NotebookEntity(
                title = template.title,
                description = template.subtitle,
                accentColorIndex = template.accentIndex,
                createdAt = now,
                updatedAt = now,
            )
        )
        val sheetId = sheetDao.insert(
            SheetEntity(
                notebookId = notebookId,
                title = "Sheet 1",
                type = SheetType.SHEET,
                rowCount = 30,
                colCount = 10,
                sortOrder = 0,
                createdAt = now,
                updatedAt = now,
            )
        )
        cellDao.upsertAll(template.buildCells(sheetId))

        // Companion note page inside the same notebook
        sheetDao.insert(
            SheetEntity(
                notebookId = notebookId,
                title = "Notes",
                type = SheetType.NOTE,
                noteContent = template.defaultNoteText(),
                sortOrder = 1,
                createdAt = now,
                updatedAt = now,
            )
        )
        return notebookId to sheetId
    }

    suspend fun createSheet(
        notebookId: Long,
        title: String,
        type: String = SheetType.SHEET,
    ): Long {
        val nextOrder = sheetDao.maxSortOrder(notebookId) + 1
        val now = System.currentTimeMillis()
        val id = sheetDao.insert(
            SheetEntity(
                notebookId = notebookId,
                title = title.trim().ifEmpty {
                    if (type == SheetType.SHEET) "Sheet ${nextOrder + 1}" else "Note ${nextOrder + 1}"
                },
                type = type,
                rowCount = 30,
                colCount = 10,
                sortOrder = nextOrder,
                createdAt = now,
                updatedAt = now,
            )
        )
        notebookDao.touch(notebookId, now)
        return id
    }

    suspend fun renameNotebook(notebookId: Long, newTitle: String) {
        val existing = notebookDao.getById(notebookId) ?: return
        notebookDao.update(
            existing.copy(
                title = newTitle.trim().ifEmpty { existing.title },
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun togglePin(notebookId: Long) {
        val existing = notebookDao.getById(notebookId) ?: return
        notebookDao.setPinned(notebookId, !existing.isPinned)
    }

    suspend fun deleteNotebook(notebookId: Long) {
        notebookDao.deleteById(notebookId)
    }

    suspend fun renameSheet(sheetId: Long, newTitle: String) {
        val existing = sheetDao.getById(sheetId) ?: return
        val now = System.currentTimeMillis()
        sheetDao.rename(sheetId, newTitle.trim().ifEmpty { existing.title }, now)
        notebookDao.touch(existing.notebookId, now)
    }

    suspend fun duplicateSheet(sheetId: Long): Long? {
        val existing = sheetDao.getById(sheetId) ?: return null
        val now = System.currentTimeMillis()
        val nextOrder = sheetDao.maxSortOrder(existing.notebookId) + 1
        val newId = sheetDao.insert(
            existing.copy(
                id = 0,
                title = "${existing.title} Copy",
                sortOrder = nextOrder,
                createdAt = now,
                updatedAt = now,
            )
        )
        val cells = cellDao.getForSheet(sheetId)
        if (cells.isNotEmpty()) {
            cellDao.upsertAll(cells.map { it.copy(sheetId = newId) })
        }
        notebookDao.touch(existing.notebookId, now)
        return newId
    }

    suspend fun deleteSheet(sheetId: Long) {
        val existing = sheetDao.getById(sheetId) ?: return
        sheetDao.deleteById(sheetId)
        notebookDao.touch(existing.notebookId)
    }

    suspend fun updateNoteContent(sheetId: Long, content: String) {
        val existing = sheetDao.getById(sheetId) ?: return
        val now = System.currentTimeMillis()
        sheetDao.updateNoteContent(sheetId, content, now)
        notebookDao.touch(existing.notebookId, now)
    }

    suspend fun upsertCell(cell: CellEntity, notebookId: Long) {
        if (cell.rawValue.isEmpty() && !cell.isBold && cell.bgTint == 0 && cell.align == CellAlign.LEFT) {
            cellDao.deleteCell(cell.sheetId, cell.rowIndex, cell.colIndex)
        } else {
            cellDao.upsert(cell)
        }
        notebookDao.touch(notebookId)
    }

    suspend fun replaceSheetCells(sheetId: Long, cells: List<CellEntity>, notebookId: Long) {
        cellDao.replaceSheetCells(sheetId, cells)
        notebookDao.touch(notebookId)
    }

    suspend fun updateSheetDimensions(
        sheetId: Long,
        rowCount: Int,
        colCount: Int,
        notebookId: Long,
    ) {
        sheetDao.updateDimensions(sheetId, rowCount, colCount)
        notebookDao.touch(notebookId)
    }

    suspend fun updateColumnWidths(
        sheetId: Long,
        widths: Map<Int, Float>,
        notebookId: Long,
    ) {
        sheetDao.updateColumnWidths(sheetId, encodeColumnWidths(widths))
        notebookDao.touch(notebookId)
    }
}
