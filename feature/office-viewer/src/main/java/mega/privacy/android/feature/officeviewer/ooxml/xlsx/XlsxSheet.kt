package mega.privacy.android.feature.officeviewer.ooxml.xlsx

import mega.privacy.android.feature.officeviewer.ooxml.model.LinkTarget

/**
 * One cell. Text cells hold their text. Number cells hold the raw value, which the number format
 * turns into text only when the cell is drawn or copied.
 */
internal class XCell private constructor(val col: Int, val style: Int, val str: String?, val num: Double) {
    val isNumber: Boolean get() = str == null
    val isBlank: Boolean get() = str != null && str.isEmpty()

    companion object {
        fun text(col: Int, style: Int, text: String) = XCell(col, style, text, 0.0)
        fun number(col: Int, style: Int, value: Double) = XCell(col, style, null, value)
    }
}

/** The cells of one row that have content or a style, ordered by column. */
internal class XRow(val cells: Array<XCell>) {
    fun cell(col: Int): XCell? {
        var lo = 0
        var hi = cells.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val c = cells[mid].col
            if (c == col) return cells[mid]
            if (c < col) lo = mid + 1 else hi = mid - 1
        }
        return null
    }
}

/** A range of cells from row [r1], column [c1] to row [r2], column [c2]. All indexes are zero-based and inclusive. */
internal data class CellRange(val r1: Int, val c1: Int, val r2: Int, val c2: Int)

/**
 * Finds the merge that holds a cell. The merges are kept by row, sorted by their first column, so
 * that a lookup is a binary search in one row. A merge over more than [MAX_INDEXED_ROWS] rows, a
 * whole column for example, is kept in a short list sorted by its first row, so that the index does not
 * add an entry for each of its rows. The merges that do not fit in the limits of the index are left out of [merges].
 */
internal class MergeIndex(input: List<CellRange>) {
    private val byRow = HashMap<Int, Array<CellRange>>()
    private val tall: Array<CellRange>

    /** The merges that the index holds. */
    val merges: List<CellRange>

    init {
        val lists = HashMap<Int, ArrayList<CellRange>>()
        val tallList = ArrayList<CellRange>()
        val kept = ArrayList<CellRange>()
        var entries = 0
        for (merge in input) {
            val rows = merge.r2 - merge.r1 + 1
            if (rows > MAX_INDEXED_ROWS || entries + rows > MAX_ENTRIES) {
                if (tallList.size >= MAX_TALL) continue
                tallList.add(merge)
            } else {
                for (r in merge.r1..merge.r2) lists.getOrPut(r) { ArrayList(2) }.add(merge)
                entries += rows
            }
            kept.add(merge)
        }
        for ((row, list) in lists) byRow[row] = list.sortedBy { it.c1 }.toTypedArray()
        tall = tallList.sortedBy { it.r1 }.toTypedArray()
        merges = kept
    }

    /** The merge that holds the cell at row [r], column [c], as its first cell or as a covered one, or null. */
    fun mergeOf(r: Int, c: Int): CellRange? {
        byRow[r]?.let { row ->
            var lo = 0
            var hi = row.size - 1
            var found = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (row[mid].c1 <= c) {
                    found = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            if (found >= 0 && c <= row[found].c2) return row[found]
        }
        for (merge in tall) {
            if (merge.r1 > r) break
            if (r <= merge.r2 && c in merge.c1..merge.c2) return merge
        }
        return null
    }

    private companion object {
        const val MAX_INDEXED_ROWS = 64

        /**
         * While the index is built, an entry takes about 120 bytes (a map node, a boxed row, a list
         * and its array), so the index takes at most about 25 MB.
         */
        const val MAX_ENTRIES = 200_000
        const val MAX_TALL = 2_000
    }
}

/**
 * A worksheet ready to draw: the cells by row, the column and row edges in points, the merges, the
 * frozen panes and the links of the cells.
 */
internal class XlsxSheet(
    val rows: Array<XRow?>,
    val columnCount: Int,
    private val colLeft: FloatArray,
    private val rowTop: FloatArray,
    private val mergeIndex: MergeIndex,
    val frozenRows: Int,
    val frozenCols: Int,
    val showGridLines: Boolean,
    /** True when the sheet has more content than the limits let the reader keep, so that the last rows are missing. */
    val truncated: Boolean,
    /** Where the link of a cell leads, by cell key ([key]). */
    val links: Map<Long, LinkTarget> = emptyMap(),
    /** Table styles and conditional formatting, or null when the sheet has neither. */
    val overlays: SheetOverlays? = null,
    /** The text of the comment of a cell, by cell key ([key]). */
    val comments: Map<Long, String> = emptyMap(),
    /** True when the first column is at the right edge of the sheet and the columns go to the left. */
    val rightToLeft: Boolean = false,
) {
    val rowCount: Int get() = rows.size
    val widthPt: Float get() = colLeft.last()
    val heightPt: Float get() = rowTop.last()
    val merges: List<CellRange> get() = mergeIndex.merges

    /** True for a row that the sheet hides: it has no height. */
    fun isHiddenRow(r: Int): Boolean = r in 0 until rowCount && rowY(r + 1) <= rowY(r)

    /** True for a column that the sheet hides: it has no width. */
    fun isHiddenColumn(c: Int): Boolean = c in 0 until columnCount && colX(c + 1) <= colX(c)

    /** The merge whose first cell is at row [r], column [c], or null. */
    fun mergeStartingAt(r: Int, c: Int): CellRange? = mergeIndex.mergeOf(r, c)?.takeIf { it.r1 == r && it.c1 == c }

    /** True for a cell that a merge covers and that is not the first cell of the merge. */
    fun isCovered(r: Int, c: Int): Boolean = mergeIndex.mergeOf(r, c)?.let { it.r1 != r || it.c1 != c } == true

    /** The merge that holds the cell at row [r], column [c], as its first cell or as a covered one, or null. */
    fun mergeOf(r: Int, c: Int): CellRange? = mergeIndex.mergeOf(r, c)

    fun colX(c: Int): Float = colLeft[c.coerceIn(0, colLeft.size - 1)]

    fun rowY(r: Int): Float = rowTop[r.coerceIn(0, rowTop.size - 1)]

    /** The first column whose right edge is after [x]. */
    fun colAt(x: Float): Int = indexAt(colLeft, x)

    /**
     * The left edge on the sheet of the columns [c1] to [c2], where they are shown. [colX] counts
     * from the first column and is the same edge only for a sheet that goes from left to right.
     */
    fun shownLeft(c1: Int, c2: Int = c1): Float = if (rightToLeft) widthPt - colX(c2 + 1) else colX(c1)

    /** The right edge on the sheet of the columns [c1] to [c2], where they are shown. */
    fun shownRight(c1: Int, c2: Int = c1): Float = if (rightToLeft) widthPt - colX(c1) else colX(c2 + 1)

    /** The column that is shown at [x] of the sheet. */
    fun shownColAt(x: Float): Int = if (rightToLeft) colAt(widthPt - x).coerceAtMost(columnCount - 1) else colAt(x)

    fun rowAt(y: Float): Int = indexAt(rowTop, y)

    private fun indexAt(edges: FloatArray, v: Float): Int {
        var lo = 0
        var hi = edges.size - 2
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (edges[mid] <= v) lo = mid else hi = mid - 1
        }
        return lo.coerceAtLeast(0)
    }

    companion object {
        /** One number for a cell, for maps by cell. A column of Excel fits in 20 bits. */
        fun key(r: Int, c: Int): Long = (r.toLong() shl 20) or c.toLong()
    }
}
