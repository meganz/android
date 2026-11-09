package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.coroutines.CoroutineContext

class CsvDocumentStateTest {

    private fun stateOf(vararg lines: String): CsvDocumentState =
        CsvDocumentState(CsvFixtures.parse(lines.toList()), computeDispatcher = Dispatchers.Unconfined)

    @Test
    fun `test that rowCells pads a short row to the column count`() {
        val underTest = stateOf("a,b,c", "1")

        assertThat(underTest.rowCells(1)).containsExactly("1", "", "").inOrder()
    }

    @Test
    fun `test that rowCells returns the cached list for an unchanged row`() {
        val underTest = stateOf("a,b", "1,2")

        assertThat(underTest.rowCells(1)).isSameInstanceAs(underTest.rowCells(1))
    }

    @Test
    fun `test that replace keeps cached rows that the new snapshot still contains`() {
        val parser = CsvParser()
        val underTest = CsvDocumentState(parser.feed(listOf("a,b", "1,2")))
        val before = underTest.rowCells(1)

        underTest.replace(parser.feed(listOf("3,4")))

        assertThat(underTest.rowCount).isEqualTo(3)
        assertThat(underTest.rowCells(1)).isSameInstanceAs(before)
        assertThat(underTest.rowCells(2)).containsExactly("3", "4").inOrder()
    }

    @Test
    fun `test that replace re-pads cached rows when a wider row arrives`() {
        val parser = CsvParser()
        val underTest = CsvDocumentState(parser.feed(listOf("a,b")))
        underTest.rowCells(0)

        underTest.replace(parser.feed(listOf("1,2,3")))

        assertThat(underTest.columnCount).isEqualTo(3)
        assertThat(underTest.rowCells(0)).containsExactly("a", "b", "").inOrder()
    }

    @Test
    fun `test that replace keeps the content generation while the same parse streams in`() {
        val parser = CsvParser()
        val underTest = CsvDocumentState(parser.feed(listOf("a,b")))

        underTest.replace(parser.feed(listOf("1,2")))
        underTest.replace(parser.finish())

        assertThat(underTest.contentGeneration).isEqualTo(0)
    }

    @Test
    fun `test that replace bumps the content generation for a new parse`() {
        val underTest = CsvDocumentState(CsvFixtures.parse(listOf("a,b")))

        underTest.replace(CsvFixtures.parse(listOf("a,b", "1,2")))

        assertThat(underTest.contentGeneration).isEqualTo(1)
    }

    @Test
    fun `test that replace exposes the latest diagnostics`() {
        val parser = CsvParser()
        val underTest = CsvDocumentState(parser.feed(listOf("a,b")))

        underTest.replace(parser.feed(listOf("1,2,3")))

        assertThat(underTest.diagnostics).containsExactly(CsvDiagnostic.InconsistentColumns(1))
    }

    @Test
    fun `test that rowForLine returns the row that contains a line`() {
        val underTest = stateOf("a,b", "\"x", "y\",2", "3,4")

        assertThat(underTest.rowStartLine(1)).isEqualTo(1)
        assertThat(underTest.rowForLine(0)).isEqualTo(0)
        assertThat(underTest.rowForLine(1)).isEqualTo(1)
        assertThat(underTest.rowForLine(2)).isEqualTo(1)
        assertThat(underTest.rowForLine(3)).isEqualTo(2)
        assertThat(underTest.rowForLine(99)).isEqualTo(2)
    }

    @Test
    fun `test that rowForLine returns zero for an empty document`() {
        val underTest = CsvDocumentState(CsvFixtures.parse(emptyList()))

        assertThat(underTest.rowForLine(5)).isEqualTo(0)
    }

    @Test
    fun `test that the first row is a header by default`() {
        assertThat(stateOf("a,b", "1,2").firstRowIsHeader).isTrue()
    }

    @Test
    fun `test that a one-row table shows no header while the setting is on`() {
        val underTest = stateOf("a,b")

        assertThat(underTest.headerRowEnabled).isTrue()
        assertThat(underTest.canShowHeader).isFalse()
        assertThat(underTest.firstRowIsHeader).isFalse()
    }

