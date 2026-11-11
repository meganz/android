package mega.privacy.android.feature.pdfviewer.search

/**
 * A run of characters on one page, in PDFium character indices.
 *
 * @property pageIndex 0-based page index
 * @property start index of the first character
 * @property endExclusive index after the last character
 */
internal data class PdfTextRange(val pageIndex: Int, val start: Int, val endExclusive: Int) {

    /** Number of characters in the range. */
    val count: Int get() = endExclusive - start
}
