package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import mega.android.core.ui.tokens.theme.DSTokens

/** Test tag of the grid's list; rows carry [CSV_GRID_ROW_TAG] + the row index. */
const val CSV_GRID_TAG = "csv_grid"
const val CSV_GRID_ROW_TAG = "csv_grid:row:"

/** Test tag of the text field in the focused cell. */
const val CSV_GRID_CELL_FIELD_TAG = "csv_grid:cell_field"

/**
 * A table of a [GridDocument]: one lazily composed row per document row, a sticky header row,
 * a row-number gutter, and one shared horizontal scroll for every row. Read-only unless a
 * [cellEditor] is given; then a tap on a cell edits it in place.
 *
 * Rows have a fixed height and cells show one line cut with an ellipsis, so that the list can
 * scroll to any row exactly and the fast scrollbar maps linearly to rows. The full value of a
 * cell is reached with a long press.
 *
 * Item index equals row index: the header, when shown, is item 0 and row 0.
 *
 * @param restoreRow a row to scroll to once (for example from Continue Where Left Off); the
 *   grid calls [onRestoreConsumed] after scrolling
 * @param onTopRow called with the first visible row whenever it changes
 * @param onCellLongPress called with the row and column of a long-pressed cell
 * @param cellEditor edits the cells; null keeps the table read-only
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
) {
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

    LazyColumn(
        state = lazyListState,
        contentPadding = PaddingValues(bottom = GridBottomContentPadding),
        modifier = modifier
            .fillMaxSize()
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
            )
        }
    }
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
) {
    val focusedColumn = cellEditor?.focusedCell?.takeIf { it.row == row }?.column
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
        Box(
            modifier = Modifier
                .width(gutterWidth)
                .fillMaxHeight()
                .background(colors.headerBackground)
                .drawBehind {
                    drawLine(divider, Offset(size.width, 0f), Offset(size.width, size.height))
                }
                .padding(horizontal = GutterPadding),
            contentAlignment = Alignment.Center,
        ) {
            if (rowNumber != null) {
                BasicText(text = rowNumber.toString(), style = gutterStyle, maxLines = 1)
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
                            drawLine(divider, Offset(size.width, 0f), Offset(size.width, size.height))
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
                            if (onCellLongPress != null || cellEditor != null) {
                                Modifier.combinedClickable(
                                    onClick = { cellEditor?.focusCell(CellRef(row, column)) },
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

@Immutable
private data class CsvGridColors(
    val text: Color,
    val gutterText: Color,
    val headerBackground: Color,
    val divider: Color,
    val focusedBorder: Color,
)

@Composable
private fun rememberCsvGridColors(): CsvGridColors = CsvGridColors(
    text = DSTokens.colors.text.primary,
    gutterText = DSTokens.colors.text.secondary,
    headerBackground = DSTokens.colors.background.surface1,
    divider = DSTokens.colors.border.strong,
    focusedBorder = DSTokens.colors.border.strongSelected,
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
private val CellPadding = 8.dp
private val GutterPadding = 6.dp
private val GutterDigitWidth = 8.dp
private val GutterMinWidth = 36.dp
private val FocusedBorderWidth = 2.dp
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
