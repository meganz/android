package mega.privacy.android.feature.pdfviewer.search

import android.graphics.RectF
import android.net.Uri
import com.shockwave.pdfium.PdfTextMatch

/**
 * Abstraction for PDF text search and text selection queries.
 *
 * Allows the ViewModel to be unit-tested with a fake implementation that returns
 * controlled results without depending on PdfiumCore or Android runtime.
 */
internal interface PdfSearchEngine : AutoCloseable {

    /**
     * Open a PDF from a byte array.
     *
     * @param bytes The raw PDF bytes
     * @param password Optional password for encrypted PDFs
     * @return true if the document was opened successfully
     */
    fun openFromBytes(bytes: ByteArray, password: String? = null): Boolean

    /**
     * Open a PDF from an Android Uri via ContentResolver.
     *
     * @param uri The URI to open (content:// or file://)
     * @param password Optional password for encrypted PDFs
     * @return true if the document was opened successfully
     */
    fun openFromUri(uri: Uri, password: String? = null): Boolean

    /**
     * Open a PDF from a local file path.
     *
     * @param filePath The absolute path to the local PDF file
     * @param password Optional password for encrypted PDFs
     * @return true if the document was opened successfully
     */
    fun openFromFilePath(filePath: String, password: String? = null): Boolean

    /**
     * Search all pages in the document for the given query.
     *
     * @param query The search query string
     * @param startPage The 0-based page index to start searching from
     * @param flags Search flags (e.g. [PdfSearchEngineImpl.FLAG_MATCH_CASE])
     * @return List of [PdfTextMatch] objects, ordered starting from [startPage]
     */
    suspend fun searchAllPages(
        query: String,
        startPage: Int = 0,
        flags: Int = 0,
    ): List<PdfTextMatch>

    /**
     * Get bounding rectangles for a search match in PDF coordinates.
     *
     * @param match The search match to retrieve rects for
     * @return List of [RectF] in PDF coordinate space
     */
    fun getPdfRects(match: PdfTextMatch): List<RectF>

    /**
     * Returns true if the document permissions allow text extraction.
     * Returns false when no document is open.
     */
    suspend fun canCopyText(): Boolean

    /**
     * Returns the index of the character at a point in PDF coordinates, or null
     * when no character is near the point.
     */
    suspend fun charIndexAt(pageIndex: Int, pdfX: Float, pdfY: Float): Int?

    /**
     * Returns the index of the character nearest to a point in PDF coordinates, at any distance
     * on the page, or null when the page has no text.
     */
    suspend fun nearestCharIndex(pageIndex: Int, pdfX: Float, pdfY: Float): Int?

    /**
     * Returns the word that contains [charIndex]. Returns only that character when it is
     * whitespace or punctuation, and null when the page has no such character.
     */
    suspend fun wordRangeAt(pageIndex: Int, charIndex: Int): PdfTextRange?

    /** Returns every character of the page, or null when the page has no text. */
    suspend fun pageRange(pageIndex: Int): PdfTextRange?

    /** Returns the box of one character in PDF coordinates, or null for an invalid index. */
    suspend fun charBox(pageIndex: Int, charIndex: Int): RectF?

    /** Returns the line rectangles of [range] in PDF coordinates. */
    suspend fun rects(range: PdfTextRange): List<RectF>

    /** Returns the text of [range] with line breaks and hidden characters normalised. */
    suspend fun text(range: PdfTextRange): String

    /** Returns true if the document has been successfully opened. */
    val isOpen: Boolean
}
