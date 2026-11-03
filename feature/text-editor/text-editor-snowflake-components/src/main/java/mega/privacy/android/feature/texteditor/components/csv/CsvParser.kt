package mega.privacy.android.feature.texteditor.components.csv

import kotlinx.collections.immutable.persistentListOf

/**
 * Reads CSV text line by line into a [CsvDocument], so that the text editor can feed it each
 * chunk of lines as the file streams in and show the rows read so far.
 *
 * The parser never fails. A quoted field may span lines (a record then covers several source
 * lines); one that runs past [maxQuotedFieldLines] lines is treated as a stray quote: the quote
 * is read as text, the lines after it are read again, and a [CsvDiagnostic.RunawayQuote] is
 * recorded. Without that rule one unbalanced quote near the top of a file would turn the whole
 * file into one cell.
 *
 * The delimiter comes from a `sep=` first line when there is one (an Excel convention; the line
 * is kept as the document's preamble), otherwise it is sniffed from the first fed chunk.
 *
 * Not thread-safe: feed from one coroutine at a time.
 *
 * @param maxQuotedFieldLines how many source lines a quoted field may span before its opening
 *   quote is treated as text
 */
class CsvParser(
    private val maxQuotedFieldLines: Int = DEFAULT_MAX_QUOTED_FIELD_LINES,
) {
    private val rows = persistentListOf<CsvRow>().builder()
    private val rowStartLines = persistentListOf<Int>().builder()
    private val diagnostics = ArrayList<CsvDiagnostic>()
    private val state = CsvRecordScanner.State()

    /** Lines of the record in progress; empty between records. */
    private val pending = ArrayList<String>()
    private var pendingStartLine = 0

    /** Quotes to read as text, keyed by [quoteKey]. Entries are dropped once their record completes. */
    private val literalQuotes = HashSet<Long>()

    private var delimiter: Char? = null
    private var preamble: String? = null
    private var lineCount = 0
    private var columnCount = 0
    private var firstRowFieldCount = -1
    private var inconsistentColumnsReported = false
    private var finished = false

    /**
     * Reads the next [lines] of the file, in order, each without its terminator (a trailing
     * `\r` is tolerated). Returns the document read so far.
     */
    fun feed(lines: List<String>): CsvParseResult {
        check(!finished) { "feed after finish" }
        var start = 0
        if (delimiter == null && lines.isNotEmpty()) {
            val hint = separatorHint(lines.first())
            if (hint != null) {
                preamble = lines.first()
                delimiter = hint
                lineCount = 1
                start = 1
            } else {
                delimiter = CsvDelimiterSniffer.sniff(lines)
            }
        }
        for (index in start until lines.size) {
            if (!processLine(lines[index])) rescanAfterRunawayQuote()
        }
        return snapshot()
    }

    /** Completes the record in progress, if any, and returns the final document. */
    fun finish(): CsvParseResult {
        if (!finished) {
            finished = true
            if (pending.isNotEmpty()) {
                diagnostics.add(CsvDiagnostic.UnclosedQuote(quoteOpenLine()))
                completeRecord(pending.joinToString("\n"), pending.size)
                pending.clear()
            }
        }
        return snapshot()
    }

    /**
     * Scans one line. Returns false when the record in progress spans more than
     * [maxQuotedFieldLines] lines, in which case the caller must rescan [pending] with the runaway
     * quote now read as text.
     */
    private fun processLine(line: String): Boolean {
        val absoluteLine = lineCount++
        if (pending.isEmpty()) {
            state.reset()
            pendingStartLine = absoluteLine
        }
        state.scanId = absoluteLine
        CsvRecordScanner.scan(
            text = line,
            delimiter = currentDelimiter(),
            state = state,
            isLiteralQuote = { offset -> literalQuotes.contains(quoteKey(absoluteLine, offset)) },
            collector = null,
        ) {}
        if (!state.inQuotes) {
            if (pending.isEmpty()) {
                completeRecord(line, 1)
            } else {
                pending.add(line)
                completeRecord(pending.joinToString("\n"), pending.size)
                pending.clear()
            }
            return true
        }
        pending.add(line)
        if (pending.size <= maxQuotedFieldLines) return true
        val openLine = quoteOpenLine()
        literalQuotes.add(quoteKey(openLine, state.quoteOpenOffset))
        diagnostics.add(CsvDiagnostic.RunawayQuote(openLine))
        return false
    }

    /**
     * Reads the lines of the runaway record again from its first line. Each pass marks one more
     * quote as text, so the loop ends once every runaway quote in those lines is marked.
     */
    private fun rescanAfterRunawayQuote() {
        val queue = ArrayDeque<String>()
        while (true) {
            queue.addAll(0, pending)
            pending.clear()
            lineCount = pendingStartLine
            var runaway = false
            while (queue.isNotEmpty()) {
                if (!processLine(queue.removeFirst())) {
                    runaway = true
                    break
                }
            }
            if (!runaway) return
        }
    }

    private fun completeRecord(source: String, lineSpan: Int) {
        val fieldCount = state.fieldCount + 1
        rows.add(CsvRow.Raw(source, fieldCount, consumeLiteralQuoteOffsets(source, lineSpan)))
        rowStartLines.add(pendingStartLine)
        if (fieldCount > columnCount) columnCount = fieldCount
        if (source.isBlank()) return
        if (firstRowFieldCount < 0) {
            firstRowFieldCount = fieldCount
        } else if (!inconsistentColumnsReported && fieldCount != firstRowFieldCount) {
            inconsistentColumnsReported = true
            diagnostics.add(CsvDiagnostic.InconsistentColumns(pendingStartLine))
        }
    }

    /**
     * Converts the literal-quote keys of the record that starts at [pendingStartLine] from
     * (line, offset in the line) pairs into offsets in [source], and removes them from
     * [literalQuotes].
     */
    private fun consumeLiteralQuoteOffsets(source: String, lineSpan: Int): IntArray? {
        if (literalQuotes.isEmpty()) return null
        val offsets = ArrayList<Int>()
        var lineStartOffset = 0
        for (relativeLine in 0 until lineSpan) {
            val absoluteLine = pendingStartLine + relativeLine
            val lineEnd = source.indexOf('\n', lineStartOffset).let { if (it < 0) source.length else it }
            for (column in 0 until (lineEnd - lineStartOffset)) {
                if (literalQuotes.remove(quoteKey(absoluteLine, column))) {
                    offsets.add(lineStartOffset + column)
                }
            }
            lineStartOffset = lineEnd + 1
        }
        return offsets.takeIf { it.isNotEmpty() }?.toIntArray()
    }

    private fun quoteOpenLine(): Int = state.quoteOpenScanId

    private fun currentDelimiter(): Char = delimiter ?: CsvDelimiterSniffer.candidates.first()

    private fun snapshot(): CsvParseResult = CsvParseResult(
        document = CsvDocument(
            rows = rows.build(),
            delimiter = currentDelimiter(),
            columnCount = columnCount,
            preamble = preamble,
            rowStartLines = rowStartLines.build(),
        ),
        diagnostics = diagnostics.toList(),
    )

    private fun quoteKey(line: Int, offset: Int): Long = (line.toLong() shl 32) or offset.toLong()

    /**
     * The delimiter named by an Excel `sep=` first line, or null. The character must not be a
     * letter, a digit, a quote or whitespace other than a tab, because `sep=a` is far more likely
     * a header cell than a hint.
     */
    private fun separatorHint(line: String): Char? {
        val text = line.removeSuffix("\r")
        if (text.length != SEPARATOR_HINT_PREFIX.length + 1) return null
        if (!text.startsWith(SEPARATOR_HINT_PREFIX, ignoreCase = true)) return null
        val char = text.last()
        return char.takeUnless { it.isLetterOrDigit() || it == '"' || it.isWhitespace() && it != '\t' }
    }

    companion object {
        /** How many source lines a quoted field may span before its opening quote is treated as text. */
        const val DEFAULT_MAX_QUOTED_FIELD_LINES = 100
    }
}

private const val SEPARATOR_HINT_PREFIX = "sep="
