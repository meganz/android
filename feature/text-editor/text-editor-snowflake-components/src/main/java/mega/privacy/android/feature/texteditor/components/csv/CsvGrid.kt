package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.icon.pack.IconPack

/** Test tag of the grid's list; rows carry [CSV_GRID_ROW_TAG] + the row index. */
const val CSV_GRID_TAG = "csv_grid"
const val CSV_GRID_ROW_TAG = "csv_grid:row:"

/** Test tag of the text field in the focused cell. */
const val CSV_GRID_CELL_FIELD_TAG = "csv_grid:cell_field"

/** Test tag of the top-left corner, above the row numbers. */
const val CSV_GRID_CORNER_TAG = "csv_grid:corner"

/** Test tag of a column letter; the tag ends with the column index. */
const val CSV_GRID_COLUMN_LETTER_TAG = "csv_grid:column_letter:"

/** Test tag of a row number cell; the tag ends with the row index. */
const val CSV_GRID_GUTTER_TAG = "csv_grid:gutter:"

/**
 * A table of a [GridDocument]: one lazily composed row per document row, a sticky header row,
 * a row-number gutter, and one shared horizontal scroll for every row. Read-only unless a
 * [cellEditor] is given; then a tap on a cell edits it in place.
 *
 * Rows have a fixed height and cells show one line cut with an ellipsis, so that the list can
 * scroll to any row exactly and the fast scrollbar maps linearly to rows. The full value of a
 * cell is reached with a long press.
 *
 * A tap on a header cell opens the [columnMenu] and a tap on a row number opens the [rowMenu],
 * anchored to what was tapped; the column or row stays highlighted while its menu is open. A
 * table without a header row shows a bar of column letters (A, B, C) above the rows instead, so
 * that every table has a tap target per column. The bar is outside the list, so item index still
 * equals row index.
 *
 * Item index equals row index: the header, when shown, is item 0 and row 0.
 *
 * @param restoreRow a row to scroll to once (for example from Continue Where Left Off); the
 *   grid calls [onRestoreConsumed] after scrolling
 * @param onTopRow called with the first visible row whenever it changes
 * @param onCellLongPress called with the row and column of a long-pressed cell
 * @param cellEditor edits the cells; null keeps the table read-only
 * @param columnMenu the menu of a column; it calls `onDismiss` to close. Null keeps header taps
 *   for the [cellEditor]
 * @param rowMenu the menu of a row; it calls `onDismiss` to close
 * @param cornerMenu the menu of the top-left corner, above the row numbers, for settings of the
 *   whole table; it calls `onDismiss` to close
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CsvGrid(
    document: GridDocument,
    lazyListState: LazyListState,
    modifier: Modifier = Modifier,
    restoreRow: Int? = null,
    onRestoreConsumed: () -> Unit = {},
    onTopRow: (Int) -> Unit = {},
    onCellLongPress: ((row: Int, column: Int) -> Unit)? = null,
    cellEditor: GridCellEditor? = null,
    columnMenu: (@Composable (column: Int, onDismiss: () -> Unit) -> Unit)? = null,
    rowMenu: (@Composable (row: Int, onDismiss: () -> Unit) -> Unit)? = null,
    cornerMenu: (@Composable (onDismiss: () -> Unit) -> Unit)? = null,
) {
    var menuTarget by remember { mutableStateOf<GridMenuTarget?>(null) }
    val menus = remember(columnMenu, rowMenu, cornerMenu, cellEditor, menuTarget) {
        GridMenus(
            target = menuTarget,
            columnMenu = columnMenu,
            rowMenu = rowMenu,
            cornerMenu = cornerMenu,
            open = { target ->
                cellEditor?.clearFocus()
                menuTarget = target
            },
            dismiss = { menuTarget = null },
        )
    }
    val rowCount = document.rowCount
    val columnCount = document.columnCount
    val hasHeader = document.firstRowIsHeader && rowCount > 0
    val horizontalScroll = rememberScrollState()
    val colors = rememberCsvGridColors()
    val styles = rememberCsvGridStyles(colors)
    val columnWidths = rememberColumnWidths(document, styles)
    val gutterWidth = gutterWidth(rowCount)

    // The collector below outlives any one onTopRow lambda, so it reads the latest one.
    val currentOnTopRow by rememberUpdatedState(onTopRow)
    LaunchedEffect(lazyListState) {
        snapshotFlow { lazyListState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { currentOnTopRow(it) }
    }
    // A cell moved to by the keyboard can be off screen, where its row is not composed and so
    // cannot take focus; scrolling to it composes the row first.
    val focusedRow = cellEditor?.focusedCell?.row
    LaunchedEffect(focusedRow) {
        val row = focusedRow ?: return@LaunchedEffect
        if (lazyListState.layoutInfo.visibleItemsInfo.none { it.index == row }) {
            lazyListState.scrollToItem(row)
        }
    }
    LaunchedEffect(restoreRow, rowCount) {
        val target = restoreRow ?: return@LaunchedEffect
        if (rowCount > 0) lazyListState.scrollToItem(target.coerceIn(0, rowCount - 1))
        onRestoreConsumed()
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (!hasHeader && columnMenu != null) {
            ColumnLetterBar(
                columnWidths = columnWidths,
                gutterWidth = gutterWidth,
                horizontalScroll = horizontalScroll,
                colors = colors,
                styles = styles,
                menus = menus,
            )
        }
        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(bottom = GridBottomContentPadding),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag(CSV_GRID_TAG)
                .semantics { collectionInfo = CollectionInfo(rowCount, columnCount) },
        ) {
            if (hasHeader) {
                stickyHeader(key = 0) {
                    CsvRowView(
                        row = 0,
                        rowNumber = null,
                        cells = document.rowCells(0),
                        header = true,
                        columnWidths = columnWidths,
                        gutterWidth = gutterWidth,
                        horizontalScroll = horizontalScroll,
                        colors = colors,
                        styles = styles,
                        onCellLongPress = onCellLongPress,
                        cellEditor = cellEditor,
                        menus = menus,
                    )
                }
            }
            val firstDataRow = if (hasHeader) 1 else 0
            items(count = rowCount - firstDataRow, key = { it + firstDataRow }) { index ->
                val row = index + firstDataRow
                CsvRowView(
                    row = row,
                    rowNumber = row + 1 - firstDataRow,
                    cells = document.rowCells(row),
                    header = false,
                    columnWidths = columnWidths,
                    gutterWidth = gutterWidth,
                    horizontalScroll = horizontalScroll,
                    colors = colors,
                    styles = styles,
                    onCellLongPress = onCellLongPress,
                    cellEditor = cellEditor,
                    menus = menus,
                )
            }
        }
    }
}

/**
 * The column letters of a table without a header row. Styled like the row-number gutter, as a
 * ruler around the table rather than as a header row. It is as high as the header row it
 * replaces, so that turning the header off or on moves no row borders, only their text.
 */
