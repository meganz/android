package mega.privacy.android.feature.texteditor.presentation

import android.content.ClipData
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.dialogs.BasicInputDialog
import mega.android.core.ui.components.indicators.InfiniteProgressBarIndicator
import mega.privacy.android.feature.texteditor.components.TextEditorFastScrollbar
import mega.privacy.android.feature.texteditor.components.csv.CellRef
import mega.privacy.android.feature.texteditor.components.csv.CsvCellValueDialog
import mega.privacy.android.feature.texteditor.components.csv.CsvColumnAction
import mega.privacy.android.feature.texteditor.components.csv.CsvColumnMenuContent
import mega.privacy.android.feature.texteditor.components.csv.CsvCornerMenuContent
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.components.csv.CsvGrid
import mega.privacy.android.feature.texteditor.components.csv.CsvRowAction
import mega.privacy.android.feature.texteditor.components.csv.CsvRowMenuContent
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The CSV table as the text editor shows it: the parser's warning banner, the grid with its fast
 * scrollbar, the column and row menus, and the cell value dialog opened by a long press.
 *
 * @param editable true in Edit mode, where a tap on a cell edits it, the menus also rename,
 *   insert and delete, and Add row and Add column buttons end the table
 * @param isSaving true while the editor saves; the table then takes no edits, because the editor
 *   closes when the save completes
 * @param restoreLine a source line to scroll the table to once; the table maps it to its row
 * @param onTopLine reports the source line of the first visible row, so that Edit mode opens at
 *   that line
 * @param searchMatch the current search match, which the table scrolls to and outlines
 * @param searchMatchRequest a change scrolls to [searchMatch] again
 * @param searchQuery the query of the search matches, which the table highlights in the cells
 * @param onLinkClick opens a web link ("https://...") or an email link ("mailto:...") of a cell; links open in View mode only, because a tap in
 *   Edit mode edits the cell
 */
