package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotebookDetailScreen
import com.example.ui.screens.SpreadsheetEditorScreen
import com.example.ui.theme.SheetNoteTheme
import com.example.ui.viewmodel.SheetEditorViewModel
import com.example.ui.viewmodel.SheetNoteViewModel

object Routes {
    const val HOME = "home"
    const val NOTEBOOK_DETAIL = "notebook/{notebookId}"
    const val SHEET_EDITOR = "sheet/{sheetId}"
    const val NOTE_EDITOR = "note/{notebookId}/{sheetId}"

    fun notebookDetail(notebookId: Long) = "notebook/$notebookId"
    fun sheetEditor(sheetId: Long) = "sheet/$sheetId"
    fun noteEditor(notebookId: Long, sheetId: Long) = "note/$notebookId/$sheetId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as SheetNoteApp).repository

        setContent {
            SheetNoteTheme {
                SheetNoteNavApp(repository = repository)
            }
        }
    }
}

@Composable
fun SheetNoteNavApp(repository: com.example.data.NotebookRepository) {
    val navController = rememberNavController()
    val mainViewModel: SheetNoteViewModel = viewModel(
        factory = SheetNoteViewModel.Factory(repository)
    )

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = mainViewModel,
                onOpenNotebook = { nbId ->
                    navController.navigate(Routes.notebookDetail(nbId))
                },
                onOpenSheet = { sheetId ->
                    navController.navigate(Routes.sheetEditor(sheetId))
                },
                onOpenNote = { nbId, sheetId ->
                    navController.navigate(Routes.noteEditor(nbId, sheetId))
                },
            )
        }

        composable(
            route = Routes.NOTEBOOK_DETAIL,
            arguments = listOf(navArgument("notebookId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val notebookId = backStackEntry.arguments?.getLong("notebookId") ?: return@composable
            NotebookDetailScreen(
                notebookId = notebookId,
                viewModel = mainViewModel,
                onBack = { navController.popBackStack() },
                onOpenSheet = { sheetId ->
                    navController.navigate(Routes.sheetEditor(sheetId))
                },
                onOpenNote = { sheetId ->
                    navController.navigate(Routes.noteEditor(notebookId, sheetId))
                },
            )
        }

        composable(
            route = Routes.SHEET_EDITOR,
            arguments = listOf(navArgument("sheetId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val sheetId = backStackEntry.arguments?.getLong("sheetId") ?: return@composable
            val editorViewModel: SheetEditorViewModel = viewModel(
                key = "sheet_$sheetId",
                factory = SheetEditorViewModel.Factory(sheetId, repository),
            )
            val sheetState = editorViewModel.uiState
            SpreadsheetEditorScreen(
                sheetViewModel = editorViewModel,
                mainViewModel = mainViewModel,
                onBack = { navController.popBackStack() },
                onSwitchToSheet = { nextSheetId ->
                    navController.navigate(Routes.sheetEditor(nextSheetId)) {
                        popUpTo(Routes.SHEET_EDITOR) { inclusive = true }
                    }
                },
                onSwitchToNote = { nextNoteId ->
                    val nbId = sheetState.value.sheet?.notebookId ?: return@SpreadsheetEditorScreen
                    navController.navigate(Routes.noteEditor(nbId, nextNoteId)) {
                        popUpTo(Routes.SHEET_EDITOR) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = Routes.NOTE_EDITOR,
            arguments = listOf(
                navArgument("notebookId") { type = NavType.LongType },
                navArgument("sheetId") { type = NavType.LongType },
            ),
        ) { backStackEntry ->
            val notebookId = backStackEntry.arguments?.getLong("notebookId") ?: return@composable
            val sheetId = backStackEntry.arguments?.getLong("sheetId") ?: return@composable
            NoteEditorScreen(
                sheetId = sheetId,
                notebookId = notebookId,
                viewModel = mainViewModel,
                onBack = { navController.popBackStack() },
                onSwitchToSheet = { nextSheetId ->
                    navController.navigate(Routes.sheetEditor(nextSheetId)) {
                        popUpTo(Routes.NOTE_EDITOR) { inclusive = true }
                    }
                },
                onSwitchToNote = { nextNoteId ->
                    navController.navigate(Routes.noteEditor(notebookId, nextNoteId)) {
                        popUpTo(Routes.NOTE_EDITOR) { inclusive = true }
                    }
                },
            )
        }
    }
}
