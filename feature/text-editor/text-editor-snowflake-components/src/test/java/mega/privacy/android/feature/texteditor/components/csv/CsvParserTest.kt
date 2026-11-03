package mega.privacy.android.feature.texteditor.components.csv

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.texteditor.components.csv.CsvFixtures.allCells
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CsvParserTest {

    @Test
    fun `test that feed splits simple rows into cells`() {
        val document = CsvFixtures.parse("a,b,c\n1,2,3\n").document

        assertThat(document.allCells()).containsExactly(
            listOf("a", "b", "c"),
            listOf("1", "2", "3"),
        ).inOrder()
        assertThat(document.columnCount).isEqualTo(3)
        assertThat(document.delimiter).isEqualTo(',')
        assertThat(document.rowStartLines).containsExactly(0, 1).inOrder()
    }

    @Test
    fun `test that feed keeps the streamed line string by reference for a single line record`() {
        val line = "1,2,3"
        val document = CsvFixtures.parse(listOf("a,b,c", line)).document

        assertThat((document.rows[1] as CsvRow.Raw).source).isSameInstanceAs(line)
    }

    @Test
    fun `test that feed reads a delimiter inside quotes as text`() {
        val document = CsvFixtures.parse(CsvFixtures.load("comma_in_quotes.csv")).document

        assertThat(document.cellsOf(1)).containsExactly(
            "John", "Doe", "120 any st.", "Anytown, WW", "08123",
        ).inOrder()
    }

    @Test
    fun `test that feed reads a doubled quote as one quote`() {
        val document = CsvFixtures.parse(CsvFixtures.load("escaped_quotes.csv")).document

        assertThat(document.cellsOf(1)).containsExactly("1", "ha \"ha\" ha").inOrder()
    }

    @Test
    fun `test that feed joins the lines of a quoted field that spans lines`() {
        val document = CsvFixtures.parse(CsvFixtures.load("newlines.csv")).document

        assertThat(document.allCells()).containsExactly(
            listOf("a", "b", "c"),
            listOf("1", "2", "3"),
            listOf("Once upon\na time", "5", "6"),
            listOf("7", "8", "9"),
        ).inOrder()
        assertThat(document.rowStartLines).containsExactly(0, 1, 2, 4).inOrder()
        assertThat((document.rows[2] as CsvRow.Raw).source).isEqualTo("\"Once upon\na time\",5,6")
    }

    @Test
    fun `test that feed reads doubled quotes inside a multi line field`() {
        val document = CsvFixtures.parse(CsvFixtures.load("quotes_and_newlines.csv")).document

        assertThat(document.cellsOf(1)).containsExactly("1", "ha\n\"ha\"\nha").inOrder()
        assertThat(document.cellsOf(2)).containsExactly("3", "4").inOrder()
    }

    @Test
    fun `test that feed gives the same result for every chunk size`() {
        val lines = CsvFixtures.readerLines(CsvFixtures.load("quotes_and_newlines.csv"))
        val whole = CsvFixtures.parse(lines).document

        for (chunkSize in 1..lines.size) {
            val chunked = CsvFixtures.parse(lines, chunkSize = chunkSize).document
            assertThat(chunked.allCells()).isEqualTo(whole.allCells())
            assertThat(chunked.rowStartLines).isEqualTo(whole.rowStartLines)
            assertThat(chunked.delimiter).isEqualTo(whole.delimiter)
        }
    }

    @Test
    fun `test that feed returns the rows read so far before finish`() {
        val parser = CsvParser()

        val first = parser.feed(listOf("a,b", "1,2"))
        val second = parser.feed(listOf("3,4"))

        assertThat(first.document.rows).hasSize(2)
        assertThat(second.document.rows).hasSize(3)
        assertThat(first.document.rows).hasSize(2)
    }

    @Test
    fun `test that feed strips a trailing carriage return outside quotes and keeps it inside`() {
        val lines = CsvFixtures.streamingLines("a,b\r\n1,\"x\r\ny\"\r\n")
        val document = CsvFixtures.parse(lines).document

        assertThat(document.cellsOf(0)).containsExactly("a", "b").inOrder()
        assertThat(document.cellsOf(1)).containsExactly("1", "x\r\ny").inOrder()
        assertThat((document.rows[0] as CsvRow.Raw).source).isEqualTo("a,b\r")
    }

    @Test
    fun `test that feed uses a sep first line as the delimiter and keeps it as preamble`() {
        val document = CsvFixtures.parse(CsvFixtures.load("semicolon_with_sep_hint.csv")).document

        assertThat(document.preamble).isEqualTo("sep=;")
        assertThat(document.delimiter).isEqualTo(';')
        assertThat(document.allCells()).containsExactly(
            listOf("name", "amount", "note"),
            listOf("Müller", "1,5", "a;b"),
            listOf("Dupont", "2,25", ""),
        ).inOrder()
        assertThat(document.rowStartLines).containsExactly(1, 2, 3).inOrder()
    }

    @Test
    fun `test that feed does not read a header cell named sep as a hint`() {
        val document = CsvFixtures.parse("sep=a\n1\n").document

        assertThat(document.preamble).isNull()
        assertThat(document.cellsOf(0)).containsExactly("sep=a")
    }

    @Test
    fun `test that feed sniffs a tab delimiter`() {
        val document = CsvFixtures.parse(CsvFixtures.load("tab.tsv")).document

        assertThat(document.delimiter).isEqualTo('\t')
        assertThat(document.allCells()).containsExactly(
            listOf("a", "b", "c"),
            listOf("1", "2,5", "3"),
            listOf("x\ty", "5", "6"),
        ).inOrder()
    }

    @Test
    fun `test that feed pads short rows for display and reports inconsistent columns once`() {
        val result = CsvFixtures.parse(CsvFixtures.load("ragged.csv"))

        assertThat(result.document.columnCount).isEqualTo(4)
        assertThat(result.document.allCells()).containsExactly(
            listOf("a", "b", "c", ""),
            listOf("1", "2", "", ""),
            listOf("3", "4", "5", "6"),
            listOf("", "", "", ""),
            listOf("7", "8", "9", ""),
        ).inOrder()
        assertThat(result.document.rows[1].fieldCount).isEqualTo(2)
        assertThat(result.diagnostics).containsExactly(CsvDiagnostic.InconsistentColumns(1))
    }

    @Test
    fun `test that feed reads stray quotes as text`() {
        val document = CsvFixtures.parse(CsvFixtures.load("stray_quotes.csv")).document

        assertThat(document.allCells()).containsExactly(
            listOf("a", "b", "c"),
            listOf("x\\\"y", "2", "3"),
            listOf("4", "5\"6", "7"),
            listOf(" \"not quoted\"", "8", "9"),
            listOf("", "10", "11"),
        ).inOrder()
    }

    @Test
    fun `test that feed keeps whitespace in fields`() {
        val document = CsvFixtures.parse(CsvFixtures.load("whitespace.csv")).document

        assertThat(document.allCells()).containsExactly(
            listOf("a", " b ", "c"),
            listOf(" 1", "2 ", "  3  "),
            listOf("", "", ""),
            listOf("x", "y", ""),
        ).inOrder()
    }

    @Test
    fun `test that finish reports a quote left open at the end of the file`() {
        val result = CsvFixtures.parse(CsvFixtures.load("unclosed_quote.csv"))

        assertThat(result.diagnostics).containsExactly(CsvDiagnostic.UnclosedQuote(1))
        assertThat(result.document.allCells()).containsExactly(
            listOf("a", "b"),
            listOf("1", "never closed\n2,3"),
        ).inOrder()
    }

    @Test
    fun `test that feed reads a runaway quote as text and parses the lines after it again`() {
        val lines = listOf("a,\"b", "c,d", "e,f", "g,h", "i,j")

        val result = CsvFixtures.parse(lines, maxQuotedFieldLines = 2)

        assertThat(result.diagnostics).containsExactly(CsvDiagnostic.RunawayQuote(0))
        assertThat(result.document.allCells()).containsExactly(
            listOf("a", "\"b"),
            listOf("c", "d"),
            listOf("e", "f"),
            listOf("g", "h"),
            listOf("i", "j"),
        ).inOrder()
        assertThat(result.document.rowStartLines).containsExactly(0, 1, 2, 3, 4).inOrder()
    }

    @Test
    fun `test that feed recovers from several runaway quotes in a row`() {
        val lines = listOf("\"a", "\"b", "\"c", "d", "e", "f", "g")

        val result = CsvFixtures.parse(lines, maxQuotedFieldLines = 2)

        assertThat(result.document.allCells().flatten()).containsExactly(
            "\"a", "\"b", "\"c", "d", "e", "f", "g",
        ).inOrder()
        assertThat(result.diagnostics.map { it.line }).containsExactly(0, 1, 2).inOrder()
    }

    @Test
    fun `test that feed keeps a runaway quote as text when the row is split again`() {
        val lines = listOf("x,\"y", "1,2", "3,4", "5,6")

        val document = CsvFixtures.parse(lines, maxQuotedFieldLines = 1).document

        assertThat(document.rows[0].fieldCount).isEqualTo(2)
        assertThat(document.cellsOf(0)).containsExactly("x", "\"y").inOrder()
    }

    @Test
    fun `test that feed reads a quoted field spanning the allowed lines without recovery`() {
        val lines = listOf("\"a", "b", "c\",d")

        val result = CsvFixtures.parse(lines, maxQuotedFieldLines = 3)

        assertThat(result.diagnostics).isEmpty()
        assertThat(result.document.cellsOf(0)).containsExactly("a\nb\nc", "d").inOrder()
    }

    @Test
    fun `test that feed reads a header only file as one row`() {
        val document = CsvFixtures.parse(CsvFixtures.load("header_only.csv")).document

        assertThat(document.rows).hasSize(1)
        assertThat(document.columnCount).isEqualTo(3)
    }

    @Test
    fun `test that finish returns an empty document when nothing was fed`() {
        val result = CsvFixtures.parse(emptyList())

        assertThat(result.document.rows).isEmpty()
        assertThat(result.document.columnCount).isEqualTo(0)
        assertThat(result.document.delimiter).isEqualTo(',')
        assertThat(result.diagnostics).isEmpty()
    }

    @Test
    fun `test that feed reads a file without delimiters as one column`() {
        val document = CsvFixtures.parse(listOf("alpha", "beta", "")).document

        assertThat(document.columnCount).isEqualTo(1)
        assertThat(document.allCells()).containsExactly(
            listOf("alpha"), listOf("beta"), listOf(""),
        ).inOrder()
    }

    @Test
    fun `test that feed throws after finish`() {
        val parser = CsvParser()
        parser.finish()

        assertThrows<IllegalStateException> { parser.feed(listOf("a")) }
    }

    @Test
    fun `test that finish is idempotent`() {
        val parser = CsvParser()
        parser.feed(listOf("a,\"b"))

        val first = parser.finish()
        val second = parser.finish()

        assertThat(second.document.rows).hasSize(first.document.rows.size)
        assertThat(second.diagnostics).isEqualTo(first.diagnostics)
    }
}
