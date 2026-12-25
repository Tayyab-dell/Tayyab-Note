package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotebookDao {
    @Query("SELECT * FROM notebooks ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NotebookEntity>>

    @Query("SELECT * FROM notebooks WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<NotebookEntity?>

    @Query("SELECT * FROM notebooks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NotebookEntity?

    @Insert
    suspend fun insert(notebook: NotebookEntity): Long

    @Update
    suspend fun update(notebook: NotebookEntity)

    @Query("UPDATE notebooks SET updatedAt = :timestamp WHERE id = :id")
    suspend fun touch(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE notebooks SET isPinned = :pinned, updatedAt = :timestamp WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM notebooks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SheetDao {
    @Query("SELECT * FROM sheets ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<SheetEntity>>

    @Query("SELECT * FROM sheets WHERE notebookId = :notebookId ORDER BY sortOrder ASC, id ASC")
    fun observeForNotebook(notebookId: Long): Flow<List<SheetEntity>>

    @Query("SELECT * FROM sheets WHERE notebookId = :notebookId ORDER BY sortOrder ASC, id ASC")
    suspend fun getForNotebook(notebookId: Long): List<SheetEntity>

    @Query("SELECT * FROM sheets WHERE id = :sheetId LIMIT 1")
    fun observeById(sheetId: Long): Flow<SheetEntity?>

    @Query("SELECT * FROM sheets WHERE id = :sheetId LIMIT 1")
    suspend fun getById(sheetId: Long): SheetEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM sheets WHERE notebookId = :notebookId")
    suspend fun maxSortOrder(notebookId: Long): Int

    @Insert
    suspend fun insert(sheet: SheetEntity): Long

    @Update
    suspend fun update(sheet: SheetEntity)

    @Query("UPDATE sheets SET title = :title, updatedAt = :timestamp WHERE id = :sheetId")
    suspend fun rename(sheetId: Long, title: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE sheets SET noteContent = :content, updatedAt = :timestamp WHERE id = :sheetId")
    suspend fun updateNoteContent(
        sheetId: Long,
        content: String,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query("UPDATE sheets SET rowCount = :rowCount, colCount = :colCount, updatedAt = :timestamp WHERE id = :sheetId")
    suspend fun updateDimensions(
        sheetId: Long,
        rowCount: Int,
        colCount: Int,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query("UPDATE sheets SET columnWidthsRaw = :widthsRaw, updatedAt = :timestamp WHERE id = :sheetId")
    suspend fun updateColumnWidths(
        sheetId: Long,
        widthsRaw: String,
        timestamp: Long = System.currentTimeMillis()
    )

    @Delete
    suspend fun delete(sheet: SheetEntity)

    @Query("DELETE FROM sheets WHERE id = :sheetId")
    suspend fun deleteById(sheetId: Long)
}

@Dao
interface CellDao {
    @Query("SELECT * FROM cells WHERE sheetId = :sheetId")
    fun observeForSheet(sheetId: Long): Flow<List<CellEntity>>

    @Query("SELECT * FROM cells WHERE sheetId = :sheetId")
    suspend fun getForSheet(sheetId: Long): List<CellEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cell: CellEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(cells: List<CellEntity>)

    @Query("DELETE FROM cells WHERE sheetId = :sheetId AND rowIndex = :row AND colIndex = :col")
    suspend fun deleteCell(sheetId: Long, row: Int, col: Int)

    @Query("DELETE FROM cells WHERE sheetId = :sheetId")
    suspend fun deleteAllForSheet(sheetId: Long)

    @Transaction
    suspend fun replaceSheetCells(sheetId: Long, cells: List<CellEntity>) {
        deleteAllForSheet(sheetId)
        val nonEmpty = cells.filter { it.rawValue.isNotEmpty() || it.isBold || it.bgTint != 0 || it.align != CellAlign.LEFT }
        if (nonEmpty.isNotEmpty()) {
            upsertAll(nonEmpty)
        }
    }
}
