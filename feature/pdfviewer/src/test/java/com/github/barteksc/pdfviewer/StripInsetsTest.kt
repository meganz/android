package com.github.barteksc.pdfviewer

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * A 2000 px view with a 150 px top inset and a 100 px bottom inset, so 1750 px of it shows the
 * document between the bars.
 */
class StripInsetsTest {

    @Test
    fun `test that clampStripOffset keeps the document start below the top inset`() {
        assertThat(PDFView.clampStripOffset(400f, 5000f, VIEW, TOP, BOTTOM)).isEqualTo(TOP)
    }

    @Test
    fun `test that clampStripOffset keeps the document end above the bottom inset`() {
        assertThat(PDFView.clampStripOffset(-9000f, 5000f, VIEW, TOP, BOTTOM))
            .isEqualTo(VIEW - BOTTOM - 5000f)
    }

    @Test
    fun `test that clampStripOffset keeps an offset inside the range`() {
        assertThat(PDFView.clampStripOffset(-1200f, 5000f, VIEW, TOP, BOTTOM)).isEqualTo(-1200f)
    }

    @Test
    fun `test that clampStripOffset centres a document shorter than the space between the insets`() {
        assertThat(PDFView.clampStripOffset(-300f, 1000f, VIEW, TOP, BOTTOM))
            .isEqualTo(TOP + (VIEW - TOP - BOTTOM - 1000f) / 2)
    }

    @Test
    fun `test that clampStripOffset uses the whole view when there are no insets`() {
        assertThat(PDFView.clampStripOffset(400f, 5000f, VIEW, 0f, 0f)).isEqualTo(0f)
        assertThat(PDFView.clampStripOffset(-9000f, 5000f, VIEW, 0f, 0f)).isEqualTo(VIEW - 5000f)
        assertThat(PDFView.clampStripOffset(-300f, 1000f, VIEW, 0f, 0f)).isEqualTo(500f)
    }

    @Test
    fun `test that stripPositionOffset is 0 at the document start and 1 at its end`() {
        assertThat(PDFView.stripPositionOffset(TOP, 5000f, VIEW, TOP, BOTTOM)).isEqualTo(0f)
        assertThat(PDFView.stripPositionOffset(VIEW - BOTTOM - 5000f, 5000f, VIEW, TOP, BOTTOM))
            .isEqualTo(1f)
    }

    @Test
    fun `test that stripPositionOffset is 0 for a document that fits between the insets`() {
        assertThat(PDFView.stripPositionOffset(500f, 1000f, VIEW, TOP, BOTTOM)).isEqualTo(0f)
    }

    @Test
    fun `test that stripOffsetAtPosition is the inverse of stripPositionOffset`() {
        val offset = PDFView.stripOffsetAtPosition(0.25f, 5000f, VIEW, TOP, BOTTOM)

        assertThat(PDFView.stripPositionOffset(offset, 5000f, VIEW, TOP, BOTTOM)).isWithin(1e-4f).of(0.25f)
        assertThat(PDFView.stripOffsetAtPosition(0f, 5000f, VIEW, TOP, BOTTOM)).isEqualTo(TOP)
    }

    @Test
    fun `test that stripOffsetOfPage puts the page start below the top inset`() {
        assertThat(PDFView.stripOffsetOfPage(1010f, TOP)).isEqualTo(TOP - 1010f)
        assertThat(PDFView.stripOffsetOfPage(0f, TOP)).isEqualTo(TOP)
    }

    @Test
    fun `test that canScrollStrip is false at the document start below the top inset`() {
        assertThat(PDFView.canScrollStrip(-1, TOP, 5000f, VIEW, TOP, BOTTOM)).isFalse()
        assertThat(PDFView.canScrollStrip(-1, TOP - 1f, 5000f, VIEW, TOP, BOTTOM)).isTrue()
    }

    @Test
    fun `test that canScrollStrip is false at the document end above the bottom inset`() {
        val end = VIEW - BOTTOM - 5000f

        assertThat(PDFView.canScrollStrip(1, end, 5000f, VIEW, TOP, BOTTOM)).isFalse()
        assertThat(PDFView.canScrollStrip(1, end + 1f, 5000f, VIEW, TOP, BOTTOM)).isTrue()
    }

    private companion object {
        const val VIEW = 2000f
        const val TOP = 150f
        const val BOTTOM = 100f
    }
}
