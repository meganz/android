package mega.privacy.android.feature.pdfviewer.presentation.model

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.pdfviewer.search.PdfTextRange
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PdfTextSelectionRangesTest {

    private val tenCharsPerPage: (Int) -> PdfTextRange? = { page -> PdfTextRange(page, 0, 10) }

    @Test
    fun `test that pageRangesOf returns one range for a single page`() {
        val requestedPages = mutableListOf<Int>()

        val ranges = pageRangesOf(PdfTextPosition(2, 3), PdfTextPosition(2, 6)) { page ->
            requestedPages += page
            tenCharsPerPage(page)
        }

        assertThat(ranges).containsExactly(PdfTextRange(2, 3, 7))
        assertThat(requestedPages).isEmpty()
    }

    @Test
    fun `test that pageRangesOf makes middle pages whole`() {
        val ranges = pageRangesOf(PdfTextPosition(1, 4), PdfTextPosition(4, 2), tenCharsPerPage)

        assertThat(ranges).containsExactly(
            PdfTextRange(1, 4, 10),
            PdfTextRange(2, 0, 10),
            PdfTextRange(3, 0, 10),
            PdfTextRange(4, 0, 3),
        ).inOrder()
    }

    @Test
    fun `test that pageRangesOf skips a page without text`() {
        val ranges = pageRangesOf(PdfTextPosition(0, 8), PdfTextPosition(2, 1)) { page ->
            if (page == 1) null else PdfTextRange(page, 0, 10)
        }

        assertThat(ranges).containsExactly(
            PdfTextRange(0, 8, 10),
            PdfTextRange(2, 0, 2),
        ).inOrder()
    }

    @Test
    fun `test that PdfTextPosition orders by page before character`() {
        assertThat(PdfTextPosition(1, 0)).isGreaterThan(PdfTextPosition(0, 99))
        assertThat(PdfTextPosition(1, 3)).isLessThan(PdfTextPosition(1, 4))
    }
}
