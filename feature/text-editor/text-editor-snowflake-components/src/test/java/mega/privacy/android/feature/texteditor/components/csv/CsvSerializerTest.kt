package mega.privacy.android.feature.texteditor.components.csv

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

class CsvSerializerTest {

    @ParameterizedTest
    @MethodSource("fixtures")
    fun `test that serialize returns the parsed lines unchanged for an unedited document read from a file`(
        name: String,
    ) {
        val lines = CsvFixtures.readerLines(CsvFixtures.load(name))

        val document = CsvFixtures.parse(lines, chunkSize = 2).document

        assertThat(CsvSerializer.serialize(document)).isEqualTo(lines.joinToString("\n"))
    }

    @ParameterizedTest
    @MethodSource("fixtures")
    fun `test that serialize returns the parsed lines unchanged for an unedited document read from streaming with CRLF`(
        name: String,
    ) {
        val lines = CsvFixtures.streamingLines(CsvFixtures.load(name).replace("\n", "\r\n"))

        val document = CsvFixtures.parse(lines, chunkSize = 3).document

        assertThat(CsvSerializer.serialize(document)).isEqualTo(lines.joinToString("\n"))
    }

    @Test
    fun `test that serialize writes an edited row with the document delimiter`() {
        val document = CsvFixtures.parse("a;b\n1;2\n").document
        val edited = CsvDocument(
            rows = document.rows.replacingAt(1, CsvRow.Edited(persistentListOf("x", "y"))),
            delimiter = document.delimiter,
            columnCount = document.columnCount,
            preamble = document.preamble,
            rowStartLines = document.rowStartLines,
        )

        assertThat(CsvSerializer.serialize(edited)).isEqualTo("a;b\nx;y")
    }

    @Test
    fun `test that serialize writes the preamble before the rows`() {
        val document = CsvFixtures.parse("sep=;\na;b\n").document
        val edited = CsvDocument(
            rows = document.rows.replacingAt(0, CsvRow.Edited(persistentListOf("c", "d"))),
            delimiter = document.delimiter,
            columnCount = document.columnCount,
            preamble = document.preamble,
            rowStartLines = document.rowStartLines,
        )

        assertThat(CsvSerializer.serialize(edited)).isEqualTo("sep=;\nc;d")
    }

    @Test
    fun `test that serializeRow quotes only the fields that need it`() {
        val row = CsvRow.Edited(
            persistentListOf(
                "plain",
                "has,delimiter",
                "has \"quote\"",
                "has\nnewline",
                "has\rreturn",
                " leading",
                "trailing ",
                "",
                "tab\tinside",
            )
        )

        assertThat(CsvSerializer.serializeRow(row, ',')).isEqualTo(
            "plain,\"has,delimiter\",\"has \"\"quote\"\"\",\"has\nnewline\",\"has\rreturn\"," +
                    "\" leading\",\"trailing \",,tab\tinside"
        )
    }

    @Test
    fun `test that serializeRow quotes a tab field when tab is the delimiter`() {
        val row = CsvRow.Edited(persistentListOf("a\tb", "c,d"))

        assertThat(CsvSerializer.serializeRow(row, '\t')).isEqualTo("\"a\tb\"\tc,d")
    }

    @Test
    fun `test that an edited row parses back to the same cells`() {
        val cells = listOf("a,b", "say \"hi\"", "two\nlines", " spaced ", "", "end")
        val row = CsvRow.Edited(persistentListOf(*cells.toTypedArray()))

        val text = CsvSerializer.serializeRow(row, ',')
        val document = CsvFixtures.parse(CsvFixtures.readerLines(text)).document

        assertThat(document.rows).hasSize(1)
        assertThat(document.cellsOf(0)).isEqualTo(cells)
    }

    companion object {
        @JvmStatic
        fun fixtures(): List<String> = CsvFixtures.all
    }
}
