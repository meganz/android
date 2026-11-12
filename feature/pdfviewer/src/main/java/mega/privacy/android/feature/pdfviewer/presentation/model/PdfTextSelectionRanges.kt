package mega.privacy.android.feature.pdfviewer.presentation.model

import mega.privacy.android.feature.pdfviewer.search.PdfTextRange

/**
 * Splits the selection from [start] to [end] (both inclusive) into one range per page.
 * The start page runs to its end, middle pages are whole, and the end page runs from its first
 * character. [pageRange] gives the whole text of a page; a page without text gets no range.
 */
internal inline fun pageRangesOf(
    start: PdfTextPosition,
    end: PdfTextPosition,
    pageRange: (Int) -> PdfTextRange?,
): List<PdfTextRange> {
    if (start.pageIndex == end.pageIndex) {
        return listOf(PdfTextRange(start.pageIndex, start.charIndex, end.charIndex + 1))
    }
    return (start.pageIndex..end.pageIndex).mapNotNull { pageIndex ->
        val page = pageRange(pageIndex) ?: return@mapNotNull null
        val from = if (pageIndex == start.pageIndex) start.charIndex else page.start
        val to = if (pageIndex == end.pageIndex) end.charIndex + 1 else page.endExclusive
        PdfTextRange(pageIndex, from, to).takeIf { from < to }
    }
}
