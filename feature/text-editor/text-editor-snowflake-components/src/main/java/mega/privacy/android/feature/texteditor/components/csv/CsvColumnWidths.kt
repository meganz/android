package mega.privacy.android.feature.texteditor.components.csv

/**
 * Estimates a display width per column from the first rows of a document, so that the grid
 * never measures text to size its columns: a long cell is cut with an ellipsis at the column
 * width, and the full value shows when the cell is opened.
 */
object CsvColumnWidths {

    /**
     * @param sampleRows how many rows (from the first) to look at
     * @return one width in dp per column of [document]
     */
    fun estimate(document: CsvDocument, sampleRows: Int = DEFAULT_SAMPLE_ROWS): IntArray {
        val maxChars = IntArray(document.columnCount)
        val rowsToSample = minOf(sampleRows, document.rows.size)
        for (row in 0 until rowsToSample) {
            document.cellsOf(row).forEachIndexed { column, cell ->
                if (cell.length > maxChars[column]) maxChars[column] = cell.length
            }
        }
        return IntArray(document.columnCount) { column ->
            (maxChars[column] * CHAR_WIDTH_DP).coerceIn(MIN_WIDTH_DP, MAX_WIDTH_DP)
        }
    }
}

private const val DEFAULT_SAMPLE_ROWS = 200

/** Average width of a body-size character; an estimate is enough because cells ellipsize. */
private const val CHAR_WIDTH_DP = 8
private const val MIN_WIDTH_DP = 72
private const val MAX_WIDTH_DP = 240
