package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CellAlign
import com.example.data.CellCoord
import com.example.data.CellEntity
import com.example.data.NotebookRepository
import com.example.data.SheetEntity
import com.example.data.parseColumnWidths
import com.example.engine.FormulaEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ColumnQuickStats(
    val count: Int,
    val sum: String,
    val avg: String,
)

data class SheetEditorUiState(
    val sheet: SheetEntity? = null,
    val notebookTitle: String = "",
    val siblingSheets: List<SheetEntity> = emptyList(),
    val cells: Map<CellCoord, CellEntity> = emptyMap(),
    val evaluated: Map<CellCoord, FormulaEngine.EvalValue> = emptyMap(),
    val columnWidths: Map<Int, Float> = emptyMap(),
    val selectedCell: CellCoord = CellCoord(0, 0),
    val selectedRowHeader: Int? = null,
    val selectedColHeader: Int? = null,
    val formulaBarText: String = "",
    val isEditing: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val columnStats: ColumnQuickStats? = null,
    val statusMessage: String? = null,
    val isLoading: Boolean = true,
)

class SheetEditorViewModel(
    private val sheetId: Long,
    private val repository: NotebookRepository,
) : ViewModel() {

    private data class Snapshot(
        val cells: List<CellEntity>,
        val rowCount: Int,
        val colCount: Int,
    )

    private val _uiState = MutableStateFlow(SheetEditorUiState())
    val uiState: StateFlow<SheetEditorUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<Snapshot>()
    private val redoStack = ArrayDeque<Snapshot>()
    private var lastLoadedSheetId: Long = -1L

    init {
        viewModelScope.launch {
            val initialSheet = repository.getSheet(sheetId)
            val nbId = initialSheet?.notebookId ?: return@launch
            combine(
                repository.observeSheet(sheetId),
                repository.observeCells(sheetId),
                repository.observeNotebook(nbId),
                repository.observeSheetsForNotebook(nbId),
            ) { sheet, cellList, notebook, siblings ->
                Triple(sheet, cellList, Pair(notebook?.title ?: "", siblings))
            }.collect { (sheet, cellList, meta) ->
                if (sheet == null) return@collect
                val cellMap = cellList.associateBy { CellCoord(it.rowIndex, it.colIndex) }
                val rawMap = cellMap.mapValues { it.value.rawValue }
                val evalMap = FormulaEngine.evaluateAll(rawMap)
                val widths = parseColumnWidths(sheet.columnWidthsRaw)

                _uiState.update { prev ->
                    val isFirstLoad = lastLoadedSheetId != sheet.id
                    lastLoadedSheetId = sheet.id
                    val sel = prev.selectedCell.copy(
                        row = prev.selectedCell.row.coerceIn(0, (sheet.rowCount - 1).coerceAtLeast(0)),
                        col = prev.selectedCell.col.coerceIn(0, (sheet.colCount - 1).coerceAtLeast(0)),
                    )
                    val activeRaw = cellMap[sel]?.rawValue ?: ""
                    val stats = computeColumnStats(sel.col, sheet.rowCount, cellMap, evalMap)
                    prev.copy(
                        sheet = sheet,
                        notebookTitle = meta.first,
                        siblingSheets = meta.second,
                        cells = cellMap,
                        evaluated = evalMap,
                        columnWidths = widths,
                        selectedCell = sel,
                        formulaBarText = if (prev.isEditing && !isFirstLoad) prev.formulaBarText else activeRaw,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        columnStats = stats,
                        isLoading = false,
                    )
                }
            }
        }
    }

    private fun computeColumnStats(
        col: Int,
        rowCount: Int,
        cellMap: Map<CellCoord, CellEntity>,
        evalMap: Map<CellCoord, FormulaEngine.EvalValue>,
    ): ColumnQuickStats? {
        val nums = mutableListOf<Double>()
        for (r in 0 until rowCount) {
            val coord = CellCoord(r, col)
            val entity = cellMap[coord] ?: continue
            if (entity.rawValue.isBlank()) continue
            val eval = evalMap[coord]
            val n = FormulaEngine.numericValueOrNull(entity.rawValue, eval)
            if (n != null) nums.add(n)
        }
        if (nums.size < 2) return null
        return ColumnQuickStats(
            count = nums.size,
            sum = FormulaEngine.formatNumber(nums.sum()),
            avg = FormulaEngine.formatNumber(nums.average()),
        )
    }

    private fun pushUndoSnapshot() {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        undoStack.addLast(
            Snapshot(
                cells = state.cells.values.toList(),
                rowCount = sheet.rowCount,
                colCount = sheet.colCount,
            )
        )
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
    }

    fun selectCell(coord: CellCoord, beginEditing: Boolean = false) {
        val prev = _uiState.value
        // Commit previous editing cell if switching cells
        if (prev.isEditing && prev.selectedCell != coord) {
            commitFormulaBarEdit(moveDown = false)
        }
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val safeCoord = CellCoord(
            coord.row.coerceIn(0, sheet.rowCount - 1),
            coord.col.coerceIn(0, sheet.colCount - 1),
        )
        val raw = state.cells[safeCoord]?.rawValue ?: ""
        val stats = computeColumnStats(safeCoord.col, sheet.rowCount, state.cells, state.evaluated)
        _uiState.update {
            it.copy(
                selectedCell = safeCoord,
                selectedRowHeader = null,
                selectedColHeader = null,
                formulaBarText = raw,
                isEditing = beginEditing,
                columnStats = stats,
            )
        }
    }

    fun selectRowHeader(row: Int) {
        _uiState.update {
            val toggleOff = it.selectedRowHeader == row
            it.copy(
                selectedRowHeader = if (toggleOff) null else row,
                selectedColHeader = null,
                selectedCell = CellCoord(row, it.selectedCell.col),
                formulaBarText = it.cells[CellCoord(row, it.selectedCell.col)]?.rawValue ?: "",
                isEditing = false,
            )
        }
    }

    fun selectColHeader(col: Int) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val stats = computeColumnStats(col, sheet.rowCount, state.cells, state.evaluated)
        _uiState.update {
            val toggleOff = it.selectedColHeader == col
            it.copy(
                selectedColHeader = if (toggleOff) null else col,
                selectedRowHeader = null,
                selectedCell = CellCoord(it.selectedCell.row, col),
                formulaBarText = it.cells[CellCoord(it.selectedCell.row, col)]?.rawValue ?: "",
                isEditing = false,
                columnStats = stats,
            )
        }
    }

    fun clearHeaderSelection() {
        _uiState.update { it.copy(selectedRowHeader = null, selectedColHeader = null) }
    }

    fun updateFormulaBarText(newText: String) {
        _uiState.update { it.copy(formulaBarText = newText, isEditing = true) }
    }

    fun startEditing() {
        _uiState.update { it.copy(isEditing = true) }
    }

    fun cancelEditing() {
        val state = _uiState.value
        val raw = state.cells[state.selectedCell]?.rawValue ?: ""
        _uiState.update { it.copy(formulaBarText = raw, isEditing = false) }
    }

    fun commitFormulaBarEdit(moveDown: Boolean = false) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val coord = state.selectedCell
        val newValue = state.formulaBarText
        val existing = state.cells[coord]
        val oldRaw = existing?.rawValue ?: ""

        if (newValue != oldRaw) {
            pushUndoSnapshot()
            val updated = (existing ?: CellEntity(sheet.id, coord.row, coord.col))
                .copy(rawValue = newValue)
            viewModelScope.launch {
                repository.upsertCell(updated, sheet.notebookId)
            }
        }

        val nextRow = if (moveDown) (coord.row + 1).coerceAtMost(sheet.rowCount - 1) else coord.row
        val nextCoord = CellCoord(nextRow, coord.col)
        val nextRaw = if (nextCoord == coord) newValue else (state.cells[nextCoord]?.rawValue ?: "")
        _uiState.update {
            it.copy(
                isEditing = false,
                selectedCell = nextCoord,
                formulaBarText = nextRaw,
            )
        }
    }

    fun insertFormulaSnippet(formulaText: String) {
        _uiState.update { it.copy(formulaBarText = formulaText, isEditing = true) }
    }

    fun suggestAutoSumFormula(): String {
        val state = _uiState.value
        val coord = state.selectedCell
        val colLetter = CellCoord.colToLetter(coord.col)
        if (coord.row == 0) return "=SUM(${colLetter}2:${colLetter}10)"
        var topRow = coord.row - 1
        while (topRow >= 0) {
            val cell = state.cells[CellCoord(topRow, coord.col)]
            val eval = state.evaluated[CellCoord(topRow, coord.col)]
            val isNum = cell != null && FormulaEngine.numericValueOrNull(cell.rawValue, eval) != null
            if (!isNum) break
            topRow--
        }
        val startRow = (topRow + 1).coerceAtLeast(0)
        val endRow = coord.row - 1
        return if (startRow <= endRow) {
            "=SUM($colLetter${startRow + 1}:$colLetter${endRow + 1})"
        } else {
            "=SUM(${colLetter}1:$colLetter${coord.row})"
        }
    }

    fun applyAutoSumToSelectedOrColumnBottom(col: Int? = null) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val targetCol = col ?: state.selectedCell.col
        if (col != null) {
            // Find last filled cell in column and place SUM below it
            val lastFilled = (0 until sheet.rowCount)
                .filter { !state.cells[CellCoord(it, targetCol)]?.rawValue.isNullOrBlank() }
                .maxOrNull() ?: -1
            val targetRow = (lastFilled + 1).coerceAtMost(sheet.rowCount - 1)
            val startRow = if (lastFilled >= 0) {
                var r = lastFilled
                while (r >= 0) {
                    val c = state.cells[CellCoord(r, targetCol)]
                    val e = state.evaluated[CellCoord(r, targetCol)]
                    if (c != null && FormulaEngine.numericValueOrNull(c.rawValue, e) != null) r-- else break
                }
                (r + 1).coerceAtLeast(0)
            } else 0
            val letter = CellCoord.colToLetter(targetCol)
            val formula = if (startRow <= lastFilled) {
                "=SUM($letter${startRow + 1}:$letter${lastFilled + 1})"
            } else "=SUM(${letter}1:${letter}5)"

            pushUndoSnapshot()
            val updated = (state.cells[CellCoord(targetRow, targetCol)]
                ?: CellEntity(sheet.id, targetRow, targetCol))
                .copy(rawValue = formula, isBold = true, align = CellAlign.RIGHT, bgTint = 1)
            viewModelScope.launch {
                repository.upsertCell(updated, sheet.notebookId)
            }
            _uiState.update {
                it.copy(
                    selectedCell = CellCoord(targetRow, targetCol),
                    selectedColHeader = null,
                    formulaBarText = formula,
                    isEditing = false,
                    statusMessage = "Inserted $formula in ${letter}${targetRow + 1}",
                )
            }
        } else {
            val formula = suggestAutoSumFormula()
            pushUndoSnapshot()
            val coord = state.selectedCell
            val updated = (state.cells[coord] ?: CellEntity(sheet.id, coord.row, coord.col))
                .copy(rawValue = formula, isBold = true, align = CellAlign.RIGHT)
            viewModelScope.launch {
                repository.upsertCell(updated, sheet.notebookId)
            }
            _uiState.update {
                it.copy(
                    formulaBarText = formula,
                    isEditing = false,
                    statusMessage = "Inserted $formula",
                )
            }
        }
    }

    fun toggleBold() {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val coord = state.selectedCell
        pushUndoSnapshot()
        val existing = state.cells[coord] ?: CellEntity(sheet.id, coord.row, coord.col)
        viewModelScope.launch {
            repository.upsertCell(existing.copy(isBold = !existing.isBold), sheet.notebookId)
        }
    }

    fun cycleAlignment() {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val coord = state.selectedCell
        pushUndoSnapshot()
        val existing = state.cells[coord] ?: CellEntity(sheet.id, coord.row, coord.col)
        val next = (existing.align + 1) % 3
        viewModelScope.launch {
            repository.upsertCell(existing.copy(align = next), sheet.notebookId)
        }
    }

    fun setCellFillTint(tintIndex: Int) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val coord = state.selectedCell
        pushUndoSnapshot()
        val existing = state.cells[coord] ?: CellEntity(sheet.id, coord.row, coord.col)
        viewModelScope.launch {
            repository.upsertCell(existing.copy(bgTint = tintIndex), sheet.notebookId)
        }
    }

    fun clearSelectedCell() {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val coord = state.selectedCell
        if (state.cells[coord] == null && state.formulaBarText.isEmpty()) return
        pushUndoSnapshot()
        viewModelScope.launch {
            repository.upsertCell(CellEntity(sheet.id, coord.row, coord.col, rawValue = ""), sheet.notebookId)
        }
        _uiState.update { it.copy(formulaBarText = "", isEditing = false) }
    }

    fun undo() {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val snapshot = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(Snapshot(state.cells.values.toList(), sheet.rowCount, sheet.colCount))
        viewModelScope.launch {
            repository.updateSheetDimensions(sheet.id, snapshot.rowCount, snapshot.colCount, sheet.notebookId)
            repository.replaceSheetCells(sheet.id, snapshot.cells, sheet.notebookId)
        }
        _uiState.update {
            it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty(), isEditing = false)
        }
    }

    fun redo() {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val snapshot = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(Snapshot(state.cells.values.toList(), sheet.rowCount, sheet.colCount))
        viewModelScope.launch {
            repository.updateSheetDimensions(sheet.id, snapshot.rowCount, snapshot.colCount, sheet.notebookId)
            repository.replaceSheetCells(sheet.id, snapshot.cells, sheet.notebookId)
        }
        _uiState.update {
            it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty(), isEditing = false)
        }
    }

    fun addRows(count: Int = 5) {
        val sheet = _uiState.value.sheet ?: return
        val newCount = (sheet.rowCount + count).coerceAtMost(200)
        viewModelScope.launch {
            repository.updateSheetDimensions(sheet.id, newCount, sheet.colCount, sheet.notebookId)
        }
    }

    fun addColumns(count: Int = 2) {
        val sheet = _uiState.value.sheet ?: return
        val newCount = (sheet.colCount + count).coerceAtMost(52)
        viewModelScope.launch {
            repository.updateSheetDimensions(sheet.id, sheet.rowCount, newCount, sheet.notebookId)
        }
    }

    fun adjustColumnWidth(col: Int, deltaDp: Float) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        val updated = state.columnWidths.toMutableMap()
        val cur = updated[col] ?: 110f
        updated[col] = (cur + deltaDp).coerceIn(68f, 260f)
        viewModelScope.launch {
            repository.updateColumnWidths(sheet.id, updated, sheet.notebookId)
        }
    }

    fun insertRowAt(rowIndex: Int) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        pushUndoSnapshot()
        val shifted = state.cells.values.map { cell ->
            if (cell.rowIndex >= rowIndex) cell.copy(rowIndex = cell.rowIndex + 1) else cell
        }
        viewModelScope.launch {
            repository.updateSheetDimensions(sheet.id, (sheet.rowCount + 1).coerceAtMost(200), sheet.colCount, sheet.notebookId)
            repository.replaceSheetCells(sheet.id, shifted, sheet.notebookId)
        }
        _uiState.update { it.copy(selectedRowHeader = null, statusMessage = "Inserted row ${rowIndex + 1}") }
    }

    fun duplicateRow(rowIndex: Int) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        pushUndoSnapshot()
        val shifted = state.cells.values.map { cell ->
            if (cell.rowIndex > rowIndex) cell.copy(rowIndex = cell.rowIndex + 1) else cell
        }
        val copyRow = state.cells.values.filter { it.rowIndex == rowIndex }.map {
            it.copy(rowIndex = rowIndex + 1)
        }
        viewModelScope.launch {
            repository.updateSheetDimensions(sheet.id, (sheet.rowCount + 1).coerceAtMost(200), sheet.colCount, sheet.notebookId)
            repository.replaceSheetCells(sheet.id, shifted + copyRow, sheet.notebookId)
        }
        _uiState.update { it.copy(selectedRowHeader = null, statusMessage = "Duplicated row ${rowIndex + 1}") }
    }

    fun deleteRow(rowIndex: Int) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        if (sheet.rowCount <= 1) return
        pushUndoSnapshot()
        val updated = state.cells.values
            .filter { it.rowIndex != rowIndex }
            .map { if (it.rowIndex > rowIndex) it.copy(rowIndex = it.rowIndex - 1) else it }
        viewModelScope.launch {
            repository.replaceSheetCells(sheet.id, updated, sheet.notebookId)
            repository.updateSheetDimensions(sheet.id, (sheet.rowCount - 1).coerceAtLeast(1), sheet.colCount, sheet.notebookId)
        }
        _uiState.update { it.copy(selectedRowHeader = null, statusMessage = "Deleted row ${rowIndex + 1}") }
    }

    fun clearRow(rowIndex: Int) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        pushUndoSnapshot()
        val remaining = state.cells.values.filter { it.rowIndex != rowIndex }
        viewModelScope.launch {
            repository.replaceSheetCells(sheet.id, remaining, sheet.notebookId)
        }
        _uiState.update { it.copy(selectedRowHeader = null, statusMessage = "Cleared row ${rowIndex + 1}") }
    }

    fun insertColumnAt(colIndex: Int) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        pushUndoSnapshot()
        val shifted = state.cells.values.map { cell ->
            if (cell.colIndex >= colIndex) cell.copy(colIndex = cell.colIndex + 1) else cell
        }
        viewModelScope.launch {
            repository.updateSheetDimensions(sheet.id, sheet.rowCount, (sheet.colCount + 1).coerceAtMost(52), sheet.notebookId)
            repository.replaceSheetCells(sheet.id, shifted, sheet.notebookId)
        }
        _uiState.update {
            it.copy(
                selectedColHeader = null,
                statusMessage = "Inserted column ${CellCoord.colToLetter(colIndex)}"
            )
        }
    }

    fun deleteColumn(colIndex: Int) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        if (sheet.colCount <= 1) return
        pushUndoSnapshot()
        val updated = state.cells.values
            .filter { it.colIndex != colIndex }
            .map { if (it.colIndex > colIndex) it.copy(colIndex = it.colIndex - 1) else it }
        viewModelScope.launch {
            repository.replaceSheetCells(sheet.id, updated, sheet.notebookId)
            repository.updateSheetDimensions(sheet.id, sheet.rowCount, (sheet.colCount - 1).coerceAtLeast(1), sheet.notebookId)
        }
        _uiState.update {
            it.copy(
                selectedColHeader = null,
                statusMessage = "Deleted column ${CellCoord.colToLetter(colIndex)}"
            )
        }
    }

    fun sortColumn(colIndex: Int, ascending: Boolean) {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        // Keep row 0 if it looks like a header (all non-numeric text)
        val row0Cells = state.cells.values.filter { it.rowIndex == 0 }
        val hasHeaderRow = row0Cells.isNotEmpty() && row0Cells.none {
            FormulaEngine.parsePlainNumber(it.rawValue) != null || FormulaEngine.isFormula(it.rawValue)
        }
        val startRow = if (hasHeaderRow) 1 else 0
        val maxDataRow = state.cells.values
            .filter { it.rowIndex >= startRow && it.rawValue.isNotBlank() }
            .maxOfOrNull { it.rowIndex } ?: return
        if (maxDataRow <= startRow) return

        pushUndoSnapshot()
        val headerCells = state.cells.values.filter { it.rowIndex < startRow }
        val rowsToSort = (startRow..maxDataRow).map { r ->
            val rowCells = state.cells.values.filter { it.rowIndex == r }
            val sortVal = state.evaluated[CellCoord(r, colIndex)]?.toDisplayString() ?: ""
            val numVal = sortVal.replace(",", "").toDoubleOrNull()
            Triple(r, sortVal, Pair(numVal, rowCells))
        }
        val sorted = rowsToSort.sortedWith { a, b ->
            val na = a.third.first
            val nb = b.third.first
            val cmp = when {
                na != null && nb != null -> na.compareTo(nb)
                na != null -> -1
                nb != null -> 1
                else -> a.second.compareTo(b.second, ignoreCase = true)
            }
            if (ascending) cmp else -cmp
        }
        val newDataCells = mutableListOf<CellEntity>()
        sorted.forEachIndexed { idx, entry ->
            val newRow = startRow + idx
            entry.third.second.forEach { cell ->
                newDataCells.add(cell.copy(rowIndex = newRow))
            }
        }
        val untouched = state.cells.values.filter { it.rowIndex > maxDataRow }
        viewModelScope.launch {
            repository.replaceSheetCells(sheet.id, headerCells + newDataCells + untouched, sheet.notebookId)
        }
        _uiState.update {
            it.copy(
                selectedColHeader = null,
                statusMessage = "Sorted ${CellCoord.colToLetter(colIndex)} ${if (ascending) "A→Z" else "Z→A"}",
            )
        }
    }

    fun clearSheet() {
        val state = _uiState.value
        val sheet = state.sheet ?: return
        pushUndoSnapshot()
        viewModelScope.launch {
            repository.replaceSheetCells(sheet.id, emptyList(), sheet.notebookId)
        }
        _uiState.update { it.copy(formulaBarText = "", isEditing = false, statusMessage = "Sheet cleared") }
    }

    fun renameSheet(newTitle: String) {
        val sheet = _uiState.value.sheet ?: return
        viewModelScope.launch { repository.renameSheet(sheet.id, newTitle) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val sheetId: Long,
        private val repository: NotebookRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SheetEditorViewModel(sheetId, repository) as T
        }
    }
}
