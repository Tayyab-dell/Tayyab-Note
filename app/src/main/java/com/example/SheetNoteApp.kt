package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.NotebookRepository

class SheetNoteApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val repository: NotebookRepository by lazy {
        NotebookRepository(
            notebookDao = database.notebookDao(),
            sheetDao = database.sheetDao(),
            cellDao = database.cellDao(),
        )
    }
}
