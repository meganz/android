package mega.privacy.android.feature.pdfviewer.search

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class PdfWordBoundaryTest {

    @Test
    fun `test that wordRangeIn returns the word around an index inside a word`() {
        assertThat(wordRangeIn("hello, world", 8)).isEqualTo(7..11)
    }

    @Test
    fun `test that wordRangeIn returns the single character for whitespace`() {
        assertThat(wordRangeIn("hello, world", 6)).isEqualTo(6..6)
    }

    @Test
    fun `test that wordRangeIn returns the single character for punctuation`() {
        assertThat(wordRangeIn("hello, world", 5)).isEqualTo(5..5)
    }

    @Test
    fun `test that wordRangeIn coerces an index past the end`() {
        assertThat(wordRangeIn("hello world", 50)).isEqualTo(6..10)
    }

    @Test
    fun `test that wordRangeIn splits CJK text into words`() {
        assertThat(wordRangeIn("日本語のテキストです", 5)).isEqualTo(4..7)
    }

    @Test
    fun `test that wordRangeIn returns an empty range for empty text`() {
        assertThat(wordRangeIn("", 0)).isEqualTo(IntRange.EMPTY)
    }

    @Test
    fun `test that normalisePdfText converts carriage returns to line feeds`() {
        assertThat(normalisePdfText("a\r\nb\rc")).isEqualTo("a\nb\nc")
    }

    @Test
    fun `test that normalisePdfText joins a soft-hyphenated line break`() {
        assertThat(normalisePdfText("co\u00AD\r\nop and co\u00ADop"))
            .isEqualTo("coop and co\u00ADop")
    }

    @Test
    fun `test that normalisePdfText removes null and byte order marks`() {
        assertThat(normalisePdfText("\uFEFFa\u0000b\uFFFE")).isEqualTo("ab")
    }
}
