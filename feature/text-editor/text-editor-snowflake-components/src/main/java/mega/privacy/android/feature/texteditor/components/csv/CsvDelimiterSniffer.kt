package mega.privacy.android.feature.texteditor.components.csv

/**
 * Chooses the field delimiter of a CSV file from its first lines.
 *
 * Each candidate is scored by how consistently it splits the sampled lines into the same number
 * of fields (quote-aware), then by how many fields it produces; a tie keeps the candidate order,
 * comma first. A file that no candidate splits into more than one field is a one-column file
 * and reads with a comma, which is also what the serializer writes for an edited row.
 */
object CsvDelimiterSniffer {

    /** Candidate delimiters in tie-break order. */
    val candidates: CharArray = charArrayOf(',', '\t', ';', '|')

    /**
     * @param lines the first lines of the file, in order; blank lines are ignored
     * @param maxLines how many non-blank lines to sample
     */
    fun sniff(lines: List<String>, maxLines: Int = DEFAULT_SAMPLE_LINES): Char {
        val sample = lines.asSequence()
            .filter { it.isNotBlank() }
            .take(maxLines)
            .toList()
        if (sample.isEmpty()) return candidates.first()

        var best = candidates.first()
        var bestConsistency = 0.0
        var bestDelimiters = 0
        for (candidate in candidates) {
            val counts = sample.map { fieldCount(it, candidate) }
            val modal = counts.groupingBy { it }.eachCount().maxByOrNull { it.value } ?: continue
            if (modal.key <= 1) continue
            val consistency = modal.value.toDouble() / counts.size
            val delimiters = counts.sumOf { it - 1 }
            val better = consistency > bestConsistency ||
                    (consistency == bestConsistency && delimiters > bestDelimiters)
            if (better) {
                best = candidate
                bestConsistency = consistency
                bestDelimiters = delimiters
            }
        }
        return best
    }

    private fun fieldCount(line: String, delimiter: Char): Int {
        val state = CsvRecordScanner.State()
        CsvRecordScanner.scan(
            text = line,
            delimiter = delimiter,
            state = state,
            isLiteralQuote = { false },
            collector = null,
        ) {}
        return state.fieldCount + 1
    }
}

private const val DEFAULT_SAMPLE_LINES = 50
