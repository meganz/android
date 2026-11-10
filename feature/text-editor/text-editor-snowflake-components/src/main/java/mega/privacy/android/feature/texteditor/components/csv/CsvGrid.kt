package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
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

/** Test tag of the "Add row" button after the last row. */
const val CSV_GRID_ADD_ROW_TAG = "csv_grid:add_row"

/** Test tag of the "Add column" button after the last column. */
const val CSV_GRID_ADD_COLUMN_TAG = "csv_grid:add_column"

/** Test tag of a row number cell; the tag ends with the row index. */
const val CSV_GRID_GUTTER_TAG = "csv_grid:gutter:"

/**
 * A table of a [GridDocument]: one lazily composed row per document row, a sticky header row,
 * a row-number gutter, and one shared horizontal scroll for every row. Read-only unless a
 * [cellEditor] is given; then a tap on a cell edits it in place.
 *
 * Every row scrolls sideways with its own `horizontalScroll` on one shared state, without an
 * overscroll effect, because the stretch would move only the touched row away from the others.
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
 * @param onAddRow when given, an "Add row" button follows the last row
 * @param onAddColumn when given, an "Add column" button follows the last column, in the header
 *   row or the letter bar
 * @param searchMatch the current search match; the grid scrolls it into view on both axes and
 *   outlines it, without focusing it, so that the keyboard does not open
 * @param searchMatchRequest a change scrolls to [searchMatch] again, also when it is the same
 *   cell, for example when the user asks again for the only match
 * @param searchQuery the query of the search matches; the grid highlights it in the cell text,
 *   with a stronger colour in [searchMatch]. Empty highlights nothing
 * @param onLinkClick when given, the web and email links in the cells are underlined, and a tap
 *   on one calls it with the [CellLink.url] instead of the cell tap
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
    onAddRow: (() -> Unit)? = null,
    onAddColumn: (() -> Unit)? = null,
    searchMatch: CellRef? = null,
    searchMatchRequest: Int = 0,
    searchQuery: String = "",
    onLinkClick: ((url: String) -> Unit)? = null,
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
    val density = LocalDensity.current

    // The collector below outlives any one onTopRow lambda, so it reads the latest one.
    val currentOnTopRow by rememberUpdatedState(onTopRow)
    LaunchedEffect(lazyListState) {
        // The Add row item follows the last row, so its index is not a row.
        snapshotFlow {
            lazyListState.firstVisibleItemIndex.coerceAtMost((document.rowCount - 1).coerceAtLeast(0))
        }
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
    LaunchedEffect(searchMatch, searchMatchRequest) {
        val match = searchMatch ?: return@LaunchedEffect
        // Before the first layout, every row looks off screen and the viewport has no width.
        snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        scrollRowIntoView(lazyListState, match.row, hasHeader)
        val start = with(density) { columnWidths.take(match.column).sumOf { it.roundToPx() } }
        val width = with(density) { columnWidths.getOrNull(match.column)?.roundToPx() } ?: 0
        scrollColumnIntoView(horizontalScroll, start, width)
    }
    // Add column keeps the button on screen. The new column widens the rows, and a scroll after
    // that layout comes one frame late, so the rows show the button pushed off screen for one
    // frame. The rows therefore stay at the end of the scroll range while they are measured.
    var addColumnRequest by remember { mutableStateOf<AddColumnRequest?>(null) }
    val addColumn = onAddColumn?.let { add ->
        {
            addColumnRequest = AddColumnRequest(columnCount, horizontalScroll.maxValue)
            add()
        }
    }
    val pinToEnd: () -> Boolean = remember(document) {
        { addColumnRequest?.let { document.columnCount > it.columnCount } == true }
    }
    LaunchedEffect(addColumnRequest) {
        val request = addColumnRequest ?: return@LaunchedEffect
        // The column is added off the main thread, which takes long on a large file.
        val added = snapshotFlow { document.columnCount }.first { it != request.columnCount }
        if (added > request.columnCount) {
            // Columns that fit the screen do not change the scroll range.
            withTimeoutOrNull(AddColumnLayoutTimeoutMs) {
                snapshotFlow { horizontalScroll.maxValue }.first { it > request.maxScroll }
            }
        }
        addColumnRequest = null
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
                pinToEnd = pinToEnd,
                colors = colors,
                styles = styles,
                menus = menus,
                onAddColumn = addColumn,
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
                        pinToEnd = pinToEnd,
                        colors = colors,
                        styles = styles,
                        onCellLongPress = onCellLongPress,
                        cellEditor = cellEditor,
                        menus = menus,
                        onAddColumn = addColumn,
                        searchMatch = searchMatch,
                        searchQuery = searchQuery,
                        onLinkClick = onLinkClick,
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
                    pinToEnd = pinToEnd,
                    colors = colors,
                    styles = styles,
                    onCellLongPress = onCellLongPress,
                    cellEditor = cellEditor,
                    menus = menus,
                    onAddColumn = addColumn,
                    searchMatch = searchMatch,
                    searchQuery = searchQuery,
                    onLinkClick = onLinkClick,
                )
            }
            if (onAddRow != null) {
                item(key = AddRowKey) {
                    AddButton(
                        text = AddRowLabel,
                        onClick = onAddRow,
                        colors = colors,
                        styles = styles,
                        modifier = Modifier
                            .height(GridRowHeight)
                            .testTag(CSV_GRID_ADD_ROW_TAG),
                    )
                }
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
    pinToEnd: () -> Boolean,
    colors: CsvGridColors,
    styles: CsvGridStyles,
    menus: GridMenus,
    onAddColumn: (() -> Unit)?,
) {
    val divider = colors.divider
    val selectedColumn = (menus.target as? GridMenuTarget.Column)?.column
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(GridRowHeight),
    ) {
        CornerButton(gutterWidth = gutterWidth, colors = colors, menus = menus)
        Row(
            modifier = Modifier
                .pinScrollToEnd(horizontalScroll, pinToEnd)
                .horizontalScroll(horizontalScroll, overscrollEffect = null),
        ) {
            columnWidths.forEachIndexed { column, width ->
                Box(
                    modifier = Modifier
                        .width(width)
                        .fillMaxHeight()
                        .drawBehind {
                            drawRect(colors.headerBackground)
                            if (column == selectedColumn) drawRect(colors.selection)
                            drawCellLines(divider)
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
            if (onAddColumn != null) {
                AddColumnButton(onClick = onAddColumn, colors = colors, styles = styles)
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
    pinToEnd: () -> Boolean,
    colors: CsvGridColors,
    styles: CsvGridStyles,
    onCellLongPress: ((row: Int, column: Int) -> Unit)?,
    cellEditor: GridCellEditor?,
    menus: GridMenus,
    onAddColumn: (() -> Unit)?,
    searchMatch: CellRef?,
    searchQuery: String,
    onLinkClick: ((url: String) -> Unit)?,
) {
    val focusedColumn = cellEditor?.focusedCell?.takeIf { it.row == row }?.column
    val matchColumn = searchMatch?.takeIf { it.row == row }?.column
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
            .testTag(CSV_GRID_ROW_TAG + row),
    ) {
        if (header) {
            CornerButton(gutterWidth = gutterWidth, colors = colors, menus = menus)
        } else {
            Box(
                modifier = Modifier
                    .width(gutterWidth)
                    .fillMaxHeight()
                    .background(colors.headerBackground)
                    .drawBehind {
                        if (rowSelected) drawRect(selection)
                        drawCellLines(divider)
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
        Row(
            modifier = Modifier
                .pinScrollToEnd(horizontalScroll, pinToEnd)
                .horizontalScroll(horizontalScroll, overscrollEffect = null),
        ) {
            cells.forEachIndexed { column, value ->
                val width = columnWidths.getOrElse(column) { ColumnMinWidth }
                val linkTap = if (onLinkClick != null) remember { CellLinkTap() } else null
                Box(
                    modifier = Modifier
                        .width(width)
                        .fillMaxHeight()
                        .drawBehind {
                            if (header) drawRect(colors.headerBackground)
                            if (rowSelected || column == selectedColumn) drawRect(selection)
                            drawCellLines(divider)
                            if (column == focusedColumn || column == matchColumn) {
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
                            if (
                                onCellLongPress != null ||
                                cellEditor != null ||
                                menus.columnMenu != null ||
                                onLinkClick != null
                            ) {
                                Modifier.combinedClickable(
                                    onClick = {
                                        val url = linkTap?.takeUrl()
                                        if (url != null && onLinkClick != null) {
                                            onLinkClick(url)
                                        } else if (header && menus.columnMenu != null) {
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
                        val isMatch = column == matchColumn
                        val shown = value.take(CellDisplayMaxChars).let {
                            if (isMatch) {
                                rememberMatchSnippet(
                                    text = it,
                                    query = searchQuery,
                                    style = textStyle,
                                    maxWidth = width - CellPadding * 2,
                                )
                            } else {
                                it
                            }
                        }
                        val highlighted = highlightMatches(
                            text = shown,
                            query = searchQuery,
                            style = if (isMatch) styles.currentMatch else styles.otherMatch,
                        ).let { matches ->
                            if (linkTap == null) {
                                matches
                            } else {
                                linkTap.links = findCellLinks(shown)
                                withLinks(shown, matches, linkTap.links, styles.link)
                            }
                        }
                        // The String overload lays out faster, so plain cells use it.
                        if (highlighted == null) {
                            BasicText(
                                text = shown,
                                style = textStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            BasicText(
                                text = highlighted,
                                style = textStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = linkTap?.let { Modifier.trackLinkTaps(it) } ?: Modifier,
                                onTextLayout = { layout -> linkTap?.layout = layout },
                            )
                        }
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
            if (onAddColumn != null) {
                // Every row ends with a blank slot as wide as the button, so that all rows have the
                // same width and the shared horizontal scroll reaches the button.
                if (header) {
                    AddColumnButton(onClick = onAddColumn, colors = colors, styles = styles)
                } else {
                    Spacer(modifier = Modifier.width(AddColumnSlotWidth))
                }
            }
        }
    }
}

/**
 * [text] with every occurrence of [query], ignoring case, in [style].
 *
 * @return null when [text] does not contain [query], or when [query] is shorter than
 *   [CSV_SEARCH_MIN_QUERY_LENGTH], because [CsvSearch] does not find such a query either
 */
