package mega.privacy.android.feature.pdfviewer.presentation.model

import android.graphics.PointF
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfTextSelectionAnchorsTest {

    @Test
    fun `test that anchors use the bottom corners of the first and last character`() {
        val anchors = selectionAnchors(
            startBox = RectF(10f, 120f, 18f, 100f),
            endBox = RectF(40f, 60f, 47f, 50f),
            startPageRects = listOf(RectF(0f, 500f, 1f, 400f)),
            endPageRects = listOf(RectF(0f, 500f, 1f, 400f)),
        )

        assertThat(anchors).isEqualTo(PointF(10f, 100f) to PointF(47f, 50f))
    }

    @Test
    fun `test that anchors fall back to the first and last rect when a box is missing`() {
        val anchors = selectionAnchors(
            startBox = null,
            endBox = null,
            startPageRects = listOf(RectF(5f, 300f, 90f, 280f), RectF(5f, 270f, 60f, 250f)),
            endPageRects = listOf(RectF(5f, 200f, 90f, 180f), RectF(5f, 170f, 70f, 150f)),
        )

        assertThat(anchors).isEqualTo(PointF(5f, 280f) to PointF(70f, 150f))
    }

    @Test
    fun `test that anchors are null when neither a box nor a rect exists`() {
        val anchors = selectionAnchors(
            startBox = null,
            endBox = RectF(40f, 60f, 47f, 50f),
            startPageRects = emptyList(),
            endPageRects = emptyList(),
        )

        assertThat(anchors).isNull()
    }
}
