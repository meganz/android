package mega.privacy.android.feature.texteditor.components.csv

/**
 * Writes a [CsvDocument] back to text.
 *
 * An unedited row is its source text, unchanged. An edited row is written with the document's
 * delimiter and minimal quoting: a field is quoted only when it contains the delimiter, a quote,
 * a line break, or leading or trailing whitespace, because that is the smallest change that every
 * RFC 4180 reader accepts. Rows are joined with `\n`, which is what the text editor writes for
 * every file, so a document whose rows are all unedited serializes to the text it was parsed from.
 */
object CsvSerializer {

    fun serialize(document: CsvDocument): String {
        val builder = StringBuilder()
        document.preamble?.let { builder.append(it) }
        document.rows.forEachIndexed { index, row ->
            if (index > 0 || document.preamble != null) builder.append('\n')
            appendRow(builder, row, document.delimiter)
        }
        return builder.toString()
    }

    /** The text of one row, as [serialize] writes it. */
    fun serializeRow(row: CsvRow, delimiter: Char): String =
        StringBuilder().also { appendRow(it, row, delimiter) }.toString()

    private fun appendRow(builder: StringBuilder, row: CsvRow, delimiter: Char) {
        when (row) {
            is CsvRow.Raw -> builder.append(row.source)
            is CsvRow.Edited -> row.cells.forEachIndexed { index, cell ->
                if (index > 0) builder.append(delimiter)
                appendField(builder, cell, delimiter)
            }
        }
    }

    private fun appendField(builder: StringBuilder, field: String, delimiter: Char) {
        if (!needsQuoting(field, delimiter)) {
            builder.append(field)
            return
        }
        builder.append('"')
        field.forEach { ch ->
            if (ch == '"') builder.append('"')
            builder.append(ch)
        }
        builder.append('"')
    }

    private fun needsQuoting(field: String, delimiter: Char): Boolean {
        if (field.isEmpty()) return false
        if (field.first().isWhitespace() || field.last().isWhitespace()) return true
        return field.any { it == delimiter || it == '"' || it == '\n' || it == '\r' }
    }
}
