package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvDocumentStateTest {

    private fun stateOf(vararg lines: String): CsvDocumentState =
        CsvDocumentState(CsvFixtures.parse(lines.toList()))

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
        assertThat(stateOf("a,b").firstRowIsHeader).isTrue()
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
    fun `test that the undo history keeps the last fifty edits`() {
        val underTest = stateOf("a")
        repeat(60) { index ->
            underTest.type(CellRef(0, 0), "v$index")
            underTest.commitActiveCell()
        }

        repeat(100) { underTest.undo() }

        assertThat(underTest.rowCells(0)).containsExactly("v9")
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
}
