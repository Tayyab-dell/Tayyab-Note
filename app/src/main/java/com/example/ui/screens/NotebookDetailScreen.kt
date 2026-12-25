package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.SheetEntity
import com.example.data.SheetType
import com.example.ui.components.AddTabDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PdfActionButton
import com.example.ui.components.PdfExportBottomSheet
import com.example.ui.components.PdfExportRequest
import com.example.ui.components.RenameDialog
import com.example.ui.viewmodel.SheetNoteViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookDetailScreen(
    notebookId: Long,
    viewModel: SheetNoteViewModel,
    onBack: () -> Unit,
    onOpenSheet: (Long) -> Unit,
    onOpenNote: (Long) -> Unit,
) {
    val notebook by viewModel.observeNotebook(notebookId).collectAsStateWithLifecycle(initialValue = null)
    val sheets by viewModel.observeSheets(notebookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    var showAddTab by remember { mutableStateOf(false) }
    var renameNotebookOpen by remember { mutableStateOf(false) }
    var renameSheetTarget by remember { mutableStateOf<SheetEntity?>(null) }
    var deleteSheetTarget by remember { mutableStateOf<SheetEntity?>(null) }
    var pdfRequest by remember { mutableStateOf<PdfExportRequest?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.content_desc_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = notebook?.title ?: "Notebook",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { renameNotebookOpen = true },
                    )
                },
                actions = {
                    PdfActionButton(
                        onClick = {
                            scope.launch {
                                val (nb, payloads, subtitle) = viewModel.loadNotebookExportData(notebookId)
                                if (nb != null) {
                                    pdfRequest = PdfExportRequest(
                                        title = nb.title,
                                        subtitle = subtitle,
                                        payloads = payloads,
                                    )
                                }
                            }
                        },
                        compact = true,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                },
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        viewModel.createSheetInNotebook(notebookId, "", SheetType.SHEET) { id ->
                            onOpenSheet(id)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_add_sheet_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Sheet")
                }
                OutlinedButton(
                    onClick = {
                        viewModel.createSheetInNotebook(notebookId, "", SheetType.NOTE) { id ->
                            onOpenNote(id)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_add_note_button"),
                ) {
                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Note")
                }
            }
        },
    ) { innerPadding ->
        if (sheets.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.GridOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("No tabs yet", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Add an Excel-like spreadsheet or a note page below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                items(items = sheets, key = { it.id }) { sheet ->
                    SheetItemCard(
                        sheet = sheet,
                        onOpen = {
                            if (sheet.type == SheetType.SHEET) onOpenSheet(sheet.id)
                            else onOpenNote(sheet.id)
                        },
                        onExportPdf = {
                            scope.launch {
                                val (nb, payloads, subtitle) = viewModel.loadSingleSheetExportData(sheet.id)
                                if (nb != null) {
                                    pdfRequest = PdfExportRequest(
                                        title = "${nb.title} - ${sheet.title}",
                                        subtitle = subtitle,
                                        payloads = payloads,
                                    )
                                }
                            }
                        },
                        onRename = { renameSheetTarget = sheet },
                        onDuplicate = { viewModel.duplicateSheet(sheet.id) },
                        onDelete = { deleteSheetTarget = sheet },
                    )
                }
            }
        }
    }

    if (showAddTab) {
        AddTabDialog(
            onDismiss = { showAddTab = false },
            onCreate = { title, type ->
                showAddTab = false
                viewModel.createSheetInNotebook(notebookId, title, type) { id ->
                    if (type == SheetType.SHEET) onOpenSheet(id) else onOpenNote(id)
                }
            },
        )
    }

    if (renameNotebookOpen && notebook != null) {
        RenameDialog(
            title = "Rename Notebook",
            initialValue = notebook!!.title,
            label = "Notebook name",
            onDismiss = { renameNotebookOpen = false },
            onConfirm = { newTitle ->
                viewModel.renameNotebook(notebookId, newTitle)
                renameNotebookOpen = false
            },
        )
    }

    renameSheetTarget?.let { target ->
        RenameDialog(
            title = "Rename Tab",
            initialValue = target.title,
            label = "Title",
            onDismiss = { renameSheetTarget = null },
            onConfirm = { newTitle ->
                viewModel.renameSheet(target.id, newTitle)
                renameSheetTarget = null
            },
        )
    }

    deleteSheetTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete \"${target.title}\"?",
            message = "This tab and all its offline data will be permanently deleted.",
            onDismiss = { deleteSheetTarget = null },
            onConfirm = {
                viewModel.deleteSheet(target.id)
                deleteSheetTarget = null
            },
        )
    }

    pdfRequest?.let { req ->
        PdfExportBottomSheet(
            request = req,
            onDismiss = { pdfRequest = null },
        )
    }
}

@Composable
private fun SheetItemCard(
    sheet: SheetEntity,
    onOpen: () -> Unit,
    onExportPdf: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val isGrid = sheet.type == SheetType.SHEET
    var menuOpen by remember { mutableStateOf(false) }
    val dateText = remember(sheet.updatedAt) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(sheet.updatedAt))
    }

    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sheet_item_${sheet.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isGrid) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.tertiaryContainer
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isGrid) Icons.Outlined.GridOn else Icons.Outlined.Description,
                    contentDescription = null,
                    tint = if (isGrid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sheet.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = if (isGrid) {
                    "Excel Grid • ${sheet.rowCount}×${sheet.colCount} • $dateText"
                } else {
                    val snippet = sheet.noteContent.lineSequence().firstOrNull { it.isNotBlank() }?.take(34)
                    if (snippet != null) snippet else "Empty Note • $dateText"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(onClick = onExportPdf) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = stringResource(R.string.content_desc_pdf),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.content_desc_more),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename)) },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_duplicate)) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onDuplicate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.secondary) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}
