package mega.privacy.android.feature.texteditor.components.csv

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
}