    @Test
    fun `test that inserting a second row shows the first row as the header`() {
        val underTest = stateOf("a,b")

        underTest.insertRow(1)

        assertThat(underTest.firstRowIsHeader).isTrue()
    }

    @Test
    fun `test that inserting above a one-row table keeps the user's row as data`() {
        val underTest = stateOf("name,amount")

        underTest.insertRow(0)

        assertThat(underTest.firstRowIsHeader).isFalse()
        assertThat(underTest.headerRowEnabled).isFalse()
        assertThat(underTest.rowCells(1)).containsExactly("name", "amount").inOrder()
    }

    @Test
    fun `test that inserting above a shown header row keeps the header setting`() {
        val underTest = stateOf("a,b", "1,2")

        underTest.insertRow(0)

        assertThat(underTest.headerRowEnabled).isTrue()
        assertThat(underTest.firstRowIsHeader).isTrue()
    }

    @Test
    fun `test that deleting the last data row shows the header row as data`() {
        val underTest = stateOf("a,b", "1,2")

        underTest.deleteRow(1)

        assertThat(underTest.firstRowIsHeader).isFalse()
        assertThat(underTest.headerRowEnabled).isTrue()
    }

    private fun CsvDocumentState.type(cell: CellRef, text: String) {
        focusCell(cell)
        activeField.setTextAndPlaceCursorAtEnd(text)
    }

    @Test
    fun `test that focusCell loads the cell text into the field`() {
        val underTest = stateOf("a,b", "1,2")

        underTest.focusCell(CellRef(1, 1))

        assertThat(underTest.focusedCell).isEqualTo(CellRef(1, 1))
        assertThat(underTest.activeField.text.toString()).isEqualTo("2")
        assertThat(underTest.isEdited).isFalse()
    }

    @Test
    fun `test that commitActiveCell writes the field into the row and keeps the other rows raw`() {
        val underTest = stateOf("a,b", "1,2", "3,4")
        underTest.type(CellRef(1, 0), "x")

        assertThat(underTest.commitActiveCell()).isTrue()

        assertThat(underTest.rowCells(1)).containsExactly("x", "2").inOrder()
        assertThat(underTest.document.rows[1]).isInstanceOf(CsvRow.Edited::class.java)
        assertThat(underTest.document.rows[2]).isInstanceOf(CsvRow.Raw::class.java)
        assertThat(underTest.isEdited).isTrue()
    }

    @Test
    fun `test that commitActiveCell keeps the row raw when the text did not change`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.focusCell(CellRef(1, 0))

