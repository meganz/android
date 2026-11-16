package mega.privacy.android.feature.pdfviewer.search

import android.graphics.RectF
import android.net.Uri
import com.shockwave.pdfium.PdfTextMatch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fake [PdfSearchEngine] for unit testing the search pipeline in [PdfViewerViewModel].
 *
 * Configure [searchResults], [getPdfRectsResult] and the selection results to control what
 * the ViewModel receives.
 */
internal class FakePdfSearchEngine : PdfSearchEngine {

    private val _isOpen = MutableStateFlow(false)
    val isOpenFlow: StateFlow<Boolean> = _isOpen.asStateFlow()

    override val isOpen: Boolean get() = _isOpen.value

    /** Results to return from [searchAllPages]. Default: empty list. */
    var searchResults: List<PdfTextMatch> = emptyList()

    /** Results to return from [getPdfRects]. Default: empty list. */
    var getPdfRectsResult: List<RectF> = emptyList()

    /** Result of [canCopyText]. Default: true. */
    var canCopyTextResult: Boolean = true

    /** Result of [charIndexAt]. Default: null. */
    var charIndexAtResult: Int? = null

    /** Result of [wordRangeAt]. Default: null. */
    var wordRangeAtResult: PdfTextRange? = null

    /** Result of [pageRange]. Default: null. */
    var pageRangeResult: PdfTextRange? = null

    /** Result of [charBox]. Default: null. */
    var charBoxResult: RectF? = null

    /** Result of [rects]. Default: empty list. */
    var rectsResult: List<RectF> = emptyList()

    /** Result of [text]. Default: empty string. */
    var textResult: String = ""

    /** Per-page result of [charIndexAt]. Default: [charIndexAtResult]. */
    var charIndexAtForPage: (Int) -> Int? = { charIndexAtResult }

    /** Per-character result of [charBox]. Default: [charBoxResult]. */
    var charBoxFor: (pageIndex: Int, charIndex: Int) -> RectF? = { _, _ -> charBoxResult }

    /** Per-page result of [nearestCharIndex]. Default: null. */
    var nearestCharIndexForPage: (Int) -> Int? = { null }

    /** Per-point result of [nearestCharIndex]. Default: [nearestCharIndexForPage]. */
    var nearestCharIndexAt: (pageIndex: Int, pdfX: Float, pdfY: Float) -> Int? =
        { pageIndex, _, _ -> nearestCharIndexForPage(pageIndex) }

    /** Per-point result of [charIndexAt]. Default: [charIndexAtForPage]. */
    var charIndexAtPoint: (pageIndex: Int, pdfX: Float, pdfY: Float) -> Int? =
        { pageIndex, _, _ -> charIndexAtForPage(pageIndex) }

    /** Per-page result of [pageRange]. Default: [pageRangeResult]. */
    var pageRangeForPage: (Int) -> PdfTextRange? = { pageRangeResult }

    /** Per-range result of [rects]. Default: [rectsResult]. */
    var rectsForRange: (PdfTextRange) -> List<RectF> = { rectsResult }

    /** Per-range result of [text]. Default: [textResult]. */
    var textForRange: (PdfTextRange) -> String = { textResult }

    /** Every range passed to [rects], in call order. */
    val rectsCalls = mutableListOf<PdfTextRange>()

    /** Every (page, character) passed to [charBox], in call order. */
    val charBoxCalls = mutableListOf<Pair<Int, Int>>()

    /** Virtual time that [charIndexAt] waits before it returns. Default: 0. */
    var charIndexAtDelayMillis: Long = 0

    /** Result of the open functions. Default: true. */
    var openResult: Boolean = true

    override fun openFromBytes(bytes: ByteArray, password: String?): Boolean {
        _isOpen.value = openResult
        return openResult
    }

    override fun openFromUri(uri: Uri, password: String?): Boolean {
        _isOpen.value = openResult
        return openResult
    }

    override fun openFromFilePath(filePath: String, password: String?): Boolean {
        _isOpen.value = openResult
        return openResult
    }

    override suspend fun searchAllPages(
        query: String,
        startPage: Int,
        flags: Int,
    ): List<PdfTextMatch> = searchResults

    override fun getPdfRects(match: PdfTextMatch): List<RectF> = getPdfRectsResult

    override suspend fun canCopyText(): Boolean = canCopyTextResult

    override suspend fun charIndexAt(pageIndex: Int, pdfX: Float, pdfY: Float): Int? {
        delay(charIndexAtDelayMillis)
        return charIndexAtPoint(pageIndex, pdfX, pdfY)
    }

    override suspend fun nearestCharIndex(pageIndex: Int, pdfX: Float, pdfY: Float): Int? =
        nearestCharIndexAt(pageIndex, pdfX, pdfY)

    override suspend fun wordRangeAt(pageIndex: Int, charIndex: Int): PdfTextRange? =
        wordRangeAtResult

    override suspend fun pageRange(pageIndex: Int): PdfTextRange? = pageRangeForPage(pageIndex)

    override suspend fun charBox(pageIndex: Int, charIndex: Int): RectF? {
        charBoxCalls += pageIndex to charIndex
        return charBoxFor(pageIndex, charIndex)
    }

    override suspend fun rects(range: PdfTextRange): List<RectF> {
        rectsCalls += range
        return rectsForRange(range)
    }

    override suspend fun text(range: PdfTextRange): String = textForRange(range)

    override fun close() {
        _isOpen.value = false
    }
}
