package mega.privacy.android.feature.texteditor.components.csv

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/**
 * One record of a CSV document.
 *
 * A row that the user has not edited keeps its source text, so that the serializer can emit it
 * byte for byte and so that a large file costs no more memory than its lines: the parser hands
 * the streamed line string over by reference whenever the record is a single line. Cells of such
 * a row are split only when they are needed.
 */
sealed interface CsvRow {

    /** Number of fields in the row. */
    val fieldCount: Int

    /**
     * An unedited record.
     *
     * @property source the record text without its terminator; lines of a multi-line record are
     *   joined with `\n`
     * @property literalQuoteOffsets offsets in [source] of quote characters that the parser
     *   decided to read as text rather than as the start of a quoted field (runaway quote
     *   recovery), so that [cells] splits the row the way the parser counted it; null when none
     */
    class Raw(
        val source: String,
        override val fieldCount: Int,
        val literalQuoteOffsets: IntArray? = null,
    ) : CsvRow {

        /** Splits the record into its fields. */
        fun cells(delimiter: Char): List<String> {
            val offsets = literalQuoteOffsets
            val isLiteral: (Int) -> Boolean =
                if (offsets == null) { _ -> false } else { offset -> offsets.contains(offset) }
            val cells = ArrayList<String>(fieldCount)
            CsvRecordScanner.scan(
                text = source,
                delimiter = delimiter,
                state = CsvRecordScanner.State(),
                isLiteralQuote = isLiteral,
                collector = StringBuilder(),
            ) { cells.add(it) }
            return cells
        }
    }

    /** A record the user edited or inserted; it is re-serialized on save. */
    data class Edited(val cells: PersistentList<String>) : CsvRow {
        override val fieldCount: Int get() = cells.size
    }
}

/**
 * A parsed CSV document. Immutable, so it serves as the parser's progressive snapshot while a
 * file streams in and as the undo currency once the user edits.
 *
 * @property rows the records in file order
 * @property delimiter the field separator, sniffed from the content or given by a `sep=` line
 * @property columnCount the largest field count over all rows; a shorter row is padded with
 *   empty cells for display only, never in the file
 * @property preamble a `sep=` first line to re-emit verbatim before the rows, or null
 * @property rowStartLines the 0-based source line each row starts on; a quoted field can span
 *   lines, so this is not the row index. Parse-time information: it describes the text the rows
 *   were read from, not a document the user has edited since.
 */
class CsvDocument(
    val rows: PersistentList<CsvRow>,
    val delimiter: Char,
    val columnCount: Int,
    val preamble: String?,
    val rowStartLines: PersistentList<Int>,
) {

    /**
     * A copy with the cell at [row], [column] set to [value]. The row becomes [CsvRow.Edited] and
     * keeps the padding up to [columnCount], so the serializer writes every column of it; the
     * other rows, and so their source text, are shared with this document.
     */
    fun withCell(row: Int, column: Int, value: String): CsvDocument {
        val cells = cellsOf(row).toPersistentList().replacingAt(column, value)
        return copy(rows = rows.replacingAt(row, CsvRow.Edited(cells)))
    }

    /**
     * A copy with an empty row inserted at [index]. The other rows keep their source text. The new
     * row takes the start line of the row it pushes down, so that [rowStartLines] stays sorted
     * until the next parse.
     */
    fun withRowInserted(index: Int): CsvDocument {
        val startLine = rowStartLines.getOrElse(index) { rowStartLines.lastOrNull() ?: 0 }
        return copy(
            rows = rows.addingAt(index, CsvRow.Edited(List(columnCount) { "" }.toPersistentList())),
            rowStartLines = rowStartLines.addingAt(index.coerceAtMost(rowStartLines.size), startLine),
        )
    }

    /** A copy without row [index]. The other rows keep their source text. */
    fun withRowDeleted(index: Int): CsvDocument = copy(
        rows = rows.removingAt(index),
        rowStartLines = if (index < rowStartLines.size) rowStartLines.removingAt(index) else rowStartLines,
    )

    /**
     * A copy with an empty column inserted at [index]. Every row gets one more field, so every
     * row becomes [CsvRow.Edited]; a short row is padded up to [columnCount] first, so that the
     * new column lines up in the file.
     */
    fun withColumnInserted(index: Int): CsvDocument = copy(
        rows = mapRows { cells -> cells.addingAt(index, "") },
        columnCount = columnCount + 1,
    )

    /** A copy without column [index]. Every row becomes [CsvRow.Edited], as for an insert. */
    fun withColumnDeleted(index: Int): CsvDocument = copy(
        rows = mapRows { cells -> cells.removingAt(index) },
        columnCount = columnCount - 1,
    )

    /** Cells of row [index], padded with empty strings up to [columnCount]. */
    fun cellsOf(index: Int): List<String> {
        val cells = when (val row = rows[index]) {
            is CsvRow.Raw -> row.cells(delimiter)
            is CsvRow.Edited -> row.cells
        }
        if (cells.size >= columnCount) return cells
        return cells + List(columnCount - cells.size) { "" }
    }

    private fun mapRows(transform: (PersistentList<String>) -> PersistentList<String>): PersistentList<CsvRow> =
        rows.indices.map { CsvRow.Edited(transform(cellsOf(it).toPersistentList())) }.toPersistentList()

    private fun copy(
        rows: PersistentList<CsvRow> = this.rows,
        columnCount: Int = this.columnCount,
        rowStartLines: PersistentList<Int> = this.rowStartLines,
    ): CsvDocument = CsvDocument(
        rows = rows,
        delimiter = delimiter,
        columnCount = columnCount,
        preamble = preamble,
        rowStartLines = rowStartLines,
    )
}

/**
 * A problem the parser recovered from. [line] is the 0-based source line it was found on.
 */
sealed interface CsvDiagnostic {
    val line: Int

    /** A row has a different number of fields than the first row. Reported once, for the first such row. */
    data class InconsistentColumns(override val line: Int) : CsvDiagnostic

    /** A quoted field was still open at the end of the file. */
    data class UnclosedQuote(override val line: Int) : CsvDiagnostic

    /**
     * A quoted field ran past [CsvParser.maxQuotedFieldLines] lines, so its opening quote was
     * read as text and the lines after it were parsed again.
     */
    data class RunawayQuote(override val line: Int) : CsvDiagnostic
}

/** The parser's output so far: the document and the problems found while reading it. */
data class CsvParseResult(
    val document: CsvDocument,
    val diagnostics: List<CsvDiagnostic>,
)
