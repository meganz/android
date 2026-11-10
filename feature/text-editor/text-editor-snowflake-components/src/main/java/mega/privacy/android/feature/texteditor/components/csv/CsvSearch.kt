package mega.privacy.android.feature.texteditor.components.csv

/**
 * The cells that contain a query, in reading order (row, then column).
 *
 * @property matches the matching cells; at most the limit given to [CsvSearch.find]
 * @property isTruncated true when the search stopped at the limit, so more cells match
 */
data class CsvSearchResult(
    val matches: List<CellRef>,
    val isTruncated: Boolean,
) {
    companion object {
        /** No matches. */
        val Empty = CsvSearchResult(matches = emptyList(), isTruncated = false)
    }
}

/** Finds a query in the cell values of a [CsvDocument], as the table shows them. */
object CsvSearch {

    /**
     * Finds the cells whose value contains [query], ignoring case. The header row is searched too.
     *
     * An unedited row is split into cells only when its source text contains the query, so that
     * most rows of a large file are never split. This is correct when the query has no quote, no
     * delimiter and no line break: such a query is in a cell value only when it is also in the
     * source text, because the parser removes only quotes from the source. Another query splits
     * every row.
     *
     * @param limit the most matches to return; the search stops there and sets
     *   [CsvSearchResult.isTruncated], so that the time and the memory of a search are bounded
     * @param ensureActive called once per row, so that a search that is no longer needed can stop
     *   by throwing
     * @return no matches when [query] is shorter than [CSV_SEARCH_MIN_QUERY_LENGTH]
     */
    fun find(
        document: CsvDocument,
        query: String,
        limit: Int = CSV_SEARCH_MAX_MATCHES,
        ensureActive: () -> Unit = {},
    ): CsvSearchResult {
        if (query.length < CSV_SEARCH_MIN_QUERY_LENGTH) return CsvSearchResult.Empty
        val canPrefilter = query.none { it == '"' || it == document.delimiter || it == '\n' || it == '\r' }
        val matches = ArrayList<CellRef>()
        document.rows.forEachIndexed { rowIndex, row ->
            ensureActive()
            val cells = when (row) {
                is CsvRow.Raw -> {
                    if (canPrefilter && !row.source.contains(query, ignoreCase = true)) return@forEachIndexed
                    row.cells(document.delimiter)
                }

                is CsvRow.Edited -> row.cells
            }
            cells.forEachIndexed { column, value ->
                if (value.contains(query, ignoreCase = true)) {
                    if (matches.size == limit) return CsvSearchResult(matches, isTruncated = true)
                    matches.add(CellRef(rowIndex, column))
                }
            }
        }
        return CsvSearchResult(matches, isTruncated = false)
    }
}

/** A shorter query matches too many cells to be useful, as in the PDF viewer. */
const val CSV_SEARCH_MIN_QUERY_LENGTH = 2

/** Bounds the memory of a result and the time to the first result on a large file. */
const val CSV_SEARCH_MAX_MATCHES = 10_000