internal fun highlightMatches(text: String, query: String, style: SpanStyle): AnnotatedString? {
    if (query.length < CSV_SEARCH_MIN_QUERY_LENGTH) return null
    var start = text.indexOf(query, ignoreCase = true)
    if (start < 0) return null
    return buildAnnotatedString {
        append(text)
        while (start >= 0) {
            addStyle(style, start, start + query.length)
            start = text.indexOf(query, startIndex = start + query.length, ignoreCase = true)
        }
    }
}

/**
 * [highlighted], or [text] when it is null, with [links] in [style].
 *
 * @return null when [highlighted] is null and there are no [links]
 */
private fun withLinks(
    text: String,
    highlighted: AnnotatedString?,
    links: List<CellLink>,
    style: SpanStyle,
): AnnotatedString? {
    if (links.isEmpty()) return highlighted
    return AnnotatedString.Builder(highlighted ?: AnnotatedString(text)).apply {
        links.forEach { addStyle(style, it.start, it.end) }
    }.toAnnotatedString()
}

/**
 * The link under the last touch of a cell. The cell opens a link from its own click, rather than
 * from a [LinkAnnotation], because a link annotation takes the long press too, and a long press
 * on the cell must open the cell value.
 */
private class CellLinkTap {
    var links: List<CellLink> = emptyList()
    var layout: TextLayoutResult? = null
    var down: Offset? = null