        assertThat(underTest.commitActiveCell()).isFalse()
        assertThat(underTest.document.rows[1]).isInstanceOf(CsvRow.Raw::class.java)
    }

    @Test
    fun `test that focusCell commits the previous cell`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")

        underTest.focusCell(CellRef(0, 1))

        assertThat(underTest.rowCells(1)).containsExactly("x", "2").inOrder()
        assertThat(underTest.activeField.text.toString()).isEqualTo("b")
    }

    @Test
    fun `test that a committed value keeps its line break`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 1), "two\nlines")

        underTest.clearFocus()

        assertThat(underTest.rowCells(1)).containsExactly("1", "two\nlines").inOrder()
        assertThat(CsvSerializer.serialize(underTest.document)).isEqualTo("a,b\n1,\"two\nlines\"")
    }

    @Test
    fun `test that editing a short row writes every column of it`() {
        val underTest = stateOf("a,b,c", "1")
        underTest.type(CellRef(1, 2), "z")

        underTest.clearFocus()

        assertThat(CsvSerializer.serialize(underTest.document)).isEqualTo("a,b,c\n1,,z")
    }

    @Test
    fun `test that moveFocus Next walks the columns and wraps to the next row`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.focusCell(CellRef(0, 1))

        underTest.moveFocus(CellMove.Next)
        assertThat(underTest.focusedCell).isEqualTo(CellRef(1, 0))

        underTest.moveFocus(CellMove.Next)
        underTest.moveFocus(CellMove.Next)
        assertThat(underTest.focusedCell).isEqualTo(CellRef(1, 1))
    }

    @Test
    fun `test that moveFocus Previous wraps to the end of the previous row`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.focusCell(CellRef(1, 0))

        underTest.moveFocus(CellMove.Previous)

        assertThat(underTest.focusedCell).isEqualTo(CellRef(0, 1))
    }

    @Test
    fun `test that moveFocus Down and Up stop at the first and last row`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.focusCell(CellRef(1, 1))

        underTest.moveFocus(CellMove.Down)
        assertThat(underTest.focusedCell).isEqualTo(CellRef(1, 1))

        underTest.moveFocus(CellMove.Up)
        underTest.moveFocus(CellMove.Up)
        assertThat(underTest.focusedCell).isEqualTo(CellRef(0, 1))
    }

    @Test
    fun `test that moveFocus commits the cell it leaves`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")

        underTest.moveFocus(CellMove.Next)

        assertThat(underTest.rowCells(1)).containsExactly("x", "2").inOrder()
    }

    @Test
    fun `test that undo restores the saved document and redo the edit`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")
        underTest.commitActiveCell()

        underTest.undo()
        assertThat(underTest.rowCells(1)).containsExactly("1", "2").inOrder()
        assertThat(underTest.activeField.text.toString()).isEqualTo("1")
        assertThat(underTest.isEdited).isFalse()

        underTest.redo()
        assertThat(underTest.rowCells(1)).containsExactly("x", "2").inOrder()
        assertThat(underTest.isEdited).isTrue()
    }

    @Test
    fun `test that undo commits the text being typed before stepping back`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")
        underTest.commitActiveCell()
        underTest.activeField.setTextAndPlaceCursorAtEnd("xy")

        underTest.undo()

        assertThat(underTest.rowCells(1)).containsExactly("x", "2").inOrder()
    }

    @Test
    fun `test that a new edit clears the redo history`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")
        underTest.commitActiveCell()
        underTest.undo()

        underTest.type(CellRef(1, 1), "y")
        underTest.commitActiveCell()
        underTest.redo()

        assertThat(underTest.rowCells(1)).containsExactly("1", "y").inOrder()
    }

    @Test
    fun `test that the undo history keeps the last twenty edits`() {
        val underTest = stateOf("a")
        repeat(30) { index ->
            underTest.type(CellRef(0, 0), "v$index")
            underTest.commitActiveCell()
        }

        repeat(100) { underTest.undo() }

        assertThat(underTest.rowCells(0)).containsExactly("v9")
    }

    /** Four rows, so that a column edit rewrites 4 rows. */
    private fun fourRowStateWithBudget(budget: Int) =
        CsvDocumentState(
            CsvFixtures.parse(listOf("a", "1", "2", "3")),
            undoRowsBudget = budget,
            computeDispatcher = Dispatchers.Unconfined,
        )

    @Test
    fun `test that the undo history drops the oldest column edits over the rows budget`() = runTest {
        val underTest = fourRowStateWithBudget(budget = 10)
        repeat(3) { underTest.insertColumn(underTest.columnCount) }

        repeat(10) { underTest.undo() }

        assertThat(underTest.columnCount).isEqualTo(2)
    }

    @Test
    fun `test that the undo history keeps the newest edit when it alone is over the rows budget`() = runTest {
        val underTest = fourRowStateWithBudget(budget = 2)
        underTest.insertColumn(1)
        underTest.insertColumn(2)

        underTest.undo()
        assertThat(underTest.columnCount).isEqualTo(2)
        assertThat(underTest.canUndo).isFalse()
    }

    @Test
    fun `test that cell edits after column edits drop the oldest entry over the rows budget`() = runTest {
        val underTest = fourRowStateWithBudget(budget = 10)
        underTest.insertColumn(1)
        underTest.insertColumn(2)
        repeat(3) { index ->
            underTest.type(CellRef(1, 0), "v$index")
            underTest.commitActiveCell()
        }

        repeat(10) { underTest.undo() }

        assertThat(underTest.columnCount).isEqualTo(2)
        assertThat(underTest.rowCells(1)[0]).isEqualTo("1")
    }

    @Test
    fun `test that redo applies again the steps that remain after the rows budget dropped one`() = runTest {
        val underTest = fourRowStateWithBudget(budget = 10)
        repeat(3) { underTest.insertColumn(underTest.columnCount) }
        repeat(10) { underTest.undo() }

        repeat(10) { underTest.redo() }

        assertThat(underTest.columnCount).isEqualTo(4)
        assertThat(underTest.canRedo).isFalse()
    }

    @Test
    fun `test that rowText returns null when the row is longer than maxLength`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.setCell(CellRef(1, 1), "22")

        assertThat(underTest.rowText(1, maxLength = 4)).isEqualTo("1,22")
        assertThat(underTest.rowText(1, maxLength = 3)).isNull()
        assertThat(underTest.rowText(0, maxLength = 2)).isNull()
    }

    @Test
    fun `test that columnText returns null when the column is longer than maxLength`() {
        val underTest = stateOf("name", "Alice", "Bob")

        assertThat(underTest.columnText(0, maxLength = 14)).isEqualTo("name\nAlice\nBob")
        assertThat(underTest.columnText(0, maxLength = 13)).isNull()
    }

    /** Runs column edits only when the test calls [runAll], so that a test sees the edit in progress. */
    private class PausedDispatcher : CoroutineDispatcher() {
        private val queue = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            queue.addLast(block)
        }

        fun runAll() {
            while (queue.isNotEmpty()) queue.removeFirst().run()
        }
    }

    private val columnEditDispatcher = PausedDispatcher()

    private fun stateWithPausedColumnEdits() =
        CsvDocumentState(
            CsvFixtures.parse(listOf("a,b", "1,2")),
            computeDispatcher = columnEditDispatcher,
        )

    @Test
    fun `test that a column edit makes the table busy until the new document is applied`() = runTest {
        val underTest = stateWithPausedColumnEdits()

        val insert = async { underTest.insertColumn(2) }
        runCurrent()
        assertThat(underTest.isBusy).isTrue()
        assertThat(underTest.canUndo).isFalse()

        columnEditDispatcher.runAll()
        assertThat(insert.await()).isTrue()
        assertThat(underTest.isBusy).isFalse()
        assertThat(underTest.columnCount).isEqualTo(3)
    }

    @Test
    fun `test that a second column edit is refused while one is in progress`() = runTest {
        val underTest = stateWithPausedColumnEdits()

        val first = async { underTest.insertColumn(2) }
        runCurrent()
        val second = underTest.deleteColumn(0)
        columnEditDispatcher.runAll()

        assertThat(second).isFalse()
        assertThat(first.await()).isTrue()
        assertThat(underTest.rowCells(0)).containsExactly("a", "b", "").inOrder()
    }

    @Test
    fun `test that revertToSaved cancels a column edit in progress`() = runTest {
        val underTest = stateWithPausedColumnEdits()

        val insert = async { underTest.insertColumn(2) }
        runCurrent()
        underTest.revertToSaved()
        columnEditDispatcher.runAll()

        assertThat(insert.await()).isFalse()
        assertThat(underTest.isBusy).isFalse()
        assertThat(underTest.columnCount).isEqualTo(2)
    }

    @Test
    fun `test that markSaved makes the current document the saved one`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")
        underTest.commitActiveCell()

        underTest.markSaved()

        assertThat(underTest.isEdited).isFalse()
    }

    @Test
    fun `test that revertToSaved drops the edits, the history and the focus`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")
        underTest.commitActiveCell()

        underTest.revertToSaved()
        underTest.redo()

        assertThat(underTest.rowCells(1)).containsExactly("1", "2").inOrder()
        assertThat(underTest.focusedCell).isNull()
        assertThat(underTest.isEdited).isFalse()
    }

    @Test
    fun `test that replace with a new parse drops the editing state`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")
        underTest.commitActiveCell()

        underTest.replace(CsvFixtures.parse(listOf("c,d")))

        assertThat(underTest.focusedCell).isNull()
        assertThat(underTest.isEdited).isFalse()
        assertThat(underTest.rowCells(0)).containsExactly("c", "d").inOrder()
    }

    private val CsvDocumentState.serialized: String
        get() = CsvSerializer.serialize(document)

    @Test
    fun `test that insertRow adds an empty row and keeps the other rows unedited`() {
        val underTest = stateOf("a;b", "x;\"q\"")

        underTest.insertRow(1)

        assertThat(underTest.serialized).isEqualTo("a;b\n;\nx;\"q\"")
        assertThat(underTest.document.rows[2]).isInstanceOf(CsvRow.Raw::class.java)
        assertThat(underTest.isEdited).isTrue()
    }

    @Test
    fun `test that insertRow below the last row appends a row`() {
        val underTest = stateOf("a,b", "1,2")

        underTest.insertRow(2)

        assertThat(underTest.rowCount).isEqualTo(3)
        assertThat(underTest.serialized).isEqualTo("a,b\n1,2\n,")
    }

    @Test
    fun `test that insertRow keeps the row start lines sorted`() {
        val underTest = stateOf("a", "1", "2")

        underTest.insertRow(1)
        underTest.insertRow(underTest.rowCount)

        assertThat(underTest.document.rowStartLines).containsExactly(0, 1, 1, 2, 2).inOrder()
        assertThat(underTest.rowForLine(2)).isEqualTo(4)
    }

    @Test
    fun `test that insertRowAndEdit at the end adds an empty last row and edits its first cell`() {
        val underTest = stateOf("a,b", "1,2")

        underTest.insertRowAndEdit(2)

        assertThat(underTest.rowCount).isEqualTo(3)
        assertThat(underTest.rowCells(2)).containsExactly("", "").inOrder()
        assertThat(underTest.focusedCell).isEqualTo(CellRef(2, 0))
    }

    @Test
    fun `test that insertRowAndEdit between rows edits the new row and keeps the rows below`() {
        val underTest = stateOf("a,b", "1,2", "3,4")

        underTest.insertRowAndEdit(1)

        assertThat(underTest.focusedCell).isEqualTo(CellRef(1, 0))
        assertThat(underTest.rowCells(2)).containsExactly("1", "2").inOrder()
    }

    @Test
    fun `test that undo removes a row inserted for editing in one step`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.insertRowAndEdit(2)

        underTest.undo()

        assertThat(underTest.rowCount).isEqualTo(2)
        assertThat(underTest.focusedCell).isNull()
    }

    @Test
    fun `test that deleteRow removes the row and its start line`() {
        val underTest = stateOf("a,b", "1,2", "3,4")

        underTest.deleteRow(1)

        assertThat(underTest.serialized).isEqualTo("a,b\n3,4")
        assertThat(underTest.document.rowStartLines).containsExactly(0, 2).inOrder()
    }

    @Test
    fun `test that deleteRow keeps the last row`() {
        val underTest = stateOf("a,b")

        underTest.deleteRow(0)

        assertThat(underTest.canDeleteRow).isFalse()
        assertThat(underTest.rowCount).isEqualTo(1)
        assertThat(underTest.isEdited).isFalse()
    }

    @Test
    fun `test that insertColumn adds an empty field to every row and pads short rows`() = runTest {
        val underTest = stateOf("a,b,c", "1")

        underTest.insertColumn(0)

        assertThat(underTest.columnCount).isEqualTo(4)
        assertThat(underTest.serialized).isEqualTo(",a,b,c\n,1,,")
    }

    @Test
    fun `test that insertColumn right of the last column appends a column`() = runTest {
        val underTest = stateOf("a,b", "1,2")

        underTest.insertColumn(2)

        assertThat(underTest.serialized).isEqualTo("a,b,\n1,2,")
        assertThat(underTest.rowCells(1)).containsExactly("1", "2", "").inOrder()
    }

    @Test
    fun `test that deleteColumn removes the field from every row`() = runTest {
        val underTest = stateOf("a,b,c", "1,2,3")

        underTest.deleteColumn(1)

        assertThat(underTest.columnCount).isEqualTo(2)
        assertThat(underTest.serialized).isEqualTo("a,c\n1,3")
    }

    @Test
    fun `test that deleteColumn keeps the last column`() = runTest {
        val underTest = stateOf("a", "1")

        underTest.deleteColumn(0)

        assertThat(underTest.canDeleteColumn).isFalse()
        assertThat(underTest.serialized).isEqualTo("a\n1")
    }

    @Test
    fun `test that a structural edit commits the focused cell and stops editing`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.type(CellRef(1, 0), "x")

        underTest.insertRow(0)

        assertThat(underTest.focusedCell).isNull()
        assertThat(underTest.rowCells(2)).containsExactly("x", "2").inOrder()
    }

    @Test
    fun `test that undo reverts a structural edit and redo applies it again`() = runTest {
        val underTest = stateOf("a,b", "1,2")
        underTest.deleteColumn(0)

        underTest.undo()
        assertThat(underTest.serialized).isEqualTo("a,b\n1,2")
        assertThat(underTest.columnCount).isEqualTo(2)

        underTest.redo()
        assertThat(underTest.serialized).isEqualTo("b\n2")
    }

    @Test
    fun `test that setCell renames a header as one undo step and stops editing`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.focusCell(CellRef(1, 0))

        underTest.setCell(CellRef(0, 1), "total")

        assertThat(underTest.rowCells(0)).containsExactly("a", "total").inOrder()
        assertThat(underTest.focusedCell).isNull()
        underTest.undo()
        assertThat(underTest.rowCells(0)).containsExactly("a", "b").inOrder()
    }

    @Test
    fun `test that setCell with the same value changes nothing`() {
        val underTest = stateOf("a,b", "1,2")

        underTest.setCell(CellRef(0, 0), "a")

        assertThat(underTest.isEdited).isFalse()
    }

    @Test
    fun `test that columnText returns the column values one per line`() {
        val underTest = stateOf("a,b", "1", "3,4")

        assertThat(underTest.columnText(1)).isEqualTo("b\n\n4")
    }

    @Test
    fun `test that rowText returns the row as the file has it`() {
        val underTest = stateOf("a;b", "\"x;y\";2")

        assertThat(underTest.rowText(1)).isEqualTo("\"x;y\";2")
    }

    @Test
    fun `test that canUndo and canRedo are false for a fresh table`() {
        val underTest = stateOf("a,b", "1,2")

        assertThat(underTest.canUndo).isFalse()
        assertThat(underTest.canRedo).isFalse()
    }

    @Test
    fun `test that canUndo is true while a cell holds text that is not committed`() {
        val underTest = stateOf("a,b", "1,2")

        underTest.type(CellRef(1, 0), "x")

        assertThat(underTest.canUndo).isTrue()
    }

    @Test
    fun `test that canUndo follows the history and canRedo follows the undone steps`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.insertRow(2)
        assertThat(underTest.canUndo).isTrue()

        underTest.undo()

        assertThat(underTest.canUndo).isFalse()
        assertThat(underTest.canRedo).isTrue()
    }

    @Test
    fun `test that a new edit ends canRedo`() = runTest {
        val underTest = stateOf("a,b", "1,2")
        underTest.insertRow(2)
        underTest.undo()

        underTest.insertColumn(2)

        assertThat(underTest.canRedo).isFalse()
    }

    @Test
    fun `test that redo is ignored while a cell holds text that is not committed`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.insertRow(2)
        underTest.undo()
        underTest.type(CellRef(1, 0), "x")

        assertThat(underTest.canRedo).isFalse()
        underTest.redo()

        assertThat(underTest.rowCount).isEqualTo(2)
        assertThat(underTest.activeField.text.toString()).isEqualTo("x")
    }

    @Test
    fun `test that revertToSaved and a new parse end the history`() {
        val underTest = stateOf("a,b", "1,2")
        underTest.insertRow(2)
        underTest.undo()
        underTest.insertRow(2)

        underTest.revertToSaved()
        assertThat(underTest.canUndo).isFalse()
        assertThat(underTest.canRedo).isFalse()

        underTest.insertRow(2)
        underTest.replace(CsvFixtures.parse(listOf("c,d")))
        assertThat(underTest.canUndo).isFalse()
    }
}