@Composable
internal fun CsvTableContent(
    state: CsvDocumentState,
    editable: Boolean,
    lazyListState: LazyListState,
    restoreLine: Int?,
    onRestoreConsumed: () -> Unit,
    onTopLine: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isSaving: Boolean = false,
    searchMatch: CellRef? = null,
    searchMatchRequest: Int = 0,
    searchQuery: String = "",
    onLinkClick: (url: String) -> Unit = {},
) {
    var warningDismissed by rememberSaveable { mutableStateOf(false) }
    // Saveable, so that an open dialog stays open after a configuration change; the table itself
    // is kept by the ViewModel.
    var cellDialog by rememberSaveable(stateSaver = NullableCellRefSaver) {
        mutableStateOf<CellRef?>(null)
    }
    var renameColumn by rememberSaveable { mutableStateOf<Int?>(null) }
    val clipboard = LocalClipboard.current
    val snackbarHostState = LocalSnackBarHostState.current
    val scope = rememberCoroutineScope()
    // The table takes no edits while a column insert or delete builds the new table, or while the
    // editor saves.
    val canEdit = editable && !state.isBusy && !isSaving
    // A new column is named first when it has a header cell; otherwise its first cell is edited.
    val insertColumn: (Int) -> Unit = { column ->
        scope.launch {
            if (!state.insertColumn(column)) return@launch
            if (state.firstRowIsHeader) {
                renameColumn = column
            } else {
                state.focusCell(CellRef(0, column))
            }
        }
    }
    // A column of a large file takes long to build, and clip data over the binder transaction
    // limit (1 MB) crashes the app, so the text is built off the main thread and capped.
    val copy: (buildText: () -> String?) -> Unit = { buildText ->
        scope.launch {
            val text = withContext(Dispatchers.Default) {
                buildText()?.takeIf { it.length <= CSV_CLIP_MAX_CHARS }
            }
            if (text == null) {
                snackbarHostState?.showSnackbar(CsvTooLargeToCopyMessage)
            } else {
                clipboard.setClipEntry(ClipData.newPlainText(CsvClipLabel, text).toClipEntry())
            }
        }
    }

    // The keyboard of a cell edit or of the search field covers the lower rows. The padding ends
    // the table above it, so that the focused cell and the search match scroll into view there.
    Column(modifier = modifier.imePadding()) {
        val diagnostic = state.diagnostics.firstOrNull()
        if (diagnostic != null && !warningDismissed) {
            CsvDiagnosticsBanner(
                diagnostic = diagnostic,
                onDismiss = { warningDismissed = true },
            )
        }
        Box(modifier = Modifier
            .fillMaxWidth()
            .weight(1f)) {
            CsvGrid(
                document = state,
                lazyListState = lazyListState,
                modifier = Modifier.fillMaxSize(),
                restoreRow = restoreLine?.let(state::rowForLine),
                onRestoreConsumed = onRestoreConsumed,
                onTopRow = { row -> onTopLine(state.rowStartLine(row)) },
                onCellLongPress = { row, column -> cellDialog = CellRef(row, column) },
                cellEditor = state.takeIf { canEdit },
                columnMenu = { column, onDismiss ->
                    CsvColumnMenuContent(
                        editable = canEdit,
                        canRename = state.firstRowIsHeader,
                        canDelete = state.canDeleteColumn,
                        onAction = { action ->
                            onDismiss()
                            when (action) {
                                CsvColumnAction.Rename -> renameColumn = column
                                CsvColumnAction.Copy -> copy {
                                    state.columnText(column, maxLength = CSV_CLIP_MAX_CHARS)
                                }

                                CsvColumnAction.InsertLeft -> insertColumn(column)
                                CsvColumnAction.InsertRight -> insertColumn(column + 1)
                                CsvColumnAction.Delete -> scope.launch { state.deleteColumn(column) }
                            }
                        },
                    )
                },
                rowMenu = { row, onDismiss ->
                    CsvRowMenuContent(
                        editable = canEdit,
                        canDelete = state.canDeleteRow,
                        onAction = { action ->
                            onDismiss()
                            when (action) {
                                CsvRowAction.Copy -> copy {
                                    state.rowText(row, maxLength = CSV_CLIP_MAX_CHARS)
                                }

                                CsvRowAction.InsertAbove -> state.insertRowAndEdit(row)
                                CsvRowAction.InsertBelow -> state.insertRowAndEdit(row + 1)
                                CsvRowAction.Delete -> state.deleteRow(row)
                            }
                        },
                    )
                },
                cornerMenu = { onDismiss ->
                    CsvCornerMenuContent(
                        firstRowIsHeader = state.firstRowIsHeader,
                        enabled = state.canShowHeader,
                        onToggleHeaderRow = {
                            onDismiss()
                            state.headerRowEnabled = !state.headerRowEnabled
                        },
                    )
                },
                // The add buttons stay while the table is busy and ignore taps then, because
                // removing them changes the size of the table, which then jumps.
                onAddRow = if (editable) {
                    { if (canEdit) state.insertRowAndEdit(state.rowCount) }
                } else {
                    null
                },
                onAddColumn = if (editable) {
                    { if (canEdit) insertColumn(state.columnCount) }
                } else {
                    null
                },
                searchMatch = searchMatch,
                searchMatchRequest = searchMatchRequest,
                searchQuery = searchQuery,
                onLinkClick = onLinkClick.takeUnless { editable },
            )
            TextEditorFastScrollbar(
                state = lazyListState,
                itemCount = state.rowCount,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .navigationBarsPadding()
                    .fillMaxHeight(),
                tooltipText = { row, _ -> CsvRowTooltipTemplate.format(row + 1) },
            )
            if (state.isBusy) {
                InfiniteProgressBarIndicator(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .testTag(CSV_TABLE_BUSY_INDICATOR_TAG),
                )
            }
        }
    }

    val dialog = cellDialog
    if (dialog != null && dialog.row < state.rowCount) {
        val (row, column) = dialog
        val headerName = if (state.firstRowIsHeader && row > 0) {
            state.rowCells(0).getOrNull(column)?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val value = state.rowCells(row).getOrElse(column) { "" }
        CsvCellValueDialog(
            title = headerName ?: CsvColumnTitleTemplate.format(column + 1),
            value = value,
            onCopy = { copy { value } },
            onDismiss = { cellDialog = null },
        )
    }

    val column = renameColumn
    if (column != null && column < state.columnCount && state.rowCount > 0) {
        CsvRenameColumnDialog(
            name = state.rowCells(0).getOrElse(column) { "" },
            onRename = { name ->
                renameColumn = null
                state.setCell(CellRef(0, column), name)
            },
            onDismiss = { renameColumn = null },
        )
    }
}

@Composable
private fun CsvRenameColumnDialog(
    name: String,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTextFieldState(initialText = name)
    BasicInputDialog(
        title = CsvColumnNameTitle,
        state = state,
        positiveButtonText = stringResource(sharedR.string.general_action_save),
        onPositiveButtonClicked = { onRename(state.text.toString()) },
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        capitalization = KeyboardCapitalization.Sentences,
        onDismiss = onDismiss,
        modifier = Modifier.testTag(CSV_RENAME_COLUMN_DIALOG_TAG),
    )
}

internal const val CSV_RENAME_COLUMN_DIALOG_TAG = "csv_table:rename_column_dialog"
internal const val CSV_TABLE_BUSY_INDICATOR_TAG = "csv_table:busy_indicator"

// TODO Move the CSV table strings to strings_shared.xml and Weblate once the product team confirms the wording.
private const val CsvRowTooltipTemplate = "Row %1\$d"
private const val CsvColumnTitleTemplate = "Column %1\$d"
private const val CsvColumnNameTitle = "Column name"
private const val CsvTooLargeToCopyMessage = "This is too large to copy."

/** 200 KB of UTF-16 text, well under the binder transaction limit that the clip data must pass. */
internal const val CSV_CLIP_MAX_CHARS = 100_000

/** Not shown to the user; it names the clip for the clipboard service only. */
private const val CsvClipLabel = "CSV"

private val NullableCellRefSaver = listSaver<CellRef?, Int>(
    save = { cell -> if (cell == null) emptyList() else listOf(cell.row, cell.column) },
    restore = { values -> if (values.size == 2) CellRef(values[0], values[1]) else null },
)