@Composable
private fun ColumnLetterBar(
    columnWidths: List<Dp>,
    gutterWidth: Dp,
    horizontalScroll: ScrollState,
    colors: CsvGridColors,
    styles: CsvGridStyles,
    menus: GridMenus,
) {
    val divider = colors.divider
    val selectedColumn = (menus.target as? GridMenuTarget.Column)?.column
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(GridRowHeight)
            .background(colors.headerBackground)
            .drawWithContent {
                drawContent()
                drawLine(divider, Offset(0f, size.height), Offset(size.width, size.height))
            },
    ) {
        CornerButton(gutterWidth = gutterWidth, divider = divider, menus = menus)
        Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
            columnWidths.forEachIndexed { column, width ->
                Box(
                    modifier = Modifier
                        .width(width)
                        .fillMaxHeight()
                        .drawBehind {
                            if (column == selectedColumn) drawRect(colors.selection)
                            drawLine(
                                divider,
                                Offset(size.width, 0f),
                                Offset(size.width, size.height)
                            )
                        }
                        .clickable { menus.open(GridMenuTarget.Column(column, LetterBarRow)) }
                        .testTag(CSV_GRID_COLUMN_LETTER_TAG + column),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(text = columnLetters(column), style = styles.gutter, maxLines = 1)
                    val columnMenu = menus.columnMenu
                    val target = menus.target
                    if (
                        columnMenu != null &&
                        target is GridMenuTarget.Column &&
                        target.column == column &&
                        target.anchorRow == LetterBarRow
                    ) {
                        TableDropdownMenu(onDismiss = menus.dismiss) { columnMenu(column, menus.dismiss) }
                    }
                }
            }
        }
    }
}

