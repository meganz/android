package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.runtime.Stable

/**
 * What [CsvGrid] needs from a tabular document. The grid depends on this and not on the CSV
 * types, so that another tabular format can feed the same grid.
 */
@Stable
interface GridDocument {
    val rowCount: Int
    val columnCount: Int

    /** True when row 0 is a header row: it is shown bold and stays visible while scrolling. */
    val firstRowIsHeader: Boolean

    /**
     * Changes when the document is replaced by a new parse (reload, save, discard), not when rows
     * are appended while a file streams in. The grid keys its column widths on it.
     */
    val contentGeneration: Int

    /** The cells of row [row], padded with empty strings up to [columnCount]. */
    fun rowCells(row: Int): List<String>
}
