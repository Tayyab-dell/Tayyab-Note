package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SheetType
import com.example.engine.PdfExportOptions
import com.example.engine.PdfExporter
import com.example.engine.PdfOrientation
import com.example.engine.SheetExportPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PdfExportRequest(
    val title: String,
    val subtitle: String,
    val payloads: List<SheetExportPayload>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfExportBottomSheet(
    request: PdfExportRequest,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var orientation by remember { mutableStateOf(PdfOrientation.AUTO) }
    var includeGridlines by remember { mutableStateOf(true) }
    var includeHeaderFooter by remember { mutableStateOf(true) }
    var isWorking by remember { mutableStateOf(false) }

    val options = PdfExportOptions(
        orientation = orientation,
        includeGridlinesAndTints = includeGridlines,
        includeHeaderFooter = includeHeaderFooter,
    )

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        scope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    PdfExporter.writePdfToUri(
                        context = context,
                        uri = uri,
                        title = request.title,
                        subtitle = request.subtitle,
                        payloads = request.payloads,
                        options = options,
                    )
                }.isSuccess
            }
            isWorking = false
            Toast.makeText(
                context,
                context.getString(if (success) R.string.msg_pdf_saved else R.string.msg_pdf_error),
                Toast.LENGTH_SHORT,
            ).show()
            if (success) onDismiss()
        }
    }

    val sheetCount = request.payloads.count { it.sheet.type == SheetType.SHEET }
    val noteCount = request.payloads.count { it.sheet.type == SheetType.NOTE }

    ModalBottomSheet(
        onDismissRequest = { if (!isWorking) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(26.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pdf_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = request.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Summary strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (sheetCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.GridOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "$sheetCount ${if (sheetCount == 1) "Sheet" else "Sheets"}",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    if (noteCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "$noteCount ${if (noteCount == 1) "Note" else "Notes"}",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "A4 • Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Orientation picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Page Orientation",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        PdfOrientation.AUTO to stringResource(R.string.pdf_orientation_auto),
                        PdfOrientation.PORTRAIT to stringResource(R.string.pdf_orientation_portrait),
                        PdfOrientation.LANDSCAPE to stringResource(R.string.pdf_orientation_landscape),
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = orientation == mode,
                            onClick = { orientation = mode },
                            label = { Text(label) },
                            modifier = Modifier.testTag("pdf_orient_${mode.name.lowercase()}"),
                        )
                    }
                }
            }

            // Toggles
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.pdf_include_gridlines),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = includeGridlines,
                    onCheckedChange = { includeGridlines = it },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.pdf_include_header),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = includeHeaderFooter,
                    onCheckedChange = { includeHeaderFooter = it },
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (isWorking) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Generating PDF offline…", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Button(
                    onClick = {
                        savePdfLauncher.launch(PdfExporter.safeFileName(request.title, "pdf"))
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pdf_save_device_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_save_pdf),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            isWorking = true
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    runCatching {
                                        PdfExporter.buildPdfToFile(
                                            context = context,
                                            title = request.title,
                                            subtitle = request.subtitle,
                                            payloads = request.payloads,
                                            options = options,
                                        )
                                    }.getOrNull()
                                }
                                isWorking = false
                                if (file != null) {
                                    val launched = PdfExporter.sharePdf(context, file, request.title)
                                    if (!launched) {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.msg_no_share_app),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    onDismiss()
                                } else {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.msg_pdf_error),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pdf_share_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }

                    OutlinedButton(
                        onClick = {
                            isWorking = true
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    runCatching {
                                        PdfExporter.buildPdfToFile(
                                            context = context,
                                            title = request.title,
                                            subtitle = request.subtitle,
                                            payloads = request.payloads,
                                            options = options,
                                        )
                                    }.getOrNull()
                                }
                                isWorking = false
                                if (file != null) {
                                    PdfExporter.printPdf(context, file, request.title)
                                    onDismiss()
                                } else {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.msg_pdf_error),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pdf_print_button"),
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print")
                    }
                }
            }
        }
    }
}