/** The spreadsheet name of column [index]: A to Z, then AA, AB and so on. */
internal fun columnLetters(index: Int): String {
    val builder = StringBuilder()
    var remaining = index + 1
    while (remaining > 0) {
        val digit = (remaining - 1) % 26
        builder.append('A' + digit)
        remaining = (remaining - 1) / 26
    }
    return builder.reverse().toString()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CsvRowView(
    row: Int,
    rowNumber: Int?,
    cells: List<String>,
    header: Boolean,
    columnWidths: List<Dp>,
    gutterWidth: Dp,
    horizontalScroll: ScrollState,
    colors: CsvGridColors,
    styles: CsvGridStyles,
    onCellLongPress: ((row: Int, column: Int) -> Unit)?,
    cellEditor: GridCellEditor?,
    menus: GridMenus,
) {
    val focusedColumn = cellEditor?.focusedCell?.takeIf { it.row == row }?.column
    val target = menus.target
    val rowSelected = target is GridMenuTarget.Row && target.row == row
    val selectedColumn = (target as? GridMenuTarget.Column)?.column
    val selection = colors.selection
    val textStyle = if (header) styles.header else styles.cell
    val gutterStyle = styles.gutter
    val divider = colors.divider
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(GridRowHeight)
            .background(if (header) colors.headerBackground else Color.Transparent)
            // Drawn over the children, because the gutter paints its own background.
            .drawWithContent {
                drawContent()
                drawLine(divider, Offset(0f, size.height), Offset(size.width, size.height))
            }
            .testTag(CSV_GRID_ROW_TAG + row),
    ) {
        if (header) {
            CornerButton(gutterWidth = gutterWidth, divider = divider, menus = menus)
        } else {
            Box(
                modifier = Modifier
                    .width(gutterWidth)
                    .fillMaxHeight()
                    .background(colors.headerBackground)
                    .drawBehind {
                        if (rowSelected) drawRect(selection)
                        drawLine(divider, Offset(size.width, 0f), Offset(size.width, size.height))
                    }
                    .then(
                        if (menus.rowMenu != null) {
                            Modifier.clickable { menus.open(GridMenuTarget.Row(row)) }
                        } else {
                            Modifier
                        },
                    )
                    .testTag(CSV_GRID_GUTTER_TAG + row)
                    .padding(horizontal = GutterPadding),
                contentAlignment = Alignment.Center,
            ) {
                if (rowNumber != null) {
                    BasicText(text = rowNumber.toString(), style = gutterStyle, maxLines = 1)
                }
                val rowMenu = menus.rowMenu
                if (rowMenu != null && rowSelected) {
                    TableDropdownMenu(onDismiss = menus.dismiss) { rowMenu(row, menus.dismiss) }
                }
            }
        }
        Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
            cells.forEachIndexed { column, value ->
                val width = columnWidths.getOrElse(column) { ColumnMinWidth }
                Box(
                    modifier = Modifier
                        .width(width)
                        .fillMaxHeight()
                        .drawBehind {
                            if (rowSelected || column == selectedColumn) drawRect(selection)
                            drawLine(
                                divider,
                                Offset(size.width, 0f),
                                Offset(size.width, size.height)
                            )
                            if (column == focusedColumn) {
                                val inset = FocusedBorderWidth.toPx() / 2
                                drawRect(
                                    color = colors.focusedBorder,
                                    topLeft = Offset(inset, inset),
                                    size = size.copy(
                                        width = size.width - inset * 2,
                                        height = size.height - inset * 2,
                                    ),
                                    style = Stroke(width = FocusedBorderWidth.toPx()),
                                )
                            }
                        }
                        .then(
                            if (onCellLongPress != null || cellEditor != null || menus.columnMenu != null) {
                                Modifier.combinedClickable(
                                    onClick = {
                                        if (header && menus.columnMenu != null) {
                                            menus.open(GridMenuTarget.Column(column, row))
                                        } else {
                                            cellEditor?.focusCell(CellRef(row, column))
                                        }
                                    },
                                    onLongClick = onCellLongPress?.let { { it(row, column) } },
                                )
                            } else {
                                Modifier
                            },
                        )
                        .semantics {
                            collectionItemInfo = CollectionItemInfo(row, 1, column, 1)
                            if (header) heading()
                        }
                        .padding(horizontal = CellPadding),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (cellEditor != null && column == focusedColumn) {
                        FocusedCellField(
                            editor = cellEditor,
                            textStyle = textStyle,
                            cursorColor = colors.text,
                        )
                    } else {
                        BasicText(
                            text = value.take(CellDisplayMaxChars),
                            style = textStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val columnMenu = menus.columnMenu
                    if (
                        columnMenu != null &&
                        target is GridMenuTarget.Column &&
                        target.column == column &&
                        target.anchorRow == row
                    ) {
                        TableDropdownMenu(onDismiss = menus.dismiss) { columnMenu(column, menus.dismiss) }
                    }
                }
            }
        }
    }
}

/**
 * The one text field of the table, in the focused cell. Single line: a value that holds a line
 * break keeps it, and the field shows it as a space. Enter and Tab move to the next cell, as in a
 * spreadsheet, and the undo keys act on the table rather than on the field.
 */
@Composable
private fun FocusedCellField(editor: GridCellEditor, textStyle: TextStyle, cursorColor: Color) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BasicTextField(
        state = editor.activeField,
        textStyle = textStyle,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        onKeyboardAction = { editor.moveFocus(CellMove.Next) },
        cursorBrush = SolidColor(cursorColor),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    event.key == Key.Enter || event.key == Key.NumPadEnter ->
                        editor.moveFocus(CellMove.Down)

                    event.key == Key.Tab -> editor.moveFocus(
                        if (event.isShiftPressed) CellMove.Previous else CellMove.Next,
                    )

                    event.isCtrlPressed && event.key == Key.Z ->
                        if (event.isShiftPressed) editor.redo() else editor.undo()

                    event.isCtrlPressed && event.key == Key.Y -> editor.redo()
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .testTag(CSV_GRID_CELL_FIELD_TAG),
    )
}

