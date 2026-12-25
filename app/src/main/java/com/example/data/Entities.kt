package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object SheetType {
    const val SHEET = "SHEET"
    const val NOTE = "NOTE"
}

object CellAlign {
    const val LEFT = 0
    const val CENTER = 1
    const val RIGHT = 2
}

@Entity(tableName = "notebooks")
data class NotebookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val accentColorIndex: Int = 0,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "sheets",
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("notebookId")]
)
data class SheetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notebookId: Long,
    val title: String,
    val type: String = SheetType.SHEET,
    val noteContent: String = "",
    val rowCount: Int = 30,
    val colCount: Int = 10,
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "") val columnWidthsRaw: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "cells",
    primaryKeys = ["sheetId", "rowIndex", "colIndex"],
    foreignKeys = [
        ForeignKey(
            entity = SheetEntity::class,
            parentColumns = ["id"],
            childColumns = ["sheetId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("sheetId")]
)
data class CellEntity(
    val sheetId: Long,
    val rowIndex: Int,
    val colIndex: Int,
    val rawValue: String = "",
    val isBold: Boolean = false,
    val align: Int = CellAlign.LEFT,
    val bgTint: Int = 0,
)

data class CellCoord(val row: Int, val col: Int) {
    fun toAddress(): String = "${colToLetter(col)}${row + 1}"

    companion object {
        fun colToLetter(colIndex: Int): String {
            var n = colIndex
            val sb = StringBuilder()
            do {
                sb.insert(0, ('A' + (n % 26)))
                n = n / 26 - 1
            } while (n >= 0)
            return sb.toString()
        }

        fun letterToCol(letters: String): Int? {
            if (letters.isEmpty()) return null
            var result = 0
            for (ch in letters.uppercase()) {
                if (ch !in 'A'..'Z') return null
                result = result * 26 + (ch - 'A' + 1)
            }
            return result - 1
        }

        fun parseAddress(addr: String): CellCoord? {
            val cleaned = addr.replace("$", "").trim().uppercase()
            val match = Regex("^([A-Z]+)([1-9][0-9]*)$").matchEntire(cleaned) ?: return null
            val col = letterToCol(match.groupValues[1]) ?: return null
            val row = match.groupValues[2].toIntOrNull()?.minus(1) ?: return null
            if (row < 0 || col < 0) return null
            return CellCoord(row, col)
        }
    }
}

data class NotebookWithStats(
    val notebook: NotebookEntity,
    val sheetCount: Int,
    val noteCount: Int,
)

fun parseColumnWidths(raw: String): Map<Int, Float> {
    if (raw.isBlank()) return emptyMap()
    val map = mutableMapOf<Int, Float>()
    raw.split(",").forEach { entry ->
        val parts = entry.split(":")
        if (parts.size == 2) {
            val col = parts[0].toIntOrNull()
            val width = parts[1].toFloatOrNull()
            if (col != null && width != null) {
                map[col] = width.coerceIn(64f, 280f)
            }
        }
    }
    return map
}

fun encodeColumnWidths(widths: Map<Int, Float>): String {
    return widths.entries
        .sortedBy { it.key }
        .joinToString(",") { "${it.key}:${it.value.toInt()}" }
}
