package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.SheetType
import com.example.engine.SheetExportPayload
import com.example.ui.components.AddTabDialog
import com.example.ui.components.PdfActionButton
import com.example.ui.components.PdfExportBottomSheet
import com.example.ui.components.PdfExportRequest
import com.example.ui.components.SheetTabStrip
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.viewmodel.SheetNoteViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    sheetId: Long,
    notebookId: Long,
    viewModel: SheetNoteViewModel,
    onBack: () -> Unit,
    onSwitchToSheet: (Long) -> Unit,
    onSwitchToNote: (Long) -> Unit,
) {
    val notebook by viewModel.observeNotebook(notebookId).collectAsStateWithLifecycle(initialValue = null)
    val siblings by viewModel.observeSheets(notebookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val currentSheet = siblings.firstOrNull { it.id == sheetId }

    var titleText by remember(sheetId) { mutableStateOf("") }
    var bodyText by remember(sheetId) { mutableStateOf("") }
    var initialized by remember(sheetId) { mutableStateOf(false) }
    var showAddTab by remember { mutableStateOf(false) }
    var pdfRequest by remember { mutableStateOf<PdfExportRequest?>(null) }

    LaunchedEffect(currentSheet?.id) {
        if (!initialized && currentSheet != null) {
            titleText = currentSheet.title
            bodyText = currentSheet.noteContent
            initialized = true
        }
    }

    // Debounced auto-save to Room offline database
    LaunchedEffect(bodyText, initialized) {
        if (!initialized) return@LaunchedEffect
        delay(350)
        viewModel.updateNoteContent(sheetId, bodyText)
    }

    LaunchedEffect(titleText, initialized) {
        if (!initialized) return@LaunchedEffect
        delay(450)
        if (titleText.isNotBlank()) {
            viewModel.renameSheet(sheetId, titleText)
        }
    }

    val wordCount = remember(bodyText) {
        bodyText.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("note_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.content_desc_back),
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.status_saved_offline),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    PdfActionButton(
                        onClick = {
                            val sheet = currentSheet ?: return@PdfActionButton
                            val nbTitle = notebook?.title ?: "Notebook"
                            pdfRequest = PdfExportRequest(
                                title = "$nbTitle - ${titleText.ifBlank { sheet.title }}",
                                subtitle = "${titleText.ifBlank { sheet.title }}  •  Note",
                                payloads = listOf(
                                    SheetExportPayload(
                                        sheet = sheet.copy(title = titleText.ifBlank { sheet.title }, noteContent = bodyText),
                                        cells = emptyList(),
                                    )
                                ),
                            )
                        },
                        compact = true,
                        modifier = Modifier.padding(end = 10.dp),
                    )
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

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (titleText.isEmpty()) {
                        Text(
                            text = stringResource(R.string.hint_note_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    BasicTextField(
                        value = titleText,
                        onValueChange = { titleText = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input"),
                    )
                }

                Text(
                    text = "${notebook?.title ?: "Notebook"}  •  $wordCount words",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    thickness = 1.2.dp,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                ) {
                    if (bodyText.isEmpty()) {
                        Text(
                            text = stringResource(R.string.hint_note_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    BasicTextField(
                        value = bodyText,
                        onValueChange = { bodyText = it },
                        textStyle = TextStyle(
                            fontFamily = PlusJakartaSans,
                            fontSize = 15.5.sp,
                            lineHeight = 25.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("note_body_input"),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Quick note helper bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NoteHelperChip(
                    label = "Bullet",
                    icon = { Icon(Icons.Outlined.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    onClick = {
                        val prefix = if (bodyText.isEmpty() || bodyText.endsWith("\n")) "• " else "\n• "
                        bodyText += prefix
                    },
                )
                NoteHelperChip(
                    label = "Checklist",
                    icon = { Icon(Icons.Outlined.CheckBox, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    onClick = {
                        val prefix = if (bodyText.isEmpty() || bodyText.endsWith("\n")) "☐ " else "\n☐ "
                        bodyText += prefix
                    },
                )
                NoteHelperChip(
                    label = "Date",
                    icon = { Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    onClick = {
                        val stamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                        val prefix = if (bodyText.isEmpty() || bodyText.endsWith("\n")) "" else "\n"
                        bodyText += "$prefix[$stamp] "
                    },
                )
                NoteHelperChip(
                    label = "+ Sheet",
                    icon = { Icon(Icons.Outlined.GridOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    onClick = {
                        viewModel.createSheetInNotebook(notebookId, "", SheetType.SHEET) { id ->
                            onSwitchToSheet(id)
                        }
                    },
                )
            }

            if (siblings.isNotEmpty()) {
                SheetTabStrip(
                    sheets = siblings,
                    activeSheetId = sheetId,
                    onSelectSheet = { tab ->
                        if (tab.id != sheetId) {
                            if (tab.type == SheetType.SHEET) onSwitchToSheet(tab.id)
                            else onSwitchToNote(tab.id)
                        }
                    },
                    onAddSheet = { showAddTab = true },
                )
            }
        }
    }

    if (showAddTab) {
        AddTabDialog(
            onDismiss = { showAddTab = false },
            onCreate = { title, type ->
                showAddTab = false
                viewModel.createSheetInNotebook(notebookId, title, type) { id ->
                    if (type == SheetType.SHEET) onSwitchToSheet(id)
                    else onSwitchToNote(id)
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
private fun NoteHelperChip(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            icon()
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
