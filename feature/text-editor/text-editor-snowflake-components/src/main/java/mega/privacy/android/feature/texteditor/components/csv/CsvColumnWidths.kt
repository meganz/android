package mega.privacy.android.feature.texteditor.components.csv

/**
 * Picks, per column, the cells whose text layout decides the column width, so that the grid
 * measures a few strings instead of every cell of the sample.
 *
 * Character count is only a proxy for width (digits and capitals are wider than most
 * lowercase letters), so several of the longest cells are kept rather than one.
 */
object CsvColumnWidths {

    /**
     * @param sampleRows how many rows (from the first) to look at
     * @param candidatesPerColumn how many of the longest distinct cells to keep per column
     * @return for each column, up to [candidatesPerColumn] cells, longest first; the header
     *   row is not included, because it is measured with its own style
     */
    fun measurementCandidates(
        document: GridDocument,
        sampleRows: Int = SAMPLE_ROWS,
        candidatesPerColumn: Int = CANDIDATES_PER_COLUMN,
    ): List<List<String>> {
        val columns = document.columnCount
        val longest = List(columns) { ArrayList<String>(candidatesPerColumn + 1) }
        val firstDataRow = if (document.firstRowIsHeader) 1 else 0
        val rowsToSample = minOf(sampleRows, document.rowCount)
        for (row in firstDataRow until rowsToSample) {
            document.rowCells(row).forEachIndexed { column, cell ->
                if (cell.isEmpty()) return@forEachIndexed
                val bucket = longest[column]
                if (bucket.size < candidatesPerColumn || cell.length > bucket.last().length) {
                    if (cell !in bucket) {
                        bucket.add(cell)
                        bucket.sortByDescending { it.length }
                        if (bucket.size > candidatesPerColumn) bucket.removeAt(bucket.lastIndex)
                    }
                }
            }
        }
        return longest
    }

    /** How many rows [measurementCandidates] looks at by default. */
    const val SAMPLE_ROWS = 200

    private const val CANDIDATES_PER_COLUMN = 3
}
