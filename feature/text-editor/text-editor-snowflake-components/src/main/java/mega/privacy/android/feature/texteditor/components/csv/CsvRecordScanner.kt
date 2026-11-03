package mega.privacy.android.feature.texteditor.components.csv

/**
 * The one character loop that reads CSV text, shared by the parser (record boundaries and
 * field counts) and by [CsvRow.Raw.cells] (field values), so that a row is always split the way
 * it was counted.
 *
 * Rules, RFC 4180 read the way spreadsheet applications read it:
 * - a field is quoted only when its first character is a quote;
 * - inside a quoted field `""` is one quote character;
 * - inside a quoted field a lone quote closes the field only when the delimiter or the end of
 *   the line follows; any other lone quote is text, because exports that escape quotes with a
 *   backslash or write stray quotes are common and must not break the row;
 * - a quote inside an unquoted field is text;
 * - a `\r` that ends the text outside quotes is terminator residue, not data, because the
 *   streaming loader splits on `\n` only; inside quotes it is data.
 */
internal object CsvRecordScanner {

    /** Scanner state carried across the lines of one record. */
    class State {
        var inQuotes = false

        /** Number of delimiters seen outside quotes; the field count is one more. */
        var fieldCount = 0
        var atFieldStart = true

        /** Caller-defined id of the current [scan] call, recorded in [quoteOpenScanId]. */
        var scanId = 0

        /** Offset, in the text of the scan identified by [quoteOpenScanId], of the quote that opened the field still open. */
        var quoteOpenOffset = -1
        var quoteOpenScanId = -1

        fun reset() {
            inQuotes = false
            fieldCount = 0
            atFieldStart = true
            scanId = 0
            quoteOpenOffset = -1
            quoteOpenScanId = -1
        }
    }

    /**
     * Scans [text], continuing [state]. When [collector] is given, every completed field is
     * passed to [onField] (including the last one, when the scan ends outside quotes or at the
     * end of a record being split); when it is null only [State.fieldCount] is maintained.
     *
     * @param isLiteralQuote true for an offset whose quote must be read as text
     */
    inline fun scan(
        text: CharSequence,
        delimiter: Char,
        state: State,
        isLiteralQuote: (offset: Int) -> Boolean,
        collector: StringBuilder?,
        onField: (String) -> Unit,
    ) {
        val end = text.length
        var i = 0
        while (i < end) {
            val ch = text[i]
            if (state.inQuotes) {
                if (ch == '"') {
                    val next = i + 1
                    when {
                        next < end && text[next] == '"' -> {
                            collector?.append('"')
                            i += 2
                        }

                        next >= end || text[next] == delimiter || isLineEnd(text, next) -> {
                            state.inQuotes = false
                            state.quoteOpenOffset = -1
                            state.quoteOpenScanId = -1
                            i++
                        }

                        else -> {
                            collector?.append('"')
                            i++
                        }
                    }
                } else {
                    collector?.append(ch)
                    i++
                }
            } else {
                when {
                    ch == delimiter -> {
                        if (collector != null) {
                            onField(collector.toString())
                            collector.setLength(0)
                        }
                        state.fieldCount++
                        state.atFieldStart = true
                        i++
                    }

                    ch == '"' && state.atFieldStart && !isLiteralQuote(i) -> {
                        state.inQuotes = true
                        state.quoteOpenOffset = i
                        state.quoteOpenScanId = state.scanId
                        state.atFieldStart = false
                        i++
                    }

                    ch == '\r' && (i + 1 >= end || text[i + 1] == '\n') -> i++

                    else -> {
                        collector?.append(ch)
                        state.atFieldStart = false
                        i++
                    }
                }
            }
        }
        if (collector != null) {
            onField(collector.toString())
            collector.setLength(0)
        }
    }

    /** True when [offset] starts a line terminator (`\n`, or `\r` followed by `\n` or the end). */
    fun isLineEnd(text: CharSequence, offset: Int): Boolean {
        val ch = text[offset]
        if (ch == '\n') return true
        if (ch != '\r') return false
        val next = offset + 1
        return next >= text.length || text[next] == '\n'
    }
}
