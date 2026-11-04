package mega.privacy.android.feature.texteditor.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import mega.privacy.android.feature.texteditor.components.TextEditorFastScrollbar
import mega.privacy.android.feature.texteditor.components.csv.CsvCellValueDialog
import mega.privacy.android.feature.texteditor.components.csv.CsvDocumentState
import mega.privacy.android.feature.texteditor.components.csv.CsvGrid

/**
 * The CSV table as the text editor shows it: the parser's warning banner, the grid with its fast
 * scrollbar, and the cell value dialog opened by a long press.
 *
 * @param editable true in Edit mode, where a tap on a cell edits it
 * @param restoreLine a source line to scroll the table to once; the table maps it to its row
 * @param onTopLine reports the source line of the first visible row, so that Edit mode opens at
 *   that line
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
) {
    var warningDismissed by rememberSaveable { mutableStateOf(false) }
    var cellDialog by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    // In Edit mode the keyboard covers the lower rows; the padding keeps the focused cell above it.
    Column(modifier = if (editable) modifier.imePadding() else modifier) {
        val diagnostic = state.diagnostics.firstOrNull()
        if (diagnostic != null && !warningDismissed) {
            CsvDiagnosticsBanner(
                diagnostic = diagnostic,
                onDismiss = { warningDismissed = true },
            )
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            CsvGrid(
                document = state,
                lazyListState = lazyListState,
                modifier = Modifier.fillMaxSize(),
                restoreRow = restoreLine?.let(state::rowForLine),
                onRestoreConsumed = onRestoreConsumed,
                onTopRow = { row -> onTopLine(state.rowStartLine(row)) },
                onCellLongPress = { row, column -> cellDialog = row to column },
                cellEditor = state.takeIf { editable },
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
        }
    }

    val dialog = cellDialog
    if (dialog != null && dialog.first < state.rowCount) {
        val (row, column) = dialog
        val headerName = if (state.firstRowIsHeader && row > 0) {
            state.rowCells(0).getOrNull(column)?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        CsvCellValueDialog(
            title = headerName ?: CsvColumnTitleTemplate.format(column + 1),
            value = state.rowCells(row).getOrElse(column) { "" },
            onDismiss = { cellDialog = null },
        )
    }
}

// TODO Move the CSV table strings to strings_shared.xml and Weblate once the product team confirms the wording.
private const val CsvRowTooltipTemplate = "Row %1\$d"
private const val CsvColumnTitleTemplate = "Column %1\$d"
