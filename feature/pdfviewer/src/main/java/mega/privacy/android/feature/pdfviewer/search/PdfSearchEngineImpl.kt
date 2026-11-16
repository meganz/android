package mega.privacy.android.feature.pdfviewer.search

import android.content.Context
import android.graphics.RectF
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.shockwave.pdfium.PdfDocument
import com.shockwave.pdfium.PdfTextMatch
import com.shockwave.pdfium.PdfiumCore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngineImpl.Companion.FLAG_CONSECUTIVE
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngineImpl.Companion.FLAG_MATCH_CASE
import mega.privacy.android.feature.pdfviewer.search.PdfSearchEngineImpl.Companion.FLAG_MATCH_WHOLE_WORD
import timber.log.Timber
import java.io.File

/**
 * Search engine for PDF text search using PdfiumCore.
 *
 * Owns its own [PdfDocument] instance, independent of the rendering [PDFView].
 * This ensures thread-safety: the rendering thread and search coroutines never
 * touch the same native pointers simultaneously.
 *
 * [close], [searchAllPages], [getPdfRects] and the text selection queries are guarded by an
 * internal lock so that [closeDocument] cannot invalidate native pointers while a page is in use.
 * The lock is held for one page at a time (not the entire loop), so [close] can run
 * between pages and [searchAllPages] detects the closed state via a null check.
 *
 * Usage:
 * 1. Call [openFromBytes] or [openFromUri] to open the document
 * 2. Call [searchAllPages] to find matches
 * 3. Call [getPdfRects] to get bounding rectangles for a match
 * 4. Call the text selection queries, such as [charIndexAt] and [text], to select and copy text
 * 5. Call [close] when done to release native resources
 *
 * @param context Android context (used for PdfiumCore initialisation)
 * @param pdfiumCore PdfiumCore instance (injectable for testing)
 * @param dispatcher Coroutine dispatcher for search operations (injectable for testing)
 */