    /** The address of the link under the last touch, if any. The touch is used once. */
    fun takeUrl(): String? {
        val position = down ?: return null
        down = null
        val layout = layout ?: return null
        val line = layout.getLineForVerticalPosition(position.y)
        if (position.x < layout.getLineLeft(line) || position.x > layout.getLineRight(line)) return null
        val offset = layout.getOffsetForPosition(position)
        return links.firstOrNull { offset >= it.start && offset < it.end }?.url
    }
}

/** Records where a touch on the text goes down, without taking the gesture from the cell. */
private fun Modifier.trackLinkTaps(linkTap: CellLinkTap): Modifier = pointerInput(linkTap) {
    awaitEachGesture {
        linkTap.down = awaitFirstDown(requireUnconsumed = false).position
    }
}

/**
 * The text of the current search match cell, so that the first occurrence of [query] shows. A
 * cell shows one line with an ellipsis, so an occurrence after a line break, or after the end of
 * the line that fits, is hidden. Then the text starts [MatchContextChars] before the occurrence,
 * after an ellipsis, but not before the line that holds it.
 *
 * @param fits true when the given start of [text], followed by an ellipsis, fits on one line
 */
internal fun matchSnippet(text: String, query: String, fits: (String) -> Boolean): String {
    if (query.length < CSV_SEARCH_MIN_QUERY_LENGTH) return text
    val start = text.indexOf(query, ignoreCase = true)
    if (start < 0) return text
    val lineStart = text.lastIndexOfAny(charArrayOf('\n', '\r'), startIndex = start - 1) + 1
    if (lineStart == 0 && fits(text.substring(0, start + query.length))) return text
    val from = maxOf(lineStart, start - MatchContextChars)
    return if (from == 0) text else MatchSnippetEllipsis + text.substring(from)
}

