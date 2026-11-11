package mega.privacy.android.feature.pdfviewer.search

import android.content.Context
import android.graphics.RectF
import com.google.common.truth.Truth.assertThat
import com.shockwave.pdfium.PdfDocument
import com.shockwave.pdfium.PdfiumCore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Unit tests for [PdfSearchEngineImpl].
 *
 */
@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PdfSearchEngineImplTest {

    private val context = mock<Context>()
    private val pdfiumCore = mock<PdfiumCore>()
    private val document = mock<PdfDocument>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var underTest: PdfSearchEngineImpl

    @BeforeEach
    fun setUp() {
        reset(pdfiumCore, document)
        underTest = PdfSearchEngineImpl(
            context = context,
            pdfiumCore = pdfiumCore,
            dispatcher = testDispatcher
        )
    }

    @AfterEach
    fun tearDown() {
        underTest.close()
    }

    // ==================== Pure Logic Tests: pageOrderForSearch ====================

    @Test
    fun `test that pageOrderForSearch returns empty when totalPages is zero`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(0, 0)).isEmpty()
    }

    @Test
    fun `test that pageOrderForSearch returns empty when totalPages is negative`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(-1, 0)).isEmpty()
    }

    @Test
    fun `test that pageOrderForSearch with startPage 0 returns 0 until totalPages`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(5, 0))
            .containsExactly(0, 1, 2, 3, 4)
    }

    @Test
    fun `test that pageOrderForSearch with startPage in middle wraps around`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(5, 2))
            .containsExactly(2, 3, 4, 0, 1)
    }

    @Test
    fun `test that pageOrderForSearch with startPage at end returns last then rest`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(5, 4))
            .containsExactly(4, 0, 1, 2, 3)
    }

    @Test
    fun `test that pageOrderForSearch with startPage equal to totalPages is coerced`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(5, 5))
            .containsExactly(4, 0, 1, 2, 3)
    }

    @Test
    fun `test that pageOrderForSearch with startPage greater than totalPages is coerced`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(3, 10))
            .containsExactly(2, 0, 1)
    }

    @Test
    fun `test that pageOrderForSearch with negative startPage is coerced to 0`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(4, -1))
            .containsExactly(0, 1, 2, 3)
    }

    @Test
    fun `test that pageOrderForSearch with single page returns single element`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(1, 0))
            .containsExactly(0)
    }

    @Test
    fun `test that pageOrderForSearch with two pages starting from 0 returns 0 then 1`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(2, 0))
            .containsExactly(0, 1)
    }

    @Test
    fun `test that pageOrderForSearch with two pages starting from 1 wraps around`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(2, 1))
            .containsExactly(1, 0)
    }

    @Test
    fun `test that pageOrderForSearch with ten pages starting from 7 wraps correctly`() {
        assertThat(PdfSearchEngineImpl.pageOrderForSearch(10, 7))
            .containsExactly(7, 8, 9, 0, 1, 2, 3, 4, 5, 6)
    }

    // ==================== Pure Logic Tests: shouldSkipSearch ====================

    @Test
    fun `test that shouldSkipSearch returns true when totalPages is zero`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(0, "query")).isTrue()
    }

    @Test
    fun `test that shouldSkipSearch returns false when totalPages is negative and query is valid`() {
        // Negative totalPages is not a valid PDF state, but the function only checks == 0
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(-1, "query")).isFalse()
    }

    @Test
    fun `test that shouldSkipSearch returns true when query is empty`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "")).isTrue()
    }

    @Test
    fun `test that shouldSkipSearch returns true when query is blank`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "   ")).isTrue()
    }

    @Test
    fun `test that shouldSkipSearch returns true when query length is one character`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "a")).isTrue()
    }

    @Test
    fun `test that shouldSkipSearch returns false when query length equals MIN_QUERY_LENGTH`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "ab")).isFalse()
    }

    @Test
    fun `test that shouldSkipSearch returns false when query length is greater than MIN_QUERY_LENGTH`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "abc")).isFalse()
    }

    @Test
    fun `test that shouldSkipSearch trims query before checking - single char trimmed`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "  a  ")).isTrue()
    }

    @Test
    fun `test that shouldSkipSearch trims query before checking - two chars trimmed`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "  ab  ")).isFalse()
    }

    @Test
    fun `test that shouldSkipSearch returns false for valid multi-word query`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "search term")).isFalse()
    }

    @Test
    fun `test that shouldSkipSearch returns false with minimum valid inputs`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(1, "ab")).isFalse()
    }

    @Test
    fun `test that shouldSkipSearch returns true for blank query even with valid totalPages`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(100, "   \t\n   ")).isTrue()
    }

    @Test
    fun `test that shouldSkipSearch handles unicode characters correctly`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "日")).isTrue() // Single unicode char
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "日本")).isFalse() // Two unicode chars
    }

    @Test
    fun `test that shouldSkipSearch handles special characters correctly`() {
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "@")).isTrue()
        assertThat(PdfSearchEngineImpl.shouldSkipSearch(10, "@#")).isFalse()
    }

    @Test
    fun `test that a second search does not load pages again`() = runTest {
        openDocument(pageCount = 1)
        whenever(document.hasPage(0)).thenReturn(false, true)

        underTest.searchAllPages("query")
        underTest.searchAllPages("query")

        verify(pdfiumCore, times(1)).openPage(document, 0)
    }

    @Test
    fun `test that charIndexAt returns the native index`() = runTest {
        openDocument()
        whenever(pdfiumCore.getCharIndexAtPos(TEXT_PAGE_PTR, 10.0, 20.0, 4.0, 4.0)).thenReturn(7)

        assertThat(underTest.charIndexAt(PAGE, 10f, 20f)).isEqualTo(7)
    }

    @Test
    fun `test that charIndexAt returns null when no character is near`() = runTest {
        openDocument()
        whenever(pdfiumCore.getCharIndexAtPos(TEXT_PAGE_PTR, 10.0, 20.0, 4.0, 4.0)).thenReturn(-1)

        assertThat(underTest.charIndexAt(PAGE, 10f, 20f)).isNull()
    }

    @Test
    fun `test that charIndexAt opens the page before the text page`() = runTest {
        openDocument()

        underTest.charIndexAt(PAGE, 10f, 20f)

        inOrder(pdfiumCore) {
            verify(pdfiumCore).openPage(document, PAGE)
            verify(pdfiumCore).openTextPage(document, PAGE)
        }
    }

    @Test
    fun `test that charIndexAt does not load a page that is already open again`() = runTest {
        openDocument()
        whenever(document.hasPage(PAGE)).thenReturn(true)

        underTest.charIndexAt(PAGE, 10f, 20f)

        verify(pdfiumCore, never()).openPage(any<PdfDocument>(), any<Int>())
        verify(pdfiumCore).openTextPage(document, PAGE)
    }

    @Test
    fun `test that charIndexAt returns null for a page outside the document`() = runTest {
        openDocument(pageCount = 1)

        assertThat(underTest.charIndexAt(5, 10f, 20f)).isNull()
        verify(pdfiumCore, never()).openPage(any<PdfDocument>(), any<Int>())
    }

    @Test
    fun `test that charIndexAt returns null when the document is closed`() = runTest {
        openDocument()
        underTest.close()

        assertThat(underTest.charIndexAt(PAGE, 10f, 20f)).isNull()
        verify(pdfiumCore, never()).openTextPage(any(), any())
    }

    @Test
    fun `test that wordRangeAt expands to the word around the index`() = runTest {
        openDocument()
        stubPageText("hello, world")

        assertThat(underTest.wordRangeAt(PAGE, 8)).isEqualTo(PdfTextRange(PAGE, 7, 12))
    }

    @Test
    fun `test that wordRangeAt returns the single character for whitespace`() = runTest {
        openDocument()
        stubPageText("hello, world")

        assertThat(underTest.wordRangeAt(PAGE, 6)).isEqualTo(PdfTextRange(PAGE, 6, 7))
    }

    @Test
    fun `test that wordRangeAt returns null for an index outside the page text`() = runTest {
        openDocument()
        stubPageText("hello")

        assertThat(underTest.wordRangeAt(PAGE, 5)).isNull()
    }

    @Test
    fun `test that wordRangeAt returns the single character when the page text is shorter`() =
        runTest {
            openDocument()
            whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(6)
            whenever(pdfiumCore.getPageText(TEXT_PAGE_PTR, 0, 6)).thenReturn("ab cd")

            assertThat(underTest.wordRangeAt(PAGE, 5)).isEqualTo(PdfTextRange(PAGE, 5, 6))
        }

    @Test
    fun `test that wordRangeAt clamps the word to the character count`() = runTest {
        openDocument()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(3)
        whenever(pdfiumCore.getPageText(TEXT_PAGE_PTR, 0, 3)).thenReturn("abcdef")

        assertThat(underTest.wordRangeAt(PAGE, 1)).isEqualTo(PdfTextRange(PAGE, 0, 3))
    }

    @Test
    fun `test that wordRangeAt reads the page text once while the document stays open`() =
        runTest {
            openDocument()
            stubPageText("hello, world")

            underTest.wordRangeAt(PAGE, 1)
            underTest.wordRangeAt(PAGE, 8)

            verify(pdfiumCore, times(1)).getPageText(TEXT_PAGE_PTR, 0, 12)
        }

    @Test
    fun `test that wordRangeAt reads the page text again after the document is reopened`() =
        runTest {
            openDocument()
            stubPageText("hello, world")
            underTest.wordRangeAt(PAGE, 1)

            underTest.openFromBytes(byteArrayOf(1))
            underTest.wordRangeAt(PAGE, 1)

            verify(pdfiumCore, times(2)).getPageText(TEXT_PAGE_PTR, 0, 12)
        }

    @Test
    fun `test that pageRange returns null for a page without text`() = runTest {
        openDocument()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(0)

        assertThat(underTest.pageRange(PAGE)).isNull()
    }

    @Test
    fun `test that pageRange returns every character of the page`() = runTest {
        openDocument()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(42)

        assertThat(underTest.pageRange(PAGE)).isEqualTo(PdfTextRange(PAGE, 0, 42))
    }

    @Test
    fun `test that charBox returns the native box`() = runTest {
        openDocument()
        val box = RectF()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(10)
        whenever(pdfiumCore.getCharBox(TEXT_PAGE_PTR, 3)).thenReturn(box)

        assertThat(underTest.charBox(PAGE, 3)).isSameInstanceAs(box)
    }

    @Test
    fun `test that charBox returns null for an index outside the page`() = runTest {
        openDocument()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(10)

        assertThat(underTest.charBox(PAGE, 10)).isNull()
        verify(pdfiumCore, never()).getCharBox(any(), any())
    }

    @Test
    fun `test that rects returns the native rects of the range`() = runTest {
        openDocument()
        val rects = listOf(RectF(), RectF())
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(10)
        whenever(pdfiumCore.getMatchRects(TEXT_PAGE_PTR, 2, 5)).thenReturn(rects)

        assertThat(underTest.rects(PdfTextRange(PAGE, 2, 7))).isEqualTo(rects)
    }

    @Test
    fun `test that rects clamps the range to the page`() = runTest {
        openDocument()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(10)

        underTest.rects(PdfTextRange(PAGE, 8, 20))

        verify(pdfiumCore).getMatchRects(TEXT_PAGE_PTR, 8, 2)
    }

    @Test
    fun `test that text normalises the extracted text`() = runTest {
        openDocument()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(10)
        whenever(pdfiumCore.getPageText(TEXT_PAGE_PTR, 2, 8)).thenReturn("a\r\nb\u0000xyz")

        assertThat(underTest.text(PdfTextRange(PAGE, 2, 7))).isEqualTo("a\nb")
    }

    @Test
    fun `test that text requests the characters up to the page end`() = runTest {
        openDocument()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(10)
        whenever(pdfiumCore.getPageText(TEXT_PAGE_PTR, 2, 8)).thenReturn("cdefghij")

        assertThat(underTest.text(PdfTextRange(PAGE, 2, 4))).isEqualTo("cd")
        verify(pdfiumCore, never()).getPageText(TEXT_PAGE_PTR, 2, 2)
    }

    @Test
    fun `test that text propagates cancellation`() = runTest {
        openDocument()
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenThrow(CancellationException("cancelled"))

        val result = runCatching { underTest.text(PdfTextRange(PAGE, 0, 1)) }

        assertThat(result.exceptionOrNull()).isInstanceOf(CancellationException::class.java)
    }

    @Test
    fun `test that canCopyText returns false without the extract permission`() = runTest {
        openDocument()
        whenever(pdfiumCore.getDocPermissions(document))
            .thenReturn(PdfiumCore.PERMISSIONS_ALL and PdfiumCore.PERMISSION_EXTRACT_TEXT.inv())

        assertThat(underTest.canCopyText()).isFalse()
    }

    @Test
    fun `test that canCopyText returns true for an unrestricted document`() = runTest {
        openDocument()
        whenever(pdfiumCore.getDocPermissions(document)).thenReturn(PdfiumCore.PERMISSIONS_ALL)

        assertThat(underTest.canCopyText()).isTrue()
    }

    @Test
    fun `test that canCopyText returns false when the document is closed`() = runTest {
        openDocument()
        whenever(pdfiumCore.getDocPermissions(document)).thenReturn(PdfiumCore.PERMISSIONS_ALL)
        underTest.close()

        assertThat(underTest.canCopyText()).isFalse()
        verify(pdfiumCore, never()).getDocPermissions(any())
    }

    @Test
    fun `test that a native exception returns null instead of throwing`() = runTest {
        openDocument()
        whenever(pdfiumCore.openTextPage(document, PAGE))
            .thenThrow(IllegalStateException("Page $PAGE not loaded"))
        whenever(pdfiumCore.getDocPermissions(document)).thenThrow(IllegalStateException())

        assertThat(underTest.charIndexAt(PAGE, 10f, 20f)).isNull()
        assertThat(underTest.wordRangeAt(PAGE, 0)).isNull()
        assertThat(underTest.pageRange(PAGE)).isNull()
        assertThat(underTest.charBox(PAGE, 0)).isNull()
        assertThat(underTest.rects(PdfTextRange(PAGE, 0, 1))).isEmpty()
        assertThat(underTest.text(PdfTextRange(PAGE, 0, 1))).isEmpty()
        assertThat(underTest.canCopyText()).isFalse()
    }

    private fun openDocument(pageCount: Int = 3) {
        whenever(pdfiumCore.newDocument(any<ByteArray>(), anyOrNull<String>())).thenReturn(document)
        whenever(pdfiumCore.getPageCount(document)).thenReturn(pageCount)
        whenever(pdfiumCore.openTextPage(document, PAGE)).thenReturn(TEXT_PAGE_PTR)
        underTest.openFromBytes(byteArrayOf(1))
    }

    private fun stubPageText(text: String) {
        whenever(pdfiumCore.countChars(TEXT_PAGE_PTR)).thenReturn(text.length)
        whenever(pdfiumCore.getPageText(TEXT_PAGE_PTR, 0, text.length)).thenReturn(text)
    }

    companion object {
        private const val PAGE = 1
        private const val TEXT_PAGE_PTR = 99L
    }
}
