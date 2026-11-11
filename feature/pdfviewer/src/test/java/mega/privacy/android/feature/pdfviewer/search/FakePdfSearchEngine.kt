package mega.privacy.android.feature.pdfviewer.search

import android.graphics.RectF
import android.net.Uri
import com.shockwave.pdfium.PdfTextMatch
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

    override fun openFromBytes(bytes: ByteArray, password: String?): Boolean {
        _isOpen.value = true
        return true
    }

    override fun openFromUri(uri: Uri, password: String?): Boolean {
        _isOpen.value = true
        return true
    }

    override fun openFromFilePath(filePath: String, password: String?): Boolean {
        _isOpen.value = true
        return true
    }

    override suspend fun searchAllPages(
        query: String,
        startPage: Int,
        flags: Int,
    ): List<PdfTextMatch> = searchResults

    override fun getPdfRects(match: PdfTextMatch): List<RectF> = getPdfRectsResult

    override suspend fun canCopyText(): Boolean = canCopyTextResult

    override suspend fun charIndexAt(pageIndex: Int, pdfX: Float, pdfY: Float): Int? =
        charIndexAtResult

    override suspend fun wordRangeAt(pageIndex: Int, charIndex: Int): PdfTextRange? =
        wordRangeAtResult

    override suspend fun pageRange(pageIndex: Int): PdfTextRange? = pageRangeResult

    override suspend fun charBox(pageIndex: Int, charIndex: Int): RectF? = charBoxResult

    override suspend fun rects(range: PdfTextRange): List<RectF> = rectsResult

    override suspend fun text(range: PdfTextRange): String = textResult

    override fun close() {
        _isOpen.value = false
    }
}
