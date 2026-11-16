package mega.privacy.android.feature.pdfviewer.presentation.model

import android.graphics.PointF
import android.graphics.RectF

/**
 * The selection handle that the user drags.
 */
internal enum class SelectionHandle {
    Start,
    End,
}

/**
 * One character of the document: the 0-based page and the PDFium character index on that page.
 * Positions are ordered by page, then by character.
 */
internal data class PdfTextPosition(
    val pageIndex: Int,
    val charIndex: Int,
) : Comparable<PdfTextPosition> {
    override fun compareTo(other: PdfTextPosition): Int =
        compareValuesBy(this, other, { it.pageIndex }, { it.charIndex })
}

/**
 * Selected text from [start] to [end], both inclusive, with `start <= end`.
 * Every value is in PDF points (origin bottom-left), so scroll and zoom do not change it.
 *
 * @property pageRects Highlight rectangles per page index; a page without text has no entry
 * @property startAnchor Bottom-left corner of the first character, on the page of [start]
 * @property endAnchor Bottom-right corner of the last character, on the page of [end]
 * @property pagesStart First character of the text of the pages that the selection touches
 * @property pagesEnd Last character of the text of the pages that the selection touches
 */
internal data class PdfTextSelection(
    val start: PdfTextPosition,
    val end: PdfTextPosition,
    val pageRects: Map<Int, List<RectF>>,
    val startAnchor: PointF,
    val endAnchor: PointF,
    val pagesStart: PdfTextPosition,
    val pagesEnd: PdfTextPosition,
) {
    /** True when Select all cannot add text, because all text of its pages is selected. */
    val coversWholePages: Boolean
        get() = start == pagesStart && end == pagesEnd
}

/**
 * Returns the start and end anchors of a selection. A missing character box falls back to the
 * first rect of the start page or the last rect of the end page. Returns null when neither exists,
 * because then there is no place to draw that handle.
 */
internal fun selectionAnchors(
    startBox: RectF?,
    endBox: RectF?,
    startPageRects: List<RectF>,
    endPageRects: List<RectF>,
): Pair<PointF, PointF>? {
    val startCorner = startBox ?: startPageRects.firstOrNull() ?: return null
    val endCorner = endBox ?: endPageRects.lastOrNull() ?: return null
    return PointF(startCorner.left, startCorner.bottom) to PointF(endCorner.right, endCorner.bottom)
}