/**
 * The top-left corner above the row numbers: the header row's number cell, or the letter bar's
 * corner when the first row is not the header. It opens the [GridMenus.cornerMenu], which holds
 * the header setting only, so that no row action can delete or replace the header row.
 */
@Composable
private fun CornerButton(gutterWidth: Dp, divider: Color, menus: GridMenus) {
    val cornerMenu = menus.cornerMenu
    Box(
        modifier = Modifier
            .width(gutterWidth)
            .fillMaxHeight()
            .drawBehind {
                drawLine(divider, Offset(size.width, 0f), Offset(size.width, size.height))
            }
            .then(
                if (cornerMenu != null) {
                    Modifier.clickable { menus.open(GridMenuTarget.Corner) }
                } else {
                    Modifier
                },
            )
            .testTag(CSV_GRID_CORNER_TAG),
        contentAlignment = Alignment.Center,
    ) {
        if (cornerMenu != null) {
            // The browser icon has a top band, which stands for the header row.
            MegaIcon(
                imageVector = IconPack.Small.Thin.Outline.Browser,
                tint = IconColor.Secondary,
                contentDescription = CornerMenuDescription,
            )
            if (menus.target == GridMenuTarget.Corner) {
                TableDropdownMenu(onDismiss = menus.dismiss) { cornerMenu(menus.dismiss) }
            }
        }
    }
}

/** A row or a column whose menu is open. */
private sealed interface GridMenuTarget {
    data class Row(val row: Int) : GridMenuTarget

    /** The top-left corner, above the row numbers. */
    data object Corner : GridMenuTarget

    /** [anchorRow] is the row of the tapped cell, where the menu opens, or [LetterBarRow]. */
    data class Column(val column: Int, val anchorRow: Int) : GridMenuTarget
}

/** The open menu, if any, and the menus the grid was given. */
private class GridMenus(
    val target: GridMenuTarget?,
    val columnMenu: (@Composable (column: Int, onDismiss: () -> Unit) -> Unit)?,
    val rowMenu: (@Composable (row: Int, onDismiss: () -> Unit) -> Unit)?,
    val cornerMenu: (@Composable (onDismiss: () -> Unit) -> Unit)?,
    val open: (GridMenuTarget) -> Unit,
    val dismiss: () -> Unit,
)

/** Called inside the tapped cell's Box, so that the popup is anchored to that cell. */
@Composable
private fun TableDropdownMenu(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    DropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        shape = DSTokens.shapes.medium,
        containerColor = DSTokens.colors.background.surface1,
    ) {
        content()
    }
}

@Immutable
private data class CsvGridColors(
    val text: Color,
    val gutterText: Color,
    val headerBackground: Color,
    val divider: Color,
    val focusedBorder: Color,
    val selection: Color,
)