/** [matchSnippet] measured with the cell style; only the current match cell measures. */
@Composable
private fun rememberMatchSnippet(text: String, query: String, style: TextStyle, maxWidth: Dp): String {
    val textMeasurer = rememberTextMeasurer()
    val maxWidthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
    return remember(text, query, style, maxWidthPx, textMeasurer) {
        matchSnippet(text, query) { prefix ->
            textMeasurer.measure(
                text = prefix + MatchSnippetEllipsis,
                style = style,
                maxLines = 1,
                softWrap = false,
            ).size.width <= maxWidthPx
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
private fun CornerButton(gutterWidth: Dp, colors: CsvGridColors, menus: GridMenus) {
    val cornerMenu = menus.cornerMenu
    Box(
        modifier = Modifier
            .width(gutterWidth)
            .fillMaxHeight()
            .background(colors.headerBackground)
            .drawBehind { drawCellLines(colors.divider) }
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

/**
 * Scrolls the list so that [row] is fully visible, below the sticky header row when there is one
 * and above the bottom content padding, where the floating bars are. A visible row does not move.
 */
private suspend fun scrollRowIntoView(lazyListState: LazyListState, row: Int, hasHeader: Boolean) {
    val info = lazyListState.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == row }
    val header = info.visibleItemsInfo.firstOrNull { it.index == 0 }
    val top = if (hasHeader && row != 0 && header != null) header.offset + header.size else info.viewportStartOffset
    val bottom = info.viewportEndOffset - info.afterContentPadding
    if (item != null && item.offset >= top && item.offset + item.size <= bottom) return
    // The row above stays under the sticky header, so the match shows just below it.
    lazyListState.scrollToItem(if (hasHeader && row > 0) row - 1 else row)
}

/**
 * Scrolls the shared horizontal scroll so that the column from [start] px, [width] px wide, is
 * fully visible. A column wider than the viewport shows its start.
 */
private suspend fun scrollColumnIntoView(scrollState: ScrollState, start: Int, width: Int) {
    val viewport = scrollState.viewportSize
    if (viewport == 0) return
    val visibleStart = scrollState.value
    val target = when {
        start < visibleStart || width > viewport -> start
        start + width > visibleStart + viewport -> start + width - viewport
        else -> return
    }
    scrollState.scrollTo(target.coerceIn(0, scrollState.maxValue))
}

/**
 * The bottom and end lines of one cell. Each cell draws its own lines rather than each row drawing
 * one line across the screen, so that the table ends at its last column and the Add column button
 * after it is outside the table, as the Add row button is. The end is on the left in a
 * right-to-left layout, where the draw coordinates are not mirrored.
 */
private fun DrawScope.drawCellLines(divider: Color) {
    drawLine(divider, Offset(0f, size.height), Offset(size.width, size.height))
    val end = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width
    drawLine(divider, Offset(end, 0f), Offset(end, size.height))
}

/** The "Add column" button, in a slot as wide as the blank slot that ends every data row. */
@Composable
private fun AddColumnButton(onClick: () -> Unit, colors: CsvGridColors, styles: CsvGridStyles) {
    AddButton(
        text = AddColumnLabel,
        onClick = onClick,
        colors = colors,
        styles = styles,
        modifier = Modifier
            .width(AddColumnSlotWidth)
            .fillMaxHeight()
            .testTag(CSV_GRID_ADD_COLUMN_TAG),
    )
}

/** A text button with a plus icon, in the grid's own style. */
@Composable
private fun AddButton(
    text: String,
    onClick: () -> Unit,
    colors: CsvGridColors,
    styles: CsvGridStyles,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = CellPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = IconPack.Medium.Thin.Outline.Plus,
            contentDescription = null,
            tint = colors.gutterText,
            modifier = Modifier.size(AddIconSize),
        )
        Spacer(modifier = Modifier.width(AddIconSpacing))
        BasicText(
            text = text,
            style = styles.addButton,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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

/**
 * Scrolls [state] to its end each time the scrolled content is measured while [pinned] is true.
 * The scroll range of [state] is updated during measure, and the content is placed after this
 * node is told of the measure, so the content is placed at the new end in the same frame.
 * This node must come before the `horizontalScroll` that uses [state].
 */
private fun Modifier.pinScrollToEnd(state: ScrollState, pinned: () -> Boolean): Modifier =
    this then PinScrollToEndElement(state, pinned)

private data class PinScrollToEndElement(
    val state: ScrollState,
    val pinned: () -> Boolean,
) : ModifierNodeElement<PinScrollToEndNode>() {
    override fun create() = PinScrollToEndNode(state, pinned)

    override fun update(node: PinScrollToEndNode) {
        node.state = state
        node.pinned = pinned
    }
}

private class PinScrollToEndNode(
    var state: ScrollState,
    var pinned: () -> Boolean,
) : Modifier.Node(), LayoutAwareModifierNode {
    override fun onRemeasured(size: IntSize) {
        if (pinned() && state.value < state.maxValue) {
            state.dispatchRawDelta((state.maxValue - state.value).toFloat())
        }
    }
}

/** The column count and the scroll range when Add column was tapped. */
private data class AddColumnRequest(val columnCount: Int, val maxScroll: Int)

@Immutable
private data class CsvGridColors(
    val text: Color,
    val gutterText: Color,
    val headerBackground: Color,
    val divider: Color,
    val focusedBorder: Color,
    val selection: Color,
    val currentMatch: Color,
    val otherMatch: Color,
    val matchText: Color,
    val link: Color,
)

@Composable
private fun rememberCsvGridColors(): CsvGridColors = CsvGridColors(
    text = DSTokens.colors.text.primary,
    gutterText = DSTokens.colors.text.secondary,
    headerBackground = DSTokens.colors.background.surface1,
    divider = DSTokens.colors.border.strong,
    focusedBorder = DSTokens.colors.border.strongSelected,
    selection = DSTokens.colors.components.selectionControl.copy(alpha = SelectionAlpha),
    currentMatch = DSTokens.colors.support.warning,
    otherMatch = DSTokens.colors.notifications.notificationWarning,
    // The current match colour is light in both themes, so its text is dark in both themes.
    matchText = DSTokens.colors.text.onColorInverse,
    link = DSTokens.colors.link.primary,
)

@Immutable
private data class CsvGridStyles(
    val cell: TextStyle,
    val header: TextStyle,
    val gutter: TextStyle,
    val addButton: TextStyle,
    val currentMatch: SpanStyle,
    val otherMatch: SpanStyle,
    val link: SpanStyle,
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
            addButton = body.copy(color = colors.gutterText, fontWeight = FontWeight.Medium),
            currentMatch = SpanStyle(color = colors.matchText, background = colors.currentMatch),
            otherMatch = SpanStyle(background = colors.otherMatch),
            link = SpanStyle(color = colors.link, textDecoration = TextDecoration.Underline),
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

/** Key of the Add row item, which must not equal a row index key. */
private const val AddRowKey = "add_row"

/** Holds "Add column" with its icon at the cell padding. */
private val AddColumnSlotWidth = 136.dp
private val AddIconSize = 20.dp
private val AddIconSpacing = 4.dp

/** The layout of the wider rows follows the new column within a frame or two. */
private const val AddColumnLayoutTimeoutMs = 500L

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

/** Enough text before a match to show the word that holds it. */
private const val MatchContextChars = 8
private const val MatchSnippetEllipsis = "\u2026"

// TODO Move the CSV table strings to strings_shared.xml and Weblate once the product team confirms the wording.
private const val CornerMenuDescription = "Header row options"
private const val AddRowLabel = "Add row"
private const val AddColumnLabel = "Add column"
