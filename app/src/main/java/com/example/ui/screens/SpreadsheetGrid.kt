package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CellAlign
import com.example.data.CellCoord
import com.example.data.CellEntity
import com.example.engine.FormulaEngine
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSpreadsheetColors
import com.example.ui.theme.PlusJakartaSans

private val ROW_HEADER_WIDTH = 44.dp
private val COL_HEADER_HEIGHT = 36.dp
private val DATA_ROW_HEIGHT = 42.dp
private const val DEFAULT_COL_WIDTH_DP = 110f

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpreadsheetGrid(
    rowCount: Int,
    colCount: Int,
    cells: Map<CellCoord, CellEntity>,
    evaluated: Map<CellCoord, FormulaEngine.EvalValue>,
    columnWidths: Map<Int, Float>,
    selectedCell: CellCoord,
    selectedRowHeader: Int?,
    selectedColHeader: Int?,
    onSelectCell: (CellCoord, Boolean) -> Unit,
    onSelectRowHeader: (Int) -> Unit,
    onSelectColHeader: (Int) -> Unit,
    onAddRows: () -> Unit,
    onAddColumns: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetColors = LocalSpreadsheetColors.current
    val horizontalScrollState = rememberScrollState()
    val verticalListState = rememberLazyListState()
    val borderColor = sheetColors.gridLine
    val selectedBorderColor = sheetColors.selectedBorder

    fun colWidth(col: Int): Dp = (columnWidths[col] ?: DEFAULT_COL_WIDTH_DP).dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(sheetColors.cellBg),
    ) {
        // Sticky top row: Corner + Horizontally synced Column Headers (A, B, C...)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(COL_HEADER_HEIGHT)
                .background(sheetColors.headerBg)
                .drawBehind {
                    drawLine(
                        color = borderColor,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.5f,
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Frozen corner cell
            Box(
                modifier = Modifier
                    .width(ROW_HEADER_WIDTH)
                    .height(COL_HEADER_HEIGHT)
                    .background(sheetColors.headerBg)
                    .drawBehind {
                        drawLine(
                            color = borderColor,
                            start = Offset(size.width, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.2f,
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
                )
            }

            // Scrollable column headers
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(horizontalScrollState),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (col in 0 until colCount) {
                    val isColSelected = selectedColHeader == col
                    val isColActive = selectedCell.col == col || isColSelected
                    val w = colWidth(col)
                    Box(
                        modifier = Modifier
                            .width(w)
                            .height(COL_HEADER_HEIGHT)
                            .background(
                                when {
                                    isColSelected -> MaterialTheme.colorScheme.primary
                                    isColActive -> sheetColors.activeHeaderBg
                                    else -> sheetColors.headerBg
                                }
                            )
                            .clickable { onSelectColHeader(col) }
                            .drawBehind {
                                drawLine(
                                    color = borderColor,
                                    start = Offset(size.width, 0f),
                                    end = Offset(size.width, size.height),
                                    strokeWidth = 1f,
                                )
                                if (isColActive && !isColSelected) {
                                    drawLine(
                                        color = selectedBorderColor,
                                        start = Offset(0f, size.height - 2f),
                                        end = Offset(size.width, size.height - 2f),
                                        strokeWidth = 3f,
                                    )
                                }
                            }
                            .testTag("col_header_${CellCoord.colToLetter(col)}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = CellCoord.colToLetter(col),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = when {
                                isColSelected -> MaterialTheme.colorScheme.onPrimary
                                isColActive -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }

                // + Col button
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .width(48.dp)
                        .height(COL_HEADER_HEIGHT)
                        .clickable { onAddColumns() }
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        .testTag("add_column_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add columns",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Scrollable rows body with sticky Row Header column (1, 2, 3...)
        LazyColumn(
            state = verticalListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            items(count = rowCount, key = { it }) { row ->
                val isRowSelected = selectedRowHeader == row
                val isRowActive = selectedCell.row == row || isRowSelected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(DATA_ROW_HEIGHT),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Sticky row number header
                    Box(
                        modifier = Modifier
                            .width(ROW_HEADER_WIDTH)
                            .height(DATA_ROW_HEIGHT)
                            .background(
                                when {
                                    isRowSelected -> MaterialTheme.colorScheme.primary
                                    isRowActive -> sheetColors.activeHeaderBg
                                    else -> sheetColors.headerBg
                                }
                            )
                            .clickable { onSelectRowHeader(row) }
                            .drawBehind {
                                drawLine(
                                    color = borderColor,
                                    start = Offset(size.width, 0f),
                                    end = Offset(size.width, size.height),
                                    strokeWidth = 1.2f,
                                )
                                drawLine(
                                    color = borderColor,
                                    start = Offset(0f, size.height),
                                    end = Offset(size.width, size.height),
                                    strokeWidth = 1f,
                                )
                                if (isRowActive && !isRowSelected) {
                                    drawLine(
                                        color = selectedBorderColor,
                                        start = Offset(size.width - 2f, 0f),
                                        end = Offset(size.width - 2f, size.height),
                                        strokeWidth = 3f,
                                    )
                                }
                            }
                            .testTag("row_header_${row + 1}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = (row + 1).toString(),
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = when {
                                isRowSelected -> MaterialTheme.colorScheme.onPrimary
                                isRowActive -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    // Horizontally scrolling cells synced with column header row
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScrollState),
                    ) {
                        for (col in 0 until colCount) {
                            val coord = CellCoord(row, col)
                            val entity = cells[coord]
                            val eval = evaluated[coord]
                            val isSelected = selectedCell == coord
                            val isHighlightedBand = isRowSelected || selectedColHeader == col
                            val isFormulaCell = entity != null && FormulaEngine.isFormula(entity.rawValue)
                            val isError = eval is FormulaEngine.EvalValue.ErrorVal
                            val displayText = eval?.toDisplayString() ?: ""

                            val bgColor = when {
                                entity != null && entity.bgTint in 1 until sheetColors.cellTints.size ->
                                    sheetColors.cellTints[entity.bgTint]
                                isHighlightedBand -> sheetColors.activeRowBg
                                isSelected -> sheetColors.cellBg
                                else -> sheetColors.cellBg
                            }

                            val textAlign = when (entity?.align) {
                                CellAlign.CENTER -> TextAlign.Center
                                CellAlign.RIGHT -> TextAlign.End
                                CellAlign.LEFT -> {
                                    if (eval is FormulaEngine.EvalValue.NumberVal) TextAlign.End
                                    else TextAlign.Start
                                }
                                else -> {
                                    if (eval is FormulaEngine.EvalValue.NumberVal) TextAlign.End
                                    else TextAlign.Start
                                }
                            }

                            val isNumericDisplay = eval is FormulaEngine.EvalValue.NumberVal

                            Box(
                                modifier = Modifier
                                    .width(colWidth(col))
                                    .height(DATA_ROW_HEIGHT)
                                    .background(bgColor)
                                    .combinedClickable(
                                        onClick = { onSelectCell(coord, false) },
                                        onDoubleClick = { onSelectCell(coord, true) },
                                    )
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.dp, selectedBorderColor)
                                        } else {
                                            Modifier.drawBehind {
                                                drawLine(
                                                    color = borderColor,
                                                    start = Offset(size.width, 0f),
                                                    end = Offset(size.width, size.height),
                                                    strokeWidth = 1f,
                                                )
                                                drawLine(
                                                    color = borderColor,
                                                    start = Offset(0f, size.height),
                                                    end = Offset(size.width, size.height),
                                                    strokeWidth = 1f,
                                                )
                                            }
                                        }
                                    )
                                    .testTag("cell_${CellCoord.colToLetter(col)}${row + 1}"),
                            ) {
                                Text(
                                    text = displayText,
                                    fontFamily = if (isNumericDisplay) JetBrainsMono else PlusJakartaSans,
                                    fontWeight = if (entity?.isBold == true) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = if (isNumericDisplay) 12.5.sp else 13.5.sp,
                                    color = when {
                                        isError -> MaterialTheme.colorScheme.secondary
                                        isFormulaCell && entity?.isBold != true -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    textAlign = textAlign,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.Center)
                                        .padding(horizontal = 8.dp),
                                )

                                // Tiny emerald triangle corner badge for formula cells
                                if (isFormulaCell && !isError && !isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(5.dp)
                                            .background(
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                shape = RoundedCornerShape(1.dp),
                                            )
                                    )
                                }

                                // Excel-style fill-handle dot on active cell corner
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(8.dp)
                                            .background(selectedBorderColor, RoundedCornerShape(2.dp))
                                            .border(1.dp, Color.White, RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }

                        // Spacer matching the + Col header width
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(DATA_ROW_HEIGHT)
                                .background(sheetColors.headerBg.copy(alpha = 0.35f))
                        )
                    }
                }
            }

            // Bottom "+ Add Rows" bar
            item(key = "add_rows_footer") {
                Surface(
                    onClick = onAddRows,
                    color = sheetColors.headerBg.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_rows_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add more rows",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add 5 more rows  (currently $rowCount × $colCount)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
