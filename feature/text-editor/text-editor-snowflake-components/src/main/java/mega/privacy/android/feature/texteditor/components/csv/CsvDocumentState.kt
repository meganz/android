package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The CSV document as the grid observes it: the latest parser snapshot plus the per-row cell
 * cache that [GridDocument.rowCells] reads from. One instance is used in View and Edit mode.
 *
 * Editing replaces [document] with a copy that has one more [CsvRow.Edited] row per committed
 * cell. The previous documents are the undo history; the document last written to the file is
 * kept so that [isEdited] can compare against it.
 *
 * Cells of an unedited row are split from its source text on demand (see [CsvRow.Raw]), so the
 * cells of the rows the grid shows are cached by row index and validated against the row
 * instance, because a later parser snapshot or an edit replaces the instance.
 *
 * @param undoRowsBudget how many rewritten rows the undo history may hold in total; see [pushUndo]
 * @param computeDispatcher where a column insert or delete builds the new document, because it
 *   rewrites every row
 */
@Stable
class CsvDocumentState(
    initial: CsvParseResult,
    private val undoRowsBudget: Int = UNDO_REWRITTEN_ROWS_BUDGET,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : GridDocument, GridCellEditor {

    var document: CsvDocument by mutableStateOf(initial.document)
        private set

    /** Problems the parser recovered from; the screen shows the first one in a banner. */
    var diagnostics: List<CsvDiagnostic> by mutableStateOf(initial.diagnostics)
        private set

    /**
     * The "First row is header" setting. Row 0 is shown as the header only when the table also
     * has a row under it; see [firstRowIsHeader].
     */
    var headerRowEnabled: Boolean by mutableStateOf(true)

    /**
     * True when row 0 is shown as the header: the setting is on and the table has a row under it.
     * A one-row table, such as a new file, shows its row as data, because a header row has no row
     * menu to add rows from and is not edited with a tap.
     */
    override val firstRowIsHeader: Boolean
        get() = headerRowEnabled && canShowHeader

    /** False for a one-row table, because a header needs a row under it. */
    val canShowHeader: Boolean get() = rowCount > 1

    override var contentGeneration: Int by mutableIntStateOf(0)
        private set

    override var focusedCell: CellRef? by mutableStateOf(null)
        private set

    /**
     * True while a column insert or delete builds the new document, or while [whileBusy] runs.
     * The table must not take edits meanwhile, because the work reads the document from before
     * them.
     */
    var isBusy: Boolean by mutableStateOf(false)
        private set

    /**
     * Completes when the column edit in progress ends. It also identifies that edit, so that
     * [dropEditingState] can cancel it.
     */
    private var pendingColumnEdit: CompletableDeferred<Unit>? = null

    override val activeField = TextFieldState()

    /** The document as the file has it: the last parse or the last [markSaved]. */
    private var savedDocument: CsvDocument = initial.document

    // State lists, so that canUndo and canRedo are observed when the history changes.
    private val undoStack = mutableStateListOf<UndoEntry>()
    private val redoStack = mutableStateListOf<UndoEntry>()

    /** True when [undo] changes the table, including when it only commits the text being typed. */
    override val canUndo: Boolean
        get() = !isBusy && (undoStack.isNotEmpty() || hasUncommittedEdit())

    /** False while a cell holds text that is not committed, because typing ends the redo history. */
    override val canRedo: Boolean
        get() = !isBusy && redoStack.isNotEmpty() && !hasUncommittedEdit()

    /** True when the table has edits the file does not have, including the cell being edited. */
    val isEdited: Boolean
        get() = document !== savedDocument || hasUncommittedEdit()

    override val rowCount: Int get() = document.rows.size

    override val columnCount: Int get() = document.columnCount

    private val cellsCache = object : LinkedHashMap<Int, CachedCells>(ROW_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, CachedCells>): Boolean =
            size > ROW_CACHE_SIZE
    }

    /**
     * Applies the next parser snapshot. A snapshot from the same parser reuses the row instances of
     * the previous snapshot, so the identity of the first row shows whether the parse is new, and
     * only a new parse increments [contentGeneration].
     */
    fun replace(result: CsvParseResult) {
        val sameParse = result.document.rows.firstOrNull() === document.rows.firstOrNull()
        document = result.document
        savedDocument = result.document
        diagnostics = result.diagnostics
        if (!sameParse) {
            contentGeneration++
            dropEditingState()
        }
    }

    override fun focusCell(cell: CellRef) {
        commitActiveCell()
        focusedCell = cell
        activeField.setTextAndPlaceCursorAtEnd(cellText(cell))
    }

    override fun moveFocus(move: CellMove) {
        val current = focusedCell ?: return
        val lastRow = rowCount - 1
        val lastColumn = columnCount - 1
        val target = when (move) {
            CellMove.Next -> when {
                current.column < lastColumn -> current.copy(column = current.column + 1)
                current.row < lastRow -> CellRef(current.row + 1, 0)
                else -> current
            }

            CellMove.Previous -> when {
                current.column > 0 -> current.copy(column = current.column - 1)
                current.row > 0 -> CellRef(current.row - 1, lastColumn)
                else -> current
            }

            CellMove.Down -> current.copy(row = (current.row + 1).coerceAtMost(lastRow))
            CellMove.Up -> current.copy(row = (current.row - 1).coerceAtLeast(0))
        }
        focusCell(target)
    }

    /** Writes the text field into the focused cell. Returns false when the text did not change. */
    fun commitActiveCell(): Boolean {
        if (!hasUncommittedEdit()) return false
        val cell = focusedCell ?: return false
        pushUndo(rewrittenRows = 1)
        document = document.withCell(cell.row, cell.column, activeField.text.toString())
        return true
    }

    override fun clearFocus() {
        commitActiveCell()
        focusedCell = null
    }

    /** False for the last row, because the table always keeps one row. */
    val canDeleteRow: Boolean get() = rowCount > 1

    /** False for the last column, because the table always keeps one column. */
    val canDeleteColumn: Boolean get() = columnCount > 1

    /**
     * Inserts an empty row at [index], from 0 to [rowCount]. A row inserted above a first row that
     * is shown as data turns the header setting off, because the new empty row would otherwise
     * become the header and push the user's row down as data.
     */
    fun insertRow(index: Int) {
        if (index == 0 && !firstRowIsHeader) headerRowEnabled = false
        applyStructuralEdit(rewrittenRows = 1) { it.withRowInserted(index) }
    }

    fun deleteRow(index: Int) {
        if (canDeleteRow) applyStructuralEdit(rewrittenRows = 1) { it.withRowDeleted(index) }
    }

    /**
     * Inserts an empty row at [index], from 0 to [rowCount], and edits its first cell, so that the
     * user can type into it.
     */
    fun insertRowAndEdit(index: Int) {
        insertRow(index)
        focusCell(CellRef(index, 0))
    }

    /**
     * Inserts an empty column at [index], from 0 to [columnCount]. Returns false when the column
     * was not inserted, because another column edit was in progress or the edit was cancelled.
     */
    suspend fun insertColumn(index: Int): Boolean = applyColumnEdit { it.withColumnInserted(index) }

    suspend fun deleteColumn(index: Int): Boolean =
        canDeleteColumn && applyColumnEdit { it.withColumnDeleted(index) }

    /** Sets the cell at [cell] to [value] as one undo step, for example to rename a column. */
    fun setCell(cell: CellRef, value: String) {
        clearFocus()
        if (cellText(cell) == value) return
        pushUndo(rewrittenRows = 1)
        document = document.withCell(cell.row, cell.column, value)
    }

    /**
     * The values of column [column] from the first row to the last, one per line, or null when
     * the text is longer than [maxLength] characters. It stops at that length, so that a column of
     * a large file is not built only to be refused, and it reads one [document], so that it can
     * run off the main thread.
     */
    fun columnText(column: Int, maxLength: Int = Int.MAX_VALUE): String? {
        val document = document
        val text = StringBuilder()
        for (row in document.rows.indices) {
            if (row > 0) text.append('\n')
            text.append(document.cellsOf(row).getOrElse(column) { "" })
            if (text.length > maxLength) return null
        }
        return text.toString()
    }

    /**
     * Row [row] as the file has it, one CSV line or the lines of a multi-line record, or null when
     * the text is longer than [maxLength] characters. A row whose cells alone are longer is not
     * written out, and it reads one [document], so that it can run off the main thread.
     */
    fun rowText(row: Int, maxLength: Int = Int.MAX_VALUE): String? {
        val document = document
        val csvRow = document.rows[row]
        val shortestText = when (csvRow) {
            is CsvRow.Raw -> csvRow.source.length
            is CsvRow.Edited -> csvRow.cells.sumOf { it.length } + csvRow.cells.size - 1
        }
        if (shortestText > maxLength) return null
        return CsvSerializer.serializeRow(csvRow, document.delimiter).takeIf { it.length <= maxLength }
    }

    override fun undo() {
        commitActiveCell()
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.add(UndoEntry(document, previous.rewrittenRows))
        document = previous.document
        reloadActiveField()
    }

    override fun redo() {
        if (!canRedo) return
        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(UndoEntry(document, next.rewrittenRows))
        document = next.document
        reloadActiveField()
    }

    /**
     * Runs [block] with [isBusy] on, after the column edit in progress ends, so that the table
     * takes no edits while [block] reads the document, for example while it is written for a save.
     */
    suspend fun <T> whileBusy(block: suspend () -> T): T {
        pendingColumnEdit?.await()
        isBusy = true
        try {
            return block()
        } finally {
            isBusy = false
        }
    }

    /** The file now has [saved]; called after the table's text is written to the editor. */
    fun markSaved(saved: CsvDocument = document) {
        savedDocument = saved
    }

    /** Drops every edit the file does not have, and stops editing. */
    fun revertToSaved() {
        document = savedDocument
        dropEditingState()
    }

    override fun rowCells(row: Int): List<String> {
        val current = document.rows[row]
        val columns = document.columnCount
        cellsCache[row]?.let { cached ->
            if (cached.row === current && cached.columnCount == columns) return cached.cells
        }
        val cells = document.cellsOf(row)
        cellsCache[row] = CachedCells(current, columns, cells)
        return cells
    }

    /** The 0-based source line that row [row] starts on. */
    fun rowStartLine(row: Int): Int = document.rowStartLines.getOrElse(row) { 0 }

    /** The row that contains source line [line]: the last row that starts at or before it. */
    fun rowForLine(line: Int): Int {
        val starts = document.rowStartLines
        if (starts.isEmpty()) return 0
        var low = 0
        var high = starts.size - 1
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (starts[mid] <= line) low = mid else high = mid - 1
        }
        return low
    }

    private fun cellText(cell: CellRef): String = rowCells(cell.row).getOrElse(cell.column) { "" }

    private fun hasUncommittedEdit(): Boolean {
        val cell = focusedCell ?: return false
        if (cell.row >= rowCount) return false
        return activeField.text.toString() != cellText(cell)
    }

    /**
     * Stops editing before the rows or columns move, because the focused cell would then point at
     * another cell.
     */
    private fun applyStructuralEdit(rewrittenRows: Int, edit: (CsvDocument) -> CsvDocument) {
        clearFocus()
        pushUndo(rewrittenRows)
        document = edit(document)
    }

    /**
     * A column edit rewrites every row, which takes seconds on a large table, so the new document
     * is built on [computeDispatcher]. It is dropped when the document changed meanwhile or a new
     * parse or a revert cancelled it.
     */
    private suspend fun applyColumnEdit(edit: (CsvDocument) -> CsvDocument): Boolean {
        if (isBusy) return false
        clearFocus()
        val before = document
        val pending = CompletableDeferred<Unit>()
        pendingColumnEdit = pending
        isBusy = true
        try {
            val next = withContext(computeDispatcher) { edit(before) }
            if (pendingColumnEdit !== pending || document !== before) return false
            pushUndo(before.rows.size)
            document = next
            return true
        } finally {
            if (pendingColumnEdit === pending) {
                pendingColumnEdit = null
                isBusy = false
            }
            pending.complete(Unit)
        }
    }

    /**
     * Keeps [document] for undo before an edit that rewrites [rewrittenRows] rows. A column edit
     * rewrites every row, so its snapshot shares no row with the next one; the oldest entries are
     * dropped while the history holds more than [undoRowsBudget] rewritten rows or more than
     * [UNDO_LIMIT] entries. The newest entry is always kept, so that the last edit can be undone.
     */
    private fun pushUndo(rewrittenRows: Int) {
        undoStack.add(UndoEntry(document, rewrittenRows))
        var total = undoStack.sumOf { it.rewrittenRows.toLong() }
        while (undoStack.size > 1 && (undoStack.size > UNDO_LIMIT || total > undoRowsBudget)) {
            total -= undoStack.removeAt(0).rewrittenRows
        }
        redoStack.clear()
    }

    private fun reloadActiveField() {
        val cell = focusedCell ?: return
        if (cell.row >= rowCount || cell.column >= columnCount) {
            focusedCell = null
        } else {
            activeField.setTextAndPlaceCursorAtEnd(cellText(cell))
        }
    }

    private fun dropEditingState() {
        pendingColumnEdit = null
        isBusy = false
        focusedCell = null
        undoStack.clear()
        redoStack.clear()
    }

    /** A document kept for undo or redo, and how many rows the edit after it rewrote. */
    private class UndoEntry(val document: CsvDocument, val rewrittenRows: Int)

    private class CachedCells(val row: CsvRow, val columnCount: Int, val cells: List<String>)
}

/**
 * How many rows the cell cache holds; a screen shows far fewer, so scrolling back does not split
 * the same rows again.
 */
private const val ROW_CACHE_SIZE = 256

private const val UNDO_LIMIT = 20

/**
 * 10 column edits on a 100k-row table. Cell and row edits count 1 row each, so they keep all
 * [UNDO_LIMIT] steps on any table.
 */
private const val UNDO_REWRITTEN_ROWS_BUDGET = 1_000_000