@Composable
private fun rememberCsvGridColors(): CsvGridColors = CsvGridColors(
    text = DSTokens.colors.text.primary,
    gutterText = DSTokens.colors.text.secondary,
    headerBackground = DSTokens.colors.background.surface1,
    divider = DSTokens.colors.border.strong,
    focusedBorder = DSTokens.colors.border.strongSelected,
    selection = DSTokens.colors.components.selectionControl.copy(alpha = SelectionAlpha),
)

@Immutable
private data class CsvGridStyles(
    val cell: TextStyle,
    val header: TextStyle,
    val gutter: TextStyle,
)

/** Built once per grid rather than once per visible row. */
@Composable
private fun rememberCsvGridStyles(colors: CsvGridColors): CsvGridStyles {
    val body = MaterialTheme.typography.bodyMedium
    val small = MaterialTheme.typography.bodySmall
    return remember(body, small, colors) {
        CsvGridStyles(
            cell = body.copy(color = colors.text),
            header = body.copy(color = colors.text, fontWeight = FontWeight.Bold),
            gutter = small.copy(
                color = colors.gutterText,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

/**
 * One width per column: the widest of the header cell and the longest sampled cells, laid out
 * with the styles the grid draws them with, plus the cell padding, clamped so that one long
 * value cannot take the whole screen. Measuring a few strings per column keeps the computation
 * cheap; the widths are computed again while the sample rows stream in and after every new parse.
 */
@Composable
private fun rememberColumnWidths(document: GridDocument, styles: CsvGridStyles): List<Dp> {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val columnCount = document.columnCount
    val sampleRows = minOf(document.rowCount, CsvColumnWidths.SAMPLE_ROWS)
    val hasHeader = document.firstRowIsHeader && document.rowCount > 0
    val generation = document.contentGeneration
    return remember(document, columnCount, sampleRows, hasHeader, generation, styles, textMeasurer, density) {
        val candidates = CsvColumnWidths.measurementCandidates(document, sampleRows)
        val header = if (hasHeader) document.rowCells(0) else emptyList()
        fun widthOf(text: String, style: TextStyle): Int = textMeasurer.measure(
            text = text.take(CellDisplayMaxChars),
            style = style,
            maxLines = 1,
            softWrap = false,
        ).size.width
        List(columnCount) { column ->
            var widestPx = 0
            header.getOrNull(column)?.takeIf { it.isNotEmpty() }?.let {
                widestPx = maxOf(widestPx, widthOf(it, styles.header))
            }
            candidates.getOrNull(column)?.forEach {
                widestPx = maxOf(widestPx, widthOf(it, styles.cell))
            }
            with(density) { (widestPx.toDp() + CellPadding * 2).coerceIn(ColumnMinWidth, ColumnMaxWidth) }
        }
    }
}

private fun gutterWidth(rowCount: Int): Dp {
    val digits = rowCount.coerceAtLeast(1).toString().length
    return (GutterDigitWidth * digits + GutterPadding * 2).coerceAtLeast(GutterMinWidth)
}

/**
 * Above this many columns a document row composes too many cells, because the cells of a row
 * are not lazy, so the file stays in plain text.
 */
const val CSV_GRID_MAX_COLUMNS = 1_000

private val GridRowHeight = 40.dp

/** [GridMenuTarget.Column.anchorRow] of a menu opened from the column letters. */
private const val LetterBarRow = -1
private val CellPadding = 8.dp
private val GutterPadding = 6.dp
private val GutterDigitWidth = 8.dp
private val GutterMinWidth = 36.dp
private val FocusedBorderWidth = 2.dp

/** The highlight of a row or column whose menu is open lets the cell text show through. */
private const val SelectionAlpha = 0.16f
private val ColumnMinWidth = 72.dp

/** A column wider than this would push every other column off a phone screen. */
private val ColumnMaxWidth = 240.dp

/** Same bottom padding as the plain text view, so the last row can scroll above the floating bottom bar. */
private val GridBottomContentPadding = 80.dp

/**
 * A cell shows one ellipsised line, but text layout still measures the whole string, so a very
 * long value is cut before layout to keep the main thread responsive, for the same reason that
 * the editor chunks text at 50k characters.
 */
private const val CellDisplayMaxChars = 500

// TODO Move the CSV table strings to strings_shared.xml and Weblate once the product team confirms the wording.
private const val CornerMenuDescription = "Header row options"
