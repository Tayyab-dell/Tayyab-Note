package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CellAlign
import com.example.data.CellCoord
import com.example.data.SheetType
import com.example.engine.PdfExporter
import com.example.engine.SheetExportPayload
import com.example.ui.components.AddTabDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PdfActionButton
import com.example.ui.components.PdfExportBottomSheet
import com.example.ui.components.PdfExportRequest
import com.example.ui.components.RenameDialog
import com.example.ui.components.SheetTabStrip
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSpreadsheetColors
import com.example.ui.viewmodel.SheetEditorViewModel
import com.example.ui.viewmodel.SheetNoteViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpreadsheetEditorScreen(
    sheetViewModel: SheetEditorViewModel,
    mainViewModel: SheetNoteViewModel,
    onBack: () -> Unit,
    onSwitchToSheet: (Long) -> Unit,
    onSwitchToNote: (Long) -> Unit,
) {
    val uiState by sheetViewModel.uiState.collectAsStateWithLifecycle()
    val sheetColors = LocalSpreadsheetColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showOverflow by remember { mutableStateOf(false) }
    var showFormulaHelper by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAddTabDialog by remember { mutableStateOf(false) }
    var showFillPalette by remember { mutableStateOf(false) }
    var pdfRequest by remember { mutableStateOf<PdfExportRequest?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val sheet = uiState.sheet ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    PdfExporter.writeCsvToUri(
                        context = context,
                        uri = uri,
                        payload = SheetExportPayload(sheet, uiState.cells.values.toList()),
                    )
                }.isSuccess
            }
            Toast.makeText(
                context,
                context.getString(if (ok) R.string.msg_csv_saved else R.string.msg_pdf_error),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        sheetViewModel.consumeStatusMessage()
    }

    LaunchedEffect(uiState.isEditing) {
        if (uiState.isEditing) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val activeCell = uiState.cells[uiState.selectedCell]
    val activeAddress = uiState.selectedCell.toAddress()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.content_desc_back),
                        )
                    }
                },
                title = {
                    Column(
                        modifier = Modifier.clickable { showRenameDialog = true }
                    ) {
                        Text(
                            text = uiState.sheet?.title ?: "Sheet",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (uiState.notebookTitle.isNotBlank()) {
                            Text(
                                text = uiState.notebookTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = sheetViewModel::undo,
                        enabled = uiState.canUndo,
                        modifier = Modifier.testTag("undo_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = stringResource(R.string.content_desc_undo),
                        )
                    }
                    IconButton(
                        onClick = sheetViewModel::redo,
                        enabled = uiState.canRedo,
                        modifier = Modifier.testTag("redo_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = stringResource(R.string.content_desc_redo),
                        )
                    }
                    PdfActionButton(
                        onClick = {
                            val sheet = uiState.sheet ?: return@PdfActionButton
                            pdfRequest = PdfExportRequest(
                                title = if (uiState.notebookTitle.isNotBlank()) {
                                    "${uiState.notebookTitle} - ${sheet.title}"
                                } else sheet.title,
                                subtitle = "${sheet.title}  •  ${sheet.rowCount}×${sheet.colCount}",
                                payloads = listOf(SheetExportPayload(sheet, uiState.cells.values.toList())),
                            )
                        },
                        compact = true,
                    )
                    Box {
                        IconButton(
                            onClick = { showOverflow = true },
                            modifier = Modifier.testTag("editor_more_button"),
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.content_desc_more),
                            )
                        }
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                            DropdownMenuItem(
                                text = { Text("Rename Sheet") },
                                leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                                onClick = {
                                    showOverflow = false
                                    showRenameDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Add 5 Rows") },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                onClick = {
                                    showOverflow = false
                                    sheetViewModel.addRows(5)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Add 2 Columns") },
                                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                                onClick = {
                                    showOverflow = false
                                    sheetViewModel.addColumns(2)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_export_csv)) },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                onClick = {
                                    showOverflow = false
                                    val title = uiState.sheet?.title ?: "Sheet"
                                    csvLauncher.launch(PdfExporter.safeFileName(title, "csv"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Clear Sheet", color = MaterialTheme.colorScheme.secondary) },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                                onClick = {
                                    showOverflow = false
                                    showClearConfirm = true
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Excel-style Formula Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Cell address chip (e.g., B4)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.width(54.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = activeAddress,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("active_cell_badge"),
                            )
                        }
                    }

                    // fx Formula Helper trigger
                    Surface(
                        onClick = { showFormulaHelper = true },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("formula_helper_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Functions,
                                contentDescription = stringResource(R.string.content_desc_formula_helper),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    // Formula / value input box
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .border(
                                width = if (uiState.isEditing) 1.5.dp else 1.dp,
                                color = if (uiState.isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    ) {
                        if (uiState.formulaBarText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.hint_formula_bar),
                                fontFamily = JetBrainsMono,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = uiState.formulaBarText,
                            onValueChange = { sheetViewModel.updateFormulaBarText(it) },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMono,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    sheetViewModel.commitFormulaBarEdit(moveDown = true)
                                    focusManager.clearFocus()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("formula_bar_input"),
                        )
                    }

                    if (uiState.isEditing) {
                        IconButton(
                            onClick = {
                                sheetViewModel.cancelEditing()
                                focusManager.clearFocus()
                            },
                            modifier = Modifier.testTag("formula_cancel_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.content_desc_cancel_edit),
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        IconButton(
                            onClick = {
                                sheetViewModel.commitFormulaBarEdit(moveDown = true)
                                focusManager.clearFocus()
                            },
                            modifier = Modifier.testTag("formula_confirm_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.content_desc_confirm_edit),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Contextual Row / Column Action Bar (when user taps a row number or column letter)
            AnimatedVisibility(visible = uiState.selectedRowHeader != null || uiState.selectedColHeader != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val rowSel = uiState.selectedRowHeader
                        val colSel = uiState.selectedColHeader
                        if (rowSel != null) {
                            Text(
                                text = "Row ${rowSel + 1}:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            ContextPill("Insert Above") { sheetViewModel.insertRowAt(rowSel) }
                            ContextPill("Insert Below") { sheetViewModel.insertRowAt(rowSel + 1) }
                            ContextPill("Duplicate") { sheetViewModel.duplicateRow(rowSel) }
                            ContextPill("Clear") { sheetViewModel.clearRow(rowSel) }
                            ContextPill("Delete", destructive = true) { sheetViewModel.deleteRow(rowSel) }
                        } else if (colSel != null) {
                            val letter = CellCoord.colToLetter(colSel)
                            Text(
                                text = "Col $letter:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            ContextPill("Auto-Sum") { sheetViewModel.applyAutoSumToSelectedOrColumnBottom(colSel) }
                            ContextPill("Sort A→Z") { sheetViewModel.sortColumn(colSel, ascending = true) }
                            ContextPill("Sort Z→A") { sheetViewModel.sortColumn(colSel, ascending = false) }
                            ContextPill("Wider") { sheetViewModel.adjustColumnWidth(colSel, 28f) }
                            ContextPill("Narrower") { sheetViewModel.adjustColumnWidth(colSel, -24f) }
                            ContextPill("Insert Col") { sheetViewModel.insertColumnAt(colSel) }
                            ContextPill("Delete", destructive = true) { sheetViewModel.deleteColumn(colSel) }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Main 2D Excel Grid
            val sheet = uiState.sheet
            if (sheet != null) {
                SpreadsheetGrid(
                    rowCount = sheet.rowCount,
                    colCount = sheet.colCount,
                    cells = uiState.cells,
                    evaluated = uiState.evaluated,
                    columnWidths = uiState.columnWidths,
                    selectedCell = uiState.selectedCell,
                    selectedRowHeader = uiState.selectedRowHeader,
                    selectedColHeader = uiState.selectedColHeader,
                    onSelectCell = { coord, beginEdit -> sheetViewModel.selectCell(coord, beginEdit) },
                    onSelectRowHeader = sheetViewModel::selectRowHeader,
                    onSelectColHeader = sheetViewModel::selectColHeader,
                    onAddRows = { sheetViewModel.addRows(5) },
                    onAddColumns = { sheetViewModel.addColumns(2) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxWidth())
            }

            // Live Column Summary Pill (Excel status bar!)
            AnimatedVisibility(visible = uiState.columnStats != null) {
                val stats = uiState.columnStats
                if (stats != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Col ${CellCoord.colToLetter(uiState.selectedCell.col)}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "SUM: ${stats.sum}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "AVG: ${stats.avg}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "N=${stats.count}",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Color fill palette expandable bar
            AnimatedVisibility(visible = showFillPalette) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Cell color", style = MaterialTheme.typography.labelLarge)
                        sheetColors.cellTints.forEachIndexed { idx, tint ->
                            val isChosen = (activeCell?.bgTint ?: 0) == idx
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) sheetColors.cellBg else tint)
                                    .border(
                                        width = if (isChosen) 2.5.dp else 1.dp,
                                        color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        sheetViewModel.setCellFillTint(idx)
                                        showFillPalette = false
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (idx == 0) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "No fill",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Quick Formatting Toolbar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val isBold = activeCell?.isBold == true
                    IconButton(
                        onClick = sheetViewModel::toggleBold,
                        modifier = Modifier.testTag("format_bold_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FormatBold,
                            contentDescription = stringResource(R.string.content_desc_bold),
                            tint = if (isBold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    val alignIcon = when (activeCell?.align) {
                        CellAlign.CENTER -> Icons.Rounded.FormatAlignCenter
                        CellAlign.RIGHT -> Icons.AutoMirrored.Rounded.FormatAlignRight
                        else -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                    }
                    IconButton(
                        onClick = sheetViewModel::cycleAlignment,
                        modifier = Modifier.testTag("format_align_button"),
                    ) {
                        Icon(
                            imageVector = alignIcon,
                            contentDescription = stringResource(R.string.content_desc_align),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Fill color swatch button
                    IconButton(
                        onClick = { showFillPalette = !showFillPalette },
                        modifier = Modifier.testTag("format_fill_button"),
                    ) {
                        val curTint = activeCell?.bgTint ?: 0
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (curTint in 1 until sheetColors.cellTints.size) sheetColors.cellTints[curTint]
                                    else sheetColors.cellBg
                                )
                                .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }

                    // Quick Auto-Sum (Σ)
                    Surface(
                        onClick = { sheetViewModel.applyAutoSumToSelectedOrColumnBottom(null) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 4.dp)
                            .testTag("quick_autosum_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "Σ SUM",
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    IconButton(
                        onClick = sheetViewModel::clearSelectedCell,
                        modifier = Modifier.testTag("clear_cell_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Backspace,
                            contentDescription = stringResource(R.string.content_desc_clear_cell),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Bottom Excel-style Sheet Tabs strip
            if (uiState.sheet != null) {
                SheetTabStrip(
                    sheets = uiState.siblingSheets,
                    activeSheetId = uiState.sheet!!.id,
                    onSelectSheet = { tab ->
                        if (tab.id != uiState.sheet!!.id) {
                            if (tab.type == SheetType.SHEET) onSwitchToSheet(tab.id)
                            else onSwitchToNote(tab.id)
                        }
                    },
                    onAddSheet = { showAddTabDialog = true },
                )
            }
        }
    }

    if (showFormulaHelper) {
        FormulaHelperSheet(
            suggestedAutoSum = sheetViewModel.suggestAutoSumFormula(),
            activeAddress = activeAddress,
            onInsertFormula = { sheetViewModel.insertFormulaSnippet(it) },
            onApplyAutoSum = { sheetViewModel.applyAutoSumToSelectedOrColumnBottom(null) },
            onDismiss = { showFormulaHelper = false },
        )
    }

    if (showRenameDialog && uiState.sheet != null) {
        RenameDialog(
            title = "Rename Sheet",
            initialValue = uiState.sheet!!.title,
            label = "Sheet name",
            onDismiss = { showRenameDialog = false },
            onConfirm = { newTitle ->
                sheetViewModel.renameSheet(newTitle)
                showRenameDialog = false
            },
        )
    }

    if (showClearConfirm) {
        ConfirmDeleteDialog(
            title = "Clear all cells?",
            message = "This clears every cell in this sheet. You can still tap Undo if needed.",
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                sheetViewModel.clearSheet()
                showClearConfirm = false
            },
        )
    }

    if (showAddTabDialog && uiState.sheet != null) {
        AddTabDialog(
            onDismiss = { showAddTabDialog = false },
            onCreate = { title, type ->
                showAddTabDialog = false
                mainViewModel.createSheetInNotebook(uiState.sheet!!.notebookId, title, type) { newId ->
                    if (type == SheetType.SHEET) onSwitchToSheet(newId)
                    else onSwitchToNote(newId)
                }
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
private fun ContextPill(
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (destructive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            0.8.dp,
            if (destructive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
        ),
        modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (destructive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}