internal class PdfSearchEngineImpl(
    private val context: Context,
    private val pdfiumCore: PdfiumCore = PdfiumCore(context),
    private val dispatcher: CoroutineDispatcher,
) : PdfSearchEngine {

    /**
     * Guards [pdfDocument]/[pfd]/[pageTexts] access shared between [searchAllPages] (per-page
     * blocks), the text selection queries and [close]. Held for one page at a time so [close]
     * can run between pages.
     */
    private val lock = Any()

    private var pdfDocument: PdfDocument? = null

    // Retained so pdfium can read the file during search
    private var pfd: ParcelFileDescriptor? = null

    // Whole-page text by page index, because getPageText allocates the full page per call. A page
    // whose text cannot be read is kept as null, so that the failing native call is not repeated.
    private val pageTexts = mutableMapOf<Int, PdfPageText?>()

    /**
     * Open a PDF from a byte array.
     *
     * @param bytes The raw PDF bytes
     * @param password Optional password for encrypted PDFs
     * @return true if the document was opened successfully
     */
    override fun openFromBytes(bytes: ByteArray, password: String?): Boolean {
        closeDocument()
        return runCatching {
            pdfDocument = pdfiumCore.newDocument(bytes, password)
            true
        }.onFailure { Timber.e(it, "PdfSearchEngine: failed to open from bytes") }
            .getOrDefault(false)
    }

    /**
     * Open a PDF from an Android Uri via ContentResolver.
     *
     * @param uri The URI to open (content:// or file://)
     * @param password Optional password for encrypted PDFs
     * @return true if the document was opened successfully
     */
    override fun openFromUri(uri: Uri, password: String?): Boolean {
        closeDocument()
        return runCatching {
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return false
            pfd = descriptor
            pdfDocument = pdfiumCore.newDocument(descriptor, password)
            true
        }.onFailure {
            pfd?.close()
            pfd = null
            Timber.e(it, "PdfSearchEngine: failed to open from URI $uri")
        }.getOrDefault(false)
    }

    /**
     * Open a PDF from a local file path.
     * This is more reliable than [openFromUri] for local files, especially on Android 10+
     * where ContentResolver may not handle file:// URIs properly.
     *
     * @param filePath The absolute path to the local PDF file
     * @param password Optional password for encrypted PDFs
     * @return true if the document was opened successfully
     */
    override fun openFromFilePath(filePath: String, password: String?): Boolean {
        closeDocument()
        return runCatching {
            val file = File(filePath)
            if (!file.exists()) {
                Timber.w("PdfSearchEngine: file does not exist: $filePath")
                return false
            }
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd = descriptor
            pdfDocument = pdfiumCore.newDocument(descriptor, password)
            true
        }.onFailure {
            pfd?.close()
            pfd = null
            Timber.e(it, "PdfSearchEngine: failed to open from file path $filePath")
        }.getOrDefault(false)
    }

    /**
     * Search all pages in the document for the given query.
     *
     * Searches starting from [startPage] and wraps around, so the first result
     * is always the closest one to the currently visible page.
     * Only [FLAG_MATCH_CASE] is currently applied; [FLAG_MATCH_WHOLE_WORD] and [FLAG_CONSECUTIVE]
     * are reserved for future use (native API support may vary).
     *
     * The lock is held for one page at a time. [ensureActive] is called twice per iteration:
     * once before acquiring the lock (between pages) and once inside the lock after [openPage],
     * giving cancellation two chances to exit. Inside the lock, a null check on [pdfDocument]
     * detects a concurrent [close] call and exits early with results collected so far.
     *
     * @param query The search query string (queries with fewer than 2 characters return no results)
     * @param startPage The 0-based page index to start searching from
     * @param flags Search flags: [FLAG_MATCH_CASE] is applied; others reserved
     * @return List of [PdfTextMatch] objects, ordered starting from [startPage]
     */
    override suspend fun searchAllPages(
        query: String,
        startPage: Int,
        flags: Int,
    ): List<PdfTextMatch> = withContext(dispatcher) {
        val (doc, totalPages) = synchronized(lock) {
            val d = pdfDocument ?: return@withContext emptyList()
            val count = runCatching { pdfiumCore.getPageCount(d) }
                .onFailure { Timber.e(it, "PdfSearchEngine: failed to get page count") }
                .getOrDefault(0)
            d to count
        }
        if (shouldSkipSearch(totalPages, query)) {
            return@withContext emptyList()
        }

        val trimmed = query.trim()
        val results = mutableListOf<PdfTextMatch>()
        val pageOrder = pageOrderForSearch(totalPages, startPage)

        for (pageIndex in pageOrder) {
            ensureActive()
            synchronized(lock) {
                // Exit early if close() was called between pages.
                if (pdfDocument == null) return@withContext results
                try {
                    if (!doc.hasPage(pageIndex)) pdfiumCore.openPage(doc, pageIndex)
                    try {
                        ensureActive()
                        val matches = searchPage(doc.docPtr, pageIndex, trimmed, flags)
                        results.addAll(matches)
                    } finally {
                        pdfiumCore.closeTextPage(doc, pageIndex)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "PdfSearchEngine: error searching page $pageIndex")
                }
            }
        }
        results
    }

    private fun searchPage(
        docPtr: Long,
        pageIndex: Int,
        query: String,
        flags: Int,
    ): List<PdfTextMatch> {
        return try {
            val matchCase = (flags and FLAG_MATCH_CASE) == FLAG_MATCH_CASE
            pdfiumCore.searchOnePage(docPtr, pageIndex, query, matchCase)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "PdfSearchEngine: searchOnePage failed for page $pageIndex")
            emptyList()
        }
    }

    /**
     * Get bounding rectangles for a search match in PDF coordinates.
     *
     * These PDF-coordinate rects must be converted to canvas coordinates at
     * draw time using [PDFView.mapRectToCanvas] because the canvas scale depends
     * on zoom level, which changes dynamically.
     *
     * @param match The search match to retrieve rects for
     * @return List of [RectF] in PDF coordinate space (points, 1/72", origin at bottom-left)
     */
    override fun getPdfRects(match: PdfTextMatch): List<RectF> = synchronized(lock) {
        val doc = pdfDocument ?: run {
            Timber.w("PdfSearchEngine: getPdfRects called but document is null")
            return emptyList()
        }
        runCatching {
            val textPagePtr = pdfiumCore.openTextPage(doc, match.pageIndex)
            try {
                pdfiumCore.getMatchRects(textPagePtr, match.charIndex, match.charCount)
            } finally {
                pdfiumCore.closeTextPage(doc, match.pageIndex)
            }
        }.onFailure { Timber.e(it, "PdfSearchEngine: failed to get rects for match") }
            .getOrDefault(emptyList())
    }

    override suspend fun canCopyText(): Boolean = withDocument { doc ->
        (pdfiumCore.getDocPermissions(doc) and PdfiumCore.PERMISSION_EXTRACT_TEXT) != 0L
    } ?: false

    override suspend fun charIndexAt(pageIndex: Int, pdfX: Float, pdfY: Float): Int? =
        withTextPage(pageIndex) { textPagePtr ->
            pdfiumCore.getCharIndexAtPos(
                textPagePtr,
                pdfX.toDouble(),
                pdfY.toDouble(),
                HIT_TOLERANCE_POINTS,
                HIT_TOLERANCE_POINTS,
            ).takeIf { it >= 0 }
        }

    override suspend fun nearestCharIndex(pageIndex: Int, pdfX: Float, pdfY: Float): Int? =
        withTextPage(pageIndex) { textPagePtr ->
            pdfiumCore.getCharIndexAtPos(
                textPagePtr,
                pdfX.toDouble(),
                pdfY.toDouble(),
                NEAREST_CHAR_TOLERANCE_POINTS,
                NEAREST_CHAR_TOLERANCE_POINTS,
            ).takeIf { it >= 0 }
        }

    override suspend fun wordRangeAt(pageIndex: Int, charIndex: Int): PdfTextRange? =
        withTextPage(pageIndex) { textPagePtr ->
            val count = pdfiumCore.countChars(textPagePtr)
            if (charIndex !in 0 until count) return@withTextPage null
            val word = pageText(pageIndex, textPagePtr, count)
                ?.wordRange(charIndex) { textLengthBefore(textPagePtr, it) }
                ?: charIndex..charIndex
            PdfTextRange(pageIndex, word.first, word.last + 1)
        }

    override suspend fun pageRange(pageIndex: Int): PdfTextRange? =
        withTextPage(pageIndex) { textPagePtr ->
            pdfiumCore.countChars(textPagePtr)
                .takeIf { it > 0 }
                ?.let { PdfTextRange(pageIndex, 0, it) }
        }

    override suspend fun charBox(pageIndex: Int, charIndex: Int): RectF? =
        withTextPage(pageIndex) { textPagePtr ->
            if (charIndex in 0 until pdfiumCore.countChars(textPagePtr)) {
                pdfiumCore.getCharBox(textPagePtr, charIndex)
            } else {
                null
            }
        }

    override suspend fun rects(range: PdfTextRange): List<RectF> =
        withTextPage(range.pageIndex) { textPagePtr ->
            clamp(range, pdfiumCore.countChars(textPagePtr))
                ?.let { (start, count) -> pdfiumCore.getMatchRects(textPagePtr, start, count) }
        } ?: emptyList()

    override suspend fun text(range: PdfTextRange): String =
        withTextPage(range.pageIndex) { textPagePtr ->
            val charCount = pdfiumCore.countChars(textPagePtr)
            clamp(range, charCount)
                ?.let { (start, count) ->
                    pageText(range.pageIndex, textPagePtr, charCount)
                        ?.substring(start, start + count) { textLengthBefore(textPagePtr, it) }
                        ?: pdfiumCore.getPageText(textPagePtr, start, count)
                }
                ?.let(::normalisePdfText)
        } ?: ""

    /**
     * Runs [block] on [dispatcher] under [lock] with the open document. Returns null when no
     * document is open or [block] throws, so that a native failure never reaches the caller.
     */
    private suspend fun <T : Any> withDocument(block: (PdfDocument) -> T?): T? =
        withContext(dispatcher) {
            try {
                synchronized(lock) { pdfDocument?.let(block) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Timber.w(e, "PdfSearchEngine: text query failed")
                null
            }
        }

    /**
     * Runs [block] with the text page of [pageIndex]. The page and text page stay open because
     * [PdfiumCore.closeDocument] closes them, and [PdfiumCore.openPage] loads a new native page
     * on every call, so it is called only for a page that is not open yet.
     */
    private suspend fun <T : Any> withTextPage(pageIndex: Int, block: (Long) -> T?): T? =
        withDocument { doc ->
            if (pageIndex !in 0 until pdfiumCore.getPageCount(doc)) return@withDocument null
            if (!doc.hasPage(pageIndex)) pdfiumCore.openPage(doc, pageIndex)
            pdfiumCore.openTextPage(doc, pageIndex)
                .takeIf { it != INVALID_POINTER }
                ?.let(block)
        }

    /**
     * The text of [pageIndex] with the offset of each character, or null when it is empty or cannot
     * be read. [PdfiumCore.getPageText] has room for one UTF-16 value per character, so it fails
     * for a text with more values than characters.
     */
    private fun pageText(pageIndex: Int, textPagePtr: Long, count: Int): PdfPageText? {
        if (pageIndex in pageTexts) return pageTexts[pageIndex]
        val text = runCatching { pdfiumCore.getPageText(textPagePtr, 0, count) }
            .onFailure { Timber.w(it, "PdfSearchEngine: failed to read the text of page $pageIndex") }
            .getOrNull()
        if (text?.isEmpty() == true) return null
        return text?.let { PdfPageText(it, count) }.also { pageTexts[pageIndex] = it }
    }

    private fun textLengthBefore(textPagePtr: Long, charIndex: Int): Int =
        pdfiumCore.getPageText(textPagePtr, 0, charIndex).length

    private fun clamp(range: PdfTextRange, charCount: Int): Pair<Int, Int>? {
        val start = range.start.coerceIn(0, charCount)
        val end = range.endExclusive.coerceIn(start, charCount)
        return (start to end - start).takeIf { it.second > 0 }
    }

    /**
     * Returns true if the document has been successfully opened.
     */
    override val isOpen: Boolean get() = synchronized(lock) { pdfDocument != null }

    /**
     * Closes the native PDF document and [pfd] and releases native resources.
     * Called from [close] (which holds [lock]) or from [open*] methods during
     * initialisation (single-threaded, no concurrent access at that point).
     */
    private fun closeDocument() {
        runCatching { pdfDocument?.let { pdfiumCore.closeDocument(it) } }
            .onFailure { Timber.w(it, "PdfSearchEngine: failed to close document") }
        runCatching { pfd?.close() }
            .onFailure { Timber.w(it, "PdfSearchEngine: failed to close file descriptor") }
        pdfDocument = null
        pfd = null
        pageTexts.clear()
    }

    override fun close() {
        synchronized(lock) {
            closeDocument()
        }
    }

    companion object {
        /** Minimum number of characters in a search query (shorter queries return no results). */
        const val MIN_QUERY_LENGTH = 2

        const val FLAG_MATCH_CASE = PdfiumCore.FLAG_MATCH_CASE
        const val FLAG_MATCH_WHOLE_WORD = PdfiumCore.FLAG_MATCH_WHOLE_WORD
        const val FLAG_CONSECUTIVE = PdfiumCore.FLAG_CONSECUTIVE

        /** Distance in PDF points on both axes within which a point hits a character. */
        private const val HIT_TOLERANCE_POINTS = 4.0

        /**
         * Tolerance in PDF points that covers every page, because PDFium returns the nearest
         * character inside the tolerance.
         */
        private const val NEAREST_CHAR_TOLERANCE_POINTS = 20_000.0

        private const val INVALID_POINTER = -1L

        /**
         * Returns true if search should be skipped due to invalid query or document state.
         *
         * @param totalPages Total number of pages in the document
         * @param query The search query (will be trimmed)
         * @return true if search should return empty results early
         */
        internal fun shouldSkipSearch(totalPages: Int, query: String): Boolean {
            val trimmed = query.trim()
            return totalPages == 0 || trimmed.isEmpty() || trimmed.length < MIN_QUERY_LENGTH
        }

        /**
         * Returns the 0-based page indices in search order: from [startPage] to end, then from 0 to startPage-1.
         * Handles startPage >= totalPages by returning indices 0 until totalPages.
         */
        internal fun pageOrderForSearch(totalPages: Int, startPage: Int): List<Int> {
            if (totalPages <= 0) return emptyList()
            val start = startPage.coerceIn(0, totalPages - 1)
            return (start until totalPages) + (0 until start)
        }
    }
}
